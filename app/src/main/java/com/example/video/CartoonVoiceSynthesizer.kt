package com.example.video

import android.content.Context
import android.util.Base64
import com.example.live.GeminiLiveClient
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class CartoonVoicePreset(
    val id: String,
    val labelBn: String,
    val geminiVoiceName: String,
    val pitchShift: Float,
    val actingDirection: String
)

data class DialogueLineSpec(
    val speakerId: String,
    val speakerNameBn: String,
    val text: String,
    val voicePresetId: String,
    val pauseAfterMs: Int = 280,
    val targetStartSec: Float? = null
)

data class SfxCueSpec(
    val sfxId: String,
    val atSec: Float,
    val pitchScale: Float = 1.0f,
    val isOnline: Boolean = false,
    val onlineAudioUrl: String? = null
)

data class SynthesizedCartoonAudioResult(
    val pcmFilePath: String,
    val durationSec: Int,
    val dialogueTurns: List<DialogueTurnInfo>,
    val sfxCount: Int,
    val lipSyncFramesJson: String
)

object CartoonVoiceCatalog {
    val presets: List<CartoonVoicePreset> = listOf(
        CartoonVoicePreset(
            id = "hero_female",
            labelBn = "উষ্ণ নারী কণ্ঠ",
            geminiVoiceName = "Sulafat",
            pitchShift = 1.0f,
            actingDirection = "warm, natural, expressive Bangladeshi storytelling voice"
        ),
        CartoonVoicePreset(
            id = "youth_girl",
            labelBn = "চনমনে মেয়ে/তরুণী",
            geminiVoiceName = "Leda",
            pitchShift = 1.04f,
            actingDirection = "bright, lively, playful cartoon character voice"
        ),
        CartoonVoicePreset(
            id = "confident_female",
            labelBn = "দৃঢ়/বুদ্ধিমতী কণ্ঠ",
            geminiVoiceName = "Kore",
            pitchShift = 1.0f,
            actingDirection = "clear, confident, expressive voice"
        ),
        CartoonVoicePreset(
            id = "friendly_male",
            labelBn = "বন্ধুসুলভ পুরুষ কণ্ঠ",
            geminiVoiceName = "Charon",
            pitchShift = 1.0f,
            actingDirection = "friendly, expressive natural male cartoon character voice"
        ),
        CartoonVoicePreset(
            id = "funny_male",
            labelBn = "মজার কমেডি কণ্ঠ",
            geminiVoiceName = "Puck",
            pitchShift = 1.08f,
            actingDirection = "energetic, witty, comedic cartoon character voice"
        ),
        CartoonVoicePreset(
            id = "deep_boss",
            labelBn = "গম্ভীর/দানব কণ্ঠ",
            geminiVoiceName = "Fenrir",
            pitchShift = 0.86f,
            actingDirection = "deep, dramatic, booming cartoon boss or narrator voice"
        ),
        CartoonVoicePreset(
            id = "cute_kid",
            labelBn = "ছোট বাচ্চা/প্রাণী",
            geminiVoiceName = "Zephyr",
            pitchShift = 1.24f,
            actingDirection = "adorable, excited, cute little character voice"
        )
    )

    fun findPreset(id: String?): CartoonVoicePreset =
        presets.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) } ?: presets.first()

    fun validIdsPromptHint(): String =
        presets.joinToString(", ") { "${it.id} (${it.labelBn})" }
}

data class SynthesizedDialogueStems(
    val placedTurns: List<Pair<DialogueTurnInfo, ShortArray>>,
    val effectiveDurationSec: Int
)

/**
 * Synthesizes expressive multi-character Bengali/English cartoon dialogue via Gemini Live audio,
 * mixes procedural & online meme SFX + optional creator voice clips with speech-aware ducking,
 * and computes frame-accurate 24fps envelope + viseme lip-sync data.
 */
