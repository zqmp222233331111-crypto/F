package com.example

import com.example.busgame.BangladeshiRoute
import com.example.busgame.BusLivery
import com.example.busgame.BusNpcCatalog
import com.example.busgame.HotelFoodItem
import com.example.busgame.defaultPassengers
import com.example.data.ApiKeyVerifier
import com.example.data.GeminiModelResolver
import com.example.data.KeyVerificationResult
import com.example.data.SensitiveDataFilter
import com.example.data.UserSettings
import com.example.data.db.ChatMessageEntity
import com.example.data.db.CustomCharacterEntity
import com.example.data.db.MemoryEntity
import com.example.live.CallAutoMemorySummarizer
import com.example.live.LiveToolDeclarations
import com.example.live.LiveWebSearchService
import com.example.live.TextChatService
import com.example.persona.AyeshaEmotion
import com.example.persona.AyeshaMode
import com.example.persona.AyeshaOutfit
import com.example.persona.BondStage
import com.example.persona.DateScenario
import com.example.persona.GirlProfiles
import com.example.persona.OutfitRomanceTier
import com.example.persona.SystemInstructionBuilder
import com.example.persona.VoiceCatalog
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
    fun `sensitive data filter protects memory against passwords, pins, and OTPs`() {
        assertTrue(SensitiveDataFilter.isSensitiveMemoryAttempt("otp_code", "482910"))
        assertTrue(SensitiveDataFilter.isSensitiveMemoryAttempt("bank_pin", "1234"))
        assertFalse(SensitiveDataFilter.isSensitiveMemoryAttempt("favorite_tea", "মসলা চা"))
    }

    @Test
    fun `only 3 dating modes exist, legacy IDs default to Girlfriend, and bond stages progress with points`() {
        assertEquals(3, AyeshaMode.entries.size)
        assertEquals(
            listOf(AyeshaMode.GIRLFRIEND, AyeshaMode.WIFE, AyeshaMode.CUSTOM),
            AyeshaMode.entries.toList()
        )
        assertEquals(AyeshaMode.GIRLFRIEND, AyeshaMode.fromId("assistant"))
        assertEquals(AyeshaMode.GIRLFRIEND, AyeshaMode.fromId("islamic"))
        assertEquals(AyeshaMode.GIRLFRIEND, AyeshaMode.fromId("boyfriend"))
        assertEquals(AyeshaMode.GIRLFRIEND, AyeshaMode.fromId(null))
        assertEquals(AyeshaMode.WIFE, AyeshaMode.fromId("wife"))
        assertEquals(AyeshaMode.CUSTOM, AyeshaMode.fromId("custom"))

        assertEquals(BondStage.FIRST_SPARK, BondStage.fromPoints(0))
        assertEquals(BondStage.GROWING_PULL, BondStage.fromPoints(45))
        assertEquals(BondStage.DEEP_LOVE, BondStage.fromPoints(95))
        assertEquals(BondStage.SOUL_BOND, BondStage.fromPoints(200))
        assertEquals(BondStage.INSEPARABLE, BondStage.fromPoints(350))
        assertEquals(DateScenario.RAINY_EVENING, DateScenario.fromId("rainy_evening"))
    }

    @Test
    fun `live tool declarations keep only 5 companion tools with zero phone control or shorts tools`() {
        val withMemory = LiveToolDeclarations.expectedFunctionToolNames(includeMemoryTools = true)
        assertEquals(
            listOf("web_search", "change_ayesha_outfit", "set_ayesha_emotion", "save_memory", "delete_memory"),
            withMemory
        )
        val withoutMemory = LiveToolDeclarations.expectedFunctionToolNames(includeMemoryTools = false)
        assertEquals(
            listOf("web_search", "change_ayesha_outfit", "set_ayesha_emotion"),
            withoutMemory
        )
    }

    @Test
    fun `character outfit mapping, verified landmarks, figure attraction, and 3-mode instructions work cleanly`() {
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

        AyeshaOutfit.entries.forEach { outfit ->
            assertTrue("${outfit.id} drawable valid", outfit.drawableRes != 0)
            assertTrue(
                "${outfit.id} details non-blank",
                outfit.styleDetailsBn.isNotBlank() &&
                    outfit.figureAttractionBn.isNotBlank() &&
                    outfit.charmCueBn.isNotBlank()
            )
            assertTrue(
                "${outfit.id} eyes order",
                outfit.leftEyeX < outfit.mouthCenterX && outfit.mouthCenterX < outfit.rightEyeX
            )
            assertTrue(
                "${outfit.id} vertical anatomy",
                outfit.eyeCenterY < outfit.mouthCenterY &&
                    outfit.mouthCenterY < outfit.chinY &&
                    outfit.chinY < outfit.neckY &&
                    outfit.neckY < outfit.shoulderY
            )
            assertTrue("${outfit.id} mouth width", outfit.mouthHalfW in 0.03f..0.10f)
        }

        assertEquals(OutfitRomanceTier.BOLD_FIRE, AyeshaOutfit.MAGENTA_HALTER_SAREE.romanceTier)
        assertEquals(OutfitRomanceTier.PASSIONATE_ALLURE, AyeshaOutfit.ROYAL_BLUE_SAREE.romanceTier)
        assertEquals(OutfitRomanceTier.INTIMATE_TENDER, AyeshaOutfit.WHITE_FLORAL.romanceTier)

        val gfInstruction = SystemInstructionBuilder.build(
            settings = UserSettings(memoryEnabled = true, bondPoints = 100, selectedDateScenarioId = "rainy_evening"),
            mode = AyeshaMode.GIRLFRIEND,
            customCharacter = null,
            memories = listOf(MemoryEntity(characterId = "mode_girlfriend", factKey = "name", factValue = "রাফি")),
            effectiveVoice = VoiceCatalog.findByName("Sulafat"),
            initialOutfit = AyeshaOutfit.MAGENTA_HALTER_SAREE
        )
        assertTrue(gfInstruction.contains("STRICT ZERO-CALL RULE"))
        assertTrue(gfInstruction.contains("বস"))
        assertTrue(gfInstruction.contains("BODY-DENIAL COUNTER-CHALLENGE"))
        assertTrue(gfInstruction.contains("EVERYTHING HAPPENING IS 100% REAL RIGHT NOW"))
        assertTrue(gfInstruction.contains("OUTFIT ROMANCE INTENSITY"))
        assertTrue(gfInstruction.contains("2X RECIPROCITY RULE"))
        assertTrue(gfInstruction.contains("MUTUAL ATTRACTION"))
        assertTrue(gfInstruction.contains("GIRLFRIEND-STYLE FIGHTING"))
        assertTrue(gfInstruction.contains("গভীর ভালোবাসা"))
        assertTrue(gfInstruction.contains("বৃষ্টির সন্ধ্যা"))
        assertTrue(gfInstruction.contains("CURRENTLY WEARING RIGHT NOW: `magenta_halter_saree`"))
        assertTrue(gfInstruction.contains("রাফি"))
        assertTrue(gfInstruction.contains("999"))

        val gfGreeting = SystemInstructionBuilder.buildInitialGreeting(
            AyeshaMode.GIRLFRIEND,
            null,
            DateScenario.RAINY_EVENING,
            BondStage.DEEP_LOVE
        )
        assertTrue(gfGreeting.contains("বস"))
        assertTrue(gfGreeting.contains("বৃষ্টির সন্ধ্যা"))

        val wifeInstruction = SystemInstructionBuilder.build(
            settings = UserSettings(bondPoints = 200),
            mode = AyeshaMode.WIFE,
            customCharacter = null,
            memories = emptyList(),
            effectiveVoice = VoiceCatalog.findByName("Sulafat"),
            initialOutfit = AyeshaOutfit.ROYAL_BLUE_SAREE
        )
        assertTrue(wifeInstruction.contains("সোনা"))
        assertTrue(wifeInstruction.contains("WIFE-STYLE FIGHTING"))
        assertTrue(wifeInstruction.contains("প্রাণের বাঁধন"))
        assertTrue(wifeInstruction.contains("royal_blue_saree"))

        val wifeGreeting = SystemInstructionBuilder.buildInitialGreeting(AyeshaMode.WIFE, null)
        assertTrue(wifeGreeting.contains("সোনা"))
    }

    @Test
    fun `custom character preserves 10000 character description and user address in system instruction`() {
        val longDescription = "ক".repeat(10_000)
        val customChar = CustomCharacterEntity(
            id = "custom_1",
            name = "তানিয়া",
            relationshipRole = "প্রিয়তমা",
            callUserAs = "জান",
            language = "বাংলাদেশি বাংলা",
            voiceName = "Sulafat",
            interests = "কবিতা, বৃষ্টি",
            description = longDescription,
            funLevel = 0.7f,
            emotionLevel = 0.9f,
            seriousnessLevel = 0.3f,
            talkativenessLevel = 0.8f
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
        assertTrue(instruction.contains("জান"))
        assertTrue(instruction.contains("আমির ইসলাম"))
        assertTrue(instruction.contains("SILENT UNLESS DIRECTLY ASKED"))

        val customGreeting = SystemInstructionBuilder.buildInitialGreeting(AyeshaMode.CUSTOM, customChar)
        assertTrue(customGreeting.contains("তানিয়া"))
        assertTrue(customGreeting.contains("জান"))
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
                      { "text": "{\"lastCallSummary\":\"দুজন মিলে বৃষ্টির দিনের গল্প ও পছন্দের গান নিয়ে কথা হয়েছে।\",\"facts\":[{\"key\":\"favorite_color\",\"value\":\"নীল\"}]}" }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()
        val facts = CallAutoMemorySummarizer.parseSummarizerResponse(memRaw)
        assertEquals(2, facts.size)
        assertEquals("last_call_summary", facts[0].key)
        assertEquals("favorite_color", facts[1].key)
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
    fun `voice catalog includes 14 unique female gemini voices and falls back safely`() {
        assertEquals(14, VoiceCatalog.femaleVoices.size)
        assertEquals(14, VoiceCatalog.allVoices.size)
        assertEquals(14, VoiceCatalog.allVoices.map { it.name }.distinct().size)
        assertEquals("Zephyr", VoiceCatalog.findByName("zephyr").name)
        assertEquals("Kore", VoiceCatalog.findByName("Kore").name)
        assertEquals("Sulafat", VoiceCatalog.findByName("Puck").name)
    }

    @Test
    fun `23 girl profiles have unique names, outfits, and distinct edited voice signatures with continuity`() {
        val girls = GirlProfiles.all
        assertEquals(23, girls.size)
        assertEquals(23, girls.map { it.id }.distinct().size)
        assertEquals(23, girls.map { it.nameBn }.distinct().size)
        assertEquals(AyeshaOutfit.entries.toSet(), girls.map { it.outfit }.toSet())

        // Every one of the 23 girls must have a distinct (voiceName, voicePitch, voiceSpeed) edit
        val voiceSignatures = girls.map { "${it.voiceName}_${it.voicePitch}_${it.voiceSpeed}" }.distinct()
        assertEquals(23, voiceSignatures.size)
        assertEquals(14, girls.map { it.voiceName }.distinct().size)

        val tania = GirlProfiles.findById("girl_02_tania")
        assertEquals("তানিয়া", tania.nameBn)

        val continuityMessages = listOf(
            ChatMessageEntity(
                id = 1L,
                profileId = tania.id,
                sender = ChatMessageEntity.SENDER_USER,
                text = "হলুদ ড্রেসে তোমাকে খুব মিষ্টি লাগছে তানিয়া",
                source = ChatMessageEntity.SOURCE_TEXT
            ),
            ChatMessageEntity(
                id = 2L,
                profileId = tania.id,
                sender = ChatMessageEntity.SENDER_GIRL,
                text = "বস, একটু কাছে এসে বলো না কথাটা!",
                source = ChatMessageEntity.SOURCE_TEXT
            )
        )
        val instruction = SystemInstructionBuilder.build(
            settings = UserSettings(),
            mode = AyeshaMode.GIRLFRIEND,
            customCharacter = null,
            memories = emptyList(),
            effectiveVoice = VoiceCatalog.findByName(tania.voiceName),
            initialOutfit = tania.outfit,
            girlProfile = tania,
            recentChatMessages = continuityMessages
        )
        assertTrue(instruction.contains("তানিয়া"))
        assertTrue(instruction.contains("SEAMLESS CONVERSATION CONTINUITY"))
        assertTrue(instruction.contains("হলুদ ড্রেসে তোমাকে খুব মিষ্টি লাগছে"))

        val replyJson = """{"candidates":[{"content":{"parts":[{"text":"এই বস, কথাটা আবার বলো তো!"}]}}]}"""
        assertEquals("এই বস, কথাটা আবার বলো তো!", TextChatService.parseReplyText(replyJson))
    }

    @Test
    fun `bangladeshi bus simulator routes, bridges, liveries, hotel foods, and npcs are properly configured`() {
        assertEquals(3, BangladeshiRoute.entries.size)
        assertTrue(BangladeshiRoute.DHAKA_KISHOREGANJ.bannerBn.contains("ভৈরব সেতু"))
        assertTrue(BangladeshiRoute.DHAKA_BARISHAL.bannerBn.contains("পদ্মা সেতু"))
        assertEquals(4, BusLivery.entries.size)
        assertEquals(4, HotelFoodItem.entries.size)
        assertEquals(5, defaultPassengers().size)
        assertTrue(defaultPassengers().any { it.isModernFemale && it.nameBn == "তানিশা" })
        assertTrue(BusNpcCatalog.helperSuman.cannedFunnyResponsesBn.isNotEmpty())
        assertTrue(BusNpcCatalog.hotelMaster.cannedFunnyResponsesBn.isNotEmpty())
        assertTrue(BusNpcCatalog.tanishaStop.isModernFemale)
    }
}
