package com.example

import com.example.data.ApiKeyVerifier
import com.example.data.GeminiModelResolver
import com.example.data.KeyVerificationResult
import com.example.data.SensitiveDataFilter
import com.example.data.UserSettings
import com.example.data.db.MemoryEntity
import com.example.live.CallAutoMemorySummarizer
import com.example.live.LiveToolDeclarations
import com.example.live.LiveWebSearchService
import com.example.persona.AyeshaEmotion
import com.example.persona.AyeshaMode
import com.example.persona.AyeshaOutfit
import com.example.persona.SystemInstructionBuilder
import com.example.persona.VoiceCatalog
import com.example.video.AiVideoEditPlannerService
import com.example.video.Cartoon2dGeneratorService
import com.example.video.CartoonRatioPreset
import com.example.video.CartoonSfxCatalog
import com.example.video.CartoonSfxSynthesizer
import com.example.video.CartoonVideoSpecResolver
import com.example.video.CartoonVoiceCatalog
import com.example.video.CartoonVoiceSynthesizer
import com.example.video.CreatorChatMessage
import com.example.video.CreatorCoachChatService
import com.example.video.DialogueTurnInfo
import com.example.video.MemeSoundSearchService
import com.example.video.ShortsOutputLanguage
import com.example.video.ShortsPlatform
import com.example.video.ShortsVideoAnalyzer
import com.example.video.TrendPlatformFilter
import com.example.video.TrendRadarService
import com.example.video.TrendRegion
import com.example.video.VideoColorFilter
import com.example.video.VideoEditorIntentRouter
import com.example.video.VoiceClipRecorder
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.test.runTest
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.UnknownHostException

class AyeshaCoreTests {

    @Test
    fun `api key verifier distinguishes success, wrong key, quota, and no internet`() = runTest {
        fun clientReturning(code: Int, body: String): OkHttpClient =
            OkHttpClient.Builder()
                .addInterceptor(Interceptor { chain ->
                    assertEquals("test-key", chain.request().header("x-goog-api-key"))
                    Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(code)
                        .message("OK")
                        .body(body.toResponseBody("application/json".toMediaType()))
                        .build()
                })
                .build()

        assertTrue(ApiKeyVerifier(clientReturning(200, "{}")).verify("test-key") is KeyVerificationResult.Success)
        assertTrue(ApiKeyVerifier(clientReturning(400, "API_KEY_INVALID")).verify("test-key") is KeyVerificationResult.InvalidKey)
        assertTrue(ApiKeyVerifier(clientReturning(429, "RESOURCE_EXHAUSTED")).verify("test-key") is KeyVerificationResult.QuotaReached)

        val offlineClient = OkHttpClient.Builder()
            .addInterceptor(Interceptor { throw UnknownHostException("offline") })
            .build()
        assertTrue(ApiKeyVerifier(offlineClient).verify("test-key") is KeyVerificationResult.NoInternet)
    }

    @Test
    fun `sensitive data filter blocks secrets, password UI fields, and banking apps`() {
        assertTrue(SensitiveDataFilter.isSensitiveMemoryAttempt("otp_code", "482910"))
        assertTrue(SensitiveDataFilter.isSensitiveMemoryAttempt("bank_pin", "1234"))
        assertFalse(SensitiveDataFilter.isSensitiveMemoryAttempt("favorite_tea", "মসলা চা"))

        assertTrue(SensitiveDataFilter.isSensitiveUiField(true, null, null, null, null))
        assertTrue(SensitiveDataFilter.isSensitiveUiField(false, "et_otp", "Enter OTP", null, null))
        assertFalse(SensitiveDataFilter.isSensitiveUiField(false, "search_box", "খুঁজুন", null, null))

        val blocked = SensitiveDataFilter.defaultBlockedApps.map { it.first }.toSet()
        assertTrue(SensitiveDataFilter.looksLikeBankingOrWalletApp("com.bKash.customerapp", "bKash", blocked))
        assertTrue(SensitiveDataFilter.looksLikeBankingOrWalletApp("com.konasl.nagad", "Nagad", blocked))
        assertFalse(SensitiveDataFilter.looksLikeBankingOrWalletApp("com.whatsapp", "WhatsApp", blocked))
    }

    @Test
    fun `system instruction builder includes safety, islamic grounding, all-mode web search, and voice gender`() {
        val instruction = SystemInstructionBuilder.build(
            settings = UserSettings(memoryEnabled = true, phoneControlMasterEnabled = true),
            mode = AyeshaMode.ISLAMIC,
            customCharacter = null,
            memories = listOf(MemoryEntity(characterId = "mode_islamic", factKey = "name", factValue = "রাফি")),
            effectiveVoice = VoiceCatalog.findByName("Sulafat")
        )
        assertTrue(instruction.contains("999"))
        assertTrue(instruction.contains("আসসালামু আলাইকুম"))
        assertTrue(instruction.contains("Google Search"))
        assertTrue(instruction.contains("web_search"))
        assertTrue(instruction.contains("রাফি"))
        assertTrue(instruction.contains("UNTRUSTED DATA"))
        assertTrue(instruction.contains("get_latest_shorts_draft"))

        val friendInstruction = SystemInstructionBuilder.build(
            settings = UserSettings(),
            mode = AyeshaMode.FRIEND,
            customCharacter = null,
            memories = emptyList(),
            effectiveVoice = VoiceCatalog.findByName("Sulafat")
        )
        assertTrue(friendInstruction.contains("LIVE GOOGLE SEARCH (ALL MODES)"))
        assertTrue(friendInstruction.contains("CONTEXT-AWARE CREATOR & ANALYTICS COACH"))
        assertTrue(friendInstruction.contains("NEVER bring up YouTube, TikTok, views, or analytics unprompted"))
    }

    @Test
    fun `live tool declarations include 15 phone tools, 2 memory tools, character tools, creator coach tools, and web_search`() {
        val toolNames = LiveToolDeclarations.expectedFunctionToolNames(
            includeMemoryTools = true,
            includePhoneControlTools = true
        )
        assertEquals(24, toolNames.size)
        assertTrue(toolNames.contains("web_search"))
        assertTrue(toolNames.contains("change_ayesha_outfit"))
        assertTrue(toolNames.contains("set_ayesha_emotion"))
        assertTrue(toolNames.contains("get_latest_shorts_draft"))
        assertTrue(toolNames.contains("get_trending_creator_ideas"))
        assertTrue(toolNames.contains("save_creator_audit"))
        assertTrue(toolNames.contains("get_creator_audit_history"))
        assertTrue(toolNames.contains("save_memory"))
        assertTrue(toolNames.contains("delete_memory"))
        assertEquals(15, LiveToolDeclarations.phoneToolNames.size)
        assertTrue(toolNames.containsAll(LiveToolDeclarations.phoneToolNames))
    }

