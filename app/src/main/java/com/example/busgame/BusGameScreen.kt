package com.example.busgame

import android.Manifest
import android.app.Activity
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.opengl.GLSurfaceView
import android.view.MotionEvent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.AyeshaIcons
import com.example.ui.components.formatDurationBn
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavySurface
import com.example.ui.theme.RoseDanger
import com.example.ui.theme.TealSuccess
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Full-screen 3D Bangladeshi Open-World Bus Simulator playable in BOTH Portrait and Landscape.
 * Default Easy Controls:
 *  - Left Hand: Accelerator ("টান") & Brake/Reverse ("ব্রেক")
 *  - Right Hand: 2 Easy Directional Buttons ("◀ বামে" & "ডানে ▶"), NO round steering wheel!
 * Includes built-in clean OpenGL-to-MP4 screen recorder (no external recorder needed,
 * recorded video contains ZERO buttons, and on-screen HUD hides automatically while recording).
 */
@Composable
fun BusGameScreen(
    engine: BusGameEngine,
    onExitGame: () -> Unit,
    modifier: Modifier = Modifier,
    enableGlSurface: Boolean = true
) {
    BackHandler { onExitGame() }

    val context = LocalContext.current
    val activity = context as? Activity
    val state by engine.state.collectAsStateWithLifecycle()
    val recorder = remember(context) { GlScreenRecorder(context.applicationContext) }
    var glViewRef by remember { mutableStateOf<GLSurfaceView?>(null) }
    var forceShowHudWhileRecording by remember { mutableStateOf(false) }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            engine.startMicrophoneDialogue()
        } else {
            engine.openCustomizer(false)
        }
    }

    fun tryMicrophoneTalk() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            engine.startMicrophoneDialogue()
        } else {
            micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(state.orientationPref) {
        activity?.requestedOrientation = when (state.orientationPref) {
            ScreenOrientationPref.AUTO -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            ScreenOrientationPref.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            ScreenOrientationPref.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
    }

    LaunchedEffect(state.statusToastBn) {
        if (state.statusToastBn != null) {
            delay(3200)
            engine.clearToast()
        }
    }

    DisposableEffect(Unit) {
        engine.startSimulation()
        onDispose {
            if (recorder.isActive) {
                recorder.requestStop { _, _ -> }
            }
            engine.stopSimulation()
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // Hide visual HUD controls when recording (if clean mode active) while keeping controls interactive!
    val hudAlpha = if (state.isRecording && state.hideHudWhileRecording && !forceShowHudWhileRecording) 0f else 1f

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(NavyDeep)
            .testTag("bus_game_screen")
    ) {
        val isLandscape = maxWidth > maxHeight

        // 1. Live 3D OpenGL ES Bangladeshi World Canvas (always 100% clean)
        if (enableGlSurface) {
            AndroidView(
                factory = { ctx ->
                    GLSurfaceView(ctx).apply {
                        setEGLContextClientVersion(2)
                        preserveEGLContextOnPause = true
                        setRenderer(OpenGlBusRenderer(engine, recorder))
                        renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                        glViewRef = this
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF143A28)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${state.activeRoute.titleBn} • ${state.currentLandmarkBn}",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
            }
        }

        // 2. Top Bengali Highway Banner, Telemetry & Recording Controls
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .align(Alignment.TopCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(hudAlpha),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = NavySurface.copy(alpha = 0.85f),
                        shape = CircleShape,
                        modifier = Modifier.size(44.dp)
                    ) {
                        IconButton(
                            onClick = onExitGame,
                            modifier = Modifier.testTag("bus_exit_to_app_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "অ্যাপে ফিরুন",
                                tint = Color.White
                            )
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    Surface(
                        color = NavySurface.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, Color(0xFF1E8E49))
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)) {
                            Text(
                                text = state.activeRoute.bannerBn,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF7CF49D),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${state.currentLandmarkBn} • ${abs(state.speedKmh).roundToInt()} কিমি/ঘণ্টা • ${state.cashTaka}৳ • এনার্জি ${state.stamina}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(Modifier.width(6.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    // Built-in Clean Screen Recorder Toggle
                    Surface(
                        color = if (state.isRecording) RoseDanger else NavySurface.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (state.isRecording) Color.White else RoseDanger),
                        modifier = Modifier
                            .height(42.dp)
                            .clickable {
                                val view = glViewRef
                                if (!state.isRecording) {
                                    forceShowHudWhileRecording = false
                                    if (view == null) {
                                        engine.setRecordingState(true, "রেকর্ডিং শুরু (ক্লিন মোড)!")
                                    } else {
                                        recorder.requestStart(view.width, view.height) { ok, msg ->
                                            engine.setRecordingState(ok, msg)
                                        }
                                    }
                                } else {
                                    if (view == null) {
                                        engine.setRecordingState(false, "রেকর্ডিং বন্ধ হয়েছে।")
                                    } else {
                                        recorder.requestStop { _, msg ->
                                            engine.setRecordingState(false, msg)
                                        }
                                    }
                                }
                            }
                            .testTag("bus_record_btn")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(if (state.isRecording) Color.White else RoseDanger)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = if (state.isRecording) formatDurationBn(state.recordingSeconds) else "রেকর্ড",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Orientation quick switch (Portrait / Landscape / Auto)
                    Surface(
                        color = NavySurface.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(42.dp)
                            .clickable {
                                val next = when (state.orientationPref) {
                                    ScreenOrientationPref.AUTO -> ScreenOrientationPref.LANDSCAPE
                                    ScreenOrientationPref.LANDSCAPE -> ScreenOrientationPref.PORTRAIT
                                    ScreenOrientationPref.PORTRAIT -> ScreenOrientationPref.AUTO
                                }
                                engine.setOrientationPref(next)
                            }
                            .testTag("bus_orientation_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 9.dp)) {
                            Text(
                                text = if (isLandscape) "লম্বা/আড়া" else "সোজা/আড়া",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }

                    // Menu Button (Routes, Livery, Weather, Clean Rec Toggle)
                    Surface(
                        color = NavySurface.copy(alpha = 0.85f),
                        shape = CircleShape,
                        modifier = Modifier.size(42.dp)
                    ) {
                        IconButton(
                            onClick = { engine.openCustomizer(true) },
                            modifier = Modifier.testTag("bus_menu_btn")
                        ) {
                            Icon(Icons.Default.Menu, contentDescription = "মেনু", tint = Color.White)
                        }
                    }
                }
            }

            // Tiny corner stop/show chip shown ONLY when recording has hidden the main HUD
            if (state.isRecording && hudAlpha == 0f) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Surface(
                        color = Color(0x66D32F2F),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .clickable {
                                val view = glViewRef
                                if (view == null) {
                                    engine.setRecordingState(false, "রেকর্ডিং বন্ধ হয়েছে।")
                                } else {
                                    recorder.requestStop { _, msg ->
                                        engine.setRecordingState(false, msg)
                                    }
                                }
                            }
                            .testTag("bus_stop_hidden_rec_btn")
                    ) {
                        Text(
                            text = "● REC ${formatDurationBn(state.recordingSeconds)} • থামান",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Secondary Bengali Quick-Action Strip (Camera, Helper Swap, Exit/Enter, Hotel, Interior Fare, Mic, Lights)
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .alpha(hudAlpha),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SmallHudPill(
                    label = state.cameraMode.labelBn,
                    active = false,
                    tag = "bus_camera_btn",
                    onClick = { engine.cycleCamera() }
                )
                SmallHudPill(
                    label = if (state.role == PlayerRole.DRIVER) "হেল্পারকে দিন" else "ড্রাইভিং নিন",
                    active = state.role == PlayerRole.HELPER,
                    tag = "bus_role_swap_btn",
                    onClick = { engine.toggleRoleDriverHelper() }
                )
                SmallHudPill(
                    label = if (state.isWalking) "বাসে উঠুন" else "বাস থেকে নামুন",
                    active = state.isWalking,
                    tag = "bus_exit_enter_btn",
                    onClick = { engine.toggleExitEnterBus() }
                )
                if (!state.isWalking) {
                    SmallHudPill(
                        label = "ভাড়া/যাত্রী",
                        active = state.showInteriorPanel,
                        tag = "bus_interior_fare_btn",
                        onClick = { engine.openInteriorPanel(true) }
                    )
                }
                if (state.nearHotel) {
                    SmallHudPill(
                        label = "হোটেল ও খাবার",
                        active = state.showHotelDialog,
                        tag = "bus_hotel_btn",
                        onClick = { engine.openHotelMenu(true) }
                    )
                }
                SmallHudPill(
                    label = "মাইক্রোফোন",
                    active = state.isListeningVoice,
                    tag = "bus_mic_talk_btn",
                    onClick = ::tryMicrophoneTalk
                )
            }

            // Status toast banner
            state.statusToastBn?.let { toast ->
                if (hudAlpha > 0f) {
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        color = Color(0xCC11192D),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, TealSuccess.copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = toast,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // 3. Bottom Simple Controls (Still interactive even when hudAlpha == 0f during clean recording!)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = if (isLandscape) 10.dp else 18.dp)
                .alpha(hudAlpha)
        ) {
            if (state.isWalking) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    WalkingJoystick(
                        onMove = { dx, dy -> engine.setWalkJoystick(dx, dy) },
                        modifier = Modifier.testTag("bus_walk_joystick")
                    )

                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SmallHudPill(
                            label = "তানিশার সাথে কথা",
                            active = false,
                            tag = "walk_talk_tanisha_btn",
                            onClick = { engine.startDialogueWith(BusNpcCatalog.tanishaStop) }
                        )
                        SmallHudPill(
                            label = "হাইওয়ে হোটেলে যান",
                            active = false,
                            tag = "walk_hotel_menu_btn",
                            onClick = { engine.openHotelMenu(true) }
                        )
                    }
                }
            } else {
                // Bus Driving Controls:
                // Default: LEFT = Accelerator ("টান") & Brake/Reverse ("ব্রেক"), RIGHT = 2 Simple Arrow Buttons ("◀ বামে" & "ডানে ▶")
                val pedalsBlock: @Composable () -> Unit = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        HoldActionButton(
                            label = "ব্রেক\nরিভার্স",
                            containerColor = RoseDanger.copy(alpha = 0.85f),
                            width = if (isLandscape) 82.dp else 72.dp,
                            height = if (isLandscape) 86.dp else 78.dp,
                            tag = "bus_brake_btn",
                            onHoldChanged = { engine.setBrakeHeld(it) }
                        )
                        HoldActionButton(
                            label = "টান\n(গতি)",
                            containerColor = TealSuccess.copy(alpha = 0.88f),
                            width = if (isLandscape) 88.dp else 78.dp,
                            height = if (isLandscape) 102.dp else 92.dp,
                            tag = "bus_throttle_btn",
                            onHoldChanged = { engine.setThrottleHeld(it) }
                        )
                    }
                }

                val steeringButtonsBlock: @Composable () -> Unit = {
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Easy quick-tap Horn, Headlight, Wiper & Indicators above steering arrows
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            HoldActionButton(
                                label = "হর্ন",
                                containerColor = AmberWarning.copy(alpha = 0.9f),
                                width = 56.dp,
                                height = 40.dp,
                                tag = "bus_horn_btn",
                                onHoldChanged = { engine.setHornHeld(it) }
                            )
                            SmallHudPill(
                                label = if (state.headlightsOn) "লাইট ✓" else "লাইট",
                                active = state.headlightsOn,
                                tag = "bus_light_btn",
                                onClick = { engine.toggleHeadlights() }
                            )
                            SmallHudPill(
                                label = if (state.wipersOn) "ওয়াইপার ✓" else "ওয়াইপার",
                                active = state.wipersOn,
                                tag = "bus_wiper_btn",
                                onClick = { engine.toggleWipers() }
                            )
                        }

                        // NO round steering wheel — only 2 simple large directional buttons!
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            HoldDirectionArrowButton(
                                isLeft = true,
                                label = "বামে",
                                size = if (isLandscape) 78.dp else 70.dp,
                                tag = "bus_steer_left_btn",
                                onHoldChanged = { engine.setSteerLeftHeld(it) }
                            )
                            HoldDirectionArrowButton(
                                isLeft = false,
                                label = "ডানে",
                                size = if (isLandscape) 78.dp else 70.dp,
                                tag = "bus_steer_right_btn",
                                onHoldChanged = { engine.setSteerRightHeld(it) }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    if (!state.swapControlsLeftRight) {
                        pedalsBlock()
                        steeringButtonsBlock()
                    } else {
                        steeringButtonsBlock()
                        pedalsBlock()
                    }
                }
            }
        }
    }

    // Interactive In-Game Modals (100% Bengali)
    if (state.showHotelDialog) {
        HighwayHotelDialog(
            stamina = state.stamina,
            cashTaka = state.cashTaka,
            onOrderFood = { engine.orderHotelFood(it) },
            onTalkHotelManager = { engine.startDialogueWith(BusNpcCatalog.hotelMaster) },
            onDismiss = { engine.openHotelMenu(false) }
        )
    }

    if (state.showInteriorPanel) {
        InteriorPassengersDialog(
            passengers = state.passengers,
            cashTaka = state.cashTaka,
            role = state.role,
            onCollectFare = { engine.collectPassengerFare(it) },
            onServeSnack = { engine.servePassengerSnack(it) },
            onTalkPassenger = {
                engine.openInteriorPanel(false)
                engine.talkToPassenger(it)
            },
            onDismiss = { engine.openInteriorPanel(false) }
        )
    }

    state.activeDialogueNpc?.let { npc ->
        NpcDialogueDialog(
            npc = npc,
            history = state.dialogueHistory,
            isListeningVoice = state.isListeningVoice,
            isGeneratingReply = state.isGeneratingNpcReply,
            onStartMic = ::tryMicrophoneTalk,
            onSendText = { engine.sendDialogueLine(it) },
            onSwitchNpc = { engine.startDialogueWith(it) },
            onDismiss = { engine.closeDialogue() }
        )
    }

    if (state.showCustomizerDialog) {
        BusCustomizerDialog(
            state = state,
            onSelectRoute = { engine.setRoute(it) },
            onSelectLivery = { engine.setLivery(it) },
            onSelectWeather = { engine.setWeather(it) },
            onSelectOrientation = { engine.setOrientationPref(it) },
            onToggleSwapControls = { engine.toggleSwapControls() },
            onToggleHideHudOnRecord = { engine.toggleHideHudWhileRecording() },
            onDismiss = { engine.openCustomizer(false) }
        )
    }
}

@Composable
private fun SmallHudPill(
    label: String,
    active: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        color = if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.9f) else NavySurface.copy(alpha = 0.85f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (active) Color.White else Color.White.copy(alpha = 0.28f)),
        modifier = Modifier
            .height(38.dp)
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (active) Color.Black else Color.White,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun HoldActionButton(
    label: String,
    containerColor: Color,
    width: androidx.compose.ui.unit.Dp,
    height: androidx.compose.ui.unit.Dp,
    tag: String,
    onHoldChanged: (Boolean) -> Unit
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.72f)),
        modifier = Modifier
            .width(width)
            .height(height)
            .pointerInteropFilter { event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                        onHoldChanged(true)
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> {
                        onHoldChanged(false)
                        true
                    }
                    else -> false
                }
            }
            .testTag(tag)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(4.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun HoldDirectionArrowButton(
    isLeft: Boolean,
    label: String,
    size: androidx.compose.ui.unit.Dp,
    tag: String,
    onHoldChanged: (Boolean) -> Unit
) {
    Surface(
        color = NavySurface.copy(alpha = 0.88f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.8.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)),
        modifier = Modifier
            .size(size)
            .pointerInteropFilter { event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                        onHoldChanged(true)
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> {
                        onHoldChanged(false)
                        true
                    }
                    else -> false
                }
            }
            .testTag(tag)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxSize()
        ) {
            Icon(
                imageVector = if (isLeft) {
                    Icons.AutoMirrored.Filled.KeyboardArrowLeft
                } else {
                    Icons.AutoMirrored.Filled.KeyboardArrowRight
                },
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(34.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun WalkingJoystick(
    onMove: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var knobX by remember { mutableFloatStateOf(0f) }
    var knobY by remember { mutableFloatStateOf(0f) }
    val maxOffset = 46f

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(116.dp)
            .clip(CircleShape)
            .background(NavySurface.copy(alpha = 0.72f))
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = {
                        knobX = 0f
                        knobY = 0f
                        onMove(0f, 0f)
                    },
                    onDragCancel = {
                        knobX = 0f
                        knobY = 0f
                        onMove(0f, 0f)
                    }
                ) { change, dragAmount ->
                    change.consume()
                    knobX = (knobX + dragAmount.x).coerceIn(-maxOffset, maxOffset)
                    knobY = (knobY + dragAmount.y).coerceIn(-maxOffset, maxOffset)
                    onMove(knobX / maxOffset, -knobY / maxOffset)
                }
            }
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(knobX.roundToInt(), knobY.roundToInt()) }
                .size(48.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
        )
    }
}
