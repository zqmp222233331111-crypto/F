package com.example.busgame

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * Lightweight, zero-bloat OpenGL ES procedural 3D Bangladeshi Open-World Bus Simulator renderer.
 * Generates seamless streamed highway chunks, Padma/Bhairab bridges, toll plazas, paddy fields,
 * palm trees, highway hotels, 3D coach bus with livery/headlights/wipers/interior seats,
 * walking driver, and NPCs completely procedurally at 60 FPS inside a tiny footprint.
 */
class OpenGlBusRenderer(
    private val engine: BusGameEngine,
    private val screenRecorder: GlScreenRecorder
) : GLSurfaceView.Renderer {

    private var program = 0
    private var aPos = 0
    private var aNormal = 0
    private var uMvp = 0
    private var uModel = 0
    private var uColor = 0
    private var uLightDir = 0
    private var uAmbient = 0
    private var uFogColor = 0
    private var uFogDensity = 0
    private var uEmissive = 0

    private lateinit var cubeBuffer: FloatBuffer
    private val viewMatrix = FloatArray(16)
    private val projMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    private var screenW = 720
    private var screenH = 1280
    private var frameCounter = 0L

    private data class WeatherVisuals(
        val skyR: Float,
        val skyG: Float,
        val skyB: Float,
        val ambient: Float,
        val fogDensity: Float
    )

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_BACK)

        val vs = compileShader(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER)
        program = GLES20.glCreateProgram().also { prog ->
            GLES20.glAttachShader(prog, vs)
            GLES20.glAttachShader(prog, fs)
            GLES20.glLinkProgram(prog)
        }
        aPos = GLES20.glGetAttribLocation(program, "aPosition")
        aNormal = GLES20.glGetAttribLocation(program, "aNormal")
        uMvp = GLES20.glGetUniformLocation(program, "uMvpMatrix")
        uModel = GLES20.glGetUniformLocation(program, "uModelMatrix")
        uColor = GLES20.glGetUniformLocation(program, "uBaseColor")
        uLightDir = GLES20.glGetUniformLocation(program, "uLightDir")
        uAmbient = GLES20.glGetUniformLocation(program, "uAmbientColor")
        uFogColor = GLES20.glGetUniformLocation(program, "uFogColor")
        uFogDensity = GLES20.glGetUniformLocation(program, "uFogDensity")
        uEmissive = GLES20.glGetUniformLocation(program, "uEmissive")

        cubeBuffer = buildUnitCubeBuffer()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        screenW = width.coerceAtLeast(1)
        screenH = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, screenW, screenH)
    }

    override fun onDrawFrame(gl: GL10?) {
        frameCounter++
        GLES20.glViewport(0, 0, screenW, screenH)
        renderWorldScene(screenW, screenH)

        // Feed the exact 3D scene directly into MediaCodec if clean recording is active (zero HUD!)
        screenRecorder.processOnGlThread { recW, recH ->
            renderWorldScene(recW, recH)
        }
    }

    private fun renderWorldScene(width: Int, height: Int) {
        val state = engine.state.value
        val busZ = engine.worldZ
        val busX = engine.busX
        val heading = engine.busHeadingDeg
        val wheelSpin = engine.wheelSpinDeg

        val (skyR, skyG, skyB, amb, fogDensity) = when (state.weather) {
            WeatherCycle.DAY -> WeatherVisuals(0.42f, 0.74f, 0.96f, 0.52f, 0.0045f)
            WeatherCycle.EVENING -> WeatherVisuals(0.86f, 0.48f, 0.32f, 0.44f, 0.0065f)
            WeatherCycle.NIGHT -> WeatherVisuals(0.03f, 0.05f, 0.12f, 0.22f, 0.0085f)
            WeatherCycle.RAIN -> WeatherVisuals(0.28f, 0.35f, 0.44f, 0.36f, 0.011f)
            WeatherCycle.FOG -> WeatherVisuals(0.76f, 0.80f, 0.84f, 0.56f, 0.016f)
        }

        GLES20.glClearColor(skyR, skyG, skyB, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        GLES20.glUseProgram(program)

        val aspect = width.toFloat() / height.toFloat().coerceAtLeast(1f)
        val fov = if (state.cameraMode == CameraMode.COCKPIT || state.cameraMode == CameraMode.INTERIOR_AISLE) 72f else 62f
        Matrix.perspectiveM(projMatrix, 0, fov, aspect, 0.2f, 300f)

        when {
            state.isWalking || state.cameraMode == CameraMode.WALKING -> {
                val wx = busX + state.walkerX
                val wz = busZ + state.walkerZ
                Matrix.setLookAtM(
                    viewMatrix, 0,
                    wx - 2.2f, 2.4f, wz - 5.0f,
                    wx + 1.2f, 1.4f, wz + 4.5f,
                    0f, 1f, 0f
                )
            }
            state.cameraMode == CameraMode.COCKPIT -> {
                val headRad = Math.toRadians(heading.toDouble())
                val lookX = busX + (sin(headRad) * 28.0).toFloat()
                val lookZ = busZ + (cos(headRad) * 28.0).toFloat()
                Matrix.setLookAtM(
                    viewMatrix, 0,
                    busX - 0.55f, 2.18f, busZ + 2.85f,
                    lookX, 1.75f, lookZ,
                    0f, 1f, 0f
                )
            }
            state.cameraMode == CameraMode.INTERIOR_AISLE -> {
                Matrix.setLookAtM(
                    viewMatrix, 0,
                    busX, 2.15f, busZ - 3.6f,
                    busX, 1.72f, busZ + 6.0f,
                    0f, 1f, 0f
                )
            }
            else -> {
                val rad = Math.toRadians(heading.toDouble())
                val camX = busX - (sin(rad) * 11.5).toFloat()
                val camZ = busZ - (cos(rad) * 11.5).toFloat()
                Matrix.setLookAtM(
                    viewMatrix, 0,
                    camX, 4.4f, camZ,
                    busX, 1.85f, busZ + 9.0f,
                    0f, 1f, 0f
                )
            }
        }
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        GLES20.glUniform3f(uLightDir, 0.45f, 0.82f, 0.35f)
        GLES20.glUniform3f(uAmbient, amb, amb, amb + 0.04f)
        GLES20.glUniform3f(uFogColor, skyR, skyG, skyB)
        GLES20.glUniform1f(uFogDensity, fogDensity)

        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glEnableVertexAttribArray(aNormal)
        cubeBuffer.position(0)
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, 24, cubeBuffer)
        cubeBuffer.position(3)
        GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, 24, cubeBuffer)

        // 1. Streamed Infinite Bangladeshi Landscape Chunks (18m chunk pool)
        val chunkLen = 18f
        val baseChunk = floor(busZ / chunkLen).toInt()
        for (idx in (baseChunk - 2)..(baseChunk + 13)) {
            val zCenter = idx * chunkLen + chunkLen * 0.5f
            val cycle = ((idx % 10) + 10) % 10
            val isBridge = cycle == 4 || cycle == 5
            val isTollPlaza = cycle == 3
            val isHotelSpot = cycle == 0 || cycle == 6
            val isMarket = cycle == 8

            if (isBridge) {
                // Shimmering Padma / Bhairab River beneath bridge
                drawBox(0f, -2.5f, zCenter, 140f, 0.4f, chunkLen, 0.08f, 0.38f, 0.56f, 0.05f)
                // Concrete bridge deck + steel truss towers (Padma/Bhairab Bridge signature)
                drawBox(0f, -0.25f, zCenter, 13.5f, 0.7f, chunkLen, 0.52f, 0.54f, 0.58f)
                drawBox(-6.3f, 0.8f, zCenter, 0.45f, 1.4f, chunkLen, 0.78f, 0.80f, 0.82f)
                drawBox(6.3f, 0.8f, zCenter, 0.45f, 1.4f, chunkLen, 0.78f, 0.80f, 0.82f)
                if (cycle == 4) {
                    // Steel truss arches
                    drawBox(-6.3f, 4.2f, zCenter, 0.65f, 6.2f, 0.75f, 0.16f, 0.42f, 0.68f)
                    drawBox(6.3f, 4.2f, zCenter, 0.65f, 6.2f, 0.75f, 0.16f, 0.42f, 0.68f)
                    drawBox(0f, 7.1f, zCenter, 13.4f, 0.65f, 0.75f, 0.16f, 0.42f, 0.68f)
                }
            } else {
                // Lush green paddy fields on both sides + reddish brick roadside shoulders
                drawBox(0f, -0.55f, zCenter, 130f, 0.6f, chunkLen, 0.17f, 0.48f, 0.19f)
                drawBox(-8.2f, -0.14f, zCenter, 4.5f, 0.25f, chunkLen, 0.46f, 0.29f, 0.22f)
                drawBox(8.2f, -0.14f, zCenter, 4.5f, 0.25f, chunkLen, 0.46f, 0.29f, 0.22f)
            }

            // Main Asphalt Highway
            drawBox(0f, -0.05f, zCenter, 12.0f, 0.15f, chunkLen, 0.14f, 0.15f, 0.17f)
            // White edge lines + dashed center divider
            drawBox(-5.6f, 0.04f, zCenter, 0.18f, 0.04f, chunkLen, 0.92f, 0.92f, 0.92f)
            drawBox(5.6f, 0.04f, zCenter, 0.18f, 0.04f, chunkLen, 0.92f, 0.92f, 0.92f)
            drawBox(0f, 0.05f, zCenter, 0.22f, 0.04f, 6.5f, 0.96f, 0.84f, 0.22f)

            // Toll Plaza Gantry
            if (isTollPlaza) {
                drawBox(-6.8f, 3.2f, zCenter, 1.1f, 6.4f, 2.0f, 0.88f, 0.88f, 0.90f)
                drawBox(6.8f, 3.2f, zCenter, 1.1f, 6.4f, 2.0f, 0.88f, 0.88f, 0.90f)
                drawBox(0f, 6.2f, zCenter, 15.2f, 1.4f, 2.6f, 0.06f, 0.44f, 0.24f)
                drawBox(0f, 6.2f, zCenter - 1.35f, 8.2f, 0.8f, 0.12f, 0.95f, 0.22f, 0.22f, 0.25f)
            }

            // Roadside Bangladeshi Highway Hotel & Tea Stall
            if (isHotelSpot) {
                val glow = if (state.weather == WeatherCycle.NIGHT || state.weather == WeatherCycle.EVENING) 0.55f else 0.1f
                drawBox(11.5f, 2.1f, zCenter, 6.5f, 4.2f, 9.5f, 0.92f, 0.84f, 0.68f)
                drawBox(11.5f, 4.5f, zCenter, 7.2f, 0.6f, 10.2f, 0.72f, 0.18f, 0.16f)
                // Hotel signboard + glowing front doorway
                drawBox(8.2f, 3.8f, zCenter, 0.3f, 1.1f, 6.2f, 0.08f, 0.55f, 0.28f, glow)
                drawBox(8.2f, 1.4f, zCenter, 0.2f, 2.3f, 2.5f, 0.98f, 0.80f, 0.34f, glow)
                // Hotel Manager Karim Bhai & Stop NPC outside
                drawHumanFigure(8.4f, zCenter + 2.6f, 0.14f, 0.48f, 0.82f)
                drawHumanFigure(7.8f, zCenter - 2.2f, 0.92f, 0.24f, 0.52f)
            }

            // Rural Bazaar / Highway Signboards & Palm Trees
            if (!isBridge) {
                drawPalmTree(-12.5f, zCenter - 3f)
                if (!isHotelSpot) drawPalmTree(13.2f, zCenter + 4f)
                if (isMarket) {
                    drawBox(-11.2f, 1.6f, zCenter, 4.2f, 3.2f, 6.5f, 0.76f, 0.58f, 0.36f)
                    drawBox(-11.2f, 3.4f, zCenter, 4.8f, 0.4f, 7.0f, 0.22f, 0.42f, 0.68f)
                }
                if (cycle % 3 == 1) {
                    // Green highway signboard
                    drawBox(-6.6f, 1.8f, zCenter, 0.15f, 3.6f, 0.15f, 0.75f, 0.75f, 0.75f)
                    drawBox(-6.6f, 3.2f, zCenter, 2.1f, 1.1f, 0.16f, 0.04f, 0.48f, 0.24f, 0.12f)
                }
            }
        }

        // 2. Render Detailed 3D Coach Bus
        drawBangladeshiBus(
            bx = busX,
            bz = busZ,
            headingDeg = heading,
            wheelSpinDeg = wheelSpin,
            wiperPhase = engine.wiperPhase,
            state = state
        )

        // 3. Render Walking Driver Figure if in Walking Mode
        if (state.isWalking) {
            drawHumanFigure(
                x = busX + state.walkerX,
                z = busZ + state.walkerZ,
                shirtR = 0.18f, shirtG = 0.56f, shirtB = 0.92f
            )
        }

        // 4. Rain Streaks in 3D space when raining
        if (state.weather == WeatherCycle.RAIN) {
            val offset = (frameCounter % 16) * 0.7f
            for (r in 0 until 28) {
                val rx = busX + ((r * 1.73f) % 16f) - 8f
                val rz = busZ + ((r * 2.91f) % 24f) - 4f
                val ry = 9.0f - ((offset + r * 1.1f) % 9.0f)
                drawBox(rx, ry, rz, 0.04f, 0.55f, 0.04f, 0.78f, 0.88f, 0.98f, 0.35f)
            }
        }

        GLES20.glDisableVertexAttribArray(aPos)
        GLES20.glDisableVertexAttribArray(aNormal)
    }

    private fun drawBangladeshiBus(
        bx: Float,
        bz: Float,
        headingDeg: Float,
        wheelSpinDeg: Float,
        wiperPhase: Float,
        state: BusGameUiState
    ) {
        val liv = state.busLivery
        val rad = Math.toRadians(headingDeg.toDouble())
        val cosH = cos(rad).toFloat()
        val sinH = sin(rad).toFloat()

        fun worldOffset(lx: Float, lz: Float): Pair<Float, Float> {
            val wx = bx + lx * cosH + lz * sinH
            val wz = bz - lx * sinH + lz * cosH
            return wx to wz
        }

        val showExteriorShell = state.cameraMode != CameraMode.INTERIOR_AISLE
        if (showExteriorShell) {
            // Main Lower Coach Body
            drawRotatedBox(bx, 1.35f, bz, 2.65f, 1.55f, 9.6f, headingDeg, liv.bodyRed, liv.bodyGreen, liv.bodyBlue)
            // Livery Accent Stripe
            drawRotatedBox(bx, 1.25f, bz, 2.70f, 0.34f, 9.64f, headingDeg, liv.stripeRed, liv.stripeGreen, liv.stripeBlue)
            // Upper Roof & Roof AC Pod
            drawRotatedBox(bx, 3.05f, bz, 2.62f, 0.32f, 9.5f, headingDeg, 0.95f, 0.95f, 0.97f)
            drawRotatedBox(bx, 3.32f, bz - 0.3f, 1.55f, 0.28f, 3.4f, headingDeg, 0.84f, 0.86f, 0.90f)
            // Panoramic Tinted Windows & Front Windshield
            if (state.cameraMode != CameraMode.COCKPIT) {
                drawRotatedBox(bx, 2.48f, bz, 2.67f, 0.88f, 8.8f, headingDeg, 0.12f, 0.18f, 0.24f)
            }
            // Front Destination Banner ("ঢাকা - কিশোরগঞ্জ / বরিশাল")
            drawRotatedBox(bx, 2.94f, bz + 4.82f, 2.1f, 0.32f, 0.08f, headingDeg, 0.05f, 0.55f, 0.25f, 0.45f)

            // Windshield Wipers (animate when raining or wipers enabled)
            val wiperAngle = if (state.wipersOn || state.weather == WeatherCycle.RAIN) sin(wiperPhase) * 28f else -25f
            val (w1x, w1z) = worldOffset(-0.55f, 4.84f)
            val (w2x, w2z) = worldOffset(0.55f, 4.84f)
            drawBox(w1x, 2.15f, w1z, 0.72f, 0.06f, 0.06f, 0.1f, 0.1f, 0.1f)
            drawBox(w2x + wiperAngle * 0.005f, 2.15f, w2z, 0.72f, 0.06f, 0.06f, 0.1f, 0.1f, 0.1f)

            // Headlights + Taillights + Indicators
            val hlGlow = if (state.headlightsOn) 1.0f else 0.15f
            val (hl1x, hl1z) = worldOffset(-0.92f, 4.83f)
            val (hl2x, hl2z) = worldOffset(0.92f, 4.83f)
            drawBox(hl1x, 0.95f, hl1z, 0.42f, 0.26f, 0.1f, 1.0f, 0.96f, 0.78f, hlGlow)
            drawBox(hl2x, 0.95f, hl2z, 0.42f, 0.26f, 0.1f, 1.0f, 0.96f, 0.78f, hlGlow)

            if (state.headlightsOn) {
                // Ground headlight beam projection ahead of bus
                val (bmX, bmZ) = worldOffset(0f, 11.5f)
                drawRotatedBox(bmX, 0.06f, bmZ, 4.6f, 0.04f, 11.0f, headingDeg, 0.95f, 0.92f, 0.72f, 0.25f)
            }

            // Brake / Rear Taillights + Blinking Indicators
            val blinkOn = (frameCounter / 14) % 2L == 0L
            val (tl1x, tl1z) = worldOffset(-0.95f, -4.83f)
            val (tl2x, tl2z) = worldOffset(0.95f, -4.83f)
            drawBox(tl1x, 0.95f, tl1z, 0.45f, 0.25f, 0.1f, 0.95f, 0.12f, 0.12f, if (state.leftIndicatorOn && blinkOn) 1.0f else 0.35f)
            drawBox(tl2x, 0.95f, tl2z, 0.45f, 0.25f, 0.1f, 0.95f, 0.12f, 0.12f, if (state.rightIndicatorOn && blinkOn) 1.0f else 0.35f)

            // 4 Wheels spinning visually
            val wheelOffsets = listOf(-1.26f to 3.1f, 1.26f to 3.1f, -1.26f to -3.0f, 1.26f to -3.0f)
            val wobble = 0.88f + abs(sin(Math.toRadians(wheelSpinDeg.toDouble())).toFloat()) * 0.08f
            wheelOffsets.forEach { (lx, lz) ->
                val (wx, wz) = worldOffset(lx, lz)
                drawRotatedBox(wx, 0.52f, wz, 0.38f, 1.04f * wobble, 1.04f * wobble, headingDeg, 0.10f, 0.10f, 0.12f)
            }
        } else {
            // Interior Bus Floor, Overhead Racks, Passenger Seats & Seated Passengers!
            drawRotatedBox(bx, 0.65f, bz, 2.55f, 0.16f, 9.4f, headingDeg, 0.22f, 0.23f, 0.28f)
            drawRotatedBox(bx, 3.1f, bz, 2.55f, 0.18f, 9.4f, headingDeg, 0.86f, 0.88f, 0.92f)
            drawRotatedBox(bx - 1.32f, 1.9f, bz, 0.12f, 2.3f, 9.4f, headingDeg, liv.bodyRed, liv.bodyGreen, liv.bodyBlue)
            drawRotatedBox(bx + 1.32f, 1.9f, bz, 0.12f, 2.3f, 9.4f, headingDeg, liv.bodyRed, liv.bodyGreen, liv.bodyBlue)

            for (row in 0 until 4) {
                val rz = bz - 2.4f + row * 1.65f
                drawBox(bx - 0.78f, 1.25f, rz, 0.78f, 0.95f, 0.65f, 0.16f, 0.34f, 0.62f)
                drawBox(bx + 0.78f, 1.25f, rz, 0.78f, 0.95f, 0.65f, 0.16f, 0.34f, 0.62f)
                // Seated passenger figures inside
                drawHumanFigure(bx - 0.78f, rz + 0.1f, 0.88f, 0.25f, 0.48f, seated = true)
                if (row % 2 == 0) {
                    drawHumanFigure(bx + 0.78f, rz + 0.1f, 0.22f, 0.62f, 0.84f, seated = true)
                }
            }
        }

        // Cockpit Dashboard visible in Cockpit & Interior modes
        if (state.cameraMode == CameraMode.COCKPIT || state.cameraMode == CameraMode.INTERIOR_AISLE) {
            val (dx, dz) = worldOffset(0f, 4.1f)
            drawRotatedBox(dx, 1.48f, dz, 2.35f, 0.45f, 0.75f, headingDeg, 0.12f, 0.13f, 0.16f)
            val (sx, sz) = worldOffset(-0.55f, 3.65f)
            drawRotatedBox(sx, 1.68f, sz, 0.46f, 0.46f, 0.1f, headingDeg + state.steeringAngle, 0.08f, 0.08f, 0.10f)
        }
    }

    private fun drawPalmTree(x: Float, z: Float) {
        drawBox(x, 3.0f, z, 0.42f, 6.0f, 0.42f, 0.44f, 0.31f, 0.20f)
        drawBox(x, 6.2f, z, 3.2f, 0.55f, 0.85f, 0.12f, 0.56f, 0.18f)
        drawBox(x, 6.3f, z, 0.85f, 0.55f, 3.2f, 0.15f, 0.62f, 0.20f)
    }

    private fun drawHumanFigure(
        x: Float,
        z: Float,
        shirtR: Float,
        shirtG: Float,
        shirtB: Float,
        seated: Boolean = false
    ) {
        val baseY = if (seated) 1.35f else 0f
        if (!seated) {
            drawBox(x - 0.14f, 0.42f, z, 0.18f, 0.84f, 0.18f, 0.15f, 0.18f, 0.28f)
            drawBox(x + 0.14f, 0.42f, z, 0.18f, 0.84f, 0.18f, 0.15f, 0.18f, 0.28f)
        }
        drawBox(x, baseY + 1.15f, z, 0.48f, 0.66f, 0.28f, shirtR, shirtG, shirtB)
        drawBox(x, baseY + 1.66f, z, 0.30f, 0.32f, 0.30f, 0.82f, 0.62f, 0.48f)
    }

    private fun drawBox(
        x: Float,
        y: Float,
        z: Float,
        sx: Float,
        sy: Float,
        sz: Float,
        r: Float,
        g: Float,
        b: Float,
        emissive: Float = 0f
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniform3f(uColor, r, g, b)
        GLES20.glUniform1f(uEmissive, emissive)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 36)
    }

    private fun drawRotatedBox(
        x: Float,
        y: Float,
        z: Float,
        sx: Float,
        sy: Float,
        sz: Float,
        rotYDeg: Float,
        r: Float,
        g: Float,
        b: Float,
        emissive: Float = 0f
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.rotateM(modelMatrix, 0, rotYDeg, 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniform3f(uColor, r, g, b)
        GLES20.glUniform1f(uEmissive, emissive)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 36)
    }

    private fun compileShader(type: Int, src: String): Int =
        GLES20.glCreateShader(type).also { shader ->
            GLES20.glShaderSource(shader, src)
            GLES20.glCompileShader(shader)
        }

    private fun buildUnitCubeBuffer(): FloatBuffer {
        // 36 vertices * (pos3 + normal3)
        val data = floatArrayOf(
            // Front (+Z)
            -0.5f, -0.5f, 0.5f, 0f, 0f, 1f,
            0.5f, -0.5f, 0.5f, 0f, 0f, 1f,
            0.5f, 0.5f, 0.5f, 0f, 0f, 1f,
            -0.5f, -0.5f, 0.5f, 0f, 0f, 1f,
            0.5f, 0.5f, 0.5f, 0f, 0f, 1f,
            -0.5f, 0.5f, 0.5f, 0f, 0f, 1f,
            // Back (-Z)
            0.5f, -0.5f, -0.5f, 0f, 0f, -1f,
            -0.5f, -0.5f, -0.5f, 0f, 0f, -1f,
            -0.5f, 0.5f, -0.5f, 0f, 0f, -1f,
            0.5f, -0.5f, -0.5f, 0f, 0f, -1f,
            -0.5f, 0.5f, -0.5f, 0f, 0f, -1f,
            0.5f, 0.5f, -0.5f, 0f, 0f, -1f,
            // Left (-X)
            -0.5f, -0.5f, -0.5f, -1f, 0f, 0f,
            -0.5f, -0.5f, 0.5f, -1f, 0f, 0f,
            -0.5f, 0.5f, 0.5f, -1f, 0f, 0f,
            -0.5f, -0.5f, -0.5f, -1f, 0f, 0f,
            -0.5f, 0.5f, 0.5f, -1f, 0f, 0f,
            -0.5f, 0.5f, -0.5f, -1f, 0f, 0f,
            // Right (+X)
            0.5f, -0.5f, 0.5f, 1f, 0f, 0f,
            0.5f, -0.5f, -0.5f, 1f, 0f, 0f,
            0.5f, 0.5f, -0.5f, 1f, 0f, 0f,
            0.5f, -0.5f, 0.5f, 1f, 0f, 0f,
            0.5f, 0.5f, -0.5f, 1f, 0f, 0f,
            0.5f, 0.5f, 0.5f, 1f, 0f, 0f,
            // Top (+Y)
            -0.5f, 0.5f, 0.5f, 0f, 1f, 0f,
            0.5f, 0.5f, 0.5f, 0f, 1f, 0f,
            0.5f, 0.5f, -0.5f, 0f, 1f, 0f,
            -0.5f, 0.5f, 0.5f, 0f, 1f, 0f,
            0.5f, 0.5f, -0.5f, 0f, 1f, 0f,
            -0.5f, 0.5f, -0.5f, 0f, 1f, 0f,
            // Bottom (-Y)
            -0.5f, -0.5f, -0.5f, 0f, -1f, 0f,
            0.5f, -0.5f, -0.5f, 0f, -1f, 0f,
            0.5f, -0.5f, 0.5f, 0f, -1f, 0f,
            -0.5f, -0.5f, -0.5f, 0f, -1f, 0f,
            0.5f, -0.5f, 0.5f, 0f, -1f, 0f,
            -0.5f, -0.5f, 0.5f, 0f, -1f, 0f
        )
        return ByteBuffer.allocateDirect(data.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(data)
                position(0)
            }
    }

    companion object {
        private const val VERTEX_SHADER = """
            uniform mat4 uMvpMatrix;
            uniform mat4 uModelMatrix;
            attribute vec3 aPosition;
            attribute vec3 aNormal;
            varying vec3 vNormal;
            varying float vDepth;
            void main() {
                vec4 clipPos = uMvpMatrix * vec4(aPosition, 1.0);
                gl_Position = clipPos;
                vNormal = mat3(uModelMatrix) * aNormal;
                vDepth = clipPos.w;
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform vec3 uBaseColor;
            uniform vec3 uLightDir;
            uniform vec3 uAmbientColor;
            uniform vec3 uFogColor;
            uniform float uFogDensity;
            uniform float uEmissive;
            varying vec3 vNormal;
            varying float vDepth;
            void main() {
                vec3 n = normalize(vNormal);
                float diff = max(dot(n, normalize(uLightDir)), 0.0);
                vec3 lit = uBaseColor * (uAmbientColor + vec3(diff * 0.72)) + uBaseColor * uEmissive;
                float fogFactor = clamp(exp(-pow(vDepth * uFogDensity, 1.6)), 0.0, 1.0);
                vec3 finalColor = mix(uFogColor, lit, fogFactor);
                gl_FragColor = vec4(finalColor, 1.0);
            }
        """
    }
}
