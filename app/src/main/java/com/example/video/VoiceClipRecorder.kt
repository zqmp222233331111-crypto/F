package com.example.video

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class VoicePitchPreset(val id: String, val labelBn: String, val pitchRatio: Float) {
    NATURAL("natural", "স্বাভাবিক", 1.0f),
    CARTOON_HIGH("cartoon_high", "কার্টুন চিকন", 1.28f),
    DEEP_FUNNY("deep_funny", "গম্ভীর কণ্ঠ", 0.80f)
}

data class RecordedVoiceClip(
    val id: String,
    val labelBn: String,
    val pcmFilePath: String,
    val durationMs: Long,
    val pitchPreset: VoicePitchPreset = VoicePitchPreset.NATURAL
)

/**
 * Records the creator's own voice (24kHz 16-bit mono PCM) with live amplitude feedback
 * and optional cartoon pitch presets for dubbing 2D cartoons or edited videos.
 */
class VoiceClipRecorder(private val context: Context) {

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _liveAmplitude = MutableStateFlow(0f)
    val liveAmplitude: StateFlow<Float> = _liveAmplitude.asStateFlow()

    private val _elapsedSec = MutableStateFlow(0)
    val elapsedSec: StateFlow<Int> = _elapsedSec.asStateFlow()

    private var recordJob: Job? = null
    private var activeRecorder: AudioRecord? = null
    private val capturedStream = ByteArrayOutputStream()

    @SuppressLint("MissingPermission")
    fun startRecording(scope: CoroutineScope, maxSeconds: Int = 45) {
        if (_isRecording.value) return
        capturedStream.reset()
        _liveAmplitude.value = 0f
        _elapsedSec.value = 0

        val sampleRate = CartoonSfxSynthesizer.SAMPLE_RATE
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4800)