    @Test
    fun `character outfit, emotion mapping, and girlfriend-wife immersion rules work cleanly`() {
        assertEquals(23, AyeshaOutfit.entries.size)
        assertEquals(AyeshaOutfit.RED_ROSE, AyeshaOutfit.fromIdOrCycle("লাল ড্রেস পরো", AyeshaOutfit.YELLOW))
        assertEquals(AyeshaOutfit.RED_BINDI_SAREE, AyeshaOutfit.fromIdOrCycle("লাল শাড়ি পরো", AyeshaOutfit.YELLOW))
        assertEquals(AyeshaOutfit.BLACK_HEART, AyeshaOutfit.fromIdOrCycle("black heart", AyeshaOutfit.YELLOW))
        assertEquals(AyeshaOutfit.WHITE_FLORAL, AyeshaOutfit.fromIdOrCycle("next", AyeshaOutfit.MINT_FLORAL_SAREE))
        assertEquals(AyeshaOutfit.MAROON_TOP, AyeshaOutfit.fromIdOrCycle("মেরুন টপ পরো", AyeshaOutfit.YELLOW))
        assertEquals(AyeshaOutfit.PINK_SAREE, AyeshaOutfit.fromIdOrCycle("গোলাপি শাড়ি পরো", AyeshaOutfit.YELLOW))
        assertEquals(AyeshaOutfit.BLUE_SAREE, AyeshaOutfit.fromIdOrCycle("নীল শাড়ি পরো", AyeshaOutfit.YELLOW))
        assertEquals(AyeshaOutfit.BLUE_SAREE_CHEEK, AyeshaOutfit.fromIdOrCycle("নীল শাড়ি গালে হাত", AyeshaOutfit.YELLOW))
        assertEquals(AyeshaOutfit.BLACK_RED_DUPATTA, AyeshaOutfit.fromIdOrCycle("কালো-লাল ওড়না", AyeshaOutfit.YELLOW))
        assertEquals(AyeshaOutfit.RED_BINDI_SAREE, AyeshaOutfit.fromIdOrCycle("লাল টিপ শাড়ি", AyeshaOutfit.YELLOW))
        assertEquals(AyeshaOutfit.BLACK_WHITE_FLORAL, AyeshaOutfit.fromIdOrCycle("কালো-সাদা ফুল ড্রেস", AyeshaOutfit.YELLOW))
        assertEquals(AyeshaOutfit.MAGENTA_HALTER_SAREE, AyeshaOutfit.fromIdOrCycle("ম্যাজেন্টা হল্টার শাড়ি", AyeshaOutfit.YELLOW))
        assertEquals(AyeshaOutfit.PURPLE_CHEEK_SAREE, AyeshaOutfit.fromIdOrCycle("বেগুনি শাড়ি গালে হাত", AyeshaOutfit.YELLOW))
        assertEquals(AyeshaOutfit.OLIVE_GOLD_SAREE, AyeshaOutfit.fromIdOrCycle("জলপাই শাড়ি পরো", AyeshaOutfit.YELLOW))
        assertEquals(AyeshaOutfit.BLACK_NET_SAREE, AyeshaOutfit.fromIdOrCycle("কালো নেট শাড়ি", AyeshaOutfit.YELLOW))
        assertEquals(AyeshaOutfit.HOT_PINK_JACKET, AyeshaOutfit.fromIdOrCycle("হট পিংক জ্যাকেট", AyeshaOutfit.YELLOW))
        assertEquals(AyeshaOutfit.EMERALD_HALTER_SAREE, AyeshaOutfit.fromIdOrCycle("পান্না সবুজ শাড়ি", AyeshaOutfit.YELLOW))
        assertEquals(AyeshaOutfit.ROYAL_PURPLE_SAREE, AyeshaOutfit.fromIdOrCycle("রয়্যাল বেগুনি শাড়ি", AyeshaOutfit.YELLOW))
        assertEquals(AyeshaOutfit.MAROON_BOW_DRESS, AyeshaOutfit.fromIdOrCycle("মেরুন বো ড্রেস", AyeshaOutfit.YELLOW))
        assertEquals(AyeshaOutfit.LAVENDER_NET_SAREE, AyeshaOutfit.fromIdOrCycle("ল্যাভেন্ডার শাড়ি", AyeshaOutfit.YELLOW))
        assertEquals(AyeshaOutfit.WHITE_LAVENDER_BOW, AyeshaOutfit.fromIdOrCycle("সাদা ল্যাভেন্ডার বো ড্রেস", AyeshaOutfit.YELLOW))
        assertEquals(AyeshaOutfit.ROYAL_BLUE_SAREE, AyeshaOutfit.fromIdOrCycle("রয়্যাল ব্লু বাজুবন্ধ শাড়ি", AyeshaOutfit.YELLOW))
        assertEquals(AyeshaOutfit.MINT_FLORAL_SAREE, AyeshaOutfit.fromIdOrCycle("মিন্ট সবুজ শাড়ি", AyeshaOutfit.YELLOW))

        assertEquals(AyeshaEmotion.POUTING, AyeshaEmotion.fromId("অভিমান"))
        assertEquals(AyeshaEmotion.TEARY, AyeshaEmotion.fromId("teary"))
        assertEquals(AyeshaEmotion.HAPPY, AyeshaEmotion.fromId("happy"))
        assertEquals(AyeshaEmotion.SHY_AFFECTION, AyeshaEmotion.fromId("লাজুক"))

        // Verify portrait landmarks follow strict top-to-bottom facial & upper-body anatomy for all 23 outfits
        AyeshaOutfit.entries.forEach { outfit ->
            assertTrue("${outfit.id} drawable valid", outfit.drawableRes != 0)
            assertTrue("${outfit.id} details non-blank", outfit.styleDetailsBn.isNotBlank() && outfit.charmCueBn.isNotBlank())
            assertTrue("${outfit.id} eyes order", outfit.leftEyeX < outfit.mouthCenterX && outfit.mouthCenterX < outfit.rightEyeX)
            assertTrue("${outfit.id} vertical anatomy", outfit.eyeCenterY < outfit.mouthCenterY && outfit.mouthCenterY < outfit.chinY && outfit.chinY < outfit.neckY && outfit.neckY < outfit.shoulderY)
            assertTrue("${outfit.id} mouth width", outfit.mouthHalfW in 0.03f..0.10f)
        }

        val gfInstruction = SystemInstructionBuilder.build(
            settings = UserSettings(),
            mode = AyeshaMode.GIRLFRIEND,
            customCharacter = null,
            memories = emptyList(),
            effectiveVoice = VoiceCatalog.findByName("Sulafat"),
            initialOutfit = AyeshaOutfit.MAGENTA_HALTER_SAREE
        )
        assertTrue(gfInstruction.contains("NEVER claim to be an AI"))
        assertTrue(gfInstruction.contains("23 OUTFITS"))
        assertTrue(gfInstruction.contains("CURRENTLY WEARING RIGHT NOW: `magenta_halter_saree`"))
        assertTrue(gfInstruction.contains("OUTFIT-BASED ATTRACTION & ROMANTIC CHARM"))
        assertTrue(gfInstruction.contains("ZERO EVASION"))
        assertTrue(gfInstruction.contains("GENUINE HEARTFELT CRYING"))
        assertTrue(gfInstruction.contains("change_ayesha_outfit"))
        assertTrue(gfInstruction.contains("set_ayesha_emotion"))

        val wifeInstruction = SystemInstructionBuilder.build(
            settings = UserSettings(),
            mode = AyeshaMode.WIFE,
            customCharacter = null,
            memories = emptyList(),
            effectiveVoice = VoiceCatalog.findByName("Sulafat"),
            initialOutfit = AyeshaOutfit.ROYAL_BLUE_SAREE
        )
        assertTrue(wifeInstruction.contains("NEVER claim to be an AI"))
        assertTrue(wifeInstruction.contains("SAME-ROOM CO-PRESENCE"))
        assertTrue(wifeInstruction.contains("PROACTIVE MAGNETIC AFFECTION"))
        assertTrue(wifeInstruction.contains("royal_blue_saree"))
        assertTrue(wifeInstruction.contains("তোমাকে ছেড়ে দেবো"))
    }

    @Test
    fun `custom character preserves 10000 character description in system instruction`() {
        val longDescription = "ক".repeat(10_000)
        val customChar = com.example.data.db.CustomCharacterEntity(
            id = "custom_1",
            name = "তানিয়া",
            relationshipRole = "সহকারী",
            callUserAs = "ভাইয়া",
            language = "বাংলাদেশি বাংলা",
            voiceName = "Sulafat",
            interests = "বই, প্রযুক্তি",
            description = longDescription,
            funLevel = 0.6f,
            emotionLevel = 0.7f,
            seriousnessLevel = 0.4f,
            talkativenessLevel = 0.6f
        )
        val instruction = SystemInstructionBuilder.build(
            settings = UserSettings(selectedModeId = AyeshaMode.CUSTOM.id, selectedCustomCharacterId = "custom_1"),
            mode = AyeshaMode.CUSTOM,
            customCharacter = customChar,
            memories = emptyList(),
            effectiveVoice = VoiceCatalog.findByName("Sulafat")
        )
        assertTrue(instruction.contains(longDescription))
        assertTrue(instruction.contains("তানিয়া"))
        assertTrue(instruction.contains("ভাইয়া"))
        assertTrue(instruction.contains("আমির ইসলাম"))
        assertTrue(instruction.contains("SILENT UNLESS ASKED"))
    }

