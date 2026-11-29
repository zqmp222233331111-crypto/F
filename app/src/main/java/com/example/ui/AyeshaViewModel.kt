package com.example.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.AyeshaApplication
import com.example.control.AyeshaAccessibilityService
import com.example.control.AyeshaInputMethodService
import com.example.control.PhoneControlUiState
import com.example.data.AccentTheme
import com.example.data.KeyVerificationResult
import com.example.data.UserSettings
import com.example.data.VoiceMood
import com.example.data.db.BlockedAppEntity
import com.example.data.db.CallHistoryEntity
import com.example.data.db.CreatorAuditEntity
import com.example.data.db.CustomCharacterEntity
import com.example.data.db.MemoryEntity
import com.example.live.CallType
import com.example.live.DailyGreetingScheduler
import com.example.live.LiveCallUiState
import com.example.persona.AyeshaMode
import com.example.persona.VoiceCatalog
import com.example.persona.VoiceOption
import com.example.video.AttachedSoundCue
import com.example.video.Cartoon2dArtifact
import com.example.video.Cartoon2dOutcome
import com.example.video.CartoonExportState
import com.example.video.CartoonMp4ExportOutcome
import com.example.video.CartoonRatioPreset
import com.example.video.CartoonVideoSpecResolver
import com.example.video.CreatorChatMessage
import com.example.video.CreatorChatOutcome
import com.example.video.ShortsAnalyzeOutcome
import com.example.video.ShortsAnalyzerUiState
import com.example.video.ShortsOutputLanguage
import com.example.video.ShortsPlatform
import com.example.video.ShortsSubTab
import com.example.video.TrendPlatformFilter
import com.example.video.TrendRadarOutcome
import com.example.video.TrendRadarUiState
import com.example.video.TrendRegion
import com.example.video.VideoEditOutcome
import com.example.video.VideoEditPlanOutcome
import com.example.video.VideoEditProgressState
import com.example.video.VideoEditorIntentRouter
import com.example.video.VoicePitchPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

sealed class ApiKeyVerifyUiState {
    data object Idle : ApiKeyVerifyUiState()
    data object Verifying : ApiKeyVerifyUiState()
    data object Verified : ApiKeyVerifyUiState()
    data class Error(val messageBn: String) : ApiKeyVerifyUiState()
}

data class PermissionSnapshot(
    val hasMic: Boolean = false,
    val hasCamera: Boolean = false,
    val hasNotifications: Boolean = false,
    val hasOverlay: Boolean = false,
    val ignoringBatteryOptimizations: Boolean = false,
    val isAccessibilityEnabled: Boolean = false,
    val isAyeshaKeyboardEnabled: Boolean = false
)

class AyeshaViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as AyeshaApplication).container
    private val settingsRepo = container.settingsRepository
    private val repo = container.repository
    private val keystore = container.keystoreManager
    private val verifier = container.apiKeyVerifier
    val liveSessionManager = container.liveSessionManager
    val phoneControlCoordinator = container.phoneControlCoordinator
    private val voiceSamplePlayer = container.voiceSamplePlayer
    private val shortsVideoAnalyzer = container.shortsVideoAnalyzer
    private val creatorCoachChatService = container.creatorCoachChatService
    private val cartoon2dGeneratorService = container.cartoon2dGeneratorService
    private val cartoonMp4Exporter = container.cartoonMp4Exporter
    private val aiVideoEditPlannerService = container.aiVideoEditPlannerService
    private val media3VideoEditor = container.media3VideoEditor
    private val voiceClipRecorder = container.voiceClipRecorder
    val memeSoundSearchService = container.memeSoundSearchService
    private val latestShortsDraftStore = container.latestShortsDraftStore
    private val trendRadarService = container.trendRadarService

    val settings: StateFlow<UserSettings> = settingsRepo.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserSettings())

    val callState: StateFlow<LiveCallUiState> = liveSessionManager.callState
    val phoneControlState: StateFlow<PhoneControlUiState> = phoneControlCoordinator.uiState
    val playingVoiceName: StateFlow<String?> = voiceSamplePlayer.playingVoiceName
    val voiceSampleError: StateFlow<String?> = voiceSamplePlayer.sampleError

    val allMemories: StateFlow<List<MemoryEntity>> = repo.allMemories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customCharacters: StateFlow<List<CustomCharacterEntity>> = repo.customCharacters
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val callHistory: StateFlow<List<CallHistoryEntity>> = repo.callHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val blockedApps: StateFlow<List<BlockedAppEntity>> = repo.blockedApps
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val creatorAudits: StateFlow<List<CreatorAuditEntity>> = repo.creatorAudits
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _apiKeyVerifyState = MutableStateFlow<ApiKeyVerifyUiState>(ApiKeyVerifyUiState.Idle)
    val apiKeyVerifyState: StateFlow<ApiKeyVerifyUiState> = _apiKeyVerifyState.asStateFlow()

    private val _permissions = MutableStateFlow(PermissionSnapshot())
    val permissions: StateFlow<PermissionSnapshot> = _permissions.asStateFlow()

    private val _showRelationshipNoticeMode = MutableStateFlow<AyeshaMode?>(null)
    val showRelationshipNoticeMode: StateFlow<AyeshaMode?> = _showRelationshipNoticeMode.asStateFlow()

    private val _showAccessibilityDisclosure = MutableStateFlow(false)
    val showAccessibilityDisclosure: StateFlow<Boolean> = _showAccessibilityDisclosure.asStateFlow()

    private val _shortsAnalyzerState = MutableStateFlow(
        ShortsAnalyzerUiState(result = latestShortsDraftStore.latestDraft.value)
    )
    val shortsAnalyzerState: StateFlow<ShortsAnalyzerUiState> = _shortsAnalyzerState.asStateFlow()

    private val _trendRadarState = MutableStateFlow(
        TrendRadarUiState(
            nicheQuery = latestShortsDraftStore.latestDraft.value?.diagnostics?.detectedCategoryBn.orEmpty()
        )
    )
    val trendRadarState: StateFlow<TrendRadarUiState> = _trendRadarState.asStateFlow()

    init {
        viewModelScope.launch {
            latestShortsDraftStore.latestDraft.collect { draft ->
                if (draft != null) {
                    if (_shortsAnalyzerState.value.result == null) {
                        _shortsAnalyzerState.update { state ->
                            val seededMessages = if (state.chatMessages.isEmpty()) {
                                listOf(
                                    CreatorChatMessage(
                                        id = "saved_draft_${draft.analyzedAtMillis}",
                                        isUser = false,
                                        timestampMillis = draft.analyzedAtMillis,
                                        textBn = "আগের বিশ্লেষিত ভিডিও (${draft.videoDisplayName}) এর রিপোর্ট ও ৩ প্ল্যাটফর্ম প্যাক নিচে প্রস্তুত আছে। চাইলে ভিডিওটি নিয়ে আরও প্রশ্ন করতে পারেন!",
                                        analysisResult = draft
                                    )
                                )
                            } else {
                                state.chatMessages
                            }
                            state.copy(result = draft, chatMessages = seededMessages)
                        }
                    }
                    val category = draft.diagnostics?.detectedCategoryBn.orEmpty()
                    if (_trendRadarState.value.nicheQuery.isBlank() && category.isNotBlank()) {
                        _trendRadarState.update {
                            it.copy(nicheQuery = category)
                        }
                    }
                }
            }
        }
    }

    fun hasStoredApiKey(): Boolean = keystore.hasApiKey()

    fun getMaskedApiKeyPreview(): String {
        val key = keystore.getApiKey() ?: return ""
        return if (key.length <= 8) "••••••••" else "${key.take(4)}••••••••${key.takeLast(4)}"
    }

    fun getCurrentRawKey(): String = keystore.getApiKey().orEmpty()

    fun completeWelcome(age18Confirmed: Boolean) {
        if (!age18Confirmed) return
        viewModelScope.launch {
            settingsRepo.setWelcomeCompleted(true)
        }
    }

    fun completePermissionsStep() {
        viewModelScope.launch {
            settingsRepo.setPermissionsStepCompleted(true)
        }
    }

    fun verifyAndSaveApiKey(rawKey: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _apiKeyVerifyState.value = ApiKeyVerifyUiState.Verifying
            when (val result = verifier.verify(rawKey)) {
                is KeyVerificationResult.Success -> {
                    keystore.saveApiKey(rawKey.trim())
                    settingsRepo.setApiKeyVerified(true)
                    _apiKeyVerifyState.value = ApiKeyVerifyUiState.Verified
                    onSuccess()
                }
                is KeyVerificationResult.InvalidKey -> {
                    _apiKeyVerifyState.value = ApiKeyVerifyUiState.Error(result.messageBn)
                }
                is KeyVerificationResult.NoInternet -> {
                    _apiKeyVerifyState.value = ApiKeyVerifyUiState.Error(result.messageBn)
                }
                is KeyVerificationResult.QuotaReached -> {
                    _apiKeyVerifyState.value = ApiKeyVerifyUiState.Error(result.messageBn)
                }
                is KeyVerificationResult.ServerError -> {
                    _apiKeyVerifyState.value = ApiKeyVerifyUiState.Error(result.messageBn)
                }
            }
        }
    }

    fun resetVerifyState() {
        _apiKeyVerifyState.value = ApiKeyVerifyUiState.Idle
    }

    fun deleteApiKey() {
        viewModelScope.launch {
            keystore.clearApiKey()
            settingsRepo.setApiKeyVerified(false)
            _apiKeyVerifyState.value = ApiKeyVerifyUiState.Idle
        }
    }

    fun selectMode(mode: AyeshaMode, customCharId: String? = null) {
        val current = settings.value
        if (mode.isRelationshipMode && !current.relationshipNoticeShown) {
            _showRelationshipNoticeMode.value = mode
            return
        }
        viewModelScope.launch {
            settingsRepo.setSelectedMode(mode.id, customCharId)
        }
    }

    fun confirmRelationshipNoticeAndSelect() {
        val mode = _showRelationshipNoticeMode.value ?: return
        _showRelationshipNoticeMode.value = null
        viewModelScope.launch {
            settingsRepo.markRelationshipNoticeShown()
            settingsRepo.setSelectedMode(mode.id)
        }
    }

    fun dismissRelationshipNotice() {
        _showRelationshipNoticeMode.value = null
    }

    fun selectVoice(voiceName: String) {
        viewModelScope.launch { settingsRepo.setSelectedVoice(voiceName) }
    }

    fun playVoiceSample(voice: VoiceOption) {
        val apiKey = keystore.getApiKey() ?: return
        if (playingVoiceName.value == voice.name) {
            voiceSamplePlayer.stop()
        } else {
            voiceSamplePlayer.playSample(
                scope = viewModelScope,
                apiKey = apiKey,
                voiceName = voice.name,
                isMaleVoice = voice.gender == com.example.persona.VoiceGender.MALE
            )
        }
    }

    fun stopVoiceSample() {
        voiceSamplePlayer.stop()
    }

    fun setPreferredLanguage(lang: String) {
        viewModelScope.launch { settingsRepo.setPreferredLanguage(lang) }
    }

    fun setEmotionLevel(level: Float) {
        viewModelScope.launch { settingsRepo.setEmotionLevel(level) }
    }

    fun setVoiceMood(mood: VoiceMood) {
        viewModelScope.launch { settingsRepo.setVoiceMood(mood) }
    }

    fun setTurnPauseMs(ms: Int) {
        viewModelScope.launch { settingsRepo.setTurnPauseMs(ms) }
    }

    fun saveCustomCharacter(
        existingId: String?,
        name: String,
        relationshipRole: String,
        callUserAs: String,
        language: String,
        voiceName: String,
        interests: String,
        description: String,
        funLevel: Float,
        emotionLevel: Float,
        seriousnessLevel: Float,
        talkativenessLevel: Float,
        selectImmediately: Boolean = true,
        onSaved: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val id = existingId ?: "custom_${UUID.randomUUID().toString().take(8)}"
            val entity = CustomCharacterEntity(
                id = id,
                name = name.trim().ifEmpty { "আয়শা" },
                relationshipRole = relationshipRole.trim().ifEmpty { "বন্ধু" },
                callUserAs = callUserAs.trim(),
                language = language.trim().ifEmpty { "বাংলাদেশি বাংলা" },
                voiceName = VoiceCatalog.findByName(voiceName).name,
                interests = interests.trim(),
                description = description.trim().take(com.example.ui.components.MAX_CUSTOM_DESCRIPTION_CHARS),
                funLevel = funLevel,
                emotionLevel = emotionLevel,
                seriousnessLevel = seriousnessLevel,
                talkativenessLevel = talkativenessLevel
            )
            repo.saveCustomCharacter(entity)
            if (selectImmediately) {
                settingsRepo.setSelectedMode(AyeshaMode.CUSTOM.id, id)
            }
            onSaved()
        }
    }

    fun deleteCustomCharacter(id: String) {
        viewModelScope.launch {
            repo.deleteCustomCharacter(id)
            if (settings.value.selectedCustomCharacterId == id) {
                settingsRepo.setSelectedMode(AyeshaMode.ASSISTANT.id)
            }
        }
    }

    fun testCustomCharacterCall(characterId: String) {
        viewModelScope.launch {
            settingsRepo.setSelectedMode(AyeshaMode.CUSTOM.id, characterId)
            liveSessionManager.startCall(
                callType = CallType.AUDIO,
                overrideMode = AyeshaMode.CUSTOM,
                overrideCustomCharacterId = characterId
            )
        }
    }

    fun setMemoryEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setMemoryEnabled(enabled) }
    }

    fun updateMemory(memory: MemoryEntity, newValue: String) {
        viewModelScope.launch { repo.updateMemory(memory, newValue) }
    }

    fun deleteMemory(id: Long) {
        viewModelScope.launch { repo.deleteMemoryById(id) }
    }

    fun deleteAllMemories() {
        viewModelScope.launch { repo.deleteAllMemories() }
    }

    fun setPhoneControlMaster(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setPhoneControlMaster(enabled) }
    }

    fun requestAccessibilitySetup() {
        _showAccessibilityDisclosure.value = true
    }

    fun dismissAccessibilityDisclosure() {
        _showAccessibilityDisclosure.value = false
    }

    fun acceptAccessibilityDisclosure(onOpenSettings: () -> Unit) {
        _showAccessibilityDisclosure.value = false
        viewModelScope.launch {
            settingsRepo.setAccessibilityDisclosureAccepted(true)
            onOpenSettings()
        }
    }

    fun setAllowAppOpening(allowed: Boolean) {
        viewModelScope.launch { settingsRepo.setAllowAppOpening(allowed) }
    }

    fun setAllowTapping(allowed: Boolean) {
        viewModelScope.launch { settingsRepo.setAllowTapping(allowed) }
    }

    fun setAllowTyping(allowed: Boolean) {
        viewModelScope.launch { settingsRepo.setAllowTyping(allowed) }
    }

    fun setAllowKeyboardSwitch(allowed: Boolean) {
        viewModelScope.launch { settingsRepo.setAllowKeyboardSwitch(allowed) }
    }

    fun setRequireActionConfirmation(required: Boolean) {
        viewModelScope.launch { settingsRepo.setRequireActionConfirmation(required) }
    }

    fun addBlockedApp(packageName: String, displayName: String) {
        viewModelScope.launch { repo.addBlockedApp(packageName, displayName) }
    }

    fun removeBlockedApp(packageName: String) {
        viewModelScope.launch { repo.removeBlockedApp(packageName) }
    }

    fun setAccentTheme(theme: AccentTheme) {
        viewModelScope.launch { settingsRepo.setAccentTheme(theme) }
    }

    fun setDailyGreetingEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.setDailyGreetingEnabled(enabled)
            DailyGreetingScheduler.setEnabled(getApplication(), enabled)
        }
    }

    fun deleteCallHistory(id: Long) {
        viewModelScope.launch { repo.deleteCallHistory(id) }
    }

    fun deleteAllCallHistory() {
        viewModelScope.launch { repo.deleteAllCallHistory() }
    }

    fun deleteAllAppData() {
        viewModelScope.launch {
            liveSessionManager.endCall()
            DailyGreetingScheduler.setEnabled(getApplication(), false)
            repo.deleteAllAppData()
            latestShortsDraftStore.clear()
            _shortsAnalyzerState.value = ShortsAnalyzerUiState()
            _trendRadarState.value = TrendRadarUiState()
            _apiKeyVerifyState.value = ApiKeyVerifyUiState.Idle
        }
    }

    fun selectShortsSubTab(tab: ShortsSubTab) {
        _shortsAnalyzerState.update { it.copy(activeSubTab = tab) }
    }

    fun setTrendNicheQuery(query: String) {
        _trendRadarState.update { it.copy(nicheQuery = query.take(120)) }
    }

    fun setTrendRegion(region: TrendRegion) {
        _trendRadarState.update { it.copy(region = region) }
    }

    fun setTrendPlatformFilter(filter: TrendPlatformFilter) {
        _trendRadarState.update { it.copy(platformFilter = filter) }
    }

    fun fetchLiveTrends(nicheOverride: String? = null) {
        val current = _trendRadarState.value
        if (current.isLoading) return

        val query = (nicheOverride ?: current.nicheQuery).trim()
            .ifBlank { _shortsAnalyzerState.value.result?.diagnostics?.detectedCategoryBn.orEmpty() }
            .ifBlank { "ভাইরাল শর্টস ও রিলস" }

        val apiKey = keystore.getApiKey()
        if (apiKey.isNullOrBlank()) {
            _trendRadarState.update {
                it.copy(errorMessageBn = "প্রথমে যাচাইকৃত Gemini API কী যোগ করুন।")
            }
            return
        }

        viewModelScope.launch {
            _trendRadarState.update {
                it.copy(nicheQuery = query, isLoading = true, errorMessageBn = null)
            }
            when (val outcome = trendRadarService.fetchTrends(apiKey, query, current.region, current.platformFilter)) {
                is TrendRadarOutcome.Success -> {
                    _trendRadarState.update {
                        it.copy(isLoading = false, errorMessageBn = null, result = outcome.result)
                    }
                    repo.insertCreatorAudit(
                        CreatorAuditEntity(
                            source = "TREND_CHECK",
                            platform = current.platformFilter.labelBn,
                            videoOrTopic = query,
                            categoryBn = query,
                            problemSummaryBn = outcome.result.trendSummaryBn.take(160),
                            actionTakenBn = outcome.result.ideas.firstOrNull()?.topicTitleBn.orEmpty()
                        )
                    )
                }
                is TrendRadarOutcome.Failure -> {
                    _trendRadarState.update {
                        it.copy(isLoading = false, errorMessageBn = outcome.messageBn)
                    }
                }
            }
        }
    }

    fun deleteCreatorAudit(id: Long) {
        viewModelScope.launch { repo.deleteCreatorAudit(id) }
    }

    fun deleteAllCreatorAudits() {
        viewModelScope.launch { repo.deleteAllCreatorAudits() }
    }

    fun onShortsVideoPicked(uri: Uri) {
        viewModelScope.launch {
            val info = withContext(Dispatchers.IO) {
                shortsVideoAnalyzer.inspectVideo(getApplication(), uri)
            }
            _shortsAnalyzerState.update {
                it.copy(
                    selectedVideoUri = uri.toString(),
                    selectedVideoName = info.displayName,
                    selectedVideoSizeBytes = info.sizeBytes,
                    selectedVideoDurationMs = info.durationMs,
                    errorMessageBn = null
                )
            }
        }
    }

    fun setShortsLanguage(language: ShortsOutputLanguage) {
        _shortsAnalyzerState.update { it.copy(outputLanguage = language) }
    }

    fun setShortsCreatorNote(note: String) {
        _shortsAnalyzerState.update { it.copy(creatorNote = note.take(300)) }
    }

    fun clearPendingShortsVideo() {
        _shortsAnalyzerState.update {
            it.copy(
                selectedVideoUri = null,
                selectedVideoName = "",
                selectedVideoSizeBytes = 0L,
                selectedVideoDurationMs = 0L,
                errorMessageBn = null
            )
        }
    }

    fun toggleCartoonMode(enabled: Boolean? = null) {
        _shortsAnalyzerState.update { state ->
            state.copy(isCartoonMode = enabled ?: !state.isCartoonMode)
        }
    }

    fun setVideoEditMode(enabled: Boolean) {
        _shortsAnalyzerState.update { it.copy(isVideoEditMode = enabled) }
    }

    fun toggleCartoonVoiceAndSfx(enabled: Boolean? = null) {
        _shortsAnalyzerState.update { state ->
            state.copy(cartoonVoiceAndSfxEnabled = enabled ?: !state.cartoonVoiceAndSfxEnabled)
        }
    }

    fun attachSoundCue(cue: AttachedSoundCue) {
        _shortsAnalyzerState.update { state ->
            state.copy(attachedSfxCues = (state.attachedSfxCues + cue).take(12))
        }
    }

    fun removeAttachedSoundCue(cueId: String) {
        _shortsAnalyzerState.update { state ->
            state.copy(attachedSfxCues = state.attachedSfxCues.filterNot { it.id == cueId })
        }
    }

    fun setVoicePitchPreset(preset: VoicePitchPreset) {
        _shortsAnalyzerState.update { it.copy(selectedVoicePitchPreset = preset) }
    }

    fun toggleStudioMicRecording() {
        val current = _shortsAnalyzerState.value
        if (current.isRecordingVoice) {
            viewModelScope.launch {
                val clip = voiceClipRecorder.stopAndSave(current.selectedVoicePitchPreset)
                _shortsAnalyzerState.update {
                    it.copy(
                        isRecordingVoice = false,
                        recordingElapsedSec = 0,
                        recordedVoiceClip = clip ?: it.recordedVoiceClip
                    )
                }
            }
        } else {
            _shortsAnalyzerState.update { it.copy(isRecordingVoice = true, recordingElapsedSec = 0) }
            voiceClipRecorder.startRecording(viewModelScope, maxSeconds = 45)
            viewModelScope.launch {
                voiceClipRecorder.elapsedSec.collect { sec ->
                    if (!_shortsAnalyzerState.value.isRecordingVoice) return@collect
                    _shortsAnalyzerState.update { it.copy(recordingElapsedSec = sec) }
                }
            }
        }
    }

    fun clearRecordedVoiceClip() {
        _shortsAnalyzerState.update { it.copy(recordedVoiceClip = null) }
    }

    fun attachVideoForEdit(uriString: String) {
        val parsed = runCatching { Uri.parse(uriString) }.getOrNull() ?: return
        _shortsAnalyzerState.update { it.copy(isCartoonMode = false, isVideoEditMode = true) }
        onShortsVideoPicked(parsed)
    }

    fun setCartoonRatioPreset(preset: CartoonRatioPreset) {
        _shortsAnalyzerState.update { it.copy(cartoonRatioPreset = preset) }
    }

    fun setCartoonDurationSec(sec: Int) {
        val clamped = sec.coerceIn(
            CartoonVideoSpecResolver.MIN_DURATION_SEC,
            CartoonVideoSpecResolver.MAX_DURATION_SEC
        )
        _shortsAnalyzerState.update { it.copy(cartoonDurationSec = clamped) }
    }

    fun sendCreatorChatMessage(rawText: String) {
        val current = _shortsAnalyzerState.value
        val trimmed = rawText.trim()

        // If a video is attached, route between On-Device AI Video Editing and Shorts Video Doctor
        if (current.selectedVideoUri != null) {
            val hasCustomAudio = current.recordedVoiceClip != null || current.attachedSfxCues.isNotEmpty()
            val shouldEdit = VideoEditorIntentRouter.shouldRouteAttachedVideoToEdit(
                prompt = trimmed,
                isVideoEditMode = current.isVideoEditMode,
                hasAttachedSfxOrMic = hasCustomAudio
            )
            if (trimmed.isNotBlank()) {
                _shortsAnalyzerState.update { it.copy(creatorNote = trimmed.take(300)) }
            }
            if (shouldEdit) {
                editSelectedVideoWithAi(trimmed)
            } else {
                analyzeSelectedShortsVideo()
            }
            return
        }

        if (trimmed.isEmpty() || current.isChatResponding || current.isAnalyzing || current.isGeneratingCartoon || current.isEditingVideo) {
            return
        }

        val apiKey = keystore.getApiKey()
        if (apiKey.isNullOrBlank()) {
            _shortsAnalyzerState.update {
                it.copy(errorMessageBn = "প্রথমে যাচাইকৃত Gemini API কী যোগ করুন।")
            }
            return
        }

        val previousCartoon = current.chatMessages.lastOrNull { it.cartoonArtifact != null }?.cartoonArtifact
        val routeToCartoon = CartoonVideoSpecResolver.shouldRoutePromptToCartoon(
            prompt = trimmed,
            isCartoonMode = current.isCartoonMode,
            hasPreviousCartoon = previousCartoon != null
        )

        val userMsg = CreatorChatMessage(
            id = "u_${UUID.randomUUID()}",
            isUser = true,
            timestampMillis = System.currentTimeMillis(),
            textBn = trimmed
        )

        if (routeToCartoon) {
            val aspectSpec = CartoonVideoSpecResolver.resolveAspectSpec(trimmed, current.cartoonRatioPreset)
            val durationSec = CartoonVideoSpecResolver.resolveDurationSec(trimmed, current.cartoonDurationSec)

            _shortsAnalyzerState.update {
                it.copy(
                    isGeneratingCartoon = true,
                    progressMessageBn = "২ডি কার্টুন কোড তৈরি হচ্ছে (${aspectSpec.label} • ${durationSec}সে)...",
                    errorMessageBn = null,
                    chatMessages = it.chatMessages + userMsg
                )
            }

            val refinementTarget = if (CartoonVideoSpecResolver.isFollowUpRefinement(trimmed)) previousCartoon else null

            viewModelScope.launch {
                val outcome = cartoon2dGeneratorService.generateCartoon(
                    apiKey = apiKey,
                    prompt = trimmed,
                    aspectSpec = aspectSpec,
                    durationSec = durationSec,
                    outputLanguage = _shortsAnalyzerState.value.outputLanguage,
                    previousArtifact = refinementTarget,
                    context = getApplication(),
                    enableVoiceAndSfx = current.cartoonVoiceAndSfxEnabled,
                    attachedSfxCues = current.attachedSfxCues,
                    recordedVoiceClip = current.recordedVoiceClip,
                    onProgress = { statusMsg ->
                        _shortsAnalyzerState.update { it.copy(progressMessageBn = statusMsg) }
                    }
                )
                when (outcome) {
                    is Cartoon2dOutcome.Success -> {
                        val replyMsg = CreatorChatMessage(
                            id = "c_${UUID.randomUUID()}",
                            isUser = false,
                            timestampMillis = System.currentTimeMillis(),
                            textBn = outcome.coachReplyBn,
                            cartoonArtifact = outcome.artifact
                        )
                        _shortsAnalyzerState.update {
                            it.copy(
                                isGeneratingCartoon = false,
                                progressMessageBn = "",
                                chatMessages = it.chatMessages + replyMsg
                            )
                        }
                        exportCartoonToMp4(outcome.artifact.id)
                    }
                    is Cartoon2dOutcome.Failure -> {
                        val errMsg = CreatorChatMessage(
                            id = "ce_${UUID.randomUUID()}",
                            isUser = false,
                            timestampMillis = System.currentTimeMillis(),
                            textBn = outcome.messageBn,
                            isError = true
                        )
                        _shortsAnalyzerState.update {
                            it.copy(
                                isGeneratingCartoon = false,
                                progressMessageBn = "",
                                errorMessageBn = outcome.messageBn,
                                chatMessages = it.chatMessages + errMsg
                            )
                        }
                    }
                }
            }
            return
        }

        val historyBefore = current.chatMessages
        _shortsAnalyzerState.update {
            it.copy(
                isChatResponding = true,
                errorMessageBn = null,
                chatMessages = it.chatMessages + userMsg
            )
        }

        viewModelScope.launch {
            val outcome = creatorCoachChatService.sendMessage(
                apiKey = apiKey,
                userMessage = trimmed,
                recentMessages = historyBefore,
                latestDraft = _shortsAnalyzerState.value.result ?: latestShortsDraftStore.latestDraft.value,
                outputLanguage = _shortsAnalyzerState.value.outputLanguage
            )
            when (outcome) {
                is CreatorChatOutcome.Success -> {
                    val replyMsg = CreatorChatMessage(
                        id = "a_${UUID.randomUUID()}",
                        isUser = false,
                        timestampMillis = System.currentTimeMillis(),
                        textBn = outcome.replyBn
                    )
                    _shortsAnalyzerState.update {
                        it.copy(
                            isChatResponding = false,
                            chatMessages = it.chatMessages + replyMsg
                        )
                    }
                }
                is CreatorChatOutcome.Failure -> {
                    val errMsg = CreatorChatMessage(
                        id = "e_${UUID.randomUUID()}",
                        isUser = false,
                        timestampMillis = System.currentTimeMillis(),
                        textBn = outcome.messageBn,
                        isError = true
                    )
                    _shortsAnalyzerState.update {
                        it.copy(
                            isChatResponding = false,
                            errorMessageBn = outcome.messageBn,
                            chatMessages = it.chatMessages + errMsg
                        )
                    }
                }
            }
        }
    }

    fun exportCartoonToMp4(artifactId: String, onFinishedMessage: (String) -> Unit = {}) {
        val current = _shortsAnalyzerState.value
        if (current.cartoonExportState.isExporting) return
        val artifact = current.chatMessages
            .firstOrNull { it.cartoonArtifact?.id == artifactId }
            ?.cartoonArtifact ?: return

        _shortsAnalyzerState.update {
            it.copy(
                cartoonExportState = CartoonExportState(
                    artifactId = artifactId,
                    isExporting = true,
                    progressFraction = 0.02f,
                    statusBn = "MP4 রেন্ডার শুরু হচ্ছে..."
                )
            )
        }

        viewModelScope.launch {
            val outcome = cartoonMp4Exporter.exportToGallery(
                context = getApplication(),
                artifact = artifact,
                onProgress = { frac, status ->
                    _shortsAnalyzerState.update { state ->
                        state.copy(
                            cartoonExportState = state.cartoonExportState.copy(
                                progressFraction = frac,
                                statusBn = status
                            )
                        )
                    }
                }
            )
            when (outcome) {
                is CartoonMp4ExportOutcome.Success -> {
                    _shortsAnalyzerState.update { state ->
                        val updatedMsgs = state.chatMessages.map { msg ->
                            val existing = msg.cartoonArtifact
                            if (existing != null && existing.id == artifactId) {
                                msg.copy(
                                    cartoonArtifact = existing.copy(
                                        exportedVideoUri = outcome.contentUri,
                                        exportedFileName = outcome.fileName
                                    )
                                )
                            } else {
                                msg
                            }
                        }
                        state.copy(
                            chatMessages = updatedMsgs,
                            cartoonExportState = CartoonExportState()
                        )
                    }
                    onFinishedMessage("গ্যালারিতে MP4 সেভ হয়েছে: ${outcome.fileName}")
                }
                is CartoonMp4ExportOutcome.Failure -> {
                    _shortsAnalyzerState.update {
                        it.copy(cartoonExportState = CartoonExportState())
                    }
                    onFinishedMessage(outcome.messageBn)
                }
            }
        }
    }

    fun attachExportedCartoonForShortsAnalysis(uriString: String) {
        val parsed = runCatching { Uri.parse(uriString) }.getOrNull() ?: return
        _shortsAnalyzerState.update { it.copy(isCartoonMode = false, isVideoEditMode = false) }
        onShortsVideoPicked(parsed)
    }

    fun editSelectedVideoWithAi(prompt: String) {
        val current = _shortsAnalyzerState.value
        val uriString = current.selectedVideoUri ?: return
        if (current.isEditingVideo || current.isAnalyzing) return

        val apiKey = keystore.getApiKey()
        if (apiKey.isNullOrBlank()) {
            _shortsAnalyzerState.update {
                it.copy(errorMessageBn = "প্রথমে যাচাইকৃত Gemini API কী যোগ করুন।")
            }
            return
        }

        val parsedUri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return
        val sizeMb = current.selectedVideoSizeBytes / (1024f * 1024f)
        val durSec = (current.selectedVideoDurationMs / 1000L).coerceAtLeast(0L)
        val metaText = buildString {
            if (durSec > 0) append("${com.example.ui.components.formatDurationBn(durSec)} • ")
            append("%.1f MB".format(sizeMb))
        }
        val effectivePrompt = prompt.ifBlank { "ভিডিওটি সুন্দর করে এডিট করো" }
        val userMsg = CreatorChatMessage(
            id = "ue_${UUID.randomUUID()}",
            isUser = true,
            timestampMillis = System.currentTimeMillis(),
            textBn = effectivePrompt,
            attachedVideoName = current.selectedVideoName.ifBlank { "ভিডিও.mp4" },
            attachedVideoMeta = metaText
        )

        viewModelScope.launch {
            _shortsAnalyzerState.update {
                it.copy(
                    isEditingVideo = true,
                    progressMessageBn = "আয়শা ভিডিও এডিট প্ল্যান তৈরি করছে...",
                    videoEditProgressState = VideoEditProgressState(
                        isEditing = true,
                        progressFraction = 0.05f,
                        statusBn = "নির্দেশনা বোঝা হচ্ছে..."
                    ),
                    errorMessageBn = null,
                    chatMessages = it.chatMessages + userMsg
                )
            }

            val meta = withContext(Dispatchers.IO) {
                media3VideoEditor.readMetadata(getApplication(), parsedUri)
            }
            val planOutcome = aiVideoEditPlannerService.planVideoEdit(
                apiKey = apiKey,
                prompt = effectivePrompt,
                videoDurationMs = meta.durationMs.coerceAtLeast(current.selectedVideoDurationMs),
                videoWidth = meta.width,
                videoHeight = meta.height,
                attachedSfxCues = current.attachedSfxCues,
                hasRecordedVoice = current.recordedVoiceClip != null
            )

            when (planOutcome) {
                is VideoEditPlanOutcome.Failure -> {
                    val errReply = CreatorChatMessage(
                        id = "ee_${UUID.randomUUID()}",
                        isUser = false,
                        timestampMillis = System.currentTimeMillis(),
                        textBn = planOutcome.messageBn,
                        isError = true
                    )
                    _shortsAnalyzerState.update {
                        it.copy(
                            isEditingVideo = false,
                            progressMessageBn = "",
                            videoEditProgressState = VideoEditProgressState(),
                            errorMessageBn = planOutcome.messageBn,
                            chatMessages = it.chatMessages + errReply
                        )
                    }
                }
                is VideoEditPlanOutcome.Success -> {
                    val editOutcome = media3VideoEditor.applyEdit(
                        context = getApplication(),
                        sourceUri = parsedUri,
                        sourceName = current.selectedVideoName.ifBlank { "ভিডিও.mp4" },
                        plan = planOutcome.plan,
                        attachedSfxCues = current.attachedSfxCues,
                        recordedVoiceClip = current.recordedVoiceClip,
                        onProgress = { frac, statusBn ->
                            _shortsAnalyzerState.update {
                                it.copy(
                                    progressMessageBn = statusBn,
                                    videoEditProgressState = VideoEditProgressState(
                                        isEditing = true,
                                        progressFraction = frac,
                                        statusBn = statusBn
                                    )
                                )
                            }
                        }
                    )
                    when (editOutcome) {
                        is VideoEditOutcome.Success -> {
                            val replyMsg = CreatorChatMessage(
                                id = "ae_${UUID.randomUUID()}",
                                isUser = false,
                                timestampMillis = System.currentTimeMillis(),
                                textBn = "«${editOutcome.artifact.titleBn}» এডিট সম্পন্ন ও গ্যালারিতে সেভ হয়েছে!\n\n${editOutcome.artifact.editSummaryBn}",
                                editedVideoArtifact = editOutcome.artifact
                            )
                            _shortsAnalyzerState.update {
                                it.copy(
                                    isEditingVideo = false,
                                    progressMessageBn = "",
                                    videoEditProgressState = VideoEditProgressState(),
                                    selectedVideoUri = null,
                                    selectedVideoName = "",
                                    selectedVideoSizeBytes = 0L,
                                    selectedVideoDurationMs = 0L,
                                    creatorNote = "",
                                    isVideoEditMode = false,
                                    chatMessages = it.chatMessages + replyMsg
                                )
                            }
                        }
                        is VideoEditOutcome.Failure -> {
                            val errReply = CreatorChatMessage(
                                id = "ee_${UUID.randomUUID()}",
                                isUser = false,
                                timestampMillis = System.currentTimeMillis(),
                                textBn = editOutcome.messageBn,
                                isError = true
                            )
                            _shortsAnalyzerState.update {
                                it.copy(
                                    isEditingVideo = false,
                                    progressMessageBn = "",
                                    videoEditProgressState = VideoEditProgressState(),
                                    errorMessageBn = editOutcome.messageBn,
                                    chatMessages = it.chatMessages + errReply
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    fun analyzeSelectedShortsVideo() {
        val current = _shortsAnalyzerState.value
        val uriString = current.selectedVideoUri ?: return
        if (current.isAnalyzing) return

        val apiKey = keystore.getApiKey()
        if (apiKey.isNullOrBlank()) {
            _shortsAnalyzerState.update {
                it.copy(errorMessageBn = "প্রথমে যাচাইকৃত Gemini API কী যোগ করুন।")
            }
            return
        }

        val parsedUri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return
        val sizeMb = current.selectedVideoSizeBytes / (1024f * 1024f)
        val durSec = (current.selectedVideoDurationMs / 1000L).coerceAtLeast(0L)
        val metaText = buildString {
            if (durSec > 0) append("${com.example.ui.components.formatDurationBn(durSec)} • ")
            append("%.1f MB".format(sizeMb))
        }
        val userMsg = CreatorChatMessage(
            id = "uv_${UUID.randomUUID()}",
            isUser = true,
            timestampMillis = System.currentTimeMillis(),
            textBn = current.creatorNote.ifBlank { "এই ভিডিওটি বিশ্লেষণ করে দাও" },
            attachedVideoName = current.selectedVideoName.ifBlank { "ভিডিও.mp4" },
            attachedVideoMeta = metaText
        )

        viewModelScope.launch {
            _shortsAnalyzerState.update {
                it.copy(
                    isAnalyzing = true,
                    progressMessageBn = "প্রস্তুত করা হচ্ছে...",
                    errorMessageBn = null,
                    chatMessages = it.chatMessages + userMsg
                )
            }
            val outcome = shortsVideoAnalyzer.analyzeVideo(
                context = getApplication(),
                apiKey = apiKey,
                videoUri = parsedUri,
                language = current.outputLanguage,
                creatorNote = current.creatorNote,
                onProgress = { msg ->
                    _shortsAnalyzerState.update { it.copy(progressMessageBn = msg) }
                }
            )
            when (outcome) {
                is ShortsAnalyzeOutcome.Success -> {
                    latestShortsDraftStore.save(outcome.result)
                    val diag = outcome.result.diagnostics
                    if (diag != null) {
                        repo.insertCreatorAudit(
                            CreatorAuditEntity(
                                source = "VIDEO_DOCTOR",
                                platform = "৩ প্ল্যাটফর্ম",
                                videoOrTopic = outcome.result.selectedTitle.ifBlank { outcome.result.videoDisplayName },
                                categoryBn = diag.detectedCategoryBn,
                                viralScore = diag.viralScore,
                                problemSummaryBn = diag.weaknessesBn.firstOrNull().orEmpty(),
                                actionTakenBn = diag.rescueFixesBn.firstOrNull().orEmpty()
                            )
                        )
                        if (_trendRadarState.value.nicheQuery.isBlank() && diag.detectedCategoryBn.isNotBlank()) {
                            _trendRadarState.update { it.copy(nicheQuery = diag.detectedCategoryBn) }
                        }
                    }
                    val coachReply = CreatorChatMessage(
                        id = "av_${UUID.randomUUID()}",
                        isUser = false,
                        timestampMillis = System.currentTimeMillis(),
                        textBn = "আপনার ভিডিওটি বিশ্লেষণ সম্পন্ন হয়েছে! নিচে ভিডিও ডক্টর স্কোর ও ৩ প্ল্যাটফর্মের তৈরি প্যাক দেওয়া হলো—চাইলে আরও প্রশ্ন করতে পারেন।",
                        analysisResult = outcome.result
                    )
                    _shortsAnalyzerState.update {
                        it.copy(
                            isAnalyzing = false,
                            progressMessageBn = "",
                            errorMessageBn = null,
                            selectedVideoUri = null,
                            selectedVideoName = "",
                            selectedVideoSizeBytes = 0L,
                            selectedVideoDurationMs = 0L,
                            creatorNote = "",
                            result = outcome.result,
                            chatMessages = it.chatMessages + coachReply
                        )
                    }
                }
                is ShortsAnalyzeOutcome.Failure -> {
                    val errReply = CreatorChatMessage(
                        id = "ev_${UUID.randomUUID()}",
                        isUser = false,
                        timestampMillis = System.currentTimeMillis(),
                        textBn = outcome.messageBn,
                        isError = true
                    )
                    _shortsAnalyzerState.update {
                        it.copy(
                            isAnalyzing = false,
                            progressMessageBn = "",
                            errorMessageBn = outcome.messageBn,
                            chatMessages = it.chatMessages + errReply
                        )
                    }
                }
            }
        }
    }

    private fun updateLatestChatAnalysisResult(updated: com.example.video.ShortsAnalysisResult?) {
        if (updated == null) return
        _shortsAnalyzerState.update { state ->
            val lastResultIdx = state.chatMessages.indexOfLast { it.analysisResult != null }
            val updatedMsgs = if (lastResultIdx >= 0) {
                state.chatMessages.mapIndexed { idx, msg ->
                    if (idx == lastResultIdx) msg.copy(analysisResult = updated) else msg
                }
            } else {
                state.chatMessages
            }
            state.copy(result = updated, chatMessages = updatedMsgs)
        }
    }

    fun selectShortsPlatform(platform: ShortsPlatform) {
        latestShortsDraftStore.selectPlatform(platform)
        val updated = latestShortsDraftStore.latestDraft.value
            ?: _shortsAnalyzerState.value.result?.copy(activePlatform = platform)
        updateLatestChatAnalysisResult(updated)
    }

    fun selectShortsTitle(title: String) {
        latestShortsDraftStore.updateSelectedTitle(title)
        updateLatestChatAnalysisResult(latestShortsDraftStore.latestDraft.value ?: _shortsAnalyzerState.value.result)
    }

    fun updateShortsTitle(title: String) {
        latestShortsDraftStore.updateSelectedTitle(title)
        updateLatestChatAnalysisResult(latestShortsDraftStore.latestDraft.value ?: _shortsAnalyzerState.value.result)
    }

    fun updateShortsDescription(description: String) {
        latestShortsDraftStore.updateDescription(description)
        updateLatestChatAnalysisResult(latestShortsDraftStore.latestDraft.value ?: _shortsAnalyzerState.value.result)
    }

    fun refreshPermissions(context: Context) {
        val mic = androidx.core.content.ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.RECORD_AUDIO
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        val cam = androidx.core.content.ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.CAMERA
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        val notif = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            androidx.core.content.ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        val overlay = Settings.canDrawOverlays(context)
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val batteryOk = pm.isIgnoringBatteryOptimizations(context.packageName)
        val a11yOk = AyeshaAccessibilityService.isEnabledInSystemSettings(context)
        val imeOk = AyeshaInputMethodService.isEnabledInSystemSettings(context)

        _permissions.value = PermissionSnapshot(
            hasMic = mic,
            hasCamera = cam,
            hasNotifications = notif,
            hasOverlay = overlay,
            ignoringBatteryOptimizations = batteryOk,
            isAccessibilityEnabled = a11yOk,
            isAyeshaKeyboardEnabled = imeOk
        )
    }

    fun startAudioCall() {
        liveSessionManager.startCall(CallType.AUDIO)
    }

    fun startVideoCall() {
        liveSessionManager.startCall(CallType.VIDEO)
    }
}
