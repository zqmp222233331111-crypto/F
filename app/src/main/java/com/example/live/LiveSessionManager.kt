package com.example.live

import android.content.Context
import android.content.Intent
import androidx.camera.core.ImageProxy
import androidx.core.content.ContextCompat
import com.example.data.AyeshaRepository
import com.example.data.KeystoreManager
import com.example.data.SettingsRepository
import com.example.data.db.ChatMessageEntity
import com.example.persona.AyeshaEmotion
import com.example.persona.AyeshaMode
import com.example.persona.AyeshaOutfit
import com.example.persona.BondStage
import com.example.persona.DateScenario
import com.example.persona.GirlProfiles
import com.example.persona.SystemInstructionBuilder
import com.example.persona.VoiceCatalog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class CallType(val id: String, val labelBn: String) {
    AUDIO("AUDIO", "অডিও আড্ডা"),
    VIDEO("VIDEO", "ভিডিও দেখা")
}

data class LiveCallUiState(
    val isInCall: Boolean = false,
    val callType: CallType = CallType.AUDIO,
    val status: LiveCallStatus = LiveCallStatus.IDLE,
    val elapsedSeconds: Long = 0L,
    val isMuted: Boolean = false,
    val audioRoute: AudioRoute = AudioRoute.SPEAKER,
    val isCameraOn: Boolean = false,
    val isFrontCamera: Boolean = true,
    val orbAmplitude: Float = 0f,
    val speakerAmplitude: Float = 0f,
    val currentOutfit: AyeshaOutfit = AyeshaOutfit.WHITE_FLORAL,
    val currentEmotion: AyeshaEmotion = AyeshaEmotion.WARM,
    val isRomanticMode: Boolean = true,
    val modeTitleBn: String = "গার্লফ্রেন্ড",
    val characterName: String = "আয়শা",
    val profileId: String = "girl_01_ayesha",
    val errorMessageBn: String? = null
)

/**
 * Coordinates the end-to-end live audio/video companion lifecycle for any of the
 * 23 independent girl profiles, maintaining seamless continuity with text chat.
 */
