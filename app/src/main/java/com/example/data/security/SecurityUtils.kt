package com.example.data.security

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Patterns
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

object SecurityUtils {

    private const val MAX_FILE_SIZE_BYTES = 5L * 1024L * 1024L // 5 MB
    private const val PBKDF2_PREFIX = "pbkdf2_sha256$"
    private const val PBKDF2_ITERATIONS = 10_000
    private const val PBKDF2_KEY_BITS = 256
    private val ALLOWED_MIME_TYPES = setOf("image/jpeg", "image/jpg", "image/png", "image/webp")
    private val VEHICLE_REG_REGEX = Regex("^[A-Z]{2}[0-9]{1,2}[A-Z]{0,3}[0-9]{4}$")
    private val INDIAN_MOBILE_REGEX = Regex("^[6-9][0-9]{9}$")
    private val GST_NUMBER_REGEX = Regex("^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z]{1}[1-9A-Z]{1}Z[0-9A-Z]{1}$")
    private val GST_CHARSET = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ"
    private val SAFE_PREFIX_REGEX = Regex("[^a-z0-9_]")
    private val EMAIL_TLD_REGEX = Regex("^[a-zA-Z]{2,24}$")

    private val GST_STATE_CODES: Map<String, String> = mapOf(
        "01" to "Jammu & Kashmir",
        "02" to "Himachal Pradesh",
        "03" to "Punjab",
        "04" to "Chandigarh",
        "05" to "Uttarakhand",
        "06" to "Haryana",
        "07" to "Delhi",
        "08" to "Rajasthan",
        "09" to "Uttar Pradesh",
        "10" to "Bihar",
        "11" to "Sikkim",
        "12" to "Arunachal Pradesh",
        "13" to "Nagaland",
        "14" to "Manipur",
        "15" to "Mizoram",
        "16" to "Tripura",
        "17" to "Meghalaya",
        "18" to "Assam",
        "19" to "West Bengal",
        "20" to "Jharkhand",
        "21" to "Odisha",
        "22" to "Chhattisgarh",
        "23" to "Madhya Pradesh",
        "24" to "Gujarat",
        "25" to "Daman & Diu",
        "26" to "Dadra & Nagar Haveli and Daman & Diu",
        "27" to "Maharashtra",
        "28" to "Andhra Pradesh (old)",
        "29" to "Karnataka",
        "30" to "Goa",
        "31" to "Lakshadweep",
        "32" to "Kerala",
        "33" to "Tamil Nadu",
        "34" to "Puducherry",
        "35" to "Andaman & Nicobar Islands",
        "36" to "Telangana",
        "37" to "Andhra Pradesh",
        "38" to "Ladakh",
        "97" to "Other Territory",
        "99" to "Centre Jurisdiction"
    )

    private val PAN_ENTITY_TYPES: Map<Char, String> = mapOf(
        'A' to "AOP",
        'B' to "BOI",
        'C' to "Company",
        'F' to "Firm / LLP",
        'G' to "Government",
        'H' to "HUF",
        'J' to "Artificial Juridical Person",
        'L' to "Local Authority",
        'P' to "Individual / Proprietor",
        'T' to "Trust"
    )

    private val BLOCKED_EMAIL_DOMAINS = setOf(
        "mailinator.com", "yopmail.com", "tempmail.com", "temp-mail.org",
        "guerrillamail.com", "guerrillamailblock.com", "sharklasers.com",
        "trashmail.com", "10minutemail.com", "throwaway.email", "fakeinbox.com",
        "getnada.com", "dispostable.com", "maildrop.cc", "mohmal.com",
        "emailondeck.com", "example.com", "example.org", "example.net",
        "test.com", "fake.com", "dummy.com", "abc.com", "xyz.com"
    )

    private val BLOCKED_COMPANY_NAMES = setOf(
        "test", "demo", "sample", "abc", "xyz", "asdf", "qwerty",
        "company", "my company", "na", "n/a", "none", "nil", "null",
        "unknown", "fake", "dummy", "business", "vendor", "customer", "firm"
    )

    private val BLOCKED_MOBILE_PATTERNS = setOf(
        "6000000000", "7000000000", "8000000000", "9000000000"
    )

