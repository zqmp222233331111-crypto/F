package com.example.busgame

import android.content.ContentValues
import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.os.Environment
import android.provider.MediaStore
import android.view.Surface
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Hardware-accelerated clean 3D OpenGL video recorder.
 * Shares the active GLSurfaceView EGLContext into a MediaCodec Surface so the saved MP4
 * contains ONLY the pure 3D bus simulation scene with zero UI buttons or overlays.
 */
class GlScreenRecorder(private val context: Context) {

    private var encoder: MediaCodec? = null
    private var muxer: MediaMuxer? = null
    private var inputSurface: Surface? = null
    private var encoderEglSurface: EGLSurface? = null
    private var eglDisplay: EGLDisplay? = null
    private var eglContext: EGLContext? = null
    private var videoTrackIndex = -1
    private var muxerStarted = false
    private var outputFile: File? = null
    private var startTimeNs = 0L

    var recordWidth: Int = 720
        private set
    var recordHeight: Int = 1280
        private set

    @Volatile
    var isActive: Boolean = false
        private set

    @Volatile
    private var pendingStart = false

    @Volatile
    private var pendingStop = false

    private var startWidth = 720
    private var startHeight = 1280
    private var onRecorderCallback: ((success: Boolean, messageBn: String) -> Unit)? = null

    fun requestStart(
        viewWidth: Int,
        viewHeight: Int,
        callback: (success: Boolean, messageBn: String) -> Unit
    ) {
        if (isActive || pendingStart) return
        val aspect = viewWidth.coerceAtLeast(1).toFloat() / viewHeight.coerceAtLeast(1).toFloat()
        if (viewWidth >= viewHeight) {
            startWidth = 1280
            startHeight = ((1280f / aspect).toInt().coerceIn(360, 1080) / 16) * 16
        } else {
            startHeight = 1280
            startWidth = ((1280f * aspect).toInt().coerceIn(360, 1080) / 16) * 16
        }
        onRecorderCallback = callback
        pendingStart = true
    }

    fun requestStop(callback: (success: Boolean, messageBn: String) -> Unit) {
        if (!isActive && !pendingStart) return
        pendingStart = false
        onRecorderCallback = callback
        pendingStop = true
    }

    /** Called strictly on the GLThread inside GLSurfaceView.Renderer.onDrawFrame */
    fun processOnGlThread(drawCleanScene: (width: Int, height: Int) -> Unit) {
        if (pendingStart) {
            pendingStart = false
            beginRecordingOnGlThread()
        }

        val activeSurface = encoderEglSurface
        val activeDisplay = eglDisplay
        val activeContext = eglContext
        if (isActive && activeSurface != null && activeSurface != EGL14.EGL_NO_SURFACE &&
            activeDisplay != null && activeContext != null
        ) {
            val displaySurface = EGL14.eglGetCurrentSurface(EGL14.EGL_DRAW)
            val displayRead = EGL14.eglGetCurrentSurface(EGL14.EGL_READ)
            try {
                if (EGL14.eglMakeCurrent(activeDisplay, activeSurface, activeSurface, activeContext)) {
                    GLES20.glViewport(0, 0, recordWidth, recordHeight)
                    drawCleanScene(recordWidth, recordHeight)
                    EGLExt.eglPresentationTimeANDROID(
                        activeDisplay,
                        activeSurface,
                        System.nanoTime() - startTimeNs
                    )
                    EGL14.eglSwapBuffers(activeDisplay, activeSurface)
                }
                drainEncoder(endOfStream = false)
            } catch (_: Exception) {
                pendingStop = true
            } finally {
                EGL14.eglMakeCurrent(activeDisplay, displaySurface, displayRead, activeContext)
            }
        }

        if (pendingStop) {
            pendingStop = false
            finishRecordingOnGlThread()
        }
    }

