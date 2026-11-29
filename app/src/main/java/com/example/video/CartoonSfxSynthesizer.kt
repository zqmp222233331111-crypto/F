package com.example.video

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Procedural 24kHz 16-bit mono PCM synthesizer for instant offline cartoon & meme SFX.
 * Zero APK binary bloat while supporting continuous pitch scaling (0.7x..1.5x)
 * for hundreds of distinct comedic variations.
 */
object CartoonSfxSynthesizer {
    const val SAMPLE_RATE = 24_000

    private var activeTrack: AudioTrack? = null

    fun synthesizePcm16(
        preset: SoundEffectPreset,
        pitchScale: Float = 1.0f,
        volume: Float = 0.85f
    ): ShortArray {
        val raw = generateRawSamples(preset.synthKind, preset.durationMs)
        val clampedPitch = pitchScale.coerceIn(0.7f, 1.5f)
        val scaled = if (abs(clampedPitch - 1.0f) < 0.02f) {
            raw
        } else {
            resamplePitch(raw, clampedPitch)
        }
        val safeVol = volume.coerceIn(0.05f, 1.0f)
        val out = ShortArray(scaled.size)
        for (i in scaled.indices) {
            val v = (scaled[i] * safeVol * 32767f).roundToInt().coerceIn(-32767, 32767)
            out[i] = v.toShort()
        }
        return out
    }

    fun shortsToBytesLe(samples: ShortArray): ByteArray {
        val out = ByteArray(samples.size * 2)
        for (i in samples.indices) {
            val s = samples[i].toInt()
            out[i * 2] = (s and 0xFF).toByte()
            out[i * 2 + 1] = ((s shr 8) and 0xFF).toByte()
        }
        return out
    }

    fun bytesLeToShorts(bytes: ByteArray): ShortArray {
        val count = bytes.size / 2
        val out = ShortArray(count)
        for (i in 0 until count) {
            val lo = bytes[i * 2].toInt() and 0xFF
            val hi = bytes[i * 2 + 1].toInt()
            out[i] = ((hi shl 8) or lo).toShort()
        }
        return out
    }

    suspend fun playPreview(
        preset: SoundEffectPreset,
        pitchScale: Float = 1.0f
    ) {
        val pcm = synthesizePcm16(preset, pitchScale = pitchScale)
        playShortArrayPreview(pcm)
    }

    suspend fun playShortArrayPreview(samples: ShortArray) = withContext(Dispatchers.IO) {
        stopPreview()
        if (samples.isEmpty()) return@withContext
        val bytes = shortsToBytesLe(samples)
        val minBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4800)