    @Test
    fun `shorts analyzer builds fast 3-platform multimodal request and parses all 3 platform packs`() {
        val reqJson = ShortsVideoAnalyzer.buildGenerateContentRequestJson(
            fileUri = "https://generativelanguage.googleapis.com/v1beta/files/abc123",
            mimeType = "video/mp4",
            language = ShortsOutputLanguage.BANGLA,
            creatorNote = "ট্রাভেল ভ্লগ"
        )
        assertTrue(reqJson.contains("files/abc123"))
        assertTrue(reqJson.contains("youtube"))
        assertTrue(reqJson.contains("facebook"))
        assertTrue(reqJson.contains("tiktok"))
        assertTrue(reqJson.contains("diagnostics"))
        assertTrue(reqJson.contains("MEDIA_RESOLUTION_LOW"))
        assertTrue(reqJson.contains("\"thinkingLevel\":\"low\""))

        val fallbackJson = ShortsVideoAnalyzer.buildGenerateContentRequestJson(
            fileUri = "https://generativelanguage.googleapis.com/v1beta/files/abc123",
            mimeType = "video/mp4",
            language = ShortsOutputLanguage.BANGLA,
            creatorNote = "",
            thinkingLevel = null,
            includeFastMediaResolution = false
        )
        assertFalse(fallbackJson.contains("MEDIA_RESOLUTION_LOW"))
        assertFalse(fallbackJson.contains("thinkingLevel"))

        assertTrue(ShortsVideoAnalyzer.isUnsupportedFastConfigError("Unknown name \"thinkingLevel\""))
        assertTrue(ShortsVideoAnalyzer.isUnsupportedFastConfigError("Invalid mediaResolution field"))
        assertEquals(0, ShortsVideoAnalyzer.UPLOAD_CHUNK_BYTES % (256 * 1024))
        assertEquals(8 * 1024 * 1024, ShortsVideoAnalyzer.computeAlignedChunkSize(0L))
        assertEquals(8 * 1024 * 1024, ShortsVideoAnalyzer.computeAlignedChunkSize(8L * 1024L * 1024L))
        assertEquals(4 * 1024 * 1024, ShortsVideoAnalyzer.computeAlignedChunkSize(256L * 1024L))
        assertTrue(GeminiModelResolver.fastVideoCandidateModels().contains("gemini-3.5-flash-lite"))
        assertEquals("minimal", GeminiModelResolver.fastThinkingLevelFor("gemini-3.5-flash-lite"))
        assertEquals("low", GeminiModelResolver.fastThinkingLevelFor("gemini-3.8-flash"))
        assertTrue(
            ShortsVideoAnalyzer.mapHttpErrorToBn(400, "{\"error\":{\"message\":\"API key not valid.\"}}")
                .contains("API কী")
        )
        assertTrue(
            ShortsVideoAnalyzer.mapHttpErrorToBn(400, "{\"error\":{\"message\":\"Bad chunk offset\"}}")
                .contains("Bad chunk offset")
        )
        assertFalse(com.example.video.VideoCompressor.shouldCompress(8L * 1024L * 1024L))
        assertTrue(com.example.video.VideoCompressor.shouldCompress(35L * 1024L * 1024L))
        assertEquals(854, com.example.video.VideoCompressor.targetPresentationHeight(1080, 1920, 0))
        assertEquals(480, com.example.video.VideoCompressor.targetPresentationHeight(1920, 1080, 0))
        assertEquals(800_000, com.example.video.VideoCompressor.targetBitrateForDuration(300_000L))
        assertEquals(
            "আপলোড হচ্ছে 100% (2.0/2.0 MB)",
            ShortsVideoAnalyzer.formatUploadProgress(2L * 1024L * 1024L, 2L * 1024L * 1024L)
        )
        assertEquals(
            "আপলোড হচ্ছে 50% (17.5/35.0 MB)",
            ShortsVideoAnalyzer.formatUploadProgress(18_350_080L, 36_700_160L)
        )

        val mockRecoveryClient = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                val bodyBuffer = okio.Buffer()
                chain.request().body?.writeTo(bodyBuffer)
                val reqStr = bodyBuffer.readUtf8()
                val (code, respBody) = when {
                    reqStr.contains("thinkingLevel") || reqStr.contains("MEDIA_RESOLUTION_LOW") ->
                        400 to "{\"error\":{\"message\":\"Unsupported field\"}}"
                    else ->
                        200 to "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"ok\"}]}}]}"
                }
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(code)
                    .message("Test")
                    .body(respBody.toResponseBody("application/json".toMediaType()))
                    .build()
            })
            .build()
        val recoveryOutcome = ShortsVideoAnalyzer(mockRecoveryClient).executeGenerateWithFallback(
            apiKey = "test-key",
            fileUri = "https://generativelanguage.googleapis.com/v1beta/files/abc123",
            mimeType = "video/mp4",
            language = ShortsOutputLanguage.BANGLA,
            creatorNote = ""
        )
        assertNotNull(recoveryOutcome.rawBody)
        assertTrue(recoveryOutcome.rawBody!!.contains("candidates"))

        val fakeResponse = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      {
                        "text": "{\"visualSummaryBn\":\"পাহাড়ে সূর্যোদয়ের দৃশ্য।\",\"audioSummaryBn\":\"ভয়েসওভারে ভ্রমণের গল্প বলা হয়েছে।\",\"diagnostics\":{\"detectedCategoryBn\":\"ট্রাভেল ভ্লগ\",\"targetAudienceScopeBn\":\"বাংলাদেশ ও আন্তর্জাতিক\",\"viralScore\":82,\"hookScore\":78,\"pacingScore\":85,\"strengthsBn\":[\"সুন্দর দৃশ্য\"],\"weaknessesBn\":[\"শুরুর ১ সেকেন্ড একটু ধীর\"],\"rescueFixesBn\":[\"শুরুতে বড় টেক্সট দিন\"],\"thumbnailTextBn\":\"মেঘের রাজ্য!\",\"pinnedCommentBn\":\"আপনি কি সাজেক গেছেন?\",\"bestUploadWindowBn\":\"সন্ধ্যা ৭টা - রাত ৯টা\"},\"youtube\":{\"titles\":[\"সাজেকে সূর্যোদয় দেখে অবাক!\"],\"recommendedTitle\":\"সাজেকে সূর্যোদয় দেখে অবাক!\",\"description\":\"সকালে মেঘের রাজ্যে দারুণ মুহূর্ত।\",\"hashtags\":[\"#shorts\",\"#travel\"]},\"facebook\":{\"titles\":[\"মেঘের রাজ্যে এক সকাল\"],\"recommendedTitle\":\"মেঘের রাজ্যে এক সকাল\",\"description\":\"সাজেক ভ্যালির অভিজ্ঞতা কেমন লাগলো?\",\"hashtags\":[\"#reels\",\"#facebookreels\"]},\"tiktok\":{\"titles\":[\"সাজেকের সকাল দেখলে মন জুড়িয়ে যাবে\"],\"recommendedTitle\":\"সাজেকের সকাল দেখলে মন জুড়িয়ে যাবে\",\"description\":\"মেঘের দেশে সকাল\",\"hashtags\":[\"#fyp\",\"tiktok\"]}}"
                      }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val parsed = ShortsVideoAnalyzer.parseGenerateContentResponse(
            rawResponse = fakeResponse,
            language = ShortsOutputLanguage.BANGLA,
            videoDisplayName = "sajek.mp4",
            videoUriString = "content://media/video/1"
        )
        assertNotNull(parsed)
        assertEquals(3, parsed!!.platformPacks.size)
        assertEquals("সাজেকে সূর্যোদয় দেখে অবাক!", parsed.selectedTitle)
        assertEquals("মেঘের রাজ্যে এক সকাল", parsed.platformPacks[ShortsPlatform.FACEBOOK_REELS]?.selectedTitle)
        assertTrue(parsed.platformPacks[ShortsPlatform.TIKTOK]?.hashtags?.contains("#tiktok") == true)
        val diag = parsed.diagnostics
        assertNotNull(diag)
        assertEquals(82, diag!!.viralScore)
        assertEquals("ট্রাভেল ভ্লগ", diag.detectedCategoryBn)
        assertEquals("মেঘের রাজ্য!", diag.thumbnailTextBn)
    }

    @Test
    fun `live web search and post-call auto memory summarizer parse valid gemini responses`() {
        val searchRaw = """
            {
              "candidates": [
                {
                  "content": { "parts": [{ "text": "ঢাকায় আজ আবহাওয়া পরিষ্কার এবং তাপমাত্রা ২৮ ডিগ্রি।" }] },
                  "groundingMetadata": {
                    "groundingChunks": [
                      { "web": { "title": "Weather BD", "uri": "https://example.com/weather" } }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()
        val searchParsed = LiveWebSearchService.parseSearchResponse(searchRaw)
        assertNotNull(searchParsed)
        assertEquals(true, searchParsed!!["success"])
        assertTrue((searchParsed["answer"] as String).contains("২৮ ডিগ্রি"))

        val memRaw = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      { "text": "{\"lastCallSummary\":\"ইউটিউব শর্টস চ্যানেল বড় করার পরিকল্পনা নিয়ে কথা হয়েছে।\",\"facts\":[{\"key\":\"youtube_niche\",\"value\":\"ট্রাভেল শর্টস\"}]}" }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()
        val facts = CallAutoMemorySummarizer.parseSummarizerResponse(memRaw)
        assertEquals(2, facts.size)
        assertEquals("last_call_summary", facts[0].key)
        assertEquals("youtube_niche", facts[1].key)
    }

    @Test
    fun `gemini model resolver selects highest active flash model and skips live or tts models`() {
        val modelsJson = """
            {
              "models": [
                {
                  "name": "models/gemini-3.8-live",
                  "supportedGenerationMethods": ["bidiGenerateContent"]
                },
                {
                  "name": "models/gemini-3.8-flash-tts",
                  "supportedGenerationMethods": ["generateContent"]
                },
                {
                  "name": "models/gemini-3.5-flash-lite",
                  "supportedGenerationMethods": ["generateContent"]
                },
                {
                  "name": "models/gemini-3.8-flash",
                  "supportedGenerationMethods": ["generateContent"]
                }
              ]
            }
        """.trimIndent()

        val best = GeminiModelResolver.parseBestFlashModelFromList(modelsJson)
        assertEquals("gemini-3.8-flash", best)
        assertTrue(GeminiModelResolver.endpointFor(best!!).endsWith("/models/gemini-3.8-flash:generateContent"))
    }

    @Test
    fun `trend radar service parses grounded creator trends cleanly`() {
        val rawTrendJson = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      {
                        "text": "```json\n{\"trendSummaryBn\":\"২ডি ফানি কার্টুন শর্টসে মজার সাউন্ড ও ৩ সেকেন্ডের টুইস্ট এখন খুব চলছে।\",\"bestTimingBn\":\"বিকেল ৫টা - রাত ৯টা\",\"ideas\":[{\"topicTitleBn\":\"মশার সাথে সিংহের মজার লড়াই\",\"platformFit\":\"সব প্ল্যাটফর্ম\",\"hookIdeaBn\":\"প্রথম ১ সেকেন্ডেই মশার বড় কামড় দেখান\",\"whyTrendingBn\":\"সংলাপবিহীন কমেডি গ্লোবাল দর্শক বেশি দেখে\",\"competitionLevelBn\":\"মাঝারি\",\"viralTags\":[\"#cartoon\",\"shorts\"]}]}\n```"
                      }
                    ]
                  },
                  "groundingMetadata": {
                    "groundingChunks": [
                      { "web": { "title": "YouTube Trends", "uri": "https://example.com/trends" } }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val parsed = TrendRadarService.parseTrendResponse(
            rawResponse = rawTrendJson,
            nicheQuery = "২ডি কার্টুন",
            region = TrendRegion.GLOBAL,
            platformFilter = TrendPlatformFilter.ALL
        )
        assertNotNull(parsed)
        assertEquals(1, parsed!!.ideas.size)
        assertEquals("মশার সাথে সিংহের মজার লড়াই", parsed.ideas.first().topicTitleBn)
        assertTrue(parsed.ideas.first().viralTags.contains("#shorts"))
        assertEquals(listOf("YouTube Trends"), parsed.sources)
    }

    @Test
    fun `voice catalog includes 14 unique female gemini voices and falls back safely`() {
        assertEquals(14, VoiceCatalog.femaleVoices.size)
        assertEquals(14, VoiceCatalog.allVoices.size)
        assertEquals(14, VoiceCatalog.allVoices.map { it.name }.distinct().size)
        assertEquals("Zephyr", VoiceCatalog.findByName("zephyr").name)
        assertEquals("Kore", VoiceCatalog.findByName("Kore").name)
        assertEquals("Sulafat", VoiceCatalog.findByName("Puck").name)
    }

    @Test
    fun `spaced description formatting separates paragraphs and hashtags and creator chat parses replies`() {
        val formatted = ShortsVideoAnalyzer.formatSpacedDescriptionAndTags(
            rawBody = "প্রথম প্যারা #viral\nদ্বিতীয় লাইন #bangla",
            hashtags = listOf("#fyp", "#tiktok"),
            defaultTag = "#fyp"
        )
        assertEquals("প্রথম প্যারা\n\nদ্বিতীয় লাইন\n\n#fyp #tiktok #viral #bangla", formatted)

        val chatJson = CreatorCoachChatService.buildChatRequestJson(
            userMessage = "একটি ভালো হুক দাও",
            recentMessages = listOf(
                CreatorChatMessage("1", isUser = true, timestampMillis = 1L, textBn = "হ্যালো")
            ),
            latestDraft = null,
            outputLanguage = ShortsOutputLanguage.BANGLA
        )
        assertTrue(chatJson.contains("একটি ভালো হুক দাও"))
        assertTrue(chatJson.contains("Ayesha"))

        val replyRaw = "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"প্রথম ৩ সেকেন্ডে প্রশ্ন দিয়ে শুরু করুন।\"}]}}]}"
        assertEquals("প্রথম ৩ সেকেন্ডে প্রশ্ন দিয়ে শুরু করুন।", CreatorCoachChatService.parseChatReply(replyRaw))
    }

    @Test
    fun `cartoon spec resolver honors exact prompt aspect ratio, duration up to 180s, and routing intent`() {
        // Explicit ratio inside prompt overrides chip selection
        val spec16x9 = CartoonVideoSpecResolver.resolveAspectSpec(
            prompt = "16:9 এ সূর্যোদয় ও নদীর ২ডি কার্টুন বানাও",
            selectedPreset = CartoonRatioPreset.PORTRAIT_9_16
        )
        assertEquals("16:9", spec16x9.label)
        assertEquals(960, spec16x9.widthPx)
        assertEquals(540, spec16x9.heightPx)

        val specSquare = CartoonVideoSpecResolver.resolveAspectSpec(
            prompt = "একটি স্কয়ার ভিডিও বানাও",
            selectedPreset = CartoonRatioPreset.AUTO
        )
        assertEquals("1:1", specSquare.label)
        assertEquals(720, specSquare.widthPx)
        assertEquals(720, specSquare.heightPx)

        val specCustom = CartoonVideoSpecResolver.resolveAspectSpec(
            prompt = "২১:৯ সিনেমাটিক দৃশ্য দাও",
            selectedPreset = CartoonRatioPreset.AUTO
        )
        assertEquals("21:9", specCustom.label)
        assertEquals(0, specCustom.widthPx % 4)
        assertEquals(0, specCustom.heightPx % 4)
        assertTrue(specCustom.widthPx > specCustom.heightPx)

        // Falls back to selected chip when prompt doesn't mention ratio, or 9:16 for AUTO
        val chipFallback = CartoonVideoSpecResolver.resolveAspectSpec(
            prompt = "বিড়ালের মজার গল্প বানাও",
            selectedPreset = CartoonRatioPreset.PORTRAIT_4_5
        )
        assertEquals("4:5", chipFallback.label)
        assertEquals(768, chipFallback.widthPx)
        assertEquals(960, chipFallback.heightPx)

        val autoDefault = CartoonVideoSpecResolver.resolveAspectSpec(
            prompt = "বিড়ালের মজার গল্প বানাও",
            selectedPreset = CartoonRatioPreset.AUTO
        )
        assertEquals("9:16", autoDefault.label)
        assertEquals(540, autoDefault.widthPx)
        assertEquals(960, autoDefault.heightPx)

        // Duration parsing supports Bengali/English seconds & minutes capped at 180s
        assertEquals(45, CartoonVideoSpecResolver.resolveDurationSec("৪৫ সেকেন্ডের কার্টুন দাও", 15))
        assertEquals(120, CartoonVideoSpecResolver.resolveDurationSec("২ মিনিটের গল্প বানাও", 15))
        assertEquals(180, CartoonVideoSpecResolver.resolveDurationSec("5 minutes video", 15))
        assertEquals(15, CartoonVideoSpecResolver.resolveDurationSec("সময় বলিনি", 15))

        // Routing intent distinguishes creation vs pure advice questions
        assertTrue(CartoonVideoSpecResolver.shouldRoutePromptToCartoon("একটা ২ডি কার্টুন ভিডিও বানাও", false, false))
        assertFalse(CartoonVideoSpecResolver.shouldRoutePromptToCartoon("কার্টুনে ভিউ বাড়ে কেন?", false, false))
        assertTrue(CartoonVideoSpecResolver.shouldRoutePromptToCartoon("যেকোনো দৃশ্য", true, false))
        assertTrue(CartoonVideoSpecResolver.shouldRoutePromptToCartoon("এবার 16:9 এ বদলাও", false, true))
    }

    @Test
    fun `cartoon generator sanitizes JS, rejects unsafe network calls, and builds exact-canvas HTML`() {
        val aspectSpec = CartoonVideoSpecResolver.resolveAspectSpec("16:9 বানাও", CartoonRatioPreset.AUTO)
        val reqJson = Cartoon2dGeneratorService.buildGenerateRequestJson(
            prompt = "উড়ন্ত পাখি ও নদী",
            aspectSpec = aspectSpec,
            durationSec = 30,
            outputLanguage = ShortsOutputLanguage.BANGLA
        )
        assertTrue(reqJson.contains("W = 960, H = 540"))
        assertTrue(reqJson.contains("Aspect Ratio: 16:9"))
        assertTrue(reqJson.contains("Total Duration: 30 seconds"))

        val fakeResponse = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      {
                        "text": "{\"titleBn\":\"নদী ও পাখি\",\"sceneSummaryBn\":\"একটি রঙিন নদীর তীরে পাখি উড়ে যাচ্ছে।\",\"jsCode\":\"function renderFrame(ctx, W, H, t, duration) { ctx.fillStyle = '#38bdf8'; ctx.fillRect(0, 0, W, H); }\"}"
                      }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()
        val parsed = Cartoon2dGeneratorService.parseCartoonResponse(fakeResponse)
        assertNotNull(parsed)
        assertEquals("নদী ও পাখি", parsed!!.titleBn)

        val validJs = Cartoon2dGeneratorService.normalizeAndValidateJs(parsed.jsCode)
        assertNotNull(validJs)

        val bareBodyWrapped = Cartoon2dGeneratorService.normalizeAndValidateJs(
            "var r = Math.random(); ctx.fillStyle = '#000'; ctx.fillRect(0,0,W,H);"
        )
        assertNotNull(bareBodyWrapped)
        assertTrue(bareBodyWrapped!!.contains("function renderFrame(ctx, W, H, t, duration)"))
        assertFalse(bareBodyWrapped.contains("Math.random()"))

        // Rejects unsafe scripts
        assertEquals(null, Cartoon2dGeneratorService.normalizeAndValidateJs("fetch('https://evil.com'); ctx.fillRect(0,0,W,H);"))
        assertEquals(null, Cartoon2dGeneratorService.normalizeAndValidateJs("function renderFrame(ctx, W, H, t, duration) { "))

        val html = Cartoon2dGeneratorService.buildStandaloneHtml(aspectSpec, 30, validJs!!)
        assertTrue(html.contains("<canvas id=\"stage\" width=\"960\" height=\"540\"></canvas>"))
        assertTrue(html.contains("window.__ayeshaRenderAt"))
        assertTrue(html.contains("Content-Security-Policy"))
    }

    @Test
    fun `sfx catalog synthesizes 35 procedural presets with pitch scaling and round-trips PCM bytes`() {
        assertEquals(35, CartoonSfxCatalog.presets.size)
        val boing = CartoonSfxCatalog.findById("boing")
        val normal = CartoonSfxSynthesizer.synthesizePcm16(boing, pitchScale = 1.0f)
        val lower = CartoonSfxSynthesizer.synthesizePcm16(boing, pitchScale = 0.75f)
        val higher = CartoonSfxSynthesizer.synthesizePcm16(boing, pitchScale = 1.35f)

        assertTrue(normal.isNotEmpty())
        assertTrue(lower.size > higher.size)
        assertTrue(normal.any { it.toInt() != 0 })

        // Verify all 35 procedural synth kinds execute cleanly without throwing or returning silence
        CartoonSfxCatalog.presets.forEach { preset ->
            val pcm = CartoonSfxSynthesizer.synthesizePcm16(preset)
            assertTrue("${preset.id} non-empty", pcm.isNotEmpty())
            assertTrue("${preset.id} audible", pcm.any { it.toInt() != 0 })
        }

        val bytes = CartoonSfxSynthesizer.shortsToBytesLe(normal)
        val restored = CartoonSfxSynthesizer.bytesLeToShorts(bytes)
        assertEquals(normal.size, restored.size)
        assertEquals(normal[100], restored[100])
    }

    @Test
    fun `meme sound search parses Wikimedia Commons and Internet Archive JSON responses`() {
        val wmJson = """
            {
              "query": {
                "pages": {
                  "1234": {
                    "title": "File:Cartoon_boing_sound.ogg",
                    "imageinfo": [
                      {
                        "url": "https://upload.wikimedia.org/wikipedia/commons/a/ab/Cartoon_boing_sound.ogg",
                        "mime": "audio/ogg",
                        "size": 45210
                      }
                    ]
                  },
                  "9999": {
                    "title": "File:Too_large.ogg",
                    "imageinfo": [
                      {
                        "url": "https://upload.wikimedia.org/wikipedia/commons/b/bc/Too_large.ogg",
                        "mime": "audio/ogg",
                        "size": 9000000
                      }
                    ]
                  }
                }
              }
            }
        """.trimIndent()
        val wmItems = MemeSoundSearchService.parseWikimediaAudioJson(wmJson)
        assertEquals(1, wmItems.size)
        assertEquals("Cartoon boing sound", wmItems.first().title)
        assertEquals("Wikimedia Commons", wmItems.first().sourceLabel)

        val iaJson = """
            {
              "response": {
                "docs": [
                  { "identifier": "funny_laugh_01", "title": "Funny Laugh" },
                  { "identifier": "", "title": "Invalid" }
                ]
              }
            }
        """.trimIndent()
        val iaIds = MemeSoundSearchService.parseInternetArchiveSearchIds(iaJson)
        assertEquals(1, iaIds.size)
        assertEquals("funny_laugh_01" to "Funny Laugh", iaIds.first())
    }

    @Test
    fun `voice pitch shifter preserves length, trims silence, and builds 24fps lip-sync JSON`() {
        assertEquals(7, CartoonVoiceCatalog.presets.size)

        // Generate 0.5s sine wave with leading/trailing silence
        val sampleRate = CartoonSfxSynthesizer.SAMPLE_RATE
        val padded = ShortArray(sampleRate) { i ->
            if (i in 4800 until 16800) {
                (sin(2.0 * PI * 220.0 * i / sampleRate) * 12000.0).roundToInt().toShort()
            } else 0
        }
        val trimmed = CartoonVoiceSynthesizer.trimSilence(padded, threshold = 220, padSamples = 240)
        assertTrue(trimmed.size < padded.size)
        assertTrue(trimmed.size >= 12000)

        val shifted = VoiceClipRecorder.applyOlaPitchShift(trimmed, 1.28f)
        assertEquals(trimmed.size, shifted.size)

        val speechFloat = FloatArray(sampleRate * 4) { i ->
            if (i in (sampleRate / 2) until (sampleRate * 2)) 0.35f else 0f
        }
        val lipJson = CartoonVoiceSynthesizer.buildLipSyncJson(
            speechSamples = speechFloat,
            turns = listOf(
                DialogueTurnInfo(
                    speakerId = "char1",
                    speakerNameBn = "মিন্টু",
                    text = "হ্যালো!",
                    startSec = 0.5f,
                    endSec = 2.0f,
                    voicePresetId = "funny_male"
                )
            ),
            durationSec = 4,
            fps = 24
        )
        assertTrue(lipJson.contains("\"fps\":24"))
        assertTrue(lipJson.contains("\"char1\""))
        assertTrue(lipJson.contains("\"amp\""))
        assertTrue(lipJson.contains("\"vis\""))
        assertTrue(lipJson.contains("\"spk\""))
    }

    @Test
    fun `video editor intent router and AI planner parse trim, speed, aspect, filter, overlays, and SFX`() {
        assertTrue(VideoEditorIntentRouter.shouldRouteAttachedVideoToEdit("প্রথম ২ সেকেন্ড কেটে দে", false, false))
        assertTrue(VideoEditorIntentRouter.shouldRouteAttachedVideoToEdit("ভিডিও স্লো মোশন ও সাদা-কালো করো", false, false))
        assertFalse(VideoEditorIntentRouter.shouldRouteAttachedVideoToEdit("ভাইরাল টাইটেল ও হ্যাশট্যাগ দাও", false, false))
        assertTrue(VideoEditorIntentRouter.shouldRouteAttachedVideoToEdit("কোনো এডিট", true, false))

        assertEquals("9:16" to (9f / 16f), VideoEditorIntentRouter.parseAspectRatioLabel("9:16"))
        assertEquals("21:9" to (21f / 9f), VideoEditorIntentRouter.parseAspectRatioLabel("21:9"))
        assertEquals(null, VideoEditorIntentRouter.parseAspectRatioLabel("original"))

        val reqJson = AiVideoEditPlannerService.buildPlanRequestJson(
            prompt = "২ থেকে ৮ সেকেন্ড রাখো, ১.৫x স্পিড ও ৯:১৬ করো",
            videoDurationMs = 15_000L,
            videoWidth = 1920,
            videoHeight = 1080,
            attachedSfxCues = emptyList(),
            hasRecordedVoice = true
        )
        assertTrue(reqJson.contains("15000ms"))
        assertTrue(reqJson.contains("1920x1080"))
        assertTrue(reqJson.contains("hasRecordedVoice` is true"))

        val fakePlanResp = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      {
                        "text": "{\"titleBn\":\"দ্রুত রিলস এডিট\",\"summaryBn\":\"২-৮ সেকেন্ড কেটে ৯:১৬ ও সাদা-কালো করা হয়েছে।\",\"trimStartMs\":2000,\"trimEndMs\":8000,\"speedMultiplier\":6.5,\"targetAspectLabel\":\"9:16\",\"colorFilter\":\"bw\",\"muteOriginalAudio\":false,\"originalAudioVolume\":0.35,\"textOverlays\":[{\"text\":\"দারুণ মুহূর্ত!\",\"startMs\":500,\"endMs\":3000,\"position\":\"top\"}],\"sfxCues\":[{\"sfxId\":\"vine_boom\",\"atSec\":1.2,\"pitchScale\":1.1}]}"
                      }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val plan = AiVideoEditPlannerService.parseEditPlanResponse(fakePlanResp, 15_000L)
        assertNotNull(plan)
        assertEquals("দ্রুত রিলস এডিট", plan!!.titleBn)
        assertEquals(2000L, plan.trimStartMs)
        assertEquals(8000L, plan.trimEndMs)
        assertEquals(4.0f, plan.speedMultiplier) // clamped safely to 4.0
        assertEquals("9:16", plan.targetAspectLabel)
        assertEquals(VideoColorFilter.BLACK_WHITE, plan.colorFilter)
        assertEquals(1, plan.textOverlays.size)
        assertEquals("দারুণ মুহূর্ত!", plan.textOverlays.first().text)
        assertEquals(1, plan.sfxCues.size)
        assertEquals("vine_boom", plan.sfxCues.first().sfxId)
    }

    @Test
    fun `cartoon generator parses dialogueLines, sfxCues, and injects real lip-sync globals`() {
        assertTrue(CartoonVideoSpecResolver.shouldGenerateVoiceAudio("চরিত্র কথা বলবে এমন কার্টুন দাও", false, false, false))
        assertTrue(CartoonVideoSpecResolver.shouldRoutePromptToCartoon("কথা বলা বিড়ালের কার্টুন বানাও", false, false))
        assertTrue(CartoonVideoSpecResolver.shouldRoutePromptToCartoon("ভয়েস যোগ করো", false, true))

        val spec = CartoonVideoSpecResolver.resolveAspectSpec("9:16", CartoonRatioPreset.PORTRAIT_9_16)
        val reqWithAudio = Cartoon2dGeneratorService.buildGenerateRequestJson(
            prompt = "দুই বন্ধু কথা বলছে",
            aspectSpec = spec,
            durationSec = 15,
            outputLanguage = ShortsOutputLanguage.BANGLA,
            enableVoiceAndSfx = true
        )
        assertTrue(reqWithAudio.contains("getSpeakerSpeech"))
        assertTrue(reqWithAudio.contains("drawCartoonMouth"))

        val fakeResp = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      {
                        "text": "{\"titleBn\":\"দুই বন্ধুর আড্ডা\",\"sceneSummaryBn\":\"দুজন মজার গল্প করছে।\",\"jsCode\":\"function renderFrame(ctx, W, H, t, duration) { var m = getSpeakerSpeech('char1', t); drawCartoonMouth(ctx, W/2, H/2, 20, m); }\",\"dialogueLines\":[{\"speakerId\":\"char1\",\"speakerNameBn\":\"রনি\",\"text\":\"কেমন আছো বন্ধু?\",\"voicePresetId\":\"friendly_male\",\"pauseAfterMs\":250}],\"sfxCues\":[{\"sfxId\":\"giggle\",\"atSec\":1.8,\"pitchScale\":1.1}]}"
                      }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val parsed = Cartoon2dGeneratorService.parseCartoonResponse(fakeResp)
        assertNotNull(parsed)
        assertEquals(1, parsed!!.dialogueLines.size)
        assertEquals("char1", parsed.dialogueLines.first().speakerId)
        assertEquals("friendly_male", parsed.dialogueLines.first().voicePresetId)
        assertEquals(1, parsed.sfxCues.size)
        assertEquals("giggle", parsed.sfxCues.first().sfxId)

        val html = Cartoon2dGeneratorService.buildStandaloneHtml(
            aspectSpec = spec,
            durationSec = 15,
            jsCode = parsed.jsCode,
            lipSyncFramesJson = "{\"fps\":24,\"speakers\":[\"char1\"],\"amp\":[0.5],\"spk\":[0]}"
        )
        assertTrue(html.contains("window.__AYESHA_LIPSYNC__"))
        assertTrue(html.contains("function getSpeakerSpeech(speakerId, t)"))
        assertTrue(html.contains("function getSpeakerViseme(speakerId, t)"))
        assertTrue(html.contains("function drawCartoonMouth(c, x, y, r, mouthOpen, visemeShape)"))
        assertTrue(html.contains("window.onerror"))
        assertTrue(html.contains("window.__ayeshaStart"))
    }

    @Test
    fun `trend radar service rotates models and falls back gracefully when search grounding hits 429 quota`() = runTest {
        val mockClient = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                val url = chain.request().url.toString()
                val bodyBuffer = okio.Buffer()
                chain.request().body?.writeTo(bodyBuffer)
                val reqStr = bodyBuffer.readUtf8()
                val (code, respBody) = when {
                    url.endsWith("/models") -> 200 to "{\"models\":[{\"name\":\"models/gemini-2.5-flash\",\"supportedGenerationMethods\":[\"generateContent\"]}]}"
                    reqStr.contains("googleSearch") -> 429 to "{\"error\":{\"status\":\"RESOURCE_EXHAUSTED\",\"message\":\"Search quota reached\"}}"
                    else -> 200 to "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"{\\\"trendSummaryBn\\\":\\\"বাংলাদেশে ২ডি কার্টুন খুব চলছে।\\\",\\\"bestTimingBn\\\":\\\"সন্ধ্যা ৭টা\\\",\\\"ideas\\\":[{\\\"topicTitleBn\\\":\\\"মজার বিড়াল\\\",\\\"platformFit\\\":\\\"সব প্ল্যাটফর্ম\\\",\\\"hookIdeaBn\\\":\\\"প্রথম সেকেন্ডে টুইস্ট\\\",\\\"whyTrendingBn\\\":\\\"শেয়ার বেশি\\\",\\\"competitionLevelBn\\\":\\\"কম\\\",\\\"viralTags\\\":[\\\"#shorts\\\"]}]}\"}]}}]}"
                }
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(code)
                    .message("Test")
                    .body(respBody.toResponseBody("application/json".toMediaType()))
                    .build()
            })
            .build()

        val outcome = TrendRadarService(mockClient).fetchTrends(
            apiKey = "test-key",
            nicheQuery = "২ডি কার্টুন",
            region = TrendRegion.BANGLADESH,
            platformFilter = TrendPlatformFilter.ALL
        )
        assertTrue(outcome is com.example.video.TrendRadarOutcome.Success)
        val ok = outcome as com.example.video.TrendRadarOutcome.Success
        assertEquals(1, ok.result.ideas.size)
        assertEquals("মজার বিড়াল", ok.result.ideas.first().topicTitleBn)
    }

    @Test
    fun `2-phase cartoon storyboard, vector richness check, beat anchoring, and refinement isolation work together`() {
        // Fresh multi-beat story must NOT inherit previousArtifact, whereas short edits DO
        val longFreshPrompt = "একটি ১৫ সেকেন্ডের অত্যন্ত ফানি 2D কার্টুন বানাও। চরিত্র ১: স্মার্ট মেয়ে। চরিত্র ২: বিকাশ ও ফ্লেক্সিলোডের দোকানদার। ০-৩ সেকেন্ডে ব্রেক কষে..."
        assertFalse(CartoonVideoSpecResolver.isFollowUpRefinement(longFreshPrompt))
        assertFalse(CartoonVideoSpecResolver.isFollowUpRefinement("নতুন একটা বাঘ ও শেয়ালের গল্প বানাও"))
        assertTrue(CartoonVideoSpecResolver.isFollowUpRefinement("এটাকে ১৬:৯ রেশিওতে বদলাও"))
        assertTrue(CartoonVideoSpecResolver.isFollowUpRefinement("পার্ট ২ বানাও"))

        // Beat-anchored dialogue scheduling honors targetStartSec without stepping backward
        assertEquals(3.2f, CartoonVoiceSynthesizer.resolveDialogueStartSec(0.4f, 3.2f, 15))
        assertEquals(5.0f, CartoonVoiceSynthesizer.resolveDialogueStartSec(5.0f, 3.2f, 15))
        assertEquals(14.4f, CartoonVoiceSynthesizer.resolveDialogueStartSec(0.5f, 18.0f, 15))

        // Coding candidate models prioritize full Flash models over lite
        val codingModels = com.example.data.GeminiModelResolver.codingCandidateModels()
        assertTrue(codingModels.indexOf("gemini-3.8-flash") < codingModels.indexOf("gemini-3.5-flash-lite"))

        val spec = CartoonVideoSpecResolver.resolveAspectSpec("9:16", CartoonRatioPreset.PORTRAIT_9_16)
        val sbReq = Cartoon2dGeneratorService.buildStoryboardRequestJson(
            prompt = "বিকাশ ও ফ্লেক্সিলোডের দোকানে স্মার্ট মেয়ের কৌতুক",
            aspectSpec = spec,
            durationSec = 15,
            outputLanguage = ShortsOutputLanguage.BANGLA,
            enableVoiceAndSfx = true
        )
        assertTrue(sbReq.contains("screech"))
        assertTrue(sbReq.contains("typing_zip"))
        assertTrue(sbReq.contains("targetStartSec"))

        val fakeSbResp = """
            {
              "candidates": [{
                "content": {
                  "parts": [{
                    "text": "{\"titleBn\":\"বিকাশ ও ফ্লেক্সিলোড কমেডি\",\"sceneSummaryBn\":\"স্মার্ট মেয়ে দোকানে এসে ক্যালকুলেটরে ধোঁয়া তুলে দেয়।\",\"environmentSummary\":\"উজ্জ্বল দিনের বাজার ও বিকাশ ও ফ্লেক্সিলোড দোকান\",\"characters\":[{\"id\":\"char1\",\"nameBn\":\"স্মার্ট মেয়ে\",\"appearance\":\"চশমা পরা তরুণী\",\"outfitColors\":\"#F43F5E,#1E293B\",\"props\":\"স্মার্টফোন\",\"voicePresetId\":\"youth_girl\"}],\"sceneBeats\":[{\"startSec\":0,\"endSec\":3,\"cameraAction\":\"Zoom in\",\"visualAction\":\"মেয়েটি ব্রেক কষে দাঁড়ায়\",\"vfxHint\":\"comic burst\",\"captionBn\":\"ব্রেক!\"}],\"dialogueLines\":[{\"speakerId\":\"char1\",\"speakerNameBn\":\"স্মার্ট মেয়ে\",\"text\":\"ভাইয়া ১০০ টাকা ক্যাশআউট দেন!\",\"voicePresetId\":\"youth_girl\",\"targetStartSec\":0.5,\"pauseAfterMs\":250}],\"sfxCues\":[{\"sfxId\":\"screech\",\"atSec\":1.2,\"pitchScale\":1.0}]}"
                  }]
                }
              }]
            }
        """.trimIndent()

        val sbPlan = Cartoon2dGeneratorService.parseStoryboardResponse(fakeSbResp, 15)
        assertNotNull(sbPlan)
        assertEquals("বিকাশ ও ফ্লেক্সিলোড কমেডি", sbPlan!!.titleBn)
        assertEquals(0.5f, sbPlan.dialogueLines.first().targetStartSec)
        assertEquals("screech", sbPlan.sfxCues.first().sfxId)

        val vectorReq = Cartoon2dGeneratorService.buildVectorCodeRequestJson(
            prompt = "বিকাশ ও ফ্লেক্সিলোড",
            storyboard = sbPlan,
            aspectSpec = spec,
            durationSec = 15,
            outputLanguage = ShortsOutputLanguage.BANGLA,
            enableVoiceAndSfx = true
        )
        assertTrue(vectorReq.contains("\"responseMimeType\":\"text/plain\""))
        assertTrue(vectorReq.contains("#1E1B18"))
        assertTrue(vectorReq.contains("drawComicBurst"))

        val trivialJs = "function renderFrame(ctx, W, H, t, duration) { ctx.fillRect(0, 0, W, H); }"
        assertFalse(Cartoon2dGeneratorService.passesVectorRichnessCheck(trivialJs))

        val richJs = buildString {
            append("function drawShop(ctx, W, H) { ctx.strokeStyle = '#1E1B18'; ctx.lineWidth = 4; ")
            append("ctx.beginPath(); ctx.arc(100, 100, 40, 0, Math.PI * 2); ctx.fill(); ctx.stroke(); ")
            append("ctx.beginPath(); ctx.ellipse(150, 150, 30, 20, 0, 0, Math.PI * 2); ctx.fill(); ctx.stroke(); ")
            append("ctx.beginPath(); ctx.quadraticCurveTo(50, 50, 80, 90); ctx.stroke(); ")
            append("ctx.beginPath(); ctx.bezierCurveTo(10, 20, 30, 40, 50, 60); ctx.stroke(); ")
            append("ctx.strokeRect(20, 20, 120, 80); }\n")
            append("function renderFrame(ctx, W, H, t, duration) { drawShop(ctx, W, H); ")
            append("// " + "vector detail padding ".repeat(65))
            append(" }")
        }
        assertTrue(Cartoon2dGeneratorService.passesVectorRichnessCheck(richJs))

        val plainExtracted = Cartoon2dGeneratorService.extractPlainJsCode(
            "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"```javascript\\n$richJs\\n```\"}]}}]}"
        )
        assertNotNull(plainExtracted)
        assertTrue(Cartoon2dGeneratorService.passesVectorRichnessCheck(plainExtracted!!))

        val dialoguesJson = Cartoon2dGeneratorService.buildDialoguesJson(emptyList(), sbPlan.dialogueLines, 15)
        val html = Cartoon2dGeneratorService.buildStandaloneHtml(
            aspectSpec = spec,
            durationSec = 15,
            jsCode = plainExtracted,
            lipSyncFramesJson = "{\"fps\":24,\"speakers\":[\"char1\"],\"amp\":[0.6],\"spk\":[0]}",
            dialoguesJson = dialoguesJson
        )
        assertTrue(html.contains("window.__AYESHA_DIALOGUES__"))
        assertTrue(html.contains("window.__ayeshaSyncAudioTime"))
        assertTrue(html.contains("function getSpeakerViseme"))
        assertTrue(html.contains("function drawVectorEye"))
        assertTrue(html.contains("function drawJointedLimb"))
        assertTrue(html.contains("function drawComicBurst"))
        assertTrue(html.contains("function drawSweatDrop"))
        assertTrue(html.contains("function drawSubtitleBar"))
        assertTrue(html.contains("ভাইয়া ১০০ টাকা ক্যাশআউট দেন!"))

        // Phase C: Autonomous Sound-Design & Post-Production Auto-Edit checks JS + measured turns
        val measuredTurns = listOf(
            DialogueTurnInfo("char1", "স্মার্ট মেয়ে", "ভাইয়া ১০০ টাকা ক্যাশআউট দেন!", 0.5f, 2.7f, "youth_girl")
        )
        val postEditReq = Cartoon2dGeneratorService.buildAudioPostEditRequestJson(
            prompt = "বিকাশ ও ফ্লেক্সিলোড দোকানে কমেডি",
            storyboard = sbPlan,
            jsCode = plainExtracted,
            dialogueTurns = measuredTurns,
            durationSec = 15
        )
        assertTrue(postEditReq.contains("record_scratch"))
        assertTrue(postEditReq.contains("cash_register"))
        assertTrue(postEditReq.contains("0.50s .. 2.70s"))

        val fakePhaseCResp = """
            {"candidates":[{"content":{"parts":[{"text":"{\"sfxCues\":[{\"sfxId\":\"screech\",\"atSec\":1.1,\"pitchScale\":1.0},{\"sfxId\":\"typing_zip\",\"atSec\":4.2,\"pitchScale\":1.05},{\"sfxId\":\"cash_register\",\"atSec\":12.4,\"pitchScale\":1.0},{\"sfxId\":\"nonexistent_sfx\",\"atSec\":2.0}]}"}]}}]}
        """.trimIndent()
        val parsedSfx = Cartoon2dGeneratorService.parsePostEditSfxResponse(fakePhaseCResp, 15)
        assertNotNull(parsedSfx)
        assertEquals(3, parsedSfx!!.size)
        assertEquals(listOf("screech", "typing_zip", "cash_register"), parsedSfx.map { it.sfxId })

        val inferred = Cartoon2dGeneratorService.inferSfxCuesFromCodeAndBeats(
            prompt = "বিকাশ দোকান",
            storyboard = sbPlan,
            jsCode = plainExtracted,
            dialogueTurns = measuredTurns,
            durationSec = 15
        )
        assertTrue(inferred.size >= 2)
    }

    @Test
    fun `relationship and custom modes enforce same-room co-presence, heightened warmth, zero call talk, and exact address names`() {
        val gfInstruction = SystemInstructionBuilder.build(
            settings = UserSettings(emotionLevel = 0.45f, memoryEnabled = true),
            mode = AyeshaMode.GIRLFRIEND,
            customCharacter = null,
            memories = listOf(MemoryEntity(characterId = "mode_girlfriend", factKey = "last_call_summary", factValue = "রাতে গল্প হচ্ছিল")),
            effectiveVoice = VoiceCatalog.findByName("Sulafat")
        )
        assertTrue(gfInstruction.contains("PHYSICALLY TOGETHER IN PERSON RIGHT NOW"))
        assertTrue(gfInstruction.contains("STRICT ZERO-CALL & SAME-SPACE RULE"))
        assertTrue(gfInstruction.contains("MANDATORY PET NAME ('বস')"))
        assertTrue(gfInstruction.contains("Emotional expressiveness: 92%"))
        assertTrue(gfInstruction.contains("WARMTH AMPLIFIER"))
        assertFalse(gfInstruction.contains("You are on a LIVE voice/video call"))
        assertFalse(gfInstruction.contains("recent call context"))

        val gfGreeting = SystemInstructionBuilder.buildInitialGreeting(AyeshaMode.GIRLFRIEND, null)
        assertTrue(gfGreeting.contains("'বস'"))
        assertTrue(gfGreeting.contains("একই ঘরের ভেতরে"))
        assertTrue(gfGreeting.contains("কোনো ফোন কল বা ভিডিও কল নয়"))
        assertFalse(gfGreeting.contains("কলটি মাত্র রিসিভ হয়েছে"))

        val wifeInstruction = SystemInstructionBuilder.build(
            settings = UserSettings(emotionLevel = 0.50f, memoryEnabled = true),
            mode = AyeshaMode.WIFE,
            customCharacter = null,
            memories = emptyList(),
            effectiveVoice = VoiceCatalog.findByName("Sulafat")
        )
        assertTrue(wifeInstruction.contains("PHYSICALLY TOGETHER IN PERSON RIGHT NOW"))
        assertTrue(wifeInstruction.contains("STRICT ZERO-CALL & SAME-SPACE RULE"))
        assertTrue(wifeInstruction.contains("MANDATORY PET NAME ('সোনা')"))
        assertTrue(wifeInstruction.contains("Emotional expressiveness: 92%"))
        assertFalse(wifeInstruction.contains("You are on a LIVE voice/video call"))

        val wifeGreeting = SystemInstructionBuilder.buildInitialGreeting(AyeshaMode.WIFE, null)
        assertTrue(wifeGreeting.contains("'সোনা'"))
        assertTrue(wifeGreeting.contains("একই ঘরের ভেতরে"))
        assertTrue(wifeGreeting.contains("কোনো ফোন কল বা ভিডিও কল নয়"))
        assertFalse(wifeGreeting.contains("কলটি মাত্র রিসিভ হয়েছে"))

        val customChar = com.example.data.db.CustomCharacterEntity(
            id = "custom_personal",
            name = "নীরা",
            relationshipRole = "প্রিয়তমা",
            callUserAs = "জানপাখি",
            language = "বাংলাদেশি বাংলা",
            voiceName = "Sulafat",
            interests = "বৃষ্টি, কফি",
            description = "সবসময় হাসিখুশি ও আদুরে মেজাজে পাশে বসে কথা বলবে।",
            funLevel = 0.8f,
            emotionLevel = 0.9f,
            seriousnessLevel = 0.2f,
            talkativenessLevel = 0.7f
        )
        val customInstruction = SystemInstructionBuilder.build(
            settings = UserSettings(selectedModeId = AyeshaMode.CUSTOM.id, selectedCustomCharacterId = "custom_personal"),
            mode = AyeshaMode.CUSTOM,
            customCharacter = customChar,
            memories = emptyList(),
            effectiveVoice = VoiceCatalog.findByName("Sulafat")
        )
        assertTrue(customInstruction.contains("PHYSICALLY TOGETHER IN PERSON RIGHT NOW"))
        assertTrue(customInstruction.contains("STRICT ZERO-CALL & SAME-SPACE RULE"))
        assertTrue(customInstruction.contains("USER'S PERSONAL DOMAIN (DO NOT OVERRIDE)"))
        assertTrue(customInstruction.contains("নীরা"))
        assertTrue(customInstruction.contains("জানপাখি"))
        assertFalse(customInstruction.contains("You are on a LIVE voice/video call"))

        val customGreeting = SystemInstructionBuilder.buildInitialGreeting(AyeshaMode.CUSTOM, customChar)
        assertTrue(customGreeting.contains("নীরা"))
        assertTrue(customGreeting.contains("'জানপাখি'"))
        assertTrue(customGreeting.contains("কোনো ফোন কল বা ভিডিও কল নয়"))
        assertFalse(customGreeting.contains("বস"))
        assertFalse(customGreeting.contains("সোনা"))

        val assistantGreeting = SystemInstructionBuilder.buildInitialGreeting(AyeshaMode.ASSISTANT, null)
        assertTrue(assistantGreeting.contains("কলটি মাত্র রিসিভ হয়েছে"))
    }

    @Test
    fun `cartoon pipeline preserves verbatim prompt dialogues, enforces SCRIPT dubbing, and validates JS safely`() {
        val bKashPrompt = """
            একটি ১৫ সেকেন্ডের ফানি ২ডি কার্টুন বানাও। সাইনবোর্ড: "বিকাশ ও ফ্লেক্সিলোড"।
            ০-৪ সেকেন্ডে স্মার্ট মেয়ে এসে বলে: "ভাইয়া, আমার ১০০০ টাকা ক্যাশআউট করতে কত খরচ হবে?"
            দোকানদার হাসতে হাসতে বলে: "একদম কম, মাত্র হাজারে এক লাখ!"
        """.trimIndent()

        val extracted = Cartoon2dGeneratorService.extractPromptDialogues(bKashPrompt)
        assertEquals(2, extracted.size)
        assertEquals("ভাইয়া, আমার ১০০০ টাকা ক্যাশআউট করতে কত খরচ হবে?", extracted[0].text)
        assertEquals("একদম কম, মাত্র হাজারে এক লাখ!", extracted[1].text)
        assertFalse(extracted.any { it.text.contains("বিকাশ ও ফ্লেক্সিলোড") })

        // Even if the LLM storyboard invents totally different lines, reconciliation restores verbatim prompt dialogues!
        val hallucinatedStoryboard = Cartoon2dGeneratorService.StoryboardPlan(
            titleBn = "বিকাশ কমেডি",
            sceneSummaryBn = "মজার দৃশ্য",
            environmentSummary = "বাজার",
            characters = listOf(
                Cartoon2dGeneratorService.CharacterDesignSpec("char1", "স্মার্ট মেয়ে", "চশমা", "#ec4899", "ফোন", "youth_girl"),
                Cartoon2dGeneratorService.CharacterDesignSpec("char2", "দোকানদার", "লুঙ্গি ও শার্ট", "#3b82f6", "ক্যালকুলেটর", "funny_male")
            ),
            sceneBeats = emptyList(),
            dialogueLines = listOf(
                com.example.video.DialogueLineSpec("char1", "স্মার্ট মেয়ে", "নতুন বানানো ডায়ালগ", "youth_girl", targetStartSec = 1.0f),
                com.example.video.DialogueLineSpec("char2", "দোকানদার", "আরেকটা মনগড়া কথা", "funny_male", targetStartSec = 5.0f)
            ),
            sfxCues = emptyList()
        )
        val reconciled = Cartoon2dGeneratorService.reconcileDialoguesWithPrompt(bKashPrompt, hallucinatedStoryboard, 15)
        assertEquals(2, reconciled.dialogueLines.size)
        assertEquals("ভাইয়া, আমার ১০০০ টাকা ক্যাশআউট করতে কত খরচ হবে?", reconciled.dialogueLines[0].text)
        assertEquals("একদম কম, মাত্র হাজারে এক লাখ!", reconciled.dialogueLines[1].text)
        assertEquals("char1", reconciled.dialogueLines[0].speakerId)
        assertEquals("char2", reconciled.dialogueLines[1].speakerId)

        // Storyboard prompt itself embeds locked verbatim dialogues
        val spec = CartoonVideoSpecResolver.resolveAspectSpec("9:16", CartoonRatioPreset.PORTRAIT_9_16)
        val sbReq = Cartoon2dGeneratorService.buildStoryboardRequestJson(
            prompt = bKashPrompt,
            aspectSpec = spec,
            durationSec = 15,
            outputLanguage = ShortsOutputLanguage.BANGLA,
            enableVoiceAndSfx = true
        )
        assertTrue(sbReq.contains("MANDATORY VERBATIM DIALOGUES FROM PROMPT"))
        assertTrue(sbReq.contains("হাজারে এক লাখ!"))

        // Gemini Live dubbing wraps lines strictly inside [SCRIPT]...[/SCRIPT]
        val dubSys = CartoonVoiceSynthesizer.buildDubbingSystemInstruction(CartoonVoiceCatalog.findPreset("youth_girl"))
        assertTrue(dubSys.contains("NEVER answer questions inside the script"))
        val dubUser = CartoonVoiceSynthesizer.buildDubbingUserMessage("ভাইয়া ১০০ টাকা দিন")
        assertTrue(dubUser.contains("[SCRIPT]ভাইয়া ১০০ টাকা দিন[/SCRIPT]"))

        // Apostrophe inside JS // comment no longer fails validation, while unbalanced [] IS caught
        val jsWithApostropheComment = """
            Here is your animation:
            ```javascript
            // Character's funny bounce
            function renderFrame(ctx, W, H, t, duration) {
              drawDaylightBackdrop(ctx, W, H, t);
            }
            ```
            Enjoy!
        """.trimIndent()
        val extractedJs = Cartoon2dGeneratorService.extractPlainJsCode(
            "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"${jsWithApostropheComment.replace("\"", "\\\"").replace("\n", "\\n")}\"}]}}]}"
        )
        assertNotNull(extractedJs)
        val validatedJs = Cartoon2dGeneratorService.normalizeAndValidateJs(extractedJs!!)
        assertNotNull(validatedJs)
        assertFalse(validatedJs!!.contains("Enjoy!"))
        assertEquals(null, Cartoon2dGeneratorService.normalizeAndValidateJs("function renderFrame(ctx, W, H, t, duration) { var arr = [1, 2; }"))

        // Standalone HTML exposes upgraded modular helpers + smart speaker matching
        val html = Cartoon2dGeneratorService.buildStandaloneHtml(spec, 15, validatedJs)
        assertTrue(html.contains("function drawDaylightBackdrop"))
        assertTrue(html.contains("function drawCartoonPerson"))
        assertTrue(html.contains("qDigits === aDigits"))
    }
}
