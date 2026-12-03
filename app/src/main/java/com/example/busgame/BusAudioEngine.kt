package com.example.busgame

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

/**
 * Handles procedural Bangladeshi hydraulic bus horn audio, engine/click tones,
 * Bengali Text-to-Speech NPC voices, and live in-game Bengali microphone recognition.
 */
class BusAudioEngine(private val context: Context) {

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var hornJob: Job? = null
    private var speechRecognizer: SpeechRecognizer? = null

    init {
        try {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val bdLocale = Locale("bn", "BD")
                    val res = tts?.setLanguage(bdLocale)
                    if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                        tts?.setLanguage(Locale("bn", "IN"))
                    }
                    ttsReady = true
                }
            }
        } catch (_: Exception) {
            ttsReady = false
        }
    }

    fun startHydraulicHorn(scope: CoroutineScope) {
        if (hornJob?.isActive == true) return
        hornJob = scope.launch(Dispatchers.IO) {
            val sampleRate = 22050
            val chunkSamples = 2205 // 100ms chunks
            val buffer = ShortArray(chunkSamples)
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(chunkSamples * 2)

            val track = try {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            } catch (_: Exception) {
                null
            } ?: return@launch

            var phase = 0L
            try {
                track.play()
                while (isActive) {
                    for (i in 0 until chunkSamples) {
                        val t = (phase + i).toDouble() / sampleRate.toDouble()
                        // Classic multi-trumpet Bangladeshi coach hydraulic air horn chord
                        val sweep = if ((phase / 3500) % 2L == 0L) 1.0 else 0.96
                        val w1 = sin(2.0 * PI * 311.0 * sweep * t)
                        val w2 = sin(2.0 * PI * 392.0 * sweep * t)
                        val w3 = sin(2.0 * PI * 466.0 * sweep * t)
                        val brass = sin(2.0 * PI * 622.0 * sweep * t) * 0.25
                        val sample = ((w1 * 0.35 + w2 * 0.35 + w3 * 0.25 + brass) * 14000.0)
                            .toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        buffer[i] = sample.toShort()
                    }
                    phase += chunkSamples
                    track.write(buffer, 0, buffer.size)
                }
            } catch (_: Exception) {
            } finally {
                try {
                    track.stop()
                    track.release()
                } catch (_: Exception) {
                }
            }
        }
    }

    fun stopHydraulicHorn() {
        hornJob?.cancel()
        hornJob = null
    }

    fun playShortChime(scope: CoroutineScope, pitchHz: Double = 660.0) {
        scope.launch(Dispatchers.IO) {
            val sampleRate = 22050
            val totalSamples = 2205 // 100ms
            val pcm = ShortArray(totalSamples)
            for (i in 0 until totalSamples) {
                val t = i.toDouble() / sampleRate
                val env = 1.0 - (i.toDouble() / totalSamples)
                pcm[i] = (sin(2.0 * PI * pitchHz * t) * env * 12000.0).toInt().toShort()
            }
            try {
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(pcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(pcm, 0, pcm.size)
                track.play()
                Thread.sleep(120)
                track.stop()
                track.release()
            } catch (_: Exception) {
            }
        }
    }

    fun speakBengali(text: String, isFemale: Boolean) {
        if (!ttsReady || text.isBlank()) return
        try {
            tts?.setPitch(if (isFemale) 1.15f else 0.92f)
            tts?.setSpeechRate(1.02f)
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "bus_npc_${System.currentTimeMillis()}")
        } catch (_: Exception) {
        }
    }

    fun startVoiceRecognition(
        onResult: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onError("এই ডিভাইসে সরাসরি ভয়েস চিনতে সমস্যা হচ্ছে—নিচের মেসেজ বাটনে চাপ দিন।")
            return
        }
        try {
            speechRecognizer?.destroy()
            val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            speechRecognizer = recognizer
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onError(error: Int) {
                    val msg = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                            "কথা শোনা যায়নি, আবার মাইক্রোফোনে চাপ দিয়ে বলুন।"
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                            "মাইক্রোফোন অনুমতি চালু করুন।"
                        else -> "ভয়েস প্রসেস করতে সমস্যা হয়েছে, আবার চেষ্টা করুন।"
                    }
                    onError(msg)
                }

                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val text = matches?.firstOrNull()?.trim().orEmpty()
                    if (text.isNotEmpty()) {
                        onResult(text)
                    } else {
                        onError("কথা পরিষ্কার বোঝা যায়নি, আবার বলুন।")
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "bn-BD")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            }
            recognizer.startListening(intent)
        } catch (_: Exception) {
            onError("মাইক্রোফোন চালু করা যায়নি।")
        }
    }

    fun stopVoiceRecognition() {
        try {
            speechRecognizer?.stopListening()
            speechRecognizer?.destroy()
            speechRecognizer = null
        } catch (_: Exception) {
        }
    }

    fun release() {
        stopHydraulicHorn()
        stopVoiceRecognition()
        try {
            tts?.stop()
            tts?.shutdown()
            tts = null
        } catch (_: Exception) {
        }
    }
}