        val recorder = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            minBuf * 2
        )
        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            runCatching { recorder.release() }
            return
        }

        activeRecorder = recorder
        _isRecording.value = true

        recordJob = scope.launch(Dispatchers.IO) {
            val shortBuf = ShortArray(1200)
            val maxBytes = maxSeconds * sampleRate * 2
            val startedMs = System.currentTimeMillis()
            try {
                recorder.startRecording()
                while (isActive && _isRecording.value && capturedStream.size() < maxBytes) {
                    val read = recorder.read(shortBuf, 0, shortBuf.size)
                    if (read > 0) {
                        var sumSq = 0.0
                        val bb = ByteBuffer.allocate(read * 2).order(ByteOrder.LITTLE_ENDIAN)
                        for (i in 0 until read) {
                            val s = shortBuf[i]
                            bb.putShort(s)
                            sumSq += s.toDouble() * s.toDouble()
                        }
                        capturedStream.write(bb.array())
                        val rms = sqrt(sumSq / read) / 32768.0
                        _liveAmplitude.value = (rms * 3.5).toFloat().coerceIn(0f, 1f)
                        _elapsedSec.value = ((System.currentTimeMillis() - startedMs) / 1000L).toInt()
                    }
                }
            } catch (_: Exception) {
            } finally {
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
                activeRecorder = null
                _isRecording.value = false
                _liveAmplitude.value = 0f
            }
        }
    }

    suspend fun stopAndSave(pitchPreset: VoicePitchPreset = VoicePitchPreset.NATURAL): RecordedVoiceClip? =
        withContext(Dispatchers.IO) {
            _isRecording.value = false
            recordJob?.join()
            recordJob = null

            val rawBytes = capturedStream.toByteArray()
            capturedStream.reset()
            if (rawBytes.size < 2400) return@withContext null

            var samples = CartoonSfxSynthesizer.bytesLeToShorts(rawBytes)
            if (abs(pitchPreset.pitchRatio - 1.0f) > 0.03f) {
                samples = applyOlaPitchShift(samples, pitchPreset.pitchRatio)
            }
            val finalBytes = CartoonSfxSynthesizer.shortsToBytesLe(samples)
            val dir = File(context.cacheDir, "voice_clips").apply { mkdirs() }
            val outFile = File(dir, "mic_${System.currentTimeMillis()}.pcm")
            outFile.writeBytes(finalBytes)

            val durationMs = (samples.size.toLong() * 1000L) / CartoonSfxSynthesizer.SAMPLE_RATE
            RecordedVoiceClip(
                id = "mic_${System.currentTimeMillis()}",
                labelBn = "নিজের ভয়েস (${pitchPreset.labelBn})",
                pcmFilePath = outFile.absolutePath,
                durationMs = durationMs.coerceAtLeast(200L),
                pitchPreset = pitchPreset
            )
        }

    fun cancel() {
        _isRecording.value = false
        recordJob?.cancel()
        recordJob = null
        runCatching {
            activeRecorder?.stop()
            activeRecorder?.release()
        }
        activeRecorder = null
        capturedStream.reset()
        _liveAmplitude.value = 0f
    }

    companion object {
        /**
         * Time-preserving overlap-add pitch shifter (keeps dialogue duration natural without chipmunk speedup).
         */
        fun applyOlaPitchShift(input: ShortArray, pitchRatio: Float): ShortArray {
            if (input.size < 512 || abs(pitchRatio - 1.0f) < 0.03f) return input
            val clampedRatio = pitchRatio.coerceIn(0.68f, 1.5f)
            val winSize = 960
            val synthesisHop = 240
            val analysisHop = (synthesisHop / clampedRatio).roundToInt().coerceIn(96, 480)

            // 1. Time-stretch using OLA by 1/clampedRatio so resampling back preserves original length
            val stretched = FloatArray((input.size * clampedRatio).roundToInt() + winSize)
            val winWeights = FloatArray(stretched.size)
            val hann = FloatArray(winSize) { idx ->
                (0.5 * (1.0 - cos(2.0 * PI * idx / (winSize - 1)))).toFloat()
            }

            var inPos = 0
            var outPos = 0
            while (inPos + winSize <= input.size && outPos + winSize <= stretched.size) {
                for (j in 0 until winSize) {
                    val w = hann[j]
                    stretched[outPos + j] += input[inPos + j].toFloat() * w
                    winWeights[outPos + j] += w
                }
                inPos += analysisHop
                outPos += synthesisHop
            }

            for (i in stretched.indices) {
                if (winWeights[i] > 0.01f) {
                    stretched[i] /= winWeights[i]
                }
            }

            // 2. Resample stretched buffer back to original sample count
            val out = ShortArray(input.size)
            for (i in input.indices) {
                val srcPos = i * clampedRatio
                val i0 = srcPos.toInt().coerceIn(0, stretched.lastIndex)
                val i1 = (i0 + 1).coerceIn(0, stretched.lastIndex)
                val frac = srcPos - i0
                val v = (stretched[i0] * (1f - frac) + stretched[i1] * frac).roundToInt()
                out[i] = v.coerceIn(-32767, 32767).toShort()
            }
            return out
        }

        /**
         * Writes a standard 16-bit mono 24kHz RIFF WAV file usable by Media3 Transformer Composition.
         */
        fun writePcmAsWav(samples: ShortArray, outWavFile: File, sampleRate: Int = CartoonSfxSynthesizer.SAMPLE_RATE) {
            val dataBytes = samples.size * 2
            val totalChunkSize = 36 + dataBytes
            FileOutputStream(outWavFile).use { fos ->
                val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
                    put("RIFF".toByteArray(Charsets.US_ASCII))
                    putInt(totalChunkSize)
                    put("WAVE".toByteArray(Charsets.US_ASCII))
                    put("fmt ".toByteArray(Charsets.US_ASCII))
                    putInt(16) // PCM chunk size
                    putShort(1) // PCM format
                    putShort(1) // Mono
                    putInt(sampleRate)
                    putInt(sampleRate * 2)
                    putShort(2)
                    putShort(16)
                    put("data".toByteArray(Charsets.US_ASCII))
                    putInt(dataBytes)
                }
                fos.write(header.array())
                fos.write(CartoonSfxSynthesizer.shortsToBytesLe(samples))
            }
        }
    }
}