    private fun beginRecordingOnGlThread() {
        try {
            recordWidth = startWidth
            recordHeight = startHeight
            val dir = File(context.cacheDir, "bus_recordings").apply { mkdirs() }
            val file = File(dir, "bus_rec_${System.currentTimeMillis()}.mp4")
            outputFile = file

            val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, recordWidth, recordHeight).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, 4_000_000)
                setInteger(MediaFormat.KEY_FRAME_RATE, 30)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }

            val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val surface = codec.createInputSurface()
            codec.start()

            val curDisplay = EGL14.eglGetCurrentDisplay()
            val curContext = EGL14.eglGetCurrentContext()
            val config = findRecordableEglConfig(curDisplay, curContext)
                ?: throw IllegalStateException("No matching EGLConfig")

            val surfAttribs = intArrayOf(EGL14.EGL_NONE)
            val createdSurface = EGL14.eglCreateWindowSurface(curDisplay, config, surface, surfAttribs, 0)
            if (createdSurface == null || createdSurface == EGL14.EGL_NO_SURFACE) {
                throw IllegalStateException("Failed to create EGLSurface")
            }
            eglDisplay = curDisplay
            eglContext = curContext
            encoderEglSurface = createdSurface

            encoder = codec
            inputSurface = surface
            muxer = MediaMuxer(file.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            videoTrackIndex = -1
            muxerStarted = false
            startTimeNs = System.nanoTime()
            isActive = true
            onRecorderCallback?.invoke(true, "ক্লিন স্ক্রিন রেকর্ডিং শুরু হয়েছে (বাটন ছাড়া সেভ হবে)!")
        } catch (_: Exception) {
            cleanupResources()
            onRecorderCallback?.invoke(false, "এই ডিভাইসে ইন-গেম ভিডিও এনকোডার শুরু করা যায়নি।")
        }
    }

    private fun finishRecordingOnGlThread() {
        isActive = false
        try {
            drainEncoder(endOfStream = true)
        } catch (_: Exception) {
        }
        val recordedFile = outputFile
        cleanupResources()

        val saved = if (recordedFile != null && recordedFile.exists() && recordedFile.length() > 1024L) {
            saveMp4ToGallery(recordedFile)
        } else {
            false
        }
        recordedFile?.delete()
        if (saved) {
            onRecorderCallback?.invoke(true, "বাটন ছাড়া ক্লিন গেমপ্লে ভিডিও গ্যালারিতে (Movies) সেভ হয়েছে!")
        } else {
            onRecorderCallback?.invoke(false, "ভিডিও সেভ করতে সমস্যা হয়েছে।")
        }
    }

    private fun drainEncoder(endOfStream: Boolean) {
        val codec = encoder ?: return
        val mx = muxer ?: return
        if (endOfStream) {
            try {
                codec.signalEndOfInputStream()
            } catch (_: Exception) {
            }
        }
        val info = MediaCodec.BufferInfo()
        var loops = 0
        while (loops < 32) {
            loops++
            val outIndex = codec.dequeueOutputBuffer(info, if (endOfStream) 8_000L else 0L)
            when {
                outIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                    if (!endOfStream) break
                }
                outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    if (!muxerStarted) {
                        videoTrackIndex = mx.addTrack(codec.outputFormat)
                        mx.start()
                        muxerStarted = true
                    }
                }
                outIndex >= 0 -> {
                    val encodedData = codec.getOutputBuffer(outIndex)
                    if (encodedData != null && info.size > 0 && muxerStarted && (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                        encodedData.position(info.offset)
                        encodedData.limit(info.offset + info.size)
                        mx.writeSampleData(videoTrackIndex, encodedData, info)
                    }
                    codec.releaseOutputBuffer(outIndex, false)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                }
            }
        }
    }

    private fun saveMp4ToGallery(source: File): Boolean {
        return try {
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, "BanglaBus_$stamp.mp4")
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(
                    MediaStore.Video.Media.RELATIVE_PATH,
                    "${Environment.DIRECTORY_MOVIES}/AyeshaBusSimulator"
                )
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return false
            resolver.openOutputStream(uri)?.use { out ->
                source.inputStream().use { input -> input.copyTo(out) }
            }
            values.clear()
            values.put(MediaStore.Video.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun findRecordableEglConfig(display: EGLDisplay, context: EGLContext): EGLConfig? {
        val configId = IntArray(1)
        if (EGL14.eglQueryContext(display, context, EGL14.EGL_CONFIG_ID, configId, 0)) {
            val attribs = intArrayOf(EGL14.EGL_CONFIG_ID, configId[0], EGL14.EGL_NONE)
            val configs = arrayOfNulls<EGLConfig>(1)
            val num = IntArray(1)
            if (EGL14.eglChooseConfig(display, attribs, 0, configs, 0, 1, num, 0) && num[0] > 0) {
                return configs[0]
            }
        }
        val fallbackAttribs = intArrayOf(
            EGL14.EGL_RED_SIZE, 8,
            EGL14.EGL_GREEN_SIZE, 8,
            EGL14.EGL_BLUE_SIZE, 8,
            EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_DEPTH_SIZE, 16,
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
            0x3142, 1, // EGL_RECORDABLE_ANDROID
            EGL14.EGL_NONE
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val num = IntArray(1)
        EGL14.eglChooseConfig(display, fallbackAttribs, 0, configs, 0, 1, num, 0)
        return configs[0]
    }

    private fun cleanupResources() {
        try {
            val surf = encoderEglSurface
            val disp = eglDisplay
            if (surf != null && surf != EGL14.EGL_NO_SURFACE && disp != null && disp != EGL14.EGL_NO_DISPLAY) {
                EGL14.eglDestroySurface(disp, surf)
            }
        } catch (_: Exception) {
        }
        encoderEglSurface = null
        try {
            inputSurface?.release()
        } catch (_: Exception) {
        }
        inputSurface = null
        try {
            encoder?.stop()
            encoder?.release()
        } catch (_: Exception) {
        }
        encoder = null
        try {
            if (muxerStarted) muxer?.stop()
            muxer?.release()
        } catch (_: Exception) {
        }
        muxer = null
        muxerStarted = false
    }
}
