package com.example.busgame

import android.content.Context
import com.example.data.KeystoreManager
import com.example.data.db.ChatMessageEntity
import com.example.live.TextChatResult
import com.example.live.TextChatService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

/**
 * Shared real-time simulation engine for the Bangladeshi 3D Open-World Bus Simulator.
 * Handles vehicle physics, AI Helper autopilot, seamless chunk distance tracking,
 * walking & highway hotel eating, ticket fare collection, and Bengali NPC voice dialogue.
 */
class BusGameEngine(
    context: Context,
    private val scope: CoroutineScope,
    private val keystoreManager: KeystoreManager,
    private val textChatService: TextChatService
) {
    private val audioEngine = BusAudioEngine(context)

    private val _state = MutableStateFlow(BusGameUiState())
    val state: StateFlow<BusGameUiState> = _state.asStateFlow()

    @Volatile
    var worldZ: Float = 0f
        private set

    @Volatile
    var busX: Float = 2.1f
        private set

    @Volatile
    var busHeadingDeg: Float = 0f
        private set

    @Volatile
    var wheelSpinDeg: Float = 0f
        private set

    @Volatile
    var wiperPhase: Float = 0f
        private set

    @Volatile
    private var throttleHeld: Boolean = false

    @Volatile
    private var brakeHeld: Boolean = false

    @Volatile
    private var steerLeftHeld: Boolean = false

    @Volatile
    private var steerRightHeld: Boolean = false

    @Volatile
    private var walkJoyX: Float = 0f

    @Volatile
    private var walkJoyY: Float = 0f

    private var simJob: Job? = null
    private var recordTimerJob: Job? = null
    private var activeBridgeOrStopCounter = 0

    fun startSimulation() {
        if (simJob?.isActive == true) return
        simJob = scope.launch {
            var lastTimeNs = System.nanoTime()
            var staminaAccum = 0f
            while (isActive) {
                delay(16L) // ~60 FPS physics step
                val now = System.nanoTime()
                val dt = ((now - lastTimeNs) / 1_000_000_000f).coerceIn(0.005f, 0.05f)
                lastTimeNs = now

                val cur = _state.value
                var speed = cur.speedKmh
                var steer = cur.steeringAngle

                if (!cur.isWalking) {
                    if (cur.role == PlayerRole.HELPER) {
                        // AI Helper takes the wheel smoothly along the Bangladeshi highway!
                        val targetCruise = when (cur.weather) {
                            WeatherCycle.FOG, WeatherCycle.RAIN -> 48f
                            else -> 64f
                        }
                        speed = if (speed < targetCruise) {
                            (speed + 18f * dt).coerceAtMost(targetCruise)
                        } else {
                            (speed - 12f * dt).coerceAtLeast(targetCruise)
                        }
                        // Gently keep bus in left lane (busX ~ 2.1f in Bangladeshi left-hand traffic)
                        val laneError = 2.1f - busX
                        steer = (laneError * 10f).coerceIn(-12f, 12f)
                        busX = (busX + laneError * 1.8f * dt).coerceIn(-4.2f, 4.2f)
                        busHeadingDeg = steer * 0.4f
                    } else {
                        // Manual Player Driving
                        if (throttleHeld) {
                            val staminaFactor = if (cur.stamina > 12) 1f else 0.55f
                            speed = (speed + 36f * staminaFactor * dt).coerceAtMost(105f)
                        } else if (brakeHeld) {
                            speed = if (speed > 2f) {
                                (speed - 58f * dt).coerceAtLeast(0f)
                            } else {
                                (speed - 18f * dt).coerceAtLeast(-22f)
                            }
                        } else {
                            // Rolling & wind drag
                            speed = when {
                                speed > 0.5f -> (speed - 11f * dt).coerceAtLeast(0f)
                                speed < -0.5f -> (speed + 14f * dt).coerceAtLeast(0f)
                                else -> 0f
                            }
                        }

                        val targetSteer = when {
                            steerLeftHeld && !steerRightHeld -> -28f
                            steerRightHeld && !steerLeftHeld -> 28f
                            else -> 0f
                        }
                        steer += (targetSteer - steer) * (10f * dt).coerceAtMost(1f)

                        if (abs(speed) > 0.4f) {
                            val dirSign = if (speed >= 0f) 1f else -1f
                            val lateralVel = (steer / 28f) * (abs(speed) / 3.6f) * 0.24f * dirSign
                            busX = (busX + lateralVel * dt).coerceIn(-4.4f, 4.4f)
                            busHeadingDeg = (steer * 0.35f * dirSign).coerceIn(-12f, 12f)
                        } else {
                            busHeadingDeg *= 0.88f
                        }
                    }

                    val metersPerSec = speed / 3.6f
                    worldZ += metersPerSec * dt
                    wheelSpinDeg = (wheelSpinDeg + metersPerSec * 72f * dt) % 360f
                    if (cur.wipersOn || cur.weather == WeatherCycle.RAIN) {
                        wiperPhase = (wiperPhase + dt * 3.8f) % (Math.PI.toFloat() * 2f)
                    }

                    val newKm = cur.distanceKm + (abs(metersPerSec) * dt) / 1000f
                    // Procedural zone check every 180 meters (Hotel -> Bridge -> Market -> Stop)
                    val segmentIndex = ((worldZ.coerceAtLeast(0f) / 180f).toInt()) % cur.activeRoute.landmarksBn.size
                    val landmark = cur.activeRoute.landmarksBn[segmentIndex]
                    val modInSegment = ((worldZ % 180f) + 180f) % 180f
                    val isNearHotelNow = abs(speed) < 8f && (modInSegment < 55f || modInSegment > 135f)
                    val isNearStopNow = abs(speed) < 8f

                    staminaAccum += if (abs(speed) > 10f && cur.role == PlayerRole.DRIVER) dt * 0.45f else 0f
                    var nextStamina = cur.stamina
                    if (staminaAccum >= 1f) {
                        nextStamina = (nextStamina - 1).coerceAtLeast(5)
                        staminaAccum -= 1f
                    }

                    _state.update {
                        it.copy(
                            speedKmh = speed,
                            steeringAngle = steer,
                            distanceKm = newKm,
                            currentLandmarkBn = landmark,
                            nearHotel = isNearHotelNow,
                            nearStopNpc = isNearStopNow,
                            stamina = nextStamina
                        )
                    }
                } else {
                    // Driver Walking Mode beside parked bus & highway hotel
                    val walkSpeed = 4.2f
                    val nx = (cur.walkerX + walkJoyX * walkSpeed * dt).coerceIn(-10f, 10f)
                    val nz = (cur.walkerZ + walkJoyY * walkSpeed * dt).coerceIn(-14f, 14f)
                    val nearHotelDoor = nx >= 3.0f
                    _state.update {
                        it.copy(
                            walkerX = nx,
                            walkerZ = nz,
                            nearHotel = nearHotelDoor,
                            nearStopNpc = true
                        )
                    }
                }
            }
        }
    }

    fun stopSimulation() {
        simJob?.cancel()
        simJob = null
        recordTimerJob?.cancel()
        recordTimerJob = null
        audioEngine.stopHydraulicHorn()
    }

    fun setThrottleHeld(held: Boolean) {
        throttleHeld = held
    }

    fun setBrakeHeld(held: Boolean) {
        brakeHeld = held
    }

    fun setSteerLeftHeld(held: Boolean) {
        steerLeftHeld = held
    }

    fun setSteerRightHeld(held: Boolean) {
        steerRightHeld = held
    }

    fun setWalkJoystick(x: Float, y: Float) {
        walkJoyX = x.coerceIn(-1f, 1f)
        walkJoyY = y.coerceIn(-1f, 1f)
    }

    fun setHornHeld(held: Boolean) {
        _state.update { it.copy(hornActive = held) }
        if (held) {
            audioEngine.startHydraulicHorn(scope)
        } else {
            audioEngine.stopHydraulicHorn()
        }
    }

    fun cycleCamera() {
        _state.update { cur ->
            val order = if (cur.isWalking) {
                listOf(CameraMode.WALKING)
            } else {
                listOf(CameraMode.THIRD_PERSON, CameraMode.COCKPIT, CameraMode.INTERIOR_AISLE)
            }
            val nextIdx = (order.indexOf(cur.cameraMode) + 1) % order.size
            cur.copy(cameraMode = order[nextIdx])
        }
    }

    fun toggleHeadlights() {
        audioEngine.playShortChime(scope, 520.0)
        _state.update { it.copy(headlightsOn = !it.headlightsOn) }
    }

    fun toggleWipers() {
        audioEngine.playShortChime(scope, 440.0)
        _state.update { it.copy(wipersOn = !it.wipersOn) }
    }

    fun toggleLeftIndicator() {
        _state.update {
            it.copy(
                leftIndicatorOn = !it.leftIndicatorOn,
                rightIndicatorOn = false
            )
        }
    }

    fun toggleRightIndicator() {
        _state.update {
            it.copy(
                rightIndicatorOn = !it.rightIndicatorOn,
                leftIndicatorOn = false
            )
        }
    }

    fun toggleRoleDriverHelper() {
        audioEngine.playShortChime(scope, 700.0)
        _state.update { cur ->
            if (cur.isWalking) {
                return@update cur.copy(statusToastBn = "আগে বাসে উঠুন, তারপর রোল বদল করুন।")
            }
            if (cur.role == PlayerRole.DRIVER) {
                cur.copy(
                    role = PlayerRole.HELPER,
                    cameraMode = CameraMode.INTERIOR_AISLE,
                    showInteriorPanel = true,
                    statusToastBn = "হেল্পার সুমন এখন বাস চালাচ্ছে — আপনি ভেতরে ভাড়া ও যাত্রী সামলান!"
                )
            } else {
                cur.copy(
                    role = PlayerRole.DRIVER,
                    cameraMode = CameraMode.THIRD_PERSON,
                    showInteriorPanel = false,
                    statusToastBn = "আপনি আবার চালকের সিটে বসেছেন!"
                )
            }
        }
    }

    fun toggleExitEnterBus() {
        audioEngine.playShortChime(scope, 580.0)
        _state.update { cur ->
            if (!cur.isWalking) {
                if (abs(cur.speedKmh) > 6f) {
                    return@update cur.copy(statusToastBn = "বাস থেকে নামতে হলে আগে ব্রেক ধরে বাস থামান!")
                }
                cur.copy(
                    isWalking = true,
                    speedKmh = 0f,
                    role = PlayerRole.DRIVER,
                    cameraMode = CameraMode.WALKING,
                    walkerX = 2.6f,
                    walkerZ = 0.5f,
                    nearHotel = true,
                    showInteriorPanel = false,
                    statusToastBn = "আপনি বাস থেকে নেমেছেন — হাইওয়ে হোটেলে যেতে ডানে হাঁটুন!"
                )
            } else {
                cur.copy(
                    isWalking = false,
                    cameraMode = CameraMode.THIRD_PERSON,
                    showHotelDialog = false,
                    statusToastBn = "আবার বাসে উঠেছেন — যাত্রা শুরু করুন!"
                )
            }
        }
    }

    fun setRoute(route: BangladeshiRoute) {
        worldZ = 0f
        _state.update {
            it.copy(
                activeRoute = route,
                currentLandmarkBn = route.landmarksBn.first(),
                statusToastBn = "${route.titleBn} রুটে বাস সেট করা হয়েছে!"
            )
        }
    }

    fun setLivery(livery: BusLivery) {
        _state.update {
            it.copy(
                busLivery = livery,
                statusToastBn = "${livery.nameBn} রঙ লাগানো হয়েছে!"
            )
        }
    }

    fun setWeather(weather: WeatherCycle) {
        _state.update {
            it.copy(
                weather = weather,
                headlightsOn = weather == WeatherCycle.NIGHT || weather == WeatherCycle.FOG || it.headlightsOn,
                wipersOn = weather == WeatherCycle.RAIN
            )
        }
    }

    fun setOrientationPref(pref: ScreenOrientationPref) {
        _state.update { it.copy(orientationPref = pref) }
    }

    fun toggleSwapControls() {
        _state.update { it.copy(swapControlsLeftRight = !it.swapControlsLeftRight) }
    }

    fun toggleHideHudWhileRecording() {
        _state.update { it.copy(hideHudWhileRecording = !it.hideHudWhileRecording) }
    }

    fun setRecordingState(recording: Boolean, toastBn: String? = null) {
        scope.launch(Dispatchers.Main.immediate) {
            recordTimerJob?.cancel()
            _state.update {
                it.copy(
                    isRecording = recording,
                    recordingSeconds = 0L,
                    statusToastBn = toastBn ?: it.statusToastBn
                )
            }
            if (recording) {
                recordTimerJob = scope.launch {
                    while (isActive) {
                        delay(1000L)
                        _state.update { st ->
                            if (st.isRecording) st.copy(recordingSeconds = st.recordingSeconds + 1) else st
                        }
                    }
                }
            }
        }
    }

    fun openHotelMenu(open: Boolean) {
        _state.update { it.copy(showHotelDialog = open) }
    }

    fun openInteriorPanel(open: Boolean) {
        _state.update {
            it.copy(
                showInteriorPanel = open,
                cameraMode = if (open && !it.isWalking) CameraMode.INTERIOR_AISLE else it.cameraMode
            )
        }
    }

    fun openCustomizer(open: Boolean) {
        _state.update { it.copy(showCustomizerDialog = open) }
    }

    fun orderHotelFood(item: HotelFoodItem) {
        audioEngine.playShortChime(scope, 780.0)
        _state.update { cur ->
            if (cur.cashTaka < item.priceTaka) {
                return@update cur.copy(statusToastBn = "টাকা কম আছে! যাত্রীদের ভাড়া কেটে আরও টাকা জমান।")
            }
            val nextStamina = (cur.stamina + item.staminaRestore).coerceAtMost(100)
            audioEngine.speakBengali(item.commentBn, isFemale = false)
            cur.copy(
                cashTaka = cur.cashTaka - item.priceTaka,
                stamina = nextStamina,
                statusToastBn = "${item.nameBn} খেয়ে এনার্জি $nextStamina% হয়েছে!"
            )
        }
    }

    fun collectPassengerFare(passengerId: String) {
        audioEngine.playShortChime(scope, 880.0)
        _state.update { cur ->
            val target = cur.passengers.firstOrNull { it.id == passengerId } ?: return@update cur
            if (target.farePaid) {
                return@update cur.copy(statusToastBn = "${target.nameBn} আগেই ভাড়া পরিশোধ করেছেন!")
            }
            val updated = cur.passengers.map {
                if (it.id == passengerId) it.copy(farePaid = true) else it
            }
            audioEngine.speakBengali(
                "এই যে ${target.nameBn}, আপনার ${target.destinationBn}-এর টিকিট!",
                isFemale = target.isModernFemale
            )
            cur.copy(
                passengers = updated,
                cashTaka = cur.cashTaka + target.fareTaka,
                statusToastBn = "${target.nameBn}-এর ভাড়া +${target.fareTaka}৳ সংগ্রহ হয়েছে!"
            )
        }
    }

    fun servePassengerSnack(passengerId: String) {
        audioEngine.playShortChime(scope, 740.0)
        _state.update { cur ->
            val target = cur.passengers.firstOrNull { it.id == passengerId } ?: return@update cur
            val updated = cur.passengers.map {
                if (it.id == passengerId) it.copy(servedSnack = true) else it
            }
            cur.copy(
                passengers = updated,
                cashTaka = cur.cashTaka + 30,
                statusToastBn = "${target.nameBn}-কে পানি ও নাস্তা দেওয়া হয়েছে (+৩০৳)!"
            )
        }
    }

    fun startDialogueWith(npc: HighwayNpc) {
        _state.update {
            it.copy(
                activeDialogueNpc = npc,
                dialogueHistory = listOf(
                    DialogueEntry(speakerBn = npc.nameBn, textBn = npc.greetingBn, isPlayer = false)
                )
            )
        }
        audioEngine.speakBengali(npc.greetingBn, isFemale = npc.isModernFemale)
    }

    fun talkToPassenger(passenger: BusPassenger) {
        val npc = HighwayNpc(
            id = passenger.id,
            nameBn = "${passenger.nameBn} (সিট ${passenger.seatLabel})",
            roleBn = passenger.personaTagBn,
            isModernFemale = passenger.isModernFemale,
            greetingBn = passenger.moodLineBn,
            quickRepliesBn = listOf(
                "কেমন লাগছে যাত্রা?",
                "টিকিট ও নাস্তা লাগবে কি?",
                "বাংলাদেশের হাইওয়ে দারুণ না?"
            ),
            cannedFunnyResponsesBn = listOf(
                if (passenger.isModernFemale) {
                    "ভীষণ ভালো লাগছে! আপনার সাথে কথা বলতে বলতেই তো পথ শেষ হয়ে যাচ্ছে!"
                } else {
                    "একদম জমে ক্ষীর ওস্তাদ! এরকম কোচ আর সার্ভিস সারা বাংলাদেশে কম আছে!"
                },
                "সামনের হোটেলে চা বিরতি দিলে কিন্তু আমিও এক কাপ খাব!",
                "হর্ন বাজালে বেশ মজা লাগে, একদম আসল হাইওয়ের ফিল!"
            )
        )
        startDialogueWith(npc)
    }

    fun closeDialogue() {
        audioEngine.stopVoiceRecognition()
        _state.update {
            it.copy(
                activeDialogueNpc = null,
                isListeningVoice = false,
                isGeneratingNpcReply = false
            )
        }
    }

    fun startMicrophoneDialogue() {
        if (_state.value.activeDialogueNpc == null) {
            val defaultNpc = if (_state.value.nearHotel) BusNpcCatalog.hotelMaster else BusNpcCatalog.tanishaStop
            startDialogueWith(defaultNpc)
        }
        _state.update { it.copy(isListeningVoice = true, statusToastBn = "বাংলায় কথা বলুন...") }
        audioEngine.startVoiceRecognition(
            onResult = { spokenText ->
                _state.update { it.copy(isListeningVoice = false) }
                sendDialogueLine(spokenText)
            },
            onError = { errBn ->
                _state.update { it.copy(isListeningVoice = false, statusToastBn = errBn) }
            }
        )
    }

    fun sendDialogueLine(userText: String) {
        val clean = userText.trim()
        val npc = _state.value.activeDialogueNpc ?: return
        if (clean.isEmpty()) return

        _state.update {
            it.copy(
                dialogueHistory = it.dialogueHistory + DialogueEntry("আপনি", clean, isPlayer = true),
                isGeneratingNpcReply = true
            )
        }

        scope.launch {
            val apiKey = keystoreManager.getApiKey()
            val reply = if (!apiKey.isNullOrBlank()) {
                withContext(Dispatchers.IO) {
                    val sys = """
                        You are ${npc.nameBn} (${npc.roleBn}) inside a lively 3D Bangladeshi Open-World Bus Simulator game.
                        Route: ${_state.value.activeRoute.titleBn}, Current spot: ${_state.value.currentLandmarkBn}.
                        Speak naturally, humorously, and tastefully in Bangladeshi Bengali (1-2 short sentences, fun highway banter, zero offensive/explicit content).
                    """.trimIndent()
                    when (val res = textChatService.sendMessage(apiKey, sys, emptyList<ChatMessageEntity>(), clean)) {
                        is TextChatResult.Success -> res.replyText
                        is TextChatResult.Error -> npc.cannedFunnyResponsesBn.random()
                    }
                }
            } else {
                delay(240)
                npc.cannedFunnyResponsesBn.random()
            }

            _state.update {
                it.copy(
                    dialogueHistory = it.dialogueHistory + DialogueEntry(npc.nameBn, reply, isPlayer = false),
                    isGeneratingNpcReply = false
                )
            }
            audioEngine.speakBengali(reply, isFemale = npc.isModernFemale)
        }
    }

    fun clearToast() {
        _state.update { it.copy(statusToastBn = null) }
    }

    fun release() {
        stopSimulation()
        audioEngine.release()
    }
}
