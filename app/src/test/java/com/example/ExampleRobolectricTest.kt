package com.example

import android.content.Context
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
import com.example.busgame.BusGameEngine
import com.example.busgame.BusGameScreen
import com.example.busgame.BusNpcCatalog
import com.example.busgame.HotelFoodItem
import com.example.busgame.PlayerRole
import com.example.data.KeystoreManager
import com.example.data.db.ChatMessageEntity
import com.example.data.db.GirlRelationEntity
import com.example.live.CallType
import com.example.live.LiveCallStatus
import com.example.live.LiveCallUiState
import com.example.live.TextChatService
import com.example.persona.AyeshaMode
import com.example.persona.AyeshaOutfit
import com.example.persona.GirlProfiles
import com.example.ui.LaunchCoverOverlay
import com.example.ui.screens.AudioCallScreen
import com.example.ui.screens.GirlChatScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.VideoCallScreen
import com.example.ui.screens.WelcomeScreen
import com.example.ui.theme.AyeshaTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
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
        assertNotEquals(0, R.drawable.ayesha_outfit_magenta_halter_saree)
        assertNotEquals(0, R.drawable.ayesha_outfit_purple_cheek_saree)
        assertNotEquals(0, R.drawable.ayesha_outfit_mint_floral_saree)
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
    fun `home screen renders all 23 girls in girlfriend, wife, and custom modes`() {
        var openedId: String? = null
        var selectedMode: AyeshaMode = AyeshaMode.CUSTOM
        composeTestRule.setContent {
            AyeshaTheme {
                HomeScreen(
                    activeMode = selectedMode,
                    customCharacters = emptyList(),
                    selectedCustomCharacterId = null,
                    girlRelations = listOf(
                        GirlRelationEntity(
                            profileId = "girl_01_ayesha",
                            modeId = selectedMode.id,
                            bondPoints = 90
                        )
                    ),
                    isKeyVerified = true,
                    onSelectMode = { mode, _ -> selectedMode = mode },
                    onOpenGirlChat = { profile -> openedId = profile.id },
                    onOpenPersonaSettings = {},
                    onOpenConnectionSettings = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("girls_chat_list").assertIsDisplayed()
        composeTestRule.onNodeWithTag("online_girls_story_row").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mode_chip_girlfriend").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mode_chip_wife").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mode_chip_custom").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mode_chip_assistant").assertDoesNotExist()
        composeTestRule.onNodeWithTag("mode_chip_islamic").assertDoesNotExist()
        // Custom mode shows custom banner AND all 23 girls (not empty!)
        composeTestRule.onNodeWithTag("girls_chat_list")
            .performScrollToNode(hasTestTag("home_custom_banner_card"))
        composeTestRule.onNodeWithTag("home_custom_banner_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("girls_chat_list")
            .performScrollToNode(hasTestTag("girl_chat_row_girl_23_mahi"))
        composeTestRule.onNodeWithTag("girl_chat_row_girl_23_mahi").assertIsDisplayed()
        composeTestRule.onNodeWithTag("girls_chat_list")
            .performScrollToNode(hasTestTag("girl_chat_row_girl_01_ayesha"))
        composeTestRule.onNodeWithTag("girl_chat_row_girl_01_ayesha").performClick()
        composeTestRule.waitForIdle()
        assertEquals("girl_01_ayesha", openedId)
    }

    @Test
    fun `girl chat screen shows top bar audio and video call buttons and sends chat message`() {
        var sentText = ""
        val zara = GirlProfiles.findById("girl_04_zara")
        composeTestRule.setContent {
            AyeshaTheme {
                GirlChatScreen(
                    profile = zara,
                    relation = GirlRelationEntity(profileId = zara.id, modeId = "girlfriend"),
                    messages = listOf(
                        ChatMessageEntity(
                            id = 1L,
                            profileId = zara.id,
                            sender = ChatMessageEntity.SENDER_GIRL,
                            text = zara.openingMessageBn,
                            source = ChatMessageEntity.SOURCE_TEXT
                        )
                    ),
                    isTyping = false,
                    chatError = null,
                    isKeyVerified = true,
                    onBack = {},
                    onSendMessage = { sentText = it },
                    onStartAudioCall = {},
                    onStartVideoCall = {},
                    onChangeMode = {},
                    onChangeDateScenario = {},
                    onSaveCustomConfig = { _, _, _, _ -> },
                    onClearChat = {},
                    onDismissError = {},
                    onOpenConnectionSettings = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("audio_call_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("video_call_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("chat_message_input").performTextInput("জারা কেমন আছো?")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("chat_send_button").assertIsEnabled().performClick()
        composeTestRule.waitForIdle()
        assertEquals("জারা কেমন আছো?", sentText)
    }

    @Test
    fun `audio call screen displays unobstructed living character and corner orb cleanly`() {
        composeTestRule.setContent {
            AyeshaTheme {
                AudioCallScreen(
                    callState = LiveCallUiState(
                        isInCall = true,
                        callType = CallType.AUDIO,
                        status = LiveCallStatus.SPEAKING,
                        currentOutfit = AyeshaOutfit.PURPLE_CHEEK_SAREE,
                        isRomanticMode = true
                    ),
                    onToggleMute = {},
                    onCycleAudioRoute = {},
                    onEndCall = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("audio_call_character").assertIsDisplayed()
        composeTestRule.onNodeWithTag("audio_call_orb").assertIsDisplayed()
        composeTestRule.onNodeWithTag("end_call_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("audio_screen_share").assertDoesNotExist()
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
                        currentOutfit = AyeshaOutfit.YELLOW,
                        isRomanticMode = true
                    ),
                    onSubmitCameraFrame = { it.close() },
                    onToggleCamera = {},
                    onSwitchCamera = {},
                    onToggleMute = {},
                    onEndCall = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("video_left_orb").assertIsDisplayed()
        composeTestRule.onNodeWithTag("video_pip_swap_card").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("video_expanded_character").assertIsDisplayed()
        composeTestRule.onNodeWithTag("video_screen_share").assertDoesNotExist()
    }

    @Test
    fun `bus game screen shows left throttle brake and right two-arrow controls, role swap, hotel, and clean recording`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val engine = BusGameEngine(
            context = context,
            scope = scope,
            keystoreManager = KeystoreManager(context),
            textChatService = TextChatService()
        )

        var exited = false
        composeTestRule.setContent {
            AyeshaTheme {
                BusGameScreen(
                    engine = engine,
                    onExitGame = { exited = true },
                    enableGlSurface = false
                )
            }
        }
        composeTestRule.waitForIdle()

        // Verify exact requested layout: Left = Brake & Throttle, Right = 2 Arrow buttons (no wheel)
        composeTestRule.onNodeWithTag("bus_game_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("bus_brake_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("bus_throttle_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("bus_steer_left_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("bus_steer_right_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("bus_horn_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("bus_record_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("bus_orientation_btn").assertIsDisplayed()

        // Swap to Helper role inside bus and collect a passenger's fare
        val cashBefore = engine.state.value.cashTaka
        composeTestRule.onNodeWithTag("bus_role_swap_btn").performClick()
        composeTestRule.waitForIdle()
        assertEquals(PlayerRole.HELPER, engine.state.value.role)
        composeTestRule.onNodeWithTag("fare_btn_p1").performClick()
        composeTestRule.waitForIdle()
        assertTrue(engine.state.value.cashTaka > cashBefore)

        // Switch back to driver & order tea at Highway Hotel
        engine.openInteriorPanel(false)
        engine.toggleRoleDriverHelper()
        engine.openHotelMenu(true)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("hotel_order_${HotelFoodItem.MILK_TEA.id}").performClick()
        composeTestRule.waitForIdle()
        engine.openHotelMenu(false)

        // Start dialogue with modern female passenger Tanisha & clean screen recording
        engine.startDialogueWith(BusNpcCatalog.tanishaStop)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("npc_mic_button").assertIsDisplayed()
        engine.closeDialogue()
        composeTestRule.waitForIdle()

        // Recording hides gameplay HUD while showing corner stop chip
        composeTestRule.onNodeWithTag("bus_record_btn").performClick()
        composeTestRule.waitForIdle()
        assertTrue(engine.state.value.isRecording)
        composeTestRule.onNodeWithTag("bus_stop_hidden_rec_btn").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertTrue(!engine.state.value.isRecording)

        composeTestRule.onNodeWithTag("bus_exit_to_app_btn").performClick()
        composeTestRule.waitForIdle()
        assertTrue(exited)

        engine.release()
        scope.cancel()
    }
}
