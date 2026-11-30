package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.live.AudioRoute
import com.example.live.LiveCallStatus
import com.example.live.LiveCallUiState
import com.example.ui.components.AyeshaCard
import com.example.ui.components.AyeshaIcons
import com.example.ui.components.AyeshaLivingCharacter
import com.example.ui.components.AyeshaOrb
import com.example.ui.components.OrbVisualState
import com.example.ui.components.StatusBadge
import com.example.ui.components.formatDurationBn
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavySurfaceHigh
import com.example.ui.theme.RoseDanger
import com.example.ui.theme.TealSuccess
import java.util.concurrent.Executors

@Composable
fun AudioCallScreen(
    callState: LiveCallUiState,
    onToggleMute: () -> Unit,
    onCycleAudioRoute: () -> Unit,
    onEndCall: () -> Unit
) {
    BackHandler { onEndCall() }

    val topScrim = remember {
        Brush.verticalGradient(
            colors = listOf(Color(0xCC060410), Color(0x55060410), Color.Transparent)
        )
    }
    val bottomScrim = remember {
        Brush.verticalGradient(
            colors = listOf(Color.Transparent, Color(0x99060410), Color(0xEE060410))
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF060410))
    ) {
        // 1. Full unobstructed living character portrait
        AyeshaLivingCharacter(
            outfit = callState.currentOutfit,
            emotion = callState.currentEmotion,
            speakerAmplitude = callState.speakerAmplitude,
            isSpeaking = callState.status == LiveCallStatus.SPEAKING,
            isRomanticMode = callState.isRomanticMode,
            modifier = Modifier
                .fillMaxSize()
                .testTag("audio_call_character")
        )

        // Soft top and bottom readability scrims
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
                .align(Alignment.TopCenter)
                .background(topScrim)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .align(Alignment.BottomCenter)
                .background(bottomScrim)
        )

        // 2. Top HUD (compact corner orb on left + status badges) & Bottom Call Controls
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Surface(
                    shape = CircleShape,
                    color = NavyDeep.copy(alpha = 0.62f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.52f))
                ) {
                    AyeshaOrb(
                        state = OrbVisualState.fromCallStatus(callState.status),
                        amplitude = callState.orbAmplitude,
                        size = 64.dp,
                        modifier = Modifier
                            .padding(3.dp)
                            .testTag("audio_call_orb")
                    )
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = callState.characterName,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusBadge(label = callState.modeTitleBn, color = MaterialTheme.colorScheme.primary)
                        StatusBadge(
                            label = formatDurationBn(callState.elapsedSeconds),
                            color = TealSuccess
                        )
                    }
                    StatusBadge(
                        label = callState.status.labelBn,
                        color = when (callState.status) {
                            LiveCallStatus.LISTENING -> TealSuccess
                            LiveCallStatus.SPEAKING -> MaterialTheme.colorScheme.secondary
                            LiveCallStatus.ERROR -> RoseDanger
                            else -> AmberWarning
                        }
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (callState.errorMessageBn != null) {
                    AyeshaCard(highlightBorder = RoseDanger) {
                        Text(
                            text = callState.errorMessageBn,
                            color = RoseDanger,
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CallCircleButton(
                        icon = if (callState.isMuted) AyeshaIcons.MicOff else AyeshaIcons.Mic,
                        label = if (callState.isMuted) "আনমিউট" else "মিউট",
                        active = callState.isMuted,
                        activeColor = AmberWarning,
                        testTag = "call_mute_button",
                        onClick = onToggleMute
                    )

                    CallCircleButton(
                        icon = when (callState.audioRoute) {
                            AudioRoute.SPEAKER -> AyeshaIcons.VolumeUp
                            AudioRoute.BLUETOOTH -> AyeshaIcons.BluetoothAudio
                            AudioRoute.EARPIECE -> AyeshaIcons.PhoneInTalk
                        },
                        label = when (callState.audioRoute) {
                            AudioRoute.SPEAKER -> "স্পিকার"
                            AudioRoute.BLUETOOTH -> "ব্লুটুথ"
                            AudioRoute.EARPIECE -> "ইয়ারপিস"
                        },
                        active = callState.audioRoute != AudioRoute.EARPIECE,
                        activeColor = TealSuccess,
                        testTag = "call_audio_route_button",
                        onClick = onCycleAudioRoute
                    )

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        IconButton(
                            onClick = onEndCall,
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = RoseDanger,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .size(64.dp)
                                .testTag("end_call_button")
                        ) {
                            Icon(
                                imageVector = AyeshaIcons.CallEnd,
                                contentDescription = "কল কাটুন",
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "শেষ করুন",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun VideoCallScreen(
    callState: LiveCallUiState,
    onSubmitCameraFrame: (androidx.camera.core.ImageProxy) -> Unit,
    onToggleCamera: () -> Unit,
    onSwitchCamera: () -> Unit,
    onToggleMute: () -> Unit,
    onEndCall: () -> Unit
) {
    BackHandler { onEndCall() }
    var isCharacterExpanded by remember { mutableStateOf(false) }

    // Keep CameraX mounted cleanly across PiP <-> Fullscreen swaps without unbinding frames
    val userCameraView = remember(callState.isCameraOn, callState.isFrontCamera) {
        movableContentOf { compact: Boolean ->
            if (callState.isCameraOn) {
                CameraXPreviewLayer(
                    isFrontCamera = callState.isFrontCamera,
                    onFrame = onSubmitCameraFrame,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF0A0716)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(8.dp)
                    ) {
                        Icon(
                            imageVector = AyeshaIcons.VideocamOff,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.7f),
                            modifier = Modifier.size(if (compact) 26.dp else 44.dp)
                        )
                        Text(
                            text = if (compact) "ক্যামেরা বন্ধ" else "ক্যামেরা বন্ধ আছে",
                            style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.titleMedium,
                            color = Color.White.copy(alpha = 0.8f),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NavyDeep)
    ) {
        // Main full-screen view: either user's camera or expanded living Ayesha character
        if (isCharacterExpanded) {
            AyeshaLivingCharacter(
                outfit = callState.currentOutfit,
                emotion = callState.currentEmotion,
                speakerAmplitude = callState.speakerAmplitude,
                isSpeaking = callState.status == LiveCallStatus.SPEAKING,
                isRomanticMode = callState.isRomanticMode,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("video_expanded_character")
            )
        } else {
            userCameraView(false)
        }

        // Top HUD: Left = Status badge + compact Orb | Right = PiP preview card
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .safeDrawingPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = NavyDeep.copy(alpha = 0.76f)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                        Text(
                            text = "${callState.characterName} • ${callState.modeTitleBn}",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "${formatDurationBn(callState.elapsedSeconds)} • ${callState.status.labelBn}",
                            style = MaterialTheme.typography.labelMedium,
                            color = TealSuccess
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = NavyDeep.copy(alpha = 0.62f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.52f))
                ) {
                    AyeshaOrb(
                        state = OrbVisualState.fromCallStatus(callState.status),
                        amplitude = callState.orbAmplitude,
                        size = 76.dp,
                        modifier = Modifier
                            .padding(4.dp)
                            .testTag("video_left_orb")
                    )
                }

                if (callState.errorMessageBn != null) {
                    StatusBadge(label = callState.errorMessageBn, color = RoseDanger)
                }
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF0A0716),
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .width(114.dp)
                    .height(164.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { isCharacterExpanded = !isCharacterExpanded }
                    .testTag("video_pip_swap_card")
            ) {
                if (isCharacterExpanded) {
                    userCameraView(true)
                } else {
                    AyeshaLivingCharacter(
                        outfit = callState.currentOutfit,
                        emotion = callState.currentEmotion,
                        speakerAmplitude = callState.speakerAmplitude,
                        isSpeaking = callState.status == LiveCallStatus.SPEAKING,
                        isRomanticMode = callState.isRomanticMode,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        // Bottom Controls
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .safeDrawingPadding()
                .align(Alignment.BottomCenter)
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = NavyDeep.copy(alpha = 0.86f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CallCircleButton(
                        icon = AyeshaIcons.Cameraswitch,
                        label = "ঘোরান",
                        active = false,
                        activeColor = MaterialTheme.colorScheme.primary,
                        testTag = "video_switch_camera",
                        onClick = onSwitchCamera
                    )
                    CallCircleButton(
                        icon = if (callState.isCameraOn) AyeshaIcons.Videocam else AyeshaIcons.VideocamOff,
                        label = if (callState.isCameraOn) "ক্যামেরা" else "বন্ধ",
                        active = !callState.isCameraOn,
                        activeColor = AmberWarning,
                        testTag = "video_toggle_camera",
                        onClick = onToggleCamera
                    )
                    CallCircleButton(
                        icon = if (callState.isMuted) AyeshaIcons.MicOff else AyeshaIcons.Mic,
                        label = if (callState.isMuted) "আনমিউট" else "মিউট",
                        active = callState.isMuted,
                        activeColor = AmberWarning,
                        testTag = "video_toggle_mute",
                        onClick = onToggleMute
                    )

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        IconButton(
                            onClick = onEndCall,
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = RoseDanger,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .size(54.dp)
                                .testTag("video_end_call")
                        ) {
                            Icon(AyeshaIcons.CallEnd, contentDescription = "কল কাটুন")
                        }
                        Spacer(Modifier.height(4.dp))
                        Text("শেষ", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun CallCircleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    activeColor: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
            onClick = onClick,
            colors = IconButtonDefaults.iconButtonColors(
                containerColor = if (active) activeColor.copy(alpha = 0.28f) else NavySurfaceHigh,
                contentColor = if (active) activeColor else Color.White
            ),
            modifier = Modifier
                .size(54.dp)
                .testTag(testTag)
        ) {
            Icon(icon, contentDescription = label)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}

@Composable
private fun CameraXPreviewLayer(
    isFrontCamera: Boolean,
    onFrame: (androidx.camera.core.ImageProxy) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val previewView = remember { PreviewView(context) }

    DisposableEffect(isFrontCamera, lifecycleOwner) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        val listener = Runnable {
            try {
                val provider = cameraProviderFuture.get()
                val preview = Preview.Builder().build().apply {
                    setSurfaceProvider(previewView.surfaceProvider)
                }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .apply {
                        setAnalyzer(analysisExecutor) { imageProxy ->
                            onFrame(imageProxy)
                        }
                    }
                val selector = if (isFrontCamera) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }
                provider.unbindAll()
                provider.bindToLifecycle(lifecycleOwner, selector, preview, analysis)
            } catch (_: Exception) {
            }
        }
        cameraProviderFuture.addListener(listener, ContextCompat.getMainExecutor(context))

        onDispose {
            try {
                cameraProviderFuture.get().unbindAll()
            } catch (_: Exception) {
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            analysisExecutor.shutdown()
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = modifier
    )
}
