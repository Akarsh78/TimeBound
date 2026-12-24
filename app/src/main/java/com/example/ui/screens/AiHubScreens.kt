package com.example.ui.screens

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GppGood
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.firebase.AiAssistantRepository
import com.example.firebase.CargoDecisionResult
import com.example.firebase.CloudChatMessage
import com.example.firebase.CloudDecisionCheck
import com.example.firebase.CloudDocAnalysis
import com.example.firebase.CloudRepository
import com.example.firebase.GoogleSignInButton
import com.example.firebase.MAX_INLINE_DOC_BYTES
import com.example.ui.components.TimeboundLogo
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.TimeboundAmber
import com.example.ui.theme.TimeboundAmberBg
import com.example.ui.theme.TimeboundBlue
import com.example.ui.theme.TimeboundBlueDeep
import com.example.ui.theme.TimeboundBorder
import com.example.ui.theme.TimeboundCanvas
import com.example.ui.theme.TimeboundGreen
import com.example.ui.theme.TimeboundGreenBg
import com.example.ui.theme.TimeboundInk
import com.example.ui.theme.TimeboundNavy
import com.example.ui.theme.TimeboundRed
import com.example.ui.theme.TimeboundRedBg
import com.example.ui.theme.TimeboundSkyBanner
import com.example.ui.theme.TimeboundSkyPill
import com.example.ui.theme.TimeboundTextMuted
import com.example.ui.theme.TimeboundTextPrimary
import com.example.ui.theme.TimeboundTextSecondary
import com.example.ui.theme.TimeboundWhite
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val AI_HUB_TAG = "AiHubViewModel"

sealed interface AiRunState {
    data object Idle : AiRunState
    data object Loading : AiRunState
    data class Streaming(val text: String) : AiRunState
    data class Error(val message: String) : AiRunState
}