class CartoonVoiceSynthesizer(
    private val memeSoundSearchService: MemeSoundSearchService = MemeSoundSearchService(),
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .build()
) {
    suspend fun synthesizeDialogueStems(
        apiKey: String,
        targetDurationSec: Int,
        dialogueLines: List<DialogueLineSpec>,
        recordedVoiceClip: RecordedVoiceClip?
    ): SynthesizedDialogueStems = withContext(Dispatchers.IO) {
        val sampleRate = CartoonSfxSynthesizer.SAMPLE_RATE
        val placedDialogueTurns = mutableListOf<Pair<DialogueTurnInfo, ShortArray>>()

        if (recordedVoiceClip != null && File(recordedVoiceClip.pcmFilePath).exists()) {
            val rawMic = CartoonSfxSynthesizer.bytesLeToShorts(File(recordedVoiceClip.pcmFilePath).readBytes())
            val speakerId = dialogueLines.firstOrNull()?.speakerId ?: "char1"
            val speakerName = dialogueLines.firstOrNull()?.speakerNameBn ?: "নিজের ভয়েস"
            val durMs = (rawMic.size * 1000L) / sampleRate
            placedDialogueTurns += DialogueTurnInfo(
                speakerId = speakerId,
                speakerNameBn = speakerName,
                text = recordedVoiceClip.labelBn,
                startSec = 0.2f,
                endSec = (0.2f + durMs / 1000f),
                voicePresetId = "mic"
            ) to rawMic
        } else if (dialogueLines.isNotEmpty() && apiKey.isNotBlank()) {
            val cappedLines = dialogueLines.take(10)
            val semaphore = Semaphore(3)
            val synthesizedClips = coroutineScope {
                cappedLines.map { line ->
                    async {
                        val preset = CartoonVoiceCatalog.findPreset(line.voicePresetId)
                        semaphore.withPermit {
                            var samples = synthesizeSingleLineViaGeminiLive(
                                apiKey = apiKey,
                                text = line.text,
                                preset = preset
                            )?.let { trimSilence(it) }

                            if (samples == null || samples.size < 1200) {
                                samples = synthesizeSingleLineViaGeminiLive(
                                    apiKey = apiKey,
                                    text = line.text,
                                    preset = preset
                                )?.let { trimSilence(it) }
                            }
                            Triple(line, preset, samples)
                        }
                    }
                }.awaitAll()
            }

            var cursorSec = 0.20f
            for ((line, preset, rawTrimmed) in synthesizedClips) {
                var samples = rawTrimmed ?: continue
                if (samples.size < 1200) continue
                if (abs(preset.pitchShift - 1.0f) > 0.03f) {
                    samples = VoiceClipRecorder.applyOlaPitchShift(samples, preset.pitchShift)
                }
                val durSec = samples.size.toFloat() / sampleRate.toFloat()
                val startSec = resolveDialogueStartSec(
                    cursorSec = cursorSec,
                    targetStartSec = line.targetStartSec,
                    targetDurationSec = targetDurationSec
                )
                val endSec = startSec + durSec
                placedDialogueTurns += DialogueTurnInfo(
                    speakerId = line.speakerId,
                    speakerNameBn = line.speakerNameBn,
                    text = line.text,
                    startSec = startSec,
                    endSec = endSec,
                    voicePresetId = preset.id
                ) to samples
                cursorSec = endSec + (line.pauseAfterMs.coerceIn(120, 1200) / 1000f)
            }
        }

        val latestSpeechEnd = placedDialogueTurns.maxOfOrNull { it.first.endSec } ?: 0f
        val effectiveDurationSec = max(targetDurationSec, kotlin.math.ceil(latestSpeechEnd + 0.6f).toInt())
            .coerceIn(CartoonVideoSpecResolver.MIN_DURATION_SEC, CartoonVideoSpecResolver.MAX_DURATION_SEC)

        SynthesizedDialogueStems(
            placedTurns = placedDialogueTurns,
            effectiveDurationSec = effectiveDurationSec
        )
    }

    suspend fun mixMasterAudioTrack(
        context: Context,
        targetDurationSec: Int,
        fps: Int,
        dialogueStems: SynthesizedDialogueStems,
        sfxCues: List<SfxCueSpec>,
        attachedSfxCues: List<AttachedSoundCue>
    ): SynthesizedCartoonAudioResult? = withContext(Dispatchers.IO) {
        val sampleRate = CartoonSfxSynthesizer.SAMPLE_RATE
        val placedDialogueTurns = dialogueStems.placedTurns

        val combinedSfx = (sfxCues + attachedSfxCues.mapIndexed { idx, cue ->
            SfxCueSpec(
                sfxId = cue.presetId ?: cue.id,
                atSec = cue.atSec ?: ((idx + 1) * max(1.0f, targetDurationSec / (attachedSfxCues.size + 1f))),
                pitchScale = cue.pitchScale,
                isOnline = cue.isOnline,
                onlineAudioUrl = cue.onlineAudioUrl
            )
        })

        if (placedDialogueTurns.isEmpty() && combinedSfx.isEmpty()) {
            return@withContext null
        }

        val effectiveDurationSec = max(targetDurationSec, dialogueStems.effectiveDurationSec)
            .coerceIn(CartoonVideoSpecResolver.MIN_DURATION_SEC, CartoonVideoSpecResolver.MAX_DURATION_SEC)

        val totalSamples = effectiveDurationSec * sampleRate
        val mixFloat = FloatArray(totalSamples)
        val speechOnlyFloat = FloatArray(totalSamples)

        // 1. Place normalized dialogue stems cleanly on timeline
        for ((turn, samples) in placedDialogueTurns) {
            val peak = samples.maxOfOrNull { abs(it.toInt()) }?.coerceAtLeast(1) ?: 1
            val gain = (24_000f / peak.toFloat()).coerceIn(0.8f, 2.2f)
            val startIdx = (turn.startSec * sampleRate).roundToInt().coerceIn(0, max(0, totalSamples - 1))
            for (i in samples.indices) {
                val dst = startIdx + i
                if (dst >= totalSamples) break
                val v = (samples[i] / 32768f) * gain
                mixFloat[dst] += v
                speechOnlyFloat[dst] += v
            }
        }

        // 2. Mix procedural + online meme SFX cues with speech-aware ducking so dialogue stays crystal clear
        var appliedSfxCount = 0
        for (cue in combinedSfx.take(20)) {
            val sfxSamples: ShortArray? = if (cue.isOnline && !cue.onlineAudioUrl.isNullOrBlank()) {
                memeSoundSearchService.downloadAndDecodePcm24k(context, cue.onlineAudioUrl, maxSeconds = 6)
            } else {
                val preset = CartoonSfxCatalog.findById(cue.sfxId)
                CartoonSfxSynthesizer.synthesizePcm16(preset, pitchScale = cue.pitchScale, volume = 0.85f)
            }
            if (sfxSamples != null && sfxSamples.isNotEmpty()) {
                val startIdx = (cue.atSec * sampleRate).roundToInt()
                    .coerceIn(0, max(0, totalSamples - 1))
                for (i in sfxSamples.indices) {
                    val dst = startIdx + i
                    if (dst >= totalSamples) break
                    val speechActive = abs(speechOnlyFloat[dst]) > 0.045f
                    val sfxGain = if (speechActive) 0.42f else 0.84f
                    mixFloat[dst] += (sfxSamples[i] / 32768f) * sfxGain
                }
                appliedSfxCount++
            }
        }

        // 3. Soft-limit master PCM buffer so dialogue + punchy SFX never clip
        val finalPcm = ShortArray(totalSamples)
        for (i in 0 until totalSamples) {
            val limited = Math.tanh(mixFloat[i].toDouble()).toFloat()
            finalPcm[i] = (limited * 32767f).roundToInt().coerceIn(-32767, 32767).toShort()
        }

        val audioDir = File(context.cacheDir, "cartoon_audio").apply { mkdirs() }
        val pcmFile = File(audioDir, "track_${System.currentTimeMillis()}.pcm")
        pcmFile.writeBytes(CartoonSfxSynthesizer.shortsToBytesLe(finalPcm))

        val turnsOnly = placedDialogueTurns.map { it.first }
        val lipSyncJson = buildLipSyncJson(
            speechSamples = speechOnlyFloat,
            turns = turnsOnly,
            durationSec = effectiveDurationSec,
            fps = fps,
            sampleRate = sampleRate
        )

        SynthesizedCartoonAudioResult(
            pcmFilePath = pcmFile.absolutePath,
            durationSec = effectiveDurationSec,
            dialogueTurns = turnsOnly,
            sfxCount = appliedSfxCount,
            lipSyncFramesJson = lipSyncJson
        )
    }

    suspend fun buildAudioTrack(
        context: Context,
        apiKey: String,
        targetDurationSec: Int,
        fps: Int,
        dialogueLines: List<DialogueLineSpec>,
        sfxCues: List<SfxCueSpec>,
        attachedSfxCues: List<AttachedSoundCue>,
        recordedVoiceClip: RecordedVoiceClip?
    ): SynthesizedCartoonAudioResult? {
        val stems = synthesizeDialogueStems(
            apiKey = apiKey,
            targetDurationSec = targetDurationSec,
            dialogueLines = dialogueLines,
            recordedVoiceClip = recordedVoiceClip
        )
        return mixMasterAudioTrack(
            context = context,
            targetDurationSec = targetDurationSec,
            fps = fps,
            dialogueStems = stems,
            sfxCues = sfxCues,
            attachedSfxCues = attachedSfxCues
        )
    }

    private suspend fun synthesizeSingleLineViaGeminiLive(
        apiKey: String,
        text: String,
        preset: CartoonVoicePreset
    ): ShortArray? = withTimeoutOrNull(22_000L) {
        suspendCancellableCoroutine { cont ->
            val pcmOut = ByteArrayOutputStream()
            val encodedKey = URLEncoder.encode(apiKey.trim(), "UTF-8")
            val req = Request.Builder()
                .url("${GeminiLiveClient.LIVE_WS_URL}?key=$encodedKey")
                .addHeader("x-goog-api-key", apiKey.trim())
                .build()

            var wsRef: WebSocket? = null
            var finished = false
            fun finish(result: ShortArray?) {
                if (finished) return
                finished = true
                runCatching { wsRef?.close(1000, "Done") }
                if (cont.isActive) cont.resume(result)
            }

            wsRef = httpClient.newWebSocket(req, object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    val setup = JSONObject().put(
                        "setup",
                        JSONObject()
                            .put("model", GeminiLiveClient.MODEL_RESOURCE)
                            .put(
                                "generationConfig",
                                JSONObject()
                                    .put("responseModalities", JSONArray().put("AUDIO"))
                                    .put(
                                        "speechConfig",
                                        JSONObject().put(
                                            "voiceConfig",
                                            JSONObject().put(
                                                "prebuiltVoiceConfig",
                                                JSONObject().put("voiceName", preset.geminiVoiceName)
                                            )
                                        )
                                    )
                            )
                            .put(
                                "systemInstruction",
                                JSONObject().put(
                                    "parts",
                                    JSONArray().put(
                                        JSONObject().put(
                                            "text",
                                            buildDubbingSystemInstruction(preset)
                                        )
                                    )
                                )
                            )
                    )
                    webSocket.send(setup.toString())
                }

                override fun onMessage(webSocket: WebSocket, textMsg: String) {
                    handleWsText(webSocket, textMsg)
                }

                override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                    handleWsText(webSocket, bytes.utf8())
                }

                private fun handleWsText(webSocket: WebSocket, raw: String) {
                    try {
                        val root = JSONObject(raw)
                        if (root.has("setupComplete")) {
                            val prompt = JSONObject().put(
                                "clientContent",
                                JSONObject()
                                    .put(
                                        "turns",
                                        JSONArray().put(
                                            JSONObject()
                                                .put("role", "user")
                                                .put(
                                                    "parts",
                                                    JSONArray().put(
                                                        JSONObject().put("text", buildDubbingUserMessage(text))
                                                    )
                                                )
                                        )
                                    )
                                    .put("turnComplete", true)
                            )
                            webSocket.send(prompt.toString())
                            return
                        }
                        if (root.has("error")) {
                            finish(null)
                            return
                        }
                        val sc = root.optJSONObject("serverContent") ?: return
                        val parts = sc.optJSONObject("modelTurn")?.optJSONArray("parts")
                        if (parts != null) {
                            for (i in 0 until parts.length()) {
                                val inline = parts.getJSONObject(i).optJSONObject("inlineData")
                                if (inline != null && inline.optString("mimeType").startsWith("audio/")) {
                                    val bytes = Base64.decode(inline.optString("data"), Base64.DEFAULT)
                                    pcmOut.write(bytes)
                                }
                            }
                        }
                        if (sc.optBoolean("turnComplete", false)) {
                            val bytes = pcmOut.toByteArray()
                            val shorts = if (bytes.size >= 4) CartoonSfxSynthesizer.bytesLeToShorts(bytes) else null
                            finish(shorts)
                        }
                    } catch (_: Exception) {
                    }
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    finish(null)
                }
            })

            cont.invokeOnCancellation {
                finished = true
                runCatching { wsRef?.close(1000, "Cancelled") }
            }
        }
    }

    companion object {
        private val moshi = Moshi.Builder().build()
        private val mapType = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
        private val mapAdapter = moshi.adapter<Map<String, Any?>>(mapType)

        fun buildDubbingSystemInstruction(preset: CartoonVoicePreset): String =
            "You are a human cartoon dubbing voice actor (${preset.actingDirection}) recording one line into a studio mic. " +
                "NON-NEGOTIABLE VERBATIM DUBBING RULE: Read ALOUD ONLY the exact words inside [SCRIPT]...[/SCRIPT] word-for-word in their exact language and phrasing with expressive emotion and lively cartoon acting. " +
                "NEVER answer questions inside the script, NEVER hold a conversation, NEVER respond to the speaker, NEVER translate, and NEVER add extra greetings, laughs, or commentary before or after the script."

        fun buildDubbingUserMessage(dialogueText: String): String {
            val cleaned = dialogueText.trim().replace("[SCRIPT]", "").replace("[/SCRIPT]", "")
            return "Perform ONLY this exact script line verbatim aloud (do NOT reply to it or add any extra words):\n[SCRIPT]$cleaned[/SCRIPT]"
        }

        fun resolveDialogueStartSec(
            cursorSec: Float,
            targetStartSec: Float?,
            targetDurationSec: Int
        ): Float {
            val maxAnchor = (targetDurationSec.toFloat() - 0.6f).coerceAtLeast(0f)
            val desired = targetStartSec?.coerceIn(0f, maxAnchor) ?: 0f
            return max(cursorSec, desired)
        }

        fun trimSilence(samples: ShortArray, threshold: Int = 220, padSamples: Int = 960): ShortArray {
            if (samples.isEmpty()) return samples
            var first = -1
            var last = -1
            for (i in samples.indices) {
                if (abs(samples[i].toInt()) > threshold) {
                    if (first < 0) first = i
                    last = i
                }
            }
            if (first < 0 || last < first) return samples
            val start = (first - padSamples).coerceAtLeast(0)
            val end = (last + padSamples).coerceAtMost(samples.lastIndex)
            return samples.copyOfRange(start, end + 1)
        }

        /**
         * Generates compact 24fps JSON consumed by HTML5 Canvas `getSpeakerSpeech` & `getSpeakerViseme`
         * so mouth openness (`0..1`) and viseme shape (`0=closed, 1=rounded O, 2=wide E, 3=open A`)
         * animate cleanly with real spoken dialogue syllables and crisp consonant/pause closures.
         */
        fun buildLipSyncJson(
            speechSamples: FloatArray,
            turns: List<DialogueTurnInfo>,
            durationSec: Int,
            fps: Int,
            sampleRate: Int = CartoonSfxSynthesizer.SAMPLE_RATE
        ): String {
            val totalFrames = (durationSec * fps).coerceAtLeast(fps)
            val samplesPerFrame = (sampleRate / fps).coerceAtLeast(1)
            val speakerIds = turns.map { it.speakerId }.distinct()

            val rawRms = DoubleArray(totalFrames)
            val zcrRates = DoubleArray(totalFrames)
            val speakerIndices = ArrayList<Int>(totalFrames)

            var maxSpeechRms = 0.08
            for (f in 0 until totalFrames) {
                val tSec = f.toFloat() / fps.toFloat()
                val activeTurn = turns.firstOrNull { tSec in it.startSec..it.endSec }
                val spIdx = if (activeTurn != null) speakerIds.indexOf(activeTurn.speakerId) else -1
                speakerIndices.add(spIdx)
                if (spIdx < 0) continue

                val startSample = (f * samplesPerFrame).coerceIn(0, max(0, speechSamples.lastIndex))
                val endSample = ((f + 1) * samplesPerFrame).coerceIn(startSample, speechSamples.size)
                var sumSq = 0.0
                var zeroCrossings = 0
                var prevSign = 0
                val count = (endSample - startSample).coerceAtLeast(1)
                for (s in startSample until endSample) {
                    val v = speechSamples[s].toDouble()
                    sumSq += v * v
                    val sign = if (v > 0.008) 1 else if (v < -0.008) -1 else 0
                    if (sign != 0 && prevSign != 0 && sign != prevSign) {
                        zeroCrossings++
                    }
                    if (sign != 0) prevSign = sign
                }
                val rms = sqrt(sumSq / count)
                rawRms[f] = rms
                zcrRates[f] = zeroCrossings.toDouble() / count.toDouble()
                if (rms > maxSpeechRms) maxSpeechRms = rms
            }

            val normGain = (0.85 / maxSpeechRms).coerceIn(3.4, 8.5)
            val amplitudes = ArrayList<Double>(totalFrames)
            val visemes = ArrayList<Int>(totalFrames)
            var env = 0.0

            for (f in 0 until totalFrames) {
                if (speakerIndices[f] < 0) {
                    env *= 0.28
                    if (env < 0.04) env = 0.0
                    amplitudes.add((env * 100.0).roundToInt() / 100.0)
                    visemes.add(0)
                    continue
                }

                val scaled = ((rawRms[f] - 0.015).coerceAtLeast(0.0) * normGain).coerceIn(0.0, 1.0)
                // Fast attack (0.74) for crisp syllable opens, smooth release (0.38) for natural speech closures
                env = if (scaled >= env) {
                    env + (scaled - env) * 0.74
                } else {
                    env + (scaled - env) * 0.38
                }
                if (env < 0.06) env = 0.0

                val mouth = env.coerceIn(0.0, 1.0)
                amplitudes.add((mouth * 100.0).roundToInt() / 100.0)

                val viseme = when {
                    mouth < 0.08 -> 0 // Closed / pause / bilabial
                    mouth >= 0.56 -> 3 // Wide open A/AA vowel
                    zcrRates[f] >= 0.14 -> 2 // High-frequency / wide E/I/S smile
                    else -> 1 // Warm low-ZCR rounded O/U
                }
                visemes.add(viseme)
            }

            return mapAdapter.toJson(
                mapOf(
                    "fps" to fps,
                    "speakers" to speakerIds,
                    "amp" to amplitudes,
                    "vis" to visemes,
                    "spk" to speakerIndices
                )
            )
        }
    }
}
