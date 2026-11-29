package com.example.video

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.OverlaySettings
import androidx.media3.common.audio.SpeedProvider
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.Brightness
import androidx.media3.effect.Contrast
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.RgbAdjustment
import androidx.media3.effect.RgbFilter
import androidx.media3.effect.StaticOverlaySettings
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteOrder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

sealed class VideoEditOutcome {
    data class Success(val artifact: EditedVideoArtifact) : VideoEditOutcome()
    data class Failure(val messageBn: String) : VideoEditOutcome()
}

/**
 * On-device Media3 Transformer video editor supporting trimming, speed changes,
 * aspect-ratio cropping, color filters, crisp timed Bengali text bitmap overlays,
 * and PCM audio mixing (original audio + meme/cartoon SFX + recorded voiceover).
 */
class Media3VideoEditor(
    private val memeSoundSearchService: MemeSoundSearchService = MemeSoundSearchService()
) {
    @OptIn(UnstableApi::class)
    suspend fun applyEdit(
        context: Context,
        sourceUri: Uri,
        sourceName: String,
        plan: VideoEditPlan,
        attachedSfxCues: List<AttachedSoundCue>,
        recordedVoiceClip: RecordedVoiceClip?,
        onProgress: (Float, String) -> Unit
    ): VideoEditOutcome {
        val appContext = context.applicationContext
        val meta = readMetadata(appContext, sourceUri)
        val rawDurMs = meta.durationMs.coerceAtLeast(1_000L)
        val trimStart = plan.trimStartMs.coerceIn(0L, max(0L, rawDurMs - 400L))
        val trimEnd = if (plan.trimEndMs > trimStart + 300L) plan.trimEndMs.coerceAtMost(rawDurMs) else rawDurMs
        val trimmedDurMs = (trimEnd - trimStart).coerceAtLeast(400L)
        val effectiveDurMs = (trimmedDurMs / plan.speedMultiplier.coerceIn(0.5f, 4.0f)).roundToInt().toLong().coerceAtLeast(350L)

        val outMp4 = File(appContext.cacheDir, "ayesha_edit_${System.currentTimeMillis()}.mp4")
        var tempWav: File? = null

        try {
            val allSfx = (plan.sfxCues + attachedSfxCues.mapIndexed { idx, cue ->
                SfxCueSpec(
                    sfxId = cue.presetId ?: cue.id,
                    atSec = cue.atSec ?: ((idx + 1) * max(0.5f, (effectiveDurMs / 1000f) / (attachedSfxCues.size + 1f))),
                    pitchScale = cue.pitchScale,
                    isOnline = cue.isOnline,
                    onlineAudioUrl = cue.onlineAudioUrl
                )
            })

            val needsCustomAudioMix = allSfx.isNotEmpty() || recordedVoiceClip != null ||
                (plan.originalAudioVolume < 0.92f && !plan.muteOriginalAudio)

            if (needsCustomAudioMix && !plan.muteOriginalAudio) {
                onProgress(0.08f, "অডিও, সাউন্ড ইফেক্ট ও ভয়েস মিক্স হচ্ছে...")
                tempWav = withContext(Dispatchers.IO) {
                    buildMixedAudioWav(
                        context = appContext,
                        sourceUri = sourceUri,
                        trimStartMs = trimStart,
                        trimEndMs = trimEnd,
                        speedMultiplier = plan.speedMultiplier,
                        effectiveDurMs = effectiveDurMs,
                        originalVolume = plan.originalAudioVolume,
                        muteOriginal = plan.muteOriginalAudio,
                        sfxCues = allSfx,
                        voiceClip = recordedVoiceClip
                    )
                }
            } else if (needsCustomAudioMix && (allSfx.isNotEmpty() || recordedVoiceClip != null)) {
                onProgress(0.08f, "ভয়েস ও সাউন্ড ইফেক্ট প্রস্তুত হচ্ছে...")
                tempWav = withContext(Dispatchers.IO) {
                    buildMixedAudioWav(
                        context = appContext,
                        sourceUri = sourceUri,
                        trimStartMs = trimStart,
                        trimEndMs = trimEnd,
                        speedMultiplier = plan.speedMultiplier,
                        effectiveDurMs = effectiveDurMs,
                        originalVolume = 0f,
                        muteOriginal = true,
                        sfxCues = allSfx,
                        voiceClip = recordedVoiceClip
                    )
                }
            }

            onProgress(0.18f, "ভিডিও ফিল্টার ও রেন্ডার শুরু হচ্ছে...")
            val videoEffects = buildVideoEffects(plan)

            val mediaItemBuilder = MediaItem.Builder().setUri(sourceUri)
            if (trimStart > 0L || trimEnd < rawDurMs) {
                mediaItemBuilder.setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(trimStart)
                        .setEndPositionMs(trimEnd)
                        .build()
                )
            }

            val removeVideoAudio = plan.muteOriginalAudio || tempWav != null
            val videoEditedBuilder = EditedMediaItem.Builder(mediaItemBuilder.build())
                .setRemoveAudio(removeVideoAudio)

            if (videoEffects.isNotEmpty()) {
                videoEditedBuilder.setEffects(Effects(emptyList(), videoEffects))
            }
            val speedVal = plan.speedMultiplier.coerceIn(0.5f, 4.0f)
            if (abs(speedVal - 1.0f) > 0.03f) {
                videoEditedBuilder.setSpeed(object : SpeedProvider {
                    override fun getSpeed(presentationTimeUs: Long): Float = speedVal
                    override fun getNextSpeedChangeTimeUs(presentationTimeUs: Long): Long = C.TIME_UNSET
                })
            }

            val videoEditedItem = videoEditedBuilder.build()

            val exportedOk = withContext(Dispatchers.Main) {
                withTimeoutOrNull(240_000L) {
                    runTransformer(
                        context = appContext,
                        videoItem = videoEditedItem,
                        mixedWavFile = tempWav,
                        outFile = outMp4,
                        onProgress = onProgress
                    )
                } ?: false
            }

            if (!exportedOk || !outMp4.exists() || outMp4.length() < 1024L) {
                return VideoEditOutcome.Failure("ভিডিও রেন্ডার করা যায়নি। অনুগ্রহ করে ভিন্ন এডিট নির্দেশনা দিয়ে চেষ্টা করুন।")
            }

            onProgress(0.96f, "গ্যালারিতে সেভ করা হচ্ছে...")
            val saved = withContext(Dispatchers.IO) {
                saveMp4ToGallery(appContext, outMp4, plan.titleBn)
            } ?: return VideoEditOutcome.Failure("এডিট করা ভিডিও গ্যালারিতে সেভ করা যায়নি।")

            onProgress(1.0f, "সম্পন্ন!")
            return VideoEditOutcome.Success(
                EditedVideoArtifact(
                    id = "edit_${UUID.randomUUID()}",
                    titleBn = plan.titleBn,
                    editSummaryBn = plan.summaryBn,
                    sourceName = sourceName,
                    outputContentUri = saved.first,
                    outputFileName = saved.second,
                    aspectLabel = plan.targetAspectLabel ?: "${meta.width}×${meta.height}",
                    durationMs = effectiveDurMs
                )
            )
        } finally {
            runCatching { outMp4.delete() }
            runCatching { tempWav?.delete() }
        }
    }

    @OptIn(UnstableApi::class)
    private fun buildVideoEffects(plan: VideoEditPlan): List<Effect> {
        val effects = mutableListOf<Effect>()

        when (plan.colorFilter) {
            VideoColorFilter.BLACK_WHITE -> effects += RgbFilter.createGrayscaleFilter()
            VideoColorFilter.WARM_CINEMA -> effects += RgbAdjustment.Builder()
                .setRedScale(1.14f)
                .setGreenScale(1.03f)
                .setBlueScale(0.86f)
                .build()
            VideoColorFilter.COOL_VIVID -> effects += RgbAdjustment.Builder()
                .setRedScale(0.92f)
                .setGreenScale(1.04f)
                .setBlueScale(1.16f)
                .build()
            VideoColorFilter.HIGH_CONTRAST -> effects += Contrast(0.32f)
            VideoColorFilter.BRIGHT_POP -> effects += Brightness(0.16f)
            VideoColorFilter.NONE -> Unit
        }

        if (abs(plan.brightnessDelta) > 0.04f) {
            effects += Brightness(plan.brightnessDelta.coerceIn(-0.5f, 0.5f))
        }
        if (abs(plan.contrastDelta) > 0.04f) {
            effects += Contrast(plan.contrastDelta.coerceIn(-0.5f, 0.5f))
        }

        val targetRatio = plan.targetAspectRatio
        if (targetRatio != null && targetRatio > 0.2f) {
            effects += Presentation.createForAspectRatio(
                targetRatio,
                Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
            )
            // Keep export fast & codec-friendly at 720p max short side
            effects += Presentation.createForShortSide(720)
        }

        if (plan.textOverlays.isNotEmpty()) {
            val overlays = plan.textOverlays.take(4).map { spec ->
                createTimedTextBitmapOverlay(spec)
            }
            effects += OverlayEffect(overlays)
        }

        return effects
    }

    @OptIn(UnstableApi::class)
    private fun createTimedTextBitmapOverlay(spec: VideoTextOverlaySpec): BitmapOverlay {
        val bmp = renderBengaliCaptionBitmap(spec)
        val visibleSettings = StaticOverlaySettings.Builder()
            .setBackgroundFrameAnchor(0f, spec.position.anchorY)
            .setOverlayFrameAnchor(0f, spec.position.anchorY)
            .setAlphaScale(1f)
            .build()
        val hiddenSettings = StaticOverlaySettings.Builder()
            .setAlphaScale(0f)
            .build()
        val startUs = spec.startMs.coerceAtLeast(0L) * 1000L
        val endUs = spec.endMs.coerceAtLeast(spec.startMs + 300L) * 1000L

        return object : BitmapOverlay() {
            override fun getBitmap(presentationTimeUs: Long): Bitmap = bmp
            override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings =
                if (presentationTimeUs in startUs..endUs) visibleSettings else hiddenSettings
        }
    }

    private fun renderBengaliCaptionBitmap(spec: VideoTextOverlaySpec): Bitmap {
        val maxTextW = 540
        val textColor = runCatching { Color.parseColor(spec.textHex) }.getOrDefault(Color.WHITE)
        val bgColor = runCatching { Color.parseColor(spec.bgHex) }.getOrDefault(Color.parseColor("#D90F172A"))

        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = 38f
            isFakeBoldText = true
            setShadowLayer(4f, 0f, 2f, Color.argb(170, 0, 0, 0))
        }

        val layout = StaticLayout.Builder.obtain(spec.text, 0, spec.text.length, paint, maxTextW)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(4f, 1.1f)
            .build()

        var maxLineW = 0f
        for (i in 0 until layout.lineCount) {
            maxLineW = max(maxLineW, layout.getLineWidth(i))
        }
        val padH = 34
        val padV = 20
        val bmpW = (maxLineW.roundToInt() + padH * 2).coerceIn(140, maxTextW + padH * 2)
        val bmpH = (layout.height + padV * 2).coerceAtLeast(64)

        val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = bgColor
            style = Paint.Style.FILL
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(120, 255, 255, 255)
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        val rect = RectF(3f, 3f, bmpW - 3f, bmpH - 3f)
        canvas.drawRoundRect(rect, 24f, 24f, bgPaint)
        canvas.drawRoundRect(rect, 24f, 24f, borderPaint)

        canvas.save()
        canvas.translate((bmpW - maxTextW) / 2f, padV.toFloat())
        layout.draw(canvas)
        canvas.restore()
        return bmp
    }

    @OptIn(UnstableApi::class)
    private suspend fun runTransformer(
        context: Context,
        videoItem: EditedMediaItem,
        mixedWavFile: File?,
        outFile: File,
        onProgress: (Float, String) -> Unit
    ): Boolean = suspendCancellableCoroutine { cont ->
        val mainHandler = Handler(Looper.getMainLooper())
        var finished = false
        var transformerRef: Transformer? = null

        val listener = object : Transformer.Listener {
            override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                if (finished) return
                finished = true
                mainHandler.removeCallbacksAndMessages(null)
                if (cont.isActive) cont.resume(true)
            }

            override fun onError(
                composition: Composition,
                exportResult: ExportResult,
                exportException: ExportException
            ) {
                if (finished) return
                finished = true
                mainHandler.removeCallbacksAndMessages(null)
                if (cont.isActive) cont.resume(false)
            }
        }

        try {
            val encoderFactory = DefaultEncoderFactory.Builder(context)
                .setEnableFallback(true)
                .setRequestedVideoEncoderSettings(
                    VideoEncoderSettings.Builder()
                        .setBitrate(3_000_000)
                        .build()
                )
                .build()

            val transformer = Transformer.Builder(context)
                .setVideoMimeType(MimeTypes.VIDEO_H264)
                .setAudioMimeType(MimeTypes.AUDIO_AAC)
                .setEncoderFactory(encoderFactory)
                .addListener(listener)
                .build()
            transformerRef = transformer

            val progressHolder = ProgressHolder()
            val runnable = object : Runnable {
                override fun run() {
                    if (finished || !cont.isActive) return
                    val state = runCatching { transformer.getProgress(progressHolder) }
                        .getOrDefault(Transformer.PROGRESS_STATE_NOT_STARTED)
                    if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                        val pct = progressHolder.progress.coerceIn(1, 95)
                        onProgress(0.20f + 0.74f * (pct / 100f), "ভিডিও এডিট হচ্ছে... $pct%")
                    }
                    if (!finished) mainHandler.postDelayed(this, 350L)
                }
            }

            cont.invokeOnCancellation {
                finished = true
                mainHandler.removeCallbacksAndMessages(null)
                mainHandler.post { runCatching { transformerRef?.cancel() } }
            }

            if (mixedWavFile != null && mixedWavFile.exists()) {
                val audioItem = EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(mixedWavFile))).build()
                val composition = Composition.Builder(
                    EditedMediaItemSequence.withVideoFrom(listOf(videoItem)),
                    EditedMediaItemSequence.withAudioFrom(listOf(audioItem))
                ).build()
                transformer.start(composition, outFile.absolutePath)
            } else {
                transformer.start(videoItem, outFile.absolutePath)
            }
            mainHandler.postDelayed(runnable, 300L)
        } catch (_: Throwable) {
            finished = true
            mainHandler.removeCallbacksAndMessages(null)
            if (cont.isActive) cont.resume(false)
        }
    }

    private suspend fun buildMixedAudioWav(
        context: Context,
        sourceUri: Uri,
        trimStartMs: Long,
        trimEndMs: Long,
        speedMultiplier: Float,
        effectiveDurMs: Long,
        originalVolume: Float,
        muteOriginal: Boolean,
        sfxCues: List<SfxCueSpec>,
        voiceClip: RecordedVoiceClip?
    ): File? {
        val sampleRate = CartoonSfxSynthesizer.SAMPLE_RATE
        val totalSamples = ((effectiveDurMs * sampleRate) / 1000L).toInt().coerceAtLeast(sampleRate / 2)
        val mixFloat = FloatArray(totalSamples)

        // 1. Original video audio (decoded + trimmed + time-scaled if needed)
        if (!muteOriginal && originalVolume > 0.02f) {
            val origPcm = decodeUriAudioTo24kMono(context, sourceUri, trimStartMs, trimEndMs)
            if (origPcm != null && origPcm.isNotEmpty()) {
                val speed = speedMultiplier.coerceIn(0.5f, 4.0f)
                for (i in 0 until totalSamples) {
                    val srcPos = (i * speed).roundToInt()
                    if (srcPos in origPcm.indices) {
                        mixFloat[i] += (origPcm[srcPos] / 32768f) * originalVolume
                    }
                }
            }
        }

        // 2. Recorded voiceover clip
        if (voiceClip != null && File(voiceClip.pcmFilePath).exists()) {
            val voiceSamples = CartoonSfxSynthesizer.bytesLeToShorts(File(voiceClip.pcmFilePath).readBytes())
            for (i in voiceSamples.indices) {
                if (i >= totalSamples) break
                mixFloat[i] += (voiceSamples[i] / 32768f) * 0.95f
            }
        }

        // 3. Timed SFX & online meme clips
        for (cue in sfxCues.take(16)) {
            val sfxPcm = if (cue.isOnline && !cue.onlineAudioUrl.isNullOrBlank()) {
                memeSoundSearchService.downloadAndDecodePcm24k(context, cue.onlineAudioUrl, maxSeconds = 6)
            } else {
                CartoonSfxSynthesizer.synthesizePcm16(
                    CartoonSfxCatalog.findById(cue.sfxId),
                    pitchScale = cue.pitchScale,
                    volume = 0.8f
                )
            }
            if (sfxPcm != null && sfxPcm.isNotEmpty()) {
                val startIdx = (cue.atSec * sampleRate).roundToInt().coerceIn(0, max(0, totalSamples - 1))
                for (i in sfxPcm.indices) {
                    val dst = startIdx + i
                    if (dst >= totalSamples) break
                    mixFloat[dst] += (sfxPcm[i] / 32768f) * 0.85f
                }
            }
        }

        val outSamples = ShortArray(totalSamples)
        for (i in 0 until totalSamples) {
            val limited = Math.tanh(mixFloat[i].toDouble()).toFloat()
            outSamples[i] = (limited * 32767f).roundToInt().coerceIn(-32767, 32767).toShort()
        }

        val wavFile = File(context.cacheDir, "edit_mix_${System.currentTimeMillis()}.wav")
        VoiceClipRecorder.writePcmAsWav(outSamples, wavFile, sampleRate)
        return wavFile
    }

    private fun decodeUriAudioTo24kMono(
        context: Context,
        uri: Uri,
        startMs: Long,
        endMs: Long
    ): ShortArray? {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        return try {
            extractor.setDataSource(context, uri, null)
            var audioIdx = -1
            var fmt: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioIdx = i
                    fmt = f
                    break
                }
            }
            if (audioIdx < 0 || fmt == null) return null
            extractor.selectTrack(audioIdx)
            if (startMs > 0L) {
                extractor.seekTo(startMs * 1000L, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
            }

            val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
            val dec = MediaCodec.createDecoderByType(mime)
            codec = dec
            dec.configure(fmt, null, null, 0)
            dec.start()

            var sampleRate = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channels = if (fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
            } else 1

            val pcmRaw = ByteArrayOutputStream()
            val info = MediaCodec.BufferInfo()
            var inEos = false
            var outEos = false
            val startUs = startMs * 1000L
            val endUs = endMs * 1000L

            while (!outEos) {
                if (!inEos) {
                    val inIdx = dec.dequeueInputBuffer(5_000L)
                    if (inIdx >= 0) {
                        val buf = dec.getInputBuffer(inIdx)
                        val sz = if (buf != null) extractor.readSampleData(buf, 0) else -1
                        val pts = extractor.sampleTime
                        if (sz < 0 || (endUs > 0 && pts > endUs + 250_000L)) {
                            dec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inEos = true
                        } else {
                            dec.queueInputBuffer(inIdx, 0, sz, pts, 0)
                            extractor.advance()
                        }
                    }
                }
                val outIdx = dec.dequeueOutputBuffer(info, 5_000L)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outFmt = dec.outputFormat
                        if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) sampleRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) channels = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                    }
                    outIdx >= 0 -> {
                        val outBuf = dec.getOutputBuffer(outIdx)
                        if (outBuf != null && info.size > 0 && info.presentationTimeUs >= startUs && (endUs <= 0 || info.presentationTimeUs <= endUs)) {
                            outBuf.position(info.offset)
                            outBuf.limit(info.offset + info.size)
                            val chunk = ByteArray(info.size)
                            outBuf.get(chunk)
                            pcmRaw.write(chunk)
                        }
                        dec.releaseOutputBuffer(outIdx, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outEos = true
                    }
                }
            }

            val bytes = pcmRaw.toByteArray()
            if (bytes.size < 4) return null
            val bb = java.nio.ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            val frames = (bytes.size / 2) / channels
            if (frames <= 0) return null
            val mono = ShortArray(frames)
            for (f in 0 until frames) {
                var sum = 0
                for (c in 0 until channels) sum += bb.short.toInt()
                mono[f] = (sum / channels).coerceIn(-32767, 32767).toShort()
            }
            MemeSoundSearchService.resampleTo24k(mono, sampleRate)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    data class VideoMeta(val durationMs: Long, val width: Int, val height: Int)

    fun readMetadata(context: Context, uri: Uri): VideoMeta {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(context, uri)
            val dur = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val w = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val h = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            VideoMeta(dur, w, h)
        } catch (_: Exception) {
            VideoMeta(0L, 0, 0)
        } finally {
            runCatching { r.release() }
        }
    }

    private fun saveMp4ToGallery(context: Context, src: File, titleBn: String): Pair<String, String>? {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val safePrefix = titleBn.replace(Regex("""[^\p{L}\p{M}\p{N}_-]+"""), "_").trim('_').take(22)
            .ifBlank { "Ayesha_Edit" }
        val fileName = "${safePrefix}_$stamp.mp4"

        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/Ayesha")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        return try {
            resolver.openOutputStream(uri)?.use { out ->
                src.inputStream().use { input -> input.copyTo(out) }
            } ?: return null
            resolver.update(uri, ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }, null, null)
            uri.toString() to fileName
        } catch (_: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            null
        }
    }
}