        var track: AudioTrack? = null
        try {
            track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(maxOf(minBuf, minOf(bytes.size, SAMPLE_RATE * 2)))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
            activeTrack = track
            track.play()
            var offset = 0
            while (offset < bytes.size && isActive) {
                val chunk = minOf(4800, bytes.size - offset)
                val written = track.write(bytes, offset, chunk)
                if (written <= 0) break
                offset += written
            }
            val durationMs = (samples.size.toLong() * 1000L) / SAMPLE_RATE
            delay(durationMs.coerceIn(120L, 6000L))
        } catch (_: Exception) {
        } finally {
            runCatching {
                track?.stop()
                track?.release()
            }
            if (activeTrack === track) {
                activeTrack = null
            }
        }
    }

    fun stopPreview() {
        runCatching {
            activeTrack?.stop()
            activeTrack?.release()
        }
        activeTrack = null
    }

    private fun resamplePitch(input: FloatArray, pitchScale: Float): FloatArray {
        val outLen = (input.size / pitchScale).roundToInt().coerceAtLeast(16)
        val out = FloatArray(outLen)
        for (i in 0 until outLen) {
            val srcPos = i * pitchScale
            val idx0 = srcPos.toInt().coerceIn(0, input.lastIndex)
            val idx1 = (idx0 + 1).coerceIn(0, input.lastIndex)
            val frac = srcPos - idx0
            out[i] = input[idx0] * (1f - frac) + input[idx1] * frac
        }
        return out
    }

    private fun generateRawSamples(kind: SfxSynthKind, durationMs: Int): FloatArray {
        val n = ((durationMs.coerceIn(120, 2500) * SAMPLE_RATE) / 1000).coerceAtLeast(1200)
        val out = FloatArray(n)
        val rng = Random(kind.ordinal * 9137L + 42L)
        var phase = 0.0
        var phase2 = 0.0
        var lpState = 0.0

        for (i in 0 until n) {
            val t = i.toDouble() / SAMPLE_RATE.toDouble()
            val p = i.toDouble() / n.toDouble()
            val white = rng.nextDouble() * 2.0 - 1.0

            val sample: Double = when (kind) {
                SfxSynthKind.BOING -> {
                    val f = 220.0 + 340.0 * sin(p * PI) + 65.0 * sin(t * 28.0)
                    phase += 2.0 * PI * f / SAMPLE_RATE
                    val env = exp(-4.2 * p) * minOf(1.0, p / 0.04)
                    sin(phase) * env
                }
                SfxSynthKind.BONK -> {
                    val f = 430.0 * exp(-7.5 * p) + 125.0
                    phase += 2.0 * PI * f / SAMPLE_RATE
                    val env = exp(-10.0 * p)
                    val thud = sin(phase) * 0.85 + (sin(phase * 2.1) * 0.25)
                    val click = if (p < 0.08) white * (1.0 - p / 0.08) * 0.35 else 0.0
                    (thud + click) * env
                }
                SfxSynthKind.SLAP -> {
                    lpState = lpState * 0.45 + white * 0.55
                    val f = 290.0 * exp(-12.0 * p) + 85.0
                    phase += 2.0 * PI * f / SAMPLE_RATE
                    val snap = (white - lpState * 0.35) * exp(-16.0 * p)
                    val punch = sin(phase) * exp(-11.0 * p) * 0.55
                    snap * 0.85 + punch
                }
                SfxSynthKind.WHOOSH -> {
                    val cutoff = 0.04 + 0.36 * sin(p * PI)
                    lpState += cutoff * (white - lpState)
                    val env = sin(p * PI)
                    lpState * env * 1.35
                }
                SfxSynthKind.POP -> {
                    val f = 260.0 + 980.0 * p * p
                    phase += 2.0 * PI * f / SAMPLE_RATE
                    val env = sin(p * PI) * exp(-4.0 * p)
                    sin(phase) * env * 0.95
                }
                SfxSynthKind.SLIDE_UP -> {
                    val f = 320.0 + 1450.0 * (p * p)
                    phase += 2.0 * PI * f / SAMPLE_RATE
                    val env = minOf(1.0, p / 0.05) * (1.0 - maxOf(0.0, (p - 0.82) / 0.18))
                    (sin(phase) * 0.8 + sin(phase * 2.0) * 0.12) * env
                }
                SfxSynthKind.SLIDE_DOWN -> {
                    val f = 1550.0 * exp(-2.1 * p) + 160.0
                    phase += 2.0 * PI * f / SAMPLE_RATE
                    val env = minOf(1.0, p / 0.04) * (1.0 - maxOf(0.0, (p - 0.8) / 0.2))
                    sin(phase) * env * 0.85
                }
                SfxSynthKind.COIN -> {
                    val f = if (p < 0.26) 987.77 else 1318.51
                    phase += 2.0 * PI * f / SAMPLE_RATE
                    val env = exp(-5.0 * maxOf(0.0, p - if (p < 0.26) 0.0 else 0.26))
                    (sin(phase) * 0.78 + sin(phase * 2.0) * 0.18) * env
                }
                SfxSynthKind.BELL -> {
                    phase += 2.0 * PI * 1046.5 / SAMPLE_RATE
                    phase2 += 2.0 * PI * 2093.0 / SAMPLE_RATE
                    val env = exp(-4.8 * p)
                    (sin(phase) * 0.7 + sin(phase2) * 0.25 + sin(phase * 2.75) * 0.12) * env
                }
                SfxSynthKind.VINE_BOOM -> {
                    val f = 145.0 * exp(-5.2 * p) + 46.0
                    phase += 2.0 * PI * f / SAMPLE_RATE
                    val sub = sin(phase)
                    val sat = Math.tanh(sub * 2.1)
                    val punch = if (p < 0.06) white * 0.3 * (1.0 - p / 0.06) else 0.0
                    (sat * 0.9 + punch) * exp(-3.4 * p)
                }
                SfxSynthKind.DUN_DUN_DUN -> {
                    val (freq, localP) = when {
                        p < 0.25 -> 196.0 to (p / 0.25)
                        p < 0.50 -> 185.0 to ((p - 0.25) / 0.25)
                        else -> 155.56 to ((p - 0.50) / 0.50)
                    }
                    phase += 2.0 * PI * freq / SAMPLE_RATE
                    phase2 += 2.0 * PI * (freq * 1.5) / SAMPLE_RATE
                    val env = minOf(1.0, localP / 0.04) * exp(-3.2 * localP)
                    val brass = Math.tanh((sin(phase) + 0.55 * sin(phase * 2.0) + 0.35 * sin(phase2)) * 1.4)
                    brass * env * 0.8
                }
                SfxSynthKind.DRUM_ROLL -> {
                    val hitRate = 14.0 + 18.0 * p
                    val hitPhase = (t * hitRate) % 1.0
                    val hitEnv = exp(-12.0 * hitPhase) * (0.35 + 0.65 * p)
                    lpState = lpState * 0.5 + white * 0.5
                    val snare = (white - lpState * 0.4) * hitEnv
                    val finalCrash = if (p > 0.86) white * exp(-10.0 * (p - 0.86)) * 0.9 else 0.0
                    (snare * 0.72 + finalCrash).coerceIn(-1.0, 1.0)
                }
                SfxSynthKind.RIMSHOT -> {
                    when {
                        p < 0.22 -> {
                            phase += 2.0 * PI * 180.0 / SAMPLE_RATE
                            (sin(phase) * 0.7 + white * 0.35) * exp(-18.0 * p)
                        }
                        p < 0.44 -> {
                            val lp = (p - 0.22) / 0.22
                            phase += 2.0 * PI * 150.0 / SAMPLE_RATE
                            (sin(phase) * 0.75 + white * 0.3) * exp(-15.0 * lp)
                        }
                        else -> {
                            val lp = (p - 0.44) / 0.56
                            val shimmer = white * 0.75 + sin(t * 6200.0) * 0.2
                            shimmer * exp(-7.5 * lp)
                        }
                    }
                }
                SfxSynthKind.LASER -> {
                    val f = 1850.0 * exp(-6.5 * p) + 180.0
                    phase += 2.0 * PI * f / SAMPLE_RATE
                    val env = minOf(1.0, p / 0.03) * exp(-3.5 * p)
                    Math.tanh(sin(phase) * 1.8) * env * 0.75
                }
                SfxSynthKind.EXPLOSION -> {
                    val alpha = 0.03 + 0.14 * exp(-5.0 * p)
                    lpState += alpha * (white - lpState)
                    val f = 92.0 * exp(-4.0 * p) + 38.0
                    phase += 2.0 * PI * f / SAMPLE_RATE
                    val rumble = lpState * 2.1 + sin(phase) * 0.55
                    Math.tanh(rumble * 1.4) * exp(-3.1 * p)
                }
                SfxSynthKind.SPARKLE -> {
                    val notes = doubleArrayOf(1046.5, 1318.5, 1567.98, 2093.0, 2637.02)
                    val idx = (p * notes.size).toInt().coerceIn(0, notes.lastIndex)
                    val localP = (p * notes.size) % 1.0
                    phase += 2.0 * PI * notes[idx] / SAMPLE_RATE
                    val env = exp(-4.5 * localP) * (1.0 - maxOf(0.0, (p - 0.85) / 0.15))
                    (sin(phase) + 0.3 * sin(phase * 2.0)) * env * 0.65
                }
                SfxSynthKind.GIGGLE -> {
                    val pulse = (p * 5.0) % 1.0
                    val f = 620.0 + 180.0 * sin(p * PI * 3.0) + 140.0 * sin(pulse * PI)
                    phase += 2.0 * PI * f / SAMPLE_RATE
                    val env = sin(pulse * PI) * (1.0 - p * 0.35)
                    sin(phase) * env * 0.72
                }
                SfxSynthKind.SAD_HORN -> {
                    val (freq, localP) = when {
                        p < 0.22 -> 311.13 to (p / 0.22)
                        p < 0.44 -> 293.66 to ((p - 0.22) / 0.22)
                        p < 0.66 -> 277.18 to ((p - 0.44) / 0.22)
                        else -> {
                            val tailP = (p - 0.66) / 0.34
                            (261.63 - 34.0 * tailP + 6.0 * sin(t * 28.0)) to tailP
                        }
                    }
                    phase += 2.0 * PI * freq / SAMPLE_RATE
                    val env = minOf(1.0, localP / 0.06) * (1.0 - 0.65 * localP)
                    Math.tanh((sin(phase) + 0.45 * sin(phase * 2.0) + 0.2 * sin(phase * 3.0)) * 1.2) * env * 0.72
                }
                SfxSynthKind.ALARM -> {
                    val f = 760.0 + 360.0 * sin(t * 14.0)
                    phase += 2.0 * PI * f / SAMPLE_RATE
                    val env = minOf(1.0, p / 0.04) * (1.0 - maxOf(0.0, (p - 0.9) / 0.1))
                    Math.tanh(sin(phase) * 1.8) * env * 0.62
                }
                SfxSynthKind.HEARTBEAT -> {
                    val cycle = (p * 2.0) % 1.0
                    val lub = if (cycle < 0.22) exp(-16.0 * cycle) else 0.0
                    val dub = if (cycle in 0.26..0.52) exp(-18.0 * (cycle - 0.26)) * 0.75 else 0.0
                    phase += 2.0 * PI * 64.0 / SAMPLE_RATE
                    sin(phase) * (lub + dub) * 0.95
                }
                SfxSynthKind.CRICKET -> {
                    val burstCycle = (p * 3.0) % 1.0
                    val chirp = if (burstCycle < 0.55) {
                        val pulse = (burstCycle * 7.0) % 1.0
                        if (pulse < 0.55) sin(pulse / 0.55 * PI) else 0.0
                    } else 0.0
                    phase += 2.0 * PI * 4250.0 / SAMPLE_RATE
                    sin(phase) * chirp * 0.48
                }
                SfxSynthKind.APPLAUSE -> {
                    val clapCycle = (t * 9.5 + sin(t * 4.2) * 0.35) % 1.0
                    val burst = exp(-6.0 * clapCycle) * 0.6 + 0.4
                    lpState = lpState * 0.35 + white * 0.65
                    val env = minOf(1.0, p / 0.08) * (1.0 - maxOf(0.0, (p - 0.8) / 0.2))
                    (white * 0.65 + lpState * 0.35) * burst * env * 0.72
                }
            }

            out[i] = sample.toFloat().coerceIn(-0.98f, 0.98f)
        }
        return out
    }
}
