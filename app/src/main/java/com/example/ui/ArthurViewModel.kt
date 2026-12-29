package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.GeminiImageGenProvider
import com.example.data.ai.GeminiOnlineProvider
import com.example.data.ai.HybridRouterPolicy
import com.example.data.ai.ImageGenProvider
import com.example.data.ai.ImageGenResult
import com.example.data.ai.OfflineIntentProvider
import com.example.data.ai.OfflineResult
import com.example.data.ai.OnlineProvider
import com.example.data.ai.RouteTarget
import com.example.data.ai.StreamChunk
import com.example.data.memory.ArthurDatabase
import com.example.data.memory.ChatMessageEntity
import com.example.data.memory.MemoryCategory
import com.example.data.memory.MemoryEntry
import com.example.data.memory.MemoryRepository
import com.example.data.memory.ScoredMemory
import com.example.data.prefs.ArthurPreferencesRepository
import com.example.data.prefs.ArthurSettings
import com.example.data.prefs.AssistantLanguage
import com.example.data.prefs.PerformanceProfile
import com.example.data.prefs.RoutingMode
import com.example.data.prefs.VoiceTuning
import com.example.security.PasswordVault
import com.example.security.PromptGuardrail
import com.example.security.VaultCredential
import com.example.services.DeviceGuardrails
import com.example.services.DeviceTelemetry
import com.example.services.PrivilegeCapability
import com.example.voice.VoiceEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "ArthurViewModel"

sealed interface ImageGenUiState {
    data object Idle : ImageGenUiState
    data object Loading : ImageGenUiState
    data class Success(val bitmap: Bitmap, val prompt: String, val modelName: String) : ImageGenUiState
    data class Error(val message: String) : ImageGenUiState
}

data class StreamingMessage(
    val text: String,
    val badge: String,
    val citedTitles: List<String> = emptyList()
)

class ArthurViewModel(application: Application) : AndroidViewModel(application) {

    private val db = ArthurDatabase.getInstance(application)
    private val memoryRepository = MemoryRepository(db.memoryDao(), db.chatDao())
    private val prefsRepository = ArthurPreferencesRepository(application)
    private val onlineProvider: OnlineProvider = GeminiOnlineProvider()
    private val offlineProvider = OfflineIntentProvider(application)
    private val imageGenProvider: ImageGenProvider = GeminiImageGenProvider()
    private val vault = PasswordVault(application)
    val voiceEngine = VoiceEngine(application)

