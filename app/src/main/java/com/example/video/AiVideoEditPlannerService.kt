package com.example.video

import com.example.data.GeminiModelResolver
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

sealed class VideoEditPlanOutcome {
    data class Success(val plan: VideoEditPlan) : VideoEditPlanOutcome()
    data class Failure(val messageBn: String) : VideoEditPlanOutcome()
}

/**
 * Translates natural Bengali/English chat instructions into a deterministic, validated VideoEditPlan
 * executed locally via Media3 Transformer + GL Effects + Audio Mixing.
 */
class AiVideoEditPlannerService(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()
) {
    suspend fun planVideoEdit(
        apiKey: String,
        prompt: String,
        videoDurationMs: Long,
        videoWidth: Int,
        videoHeight: Int,
        attachedSfxCues: List<AttachedSoundCue>,
        hasRecordedVoice: Boolean
    ): VideoEditPlanOutcome = withContext(Dispatchers.IO) {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isEmpty()) {
            return@withContext VideoEditPlanOutcome.Failure("Gemini API কী পাওয়া যায়নি।")
        }
        val cleanPrompt = prompt.trim().ifBlank {
            if (hasRecordedVoice || attachedSfxCues.isNotEmpty()) {
                "ভিডিওতে আমার ভয়েস ও সাউন্ড ইফেক্ট বসিয়ে দাও"
            } else {
                "ভিডিওটি স্মার্টভাবে 9:16 ও উজ্জ্বল করে দাও"
            }
        }

        val reqJson = buildPlanRequestJson(
            prompt = cleanPrompt,
            videoDurationMs = videoDurationMs,
            videoWidth = videoWidth,
            videoHeight = videoHeight,
            attachedSfxCues = attachedSfxCues,
            hasRecordedVoice = hasRecordedVoice
        )

        var lastFailure: VideoEditPlanOutcome.Failure? = null
        val tried = mutableSetOf<String>()
        val candidates = GeminiModelResolver.fastVideoCandidateModels().toMutableList()
        var discovered = false

        while (candidates.isNotEmpty()) {
            val model = candidates.removeAt(0)
            if (!tried.add(model)) continue

            val req = Request.Builder()
                .url(GeminiModelResolver.endpointFor(model))
                .header("x-goog-api-key", trimmedKey)
                .post(reqJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            try {
                httpClient.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (resp.isSuccessful) {
                        val parsed = parseEditPlanResponse(raw, videoDurationMs)
                        if (parsed != null) {
                            GeminiModelResolver.markWorking(model)
                            return@withContext VideoEditPlanOutcome.Success(parsed)
                        } else {
                            lastFailure = VideoEditPlanOutcome.Failure(
                                "ভিডিও এডিট নির্দেশনাটি বোঝা যায়নি। একটু পরিষ্কারভাবে লিখে আবার চেষ্টা করুন।"
                            )
                        }
                    } else {
                        if (resp.code == 404 && !discovered) {
                            discovered = true
                            GeminiModelResolver.discoverActiveFlashModel(httpClient, trimmedKey)?.let { found ->
                                if (found !in tried) candidates.add(0, found)
                            }
                        }
                        val failure = VideoEditPlanOutcome.Failure(ShortsVideoAnalyzer.mapHttpErrorToBn(resp.code, raw))
                        lastFailure = failure
                        if (resp.code == 401 || resp.code == 403) {
                            return@withContext failure
                        }
                    }
                }
            } catch (_: UnknownHostException) {
                return@withContext VideoEditPlanOutcome.Failure("ইন্টারনেট সংযোগ নেই।")
            } catch (_: SocketTimeoutException) {
                lastFailure = VideoEditPlanOutcome.Failure("সময় বেশি লাগছে, আবার চেষ্টা করুন।")
            } catch (e: IOException) {
                lastFailure = VideoEditPlanOutcome.Failure(e.message ?: "নেটওয়ার্ক সমস্যা হয়েছে।")
            }
        }

        lastFailure ?: VideoEditPlanOutcome.Failure("এডিট প্ল্যান তৈরি করা যায়নি।")
    }

    companion object {
        private val moshi = Moshi.Builder().build()
        private val mapType = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
        private val mapAdapter = moshi.adapter<Map<String, Any?>>(mapType)

        fun buildPlanRequestJson(
            prompt: String,
            videoDurationMs: Long,
            videoWidth: Int,
            videoHeight: Int,
            attachedSfxCues: List<AttachedSoundCue>,
            hasRecordedVoice: Boolean
        ): String {
            val durSec = (videoDurationMs / 1000.0).coerceAtLeast(1.0)
            val sfxNames = attachedSfxCues.joinToString(", ") { it.nameBn }.ifBlank { "none" }
            val sysPrompt = """
                You are an expert mobile Video Editor AI planner for Ayesha Studio.
                Convert the creator's Bengali/English editing request into exact structured edits for our on-device Media3 Transformer engine.

                SOURCE VIDEO METADATA:
                - Duration: ${videoDurationMs}ms (${"%.1f".format(java.util.Locale.US, durSec)} seconds)
                - Dimensions: ${videoWidth}x${videoHeight}
                - User Pre-attached SFX: $sfxNames
                - User Pre-recorded Voiceover attached: $hasRecordedVoice

                AVAILABLE CONTROLS:
                - `trimStartMs` (>=0) and `trimEndMs` (-1 means end of video, or explicit ms <= $videoDurationMs).
                  Example: "প্রথম ২ সেকেন্ড কাটো" -> trimStartMs=2000, trimEndMs=-1.
                  Example: "৫ থেকে ১২ সেকেন্ড রাখো" -> trimStartMs=5000, trimEndMs=12000.
                - `speedMultiplier` (0.5 to 4.0; default 1.0). Slow-mo=0.6, fast=1.5 or 2.0.
                - `targetAspectLabel`: "original", "9:16", "16:9", "1:1", "4:5", or "4:3".
                - `colorFilter`: one of `none`, `warm`, `cool`, `contrast`, `bw`, `bright`.
                - `brightnessDelta` (-0.5 to 0.5, default 0.0), `contrastDelta` (-0.5 to 0.5, default 0.0).
                - `muteOriginalAudio` (boolean) & `originalAudioVolume` (0.0 to 1.0).
                  If `hasRecordedVoice` is true and original audio wasn't requested to mute, lower `originalAudioVolume` to ~0.35 so the voiceover shines clearly!
                - `textOverlays`: array of timed Bengali/English text banners (`text`, `startMs`, `endMs`, `position`: `top`/`center`/`bottom`, `bgHex` like `#D90F172A`, `textHex` like `#FFFFFF`).
                - `sfxCues`: ONLY if the user asks for sound effects/meme sounds/comedy hits in their prompt, choose fitting built-in IDs from [${CartoonSfxCatalog.validIdsCsv()}] with timestamps `atSec`.

                USER REQUEST:
                "$prompt"
            """.trimIndent()

            val schema = mapOf(
                "type" to "OBJECT",
                "properties" to mapOf(
                    "titleBn" to mapOf("type" to "STRING"),
                    "summaryBn" to mapOf("type" to "STRING"),
                    "trimStartMs" to mapOf("type" to "INTEGER"),
                    "trimEndMs" to mapOf("type" to "INTEGER"),
                    "speedMultiplier" to mapOf("type" to "NUMBER"),
                    "targetAspectLabel" to mapOf("type" to "STRING"),
                    "colorFilter" to mapOf("type" to "STRING"),
                    "brightnessDelta" to mapOf("type" to "NUMBER"),
                    "contrastDelta" to mapOf("type" to "NUMBER"),
                    "muteOriginalAudio" to mapOf("type" to "BOOLEAN"),
                    "originalAudioVolume" to mapOf("type" to "NUMBER"),
                    "textOverlays" to mapOf(
                        "type" to "ARRAY",
                        "items" to mapOf(
                            "type" to "OBJECT",
                            "properties" to mapOf(
                                "text" to mapOf("type" to "STRING"),
                                "startMs" to mapOf("type" to "INTEGER"),
                                "endMs" to mapOf("type" to "INTEGER"),
                                "position" to mapOf("type" to "STRING"),
                                "bgHex" to mapOf("type" to "STRING"),
                                "textHex" to mapOf("type" to "STRING")
                            ),
                            "required" to listOf("text", "startMs", "endMs", "position")
                        )
                    ),
                    "sfxCues" to mapOf(
                        "type" to "ARRAY",
                        "items" to mapOf(
                            "type" to "OBJECT",
                            "properties" to mapOf(
                                "sfxId" to mapOf("type" to "STRING"),
                                "atSec" to mapOf("type" to "NUMBER"),
                                "pitchScale" to mapOf("type" to "NUMBER")
                            ),
                            "required" to listOf("sfxId", "atSec")
                        )
                    )
                ),
                "required" to listOf("titleBn", "summaryBn")
            )

            val root = mapOf(
                "contents" to listOf(
                    mapOf(
                        "role" to "user",
                        "parts" to listOf(mapOf("text" to sysPrompt))
                    )
                ),
                "generationConfig" to mapOf(
                    "temperature" to 0.25,
                    "maxOutputTokens" to 2048,
                    "responseMimeType" to "application/json",
                    "responseSchema" to schema
                )
            )
            return mapAdapter.toJson(root)
        }

        fun parseEditPlanResponse(rawResponse: String, videoDurationMs: Long): VideoEditPlan? {
            return try {
                val root = mapAdapter.fromJson(rawResponse) ?: return null
                val candidates = root["candidates"] as? List<*> ?: return null
                val first = candidates.firstOrNull() as? Map<*, *> ?: return null
                val content = first["content"] as? Map<*, *> ?: return null
                val parts = content["parts"] as? List<*> ?: return null
                val text = parts.filter { (it as? Map<*, *>)?.get("thought") != true }
                    .ifEmpty { parts }
                    .mapNotNull { (it as? Map<*, *>)?.get("text") as? String }
                    .joinToString("")
                    .trim()
                if (text.isEmpty()) return null

                val start = text.indexOf('{')
                val end = text.lastIndexOf('}')
                val jsonBody = if (start >= 0 && end > start) text.substring(start, end + 1) else text
                val payload = mapAdapter.fromJson(jsonBody) ?: return null

                val maxDur = if (videoDurationMs > 0L) videoDurationMs else 600_000L
                val rawStart = ((payload["trimStartMs"] as? Number)?.toLong() ?: 0L).coerceIn(0L, maxDur)
                val rawEnd = (payload["trimEndMs"] as? Number)?.toLong() ?: -1L
                val validEnd = if (rawEnd > rawStart + 250L) rawEnd.coerceAtMost(maxDur) else -1L

                val speed = ((payload["speedMultiplier"] as? Number)?.toFloat() ?: 1.0f).coerceIn(0.5f, 4.0f)
                val aspectParsed = VideoEditorIntentRouter.parseAspectRatioLabel(payload["targetAspectLabel"] as? String)
                val filter = VideoColorFilter.fromId(payload["colorFilter"] as? String)
                val brightness = ((payload["brightnessDelta"] as? Number)?.toFloat() ?: 0f).coerceIn(-0.5f, 0.5f)
                val contrast = ((payload["contrastDelta"] as? Number)?.toFloat() ?: 0f).coerceIn(-0.5f, 0.5f)
                val mute = (payload["muteOriginalAudio"] as? Boolean) ?: false
                val origVol = ((payload["originalAudioVolume"] as? Number)?.toFloat() ?: 1.0f).coerceIn(0f, 1f)

                val overlays = (payload["textOverlays"] as? List<*>).orEmpty().mapNotNull { item ->
                    val m = item as? Map<*, *> ?: return@mapNotNull null
                    val overlayText = (m["text"] as? String)?.trim().orEmpty()
                    if (overlayText.isBlank()) return@mapNotNull null
                    val sMs = ((m["startMs"] as? Number)?.toLong() ?: 0L).coerceAtLeast(0L)
                    val eMs = ((m["endMs"] as? Number)?.toLong() ?: (sMs + 3500L)).coerceAtLeast(sMs + 400L)
                    VideoTextOverlaySpec(
                        text = overlayText,
                        startMs = sMs,
                        endMs = eMs,
                        position = VideoOverlayPosition.fromId(m["position"] as? String),
                        bgHex = (m["bgHex"] as? String)?.takeIf { it.startsWith("#") } ?: "#D90F172A",
                        textHex = (m["textHex"] as? String)?.takeIf { it.startsWith("#") } ?: "#FFFFFF"
                    )
                }

                val sfx = (payload["sfxCues"] as? List<*>).orEmpty().mapNotNull { item ->
                    val m = item as? Map<*, *> ?: return@mapNotNull null
                    val sfxId = (m["sfxId"] as? String)?.trim().orEmpty()
                    val atSec = (m["atSec"] as? Number)?.toFloat() ?: return@mapNotNull null
                    if (sfxId.isBlank()) return@mapNotNull null
                    SfxCueSpec(
                        sfxId = sfxId,
                        atSec = atSec.coerceAtLeast(0f),
                        pitchScale = ((m["pitchScale"] as? Number)?.toFloat() ?: 1.0f).coerceIn(0.7f, 1.5f)
                    )
                }

                VideoEditPlan(
                    titleBn = (payload["titleBn"] as? String)?.trim().orEmpty().ifBlank { "এডিটেড ভিডিও" },
                    summaryBn = (payload["summaryBn"] as? String)?.trim().orEmpty().ifBlank { "ভিডিও এডিট সম্পন্ন" },
                    trimStartMs = rawStart,
                    trimEndMs = validEnd,
                    speedMultiplier = speed,
                    targetAspectLabel = aspectParsed?.first,
                    targetAspectRatio = aspectParsed?.second,
                    colorFilter = filter,
                    brightnessDelta = brightness,
                    contrastDelta = contrast,
                    muteOriginalAudio = mute,
                    originalAudioVolume = origVol,
                    textOverlays = overlays,
                    sfxCues = sfx
                )
            } catch (_: Exception) {
                null
            }
        }
    }
}