class LiveSessionManager(
    private val context: Context,
    private val keystoreManager: KeystoreManager,
    private val settingsRepository: SettingsRepository,
    private val repository: AyeshaRepository,
    private val liveWebSearchService: LiveWebSearchService,
    private val callAutoMemorySummarizer: CallAutoMemorySummarizer
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val audioEngine = LiveAudioEngine(context)
    private val videoEncoder = VideoFrameEncoder()

    private var liveClient: GeminiLiveClient? = null
    private var timerJob: Job? = null
    private var amplitudeJob: Job? = null
    private var activeProfileId: String = "girl_01_ayesha"
    private var outfitChangeCount = 0
    private val callTranscriptLines = mutableListOf<String>()

    private val _callState = MutableStateFlow(LiveCallUiState())
    val callState: StateFlow<LiveCallUiState> = _callState.asStateFlow()

    fun startCall(
        callType: CallType,
        profileId: String = "girl_01_ayesha",
        overrideMode: AyeshaMode? = null,
        overrideCustomCharacterId: String? = null
    ) {
        if (_callState.value.isInCall) return

        scope.launch {
            val apiKey = keystoreManager.getApiKey()
            if (apiKey.isNullOrBlank()) {
                _callState.value = _callState.value.copy(
                    errorMessageBn = "প্রথমে যাচাইকৃত Gemini API কী যোগ করুন।"
                )
                return@launch
            }

            val profile = GirlProfiles.findById(profileId)
            activeProfileId = profile.id

            val settings = settingsRepository.settings.first()
            val relation = repository.getOrCreateRelation(profile.id)
            val mode = overrideMode ?: AyeshaMode.fromId(relation.modeId)
            val customCharId = overrideCustomCharacterId ?: settings.selectedCustomCharacterId
            val customChar = if (mode == AyeshaMode.CUSTOM && !customCharId.isNullOrBlank()) {
                repository.getCustomCharacter(customCharId)
            } else {
                null
            }

            val effectiveVoice = VoiceCatalog.findByName(
                if (mode == AyeshaMode.CUSTOM && customChar != null) customChar.voiceName else profile.voiceName
            )
            val effectivePitch = if (mode == AyeshaMode.CUSTOM && customChar != null) {
                settings.voicePitch
            } else {
                profile.voicePitch
            }
            val effectiveSpeed = if (mode == AyeshaMode.CUSTOM && customChar != null) {
                settings.voiceSpeed
            } else {
                profile.voiceSpeed
            }

            val memories = if (settings.memoryEnabled) {
                repository.getMemoriesForCharacter(profile.id)
            } else {
                emptyList()
            }
            val recentChats = repository.getRecentChatMessages(profile.id, 14)

            val initialOutfit = profile.outfit
            val dateScenario = DateScenario.fromId(relation.dateScenarioId)
            val bondStage = BondStage.fromPoints(relation.bondPoints)

            val instruction = SystemInstructionBuilder.build(
                settings = settings,
                mode = mode,
                customCharacter = customChar,
                memories = memories,
                effectiveVoice = effectiveVoice,
                initialOutfit = initialOutfit,
                girlProfile = profile,
                relation = relation,
                recentChatMessages = recentChats
            )

            val displayName = when {
                mode == AyeshaMode.CUSTOM && relation.customName.isNotBlank() -> relation.customName.trim()
                mode == AyeshaMode.CUSTOM && customChar != null && customChar.name.isNotBlank() -> customChar.name.trim()
                else -> profile.nameBn
            }

            outfitChangeCount = 0
            videoEncoder.resetThrottle()
            synchronized(callTranscriptLines) { callTranscriptLines.clear() }

            _callState.value = LiveCallUiState(
                isInCall = true,
                callType = callType,
                status = LiveCallStatus.CONNECTING,
                elapsedSeconds = 0L,
                isMuted = false,
                audioRoute = AudioRoute.SPEAKER,
                isCameraOn = (callType == CallType.VIDEO),
                isFrontCamera = true,
                currentOutfit = initialOutfit,
                currentEmotion = AyeshaEmotion.WARM,
                isRomanticMode = true,
                modeTitleBn = mode.titleBn,
                characterName = displayName,
                profileId = profile.id,
                errorMessageBn = null
            )

            val fgIntent = Intent(context, CallForegroundService::class.java).apply {
                action = CallForegroundService.ACTION_START_CALL
                putExtra(CallForegroundService.EXTRA_USE_CAMERA, callType == CallType.VIDEO)
            }
            ContextCompat.startForegroundService(context, fgIntent)

            val client = GeminiLiveClient(
                scope = scope,
                onStatusChanged = { newStatus ->
                    _callState.update { it.copy(status = newStatus) }
                },
                onAudioReceived = { pcm24k ->
                    audioEngine.enqueueOutputPcm(pcm24k)
                },
                onInterrupted = {
                    audioEngine.clearPlaybackQueue()
                },
                onTranscriptReceived = { text ->
                    appendTranscriptLine("User", text)
                },
                onModelTranscriptReceived = { text ->
                    appendTranscriptLine(displayName, text)
                },
                onToolCall = { name, args ->
                    handleToolCall(name, args)
                },
                onError = { errBn ->
                    _callState.update {
                        it.copy(
                            status = LiveCallStatus.ERROR,
                            errorMessageBn = errBn
                        )
                    }
                }
            )
            liveClient = client
            val initialGreeting = SystemInstructionBuilder.buildInitialGreeting(
                mode = mode,
                customCharacter = customChar,
                dateScenario = dateScenario,
                bondStage = bondStage,
                girlProfile = profile,
                relation = relation,
                recentChatMessages = recentChats
            )
            client.connect(
                LiveSessionConfig(
                    apiKey = apiKey,
                    voiceName = effectiveVoice.name,
                    systemInstruction = instruction,
                    includeMemoryTools = settings.memoryEnabled,
                    turnPauseMs = settings.turnPauseMs,
                    initialGreetingPrompt = initialGreeting
                )
            )

            audioEngine.start(
                scope = scope,
                voicePitch = effectivePitch,
                voiceSpeed = effectiveSpeed,
                onPcmCaptured = { pcm16k ->
                    val status = _callState.value.status
                    if (status != LiveCallStatus.CONNECTING && status != LiveCallStatus.ERROR) {
                        liveClient?.sendPcmAudio(pcm16k)
                    }
                },
                onPlaybackActiveChanged = { playing ->
                    if (!playing) {
                        _callState.update {
                            if (it.status == LiveCallStatus.SPEAKING) {
                                it.copy(status = LiveCallStatus.LISTENING)
                            } else {
                                it
                            }
                        }
                    }
                }
            )

            startTimersAndAmplitudeSync()
        }
    }

    private suspend fun handleToolCall(
        name: String,
        args: Map<String, Any?>
    ): Map<String, Any?> {
        return when (name) {
            "save_memory" -> {
                val enabled = settingsRepository.settings.first().memoryEnabled
                if (!enabled) {
                    return mapOf("success" to false, "error" to "ব্যবহারকারী স্মৃতি সংরক্ষণ বন্ধ রেখেছেন।")
                }
                val key = args["key"]?.toString().orEmpty()
                val value = args["value"]?.toString().orEmpty()
                val saved = repository.saveMemory(activeProfileId, key, value)
                if (saved) {
                    mapOf("success" to true, "message" to "স্থানীয়ভাবে সংরক্ষণ করা হয়েছে।")
                } else {
                    mapOf("success" to false, "error" to "গোপন বা সংবেদনশীল তথ্য (পাসওয়ার্ড/ওটিপি/পিন/কার্ড) সংরক্ষণ করা যাবে না।")
                }
            }
            "delete_memory" -> {
                val key = args["key"]?.toString().orEmpty()
                val deleted = repository.deleteMemoryByKey(activeProfileId, key)
                mapOf("success" to deleted)
            }
            "web_search" -> {
                val query = args["query"]?.toString().orEmpty()
                val apiKey = keystoreManager.getApiKey().orEmpty()
                liveWebSearchService.search(apiKey, query)
            }
            "change_ayesha_outfit" -> {
                val requested = args["outfit_id"]?.toString()
                val current = _callState.value.currentOutfit
                val nextOutfit = AyeshaOutfit.fromIdOrCycle(requested, current)
                _callState.update { it.copy(currentOutfit = nextOutfit) }
                outfitChangeCount++
                mapOf(
                    "success" to true,
                    "outfit_id" to nextOutfit.id,
                    "outfit_label_bn" to nextOutfit.labelBn,
                    "style_details" to nextOutfit.styleDetailsBn,
                    "figure_fit" to nextOutfit.figureAttractionBn,
                    "charm_cue" to nextOutfit.charmCueBn,
                    "romance_tier" to nextOutfit.romanceTier.labelBn,
                    "romance_intensity" to nextOutfit.romanceTier.intensityGuide,
                    "message" to "পোশাক পরিবর্তন করে এখন ${nextOutfit.labelBn} (${nextOutfit.styleDetailsBn}) পরেছো! রোমাঞ্চ স্তর: ${nextOutfit.romanceTier.labelBn}।"
                )
            }
            "set_ayesha_emotion" -> {
                val emotion = AyeshaEmotion.fromId(args["emotion"]?.toString())
                _callState.update { it.copy(currentEmotion = emotion) }
                mapOf(
                    "success" to true,
                    "emotion" to emotion.id,
                    "emotion_label_bn" to emotion.labelBn
                )
            }
            else -> mapOf("success" to false, "error" to "অজানা টুল: $name")
        }
    }

    private fun appendTranscriptLine(speaker: String, chunk: String) {
        val clean = chunk.trim()
        if (clean.isEmpty()) return
        synchronized(callTranscriptLines) {
            if (callTranscriptLines.size < 400) {
                callTranscriptLines.add("$speaker: $clean")
            }
        }
    }

    private fun startTimersAndAmplitudeSync() {
        timerJob?.cancel()
        timerJob = scope.launch {
            while (isActive && _callState.value.isInCall) {
                delay(1000L)
                _callState.update { state ->
                    if (state.isInCall && state.status != LiveCallStatus.ERROR) {
                        state.copy(elapsedSeconds = state.elapsedSeconds + 1)
                    } else {
                        state
                    }
                }
            }
        }

        amplitudeJob?.cancel()
        amplitudeJob = scope.launch {
            while (isActive && _callState.value.isInCall) {
                val mic = audioEngine.micAmplitude.value
                val spk = audioEngine.speakerAmplitude.value
                val combined = maxOf(mic, spk)
                _callState.update { state ->
                    if (state.orbAmplitude != combined || state.speakerAmplitude != spk) {
                        state.copy(orbAmplitude = combined, speakerAmplitude = spk)
                    } else {
                        state
                    }
                }
                delay(45L)
            }
        }
    }

    fun submitCameraFrame(imageProxy: ImageProxy) {
        val state = _callState.value
        if (!state.isInCall || !state.isCameraOn) {
            imageProxy.close()
            return
        }
        videoEncoder.processCameraProxy(imageProxy) { jpeg ->
            liveClient?.sendImageFrame(jpeg)
        }
    }

    fun toggleMute() {
        val muted = audioEngine.toggleMute()
        _callState.value = _callState.value.copy(isMuted = muted)
    }

    fun cycleAudioRoute() {
        val route = audioEngine.cycleAudioRoute()
        _callState.value = _callState.value.copy(audioRoute = route)
    }

    fun toggleCamera() {
        val next = !_callState.value.isCameraOn
        _callState.value = _callState.value.copy(isCameraOn = next)
        val intent = Intent(context, CallForegroundService::class.java).apply {
            action = CallForegroundService.ACTION_UPDATE_CAMERA
            putExtra(CallForegroundService.EXTRA_USE_CAMERA, next)
        }
        context.startService(intent)
    }

    fun switchCameraFacing() {
        _callState.value = _callState.value.copy(
            isFrontCamera = !_callState.value.isFrontCamera
        )
    }

    fun clearError() {
        _callState.value = _callState.value.copy(errorMessageBn = null)
    }

    fun endCall() {
        val snapshot = _callState.value
        if (!snapshot.isInCall && liveClient == null) return

        timerJob?.cancel()
        timerJob = null
        amplitudeJob?.cancel()
        amplitudeJob = null

        audioEngine.stop()
        liveClient?.disconnect()
        liveClient = null

        context.startService(
            Intent(context, CallForegroundService::class.java).setAction(
                CallForegroundService.ACTION_STOP_SERVICE
            )
        )

        val duration = snapshot.elapsedSeconds
        val transcriptListSnapshot = synchronized(callTranscriptLines) {
            val copy = callTranscriptLines.toList()
            callTranscriptLines.clear()
            copy
        }
        val transcriptSnapshot = transcriptListSnapshot.joinToString("\n")
        val profileIdSnapshot = activeProfileId

        _callState.value = LiveCallUiState()

        if (duration > 0) {
            scope.launch(Dispatchers.IO) {
                repository.insertCallHistory(
                    callType = snapshot.callType.id,
                    durationSeconds = duration,
                    modeName = snapshot.modeTitleBn,
                    characterName = snapshot.characterName
                )

                // Save call-to-chat continuity entry so text chat picks up seamlessly after call
                val lastLinesSummary = transcriptListSnapshot
                    .takeLast(3)
                    .joinToString(" • ")
                    .take(180)
                val continuityText = if (lastLinesSummary.isNotBlank()) {
                    "${snapshot.callType.labelBn} (${duration} সেঃ) — $lastLinesSummary"
                } else {
                    "${snapshot.callType.labelBn} সম্পন্ন হয়েছে (${duration} সেকেন্ড)"
                }
                repository.appendChatMessage(
                    profileId = profileIdSnapshot,
                    sender = ChatMessageEntity.SENDER_GIRL,
                    text = continuityText,
                    source = ChatMessageEntity.SOURCE_CALL
                )

                if (duration >= 8L) {
                    val timePoints = (6 + (duration / 15L).toInt()).coerceIn(6, 40)
                    repository.addBondPointsForProfile(profileIdSnapshot, timePoints)
                    settingsRepository.addBondPoints(timePoints)
                }

                if (duration >= 8L && transcriptSnapshot.length >= 25) {
                    val settings = settingsRepository.settings.first()
                    val apiKey = keystoreManager.getApiKey()
                    if (settings.memoryEnabled && !apiKey.isNullOrBlank()) {
                        val existingKeys = repository.getMemoriesForCharacter(profileIdSnapshot)
                            .map { it.factKey }
                        val extracted = callAutoMemorySummarizer.extractMemories(
                            apiKey = apiKey,
                            transcript = transcriptSnapshot,
                            existingKeys = existingKeys
                        )
                        extracted.forEach { fact ->
                            repository.saveMemory(profileIdSnapshot, fact.key, fact.value)
                        }
                        if (extracted.isNotEmpty()) {
                            val memPts = (extracted.size * 2).coerceAtMost(10)
                            repository.addBondPointsForProfile(profileIdSnapshot, memPts)
                            settingsRepository.addBondPoints(memPts)
                        }
                    }
                }
            }
        }
    }
}