class AiHubViewModel(
    private val userId: String,
    private val cloudRepository: CloudRepository,
    private val aiRepository: AiAssistantRepository
) : ViewModel() {

    val chatMessages: StateFlow<List<CloudChatMessage>> = cloudRepository.observeChatMessages(userId)
        .catch { e ->
            Log.e(AI_HUB_TAG, "Chat listener error", e)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val docAnalyses: StateFlow<List<CloudDocAnalysis>> = cloudRepository.observeDocAnalyses(userId)
        .catch { e ->
            Log.e(AI_HUB_TAG, "Doc analyses listener error", e)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val decisionChecks: StateFlow<List<CloudDecisionCheck>> = cloudRepository.observeDecisionChecks(userId)
        .catch { e ->
            Log.e(AI_HUB_TAG, "Decision checks listener error", e)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _chatState = MutableStateFlow<AiRunState>(AiRunState.Idle)
    val chatState: StateFlow<AiRunState> = _chatState.asStateFlow()

    private val _docState = MutableStateFlow<AiRunState>(AiRunState.Idle)
    val docState: StateFlow<AiRunState> = _docState.asStateFlow()

    private val _latestDocResult = MutableStateFlow<Pair<String, String>?>(null)
    val latestDocResult: StateFlow<Pair<String, String>?> = _latestDocResult.asStateFlow()

    private val _decisionState = MutableStateFlow<AiRunState>(AiRunState.Idle)
    val decisionState: StateFlow<AiRunState> = _decisionState.asStateFlow()

    private val _latestDecision = MutableStateFlow<CargoDecisionResult?>(null)
    val latestDecision: StateFlow<CargoDecisionResult?> = _latestDecision.asStateFlow()

    fun sendChat(prompt: String, fastMode: Boolean) {
        val clean = prompt.trim()
        if (clean.isEmpty() || _chatState.value is AiRunState.Loading || _chatState.value is AiRunState.Streaming) return
        viewModelScope.launch {
            _chatState.value = AiRunState.Loading
            val currentHistory = chatMessages.value
            val chosenModel = if (fastMode) "gemini-3.5-flash-lite" else "gemini-4-hydrogen"
            cloudRepository.saveChatMessage("user", clean, chosenModel)
            try {
                val res = aiRepository.streamChatReply(
                    history = currentHistory,
                    userMessage = clean,
                    fastMode = fastMode
                ) { partial ->
                    _chatState.value = AiRunState.Streaming(partial)
                }
                if (res.value.isNotBlank()) {
                    cloudRepository.saveChatMessage("model", res.value, res.modelUsed)
                    _chatState.value = AiRunState.Idle
                } else {
                    _chatState.value = AiRunState.Error("Gemini returned an empty reply. Please try again.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(AI_HUB_TAG, "Chat timed out", e)
                _chatState.value = AiRunState.Error("Request timed out. Try switching to Fast mode or retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(AI_HUB_TAG, "Chat error", e)
                _chatState.value = AiRunState.Error(e.localizedMessage ?: "Unable to reach AI advisor.")
            }
        }
    }

    fun analyzeDocument(
        context: Context,
        uri: Uri,
        fileName: String,
        mimeType: String,
        question: String
    ) {
        if (_docState.value is AiRunState.Loading || _docState.value is AiRunState.Streaming) return
        viewModelScope.launch {
            _docState.value = AiRunState.Loading
            _latestDocResult.value = null
            try {
                val bytes = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        val out = java.io.ByteArrayOutputStream()
                        val buf = ByteArray(16 * 1024)
                        var total = 0
                        while (true) {
                            val read = stream.read(buf)
                            if (read <= 0) break
                            total += read
                            if (total > MAX_INLINE_DOC_BYTES) {
                                throw IllegalArgumentException("File exceeds 19 MB limit. Please select a smaller document.")
                            }
                            out.write(buf, 0, read)
                        }
                        out.toByteArray()
                    } ?: throw IllegalStateException("Could not read selected file.")
                }
                val res = aiRepository.streamDocumentAnalysis(
                    fileBytes = bytes,
                    mimeType = mimeType,
                    fileName = fileName,
                    question = question
                ) { partial ->
                    _docState.value = AiRunState.Streaming(partial)
                }
                if (res.value.isNotBlank()) {
                    _latestDocResult.value = fileName to res.value
                    cloudRepository.saveDocAnalysis(
                        fileName = fileName,
                        mimeType = mimeType,
                        question = question.ifBlank { null },
                        summary = res.value,
                        extractedData = null,
                        modelName = res.modelUsed
                    )
                    _docState.value = AiRunState.Idle
                } else {
                    _docState.value = AiRunState.Error("No analysis was returned for this document.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(AI_HUB_TAG, "Doc analysis timed out", e)
                _docState.value = AiRunState.Error("Document analysis timed out. Please retry with a smaller file.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(AI_HUB_TAG, "Doc analysis failed", e)
                _docState.value = AiRunState.Error(e.localizedMessage ?: "Failed to analyze document.")
            }
        }
    }

    fun runDecisionCheck(cargoDescription: String, originCity: String, destCity: String) {
        val cargo = cargoDescription.trim()
        if (cargo.isEmpty() || _decisionState.value is AiRunState.Loading) return
        viewModelScope.launch {
            _decisionState.value = AiRunState.Loading
            _latestDecision.value = null
            try {
                val res = aiRepository.evaluateCargoDecision(
                    cargoDescription = cargo,
                    originCity = originCity,
                    destCity = destCity
                )
                _latestDecision.value = res.value
                cloudRepository.saveDecisionCheck(
                    cargoDescription = cargo,
                    originCity = originCity,
                    destCity = destCity,
                    allowed = res.value.allowed,
                    decision = res.value.decision,
                    riskScore = res.value.riskScore,
                    recommendedVehicle = res.value.recommendedVehicle,
                    reasoning = res.value.reasoning
                )
                _decisionState.value = AiRunState.Idle
            } catch (e: TimeoutCancellationException) {
                Log.e(AI_HUB_TAG, "Decision check timed out", e)
                _decisionState.value = AiRunState.Error("Compliance check timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(AI_HUB_TAG, "Decision check failed", e)
                _decisionState.value = AiRunState.Error(e.localizedMessage ?: "Compliance evaluation failed.")
            }
        }
    }
}

@Composable
fun AiHubScreen(
    userId: String,
    cloudRepository: CloudRepository,
    aiRepository: AiAssistantRepository
) {
    val vm: AiHubViewModel = viewModel(
        key = "ai_hub_$userId",
        factory = viewModelFactory {
            initializer {
                AiHubViewModel(userId, cloudRepository, aiRepository)
            }
        }
    )

    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Chat", "Docs", "Decide")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TimeboundCanvas)
            .windowInsetsPadding(WindowInsets.statusBars)
    ) {
        Surface(color = TimeboundWhite, shadowElevation = 1.dp) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(TimeboundSkyPill),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "TIME BOUND AI",
                            tint = TimeboundBlueDeep,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "TIME BOUND AI Copilot",
                            style = MaterialTheme.typography.titleLarge.copy(
                                color = TimeboundNavy,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            text = "Cloud-synced advisor • Docs • Freight score",
                            style = MaterialTheme.typography.labelSmall.copy(color = TimeboundTextSecondary)
                        )
                    }
                }

                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = TimeboundWhite,
                    contentColor = TimeboundBlueDeep,
                    indicator = { positions ->
                        if (selectedTab < positions.size) {
                            TabRowDefaults.SecondaryIndicator(
                                modifier = Modifier.tabIndicatorOffset(positions[selectedTab]),
                                color = TimeboundBlue
                            )
                        }
                    }
                ) {
                    tabs.forEachIndexed { idx, label ->
                        Tab(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            text = {
                                Text(
                                    label,
                                    fontWeight = if (selectedTab == idx) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            modifier = Modifier.testTag("ai_tab_${label.lowercase()}")
                        )
                    }
                }
            }
        }

        when (selectedTab) {
            0 -> AiChatTab(vm)
            1 -> AiDocsTab(vm)
            else -> AiDecideTab(vm)
        }
    }
}

@Composable
fun AiCloudConnectCard(
    onConnected: () -> Unit
) {
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TimeboundCanvas)
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = TimeboundWhite,
            border = BorderStroke(1.dp, TimeboundBorder),
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TimeboundLogo(height = 44.dp)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Connect Google for Cloud AI & Sync",
                    style = MaterialTheme.typography.titleLarge.copy(
                        color = TimeboundNavy,
                        fontWeight = FontWeight.Bold
                    )
                )
                Text(
                    text = "You are signed in with your TIME BOUND account. Connect Google once to sync trips to the cloud and unlock AI chat, document analysis, and cargo scoring.",
                    style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary)
                )
                GoogleSignInButton(
                    label = "Connect Google Account",
                    onAuthSuccess = {
                        errorMsg = null
                        onConnected()
                    },
                    onAuthError = { msg -> errorMsg = msg }
                )
                if (!errorMsg.isNullOrBlank()) {
                    Text(
                        text = errorMsg!!,
                        style = MaterialTheme.typography.bodySmall.copy(color = TimeboundRed)
                    )
                }
            }
        }
    }
}

