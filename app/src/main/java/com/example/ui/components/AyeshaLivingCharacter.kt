package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import com.example.persona.ArmPoseStyle
import com.example.persona.AyeshaEmotion
import com.example.persona.AyeshaOutfit
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

private const val MESH_COLS = 30
private const val MESH_ROWS = 52
private const val MESH_VERTEX_COUNT = (MESH_COLS + 1) * (MESH_ROWS + 1)

/**
 * Renders Ayesha's portrait outfit with locked outer frame and vivid, multi-zone 2.5D articulation:
 * - Outer borders stay 100% locked (zero frame wobble)
 * - Neck-pivoted expressive head tilts, nods, hair flow & affectionate lean-in (extra deep in romantic modes)
 * - Prominent breathing chest/shoulders & natural upper-body weight sway
 * - Pose-tailored independent elbow, forearm, wrist & clasped-hand animations per outfit
 * - Real-time lip/jaw mesh deformation synced directly to speakerAmplitude on her actual lips
 */
@Composable
fun AyeshaLivingCharacter(
    outfit: AyeshaOutfit,
    emotion: AyeshaEmotion,
    speakerAmplitude: Float,
    isSpeaking: Boolean,
    modifier: Modifier = Modifier,
    isRomanticMode: Boolean = false
) {
    val infinite = rememberInfiniteTransition(label = "ayesha_living_char")

    val breathPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when {
                    emotion == AyeshaEmotion.HAPPY -> 2000
                    emotion == AyeshaEmotion.TEARY -> 2400
                    isRomanticMode -> 2350
                    else -> 2650
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "char_breath"
    )

    val swayPhase by infinite.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when {
                    emotion == AyeshaEmotion.HAPPY -> 2900
                    emotion == AyeshaEmotion.POUTING -> 4200
                    isRomanticMode -> 3200
                    else -> 3700
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "char_sway"
    )

    val gesturePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "char_gesture"
    )

    val armCycle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "char_arm_cycle"
    )

    val syllableWave by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 390, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "char_syllable"
    )

    val tearDropProgress by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "char_tear"
    )

    var blinkAmount by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var cycle = 0
        while (true) {
            delay(if (cycle % 3 == 0) 2450L else 3500L)
            blinkAmount = 0.65f
            delay(40L)
            blinkAmount = 1.0f
            delay(62L)
            blinkAmount = 0.35f
            delay(40L)
            blinkAmount = 0f
            if (cycle % 4 == 2) {
                delay(160L)
                blinkAmount = 0.9f
                delay(55L)
                blinkAmount = 0f
            }
            cycle++
        }
    }

    val smoothAmp by animateFloatAsState(
        targetValue = if (isSpeaking) speakerAmplitude.coerceIn(0f, 1f) else 0f,
        animationSpec = spring(stiffness = 480f, dampingRatio = 0.72f),
        label = "char_lip_amp"
    )

    val leanIntensity by animateFloatAsState(
        targetValue = when {
            isRomanticMode && (emotion == AyeshaEmotion.SHY_AFFECTION || emotion == AyeshaEmotion.WARM) -> 1f
            isRomanticMode && isSpeaking -> 0.85f
            emotion == AyeshaEmotion.SHY_AFFECTION -> 0.75f
            else -> 0.25f
        },
        animationSpec = tween(durationMillis = 520),
        label = "char_lean"
    )

    val emotionTint = remember(emotion) {
        when (emotion) {
            AyeshaEmotion.HAPPY -> Color(0x14FF9EEB)
            AyeshaEmotion.POUTING -> Color(0x18392059)
            AyeshaEmotion.TEARY -> Color(0x201A3163)
            AyeshaEmotion.SHY_AFFECTION -> Color(0x22FF6B9F)
            AyeshaEmotion.WARM -> Color(0x0EFF9EC9)
        }
    }

    val context = LocalContext.current

    Box(
        modifier = modifier
            .background(Color(0xFF000000))
    ) {
        Crossfade(
            targetState = outfit,
            animationSpec = tween(durationMillis = 420),
            label = "outfit_crossfade"
        ) { targetOutfit ->
            val bitmap: Bitmap? = remember(targetOutfit.drawableRes) {
                runCatching {
                    val opts = BitmapFactory.Options().apply { inScaled = false }
                    BitmapFactory.decodeResource(context.resources, targetOutfit.drawableRes, opts)
                }.getOrNull()
            }

            val meshVerts = remember(targetOutfit) { FloatArray(MESH_VERTEX_COUNT * 2) }
            val meshPaint = remember {
                android.graphics.Paint(
                    android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG
                )
            }

            Box(modifier = Modifier.fillMaxSize()) {
                if (bitmap == null) {
                    Image(
                        painter = painterResource(id = targetOutfit.drawableRes),
                        contentDescription = "আয়শা (${targetOutfit.labelBn})",
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.TopCenter,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Canvas(modifier = Modifier.fillMaxSize()) {
                    val srcW = (bitmap?.width ?: 540).toFloat()
                    val srcH = (bitmap?.height ?: 960).toFloat()

                    val scale = maxOf(size.width / srcW, size.height / srcH)
                    val scaledW = srcW * scale
                    val scaledH = srcH * scale
                    val offsetX = (size.width - scaledW) * 0.5f
                    val offsetY = 0f

                    val activeAmp = smoothAmp
                    val syllableMod = 0.70f + 0.30f * ((sin(syllableWave.toDouble()).toFloat() + 1f) * 0.5f)
                    val secondarySyllable = 0.88f + 0.12f * cos(syllableWave * 1.65).toFloat()
                    val openFactor = (activeAmp * 1.48f * syllableMod * secondarySyllable).coerceIn(0f, 1f)

                    // Expressive head angles + romantic charm
                    val romBoost = if (isRomanticMode) 1.32f else 1.0f
                    val emotionTiltDeg = when (emotion) {
                        AyeshaEmotion.POUTING -> -3.1f
                        AyeshaEmotion.SHY_AFFECTION -> 3.6f * romBoost
                        AyeshaEmotion.TEARY -> -2.6f
                        AyeshaEmotion.HAPPY -> 1.6f
                        AyeshaEmotion.WARM -> 0.8f * romBoost
                    }
                    val headTiltDeg = emotionTiltDeg +
                        swayPhase * ((if (activeAmp > 0.08f) 2.8f else 1.65f) * romBoost) +
                        sin(gesturePhase.toDouble()).toFloat() * 0.9f
                    val headTiltRad = (headTiltDeg * PI / 180.0).toFloat()
                    val cosHead = cos(headTiltRad.toDouble()).toFloat()
                    val sinHead = sin(headTiltRad.toDouble()).toFloat()

                    val crySobPulse = if (emotion == AyeshaEmotion.TEARY) {
                        sin((armCycle * 2.2f).toDouble()).toFloat() * 0.0055f
                    } else 0f

                    val headNodNorm = ((breathPhase - 0.5f) * -0.0085f) -
                        (activeAmp * 0.0095f) +
                        (if (emotion == AyeshaEmotion.TEARY) 0.007f + crySobPulse else 0f)
                    val headSwayNormX = swayPhase * (0.012f * romBoost) +
                        sin((gesturePhase * 0.5f).toDouble()).toFloat() * 0.004f

                    // Much stronger, clearly visible breathing & upper-body life
                    val breathLiftNorm = (breathPhase - 0.5f) * -0.014f + crySobPulse
                    val bodySwayNormX = swayPhase * (0.017f * romBoost) +
                        sin(gesturePhase.toDouble()).toFloat() * 0.011f
                    val speakBounceY = -activeAmp * 0.0075f

                    // Romantic local zoom around upper torso & face (outer borders stay 0 displacement!)
                    val localLeanScale = 1f + leanIntensity * (0.032f + breathPhase * 0.008f + activeAmp * 0.006f)

                    // Arm & hand conversational motion drivers (clearly visible on phone!)
                    val speakEnergy = 0.60f + activeAmp * 1.15f + (if (isRomanticMode) 0.22f else 0f)
                    val armSin = sin(armCycle.toDouble()).toFloat()
                    val armCos = cos(armCycle.toDouble()).toFloat()
                    val armPulse = sin((armCycle * 1.5f + 0.8f).toDouble()).toFloat()

                    val neckPivotX = targetOutfit.mouthCenterX
                    val neckPivotY = targetOutfit.neckY
                    val mX = targetOutfit.mouthCenterX
                    val mY = targetOutfit.mouthCenterY
                    val mHalfW = targetOutfit.mouthHalfW
                    val chinY = targetOutfit.chinY
                    val shoulderY = targetOutfit.shoulderY
                    val armStyle = targetOutfit.armPoseStyle
                    val rArmX = targetOutfit.rightArmAnchorX
                    val rArmY = targetOutfit.rightArmAnchorY
                    val lArmX = targetOutfit.leftArmAnchorX
                    val lArmY = targetOutfit.leftArmAnchorY

                    fun deformNormalized(u: Float, v: Float, applyLipAndBlink: Boolean): Offset {
                        val edgeU = smoothStep(0f, 0.055f, u) * smoothStep(1f, 0.945f, u)
                        val edgeV = smoothStep(0f, 0.040f, v) * smoothStep(1f, 0.960f, v)
                        val edgeLock = edgeU * edgeV
                        if (edgeLock <= 0.0001f) return Offset(u, v)

                        var du = 0f
                        var dv = 0f

                        // Intimate lean-in around face/chest center
                        val leanRegion = smoothStep(0.95f, 0.25f, v)
                        du += (u - mX) * (localLeanScale - 1f) * leanRegion
                        dv += (v - neckPivotY) * (localLeanScale - 1f) * leanRegion

                        // A. Head & Hair Neck-Pivot Articulation
                        var headWeight = smoothStep(shoulderY + 0.045f, chinY + 0.005f, v)
                        // Lock cheek-resting hand tightly to chin/cheek movement so it never detaches
                        if (armStyle == ArmPoseStyle.CHEEK_REST_LOCKED) {
                            val dxHand = (u - 0.42f) / 0.14f
                            val dyHand = (v - 0.38f) / 0.14f
                            val cheekPalmMask = exp(-(dxHand * dxHand + dyHand * dyHand).toDouble()).toFloat()
                            headWeight = maxOf(headWeight, cheekPalmMask * 0.92f)
                        }
                        if (headWeight > 0.0001f) {
                            val rx = u - neckPivotX
                            val ry = v - neckPivotY
                            val rotX = rx * cosHead - ry * sinHead - rx
                            val rotY = rx * sinHead + ry * cosHead - ry
                            du += (rotX + headSwayNormX) * headWeight
                            dv += (rotY + headNodNorm) * headWeight
                        }

                        // Soft long hair side sway around shoulders/waist
                        val hairOuterBand = smoothStep(0.14f, 0.28f, abs(u - mX)) *
                            smoothStep(0.14f, 0.28f, v) *
                            smoothStep(0.84f, 0.48f, v)
                        if (hairOuterBand > 0.01f) {
                            du += (sin((gesturePhase - v * 4.5f).toDouble()).toFloat() * 0.012f) * hairOuterBand
                        }

                        // B. Clear Ribcage Breathing & Upper-Body Weight Sway
                        val chestWeight = smoothStep(chinY - 0.01f, shoulderY + 0.03f, v) *
                            smoothStep(0.95f, shoulderY + 0.12f, v)
                        if (chestWeight > 0.0001f) {
                            val ribExpand = 1f + (breathPhase - 0.5f) * (0.038f + activeAmp * 0.012f)
                            du += (u - 0.5f) * (ribExpand - 1f) * chestWeight
                            dv += (breathLiftNorm + speakBounceY) * chestWeight
                        }

                        val torsoWeight = smoothStep(neckPivotY, shoulderY + 0.07f, v) *
                            smoothStep(0.99f, 0.72f, v)
                        if (torsoWeight > 0.0001f) {
                            // Torso sways gently and shoulders bounce softly while talking
                            du += bodySwayNormX * torsoWeight
                            dv += (breathLiftNorm * 0.7f + speakBounceY * 0.8f) * torsoWeight
                        }

                        // C. Visible Pose-Tailored Independent Arm, Elbow & Hand Articulation
                        if (v > neckPivotY) {
                            when (armStyle) {
                                ArmPoseStyle.SIDE_ARMS -> {
                                    // Viewer's left arm swings outward/inward & lifts gracefully
                                    val dxR = (u - rArmX) / 0.14f
                                    val dyR = (v - rArmY) / 0.22f
                                    val wR = exp(-(dxR * dxR + dyR * dyR).toDouble()).toFloat()
                                    if (wR > 0.01f) {
                                        val lowerBlendR = smoothStep(shoulderY, 0.90f, v)
                                        du += (armSin * 0.034f - activeAmp * 0.012f) * speakEnergy * wR * lowerBlendR
                                        dv += (armCos * 0.022f - activeAmp * 0.014f) * speakEnergy * wR * lowerBlendR
                                    }

                                    // Viewer's right arm swings with gentle opposite conversational rhythm
                                    val dxL = (u - lArmX) / 0.14f
                                    val dyL = (v - lArmY) / 0.22f
                                    val wL = exp(-(dxL * dxL + dyL * dyL).toDouble()).toFloat()
                                    if (wL > 0.01f) {
                                        val lowerBlendL = smoothStep(shoulderY, 0.90f, v)
                                        du += (-armSin * 0.032f + armPulse * 0.012f) * speakEnergy * wL * lowerBlendL
                                        dv += (-armCos * 0.020f - activeAmp * 0.012f) * speakEnergy * wL * lowerBlendL
                                    }
                                }

                                ArmPoseStyle.RIGHT_HAIR_LEFT_WAIST -> {
                                    // Raised right arm/elbow caressing near hair/shoulder
                                    val dxUp = (u - rArmX) / 0.16f
                                    val dyUp = (v - rArmY) / 0.18f
                                    val wUp = exp(-(dxUp * dxUp + dyUp * dyUp).toDouble()).toFloat()
                                    if (wUp > 0.01f) {
                                        du += (armSin * 0.028f + bodySwayNormX * 0.4f) * speakEnergy * wUp
                                        dv += (armCos * 0.024f - activeAmp * 0.016f) * speakEnergy * wUp
                                    }

                                    // Lower waist/lap forearm & smartwatch hand gestures rhythmically
                                    val dxLow = (u - lArmX) / 0.24f
                                    val dyLow = (v - lArmY) / 0.14f
                                    val wLow = exp(-(dxLow * dxLow + dyLow * dyLow).toDouble()).toFloat()
                                    if (wLow > 0.01f) {
                                        du += (-armPulse * 0.026f + armSin * 0.014f) * speakEnergy * wLow
                                        dv += (-armSin * 0.020f - activeAmp * 0.018f) * speakEnergy * wLow
                                    }
                                }

                                ArmPoseStyle.CHEEK_REST_LOCKED -> {
                                    // Elbow below cheek softly rocks while cheek palm stays locked to face
                                    val dxElbow = (u - rArmX) / 0.15f
                                    val dyElbow = (v - rArmY) / 0.15f
                                    val wElbow = exp(-(dxElbow * dxElbow + dyElbow * dyElbow).toDouble()).toFloat()
                                    if (wElbow > 0.01f) {
                                        du += armSin * 0.018f * speakEnergy * wElbow
                                        dv += armCos * 0.012f * speakEnergy * wElbow
                                    }

                                    // Lap hand sways gracefully
                                    val dxLap = (u - lArmX) / 0.24f
                                    val dyLap = (v - lArmY) / 0.14f
                                    val wLap = exp(-(dxLap * dxLap + dyLap * dyLap).toDouble()).toFloat()
                                    if (wLap > 0.01f) {
                                        du += (-armPulse * 0.024f) * speakEnergy * wLap
                                        dv += (armSin * 0.018f - activeAmp * 0.014f) * speakEnergy * wLap
                                    }
                                }

                                ArmPoseStyle.CLASPED_FRONT, ArmPoseStyle.CROSSED_ARMS -> {
                                    // Both shoulders/elbows breathe & flare slightly during speech
                                    val dxE1 = (u - rArmX) / 0.15f
                                    val dyE1 = (v - rArmY) / 0.18f
                                    val wE1 = exp(-(dxE1 * dxE1 + dyE1 * dyE1).toDouble()).toFloat()
                                    if (wE1 > 0.01f) {
                                        du += (armSin * 0.024f) * speakEnergy * wE1
                                        dv += (armCos * 0.018f - activeAmp * 0.012f) * speakEnergy * wE1
                                    }

                                    val dxE2 = (u - 0.78f) / 0.15f
                                    val dyE2 = (v - rArmY) / 0.18f
                                    val wE2 = exp(-(dxE2 * dxE2 + dyE2 * dyE2).toDouble()).toFloat()
                                    if (wE2 > 0.01f) {
                                        du += (-armSin * 0.024f) * speakEnergy * wE2
                                        dv += (armCos * 0.018f - activeAmp * 0.012f) * speakEnergy * wE2
                                    }

                                    // Cohesive clasped/crossed hand group lifts & sways together
                                    val dxHands = (u - lArmX) / 0.25f
                                    val dyHands = (v - lArmY) / 0.14f
                                    val wHands = exp(-(dxHands * dxHands + dyHands * dyHands).toDouble()).toFloat()
                                    if (wHands > 0.01f) {
                                        du += (armPulse * 0.024f) * speakEnergy * wHands
                                        dv += (-armSin * 0.020f - activeAmp * 0.018f) * speakEnergy * wHands
                                    }
                                }
                            }
                        }

                        // D. Facial Lip-Sync, Emotion Smile/Pout & Upper-Eyelid Blink
                        if (applyLipAndBlink) {
                            if (openFactor > 0.008f) {
                                val dxMouth = (u - mX) / (mHalfW * 1.45f)
                                val horizGauss = exp(-(dxMouth * dxMouth).toDouble()).toFloat()

                                val lowerDelta = v - (mY - 0.004f)
                                if (lowerDelta > -0.006f && v < chinY + 0.07f) {
                                    val vertEnv = smoothStep(-0.006f, 0.012f, lowerDelta) *
                                        smoothStep(chinY + 0.07f, mY + 0.020f, v)
                                    val jawDropNorm = 0.0165f * openFactor
                                    dv += jawDropNorm * horizGauss * vertEnv
                                    du -= (u - mX) * 0.045f * openFactor * horizGauss * vertEnv
                                }

                                val upperDelta = (mY + 0.002f) - v
                                if (upperDelta > 0f && upperDelta < 0.028f) {
                                    val upperEnv = smoothStep(0f, 0.008f, upperDelta) *
                                        smoothStep(0.028f, 0.008f, upperDelta)
                                    dv -= 0.0032f * openFactor * horizGauss * upperEnv
                                }
                            }

                            val cornerSide = abs(u - mX)
                            if (cornerSide in (mHalfW * 0.45f)..(mHalfW * 1.65f) &&
                                abs(v - mY) < 0.026f
                            ) {
                                val cornerMask = smoothStep(mHalfW * 0.45f, mHalfW * 0.95f, cornerSide) *
                                    smoothStep(mHalfW * 1.65f, mHalfW * 1.0f, cornerSide) *
                                    smoothStep(0.026f, 0.006f, abs(v - mY))
                                val smileShift = when (emotion) {
                                    AyeshaEmotion.HAPPY -> -0.0040f
                                    AyeshaEmotion.SHY_AFFECTION -> -0.0030f
                                    AyeshaEmotion.WARM -> -0.0016f
                                    AyeshaEmotion.POUTING -> 0.0024f
                                    AyeshaEmotion.TEARY -> 0.0034f
                                }
                                dv += smileShift * cornerMask
                            }

                            if (blinkAmount > 0.05f) {
                                fun applyEyeLidDip(ex: Float, ey: Float) {
                                    val dxE = (u - ex) / 0.044f
                                    val dyE = (v - (ey - 0.008f)) / 0.020f
                                    val wEye = exp(-(dxE * dxE + dyE * dyE).toDouble()).toFloat()
                                    if (wEye > 0.02f) {
                                        dv += 0.0068f * blinkAmount * wEye
                                    }
                                }
                                applyEyeLidDip(targetOutfit.leftEyeX, targetOutfit.leftEyeY)
                                applyEyeLidDip(targetOutfit.rightEyeX, targetOutfit.rightEyeY)
                            }
                        }

                        return Offset(
                            x = (u + du * edgeLock).coerceIn(0f, 1f),
                            y = (v + dv * edgeLock).coerceIn(0f, 1f)
                        )
                    }

                    fun toCanvasOffset(norm: Offset): Offset =
                        Offset(offsetX + norm.x * scaledW, offsetY + norm.y * scaledH)

                    if (bitmap != null) {
                        var idx = 0
                        for (row in 0..MESH_ROWS) {
                            val v = row.toFloat() / MESH_ROWS
                            for (col in 0..MESH_COLS) {
                                val u = col.toFloat() / MESH_COLS
                                val deformed = deformNormalized(u, v, applyLipAndBlink = true)
                                meshVerts[idx++] = offsetX + deformed.x * scaledW
                                meshVerts[idx++] = offsetY + deformed.y * scaledH
                            }
                        }
                        drawIntoCanvas { canvas ->
                            canvas.nativeCanvas.drawBitmapMesh(
                                bitmap,
                                MESH_COLS,
                                MESH_ROWS,
                                meshVerts,
                                0,
                                null,
                                0,
                                meshPaint
                            )
                        }
                    }

                    if (emotionTint != Color.Transparent) {
                        drawRect(color = emotionTint)
                    }

                    val leftEyePos = toCanvasOffset(deformNormalized(targetOutfit.leftEyeX, targetOutfit.leftEyeY, applyLipAndBlink = false))
                    val rightEyePos = toCanvasOffset(deformNormalized(targetOutfit.rightEyeX, targetOutfit.rightEyeY, applyLipAndBlink = false))
                    val mouthPos = toCanvasOffset(deformNormalized(mX, mY, applyLipAndBlink = false))
                    val eyeSpan = (rightEyePos.x - leftEyePos.x).coerceAtLeast(size.width * 0.08f)

                    // Subtle rose-warm captivating aura behind her face during romantic / warm closeness
                    if (isRomanticMode && emotion != AyeshaEmotion.TEARY) {
                        val faceHaloCenter = Offset((leftEyePos.x + rightEyePos.x) * 0.5f, mouthPos.y + eyeSpan * 0.35f)
                        val haloAlpha = when (emotion) {
                            AyeshaEmotion.SHY_AFFECTION -> 0.14f
                            AyeshaEmotion.WARM -> 0.09f
                            AyeshaEmotion.HAPPY -> 0.11f
                            else -> 0.06f
                        }
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFFFF6CA8).copy(alpha = haloAlpha), Color.Transparent),
                                center = faceHaloCenter,
                                radius = eyeSpan * 2.4f
                            ),
                            radius = eyeSpan * 2.4f,
                            center = faceHaloCenter
                        )
                    }

                    // Recessed dark inner-mouth cavity strictly tucked inside parted real lips
                    if (openFactor > 0.08f) {
                        val cavityW = (mHalfW * scaledW) * (0.98f + openFactor * 0.16f)
                        val cavityH = eyeSpan * (0.025f + openFactor * 0.095f)
                        val cavityCenter = Offset(mouthPos.x, mouthPos.y + cavityH * 0.24f)
                        val cavityAlpha = ((openFactor - 0.08f) * 0.72f).coerceIn(0f, 0.64f)
                        drawOval(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFF28050D).copy(alpha = cavityAlpha),
                                    Color(0xFF470E1A).copy(alpha = cavityAlpha * 0.58f),
                                    Color.Transparent
                                ),
                                center = cavityCenter,
                                radius = maxOf(cavityW, cavityH) * 0.56f
                            ),
                            topLeft = Offset(cavityCenter.x - cavityW * 0.5f, cavityCenter.y - cavityH * 0.5f),
                            size = Size(cavityW, cavityH)
                        )
                    }

                    // Cheek blush
                    if (emotion != AyeshaEmotion.TEARY) {
                        val blushBase = when (emotion) {
                            AyeshaEmotion.SHY_AFFECTION -> 0.36f
                            AyeshaEmotion.HAPPY -> 0.24f
                            AyeshaEmotion.POUTING -> 0.22f
                            AyeshaEmotion.WARM -> if (isRomanticMode) 0.18f else 0.11f
                            AyeshaEmotion.TEARY -> 0f
                        }
                        val blushRadius = eyeSpan * 0.42f
                        val leftCheek = Offset(leftEyePos.x - eyeSpan * 0.08f, (leftEyePos.y + mouthPos.y) * 0.54f)
                        val rightCheek = Offset(rightEyePos.x + eyeSpan * 0.08f, (rightEyePos.y + mouthPos.y) * 0.54f)
                        listOf(leftCheek, rightCheek).forEach { cheek ->
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color(0xFFFF6D9D).copy(alpha = blushBase), Color.Transparent),
                                    center = cheek,
                                    radius = blushRadius
                                ),
                                radius = blushRadius,
                                center = cheek
                            )
                        }
                    }

                    // Eye catchlight (captivating dual-sparkle gaze during open eyes)
                    if (blinkAmount < 0.22f && emotion != AyeshaEmotion.TEARY) {
                        val sparkleRadius = (eyeSpan * 0.032f).coerceAtLeast(1.3f)
                        val sparkleAlpha = if (emotion == AyeshaEmotion.SHY_AFFECTION || emotion == AyeshaEmotion.HAPPY || isRomanticMode) 0.60f else 0.34f
                        listOf(leftEyePos, rightEyePos).forEach { eye ->
                            drawCircle(
                                color = Color.White.copy(alpha = sparkleAlpha),
                                radius = sparkleRadius,
                                center = Offset(eye.x - eyeSpan * 0.028f, eye.y - eyeSpan * 0.022f)
                            )
                            if (isRomanticMode) {
                                drawCircle(
                                    color = Color(0xFFFFE6F2).copy(alpha = sparkleAlpha * 0.55f),
                                    radius = sparkleRadius * 0.55f,
                                    center = Offset(eye.x + eyeSpan * 0.022f, eye.y + eyeSpan * 0.018f)
                                )
                            }
                        }
                    }

                    // Natural eyelid sweep locked to exact iris positions
                    if (blinkAmount > 0.06f) {
                        val eyeW = eyeSpan * 0.34f
                        val lidH = eyeSpan * 0.16f * blinkAmount
                        val lashStroke = (eyeSpan * 0.028f).coerceAtLeast(1.3f)
                        listOf(leftEyePos, rightEyePos).forEach { eye ->
                            val lidCenter = Offset(eye.x, eye.y - lidH * 0.10f)
                            drawOval(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        Color(0xFFE7B6A2).copy(alpha = 0.88f * blinkAmount),
                                        Color(0xFFD5A08B).copy(alpha = 0.55f * blinkAmount),
                                        Color.Transparent
                                    ),
                                    center = lidCenter,
                                    radius = eyeW * 0.58f
                                ),
                                topLeft = Offset(eye.x - eyeW * 0.55f, eye.y - lidH * 0.55f),
                                size = Size(eyeW * 1.10f, lidH * 1.15f)
                            )
                            drawArc(
                                color = Color(0xFF241315).copy(alpha = 0.84f * blinkAmount),
                                startAngle = 12f,
                                sweepAngle = 156f,
                                useCenter = false,
                                topLeft = Offset(eye.x - eyeW * 0.42f, eye.y - lidH * 0.15f),
                                size = Size(eyeW * 0.84f, lidH * 0.55f),
                                style = Stroke(width = lashStroke, cap = StrokeCap.Round)
                            )
                        }
                    }

                    // Teary eye shimmer & animated glistening teardrop
                    if (emotion == AyeshaEmotion.TEARY) {
                        val glintRadius = eyeSpan * 0.13f
                        listOf(leftEyePos, rightEyePos).forEach { eye ->
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color(0xDCE0FBFF), Color.Transparent),
                                    center = Offset(eye.x, eye.y + eyeSpan * 0.06f),
                                    radius = glintRadius
                                ),
                                radius = glintRadius,
                                center = Offset(eye.x, eye.y + eyeSpan * 0.06f)
                            )
                        }
                        val tearY = rightEyePos.y + eyeSpan * (0.09f + tearDropProgress * 0.52f)
                        val tearAlpha = (1f - tearDropProgress * 0.65f).coerceIn(0f, 0.88f)
                        val tearPos = Offset(rightEyePos.x + eyeSpan * 0.04f, tearY)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = tearAlpha),
                                    Color(0xFFB5ECFF).copy(alpha = tearAlpha * 0.72f),
                                    Color.Transparent
                                ),
                                center = tearPos,
                                radius = (eyeSpan * 0.062f).coerceAtLeast(2.4f)
                            ),
                            radius = (eyeSpan * 0.062f).coerceAtLeast(2.4f),
                            center = tearPos
                        )
                    }
                }
            }
        }
    }
}

private fun smoothStep(edge0: Float, edge1: Float, x: Float): Float {
    if (edge0 == edge1) return if (x >= edge1) 1f else 0f
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}