    private val WEAK_PASSWORD_FRAGMENTS = listOf(
        "password", "123456", "qwerty", "admin123", "timebound", "welcome1", "letmein", "abc123"
    )

    fun generateSalt(): String {
        val salt = ByteArray(16)
        SecureRandom().nextBytes(salt)
        return salt.joinToString("") { "%02x".format(it) }
    }

    fun generateRandomSecret(): String {
        val bytes = ByteArray(24)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun hashPassword(password: String, salt: String): String {
        val spec = PBEKeySpec(
            password.toCharArray(),
            salt.toByteArray(Charsets.UTF_8),
            PBKDF2_ITERATIONS,
            PBKDF2_KEY_BITS
        )
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val derived = factory.generateSecret(spec).encoded
        spec.clearPassword()
        return PBKDF2_PREFIX + derived.joinToString("") { "%02x".format(it) }
    }

    private fun legacySha256(password: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest("$salt:$password".toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun verifyPassword(password: String, salt: String, expectedHash: String): Boolean {
        val actualHash = if (expectedHash.startsWith(PBKDF2_PREFIX)) {
            hashPassword(password, salt)
        } else {
            legacySha256(password, salt)
        }
        return MessageDigest.isEqual(
            actualHash.toByteArray(Charsets.UTF_8),
            expectedHash.toByteArray(Charsets.UTF_8)
        )
    }

    fun isValidMobile(mobile: String): Boolean = INDIAN_MOBILE_REGEX.matches(mobile.trim())

    fun validateAuthenticMobile(mobile: String): String? {
        val clean = mobile.trim()
        if (clean.isEmpty()) return "Mobile number is required."
        if (!INDIAN_MOBILE_REGEX.matches(clean)) {
            return "Enter a valid 10-digit Indian mobile number starting with 6–9."
        }
        if (clean.toSet().size == 1 || clean in BLOCKED_MOBILE_PATTERNS) {
            return "Enter a real mobile number (placeholder numbers are not allowed)."
        }
        return null
    }

    fun isValidEmail(email: String): Boolean =
        email.isNotBlank() && Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()

    fun validateAuthenticEmail(email: String, label: String = "Email"): String? {
        val clean = email.trim().lowercase()
        if (clean.isEmpty()) return "$label is required."
        if (!Patterns.EMAIL_ADDRESS.matcher(clean).matches() || clean.contains("..")) {
            return "Enter a valid $label."
        }
        val parts = clean.split("@")
        if (parts.size != 2) return "Enter a valid $label."
        val (local, domain) = parts
        if (local.startsWith(".") || local.endsWith(".") || local.length < 2) {
            return "Enter a valid $label."
        }
        val domainLabels = domain.split(".")
        if (domainLabels.size < 2 || domainLabels.any { it.isBlank() } || !EMAIL_TLD_REGEX.matches(domainLabels.last())) {
            return "Enter a valid domain for $label."
        }
        if (domain in BLOCKED_EMAIL_DOMAINS) {
            return "Disposable or placeholder email domains are not allowed for $label."
        }
        return null
    }

    fun validateCompanyName(name: String): String? {
        val clean = name.trim()
        if (clean.isEmpty()) return "Company name is required."
        if (clean.length < 3) return "Enter your registered company name (at least 3 characters)."
        if (clean.length > 120) return "Company name must be under 120 characters."
        val letters = clean.filter { it.isLetter() }
        if (letters.length < 2 || !clean.first().isLetterOrDigit()) {
            return "Enter a genuine company name containing letters."
        }
        if (clean.lowercase() in BLOCKED_COMPANY_NAMES || letters.lowercase().toSet().size == 1) {
            return "Enter your real registered company name (placeholder values are not allowed)."
        }
        return null
    }

    fun normalizeGst(gst: String): String =
        gst.replace(Regex("[\\s-]"), "").uppercase()

    private fun computeGstCheckDigit(first14: String): Char {
        var sum = 0
        for (i in 0 until 14) {
            val codePoint = GST_CHARSET.indexOf(first14[i])
            if (codePoint < 0) return '?'
            val factor = if (i % 2 == 0) 1 else 2
            val product = codePoint * factor
            sum += (product / 36) + (product % 36)
        }
        val checkCodePoint = (36 - (sum % 36)) % 36
        return GST_CHARSET[checkCodePoint]
    }

    fun verifyGstNumber(gst: String): GstVerificationResult {
        val normalized = normalizeGst(gst)
        if (normalized.isEmpty()) {
            return GstVerificationResult(false, normalized, error = "GST Registration No. is required.")
        }
        if (normalized.length != 15 || !GST_NUMBER_REGEX.matches(normalized)) {
            return GstVerificationResult(
                false,
                normalized,
                error = "Enter a valid 15-character GSTIN format (e.g. 07AABCT1234F1ZS)."
            )
        }
        val stateCode = normalized.substring(0, 2)
        val stateName = GST_STATE_CODES[stateCode]
            ?: return GstVerificationResult(
                false,
                normalized,
                stateCode = stateCode,
                error = "Invalid Indian GST state code ($stateCode)."
            )
        val panEntityChar = normalized[5]
        val entityType = PAN_ENTITY_TYPES[panEntityChar]
            ?: return GstVerificationResult(
                false,
                normalized,
                stateCode = stateCode,
                stateName = stateName,
                error = "Invalid PAN entity type character '$panEntityChar' in GSTIN."
            )
        val expectedCheck = computeGstCheckDigit(normalized.substring(0, 14))
        if (normalized[14] != expectedCheck) {
            return GstVerificationResult(
                false,
                normalized,
                stateCode = stateCode,
                stateName = stateName,
                entityType = entityType,
                pan = normalized.substring(2, 12),
                checksumValid = false,
                error = "Invalid GSTIN checksum — verify the 15th character."
            )
        }
        return GstVerificationResult(
            isValid = true,
            normalized = normalized,
            stateCode = stateCode,
            stateName = stateName,
            entityType = entityType,
            pan = normalized.substring(2, 12),
            checksumValid = true
        )
    }

    fun isValidGstNumber(gst: String): Boolean = verifyGstNumber(gst).isValid

    fun validateGstError(gst: String): String? = verifyGstNumber(gst).error

    fun evaluatePasswordStrength(password: String): PasswordStrengthResult {
        val hasMinLength = password.length >= 8
        val hasUpper = password.any { it.isUpperCase() }
        val hasLower = password.any { it.isLowerCase() }
        val hasDigit = password.any { it.isDigit() }
        val hasSpecial = password.any { !it.isLetterOrDigit() && !it.isWhitespace() }
        val lower = password.lowercase()
        val isCommonWeak = WEAK_PASSWORD_FRAGMENTS.any { lower.contains(it) } ||
            (password.isNotEmpty() && password.toSet().size == 1)
        val score = listOf(hasMinLength, hasUpper, hasLower, hasDigit, hasSpecial).count { it }
            .let { if (isCommonWeak && it > 2) it - 2 else it }
            .coerceIn(0, 5)
        val error = when {
            password.isEmpty() -> "Password is required."
            !hasMinLength -> "Password must be at least 8 characters."
            !hasUpper -> "Include at least one uppercase letter (A–Z)."
            !hasLower -> "Include at least one lowercase letter (a–z)."
            !hasDigit -> "Include at least one number (0–9)."
            !hasSpecial -> "Include at least one symbol (e.g. @, #, !, $)."
            isCommonWeak -> "Choose a stronger password without common words or sequences."
            else -> null
        }
        val label = when {
            password.isEmpty() -> ""
            score <= 2 -> "Weak"
            score == 3 -> "Fair"
            score == 4 -> "Good"
            isCommonWeak -> "Weak"
            else -> "Strong"
        }
        return PasswordStrengthResult(
            isValid = error == null,
            score = score,
            label = label,
            hasMinLength = hasMinLength,
            hasUpper = hasUpper,
            hasLower = hasLower,
            hasDigit = hasDigit,
            hasSpecial = hasSpecial,
            notCommonWeak = !isCommonWeak,
            error = error
        )
    }

    fun validatePasswordError(password: String): String? = evaluatePasswordStrength(password).error

    fun isValidVehicleNumber(regNo: String): Boolean {
        val normalized = regNo.replace(Regex("[\\s-]"), "").uppercase()
        return VEHICLE_REG_REGEX.matches(normalized)
    }

    fun normalizeVehicleNumber(regNo: String): String =
        regNo.replace(Regex("[\\s-]"), "").uppercase()

    fun maskMobile(mobile: String): String {
        val clean = mobile.trim()
        return if (clean.length >= 10) "XXXXXX${clean.takeLast(4)}" else clean
    }

    fun copyToPrivateStorage(
        context: Context,
        uri: Uri,
        docType: String
    ): Result<SavedDocumentFile> {
        return runCatching {
            val resolver = context.contentResolver
            val mimeType = resolver.getType(uri)?.lowercase() ?: "image/jpeg"
            if (mimeType !in ALLOWED_MIME_TYPES) {
                throw IllegalArgumentException("Unsupported format. Upload JPG, PNG, or WEBP only.")
            }

            val privateDir = File(context.filesDir, "private_docs").apply {
                if (!exists()) mkdirs()
            }
            val extension = when (mimeType) {
                "image/png" -> "png"
                "image/webp" -> "webp"
                else -> "jpg"
            }
            val safeDocType = docType.lowercase().replace(SAFE_PREFIX_REGEX, "_").ifBlank { "doc" }
            val fileName = "${safeDocType}_${UUID.randomUUID().toString().take(8)}.$extension"
            val destFile = File(privateDir, fileName)
            val privateRoot = privateDir.canonicalPath + File.separator
            if (!destFile.canonicalPath.startsWith(privateRoot)) {
                throw SecurityException("Invalid destination file path.")
            }

            var totalBytes = 0L
            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    val buffer = ByteArray(8192)
                    var read: Int
                    while (input.read(buffer).also { read = it } != -1) {
                        totalBytes += read
                        if (totalBytes > MAX_FILE_SIZE_BYTES) {
                            destFile.delete()
                            throw IllegalArgumentException("File exceeds 5 MB limit. Please upload a smaller image.")
                        }
                        output.write(buffer, 0, read)
                    }
                }
            } ?: throw IllegalStateException("Unable to read selected image file.")

            if (totalBytes <= 0L) {
                destFile.delete()
                throw IllegalArgumentException("Selected file is empty. Please choose a valid image.")
            }

            // Reject spoofed non-image files by checking image header dimensions
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(destFile.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                destFile.delete()
                throw IllegalArgumentException("File is not a valid image. Upload JPG, PNG, or WEBP only.")
            }

            SavedDocumentFile(
                localPath = destFile.absolutePath,
                fileName = fileName,
                mimeType = mimeType,
                sizeBytes = totalBytes
            )
        }
    }

    fun createCameraTempFile(context: Context, prefix: String): File {
        val dir = File(context.cacheDir, "camera").apply {
            if (!exists()) mkdirs()
        }
        return File(dir, "${prefix}_${System.currentTimeMillis()}.jpg")
    }

    fun generateApplicationReference(): String {
        val randomPart = UUID.randomUUID().toString().replace("-", "").take(6).uppercase()
        return "TB-DRV-$randomPart"
    }

    fun generateBookingReference(): String {
        val randomPart = UUID.randomUUID().toString().replace("-", "").take(6).uppercase()
        return "TB-FTL-$randomPart"
    }
}

data class SavedDocumentFile(
    val localPath: String,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long
)

data class GstVerificationResult(
    val isValid: Boolean,
    val normalized: String,
    val stateCode: String = "",
    val stateName: String = "",
    val entityType: String = "",
    val pan: String = "",
    val checksumValid: Boolean = false,
    val error: String? = null
)

data class PasswordStrengthResult(
    val isValid: Boolean,
    val score: Int,
    val label: String,
    val hasMinLength: Boolean,
    val hasUpper: Boolean,
    val hasLower: Boolean,
    val hasDigit: Boolean,
    val hasSpecial: Boolean,
    val notCommonWeak: Boolean,
    val error: String? = null
)
