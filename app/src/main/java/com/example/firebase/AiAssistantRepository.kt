package com.example.firebase

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val AI_TAG = "TimeboundAI"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
const val MAX_INLINE_DOC_BYTES = 19 * 1024 * 1024 // Stay safely under 20 MB inline limit

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class AiModelResult<T>(
    val value: T,
    val modelUsed: String
)

data class CargoDecisionResult(
    val allowed: Boolean,
    val decision: String,
    val riskScore: Int,
    val recommendedVehicle: String,
    val reasoning: String
)

/**
 * Gemini inference repository powered exclusively by Firebase AI Logic (`Firebase.ai`)
 * with App Check attestation, explicit thinkingConfig, streaming responses, and
 * split-timeout transient failover. No client-side API key is required or stored.
 */
class AiAssistantRepository {

    private val logisticsSystemInstruction: Content by lazy {
        content {
            text(
                """
                You are the TIME BOUND AI Logistics & Freight Advisor, assisting Indian commercial shippers, fleet owners, and dispatch operators.
                Focus on practical guidance: truck selection (Tata Ace 7ft, Bolero 8ft, Pickup, 14ft/17ft/19ft/22ft trucks, Half Daala 32ft, Container 32ft, Low Bed 40ft), Indian highway corridors, loading/unloading best practices, e-Way bill/LR/POD compliance, GST invoicing, and driver onboarding KYC.
                Flag prohibited/hazardous goods clearly (flammable fuels, explosives, hazardous chemicals, live animals).
                Be crisp, structured, and commercial-grade. Use INR (₹) for estimates and clearly note when figures are indicative.
                """.trimIndent()
            )
        }
    }

