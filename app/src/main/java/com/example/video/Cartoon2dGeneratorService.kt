package com.example.video

import android.content.Context
import com.example.data.GeminiModelResolver
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.UUID
import java.util.concurrent.TimeUnit

sealed class Cartoon2dOutcome {
    data class Success(val artifact: Cartoon2dArtifact, val coachReplyBn: String) : Cartoon2dOutcome()
    data class Failure(val messageBn: String) : Cartoon2dOutcome()
}

/**
 * Generates Claude-Artifact-style deterministic HTML5 Canvas 2D cartoon & motion graphics code
 * for ANY user prompt, honoring exact aspect ratio, duration (5s–180s), multi-character speaking
 * Gemini Live dialogue, offline/online meme SFX mixing, and 24fps real-audio lip-sync.
 */
class Cartoon2dGeneratorService(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build(),
    private val voiceSynthesizer: CartoonVoiceSynthesizer = CartoonVoiceSynthesizer()
) {
    suspend fun generateCartoon(
        apiKey: String,
        prompt: String,
        aspectSpec: CartoonAspectSpec,
        durationSec: Int,
        outputLanguage: ShortsOutputLanguage,
        previousArtifact: Cartoon2dArtifact? = null,
        context: Context? = null,
        enableVoiceAndSfx: Boolean = false,
        attachedSfxCues: List<AttachedSoundCue> = emptyList(),
        recordedVoiceClip: RecordedVoiceClip? = null,
        onProgress: (String) -> Unit = {}
    ): Cartoon2dOutcome = withContext(Dispatchers.IO) {
        val trimmedKey = apiKey.trim()
        val trimmedPrompt = prompt.trim()
        if (trimmedKey.isEmpty()) {
            return@withContext Cartoon2dOutcome.Failure(
                "Gemini API কী পাওয়া যায়নি। সেটিংস থেকে আপনার API কী যাচাই করুন।"
            )
        }
        if (trimmedPrompt.isEmpty()) {
            return@withContext Cartoon2dOutcome.Failure("২ডি ভিডিও বানাতে অনুগ্রহ করে দৃশ্যের বিবরণ লিখুন।")
        }

        val includeVoicePlan = CartoonVideoSpecResolver.shouldGenerateVoiceAudio(
            prompt = trimmedPrompt,
            uiToggleEnabled = enableVoiceAndSfx,
            hasMicClip = recordedVoiceClip != null,
            hasSfx = attachedSfxCues.isNotEmpty()
        )

        val requestJson = buildGenerateRequestJson(
            prompt = trimmedPrompt,
            aspectSpec = aspectSpec,
            durationSec = durationSec,
            outputLanguage = outputLanguage,
            previousArtifact = previousArtifact,
            enableVoiceAndSfx = includeVoicePlan,
            attachedSfxCues = attachedSfxCues,
            recordedVoiceLabel = recordedVoiceClip?.labelBn
        )

        var lastFailure: Cartoon2dOutcome.Failure? = null
        val triedModels = mutableSetOf<String>()
        val initialCandidates = GeminiModelResolver.candidateModels().toMutableList()
        var discoveredExtra = false

        while (initialCandidates.isNotEmpty()) {
            val model = initialCandidates.removeAt(0)
            if (!triedModels.add(model)) continue

            val req = Request.Builder()
                .url(GeminiModelResolver.endpointFor(model))
                .header("x-goog-api-key", trimmedKey)
                .post(requestJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            try {
                httpClient.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (resp.isSuccessful) {
                        val parsed = parseCartoonResponse(raw)
                        if (parsed != null) {
                            val sanitizedJs = normalizeAndValidateJs(parsed.jsCode)
                            if (sanitizedJs != null) {
                                GeminiModelResolver.markWorking(model)

                                var finalDurationSec = durationSec
                                var lipSyncJson = "{}"
                                var audioMeta: CartoonAudioMeta? = null

                                if (context != null && (includeVoicePlan || parsed.dialogueLines.isNotEmpty() || parsed.sfxCues.isNotEmpty())) {
                                    onProgress("চরিত্রের কণ্ঠ ও মজার সাউন্ড ইফেক্ট মিক্স হচ্ছে...")
                                    val synth = voiceSynthesizer.buildAudioTrack(
                                        context = context,
                                        apiKey = trimmedKey,
                                        targetDurationSec = durationSec,
                                        fps = DEFAULT_FPS,
                                        dialogueLines = parsed.dialogueLines,
                                        sfxCues = parsed.sfxCues,
                                        attachedSfxCues = attachedSfxCues,
                                        recordedVoiceClip = recordedVoiceClip
                                    )
                                    if (synth != null) {
                                        finalDurationSec = synth.durationSec
                                        lipSyncJson = synth.lipSyncFramesJson
                                        audioMeta = CartoonAudioMeta(
                                            pcmFilePath = synth.pcmFilePath,
                                            sampleRateHz = CartoonSfxSynthesizer.SAMPLE_RATE,
                                            dialogueTurns = synth.dialogueTurns,
                                            sfxCount = synth.sfxCount
                                        )
                                    }
                                }

                                val htmlDoc = buildStandaloneHtml(
                                    aspectSpec = aspectSpec,
                                    durationSec = finalDurationSec,
                                    jsCode = sanitizedJs,
                                    lipSyncFramesJson = lipSyncJson
                                )
                                val artifact = Cartoon2dArtifact(
                                    id = "cartoon_${UUID.randomUUID()}",
                                    titleBn = parsed.titleBn,
                                    prompt = trimmedPrompt,
                                    sceneSummaryBn = parsed.sceneSummaryBn,
                                    aspectSpec = aspectSpec,
                                    durationSec = finalDurationSec,
                                    fps = DEFAULT_FPS,
                                    htmlDocument = htmlDoc,
                                    jsBody = sanitizedJs,
                                    audioMeta = audioMeta
                                )
                                val replyBn = buildString {
                                    append("«${parsed.titleBn}» তৈরি হয়েছে (${aspectSpec.label} • ${finalDurationSec}সে")
                                    if (audioMeta != null) {
                                        val voiceLabel = if (audioMeta.dialogueTurns.isNotEmpty()) "${audioMeta.dialogueTurns.size}টি সংলাপ" else "অডিও"
                                        val sfxLabel = if (audioMeta.sfxCount > 0) " + ${audioMeta.sfxCount}টি SFX" else ""
                                        append(" • $voiceLabel$sfxLabel")
                                    }
                                    append(")!")
                                    if (parsed.sceneSummaryBn.isNotBlank()) {
                                        append("\n\n${parsed.sceneSummaryBn}")
                                    }
                                    append("\n\nনিচে সরাসরি সাউন্ডসহ প্লে করে দেখুন, ভালো লাগলে MP4 হিসেবে গ্যালারিতে সেভ করুন—অথবা কোনো কিছু বদলাতে চাইলে আমাকে বলুন!")
                                }
                                return@withContext Cartoon2dOutcome.Success(artifact, replyBn)
                            } else {
                                lastFailure = Cartoon2dOutcome.Failure(
                                    "অ্যানিমেশন কোডটি যাচাই পরীক্ষায় উত্তীর্ণ হয়নি। অনুগ্রহ করে আবার চেষ্টা করুন।"
                                )
                            }
                        } else {
                            lastFailure = Cartoon2dOutcome.Failure(
                                "২ডি অ্যানিমেশন তৈরি করা যায়নি। আরেকটু পরিষ্কার করে লিখে আবার চেষ্টা করুন।"
                            )
                        }
                    } else {
                        if (resp.code == 404 && !discoveredExtra) {
                            discoveredExtra = true
                            GeminiModelResolver.discoverActiveFlashModel(httpClient, trimmedKey)?.let { found ->
                                if (found !in triedModels) initialCandidates.add(0, found)
                            }
                        }
                        val mapped = ShortsVideoAnalyzer.mapHttpErrorToBn(resp.code, raw)
                        val failure = Cartoon2dOutcome.Failure(mapped)
                        lastFailure = failure
                        if (resp.code == 401 || resp.code == 403) {
                            return@withContext failure
                        }
                    }
                }
            } catch (_: UnknownHostException) {
                return@withContext Cartoon2dOutcome.Failure(
                    "ইন্টারনেট সংযোগ নেই। Wi-Fi বা মোবাইল ডেটা চালু করে আবার চেষ্টা করুন।"
                )
            } catch (_: SocketTimeoutException) {
                lastFailure = Cartoon2dOutcome.Failure(
                    "২ডি দৃশ্য তৈরি করতে একটু বেশি সময় লাগছে। আবার চেষ্টা করুন।"
                )
            } catch (e: IOException) {
                lastFailure = Cartoon2dOutcome.Failure(
                    e.message?.takeIf { it.isNotBlank() } ?: "নেটওয়ার্ক সমস্যা হয়েছে।"
                )
            }
        }

        lastFailure ?: Cartoon2dOutcome.Failure("২ডি ভিডিও তৈরি করা যায়নি। একটু পরে আবার চেষ্টা করুন।")
    }

    data class ParsedCartoonJson(
        val titleBn: String,
        val sceneSummaryBn: String,
        val jsCode: String,
        val dialogueLines: List<DialogueLineSpec> = emptyList(),
        val sfxCues: List<SfxCueSpec> = emptyList()
    )

    companion object {
        const val DEFAULT_FPS = 24

        private val moshi = Moshi.Builder().build()
        private val mapType = Types.newParameterizedType(
            Map::class.java,
            String::class.java,
            Any::class.java
        )
        private val mapAdapter = moshi.adapter<Map<String, Any?>>(mapType)

        private val forbiddenTokens = listOf(
            "<script", "</script", "fetch(", "xmlhttprequest", "websocket",
            "http://", "https://", "document.cookie", "window.open",
            "localstorage", "sessionstorage", "indexeddb", "import(",
            "eval(", "new function", "navigator.sendbeacon"
        )

        fun buildGenerateRequestJson(
            prompt: String,
            aspectSpec: CartoonAspectSpec,
            durationSec: Int,
            outputLanguage: ShortsOutputLanguage,
            previousArtifact: Cartoon2dArtifact? = null,
            enableVoiceAndSfx: Boolean = false,
            attachedSfxCues: List<AttachedSoundCue> = emptyList(),
            recordedVoiceLabel: String? = null
        ): String {
            val orientationGuide = when {
                aspectSpec.widthPx > aspectSpec.heightPx ->
                    "WIDE LANDSCAPE (${aspectSpec.label}, ${aspectSpec.widthPx}x${aspectSpec.heightPx}): Use wide panoramic staging, parallax left-to-right motion, horizon scenery, and spacious side-by-side character placement."
                aspectSpec.widthPx == aspectSpec.heightPx ->
                    "SQUARE (${aspectSpec.label}, ${aspectSpec.widthPx}x${aspectSpec.heightPx}): Use centered balanced framing with full edge-to-edge background art."
                else ->
                    "VERTICAL PORTRAIT (${aspectSpec.label}, ${aspectSpec.widthPx}x${aspectSpec.heightPx}): Compose tall vertical framing suited for Shorts/Reels, keeping main action in the center 65% and crisp kinetic title/captions near upper/lower safe zones."
            }

            val iterationBlock = if (previousArtifact != null) {
                val snippet = previousArtifact.jsBody.take(4500)
                """
                
                PREVIOUS ANIMATION CONTEXT (the user may be refining, changing style/colors/ratio/speed/voices, or adding Part 2):
                - Previous Title: ${previousArtifact.titleBn}
                - Previous Scene Summary: ${previousArtifact.sceneSummaryBn}
                - Previous JS snippet:
                $snippet
                """.trimIndent()
            } else {
                ""
            }

            val audioInstruction = if (enableVoiceAndSfx) {
                val customSfxNames = attachedSfxCues.joinToString(", ") { it.nameBn }.ifBlank { "none" }
                val micNote = if (!recordedVoiceLabel.isNullOrBlank()) {
                    "Creator recorded their own mic voice ($recordedVoiceLabel) synced to speakerId 'char1'; draw character 'char1' visibly talking!"
                } else {
                    "Generate 2-5 short, lively dialogue lines in `dialogueLines` matching character speakerIds in `jsCode` (e.g. 'char1', 'char2'). Choose fitting voices from: ${CartoonVoiceCatalog.validIdsPromptHint()}."
                }
                """
                
                SPEAKING CHARACTERS, LIP-SYNC & COMEDY SFX CONTRACT:
                - $micNote
                - In `jsCode`, animate character mouths cleanly using `var mouthOpen = getSpeakerSpeech('char1', t);` (returns 0.0..1.0 driven by REAL synthesized/recorded audio!) and draw talking mouth with `drawCartoonMouth(ctx, mouthX, mouthY, mouthSize, mouthOpen)`.
                - Also populate `sfxCues` (2-6 comic/action timing beats inside 0..$durationSec sec) using ONLY these built-in SFX IDs: ${CartoonSfxCatalog.validIdsCsv()}.
                - User's pre-attached SFX: $customSfxNames.
                """.trimIndent()
            } else {
                """
                - Leave `dialogueLines` empty (`[]`) and optionally add 1-2 light `sfxCues` only if action/slapstick clearly benefits from sound (valid IDs: ${CartoonSfxCatalog.validIdsCsv()}), otherwise `[]`.
                """.trimIndent()
            }

            val systemPrompt = """
                You are an elite 2D vector cartoonist, motion-graphics director, and HTML5 Canvas creative coder.
                Your job is to write custom, expressive, colorful, hand-crafted HTML5 `<canvas>` 2D JavaScript animation code for ANY user request—stories, cartoon characters, comedy, Islamic/educational explainers, nature, sci-fi, typography kinetic reels, or custom scenes—matching the EXACT requested canvas aspect ratio and duration.

                TARGET VIDEO SPEC (STRICT):
                - Canvas Dimensions: W = ${aspectSpec.widthPx}, H = ${aspectSpec.heightPx}
                - Aspect Ratio: ${aspectSpec.label}
                - Framing Guide: $orientationGuide
                - Total Duration: $durationSec seconds (t runs from 0.0 to $durationSec.0)
                - On-screen Text Language Guidance: ${outputLanguage.promptInstruction}

                CODING CONTRACT FOR `jsCode`:
                1. Define `function renderFrame(ctx, W, H, t, duration) { ... }` (and any pure helper functions you want before or after it).
                2. `renderFrame` MUST be 100% deterministic from `(ctx, W, H, t, duration)` alone! NEVER use `Math.random()`, `Date.now()`, `performance.now()`, `setTimeout`, `setInterval`, `requestAnimationFrame`, DOM calls, images, fonts CDN, or network requests.
                3. Built-in helper functions ALREADY defined in global scope for you to use freely:
                   - `clamp(v, min, max)`, `lerp(a, b, p)`, `smoothstep(edge0, edge1, x)`, `easeInOut(p)`, `easeOutBack(p)`, `seededRand(seed)`
                   - `drawRoundedRect(ctx, x, y, w, h, r)`
                   - `drawSpeechBubble(ctx, text, x, y, maxW, bgColor, textColor)`
                   - `getSpeakerSpeech(speakerId, t)` (returns 0..1 lip-sync mouth openness from real audio!)
                   - `drawCartoonMouth(ctx, x, y, r, mouthOpen)` (draws expressive cartoon closed smile -> open talking mouth)
                4. Visual & Animation Craftsmanship (IMPORTANT):
                   - Always fill the entire `0..W` x `0..H` canvas with rich atmospheric background (gradients, sky/sun/moon/stars/buildings/hills/indoor room).
                   - Divide `duration` cleanly into 3–4 storytelling beats using `t / duration`.
                   - Animate characters expressively: squash & stretch breathing, blinking eyes (`Math.sin(t * 2.1) > 0.96`), swinging arms/legs, talking mouths, subtle camera zoom/pan, soft drop shadows.
                   - Scale ALL positions & sizes relative to `W` and `H`. Keep text legible (`sans-serif`) inside margins (`0.08*W .. 0.92*W`).
                   - Always guard `arc` radius with `Math.max(0.5, r)` and `lineWidth` > 0.
                $audioInstruction
                $iterationBlock

                CREATOR REQUEST:
                "$prompt"
            """.trimIndent()

            val dialogueSchema = mapOf(
                "type" to "ARRAY",
                "items" to mapOf(
                    "type" to "OBJECT",
                    "properties" to mapOf(
                        "speakerId" to mapOf("type" to "STRING"),
                        "speakerNameBn" to mapOf("type" to "STRING"),
                        "text" to mapOf("type" to "STRING"),
                        "voicePresetId" to mapOf("type" to "STRING"),
                        "pauseAfterMs" to mapOf("type" to "INTEGER")
                    ),
                    "required" to listOf("speakerId", "speakerNameBn", "text", "voicePresetId")
                )
            )
            val sfxSchema = mapOf(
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

            val responseSchema = mapOf(
                "type" to "OBJECT",
                "properties" to mapOf(
                    "titleBn" to mapOf("type" to "STRING"),
                    "sceneSummaryBn" to mapOf("type" to "STRING"),
                    "jsCode" to mapOf("type" to "STRING"),
                    "dialogueLines" to dialogueSchema,
                    "sfxCues" to sfxSchema
                ),
                "required" to listOf("titleBn", "sceneSummaryBn", "jsCode")
            )

            val root = mapOf(
                "contents" to listOf(
                    mapOf(
                        "role" to "user",
                        "parts" to listOf(mapOf("text" to systemPrompt))
                    )
                ),
                "generationConfig" to mapOf(
                    "temperature" to 0.72,
                    "maxOutputTokens" to 8192,
                    "responseMimeType" to "application/json",
                    "responseSchema" to responseSchema
                )
            )
            return mapAdapter.toJson(root)
        }

        fun parseCartoonResponse(rawResponse: String): ParsedCartoonJson? {
            return try {
                val root = mapAdapter.fromJson(rawResponse) ?: return null
                val candidates = root["candidates"] as? List<*> ?: return null
                val first = candidates.firstOrNull() as? Map<*, *> ?: return null
                val content = first["content"] as? Map<*, *> ?: return null
                val parts = content["parts"] as? List<*> ?: return null
                val rawJsonText = parts.filter { (it as? Map<*, *>)?.get("thought") != true }
                    .ifEmpty { parts }
                    .mapNotNull { (it as? Map<*, *>)?.get("text") as? String }
                    .joinToString("")
                    .trim()
                if (rawJsonText.isEmpty()) return null

                val cleanText = extractJsonPayload(stripMarkdownFences(rawJsonText))
                val payload = mapAdapter.fromJson(cleanText) ?: return null
                val titleBn = (payload["titleBn"] as? String)?.trim().orEmpty()
                    .ifBlank { "২ডি কার্টুন অ্যানিমেশন" }
                val summaryBn = (payload["sceneSummaryBn"] as? String)?.trim().orEmpty()
                val jsCode = (payload["jsCode"] as? String)?.trim().orEmpty()
                if (jsCode.isBlank()) return null

                val dialogueLines = (payload["dialogueLines"] as? List<*>).orEmpty().mapNotNull { item ->
                    val m = item as? Map<*, *> ?: return@mapNotNull null
                    val text = (m["text"] as? String)?.trim().orEmpty()
                    if (text.isBlank()) return@mapNotNull null
                    DialogueLineSpec(
                        speakerId = (m["speakerId"] as? String)?.trim().orEmpty().ifBlank { "char1" },
                        speakerNameBn = (m["speakerNameBn"] as? String)?.trim().orEmpty().ifBlank { "চরিত্র" },
                        text = text,
                        voicePresetId = (m["voicePresetId"] as? String)?.trim().orEmpty().ifBlank { "hero_female" },
                        pauseAfterMs = ((m["pauseAfterMs"] as? Number)?.toInt() ?: 260).coerceIn(120, 1200)
                    )
                }

                val sfxCues = (payload["sfxCues"] as? List<*>).orEmpty().mapNotNull { item ->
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

                ParsedCartoonJson(
                    titleBn = titleBn,
                    sceneSummaryBn = summaryBn,
                    jsCode = jsCode,
                    dialogueLines = dialogueLines,
                    sfxCues = sfxCues
                )
            } catch (_: Exception) {
                null
            }
        }

        fun normalizeAndValidateJs(rawJs: String): String? {
            var code = stripMarkdownFences(rawJs).trim()
            if (code.length < 40) return null

            val lower = code.lowercase()
            if (forbiddenTokens.any { lower.contains(it) }) {
                return null
            }

            code = code.replace("Math.random()", "seededRand((t + 0.137) * 97.13)")

            val hasRenderFn = Regex("""\bfunction\s+renderFrame\s*\(""").containsMatchIn(code) ||
                Regex("""\b(?:const|let|var)\s+renderFrame\s*=""").containsMatchIn(code)
            if (!hasRenderFn) {
                code = "function renderFrame(ctx, W, H, t, duration) {\n$code\n}"
            }

            if (!hasBalancedBraces(code)) {
                return null
            }
            return code
        }

        fun buildStandaloneHtml(
            aspectSpec: CartoonAspectSpec,
            durationSec: Int,
            jsCode: String,
            lipSyncFramesJson: String = "{}"
        ): String {
            val w = aspectSpec.widthPx
            val h = aspectSpec.heightPx
            val safeDuration = durationSec.coerceIn(
                CartoonVideoSpecResolver.MIN_DURATION_SEC,
                CartoonVideoSpecResolver.MAX_DURATION_SEC
            )
            val safeJs = jsCode.replace("</script", "<\\/script", ignoreCase = true)
            val safeLipSync = lipSyncFramesJson.replace("</script", "<\\/script", ignoreCase = true)

            return """
<!DOCTYPE html>
<html lang="bn">
<head>
<meta charset="utf-8" />
<meta name="viewport" content="width=device-width,initial-scale=1.0,maximum-scale=1.0,user-scalable=no" />
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; img-src data:;" />
<style>
  * { box-sizing: border-box; margin: 0; padding: 0; }
  html, body {
    width: 100vw; height: 100vh;
    margin: 0; padding: 0;
    background: #090b16;
    overflow: hidden;
    display: flex;
    align-items: center;
    justify-content: center;
  }
  canvas {
    width: 100%;
    height: 100%;
    object-fit: contain;
    display: block;
    background: #090b16;
  }
</style>
</head>
<body>
<canvas id="stage" width="$w" height="$h"></canvas>
<script>
  var canvas = document.getElementById('stage');
  var ctx = canvas.getContext('2d');
  var W = $w;
  var H = $h;
  var DURATION = $safeDuration;
  var LIPSYNC = $safeLipSync;
  window.__AYESHA_LIPSYNC__ = LIPSYNC;
  window.__ayeshaCompileError = null;
  window.__ayeshaLastErr = null;

  window.onerror = function(msg) {
    if (!window.__ayeshaCompileError) {
      window.__ayeshaCompileError = String(msg || 'Script error');
    }
    return false;
  };

  if (typeof CanvasRenderingContext2D !== 'undefined' && !CanvasRenderingContext2D.prototype.roundRect) {
    CanvasRenderingContext2D.prototype.roundRect = function(x, y, w, h, r) {
      var rad = Array.isArray(r) ? (r[0] || 0) : (r || 0);
      drawRoundedRect(this, x, y, w, h, rad);
      return this;
    };
  }

  function clamp(v, min, max) { return v < min ? min : (v > max ? max : v); }
  function lerp(a, b, p) { return a + (b - a) * p; }
  function smoothstep(e0, e1, x) {
    var p = clamp((x - e0) / (e1 - e0 || 1), 0, 1);
    return p * p * (3 - 2 * p);
  }
  function easeInOut(p) {
    p = clamp(p, 0, 1);
    return p < 0.5 ? 2 * p * p : 1 - Math.pow(-2 * p + 2, 2) / 2;
  }
  function easeOutBack(p) {
    p = clamp(p, 0, 1);
    var c1 = 1.70158, c3 = c1 + 1;
    return 1 + c3 * Math.pow(p - 1, 3) + c1 * Math.pow(p - 1, 2);
  }
  function seededRand(seed) {
    var x = Math.sin(seed * 12.9898 + 78.233) * 43758.5453;
    return x - Math.floor(x);
  }
  function getSpeakerSpeech(speakerId, t) {
    if (!LIPSYNC || !LIPSYNC.amp || !LIPSYNC.fps) {
      return 0;
    }
    var frame = clamp(Math.floor(t * LIPSYNC.fps), 0, LIPSYNC.amp.length - 1);
    var amp = LIPSYNC.amp[frame] || 0;
    if (!speakerId || !LIPSYNC.speakers || !LIPSYNC.speakers.length || !LIPSYNC.spk) {
      return amp;
    }
    var spkIdx = LIPSYNC.spk[frame];
    if (spkIdx < 0) return 0;
    var activeId = LIPSYNC.speakers[spkIdx];
    return activeId === speakerId ? amp : 0;
  }
  function drawCartoonMouth(c, x, y, r, mouthOpen) {
    var rad = Math.max(4, r || 10);
    var open = clamp(mouthOpen || 0, 0, 1);
    c.save();
    if (open < 0.08) {
      c.strokeStyle = '#1e293b';
      c.lineWidth = Math.max(2, rad * 0.22);
      c.lineCap = 'round';
      c.beginPath();
      c.arc(x, y - rad * 0.1, rad * 0.72, 0.18 * Math.PI, 0.82 * Math.PI);
      c.stroke();
    } else {
      var mh = rad * (0.28 + open * 0.78);
      var mw = rad * (0.76 + open * 0.14);
      c.fillStyle = '#7f1d1d';
      c.strokeStyle = '#0f172a';
      c.lineWidth = Math.max(1.5, rad * 0.16);
      c.beginPath();
      c.ellipse(x, y + mh * 0.15, mw, mh, 0, 0, Math.PI * 2);
      c.fill();
      c.stroke();
      c.fillStyle = '#fb7185';
      c.beginPath();
      c.ellipse(x, y + mh * 0.48, mw * 0.52, mh * 0.34, 0, 0, Math.PI * 2);
      c.fill();
      c.fillStyle = '#ffffff';
      c.fillRect(x - mw * 0.55, y - mh * 0.65, mw * 1.1, mh * 0.26);
    }
    c.restore();
  }
  function drawRoundedRect(c, x, y, w, h, r) {
    var rad = Math.min(Math.max(0, r || 0), Math.abs(w) / 2, Math.abs(h) / 2);
    c.beginPath();
    c.moveTo(x + rad, y);
    c.lineTo(x + w - rad, y);
    c.quadraticCurveTo(x + w, y, x + w, y + rad);
    c.lineTo(x + w, y + h - rad);
    c.quadraticCurveTo(x + w, y + h, x + w - rad, y + h);
    c.lineTo(x + rad, y + h);
    c.quadraticCurveTo(x, y + h, x, y + h - rad);
    c.lineTo(x, y + rad);
    c.quadraticCurveTo(x, y, x + rad, y);
    c.closePath();
  }
  function drawSpeechBubble(c, text, cx, cy, maxW, bgColor, textColor) {
    if (!text) return;
    c.save();
    var fontPx = Math.max(16, Math.round(Math.min(W, H) * 0.044));
    c.font = '700 ' + fontPx + 'px sans-serif';
    var words = String(text).split(' ');
    var lines = [];
    var line = '';
    var usableW = Math.max(80, (maxW || W * 0.78) - 28);
    for (var i = 0; i < words.length; i++) {
      var testLine = line ? line + ' ' + words[i] : words[i];
      if (c.measureText(testLine).width > usableW && line) {
        lines.push(line);
        line = words[i];
      } else {
        line = testLine;
      }
    }
    if (line) lines.push(line);
    var lineH = fontPx * 1.3;
    var boxW = Math.min(usableW + 32, (maxW || W * 0.84));
    var boxH = lines.length * lineH + 22;
    var bx = clamp(cx - boxW / 2, 12, W - boxW - 12);
    var by = clamp(cy - boxH / 2, 12, H - boxH - 18);
    c.fillStyle = bgColor || 'rgba(255,255,255,0.95)';
    c.strokeStyle = 'rgba(15,23,42,0.85)';
    c.lineWidth = 3;
    drawRoundedRect(c, bx, by, boxW, boxH, 16);
    c.fill();
    c.stroke();
    c.fillStyle = textColor || '#0f172a';
    c.textAlign = 'center';
    c.textBaseline = 'middle';
    for (var j = 0; j < lines.length; j++) {
      c.fillText(lines[j], bx + boxW / 2, by + 11 + (j + 0.5) * lineH);
    }
    c.restore();
  }

  (function() {
    var paused = false;
    var currentT = 0;
    var lastTs = null;
    var rafRunning = false;

    function renderSafe(sec) {
      ctx.save();
      ctx.setTransform(1, 0, 0, 1, 0, 0);
      ctx.fillStyle = '#090b16';
      ctx.fillRect(0, 0, W, H);
      try {
        if (window.__ayeshaCompileError) {
          throw new Error(window.__ayeshaCompileError);
        }
        if (typeof renderFrame === 'function') {
          renderFrame(ctx, W, H, clamp(sec, 0, DURATION), DURATION);
        } else {
          throw new Error('renderFrame not defined');
        }
      } catch (err) {
        window.__ayeshaLastErr = String(err);
        ctx.fillStyle = '#1e1b4b';
        ctx.fillRect(0, 0, W, H);
        ctx.fillStyle = '#f8fafc';
        ctx.font = 'bold 20px sans-serif';
        ctx.textAlign = 'center';
        ctx.fillText('Animation Error', W / 2, H / 2 - 12);
        ctx.font = '14px sans-serif';
        ctx.fillStyle = '#cbd5e1';
        ctx.fillText(String(err).slice(0, 48), W / 2, H / 2 + 16);
      }
      ctx.restore();
    }

    function tick(ts) {
      if (lastTs === null) lastTs = ts;
      var dt = (ts - lastTs) / 1000.0;
      lastTs = ts;
      if (!paused) {
        currentT = (currentT + Math.min(dt, 0.1)) % DURATION;
        renderSafe(currentT);
      }
      requestAnimationFrame(tick);
    }

    window.__ayeshaSetPaused = function(p) { paused = !!p; if (!paused) lastTs = null; };
    window.__ayeshaSeek = function(sec) { currentT = clamp(sec, 0, DURATION); renderSafe(currentT); };
    window.__ayeshaRenderAt = function(sec) {
      paused = true;
      currentT = clamp(sec, 0, DURATION);
      renderSafe(currentT);
      return canvas.toDataURL('image/jpeg', 0.92);
    };
    window.__ayeshaStart = function() {
      renderSafe(0);
      if (!window.__AYESHA_EXPORT_ONLY__ && !rafRunning) {
        rafRunning = true;
        requestAnimationFrame(tick);
      }
    };
  })();
</script>
<script>
$safeJs
</script>
<script>
if (window.__ayeshaStart) window.__ayeshaStart();
</script>
</body>
</html>
            """.trimIndent()
        }

        private fun hasBalancedBraces(code: String): Boolean {
            var curly = 0
            var paren = 0
            var inSingle = false
            var inDouble = false
            var inTemplate = false
            var escaped = false
            for (ch in code) {
                if (escaped) {
                    escaped = false
                    continue
                }
                if (ch == '\\' && (inSingle || inDouble || inTemplate)) {
                    escaped = true
                    continue
                }
                when {
                    ch == '\'' && !inDouble && !inTemplate -> inSingle = !inSingle
                    ch == '"' && !inSingle && !inTemplate -> inDouble = !inDouble
                    ch == '`' && !inSingle && !inDouble -> inTemplate = !inTemplate
                    !inSingle && !inDouble && !inTemplate -> {
                        when (ch) {
                            '{' -> curly++
                            '}' -> {
                                curly--
                                if (curly < 0) return false
                            }
                            '(' -> paren++
                            ')' -> {
                                paren--
                                if (paren < 0) return false
                            }
                        }
                    }
                }
            }
            return curly == 0 && paren == 0 && !inSingle && !inDouble && !inTemplate
        }

        private fun stripMarkdownFences(text: String): String {
            var trimmed = text.trim()
            if (trimmed.startsWith("```")) {
                val firstNewline = trimmed.indexOf('\n')
                if (firstNewline > 0) {
                    trimmed = trimmed.substring(firstNewline + 1)
                }
                if (trimmed.endsWith("```")) {
                    trimmed = trimmed.removeSuffix("```").trim()
                }
            }
            return trimmed.trim()
        }

        private fun extractJsonPayload(text: String): String {
            val start = text.indexOf('{')
            val end = text.lastIndexOf('}')
            return if (start >= 0 && end > start) text.substring(start, end + 1) else text
        }
    }
}
