package com.example.ui

import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.AyeshaApplication
import com.example.data.AccentTheme
import com.example.data.KeyVerificationResult
import com.example.data.UserSettings
import com.example.data.VoiceMood
import com.example.data.db.CallHistoryEntity
import com.example.data.db.CustomCharacterEntity
import com.example.data.db.MemoryEntity
import com.example.live.CallType
import com.example.live.DailyGreetingScheduler
import com.example.live.LiveCallUiState
import com.example.persona.AyeshaMode
import com.example.persona.AyeshaOutfit
import com.example.persona.DateScenario
import com.example.persona.VoiceCatalog
import com.example.persona.VoiceOption
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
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
    val hasNotifications: Boolean = false
)

class AyeshaViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as AyeshaApplication).container
    private val settingsRepo = container.settingsRepository
    private val repo = container.repository
    private val keystore = container.keystoreManager
    private val verifier = container.apiKeyVerifier
    val liveSessionManager = container.liveSessionManager
    private val voiceSamplePlayer = container.voiceSamplePlayer

    val settings: StateFlow<UserSettings> = settingsRepo.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserSettings())

    val callState: StateFlow<LiveCallUiState> = liveSessionManager.callState
    val playingVoiceName: StateFlow<String?> = voiceSamplePlayer.playingVoiceName
    val voiceSampleError: StateFlow<String?> = voiceSamplePlayer.sampleError

    val allMemories: StateFlow<List<MemoryEntity>> = repo.allMemories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customCharacters: StateFlow<List<CustomCharacterEntity>> = repo.customCharacters
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val callHistory: StateFlow<List<CallHistoryEntity>> = repo.callHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _apiKeyVerifyState = MutableStateFlow<ApiKeyVerifyUiState>(ApiKeyVerifyUiState.Idle)
    val apiKeyVerifyState: StateFlow<ApiKeyVerifyUiState> = _apiKeyVerifyState.asStateFlow()

    private val _permissions = MutableStateFlow(PermissionSnapshot())
    val permissions: StateFlow<PermissionSnapshot> = _permissions.asStateFlow()

    private val _showRelationshipNoticeMode = MutableStateFlow<AyeshaMode?>(null)
    val showRelationshipNoticeMode: StateFlow<AyeshaMode?> = _showRelationshipNoticeMode.asStateFlow()

    fun hasStoredApiKey(): Boolean = keystore.hasApiKey()

    fun getMaskedApiKeyPreview(): String {
        val key = keystore.getApiKey() ?: return ""
        return if (key.length <= 8) "••••••••" else "${key.take(4)}••••••••${key.takeLast(4)}"
    }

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
        viewModelScope.launch {
            settingsRepo.setSelectedMode(mode.id, customCharId)
        }
    }

    fun setDateScenario(scenario: DateScenario) {
        viewModelScope.launch { settingsRepo.setSelectedDateScenario(scenario.id) }
    }

    fun setSelectedOutfit(outfit: AyeshaOutfit) {
        viewModelScope.launch { settingsRepo.setSelectedOutfitId(outfit.id) }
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
            val current = settings.value
            voiceSamplePlayer.playSample(
                scope = viewModelScope,
                apiKey = apiKey,
                voiceName = voice.name,
                isMaleVoice = voice.gender == com.example.persona.VoiceGender.MALE,
                voicePitch = current.voicePitch,
                voiceSpeed = current.voiceSpeed
            )
        }
    }

    fun setVoicePitch(pitch: Float) {
        viewModelScope.launch { settingsRepo.setVoicePitch(pitch) }
    }

    fun setVoiceSpeed(speed: Float) {
        viewModelScope.launch { settingsRepo.setVoiceSpeed(speed) }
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
                relationshipRole = relationshipRole.trim().ifEmpty { "প্রিয়তমা" },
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
                settingsRepo.setSelectedMode(AyeshaMode.GIRLFRIEND.id)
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
            _apiKeyVerifyState.value = ApiKeyVerifyUiState.Idle
        }
    }

    fun refreshPermissions(context: Context) {
        val mic = ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        val cam = ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        val notif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        _permissions.value = PermissionSnapshot(
            hasMic = mic,
            hasCamera = cam,
            hasNotifications = notif
        )
    }

    fun startAudioCall() {
        liveSessionManager.startCall(CallType.AUDIO)
    }

    fun startVideoCall() {
        liveSessionManager.startCall(CallType.VIDEO)
    }
}
