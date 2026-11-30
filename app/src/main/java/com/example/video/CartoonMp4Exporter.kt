package com.example.video

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Rect
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import android.view.Surface
import android.view.View
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.nio.ByteBuffer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume

sealed class CartoonMp4ExportOutcome {
    data class Success(val contentUri: String, val fileName: String) : CartoonMp4ExportOutcome()
    data class Failure(val messageBn: String) : CartoonMp4ExportOutcome()
}

/**
 * Renders a generated HTML5 Canvas 2D cartoon frame-by-frame at deterministic timestamps
 * using an isolated offscreen WebView, encodes video (H.264) + optional dialogue/SFX audio (AAC)
 * via MediaCodec + MediaMuxer, finalizes the MP4 container (moov atom) BEFORE copying to Gallery,
 * and saves the resulting MP4 to Movies/Ayesha via MediaStore.
 */
class CartoonMp4Exporter {

    private data class QueuedPacket(val bytes: ByteArray, val info: MediaCodec.BufferInfo)

    suspend fun exportToGallery(
        context: Context,
        artifact: Cartoon2dArtifact,
        onProgress: (fraction: Float, statusBn: String) -> Unit
    ): CartoonMp4ExportOutcome {
        val appContext = context.applicationContext
        val width = artifact.aspectSpec.widthPx
        val height = artifact.aspectSpec.heightPx
        val fps = artifact.fps.coerceIn(12, 30)
        val totalFrames = (artifact.durationSec * fps).coerceAtLeast(fps)
        val frameDurationUs = 1_000_000L / fps

        val pcmFile = artifact.audioMeta?.pcmFilePath?.let { File(it) }?.takeIf { it.exists() && it.length() >= 4 }
        val rawPcmBytes = pcmFile?.let { runCatching { it.readBytes() }.getOrNull() }
        var hasAudioTrack = rawPcmBytes != null && rawPcmBytes.size >= 4
        var sampleRate = artifact.audioMeta?.sampleRateHz ?: CartoonSfxSynthesizer.SAMPLE_RATE
        var pcmBytes = rawPcmBytes

        val tempFile = File(appContext.cacheDir, "ayesha_2d_${System.currentTimeMillis()}.mp4")
        var webView: WebView? = null
        var videoCodec: MediaCodec? = null
        var audioCodec: MediaCodec? = null
        var inputSurface: Surface? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false

        try {
            onProgress(0.02f, "২ডি ক্যানভাস প্রস্তুত হচ্ছে...")
            val readyWebView = createAndLoadWebView(appContext, artifact.htmlDocument, width, height)
            webView = readyWebView

            // Wait briefly for inline scripts and verify canvas renderFrame is ready
            var renderReady = false
            for (attempt in 0 until 8) {
                val err = evaluateJs(readyWebView, "window.__ayeshaCompileError || ''").trim('"')
                if (err.isNotBlank() && err != "null") {
                    return CartoonMp4ExportOutcome.Failure(
                        "অ্যানিমেশন কোডে ত্রুটি পাওয়া গেছে: ${err.take(90)}"
                    )
                }
                val hasFn = evaluateJs(readyWebView, "(typeof renderFrame === 'function' && typeof window.__ayeshaRenderAt === 'function')")
                if (hasFn.equals("true", ignoreCase = true)) {
                    renderReady = true
                    break
                }
                delay(80L)
            }
            if (!renderReady) {
                return CartoonMp4ExportOutcome.Failure("২ডি ক্যানভাস প্রস্তুত হতে পারেনি। নতুন করে কার্টুনটি তৈরি করে আবার চেষ্টা করুন।")
            }

            // Verify frame 0 renders without runtime JS errors before opening MediaCodec/MediaMuxer
            val testUrl = evaluateJs(readyWebView, "window.__ayeshaRenderAt(0)")
            val runtimeErr = evaluateJs(readyWebView, "window.__ayeshaLastErr || ''").trim('"')
            if (runtimeErr.isNotBlank() && runtimeErr != "null") {
                return CartoonMp4ExportOutcome.Failure(
                    "২ডি অ্যানিমেশনে রানটাইম ত্রুটি হয়েছে: ${runtimeErr.take(90)}"
                )
            }
            val testB64 = extractBase64Payload(testUrl)
            val testBmp = testB64?.let { runCatching { Base64.decode(it, Base64.DEFAULT) }.getOrNull() }
                ?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
            if (testBmp == null) {
                return CartoonMp4ExportOutcome.Failure("২ডি দৃশ্যটি ছবিতে রূপান্তর করা যায়নি।")
            }
            testBmp.recycle()

            onProgress(0.06f, "MP4 এনকোডার চালু হচ্ছে (${width}×${height})...")
            val vFormat = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, computeTargetBitrate(width, height))
                setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                    setInteger(MediaFormat.KEY_MAX_B_FRAMES, 0)
                }
            }
            val vEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            videoCodec = vEncoder
            vEncoder.configure(vFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val surface = vEncoder.createInputSurface()
            inputSurface = surface
            vEncoder.start()

            var aEncoder: MediaCodec? = null
            if (hasAudioTrack && pcmBytes != null) {
                val configured = configureAacEncoder(sampleRate, pcmBytes)
                if (configured != null) {
                    aEncoder = configured.first
                    audioCodec = configured.first
                    sampleRate = configured.second
                    pcmBytes = configured.third
                } else {
                    hasAudioTrack = false
                }
            }

            val mediaMuxer = MediaMuxer(tempFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            muxer = mediaMuxer

            val vBufferInfo = MediaCodec.BufferInfo()
            val aBufferInfo = MediaCodec.BufferInfo()
            var videoTrackIndex = -1
            var audioTrackIndex = -1
            var encodedVideoFrameIndex = 0L
            var renderedFramesCount = 0
            val destRect = Rect(0, 0, width, height)

            val pendingVideo = ArrayDeque<QueuedPacket>()
            val pendingAudio = ArrayDeque<QueuedPacket>()

            fun maybeStartMuxerAndFlush() {
                val audioReady = !hasAudioTrack || audioTrackIndex >= 0
                if (!muxerStarted && videoTrackIndex >= 0 && audioReady) {
                    mediaMuxer.start()
                    muxerStarted = true
                    while (pendingVideo.isNotEmpty()) {
                        val pkt = pendingVideo.removeFirst()
                        mediaMuxer.writeSampleData(videoTrackIndex, ByteBuffer.wrap(pkt.bytes), pkt.info)
                    }
                    while (pendingAudio.isNotEmpty() && audioTrackIndex >= 0) {
                        val pkt = pendingAudio.removeFirst()
                        mediaMuxer.writeSampleData(audioTrackIndex, ByteBuffer.wrap(pkt.bytes), pkt.info)
                    }
                }
            }

            fun drainVideo(endOfStream: Boolean) {
                if (endOfStream) vEncoder.signalEndOfInputStream()
                val timeoutUs = if (endOfStream) 10_000L else 1_500L
                var eosTry = 0
                while (true) {
                    val outIdx = vEncoder.dequeueOutputBuffer(vBufferInfo, timeoutUs)
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (!endOfStream || ++eosTry > 300) break
                        }
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (videoTrackIndex < 0) {
                                videoTrackIndex = mediaMuxer.addTrack(vEncoder.outputFormat)
                                maybeStartMuxerAndFlush()
                            }
                        }
                        outIdx >= 0 -> {
                            val encodedData = vEncoder.getOutputBuffer(outIdx)
                            if (encodedData != null) {
                                if ((vBufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                                    vBufferInfo.size = 0
                                }
                                if (vBufferInfo.size > 0) {
                                    encodedData.position(vBufferInfo.offset)
                                    encodedData.limit(vBufferInfo.offset + vBufferInfo.size)
                                    val copyInfo = MediaCodec.BufferInfo().apply {
                                        set(0, vBufferInfo.size, encodedVideoFrameIndex * frameDurationUs, vBufferInfo.flags)
                                    }
                                    encodedVideoFrameIndex++
                                    if (muxerStarted && videoTrackIndex >= 0) {
                                        mediaMuxer.writeSampleData(videoTrackIndex, encodedData, copyInfo)
                                    } else {
                                        val copy = ByteArray(vBufferInfo.size)
                                        encodedData.get(copy)
                                        pendingVideo.addLast(QueuedPacket(copy, copyInfo))
                                    }
                                }
                            }
                            vEncoder.releaseOutputBuffer(outIdx, false)
                            if ((vBufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                        }
                    }
                }
            }

            var audioCursorBytes = 0
            var audioSampleCounter = 0L
            var audioEosSent = false
            var audioEosReached = !hasAudioTrack

            fun pumpAudioStep(flushAll: Boolean) {
                val enc = aEncoder ?: return
                val rawAudio = pcmBytes ?: return
                var guard = 0
                val maxLoops = if (flushAll) 30_000 else 8
                while (!audioEosReached && guard++ < maxLoops) {
                    if (!audioEosSent) {
                        val inIdx = enc.dequeueInputBuffer(2_000L)
                        if (inIdx >= 0) {
                            val inBuf = enc.getInputBuffer(inIdx)
                            if (inBuf != null) {
                                inBuf.clear()
                                val remaining = rawAudio.size - audioCursorBytes
                                if (remaining <= 0) {
                                    val eosPts = (audioSampleCounter * 1_000_000L) / sampleRate
                                    enc.queueInputBuffer(inIdx, 0, 0, eosPts, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                    audioEosSent = true
                                } else {
                                    val chunk = minOf(inBuf.capacity(), remaining) and -2
                                    if (chunk > 0) {
                                        inBuf.put(rawAudio, audioCursorBytes, chunk)
                                        val ptsUs = (audioSampleCounter * 1_000_000L) / sampleRate
                                        enc.queueInputBuffer(inIdx, 0, chunk, ptsUs, 0)
                                        audioCursorBytes += chunk
                                        audioSampleCounter += (chunk / 2)
                                    } else {
                                        val eosPts = (audioSampleCounter * 1_000_000L) / sampleRate
                                        enc.queueInputBuffer(inIdx, 0, 0, eosPts, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                        audioEosSent = true
                                    }
                                }
                            }
                        }
                    }

                    val outIdx = enc.dequeueOutputBuffer(aBufferInfo, if (flushAll) 6_000L else 1_500L)
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> if (!flushAll) break
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (audioTrackIndex < 0) {
                                audioTrackIndex = mediaMuxer.addTrack(enc.outputFormat)
                                maybeStartMuxerAndFlush()
                            }
                        }
                        outIdx >= 0 -> {
                            val outBuf = enc.getOutputBuffer(outIdx)
                            if (outBuf != null) {
                                if ((aBufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                                    aBufferInfo.size = 0
                                }
                                if (aBufferInfo.size > 0) {
                                    outBuf.position(aBufferInfo.offset)
                                    outBuf.limit(aBufferInfo.offset + aBufferInfo.size)
                                    val copyInfo = MediaCodec.BufferInfo().apply {
                                        set(0, aBufferInfo.size, aBufferInfo.presentationTimeUs, aBufferInfo.flags)
                                    }
                                    if (muxerStarted && audioTrackIndex >= 0) {
                                        mediaMuxer.writeSampleData(audioTrackIndex, outBuf, copyInfo)
                                    } else {
                                        val copy = ByteArray(aBufferInfo.size)
                                        outBuf.get(copy)
                                        pendingAudio.addLast(QueuedPacket(copy, copyInfo))
                                    }
                                }
                            }
                            enc.releaseOutputBuffer(outIdx, false)
                            if ((aBufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                audioEosReached = true
                                break
                            }
                        }
                    }
                }
            }

            withContext(Dispatchers.Default) {
                pumpAudioStep(flushAll = false)
                for (frameIdx in 0 until totalFrames) {
                    ensureActive()
                    val tSec = frameIdx.toDouble() / fps.toDouble()
                    val dataUrlRaw = evaluateJs(readyWebView, "window.__ayeshaRenderAt($tSec)")
                    val base64Payload = extractBase64Payload(dataUrlRaw)
                    if (base64Payload != null) {
                        val bytes = Base64.decode(base64Payload, Base64.DEFAULT)
                        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        if (bmp != null) {
                            renderedFramesCount++
                            try {
                                val canvas = surface.lockCanvas(null)
                                try {
                                    canvas.drawBitmap(bmp, null, destRect, null)
                                } finally {
                                    surface.unlockCanvasAndPost(canvas)
                                }
                            } finally {
                                bmp.recycle()
                            }
                        }
                    }

                    drainVideo(endOfStream = false)
                    pumpAudioStep(flushAll = false)

                    if (frameIdx == 0 || frameIdx % 4 == 0 || frameIdx == totalFrames - 1) {
                        val frac = 0.08f + 0.84f * ((frameIdx + 1).toFloat() / totalFrames.toFloat())
                        val pct = (frac * 100f).toInt().coerceIn(1, 95)
                        onProgress(frac, "ভিডিও ও অডিও রেন্ডার হচ্ছে $pct% (${frameIdx + 1}/$totalFrames ফ্রেম)")
                    }
                }
                drainVideo(endOfStream = true)
                pumpAudioStep(flushAll = true)
                maybeStartMuxerAndFlush()
            }

            // CRITICAL: Stop and finalize MediaMuxer BEFORE copying tempFile to MediaStore,
            // otherwise the MP4 moov atom is missing and Samsung Gallery / players show a broken file!
            runCatching { vEncoder.stop() }
            runCatching { vEncoder.release() }
            videoCodec = null

            runCatching { aEncoder?.stop() }
            runCatching { aEncoder?.release() }
            audioCodec = null

            runCatching { surface.release() }
            inputSurface = null

            val wasMuxerStarted = muxerStarted
            if (wasMuxerStarted) {
                mediaMuxer.stop()
                muxerStarted = false
            }
            mediaMuxer.release()
            muxer = null

            if (!wasMuxerStarted || renderedFramesCount == 0 || encodedVideoFrameIndex == 0L || tempFile.length() < 2048L) {
                return CartoonMp4ExportOutcome.Failure("ভিডিও ফ্রেম এনকোড সম্পন্ন হয়নি। অনুগ্রহ করে আবার চেষ্টা করুন।")
            }

            onProgress(0.96f, "গ্যালারিতে MP4 সেভ করা হচ্ছে...")
            val saved = withContext(Dispatchers.IO) {
                saveMp4ToMediaStore(appContext, tempFile, artifact.titleBn, artifact.durationSec * 1000L)
            }
            return if (saved != null) {
                onProgress(1f, "সম্পন্ন!")
                CartoonMp4ExportOutcome.Success(saved.first, saved.second)
            } else {
                CartoonMp4ExportOutcome.Failure("গ্যালারিতে MP4 ফাইল সেভ করা যায়নি।")
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            val detail = e.message?.take(80).orEmpty()
            return CartoonMp4ExportOutcome.Failure(
                if (detail.isNotBlank()) "MP4 তৈরি করতে সমস্যা হয়েছে: $detail"
                else "MP4 তৈরি করতে সমস্যা হয়েছে।"
            )
        } finally {
            runCatching {
                if (muxerStarted) muxer?.stop()
            }
            runCatching { muxer?.release() }
            runCatching { videoCodec?.stop() }
            runCatching { videoCodec?.release() }
            runCatching { audioCodec?.stop() }
            runCatching { audioCodec?.release() }
            runCatching { inputSurface?.release() }
            if (webView != null) {
                val wv = webView
                withContext(Dispatchers.Main) {
                    runCatching {
                        wv.stopLoading()
                        wv.destroy()
                    }
                }
            }
            runCatching { tempFile.delete() }
        }
    }

    private fun configureAacEncoder(sampleRate: Int, pcmBytes: ByteArray): Triple<MediaCodec, Int, ByteArray>? {
        val candidates = if (sampleRate == 44_100) listOf(44_100) else listOf(sampleRate, 44_100)
        for (rate in candidates) {
            var enc: MediaCodec? = null
            try {
                val adaptedBytes = if (rate == sampleRate) {
                    pcmBytes
                } else {
                    val srcShorts = CartoonSfxSynthesizer.bytesLeToShorts(pcmBytes)
                    val resampled = resamplePcm(srcShorts, sampleRate, rate)
                    CartoonSfxSynthesizer.shortsToBytesLe(resampled)
                }
                val aFormat = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, rate, 1).apply {
                    setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                    setInteger(MediaFormat.KEY_BIT_RATE, 96_000)
                    setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16_384)
                }
                enc = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
                enc.configure(aFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                enc.start()
                return Triple(enc, rate, adaptedBytes)
            } catch (_: Exception) {
                runCatching { enc?.release() }
            }
        }
        return null
    }

    private fun resamplePcm(input: ShortArray, srcRate: Int, dstRate: Int): ShortArray {
        if (input.isEmpty() || srcRate <= 0 || srcRate == dstRate) return input
        val ratio = srcRate.toDouble() / dstRate.toDouble()
        val outLen = (input.size / ratio).toInt().coerceAtLeast(1)
        val out = ShortArray(outLen)
        for (i in 0 until outLen) {
            val pos = i * ratio
            val i0 = pos.toInt().coerceIn(0, input.lastIndex)
            val i1 = (i0 + 1).coerceIn(0, input.lastIndex)
            val frac = pos - i0
            out[i] = (input[i0] * (1.0 - frac) + input[i1] * frac).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun createAndLoadWebView(
        context: Context,
        htmlDocument: String,
        width: Int,
        height: Int
    ): WebView = withTimeout(12_000L) {
        withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { cont ->
                val baseUrl = "https://ayesha.local/"
                val wv = WebView(context).apply {
                    visibility = View.INVISIBLE
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = false
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    settings.cacheMode = WebSettings.LOAD_NO_CACHE
                    setLayerType(View.LAYER_TYPE_SOFTWARE, null)
                    measure(
                        View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY)
                    )
                    layout(0, 0, width, height)
                }

                var resumed = false
                wv.webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean = true

                    override fun onPageFinished(view: WebView?, url: String?) {
                        if (!resumed && cont.isActive) {
                            resumed = true
                            cont.resume(wv)
                        }
                    }
                }
                cont.invokeOnCancellation {
                    wv.stopLoading()
                    wv.destroy()
                }
                wv.loadDataWithBaseURL(baseUrl, htmlDocument, "text/html", "utf-8", baseUrl)
            }
        }
    }

    private suspend fun evaluateJs(webView: WebView, script: String): String =
        withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { cont ->
                webView.evaluateJavascript(script) { value ->
                    if (cont.isActive) {
                        cont.resume(value.orEmpty())
                    }
                }
            }
        }

    private fun extractBase64Payload(jsResult: String): String? {
        val trimmed = jsResult.trim().trim('"')
        val marker = "base64,"
        val idx = trimmed.indexOf(marker)
        if (idx < 0) return null
        return trimmed.substring(idx + marker.length)
            .replace("\\/", "/")
            .takeIf { it.isNotBlank() }
    }

    private fun computeTargetBitrate(width: Int, height: Int): Int {
        val pixels = width * height
        return when {
            pixels >= 700_000 -> 4_200_000
            pixels >= 450_000 -> 3_200_000
            else -> 2_200_000
        }
    }

    private fun saveMp4ToMediaStore(
        context: Context,
        sourceFile: File,
        titleBn: String,
        durationMs: Long
    ): Pair<String, String>? {
        if (!sourceFile.exists() || sourceFile.length() == 0L) return null
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val safePrefix = titleBn
            .replace(Regex("""[^\p{L}\p{M}\p{N}\u0980-\u09FF_-]+"""), "_")
            .trim('_')
            .take(28)
            .ifBlank { "Ayesha_2D" }
        val fileName = "${safePrefix}_$stamp.mp4"

        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.DURATION, durationMs.coerceAtLeast(1000L))
            put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/Ayesha")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        return try {
            resolver.openOutputStream(uri)?.use { out ->
                sourceFile.inputStream().use { input ->
                    input.copyTo(out)
                }
            } ?: return null

            val doneValues = ContentValues().apply {
                put(MediaStore.Video.Media.IS_PENDING, 0)
            }
            resolver.update(uri, doneValues, null, null)
            uri.toString() to fileName
        } catch (_: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            null
        }
    }
}