    val settings: StateFlow<ArthurSettings> = prefsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ArthurSettings())

    val memories: StateFlow<List<MemoryEntry>> = memoryRepository.allMemories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val messages: StateFlow<List<ChatMessageEntity>> = memoryRepository.allMessages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    private val _streamingMessage = MutableStateFlow<StreamingMessage?>(null)
    val streamingMessage: StateFlow<StreamingMessage?> = _streamingMessage.asStateFlow()

    private val _lastLiveReply = MutableStateFlow("")
    val lastLiveReply: StateFlow<String> = _lastLiveReply.asStateFlow()

    private val _liveError = MutableStateFlow<String?>(null)
    val liveError: StateFlow<String?> = _liveError.asStateFlow()

    private val _searchResults = MutableStateFlow<List<ScoredMemory>>(emptyList())
    val searchResults: StateFlow<List<ScoredMemory>> = _searchResults.asStateFlow()

    private val _imageGenState = MutableStateFlow<ImageGenUiState>(ImageGenUiState.Idle)
    val imageGenState: StateFlow<ImageGenUiState> = _imageGenState.asStateFlow()

    private val _telemetry = MutableStateFlow(DeviceGuardrails.readTelemetry(application))
    val telemetry: StateFlow<DeviceTelemetry> = _telemetry.asStateFlow()

    private val _privilegeCap = MutableStateFlow(DeviceGuardrails.checkPrivilegedCapabilities(application))
    val privilegeCap: StateFlow<PrivilegeCapability> = _privilegeCap.asStateFlow()

    private val _isVaultUnlocked = MutableStateFlow(false)
    val isVaultUnlocked: StateFlow<Boolean> = _isVaultUnlocked.asStateFlow()

    private val _vaultEntries = MutableStateFlow<List<VaultCredential>>(emptyList())
    val vaultEntries: StateFlow<List<VaultCredential>> = _vaultEntries.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private var activeGenerationJob: Job? = null

    fun refreshDeviceTelemetry() {
        val ctx = getApplication<Application>()
        _telemetry.value = DeviceGuardrails.readTelemetry(ctx)
        _privilegeCap.value = DeviceGuardrails.checkPrivilegedCapabilities(ctx)
    }

    fun sendMessage(rawPrompt: String, speakReply: Boolean = false) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty() || _isGenerating.value) return

        // Hard security boundary: never send raw passwords/secrets to LLM prompts
        if (PromptGuardrail.containsPotentialSecret(prompt)) {
            viewModelScope.launch {
                memoryRepository.saveChatMessage(
                    role = "model",
                    content = PromptGuardrail.warningMessage(),
                    sourceBadge = "Security Boundary",
                    isError = true
                )
            }
            return
        }

        activeGenerationJob?.cancel()
        activeGenerationJob = viewModelScope.launch {
            _isGenerating.value = true
            _liveError.value = null
            val currentSettings = settings.value
            val lang = currentSettings.language

            try {
                // Persist user message immediately so there is no silent loss
                memoryRepository.saveChatMessage(
                    role = "user",
                    content = prompt,
                    languageCode = lang.shortCode.lowercase()
                )

                // Retrieve hybrid local memory context (strictly non-secret notes/preferences)
                val contextMemories = memoryRepository.getContextMemories(prompt, limit = 5)
                val citedTitles = contextMemories.map { it.title }
                val citedIds = contextMemories.map { it.id }

                val isOnline = DeviceGuardrails.isNetworkOnline(getApplication())
                refreshDeviceTelemetry()

                val isLocalIntent = offlineProvider.looksLikeLocalIntent(prompt)
                val target = HybridRouterPolicy.decide(
                    prompt = prompt,
                    isOnline = isOnline,
                    routingMode = currentSettings.routingMode,
                    isLocalIntent = isLocalIntent
                )

                if (target == RouteTarget.OFFLINE_LOCAL) {
                    val result = offlineProvider.handleOffline(prompt, lang, contextMemories)
                    val (reply, badge) = when (result) {
                        is OfflineResult.Handled -> result.replyText to result.badge
                        is OfflineResult.NotLocalIntent -> result.fallbackReply to result.badge
                    }
                    memoryRepository.saveChatMessage(
                        role = "model",
                        content = reply,
                        languageCode = lang.shortCode.lowercase(),
                        sourceBadge = badge,
                        referencedMemoryIds = citedIds
                    )
                    _lastLiveReply.value = reply
                    if (speakReply) speakWithCurrentTuning(reply, lang, currentSettings)
                } else {
                    val recentHistory = memoryRepository.getRecentChatMessages(limit = 14)
                        .dropLast(1) // Drop the turn we just appended
                    _streamingMessage.value = StreamingMessage(
                        text = "",
                        badge = "Connecting to Gemini…",
                        citedTitles = citedTitles
                    )

                    onlineProvider.streamResponse(
                        userPrompt = prompt,
                        language = lang,
                        history = recentHistory,
                        contextMemories = contextMemories
                    ).collect { chunk ->
                        when (chunk) {
                            is StreamChunk.Started -> {
                                _streamingMessage.value = StreamingMessage(
                                    text = "",
                                    badge = "Thinking…",
                                    citedTitles = citedTitles
                                )
                            }
                            is StreamChunk.Delta -> {
                                _streamingMessage.value = StreamingMessage(
                                    text = chunk.text,
                                    badge = chunk.modelBadge,
                                    citedTitles = citedTitles
                                )
                            }
                            is StreamChunk.Completed -> {
                                _streamingMessage.value = null
                                memoryRepository.saveChatMessage(
                                    role = "model",
                                    content = chunk.fullText,
                                    languageCode = lang.shortCode.lowercase(),
                                    sourceBadge = chunk.modelBadge,
                                    referencedMemoryIds = citedIds
                                )
                                _lastLiveReply.value = chunk.fullText
                                if (speakReply) {
                                    speakWithCurrentTuning(chunk.fullText, lang, currentSettings)
                                }
                            }
                            is StreamChunk.Failed -> {
                                _streamingMessage.value = null
                                _liveError.value = chunk.errorMessage
                                memoryRepository.saveChatMessage(
                                    role = "model",
                                    content = chunk.errorMessage,
                                    languageCode = lang.shortCode.lowercase(),
                                    sourceBadge = "Error",
                                    isError = true
                                )
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                _streamingMessage.value = null
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "sendMessage failed", e)
                _streamingMessage.value = null
                val msg = e.localizedMessage ?: "Something went wrong while replying."
                _liveError.value = msg
                memoryRepository.saveChatMessage(
                    role = "model",
                    content = msg,
                    sourceBadge = "Error",
                    isError = true
                )
            } finally {
                _isGenerating.value = false
            }
        }
    }

    fun stopCurrentGeneration() {
        activeGenerationJob?.cancel()
        activeGenerationJob = null
        _streamingMessage.value = null
        _isGenerating.value = false
        voiceEngine.stopSpeaking()
    }

    private fun speakWithCurrentTuning(
        text: String,
        lang: AssistantLanguage,
        currentSettings: ArthurSettings
    ) {
        val lookupLang = if (lang == AssistantLanguage.AUTO) AssistantLanguage.ENGLISH else lang
        val tuning = currentSettings.voiceTuningByLang[lookupLang] ?: VoiceTuning()
        voiceEngine.speak(text, lang, tuning)
    }

    fun speakMessage(text: String) {
        val s = settings.value
        speakWithCurrentTuning(text, s.language, s)
    }

    fun clearChat() {
        viewModelScope.launch {
            memoryRepository.clearChat()
            _lastLiveReply.value = ""
        }
    }

    // Memory Manager actions
    fun addMemory(
        title: String,
        content: String,
        category: MemoryCategory,
        tags: String,
        isPinned: Boolean
    ) {
        if (title.isBlank() || content.isBlank()) return
        if (PromptGuardrail.containsPotentialSecret(content)) {
            _statusBanner.value = "Skipped saving memory: detected possible password. Use Password Vault instead."
            return
        }
        viewModelScope.launch {
            memoryRepository.saveMemory(
                title = title,
                content = content,
                category = category,
                tags = tags,
                language = settings.value.language.shortCode.lowercase(),
                isPinned = isPinned
            )
            _statusBanner.value = "Saved to persistent local memory."
        }
    }

    fun updateMemory(entry: MemoryEntry) {
        viewModelScope.launch {
            memoryRepository.updateMemory(entry)
            _statusBanner.value = "Memory updated."
        }
    }

    fun toggleMemoryPin(entry: MemoryEntry) {
        viewModelScope.launch {
            memoryRepository.togglePin(entry.id, entry.isPinned)
        }
    }

    fun deleteMemory(id: Long) {
        viewModelScope.launch {
            memoryRepository.deleteMemory(id)
            _statusBanner.value = "Memory deleted."
        }
    }

    fun searchMemories(query: String) {
        viewModelScope.launch {
            _searchResults.value = memoryRepository.searchHybrid(query, maxResults = 16)
        }
    }

    suspend fun exportMemoriesJson(): String = memoryRepository.exportMemoriesAsJson()

    fun importMemoriesJson(json: String) {
        viewModelScope.launch {
            try {
                val count = memoryRepository.importMemoriesFromJson(json)
                _statusBanner.value = "Imported $count memories from JSON backup."
            } catch (e: Exception) {
                _statusBanner.value = "Backup import failed: ${e.localizedMessage ?: "Invalid JSON format."}"
            }
        }
    }

    // Image Studio (Gemini Nano Banana 2.1)
    fun generateImage(prompt: String) {
        if (_imageGenState.value is ImageGenUiState.Loading) return
        viewModelScope.launch {
            _imageGenState.value = ImageGenUiState.Loading
            when (val result = imageGenProvider.generateImage(prompt)) {
                is ImageGenResult.Success -> {
                    _imageGenState.value = ImageGenUiState.Success(
                        bitmap = result.bitmap,
                        prompt = prompt.trim(),
                        modelName = result.modelName
                    )
                }
                is ImageGenResult.Error -> {
                    _imageGenState.value = ImageGenUiState.Error(result.message)
                }
            }
        }
    }

    // Settings & Profile actions
    fun setProfile(profile: PerformanceProfile) {
        viewModelScope.launch { prefsRepository.setProfile(profile) }
    }

    fun setLanguage(language: AssistantLanguage) {
        viewModelScope.launch { prefsRepository.setLanguage(language) }
    }

    fun cycleLanguage() {
        val list = AssistantLanguage.entries
        val next = list[(list.indexOf(settings.value.language) + 1) % list.size]
        setLanguage(next)
    }

    fun setRoutingMode(mode: RoutingMode) {
        viewModelScope.launch { prefsRepository.setRoutingMode(mode) }
    }

    fun setBackgroundSyncHint(enabled: Boolean) {
        viewModelScope.launch { prefsRepository.setBackgroundSyncHint(enabled) }
    }

    fun setVoiceTuning(language: AssistantLanguage, pitch: Float, speed: Float) {
        viewModelScope.launch { prefsRepository.setVoiceTuning(language, pitch, speed) }
    }

    // Password Vault actions (isolated from AI & exports)
    fun unlockVault() {
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) { vault.loadAll() }
            _vaultEntries.value = loaded
            _isVaultUnlocked.value = true
        }
    }

    fun lockVault() {
        _isVaultUnlocked.value = false
        _vaultEntries.value = emptyList()
    }

    fun saveVaultCredential(service: String, username: String, secret: String, notes: String) {
        if (service.isBlank() || secret.isBlank()) return
        viewModelScope.launch {
            val updated = withContext(Dispatchers.IO) {
                vault.addOrUpdate(
                    VaultCredential(
                        service = service.trim(),
                        username = username.trim(),
                        secret = secret,
                        notes = notes.trim()
                    )
                )
            }
            _vaultEntries.value = updated
            _statusBanner.value = "Encrypted and stored in Android Keystore vault."
        }
    }

    fun deleteVaultCredential(id: String) {
        viewModelScope.launch {
            val updated = withContext(Dispatchers.IO) { vault.delete(id) }
            _vaultEntries.value = updated
        }
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun notifyMessage(msg: String) {
        _statusBanner.value = msg
    }

    override fun onCleared() {
        voiceEngine.release()
        super.onCleared()
    }
}