@Composable
private fun AiChatTab(vm: AiHubViewModel) {
    val messages by vm.chatMessages.collectAsStateWithLifecycle()
    val state by vm.chatState.collectAsStateWithLifecycle()
    var input by remember { mutableStateOf("") }
    var fastMode by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, state) {
        val total = messages.size + if (state is AiRunState.Streaming || state is AiRunState.Loading) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Model selector row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = !fastMode,
                onClick = { fastMode = false },
                label = { Text("Balanced") },
                leadingIcon = { Icon(Icons.Rounded.Psychology, contentDescription = null, modifier = Modifier.size(16.dp)) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = TimeboundSkyBanner,
                    selectedLabelColor = TimeboundBlueDeep
                ),
                modifier = Modifier.testTag("ai_mode_balanced")
            )
            FilterChip(
                selected = fastMode,
                onClick = { fastMode = true },
                label = { Text("Fast") },
                leadingIcon = { Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(16.dp)) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = TimeboundSkyBanner,
                    selectedLabelColor = TimeboundBlueDeep
                ),
                modifier = Modifier.testTag("ai_mode_fast")
            )
        }

        if (state is AiRunState.Error) {
            AiErrorBanner((state as AiRunState.Error).message, Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (messages.isEmpty() && state is AiRunState.Idle) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = TimeboundWhite,
                        border = BorderStroke(1.dp, TimeboundBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                "Ask your freight advisor",
                                style = MaterialTheme.typography.titleMedium.copy(color = TimeboundNavy)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                "Get instant truck recommendations, route planning tips, e-Way bill rules, or driver KYC checklists.",
                                style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            val starters = listOf(
                                "Which truck fits 8 tons of FMCG from Noida to Lucknow?",
                                "Documents needed for an e-Way bill over ₹50,000?",
                                "How to reduce detention charges at unloading docks?"
                            )
                            starters.forEach { starter ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = TimeboundSkyPill,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp)
                                        .clickable { vm.sendChat(starter, fastMode) }
                                ) {
                                    Text(
                                        starter,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = TimeboundBlueDeep,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            items(messages, key = { it.id.ifBlank { "${it.sender}_${it.text.hashCode()}" } }) { msg ->
                ChatBubble(isUser = msg.sender != "model", text = msg.text, modelTag = if (msg.sender == "model") msg.modelName else null)
            }

            when (val s = state) {
                is AiRunState.Loading -> {
                    item {
                        Row(
                            modifier = Modifier.padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = TimeboundBlue)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Thinking…", style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary))
                        }
                    }
                }
                is AiRunState.Streaming -> {
                    item {
                        ChatBubble(isUser = false, text = s.text, modelTag = "streaming…")
                    }
                }
                else -> Unit
            }
        }

        Surface(color = TimeboundWhite, shadowElevation = 2.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = { Text("Ask about routes, trucks, KYC…", maxLines = 1) },
                    maxLines = 3,
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = TimeboundBlue,
                        unfocusedBorderColor = TimeboundBorder
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_chat_input")
                )
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(
                    onClick = {
                        val msg = input
                        input = ""
                        vm.sendChat(msg, fastMode)
                    },
                    enabled = input.isNotBlank() && state !is AiRunState.Loading && state !is AiRunState.Streaming,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (input.isNotBlank()) TimeboundInk else TimeboundBorder)
                        .testTag("ai_chat_send_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Send message",
                        tint = TimeboundWhite,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatBubble(isUser: Boolean, text: String, modelTag: String?) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp
            ),
            color = if (isUser) TimeboundNavy else TimeboundWhite,
            border = if (isUser) null else BorderStroke(1.dp, TimeboundBorder),
            modifier = Modifier.padding(
                start = if (isUser) 40.dp else 0.dp,
                end = if (isUser) 0.dp else 28.dp
            )
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = if (isUser) TimeboundWhite else TimeboundTextPrimary
                    )
                )
                if (!modelTag.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = modelTag,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = TimeboundTextMuted,
                            fontFamily = JetBrainsMono
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun AiDocsTab(vm: AiHubViewModel) {
    val context = LocalContext.current
    val analyses by vm.docAnalyses.collectAsStateWithLifecycle()
    val state by vm.docState.collectAsStateWithLifecycle()
    val latest by vm.latestDocResult.collectAsStateWithLifecycle()

    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var selectedName by remember { mutableStateOf("") }
    var selectedMime by remember { mutableStateOf("application/pdf") }
    var question by remember { mutableStateOf("") }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            selectedUri = uri
            selectedMime = context.contentResolver.getType(uri) ?: "application/pdf"
            selectedName = resolveFileName(context, uri)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = TimeboundWhite,
            border = BorderStroke(1.dp, TimeboundBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Analyze LRs, Invoices, e-Way Bills & KYC Docs",
                    style = MaterialTheme.typography.titleMedium.copy(color = TimeboundNavy, fontWeight = FontWeight.Bold)
                )
                Text(
                    "Upload a PDF, image, or text file (under 19 MB) for instant summaries and key field extraction.",
                    style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary)
                )

                OutlinedButton(
                    onClick = {
                        picker.launch(arrayOf("application/pdf", "image/*", "text/plain"))
                    },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, TimeboundBlue),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("ai_doc_pick_btn")
                ) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = null, tint = TimeboundBlueDeep)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (selectedName.isBlank()) "Select PDF, Image or Text File" else selectedName,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = TimeboundBlueDeep
                    )
                }

                OutlinedTextField(
                    value = question,
                    onValueChange = { question = it },
                    label = { Text("Optional question about this file") },
                    placeholder = { Text("e.g., Extract GSTIN, total amount & consignee") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_doc_question_input")
                )

                Button(
                    onClick = {
                        val uri = selectedUri ?: return@Button
                        vm.analyzeDocument(context, uri, selectedName, selectedMime, question)
                    },
                    enabled = selectedUri != null && state !is AiRunState.Loading && state !is AiRunState.Streaming,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = TimeboundInk),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("ai_doc_analyze_btn")
                ) {
                    if (state is AiRunState.Loading) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = TimeboundWhite, strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Analyzing…", color = TimeboundWhite)
                    } else {
                        Icon(Icons.Rounded.Description, contentDescription = null, tint = TimeboundWhite, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Analyze Document", color = TimeboundWhite, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (state is AiRunState.Error) {
            AiErrorBanner((state as AiRunState.Error).message)
        }

        if (state is AiRunState.Streaming) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = TimeboundWhite,
                border = BorderStroke(1.dp, TimeboundBlue),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Live Analysis", style = MaterialTheme.typography.labelLarge.copy(color = TimeboundBlueDeep))
                    Spacer(modifier = Modifier.height(6.dp))
                    Text((state as AiRunState.Streaming).text, style = MaterialTheme.typography.bodyMedium)
                }
            }
        } else if (latest != null) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = TimeboundWhite,
                border = BorderStroke(1.dp, TimeboundGreen),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(latest!!.first, style = MaterialTheme.typography.titleSmall.copy(color = TimeboundNavy, fontWeight = FontWeight.Bold))
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(latest!!.second, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        if (analyses.isNotEmpty()) {
            Text("Saved Cloud Analyses", style = MaterialTheme.typography.titleSmall.copy(color = TimeboundNavy))
            analyses.take(8).forEach { doc ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = TimeboundWhite,
                    border = BorderStroke(1.dp, TimeboundBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(doc.fileName, fontWeight = FontWeight.SemiBold, color = TimeboundTextPrimary)
                        if (doc.question.isNotBlank()) {
                            Text("Q: ${doc.question}", style = MaterialTheme.typography.labelSmall.copy(color = TimeboundBlueDeep))
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            doc.summary,
                            style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary),
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AiDecideTab(vm: AiHubViewModel) {
    val history by vm.decisionChecks.collectAsStateWithLifecycle()
    val state by vm.decisionState.collectAsStateWithLifecycle()
    val latest by vm.latestDecision.collectAsStateWithLifecycle()

    var cargo by remember { mutableStateOf("") }
    var origin by remember { mutableStateOf("Gautam Buddha Nagar") }
    var dest by remember { mutableStateOf("Lucknow") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = TimeboundWhite,
            border = BorderStroke(1.dp, TimeboundBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Cargo Compliance & Truck Match",
                    style = MaterialTheme.typography.titleMedium.copy(color = TimeboundNavy, fontWeight = FontWeight.Bold)
                )
                Text(
                    "Runs a structured Gemini risk score (0–100), compliance decision, and vehicle match saved to your account.",
                    style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary)
                )

                OutlinedTextField(
                    value = cargo,
                    onValueChange = { cargo = it },
                    label = { Text("Describe cargo & weight") },
                    placeholder = { Text("e.g., 10 tons packaged biscuits or 500L diesel drums") },
                    minLines = 2,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_decide_cargo_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = origin,
                        onValueChange = { origin = it },
                        label = { Text("Origin") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = dest,
                        onValueChange = { dest = it },
                        label = { Text("Destination") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val samples = listOf(
                        "6 tons packed textiles",
                        "4 tons cold-chain vaccines",
                        "12 drums flammable solvent"
                    )
                    items(samples) { sample ->
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = TimeboundSkyPill,
                            modifier = Modifier.clickable { cargo = sample }
                        ) {
                            Text(
                                sample,
                                style = MaterialTheme.typography.labelSmall.copy(color = TimeboundBlueDeep),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                Button(
                    onClick = { vm.runDecisionCheck(cargo, origin, dest) },
                    enabled = cargo.isNotBlank() && state !is AiRunState.Loading,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = TimeboundInk),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("ai_decide_run_btn")
                ) {
                    if (state is AiRunState.Loading) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = TimeboundWhite, strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Scoring…", color = TimeboundWhite)
                    } else {
                        Icon(Icons.Rounded.GppGood, contentDescription = null, tint = TimeboundWhite, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Run Compliance Score", color = TimeboundWhite, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (state is AiRunState.Error) {
            AiErrorBanner((state as AiRunState.Error).message)
        }

        if (latest != null) {
            DecisionResultCard(
                decision = latest!!.decision,
                riskScore = latest!!.riskScore,
                recommendedVehicle = latest!!.recommendedVehicle,
                reasoning = latest!!.reasoning,
                title = "Latest Compliance Decision"
            )
        }

        if (history.isNotEmpty()) {
            Text("Recent Checks", style = MaterialTheme.typography.titleSmall.copy(color = TimeboundNavy))
            history.take(8).forEach { item ->
                DecisionResultCard(
                    decision = item.decision,
                    riskScore = item.riskScore.toInt(),
                    recommendedVehicle = item.recommendedVehicle,
                    reasoning = "${item.cargoDescription}\n${item.reasoning}",
                    title = listOf(item.originCity, item.destCity).filter { it.isNotBlank() }.joinToString(" → ").ifBlank { "Freight Check" }
                )
            }
        }
    }
}

@Composable
private fun DecisionResultCard(
    decision: String,
    riskScore: Int,
    recommendedVehicle: String,
    reasoning: String,
    title: String
) {
    val (bg, fg, icon) = when (decision) {
        "APPROVED" -> Triple(TimeboundGreenBg, TimeboundGreen, Icons.Rounded.CheckCircle)
        "RESTRICTED" -> Triple(TimeboundRedBg, TimeboundRed, Icons.Rounded.Warning)
        else -> Triple(TimeboundAmberBg, Color(0xFFB45309), Icons.Rounded.Shield)
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = TimeboundWhite,
        border = BorderStroke(1.dp, TimeboundBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(title, style = MaterialTheme.typography.titleSmall.copy(color = TimeboundNavy, fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f))
                Surface(shape = RoundedCornerShape(999.dp), color = bg) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(decision, style = MaterialTheme.typography.labelSmall.copy(color = fg, fontWeight = FontWeight.Bold))
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Risk Score", style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary))
                Text(
                    "$riskScore / 100",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = JetBrainsMono,
                        color = fg,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
            LinearProgressIndicator(
                progress = { (riskScore / 100f).coerceIn(0f, 1f) },
                color = fg,
                trackColor = TimeboundBorder,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp))
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.LocalShipping, contentDescription = null, tint = TimeboundBlueDeep, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    "Recommended: $recommendedVehicle",
                    style = MaterialTheme.typography.labelLarge.copy(color = TimeboundBlueDeep)
                )
            }

            HorizontalDivider(color = TimeboundBorder)
            Text(reasoning, style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextPrimary))
        }
    }
}

@Composable
private fun AiErrorBanner(message: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TimeboundRedBg,
        border = BorderStroke(1.dp, TimeboundRed.copy(alpha = 0.3f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = TimeboundRed, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(message, style = MaterialTheme.typography.bodySmall.copy(color = TimeboundRed))
        }
    }
}

private fun resolveFileName(context: Context, uri: Uri): String {
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) return cursor.getString(idx)
            }
        }
    }
    return uri.lastPathSegment?.substringAfterLast('/') ?: "document"
}
