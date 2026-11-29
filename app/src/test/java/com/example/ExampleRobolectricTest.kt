package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.control.PhoneControlUiState
import com.example.live.CallType
import com.example.live.LiveCallStatus
import com.example.live.LiveCallUiState
import com.example.persona.AyeshaOutfit
import com.example.ui.LaunchCoverOverlay
import com.example.ui.screens.AudioCallScreen
import com.example.ui.screens.ShortsAnalyzerScreen
import com.example.ui.screens.VideoCallScreen
import com.example.ui.screens.WelcomeScreen
import com.example.ui.theme.AyeshaTheme
import com.example.video.AttachedSoundCue
import com.example.video.Cartoon2dArtifact
import com.example.video.Cartoon2dGeneratorService
import com.example.video.CartoonRatioPreset
import com.example.video.CartoonVideoSpecResolver
import com.example.video.CreatorChatMessage
import com.example.video.EditedVideoArtifact
import com.example.video.ShortsAnalyzerUiState
import com.example.video.TrendRadarUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `app_name is Bengali Ayesha and outfit drawables exist`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("আয়শা", appName)
        assertNotEquals(0, R.drawable.ayesha_launch_cover)
        assertNotEquals(0, R.drawable.ayesha_outfit_white_floral)
        assertNotEquals(0, R.drawable.ayesha_outfit_yellow)
        assertNotEquals(0, R.drawable.ayesha_outfit_black_heart)
        assertNotEquals(0, R.drawable.ayesha_outfit_red_rose)
    }

    @Test
    fun `welcome screen requires 18 plus checkbox before start`() {
        var started = false
        composeTestRule.setContent {
            AyeshaTheme {
                WelcomeScreen(onStart = { confirmed -> started = confirmed })
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("welcome_start_button").performScrollTo().assertIsNotEnabled()
        composeTestRule.onNodeWithTag("age_18_checkbox").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("welcome_start_button").performScrollTo().assertIsEnabled()
        composeTestRule.onNodeWithTag("welcome_start_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue(started)
    }

    @Test
    fun `launch cover overlay displays photo and dismisses on tap`() {
        var dismissed = false
        composeTestRule.setContent {
            AyeshaTheme {
                LaunchCoverOverlay(onDismiss = { dismissed = true })
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("launch_cover_overlay").performClick()
        composeTestRule.waitForIdle()
        assertTrue(dismissed)
    }

    @Test
    fun `audio call screen shows living character and overlaid orb cleanly without manual outfit button`() {
        composeTestRule.setContent {
            AyeshaTheme {
                AudioCallScreen(
                    callState = LiveCallUiState(
                        isInCall = true,
                        callType = CallType.AUDIO,
                        status = LiveCallStatus.LISTENING,
                        currentOutfit = AyeshaOutfit.PINK_SAREE,
                        isRomanticMode = true
                    ),
                    phoneControlState = PhoneControlUiState(),
                    onToggleMute = {},
                    onCycleAudioRoute = {},
                    onStopTask = {},
                    onResolveConfirmation = {},
                    onEndCall = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("audio_call_character").assertIsDisplayed()
        composeTestRule.onNodeWithTag("audio_call_orb").assertIsDisplayed()
    }

    @Test
    fun `video call screen has left orb and expands corner character on tap`() {
        composeTestRule.setContent {
            AyeshaTheme {
                VideoCallScreen(
                    callState = LiveCallUiState(
                        isInCall = true,
                        callType = CallType.VIDEO,
                        status = LiveCallStatus.SPEAKING,
                        isCameraOn = false,
                        currentOutfit = AyeshaOutfit.YELLOW
                    ),
                    phoneControlState = PhoneControlUiState(),
                    onSubmitCameraFrame = { it.close() },
                    onToggleCamera = {},
                    onSwitchCamera = {},
                    onToggleMute = {},
                    onStopTask = {},
                    onResolveConfirmation = {},
                    onEndCall = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("video_left_orb").assertIsDisplayed()
        composeTestRule.onNodeWithTag("video_pip_swap_card").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("video_expanded_character").assertIsDisplayed()
    }

    @Test
    fun `shorts creator coach chat has top call buttons and sends chat message`() {
        var audioCallClicked = false
        var videoCallClicked = false
        var sentMessage = ""
        composeTestRule.setContent {
            AyeshaTheme {
                ShortsAnalyzerScreen(
                    uiState = ShortsAnalyzerUiState(),
                    trendState = TrendRadarUiState(),
                    creatorAudits = emptyList(),
                    isKeyVerified = true,
                    isPhoneControlReady = true,
                    onSelectSubTab = {},
                    onVideoPicked = {},
                    onClearPendingVideo = {},
                    onSelectLanguage = {},
                    onSendChatMessage = { sentMessage = it },
                    onSelectPlatform = {},
                    onSelectTitleOption = {},
                    onTitleEdited = {},
                    onDescriptionEdited = {},
                    onTrendNicheChange = {},
                    onTrendRegionChange = {},
                    onTrendPlatformChange = {},
                    onFetchTrends = {},
                    onDeleteCreatorAudit = {},
                    onDeleteAllCreatorAudits = {},
                    onStartVoiceAssistCall = { audioCallClicked = true },
                    onStartVideoAssistCall = { videoCallClicked = true },
                    onOpenPhoneControlSettings = {},
                    onOpenConnectionSettings = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("shorts_header_audio_call").performClick()
        composeTestRule.onNodeWithTag("shorts_header_video_call").performClick()
        assertTrue(audioCallClicked)
        assertTrue(videoCallClicked)

        composeTestRule.onNodeWithTag("shorts_chat_input").performTextInput("নতুন হুক লিখে দাও")
        composeTestRule.onNodeWithTag("shorts_send_chat_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals("নতুন হুক লিখে দাও", sentMessage)
    }

    @Test
    fun `shorts chat displays 2d cartoon mode ratio-duration chips and inline artifact export card`() {
        val spec = CartoonVideoSpecResolver.resolveAspectSpec("16:9", CartoonRatioPreset.LANDSCAPE_16_9)
        val js = "function renderFrame(ctx, W, H, t, duration) { ctx.fillStyle = '#0ea5e9'; ctx.fillRect(0, 0, W, H); }"
        val artifact = Cartoon2dArtifact(
            id = "cartoon_test_1",
            titleBn = "নদীর তীরে সূর্যোদয়",
            prompt = "16:9 এ সূর্যোদয় বানাও",
            sceneSummaryBn = "নদীর ওপর লাল সূর্য উঠছে।",
            aspectSpec = spec,
            durationSec = 20,
            htmlDocument = Cartoon2dGeneratorService.buildStandaloneHtml(spec, 20, js),
            jsBody = js
        )

        var toggledMode = false
        var selectedRatio: CartoonRatioPreset? = null
        var exportedId = ""

        composeTestRule.setContent {
            var cartoonMode by remember { mutableStateOf(true) }
            AyeshaTheme {
                ShortsAnalyzerScreen(
                    uiState = ShortsAnalyzerUiState(
                        isCartoonMode = cartoonMode,
                        cartoonRatioPreset = CartoonRatioPreset.AUTO,
                        cartoonDurationSec = 60,
                        chatMessages = listOf(
                            CreatorChatMessage(
                                id = "msg_c1",
                                isUser = false,
                                timestampMillis = 1000L,
                                textBn = "২ডি কার্টুন তৈরি হয়েছে!",
                                cartoonArtifact = artifact
                            )
                        )
                    ),
                    trendState = TrendRadarUiState(),
                    creatorAudits = emptyList(),
                    isKeyVerified = true,
                    isPhoneControlReady = true,
                    onSelectSubTab = {},
                    onVideoPicked = {},
                    onClearPendingVideo = {},
                    onSelectLanguage = {},
                    onSendChatMessage = {},
                    onSelectPlatform = {},
                    onSelectTitleOption = {},
                    onTitleEdited = {},
                    onDescriptionEdited = {},
                    onTrendNicheChange = {},
                    onTrendRegionChange = {},
                    onTrendPlatformChange = {},
                    onFetchTrends = {},
                    onDeleteCreatorAudit = {},
                    onDeleteAllCreatorAudits = {},
                    onStartVoiceAssistCall = {},
                    onStartVideoAssistCall = {},
                    onOpenPhoneControlSettings = {},
                    onOpenConnectionSettings = {},
                    onToggleCartoonMode = {
                        toggledMode = true
                        cartoonMode = !cartoonMode
                    },
                    onSelectCartoonRatio = { selectedRatio = it },
                    onExportCartoonMp4 = { id, _ -> exportedId = id }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("cartoon_ratio_16:9").assertIsDisplayed().performClick()
        assertEquals(CartoonRatioPreset.LANDSCAPE_16_9, selectedRatio)
        composeTestRule.onNodeWithTag("cartoon_duration_60").assertIsDisplayed()

        // Collapse drawer so the inline 2D card fits comfortably on Robolectric's compact viewport
        composeTestRule.onNodeWithTag("shorts_cartoon_mode_chip").assertIsDisplayed().performClick()
        assertTrue(toggledMode)
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("shorts_chat_list")
            .performScrollToNode(hasTestTag("cartoon_artifact_card_cartoon_test_1"))
        composeTestRule.onNodeWithTag("cartoon_artifact_card_cartoon_test_1").assertExists()
        composeTestRule.onNodeWithTag("cartoon_stage_cartoon_test_1").assertExists()
        composeTestRule.onNodeWithTag("cartoon_export_mp4_cartoon_test_1").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals("cartoon_test_1", exportedId)
    }

    @Test
    fun `sound studio sheet switches between offline SFX and online meme search and attaches sound cue`() {
        var attachedCue: AttachedSoundCue? = null
        composeTestRule.setContent {
            var cues by remember { mutableStateOf(emptyList<AttachedSoundCue>()) }
            AyeshaTheme {
                ShortsAnalyzerScreen(
                    uiState = ShortsAnalyzerUiState(
                        isCartoonMode = true,
                        cartoonVoiceAndSfxEnabled = true,
                        attachedSfxCues = cues
                    ),
                    trendState = TrendRadarUiState(),
                    creatorAudits = emptyList(),
                    isKeyVerified = true,
                    isPhoneControlReady = true,
                    onSelectSubTab = {},
                    onVideoPicked = {},
                    onClearPendingVideo = {},
                    onSelectLanguage = {},
                    onSendChatMessage = {},
                    onSelectPlatform = {},
                    onSelectTitleOption = {},
                    onTitleEdited = {},
                    onDescriptionEdited = {},
                    onTrendNicheChange = {},
                    onTrendRegionChange = {},
                    onTrendPlatformChange = {},
                    onFetchTrends = {},
                    onDeleteCreatorAudit = {},
                    onDeleteAllCreatorAudits = {},
                    onStartVoiceAssistCall = {},
                    onStartVideoAssistCall = {},
                    onOpenPhoneControlSettings = {},
                    onOpenConnectionSettings = {},
                    onAttachSoundCue = {
                        attachedCue = it
                        cues = cues + it
                    }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("cartoon_voice_sfx_chip").assertIsDisplayed()
        composeTestRule.onNodeWithTag("studio_mic_chip").assertIsDisplayed()
        composeTestRule.onNodeWithTag("shorts_sound_studio_chip").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("sfx_tab_offline").assertIsDisplayed()
        composeTestRule.onNodeWithTag("sfx_preset_add_boing").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertEquals("boing", attachedCue?.presetId)

        composeTestRule.onNodeWithTag("sfx_tab_online").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("sfx_search_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("sfx_search_button").assertIsDisplayed()
    }

    @Test
    fun `video attachment exposes edit mode chips and inline edited video card triggers re-edit and analyze`() {
        val edited = EditedVideoArtifact(
            id = "edit_1",
            titleBn = "৯:১৬ ফাস্ট রিলস",
            editSummaryBn = "প্রথম ২ সেকেন্ড কাটা হয়েছে ও ১.৫x স্পিড দেওয়া হয়েছে।",
            sourceName = "clip.mp4",
            outputContentUri = "content://media/external/video/media/42",
            outputFileName = "Ayesha_Edit_123.mp4",
            aspectLabel = "9:16",
            durationMs = 8000L
        )

        var editModeToggledTo: Boolean? = null
        var reEditUri = ""
        var analyzeUri = ""

        composeTestRule.setContent {
            var isEditMode by remember { mutableStateOf(false) }
            AyeshaTheme {
                ShortsAnalyzerScreen(
                    uiState = ShortsAnalyzerUiState(
                        selectedVideoUri = "content://media/external/video/media/10",
                        selectedVideoName = "raw_clip.mp4",
                        selectedVideoSizeBytes = 2_400_000L,
                        selectedVideoDurationMs = 12_000L,
                        isVideoEditMode = isEditMode,
                        chatMessages = listOf(
                            CreatorChatMessage(
                                id = "msg_edit_1",
                                isUser = false,
                                timestampMillis = 2000L,
                                textBn = "আপনার ভিডিও এডিট সম্পন্ন!",
                                editedVideoArtifact = edited
                            )
                        )
                    ),
                    trendState = TrendRadarUiState(),
                    creatorAudits = emptyList(),
                    isKeyVerified = true,
                    isPhoneControlReady = true,
                    onSelectSubTab = {},
                    onVideoPicked = {},
                    onClearPendingVideo = {},
                    onSelectLanguage = {},
                    onSendChatMessage = {},
                    onSelectPlatform = {},
                    onSelectTitleOption = {},
                    onTitleEdited = {},
                    onDescriptionEdited = {},
                    onTrendNicheChange = {},
                    onTrendRegionChange = {},
                    onTrendPlatformChange = {},
                    onFetchTrends = {},
                    onDeleteCreatorAudit = {},
                    onDeleteAllCreatorAudits = {},
                    onStartVoiceAssistCall = {},
                    onStartVideoAssistCall = {},
                    onOpenPhoneControlSettings = {},
                    onOpenConnectionSettings = {},
                    onSetVideoEditMode = {
                        isEditMode = it
                        editModeToggledTo = it
                    },
                    onReEditVideo = { reEditUri = it },
                    onUseCartoonForShortsAnalysis = { analyzeUri = it }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("video_action_analyze_chip").assertIsDisplayed()
        composeTestRule.onNodeWithTag("video_action_edit_chip").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertEquals(true, editModeToggledTo)

        composeTestRule.onNodeWithTag("shorts_chat_list")
            .performScrollToNode(hasTestTag("edited_video_card_edit_1"))
        composeTestRule.onNodeWithTag("edited_video_card_edit_1").assertExists()
        composeTestRule.onNodeWithTag("edited_video_reedit_edit_1").performScrollTo().performClick()
        assertEquals(edited.outputContentUri, reEditUri)

        composeTestRule.onNodeWithTag("edited_video_analyze_edit_1").performScrollTo().performClick()
        assertEquals(edited.outputContentUri, analyzeUri)
    }
}