    private fun createGeneralModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = logisticsSystemInstruction,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryChatModel by lazy {
        // gemini-4-hydrogen defaults to HIGH and rejects MINIMAL with HTTP 400; LOW balances latency & quality.
        createGeneralModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fastChatModel by lazy {
        createGeneralModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val cargoDecisionSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "allowed" to Schema.boolean(description = "Whether the cargo is legal and permitted for commercial road freight in India"),
                "decision" to Schema.enumeration(
                    values = listOf("APPROVED", "RESTRICTED", "REVIEW_REQUIRED"),
                    description = "Compliance decision outcome"
                ),
                "riskScore" to Schema.integer(description = "Calibrated operational and regulatory risk score from 0 (lowest risk) to 100 (highest risk)"),
                "recommendedVehicle" to Schema.string(description = "Best matching TIME BOUND vehicle type (e.g. Tata Ace • 7ft, Bolero • 8ft, 14 Feet Truck, Container • 32ft, Half Daala • 32ft, Low Bed • 40ft)"),
                "reasoning" to Schema.string(description = "Concise, actionable compliance, packaging, and e-Way bill reasoning for the decision")
            )
        )
    }

    private fun createDecisionModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = logisticsSystemInstruction,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = cargoDecisionSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryDecisionModel by lazy {
        createDecisionModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackDecisionModel by lazy {
        createDecisionModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        primaryName: String,
        fallback: GenerativeModel,
        fallbackName: String,
        block: suspend (GenerativeModel, String) -> T
    ): AiModelResult<T> {
        try {
            val result = withTimeout(PRIMARY_TIMEOUT_MS) { block(primary, primaryName) }
            return AiModelResult(result, primaryName)
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(AI_TAG, "$primaryName timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back to $fallbackName", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(AI_TAG, "$primaryName hit transient error; falling back to $fallbackName", e)
        }
        val fallbackResult = withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback, fallbackName) }
        return AiModelResult(fallbackResult, fallbackName)
    }

    /**
     * Multi-turn streaming logistics chat with split-timeout failover.
     */
    suspend fun streamChatReply(
        history: List<CloudChatMessage>,
        userMessage: String,
        fastMode: Boolean,
        onPartialText: (String) -> Unit
    ): AiModelResult<String> {
        val chatHistory = history.takeLast(24).map { msg ->
            content(role = if (msg.sender == "model") "model" else "user") {
                text(msg.text)
            }
        }
        if (fastMode) {
            val text = withTimeout(FALLBACK_TIMEOUT_MS) {
                val chat = fastChatModel.startChat(history = chatHistory)
                val acc = StringBuilder()
                chat.sendMessageStream(userMessage).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        acc.append(delta)
                        onPartialText(acc.toString())
                    }
                }
                acc.toString()
            }
            return AiModelResult(text, "gemini-3.5-flash-lite")
        }

        return runWithFallback(
            primary = primaryChatModel,
            primaryName = "gemini-4-hydrogen",
            fallback = fastChatModel,
            fallbackName = "gemini-3.5-flash-lite"
        ) { model, _ ->
            val chat = model.startChat(history = chatHistory)
            val acc = StringBuilder()
            chat.sendMessageStream(userMessage).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    acc.append(delta)
                    onPartialText(acc.toString())
                }
            }
            acc.toString()
        }
    }

    /**
     * Streaming multimodal document / file analyzer (PDF, images, plain text, invoices, LR, KYC).
     */
    suspend fun streamDocumentAnalysis(
        fileBytes: ByteArray,
        mimeType: String,
        fileName: String,
        question: String,
        onPartialText: (String) -> Unit
    ): AiModelResult<String> {
        require(fileBytes.isNotEmpty()) { "Selected file is empty." }
        require(fileBytes.size <= MAX_INLINE_DOC_BYTES) {
            "File is larger than 19 MB. Please select a smaller document or image."
        }

        val effectiveQuestion = question.trim().ifBlank {
            "Provide a clear executive summary, extract all key fields (document type, names, dates, amounts, vehicle/route/GST numbers, reference IDs), and flag any missing or suspicious details."
        }

        val multimodalPrompt = content {
            inlineData(bytes = fileBytes, mimeType = mimeType)
            text(
                """
                Analyze the attached logistics/business file "$fileName" ($mimeType).
                User request: $effectiveQuestion
                
                Format your answer cleanly with:
                1. Summary
                2. Extracted Key Fields (bullet list)
                3. Observations / Action Items
                Stay strictly grounded in what is visible in the file.
                """.trimIndent()
            )
        }

        return runWithFallback(
            primary = primaryChatModel,
            primaryName = "gemini-4-hydrogen",
            fallback = fastChatModel,
            fallbackName = "gemini-3.5-flash-lite"
        ) { model, _ ->
            val acc = StringBuilder()
            model.generateContentStream(multimodalPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    acc.append(delta)
                    onPartialText(acc.toString())
                }
            }
            acc.toString()
        }
    }

    /**
     * Structured JSON freight compliance score & vehicle recommendation via responseSchema.
     */
    suspend fun evaluateCargoDecision(
        cargoDescription: String,
        originCity: String,
        destCity: String
    ): AiModelResult<CargoDecisionResult> {
        val prompt = buildString {
            append("Evaluate this Indian commercial road freight shipment for compliance, risk score (0-100), and best TIME BOUND vehicle type.\n")
            append("Cargo: ").append(cargoDescription.trim()).append('\n')
            if (originCity.isNotBlank()) append("Origin: ").append(originCity.trim()).append('\n')
            if (destCity.isNotBlank()) append("Destination: ").append(destCity.trim()).append('\n')
            append("Rules: Explosives, flammable fuels, hazardous chemicals, and live animals are RESTRICTED (allowed=false, riskScore >= 85). Fragile electronics, pharma, cold-chain, or oversized machinery need REVIEW_REQUIRED or careful packaging notes. Standard FMCG, textiles, furniture, steel, or auto parts are APPROVED.")
        }

        val rawJsonResult = runWithFallback(
            primary = primaryDecisionModel,
            primaryName = "gemini-4-hydrogen",
            fallback = fallbackDecisionModel,
            fallbackName = "gemini-3.5-flash-lite"
        ) { model, _ ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        val jsonText = rawJsonResult.value
        if (jsonText.isBlank()) {
            throw IllegalStateException("Model returned an empty compliance decision.")
        }

        // Direct JSON parsing without regex or code-fence stripping per Firebase AI Logic contract
        val json = JSONObject(jsonText)
        val decision = json.optString("decision", "REVIEW_REQUIRED")
            .takeIf { it in setOf("APPROVED", "RESTRICTED", "REVIEW_REQUIRED") }
            ?: "REVIEW_REQUIRED"
        val parsed = CargoDecisionResult(
            allowed = json.optBoolean("allowed", decision != "RESTRICTED"),
            decision = decision,
            riskScore = json.optInt("riskScore", 25).coerceIn(0, 100),
            recommendedVehicle = json.optString("recommendedVehicle", "Container • 32ft"),
            reasoning = json.optString("reasoning", "Compliance evaluation completed.")
        )
        return AiModelResult(parsed, rawJsonResult.modelUsed)
    }
}
