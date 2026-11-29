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
 * 2-Phase Claude-Artifact-style deterministic HTML5 Canvas 2D cartoon generator:
 * Phase A extracts a detailed beat-by-beat Director Storyboard (scene, characters, verbatim dialogue, SFX).
 * Phase B writes rich unescaped JavaScript with bold #1E1B18 vector outlines, layered bright scenery,
 * articulated character rigs, dynamic camera zooms/shakes, comic VFX, and audio-synced lip-sync + captions.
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

        // Phase A: Director Storyboard JSON (fast structured scene/beat/dialogue extraction)
        onProgress("গল্পের দৃশ্য, চরিত্র ও সংলাপের স্টোরিবোর্ড সাজানো হচ্ছে...")
        val storyboardReqJson = buildStoryboardRequestJson(
            prompt = trimmedPrompt,
            aspectSpec = aspectSpec,
            durationSec = durationSec,
            outputLanguage = outputLanguage,
            previousArtifact = previousArtifact,
            enableVoiceAndSfx = includeVoicePlan,
            attachedSfxCues = attachedSfxCues,
            recordedVoiceLabel = recordedVoiceClip?.labelBn
        )

        val phaseAResult = executeAcrossModels(
            apiKey = trimmedKey,
            requestJson = storyboardReqJson,
            candidateModels = GeminiModelResolver.candidateModels()
        )
        val storyboard: StoryboardPlan = when (phaseAResult) {
            is RawModelOutcome.Failure -> return@withContext phaseAResult.failure
            is RawModelOutcome.Success -> {
                parseStoryboardResponse(phaseAResult.rawBody, durationSec) ?: StoryboardPlan(
                    titleBn = trimmedPrompt.take(42).ifBlank { "২ডি কার্টুন অ্যানিমেশন" },
                    sceneSummaryBn = trimmedPrompt.take(180),
                    environmentSummary = "উজ্জ্বল রঙিন দিনের আলোর দৃশ্য",
                    characters = emptyList(),
                    sceneBeats = listOf(
                        SceneBeatSpec(
                            startSec = 0f,
                            endSec = durationSec.toFloat(),
                            cameraAction = "Subtle zoom in",
                            visualAction = trimmedPrompt,
                            vfxHint = "comic bursts",
                            captionBn = ""
                        )
                    ),
                    dialogueLines = emptyList(),
                    sfxCues = emptyList()
                )
            }
        }

        // Phase B: Dedicated Claude-style HTML5 Canvas Vector JS Coder (plain text, 16K output tokens)
        onProgress("কার্টুন অক্ষর, পটভূমি ও ২ডি অ্যানিমেশন কোড আঁকা হচ্ছে...")
        val codeReqJson = buildVectorCodeRequestJson(
            prompt = trimmedPrompt,
            storyboard = storyboard,
            aspectSpec = aspectSpec,
            durationSec = durationSec,
            outputLanguage = outputLanguage,
            previousArtifact = previousArtifact,
            enableVoiceAndSfx = includeVoicePlan || storyboard.dialogueLines.isNotEmpty(),
            recordedVoiceLabel = recordedVoiceClip?.labelBn
        )

        val codingModels = GeminiModelResolver.codingCandidateModels()
        val firstCodeOutcome = executeAcrossModels(
            apiKey = trimmedKey,
            requestJson = codeReqJson,
            candidateModels = codingModels
        )
        val firstJs = when (firstCodeOutcome) {
            is RawModelOutcome.Failure -> return@withContext firstCodeOutcome.failure
            is RawModelOutcome.Success -> extractPlainJsCode(firstCodeOutcome.rawBody)?.let { normalizeAndValidateJs(it) }
        }

        var chosenJs = firstJs
        if (chosenJs == null || !passesVectorRichnessCheck(chosenJs)) {
            onProgress("অ্যানিমেশনের ডিটেইল ও ক্যারেক্টার আউটলাইন আরও নিখুঁত করা হচ্ছে...")
            val retryFeedback = if (chosenJs == null) {
                "Your previous output had invalid JavaScript syntax or unsafe tokens. Output ONLY clean, balanced, deterministic JavaScript defining function renderFrame(ctx, W, H, t, duration)."
            } else {
                "Your previous code was too minimal (${chosenJs.length} chars) and lacked thick #1E1B18 vector outlines, layered background props, and full beat-by-beat character articulation. Rewrite the COMPLETE animation with rich multi-part character anatomy, #1E1B18 outlines on every shape, and every story beat from 0s to ${durationSec}s."
            }
            val retryReqJson = buildVectorCodeRequestJson(
                prompt = trimmedPrompt,
                storyboard = storyboard,
                aspectSpec = aspectSpec,
                durationSec = durationSec,
                outputLanguage = outputLanguage,
                previousArtifact = previousArtifact,
                enableVoiceAndSfx = includeVoicePlan || storyboard.dialogueLines.isNotEmpty(),
                recordedVoiceLabel = recordedVoiceClip?.labelBn,
                retryFeedback = retryFeedback
            )
            val retryOutcome = executeAcrossModels(
                apiKey = trimmedKey,
                requestJson = retryReqJson,
                candidateModels = codingModels
            )
            if (retryOutcome is RawModelOutcome.Success) {
                val retryJs = extractPlainJsCode(retryOutcome.rawBody)?.let { normalizeAndValidateJs(it) }
                if (retryJs != null && (chosenJs == null || retryJs.length > chosenJs.length || passesVectorRichnessCheck(retryJs))) {
                    chosenJs = retryJs
                }
            }
        }

        val sanitizedJs = chosenJs ?: return@withContext Cartoon2dOutcome.Failure(
            "অ্যানিমেশন কোডটি যাচাই পরীক্ষায় উত্তীর্ণ হয়নি। অনুগ্রহ করে আবার চেষ্টা করুন।"
        )

        var finalDurationSec = durationSec
        var lipSyncJson = "{}"
        var audioMeta: CartoonAudioMeta? = null

        if (context != null && (includeVoicePlan || storyboard.dialogueLines.isNotEmpty() || storyboard.sfxCues.isNotEmpty())) {
            onProgress("চরিত্রের কণ্ঠ ও নিখুঁত লিপ-সিংক তৈরি হচ্ছে...")
            val dialogueStems = voiceSynthesizer.synthesizeDialogueStems(
                apiKey = trimmedKey,
                targetDurationSec = durationSec,
                dialogueLines = storyboard.dialogueLines,
                recordedVoiceClip = recordedVoiceClip
            )
            finalDurationSec = dialogueStems.effectiveDurationSec

            // Phase C: Autonomous Sound-Design & Post-Production Auto-Edit Pass
            // Inspects actual generated JS animation keyframes + real measured dialogue timestamps
            // to lock every cartoon/meme SFX cleanly onto its visual action or comedy punchline.
            onProgress("অ্যানিমেশন অনুযায়ী নিজেই মজার মিম ও কার্টুন সাউন্ড ইফেক্ট বসানো হচ্ছে...")
            val postEditReq = buildAudioPostEditRequestJson(
                prompt = trimmedPrompt,
                storyboard = storyboard,
                jsCode = sanitizedJs,
                dialogueTurns = dialogueStems.placedTurns.map { it.first },
                durationSec = finalDurationSec
            )
            val phaseCResult = executeAcrossModels(
                apiKey = trimmedKey,
                requestJson = postEditReq,
                candidateModels = GeminiModelResolver.candidateModels()
            )
            val editedSfxCues = when (phaseCResult) {
                is RawModelOutcome.Success ->
                    parsePostEditSfxResponse(phaseCResult.rawBody, finalDurationSec)
                        ?.takeIf { it.isNotEmpty() }
                is RawModelOutcome.Failure -> null
            } ?: inferSfxCuesFromCodeAndBeats(
                prompt = trimmedPrompt,
                storyboard = storyboard,
                jsCode = sanitizedJs,
                dialogueTurns = dialogueStems.placedTurns.map { it.first },
                durationSec = finalDurationSec
            )

            onProgress("কণ্ঠ, লিপ-সিংক ও সাউন্ড ইফেক্ট মাস্টারিং হচ্ছে...")
            val synth = voiceSynthesizer.mixMasterAudioTrack(
                context = context,
                targetDurationSec = durationSec,
                fps = DEFAULT_FPS,
                dialogueStems = dialogueStems,
                sfxCues = editedSfxCues,
                attachedSfxCues = attachedSfxCues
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

        val dialoguesJson = buildDialoguesJson(
            turns = audioMeta?.dialogueTurns.orEmpty(),
            fallbackLines = storyboard.dialogueLines,
            durationSec = finalDurationSec
        )

        val htmlDoc = buildStandaloneHtml(
            aspectSpec = aspectSpec,
            durationSec = finalDurationSec,
            jsCode = sanitizedJs,
            lipSyncFramesJson = lipSyncJson,
            dialoguesJson = dialoguesJson
        )
        val artifact = Cartoon2dArtifact(
            id = "cartoon_${UUID.randomUUID()}",
            titleBn = storyboard.titleBn,
            prompt = trimmedPrompt,
            sceneSummaryBn = storyboard.sceneSummaryBn,
            aspectSpec = aspectSpec,
            durationSec = finalDurationSec,
            fps = DEFAULT_FPS,
            htmlDocument = htmlDoc,
            jsBody = sanitizedJs,
            audioMeta = audioMeta
        )
        val replyBn = buildString {
            append("«${storyboard.titleBn}» তৈরি হয়েছে (${aspectSpec.label} • ${finalDurationSec}সে")
            if (audioMeta != null) {
                val voiceLabel = if (audioMeta.dialogueTurns.isNotEmpty()) "${audioMeta.dialogueTurns.size}টি সংলাপ" else "অডিও"
                val sfxLabel = if (audioMeta.sfxCount > 0) " + ${audioMeta.sfxCount}টি SFX" else ""
                append(" • $voiceLabel$sfxLabel")
            }
            append(")!")
            if (storyboard.sceneSummaryBn.isNotBlank()) {
                append("\n\n${storyboard.sceneSummaryBn}")
            }
            append("\n\nনিচে সরাসরি সাউন্ডসহ প্লে করে দেখুন, ভালো লাগলে MP4 হিসেবে গ্যালারিতে সেভ করুন—অথবা কোনো কিছু বদলাতে চাইলে আমাকে বলুন!")
        }
        return@withContext Cartoon2dOutcome.Success(artifact, replyBn)
    }

    private sealed class RawModelOutcome {
        data class Success(val rawBody: String, val model: String) : RawModelOutcome()
        data class Failure(val failure: Cartoon2dOutcome.Failure) : RawModelOutcome()
    }

    private fun executeAcrossModels(
        apiKey: String,
        requestJson: String,
        candidateModels: List<String>
    ): RawModelOutcome {
        var lastFailure: Cartoon2dOutcome.Failure? = null
        val triedModels = mutableSetOf<String>()
        val queue = candidateModels.toMutableList()
        var discoveredExtra = false

        while (queue.isNotEmpty()) {
            val model = queue.removeAt(0)
            if (!triedModels.add(model)) continue

            val req = Request.Builder()
                .url(GeminiModelResolver.endpointFor(model))
                .header("x-goog-api-key", apiKey)
                .post(requestJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            try {
                httpClient.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (resp.isSuccessful) {
                        GeminiModelResolver.markWorking(model)
                        return RawModelOutcome.Success(raw, model)
                    } else {
                        if (resp.code == 404 && !discoveredExtra) {
                            discoveredExtra = true
                            GeminiModelResolver.discoverActiveFlashModel(httpClient, apiKey)?.let { found ->
                                if (found !in triedModels) queue.add(0, found)
                            }
                        }
                        val mapped = ShortsVideoAnalyzer.mapHttpErrorToBn(resp.code, raw)
                        val failure = Cartoon2dOutcome.Failure(mapped)
                        lastFailure = failure
                        if (resp.code == 401 || resp.code == 403) {
                            return RawModelOutcome.Failure(failure)
                        }
                    }
                }
            } catch (_: UnknownHostException) {
                return RawModelOutcome.Failure(
                    Cartoon2dOutcome.Failure("ইন্টারনেট সংযোগ নেই। Wi-Fi বা মোবাইল ডেটা চালু করে আবার চেষ্টা করুন।")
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

        return RawModelOutcome.Failure(
            lastFailure ?: Cartoon2dOutcome.Failure("২ডি ভিডিও তৈরি করা যায়নি। একটু পরে আবার চেষ্টা করুন।")
        )
    }

    data class SceneBeatSpec(
        val startSec: Float,
        val endSec: Float,
        val cameraAction: String,
        val visualAction: String,
        val vfxHint: String = "",
        val captionBn: String = ""
    )

    data class CharacterDesignSpec(
        val id: String,
        val nameBn: String,
        val appearance: String,
        val outfitColors: String,
        val props: String = "",
        val voicePresetId: String = "hero_female"
    )

    data class StoryboardPlan(
        val titleBn: String,
        val sceneSummaryBn: String,
        val environmentSummary: String,
        val characters: List<CharacterDesignSpec>,
        val sceneBeats: List<SceneBeatSpec>,
        val dialogueLines: List<DialogueLineSpec>,
        val sfxCues: List<SfxCueSpec>
    )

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
        private val listMapType = Types.newParameterizedType(
            List::class.java,
            mapType
        )
        private val mapAdapter = moshi.adapter<Map<String, Any?>>(mapType)
        private val listMapAdapter = moshi.adapter<List<Map<String, Any?>>>(listMapType)

        private val forbiddenTokens = listOf(
            "<script", "</script", "fetch(", "xmlhttprequest", "websocket",
            "http://", "https://", "document.cookie", "window.open",
            "localstorage", "sessionstorage", "indexeddb", "import(",
            "eval(", "new function", "navigator.sendbeacon"
        )

        fun buildStoryboardRequestJson(
            prompt: String,
            aspectSpec: CartoonAspectSpec,
            durationSec: Int,
            outputLanguage: ShortsOutputLanguage,
            previousArtifact: Cartoon2dArtifact? = null,
            enableVoiceAndSfx: Boolean = false,
            attachedSfxCues: List<AttachedSoundCue> = emptyList(),
            recordedVoiceLabel: String? = null
        ): String {
            val customSfxNames = attachedSfxCues.joinToString(", ") { "${it.nameBn} (${it.id})" }.ifBlank { "none" }
            val previousHint = if (previousArtifact != null) {
                "\nREFINEMENT CONTEXT (preserve & modify prior cartoon): Title='${previousArtifact.titleBn}', Summary='${previousArtifact.sceneSummaryBn}'."
            } else {
                ""
            }
            val voiceDirective = if (enableVoiceAndSfx || !recordedVoiceLabel.isNullOrBlank()) {
                val micHint = if (!recordedVoiceLabel.isNullOrBlank()) {
                    "Creator recorded mic voice ($recordedVoiceLabel) for speakerId 'char1'."
                } else {
                    "Preserve EVERY quoted dialogue from the creator's prompt verbatim! Assign exact `targetStartSec` inside each beat so characters speak on cue. Allowed voicePresetId values: ${CartoonVoiceCatalog.validIdsPromptHint()}."
                }
                """
                - Dialogue rules: $micHint
                - SFX rules: Place 3–8 synchronized comedy/action `sfxCues` within 0..$durationSec sec using ONLY valid IDs: ${CartoonSfxCatalog.validIdsCsv()}.
                - User pre-attached SFX: $customSfxNames.
                """.trimIndent()
            } else {
                "- Leave `dialogueLines` as `[]` unless the prompt explicitly includes character speech, and add light `sfxCues` only if action benefits from sound (valid IDs: ${CartoonSfxCatalog.validIdsCsv()})."
            }

            val directorPrompt = """
                You are an award-winning 2D Cartoon Director. Break down the creator's request into a precise, faithful production storyboard JSON.
                NEVER invent a different joke or unrelated story—follow EVERY character, setting detail, signboard text, prop, timing beat, dialogue, and sound cue from the prompt!

                TARGET SPEC:
                - Aspect Ratio: ${aspectSpec.label} (${aspectSpec.widthPx}x${aspectSpec.heightPx})
                - Total Duration: $durationSec seconds (beats MUST span 0.0 to $durationSec.0 smoothly!)
                - Output Language: ${outputLanguage.promptInstruction}
                $voiceDirective$previousHint

                CREATOR PROMPT:
                "$prompt"
            """.trimIndent()

            val characterSchema = mapOf(
                "type" to "ARRAY",
                "items" to mapOf(
                    "type" to "OBJECT",
                    "properties" to mapOf(
                        "id" to mapOf("type" to "STRING"),
                        "nameBn" to mapOf("type" to "STRING"),
                        "appearance" to mapOf("type" to "STRING"),
                        "outfitColors" to mapOf("type" to "STRING"),
                        "props" to mapOf("type" to "STRING"),
                        "voicePresetId" to mapOf("type" to "STRING")
                    ),
                    "required" to listOf("id", "nameBn", "appearance", "outfitColors")
                )
            )
            val beatSchema = mapOf(
                "type" to "ARRAY",
                "items" to mapOf(
                    "type" to "OBJECT",
                    "properties" to mapOf(
                        "startSec" to mapOf("type" to "NUMBER"),
                        "endSec" to mapOf("type" to "NUMBER"),
                        "cameraAction" to mapOf("type" to "STRING"),
                        "visualAction" to mapOf("type" to "STRING"),
                        "vfxHint" to mapOf("type" to "STRING"),
                        "captionBn" to mapOf("type" to "STRING")
                    ),
                    "required" to listOf("startSec", "endSec", "cameraAction", "visualAction")
                )
            )
            val dialogueSchema = mapOf(
                "type" to "ARRAY",
                "items" to mapOf(
                    "type" to "OBJECT",
                    "properties" to mapOf(
                        "speakerId" to mapOf("type" to "STRING"),
                        "speakerNameBn" to mapOf("type" to "STRING"),
                        "text" to mapOf("type" to "STRING"),
                        "voicePresetId" to mapOf("type" to "STRING"),
                        "targetStartSec" to mapOf("type" to "NUMBER"),
                        "pauseAfterMs" to mapOf("type" to "INTEGER")
                    ),
                    "required" to listOf("speakerId", "speakerNameBn", "text", "voicePresetId", "targetStartSec")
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
                    "environmentSummary" to mapOf("type" to "STRING"),
                    "characters" to characterSchema,
                    "sceneBeats" to beatSchema,
                    "dialogueLines" to dialogueSchema,
                    "sfxCues" to sfxSchema
                ),
                "required" to listOf("titleBn", "sceneSummaryBn", "environmentSummary", "characters", "sceneBeats")
            )

            val root = mapOf(
                "contents" to listOf(
                    mapOf(
                        "role" to "user",
                        "parts" to listOf(mapOf("text" to directorPrompt))
                    )
                ),
                "generationConfig" to mapOf(
                    "temperature" to 0.45,
                    "maxOutputTokens" to 4096,
                    "responseMimeType" to "application/json",
                    "responseSchema" to responseSchema
                )
            )
            return mapAdapter.toJson(root)
        }

        fun parseStoryboardResponse(rawResponse: String, durationSec: Int): StoryboardPlan? {
            return try {
                val rawJsonText = extractResponseText(rawResponse) ?: return null
                val cleanText = extractJsonPayload(stripMarkdownFences(rawJsonText))
                val payload = mapAdapter.fromJson(cleanText) ?: return null

                val titleBn = (payload["titleBn"] as? String)?.trim().orEmpty()
                    .ifBlank { "২ডি কার্টুন অ্যানিমেশন" }
                val sceneSummaryBn = (payload["sceneSummaryBn"] as? String)?.trim().orEmpty()
                val envSummary = (payload["environmentSummary"] as? String)?.trim().orEmpty()

                val characters = (payload["characters"] as? List<*>).orEmpty().mapNotNull { item ->
                    val m = item as? Map<*, *> ?: return@mapNotNull null
                    val id = (m["id"] as? String)?.trim().orEmpty().ifBlank { "char1" }
                    val nameBn = (m["nameBn"] as? String)?.trim().orEmpty().ifBlank { "চরিত্র" }
                    CharacterDesignSpec(
                        id = id,
                        nameBn = nameBn,
                        appearance = (m["appearance"] as? String)?.trim().orEmpty(),
                        outfitColors = (m["outfitColors"] as? String)?.trim().orEmpty(),
                        props = (m["props"] as? String)?.trim().orEmpty(),
                        voicePresetId = (m["voicePresetId"] as? String)?.trim().orEmpty().ifBlank { "hero_female" }
                    )
                }

                val beats = (payload["sceneBeats"] as? List<*>).orEmpty().mapNotNull { item ->
                    val m = item as? Map<*, *> ?: return@mapNotNull null
                    val start = ((m["startSec"] as? Number)?.toFloat() ?: 0f).coerceIn(0f, durationSec.toFloat())
                    val end = ((m["endSec"] as? Number)?.toFloat() ?: durationSec.toFloat()).coerceIn(start + 0.4f, durationSec.toFloat())
                    val visual = (m["visualAction"] as? String)?.trim().orEmpty()
                    if (visual.isBlank()) return@mapNotNull null
                    SceneBeatSpec(
                        startSec = start,
                        endSec = end,
                        cameraAction = (m["cameraAction"] as? String)?.trim().orEmpty(),
                        visualAction = visual,
                        vfxHint = (m["vfxHint"] as? String)?.trim().orEmpty(),
                        captionBn = (m["captionBn"] as? String)?.trim().orEmpty()
                    )
                }

                val dialogueLines = (payload["dialogueLines"] as? List<*>).orEmpty().mapNotNull { item ->
                    val m = item as? Map<*, *> ?: return@mapNotNull null
                    val text = (m["text"] as? String)?.trim().orEmpty()
                    if (text.isBlank()) return@mapNotNull null
                    DialogueLineSpec(
                        speakerId = (m["speakerId"] as? String)?.trim().orEmpty().ifBlank { "char1" },
                        speakerNameBn = (m["speakerNameBn"] as? String)?.trim().orEmpty().ifBlank { "চরিত্র" },
                        text = text,
                        voicePresetId = (m["voicePresetId"] as? String)?.trim().orEmpty().ifBlank { "hero_female" },
                        pauseAfterMs = ((m["pauseAfterMs"] as? Number)?.toInt() ?: 260).coerceIn(120, 1200),
                        targetStartSec = (m["targetStartSec"] as? Number)?.toFloat()?.coerceIn(0f, durationSec.toFloat())
                    )
                }

                val sfxCues = (payload["sfxCues"] as? List<*>).orEmpty().mapNotNull { item ->
                    val m = item as? Map<*, *> ?: return@mapNotNull null
                    val sfxId = (m["sfxId"] as? String)?.trim().orEmpty()
                    val atSec = (m["atSec"] as? Number)?.toFloat() ?: return@mapNotNull null
                    if (sfxId.isBlank()) return@mapNotNull null
                    SfxCueSpec(
                        sfxId = sfxId,
                        atSec = atSec.coerceIn(0f, durationSec.toFloat()),
                        pitchScale = ((m["pitchScale"] as? Number)?.toFloat() ?: 1.0f).coerceIn(0.7f, 1.5f)
                    )
                }

                StoryboardPlan(
                    titleBn = titleBn,
                    sceneSummaryBn = sceneSummaryBn,
                    environmentSummary = envSummary,
                    characters = characters,
                    sceneBeats = beats,
                    dialogueLines = dialogueLines,
                    sfxCues = sfxCues
                )
            } catch (_: Exception) {
                null
            }
        }

        fun buildVectorCodeRequestJson(
            prompt: String,
            storyboard: StoryboardPlan,
            aspectSpec: CartoonAspectSpec,
            durationSec: Int,
            outputLanguage: ShortsOutputLanguage,
            previousArtifact: Cartoon2dArtifact? = null,
            enableVoiceAndSfx: Boolean = false,
            recordedVoiceLabel: String? = null,
            retryFeedback: String? = null
        ): String {
            val orientationGuide = when {
                aspectSpec.widthPx > aspectSpec.heightPx ->
                    "WIDE LANDSCAPE (${aspectSpec.label}, ${aspectSpec.widthPx}x${aspectSpec.heightPx}): Spacious horizontal world with layered foreground, midground characters, distant buildings/trees/sky."
                aspectSpec.widthPx == aspectSpec.heightPx ->
                    "SQUARE (${aspectSpec.label}, ${aspectSpec.widthPx}x${aspectSpec.heightPx}): Balanced centered comic staging with full-bleed scenery."
                else ->
                    "VERTICAL PORTRAIT (${aspectSpec.label}, ${aspectSpec.widthPx}x${aspectSpec.heightPx}): Tall Shorts/Reels stage. Keep characters & props inside 0.14*H .. 0.80*H, top headline banner above 0.12*H if needed, and reserve bottom 0.81*H .. 0.96*H clear for crisp synced subtitles!"
            }

            val charsDesc = storyboard.characters.joinToString("\n") { c ->
                "- ${c.id} (${c.nameBn}): Appearance=${c.appearance}; Outfit=${c.outfitColors}; Props=${c.props}"
            }.ifBlank { "- Follow characters exactly as described in the prompt." }

            val beatsDesc = storyboard.sceneBeats.joinToString("\n") { b ->
                "- [${"%.1f".format(java.util.Locale.US, b.startSec)}s .. ${"%.1f".format(java.util.Locale.US, b.endSec)}s] Camera=${b.cameraAction} | Action=${b.visualAction} | VFX=${b.vfxHint}"
            }

            val dialogueDesc = storyboard.dialogueLines.joinToString("\n") { d ->
                "- at ${"%.1f".format(java.util.Locale.US, d.targetStartSec ?: 0f)}s | ${d.speakerId} (${d.speakerNameBn}): \"${d.text}\""
            }.ifBlank { "No spoken dialogue lines." }

            val previousJsBlock = if (previousArtifact != null) {
                "\nPREVIOUS CODE REFERENCE (user asked to refine/update it):\n${previousArtifact.jsBody.take(5000)}"
            } else {
                ""
            }

            val feedbackBlock = if (!retryFeedback.isNullOrBlank()) {
                "\nCRITICAL QUALITY CORRECTION:\n$retryFeedback"
            } else {
                ""
            }

            val audioHint = if (enableVoiceAndSfx || !recordedVoiceLabel.isNullOrBlank()) {
                """
                - PERFECT LIP-SYNC MANDATE: Read viseme + speech envelope via `var vs = getSpeakerViseme('<speakerId>', t);` and draw the mouth with `drawCartoonMouth(ctx, mx, my, mr, vs.open, vs.shape)`. Also add subtle head/chin bob + expressive hand gestures scaled by `vs.open` when speaking!
                - Render synced dialogue captions cleanly using:
                  `var dlg = getActiveDialogue(t); if (dlg) drawSubtitleBar(ctx, dlg.text, dlg.speakerName);`
                """.trimIndent()
            } else {
                "- Use `drawSpeechBubble` or `drawBoldText` for comedic comic labels/captions when fitting."
            }

            val coderPrompt = """
                You are an elite HTML5 Canvas 2D Cartoon Vector Animator (Claude-Artifact quality).
                Output ONLY raw, valid, self-contained JavaScript (NO markdown ``` fences, NO explanations, NO HTML tags).
                Your script MUST define `function renderFrame(ctx, W, H, t, duration) { ... }` plus rich helper functions for background, scenery, props, and each character.

                STRICT TECHNICAL CONTRACT:
                1. 100% deterministic from `(ctx, W, H, t, duration)`. NEVER call `Math.random()`, `Date.now()`, `performance.now()`, `requestAnimationFrame`, `fetch`, `XMLHttpRequest`, or DOM APIs.
                2. Global helpers ALREADY in scope:
                   - `clamp(v, min, max)`, `lerp(a, b, p)`, `smoothstep(e0, e1, x)`, `easeInOut(p)`, `easeOutBack(p)`, `seededRand(seed)`
                   - `drawRoundedRect(ctx, x, y, w, h, r)`
                   - `drawBoldText(ctx, text, x, y, fontPx, fillColor, strokeColor, lineW)`
                   - `drawSpeechBubble(ctx, text, cx, cy, maxW, bgColor, textColor)`
                   - `drawSubtitleBar(ctx, text, speakerName)`
                   - `drawComicBurst(ctx, x, y, outerR, innerR, points, fillColor, strokeColor)`
                   - `drawSweatDrop(ctx, x, y, size)`, `drawSmokePuff(ctx, x, y, scale, progress, color)`, `drawLightBulb(ctx, x, y, size, lit, burst)`, `drawBouncingArrow(ctx, x, y, size, t)`
                   - `drawVectorEye(ctx, x, y, r, lookX, lookY, blinkP, mood)` (`mood`: `'normal'|'wide'|'happy'|'angry'|'dizzy'`)
                   - `drawJointedLimb(ctx, x1, y1, x2, y2, thickness, fillColor, strokeColor)`
                   - `getSpeakerSpeech(speakerId, t)` (0..1) and `getSpeakerViseme(speakerId, t)` (`{open, shape, active}` driven by REAL audio!)
                   - `getActiveDialogue(t)` (returns `{speakerId, speakerName, text, startSec, endSec}` or `null`)
                   - `drawCartoonMouth(ctx, x, y, r, mouthOpen, visemeShape)` (animates closed smile / O / wide-teeth E / big open A!)
                3. VISUAL CRAFT & ZERO-BORING-SECOND MANDATES (HIGHEST PRIORITY):
                   - **ZERO DEAD AIR**: Never leave any 1.5s stretch static! Every single second must have lively secondary motion—drifting clouds, swaying awning/trees, blinking & reactive eyes (`drawVectorEye`), breathing squash-and-stretch, expressive listening character reactions, camera zooms/shakes, or comic VFX!
                   - **BOLD VECTOR OUTLINES**: Stroke EVERY character part, hair, glasses, limb (`drawJointedLimb`), shirt, shop counter, sign, obstacle, and prop with `#1E1B18` (`ctx.strokeStyle = '#1E1B18'; ctx.lineWidth = Math.max(2.5, Math.min(W, H) * 0.0046); ctx.lineJoin = 'round'; ctx.lineCap = 'round';`) alongside bright cel-shaded fills!
                   - **BRIGHT COLORFUL LAYERED BACKGROUND**: Unless the prompt specifically asks for night/darkness, paint a vibrant daylight sky gradient, sun & fluffy clouds, distant city/trees/buildings, detailed street/shop/interior props, and exact Bengali signboard text requested by the prompt!
                   - **ARTICULATED CHARACTERS**: Give every character a dedicated `drawCharName(ctx, x, y, scale, state)` function drawing: soft ground ellipse shadow, shoes & animated `drawJointedLimb` legs, clothed torso with collar/details, neck, shaped head, layered hair, `drawVectorEye` eyes + eyebrows + optional sunglasses/glasses, nose, `drawCartoonMouth(ctx, mx, my, mr, vs.open, vs.shape)`, and jointed arms + hands holding requested props (smartphone, calculator, money, etc.).
                   - **DYNAMIC CAMERA & COMIC JUICE**: Apply camera zoom/pan/shake (`ctx.save(); ctx.translate(W/2, H/2); ctx.scale(camZoom, camZoom); ctx.translate(-W/2 + shakeX, -H/2 + shakeY); ... ctx.restore();`) per story beat, `easeOutBack` bounces, speed lines, `drawComicBurst`, `drawSweatDrop`, `drawSmokePuff`, `drawLightBulb`, `drawBouncingArrow`.
                   - Always guard every `arc`/`ellipse` radius with `Math.max(0.5, ...)` and `lineWidth` >= 1.
                   $audioHint

                TARGET CANVAS:
                - W = ${aspectSpec.widthPx}, H = ${aspectSpec.heightPx}, Aspect = ${aspectSpec.label}
                - $orientationGuide
                - Duration = $durationSec seconds (`t` goes 0..duration)
                - Text Language: ${outputLanguage.promptInstruction}

                STORYBOARD TO ANIMATE FAITHFULLY:
                Title: ${storyboard.titleBn}
                Environment: ${storyboard.environmentSummary}
                Characters:
                $charsDesc

                Beat-by-Beat Timeline (implement EVERY beat clearly!):
                $beatsDesc

                Dialogues:
                $dialogueDesc

                ORIGINAL USER REQUEST (do not miss any requested visual gag, sign text, or prop):
                "$prompt"$previousJsBlock$feedbackBlock
            """.trimIndent()

            val root = mapOf(
                "contents" to listOf(
                    mapOf(
                        "role" to "user",
                        "parts" to listOf(mapOf("text" to coderPrompt))
                    )
                ),
                "generationConfig" to mapOf(
                    "temperature" to 0.65,
                    "maxOutputTokens" to 16384,
                    "responseMimeType" to "text/plain"
                )
            )
            return mapAdapter.toJson(root)
        }

        fun extractPlainJsCode(rawResponse: String): String? {
            val rawText = extractResponseText(rawResponse) ?: return null
            var cleaned = stripMarkdownFences(rawText).trim()
            val fnIdx = cleaned.indexOf("function ")
            val commentIdx = cleaned.indexOf("//")
            val constIdx = cleaned.indexOf("const ")
            val varIdx = cleaned.indexOf("var ")
            val startIdx = listOf(fnIdx, commentIdx, constIdx, varIdx)
                .filter { it >= 0 }
                .minOrNull()
            if (startIdx != null && startIdx > 0 && startIdx < 240) {
                val prefix = cleaned.substring(0, startIdx)
                if (!prefix.contains("{") && !prefix.contains(";")) {
                    cleaned = cleaned.substring(startIdx).trim()
                }
            }
            return cleaned.takeIf { it.isNotBlank() }
        }

        fun passesVectorRichnessCheck(code: String): Boolean {
            if (code.length < 1500) return false
            val strokeMatches = Regex("""\.stroke\s*\(|\.strokeRect\s*\(|lineWidth""").findAll(code).count()
            val curveMatches = Regex("""\.arc\s*\(|\.ellipse\s*\(|\.bezierCurveTo\s*\(|\.quadraticCurveTo\s*\(|beginPath\s*\(""").findAll(code).count()
            val hasRenderFrame = Regex("""\bfunction\s+renderFrame\s*\(""").containsMatchIn(code) ||
                Regex("""\b(?:const|let|var)\s+renderFrame\s*=""").containsMatchIn(code)
            return hasRenderFrame && strokeMatches >= 4 && curveMatches >= 4
        }

        fun buildAudioPostEditRequestJson(
            prompt: String,
            storyboard: StoryboardPlan,
            jsCode: String,
            dialogueTurns: List<DialogueTurnInfo>,
            durationSec: Int
        ): String {
            val dialogueTimeline = if (dialogueTurns.isNotEmpty()) {
                dialogueTurns.joinToString("\n") { d ->
                    "- [${"%.2f".format(java.util.Locale.US, d.startSec)}s .. ${"%.2f".format(java.util.Locale.US, d.endSec)}s] ${d.speakerNameBn}: \"${d.text}\""
                }
            } else {
                storyboard.dialogueLines.joinToString("\n") { d ->
                    "- [around ${"%.2f".format(java.util.Locale.US, d.targetStartSec ?: 0f)}s] ${d.speakerNameBn}: \"${d.text}\""
                }.ifBlank { "No spoken dialogue." }
            }
            val beatsTimeline = storyboard.sceneBeats.joinToString("\n") { b ->
                "- [${"%.1f".format(java.util.Locale.US, b.startSec)}s .. ${"%.1f".format(java.util.Locale.US, b.endSec)}s] ${b.visualAction} (${b.vfxHint})"
            }
            val jsExcerpt = jsCode.take(6500)

            val postEditPrompt = """
                You are an expert 2D Cartoon & Viral Meme Sound Designer performing final audio post-production.
                Inspect the ACTUAL animated JavaScript keyframes and the EXACT measured dialogue timestamps below, and place frame-accurate cartoon & meme sound effects (`sfxCues`) so the final rendered video needs ZERO further editing and has zero boring moments.

                DURATION: 0.0s .. $durationSec.0s

                ACTUAL MEASURED DIALOGUE TIMESTAMPS:
                $dialogueTimeline

                STORYBOARD BEATS:
                $beatsTimeline

                ACTUAL RENDERED JS ANIMATION CODE (check exact `t` timestamps, movements, shocks, typing, falls, bursts, twists!):
                $jsExcerpt

                CREATOR REQUEST:
                "$prompt"

                AVAILABLE BUILT-IN SFX LIBRARY (use ONLY these exact `sfxId` values):
                ${CartoonSfxCatalog.promptCatalogSummary()}

                SOUND PLACEMENT RULES:
                1. Place 5 to 14 well-spaced `sfxCues` aligned to exact visual actions (`screech` on brake, `typing_zip` on calculator/phone typing, `smoke`/`explosion`/`whoosh` on puffs, `boing`/`pop`/`bonk` on bounces/pops, `vine_boom`/`record_scratch`/`bruh_bass`/`sad_horn`/`giggle`/`rimshot`/`chicken`/`cash_register`/`ding_dong` on comedic twists & punchlines).
                2. Keep at least 0.55s spacing between dense SFX unless stacking a brief transition (`whoosh` -> `pop`). Place reaction meme hits (`vine_boom`, `rimshot`, `giggle`, `bruh_bass`) right after dialogue punchlines or on reaction close-ups.
                3. Keep all `atSec` values strictly inside `0.0 .. ${(durationSec - 0.35f).coerceAtLeast(0.5f)}`.
            """.trimIndent()

            val sfxSchema = mapOf(
                "type" to "OBJECT",
                "properties" to mapOf(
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
                "required" to listOf("sfxCues")
            )

            val root = mapOf(
                "contents" to listOf(
                    mapOf(
                        "role" to "user",
                        "parts" to listOf(mapOf("text" to postEditPrompt))
                    )
                ),
                "generationConfig" to mapOf(
                    "temperature" to 0.35,
                    "maxOutputTokens" to 1536,
                    "responseMimeType" to "application/json",
                    "responseSchema" to sfxSchema
                )
            )
            return mapAdapter.toJson(root)
        }

        fun parsePostEditSfxResponse(rawResponse: String, durationSec: Int): List<SfxCueSpec>? {
            return try {
                val rawJsonText = extractResponseText(rawResponse) ?: return null
                val cleanText = extractJsonPayload(stripMarkdownFences(rawJsonText))
                val payload = mapAdapter.fromJson(cleanText) ?: return null
                val validIds = CartoonSfxCatalog.presets.map { it.id }.toSet()
                val cues = (payload["sfxCues"] as? List<*>).orEmpty().mapNotNull { item ->
                    val m = item as? Map<*, *> ?: return@mapNotNull null
                    val sfxId = (m["sfxId"] as? String)?.trim()?.lowercase().orEmpty()
                    val atSec = (m["atSec"] as? Number)?.toFloat() ?: return@mapNotNull null
                    if (sfxId !in validIds) return@mapNotNull null
                    SfxCueSpec(
                        sfxId = sfxId,
                        atSec = atSec.coerceIn(0f, (durationSec - 0.2f).coerceAtLeast(0.1f)),
                        pitchScale = ((m["pitchScale"] as? Number)?.toFloat() ?: 1.0f).coerceIn(0.75f, 1.4f)
                    )
                }
                cues.sortedBy { it.atSec }
            } catch (_: Exception) {
                null
            }
        }

        fun inferSfxCuesFromCodeAndBeats(
            prompt: String,
            storyboard: StoryboardPlan,
            jsCode: String,
            dialogueTurns: List<DialogueTurnInfo>,
            durationSec: Int
        ): List<SfxCueSpec> {
            val cues = storyboard.sfxCues.toMutableList()
            val maxSec = (durationSec - 0.25f).coerceAtLeast(0.4f)

            fun addIfFree(id: String, at: Float, pitch: Float = 1.0f) {
                val clamped = at.coerceIn(0.05f, maxSec)
                if (cues.none { kotlin.math.abs(it.atSec - clamped) < 0.5f }) {
                    cues += SfxCueSpec(sfxId = id, atSec = clamped, pitchScale = pitch)
                }
            }

            // Match beat descriptions to iconic SFX when sparse
            for (beat in storyboard.sceneBeats) {
                val text = "${beat.visualAction} ${beat.vfxHint}".lowercase()
                val mid = ((beat.startSec + beat.endSec) * 0.5f)
                when {
                    text.contains("ব্রেক") || text.contains("screech") || text.contains("brake") ->
                        addIfFree("screech", beat.startSec + 0.5f)
                    text.contains("ক্যালকুলেটর") || text.contains("টাইপ") || text.contains("calculat") || text.contains("type") ->
                        addIfFree("typing_zip", beat.startSec + 0.25f)
                    text.contains("ধোঁয়া") || text.contains("ধোঁয়া") || text.contains("smoke") || text.contains("বিস্ফোরণ") ->
                        addIfFree("explosion", mid, 1.15f)
                    text.contains("চমক") || text.contains("বড়") || text.contains("বড়") || text.contains("shock") ->
                        addIfFree("vine_boom", beat.startSec + 0.3f)
                    text.contains("মুরগি") || text.contains("chicken") ->
                        addIfFree("chicken", mid)
                    text.contains("বিকাশ") || text.contains("ক্যাশ") || text.contains("টাকা") || text.contains("cash") ->
                        addIfFree("cash_register", mid)
                    text.contains("হাততালি") || text.contains("হাসি") || text.contains("funny") ->
                        addIfFree("giggle", beat.endSec - 0.6f)
                }
            }

            // Add comedic punctuation after dialogue turns if timeline still needs energy
            for (turn in dialogueTurns) {
                addIfFree("pop", (turn.startSec - 0.12f).coerceAtLeast(0.05f), 1.08f)
            }
            if (cues.size < 3) {
                val combined = "$prompt $jsCode".lowercase()
                addIfFree("whoosh", 0.25f)
                if (combined.contains("বিকাশ") || combined.contains("দোকান")) {
                    addIfFree("ding_dong", (durationSec * 0.72f))
                }
                addIfFree("rimshot", (durationSec - 1.1f).coerceAtLeast(0.8f))
            }
            return cues.sortedBy { it.atSec }
        }

        fun buildDialoguesJson(
            turns: List<DialogueTurnInfo>,
            fallbackLines: List<DialogueLineSpec>,
            durationSec: Int
        ): String {
            val entries: List<Map<String, Any>> = if (turns.isNotEmpty()) {
                turns.map { t ->
                    mapOf(
                        "speakerId" to t.speakerId,
                        "speakerName" to t.speakerNameBn,
                        "text" to t.text,
                        "startSec" to t.startSec,
                        "endSec" to t.endSec
                    )
                }
            } else if (fallbackLines.isNotEmpty()) {
                var cursor = 0.25f
                fallbackLines.map { line ->
                    val start = line.targetStartSec?.coerceIn(0f, (durationSec - 0.8f).coerceAtLeast(0f)) ?: cursor
                    val estDur = (1.6f + line.text.length * 0.045f).coerceIn(1.8f, 4.2f)
                    val end = (start + estDur).coerceAtMost(durationSec.toFloat())
                    cursor = end + 0.25f
                    mapOf(
                        "speakerId" to line.speakerId,
                        "speakerName" to line.speakerNameBn,
                        "text" to line.text,
                        "startSec" to start,
                        "endSec" to end
                    )
                }
            } else {
                emptyList()
            }
            return listMapAdapter.toJson(entries)
        }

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
                TARGET VIDEO SPEC (STRICT):
                - Canvas Dimensions: W = ${aspectSpec.widthPx}, H = ${aspectSpec.heightPx}
                - Aspect Ratio: ${aspectSpec.label}
                - Framing Guide: $orientationGuide
                - Total Duration: $durationSec seconds (t runs from 0.0 to $durationSec.0)
                - On-screen Text Language Guidance: ${outputLanguage.promptInstruction}

                CODING CONTRACT FOR `jsCode`:
                1. Define `function renderFrame(ctx, W, H, t, duration) { ... }` deterministically.
                2. Built-in helpers: `clamp`, `lerp`, `smoothstep`, `easeInOut`, `easeOutBack`, `seededRand`, `drawRoundedRect`, `drawBoldText`, `drawSpeechBubble`, `drawSubtitleBar`, `drawComicBurst`, `drawSweatDrop`, `drawSmokePuff`, `drawLightBulb`, `drawBouncingArrow`, `getSpeakerSpeech`, `getActiveDialogue`, `drawCartoonMouth`.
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
                val rawJsonText = extractResponseText(rawResponse) ?: return null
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
            lipSyncFramesJson: String = "{}",
            dialoguesJson: String = "[]"
        ): String {
            val w = aspectSpec.widthPx
            val h = aspectSpec.heightPx
            val safeDuration = durationSec.coerceIn(
                CartoonVideoSpecResolver.MIN_DURATION_SEC,
                CartoonVideoSpecResolver.MAX_DURATION_SEC
            )
            val safeJs = jsCode.replace("</script", "<\\/script", ignoreCase = true)
            val safeLipSync = lipSyncFramesJson.replace("</script", "<\\/script", ignoreCase = true)
            val safeDialogues = dialoguesJson.replace("</script", "<\\/script", ignoreCase = true)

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
  var DIALOGUES = $safeDialogues;
  window.__AYESHA_LIPSYNC__ = LIPSYNC;
  window.__AYESHA_DIALOGUES__ = DIALOGUES;
  window.__ayeshaCompileError = null;
  window.__ayeshaLastErr = null;
  var _ayeshaCaptionDrawn = false;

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
  function getSpeakerViseme(speakerId, t) {
    var open = getSpeakerSpeech(speakerId, t);
    if (open < 0.08) {
      return { open: 0, shape: 0, active: false };
    }
    var shape = 2;
    if (LIPSYNC && LIPSYNC.vis && LIPSYNC.fps) {
      var frame = clamp(Math.floor(t * LIPSYNC.fps), 0, LIPSYNC.vis.length - 1);
      shape = LIPSYNC.vis[frame] || 2;
    } else {
      shape = open >= 0.56 ? 3 : (open >= 0.28 ? 2 : 1);
    }
    return { open: open, shape: shape, active: true };
  }
  function getActiveDialogue(t) {
    if (!DIALOGUES || !DIALOGUES.length) return null;
    for (var i = 0; i < DIALOGUES.length; i++) {
      var d = DIALOGUES[i];
      if (t >= d.startSec && t <= d.endSec) return d;
    }
    return null;
  }
  function drawBoldText(c, text, x, y, fontPx, fillColor, strokeColor, lineW) {
    if (!text) return;
    c.save();
    var px = Math.max(12, Math.round(fontPx || 24));
    c.font = '800 ' + px + 'px sans-serif';
    c.textAlign = 'center';
    c.textBaseline = 'middle';
    c.lineJoin = 'round';
    c.lineCap = 'round';
    c.fillStyle = 'rgba(0,0,0,0.32)';
    c.fillText(String(text), x + 2, y + 3);
    c.strokeStyle = strokeColor || '#1E1B18';
    c.lineWidth = Math.max(3, lineW || Math.round(px * 0.22));
    c.strokeText(String(text), x, y);
    c.fillStyle = fillColor || '#FFFFFF';
    c.fillText(String(text), x, y);
    c.restore();
  }
  function drawComicBurst(c, x, y, outerR, innerR, points, fillColor, strokeColor) {
    var pts = Math.max(5, points || 10);
    var oR = Math.max(4, outerR || 40);
    var iR = Math.max(2, innerR || oR * 0.55);
    c.save();
    c.beginPath();
    for (var i = 0; i < pts * 2; i++) {
      var rad = (i % 2 === 0) ? oR : iR;
      var ang = (i * Math.PI) / pts - Math.PI / 2;
      var px = x + Math.cos(ang) * rad;
      var py = y + Math.sin(ang) * rad;
      if (i === 0) c.moveTo(px, py); else c.lineTo(px, py);
    }
    c.closePath();
    c.fillStyle = fillColor || '#FACC15';
    c.fill();
    c.strokeStyle = strokeColor || '#1E1B18';
    c.lineWidth = Math.max(2.5, oR * 0.08);
    c.lineJoin = 'round';
    c.stroke();
    c.restore();
  }
  function drawSweatDrop(c, x, y, size) {
    var s = Math.max(6, size || 16);
    c.save();
    c.translate(x, y);
    c.beginPath();
    c.moveTo(0, -s);
    c.quadraticCurveTo(s * 0.72, s * 0.1, 0, s * 0.72);
    c.quadraticCurveTo(-s * 0.72, s * 0.1, 0, -s);
    c.closePath();
    c.fillStyle = '#38BDF8';
    c.fill();
    c.strokeStyle = '#1E1B18';
    c.lineWidth = Math.max(2, s * 0.16);
    c.stroke();
    c.fillStyle = '#E0F2FE';
    c.beginPath();
    c.arc(-s * 0.16, s * 0.1, Math.max(1.2, s * 0.16), 0, Math.PI * 2);
    c.fill();
    c.restore();
  }
  function drawSmokePuff(c, x, y, scale, progress, color) {
    var p = clamp(progress || 0, 0, 1);
    var s = Math.max(0.3, scale || 1) * (0.65 + p * 0.9);
    c.save();
    c.globalAlpha = clamp(1 - p, 0, 0.92);
    c.translate(x, y - p * 38);
    c.scale(s, s);
    c.fillStyle = color || '#E2E8F0';
    c.strokeStyle = '#1E1B18';
    c.lineWidth = 2.4;
    var puffs = [[-12, 4, 13], [12, 5, 12], [0, -6, 15], [0, 8, 13]];
    for (var i = 0; i < puffs.length; i++) {
      c.beginPath();
      c.arc(puffs[i][0], puffs[i][1], puffs[i][2], 0, Math.PI * 2);
      c.fill();
      c.stroke();
    }
    c.restore();
  }
  function drawLightBulb(c, x, y, size, lit, burst) {
    var s = Math.max(10, size || 22);
    c.save();
    c.translate(x, y);
    if (lit && burst) {
      c.strokeStyle = '#FACC15';
      c.lineWidth = Math.max(2, s * 0.14);
      for (var i = 0; i < 6; i++) {
        var a = -Math.PI * 0.85 + i * (Math.PI * 0.34);
        c.beginPath();
        c.moveTo(Math.cos(a) * s * 1.15, Math.sin(a) * s * 1.15);
        c.lineTo(Math.cos(a) * s * 1.65, Math.sin(a) * s * 1.65);
        c.stroke();
      }
    }
    c.fillStyle = lit ? '#FDE047' : '#CBD5E1';
    c.strokeStyle = '#1E1B18';
    c.lineWidth = Math.max(2, s * 0.14);
    c.beginPath();
    c.arc(0, -s * 0.18, s * 0.72, Math.PI * 0.78, Math.PI * 0.22, false);
    c.lineTo(s * 0.32, s * 0.52);
    c.lineTo(-s * 0.32, s * 0.52);
    c.closePath();
    c.fill();
    c.stroke();
    c.fillStyle = '#64748B';
    drawRoundedRect(c, -s * 0.3, s * 0.52, s * 0.6, s * 0.3, 3);
    c.fill();
    c.stroke();
    c.restore();
  }
  function drawBouncingArrow(c, x, y, size, t) {
    var s = Math.max(10, size || 22);
    var bob = Math.sin((t || 0) * 7.5) * (s * 0.28);
    c.save();
    c.translate(x, y + bob);
    c.fillStyle = '#EF4444';
    c.strokeStyle = '#1E1B18';
    c.lineWidth = Math.max(2.2, s * 0.14);
    c.lineJoin = 'round';
    c.beginPath();
    c.moveTo(-s * 0.28, -s * 0.9);
    c.lineTo(s * 0.28, -s * 0.9);
    c.lineTo(s * 0.28, -s * 0.1);
    c.lineTo(s * 0.72, -s * 0.1);
    c.lineTo(0, s * 0.8);
    c.lineTo(-s * 0.72, -s * 0.1);
    c.lineTo(-s * 0.28, -s * 0.1);
    c.closePath();
    c.fill();
    c.stroke();
    c.restore();
  }
  function drawVectorEye(c, x, y, r, lookX, lookY, blinkP, mood) {
    var rad = Math.max(4, r || 12);
    var lx = clamp(lookX || 0, -1, 1);
    var ly = clamp(lookY || 0, -1, 1);
    var blink = clamp(blinkP || 0, 0, 1);
    c.save();
    c.translate(x, y);
    if (mood === 'happy') {
      c.strokeStyle = '#1E1B18';
      c.lineWidth = Math.max(2.4, rad * 0.24);
      c.lineCap = 'round';
      c.beginPath();
      c.arc(0, rad * 0.15, rad * 0.8, Math.PI * 1.15, Math.PI * 1.85);
      c.stroke();
      c.restore();
      return;
    }
    if (blink > 0.72) {
      c.strokeStyle = '#1E1B18';
      c.lineWidth = Math.max(2.2, rad * 0.22);
      c.lineCap = 'round';
      c.beginPath();
      c.moveTo(-rad * 0.9, 0);
      c.quadraticCurveTo(0, rad * 0.35, rad * 0.9, 0);
      c.stroke();
      c.restore();
      return;
    }
    var rx = mood === 'wide' ? rad * 1.25 : rad;
    var ry = mood === 'wide' ? rad * 1.32 : rad * (1 - blink * 0.75);
    c.fillStyle = '#FFFFFF';
    c.strokeStyle = '#1E1B18';
    c.lineWidth = Math.max(2, rad * 0.18);
    c.beginPath();
    c.ellipse(0, 0, Math.max(1, rx), Math.max(1, ry), 0, 0, Math.PI * 2);
    c.fill();
    c.stroke();
    if (mood === 'dizzy') {
      c.strokeStyle = '#1E1B18';
      c.lineWidth = Math.max(1.8, rad * 0.15);
      c.beginPath();
      for (var a = 0; a < Math.PI * 4.5; a += 0.35) {
        var sr = (a / (Math.PI * 4.5)) * rad * 0.65;
        var sx = Math.cos(a) * sr;
        var sy = Math.sin(a) * sr;
        if (a === 0) c.moveTo(sx, sy); else c.lineTo(sx, sy);
      }
      c.stroke();
    } else {
      var pr = mood === 'wide' ? rad * 0.3 : rad * 0.44;
      var px = lx * rad * 0.34;
      var py = ly * rad * 0.3;
      c.fillStyle = '#1E1B18';
      c.beginPath();
      c.arc(px, py, Math.max(1, pr), 0, Math.PI * 2);
      c.fill();
      c.fillStyle = '#FFFFFF';
      c.beginPath();
      c.arc(px - pr * 0.35, py - pr * 0.35, Math.max(0.8, pr * 0.34), 0, Math.PI * 2);
      c.fill();
    }
    if (mood === 'angry') {
      c.strokeStyle = '#1E1B18';
      c.lineWidth = Math.max(2.5, rad * 0.24);
      c.lineCap = 'round';
      c.beginPath();
      c.moveTo(-rx * 0.9, -ry * 0.95);
      c.lineTo(rx * 0.9, -ry * 0.55);
      c.stroke();
    }
    c.restore();
  }
  function drawJointedLimb(c, x1, y1, x2, y2, thickness, fillColor, strokeColor) {
    var w = Math.max(4, thickness || 12);
    c.save();
    c.lineCap = 'round';
    c.lineJoin = 'round';
    c.strokeStyle = strokeColor || '#1E1B18';
    c.lineWidth = w + Math.max(4, w * 0.35);
    c.beginPath();
    c.moveTo(x1, y1);
    c.lineTo(x2, y2);
    c.stroke();
    c.strokeStyle = fillColor || '#FBBF24';
    c.lineWidth = w;
    c.beginPath();
    c.moveTo(x1, y1);
    c.lineTo(x2, y2);
    c.stroke();
    c.restore();
  }
  function drawCartoonMouth(c, x, y, r, mouthOpen, visemeShape) {
    var rad = Math.max(4, r || 10);
    var open = clamp(mouthOpen || 0, 0, 1);
    var shape = (typeof visemeShape === 'number')
      ? visemeShape
      : (open < 0.08 ? 0 : (open >= 0.56 ? 3 : (open >= 0.28 ? 2 : 1)));
    c.save();
    if (open < 0.08 || shape === 0) {
      c.strokeStyle = '#1E1B18';
      c.lineWidth = Math.max(2.2, rad * 0.22);
      c.lineCap = 'round';
      c.beginPath();
      c.arc(x, y - rad * 0.1, rad * 0.72, 0.16 * Math.PI, 0.84 * Math.PI);
      c.stroke();
    } else if (shape === 1) {
      // Rounded 'O/U' vowel viseme
      var rx = rad * (0.42 + open * 0.22);
      var ry = rad * (0.48 + open * 0.34);
      c.fillStyle = '#7f1d1d';
      c.strokeStyle = '#1E1B18';
      c.lineWidth = Math.max(2, rad * 0.19);
      c.beginPath();
      c.ellipse(x, y + ry * 0.1, rx, ry, 0, 0, Math.PI * 2);
      c.fill();
      c.stroke();
      c.fillStyle = '#fb7185';
      c.beginPath();
      c.ellipse(x, y + ry * 0.45, rx * 0.48, ry * 0.28, 0, 0, Math.PI * 2);
      c.fill();
    } else if (shape === 2) {
      // Wide 'E/I' smile mouth with crisp upper/lower teeth bar
      var mw = rad * (0.95 + open * 0.2);
      var mh = rad * (0.34 + open * 0.36);
      c.fillStyle = '#7f1d1d';
      c.strokeStyle = '#1E1B18';
      c.lineWidth = Math.max(2, rad * 0.18);
      drawRoundedRect(c, x - mw, y - mh * 0.35, mw * 2, mh * 1.4, mh * 0.55);
      c.fill();
      c.fillStyle = '#ffffff';
      c.fillRect(x - mw * 0.78, y - mh * 0.3, mw * 1.56, mh * 0.42);
      c.fillRect(x - mw * 0.66, y + mh * 0.62, mw * 1.32, mh * 0.32);
      drawRoundedRect(c, x - mw, y - mh * 0.35, mw * 2, mh * 1.4, mh * 0.55);
      c.stroke();
    } else {
      // Big open 'A/AA' expressive cartoon mouth
      var amh = rad * (0.38 + open * 0.78);
      var amw = rad * (0.82 + open * 0.18);
      c.fillStyle = '#7f1d1d';
      c.strokeStyle = '#1E1B18';
      c.lineWidth = Math.max(2, rad * 0.18);
      c.beginPath();
      c.ellipse(x, y + amh * 0.15, amw, amh, 0, 0, Math.PI * 2);
      c.fill();
      c.stroke();
      c.fillStyle = '#fb7185';
      c.beginPath();
      c.ellipse(x, y + amh * 0.5, amw * 0.56, amh * 0.34, 0, 0, Math.PI * 2);
      c.fill();
      c.fillStyle = '#ffffff';
      c.fillRect(x - amw * 0.58, y - amh * 0.64, amw * 1.16, amh * 0.28);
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
    _ayeshaCaptionDrawn = true;
    c.save();
    var fontPx = Math.max(16, Math.round(Math.min(W, H) * 0.042));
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
    c.fillStyle = bgColor || 'rgba(255,253,245,0.97)';
    c.strokeStyle = '#1E1B18';
    c.lineWidth = 3;
    drawRoundedRect(c, bx, by, boxW, boxH, 16);
    c.fill();
    c.stroke();
    c.fillStyle = textColor || '#1E1B18';
    c.textAlign = 'center';
    c.textBaseline = 'middle';
    for (var j = 0; j < lines.length; j++) {
      c.fillText(lines[j], bx + boxW / 2, by + 11 + (j + 0.5) * lineH);
    }
    c.restore();
  }
  function drawSubtitleBar(c, text, speakerName) {
    if (!text) return;
    _ayeshaCaptionDrawn = true;
    c.save();
    var minDim = Math.min(W, H);
    var fontPx = Math.max(15, Math.round(minDim * 0.04));
    c.font = '800 ' + fontPx + 'px sans-serif';
    var maxBoxW = W * 0.88;
    var usableW = maxBoxW - 32;
    var words = String(text).split(' ');
    var lines = [];
    var cur = '';
    for (var i = 0; i < words.length; i++) {
      var cand = cur ? cur + ' ' + words[i] : words[i];
      if (c.measureText(cand).width > usableW && cur) {
        lines.push(cur);
        cur = words[i];
      } else {
        cur = cand;
      }
    }
    if (cur) lines.push(cur);
    if (lines.length > 3) lines = lines.slice(0, 3);
    var lineH = fontPx * 1.32;
    var boxH = lines.length * lineH + 20;
    var bx = (W - maxBoxW) / 2;
    var by = H - boxH - Math.max(18, H * 0.045);

    c.fillStyle = 'rgba(255, 253, 245, 0.96)';
    c.strokeStyle = '#1E1B18';
    c.lineWidth = 3.2;
    drawRoundedRect(c, bx, by, maxBoxW, boxH, 16);
    c.fill();
    c.stroke();

    if (speakerName) {
      var badgePx = Math.max(12, Math.round(fontPx * 0.72));
      c.font = '800 ' + badgePx + 'px sans-serif';
      var bw = Math.min(maxBoxW * 0.6, c.measureText(speakerName).width + 20);
      var bh = badgePx + 10;
      c.fillStyle = '#FACC15';
      drawRoundedRect(c, bx + 12, by - bh * 0.65, bw, bh, 9);
      c.fill();
      c.stroke();
      c.fillStyle = '#1E1B18';
      c.textAlign = 'center';
      c.textBaseline = 'middle';
      c.fillText(speakerName, bx + 12 + bw / 2, by - bh * 0.15);
    }

    c.font = '800 ' + fontPx + 'px sans-serif';
    c.fillStyle = '#1E1B18';
    c.textAlign = 'center';
    c.textBaseline = 'middle';
    for (var j = 0; j < lines.length; j++) {
      c.fillText(lines[j], W / 2, by + 10 + (j + 0.5) * lineH);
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
      _ayeshaCaptionDrawn = false;
      var clampedSec = clamp(sec, 0, DURATION);
      try {
        if (window.__ayeshaCompileError) {
          throw new Error(window.__ayeshaCompileError);
        }
        if (typeof renderFrame === 'function') {
          renderFrame(ctx, W, H, clampedSec, DURATION);
          if (!_ayeshaCaptionDrawn) {
            var activeDlg = getActiveDialogue(clampedSec);
            if (activeDlg) {
              drawSubtitleBar(ctx, activeDlg.text, activeDlg.speakerName);
            }
          }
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
    window.__ayeshaSyncAudioTime = function(audioSec) {
      if (paused || typeof audioSec !== 'number' || !isFinite(audioSec)) return;
      var target = ((audioSec % DURATION) + DURATION) % DURATION;
      var diff = Math.abs(target - currentT);
      if (diff > DURATION * 0.5) diff = DURATION - diff;
      if (diff > 0.045) {
        currentT = target;
        lastTs = null;
        renderSafe(currentT);
      }
    };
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

        private fun extractResponseText(rawResponse: String): String? {
            val root = mapAdapter.fromJson(rawResponse) ?: return null
            val candidates = root["candidates"] as? List<*> ?: return null
            val first = candidates.firstOrNull() as? Map<*, *> ?: return null
            val content = first["content"] as? Map<*, *> ?: return null
            val parts = content["parts"] as? List<*> ?: return null
            return parts.filter { (it as? Map<*, *>)?.get("thought") != true }
                .ifEmpty { parts }
                .mapNotNull { (it as? Map<*, *>)?.get("text") as? String }
                .joinToString("")
                .trim()
                .takeIf { it.isNotEmpty() }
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
