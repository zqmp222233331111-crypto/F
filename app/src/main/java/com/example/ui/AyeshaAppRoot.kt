package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.busgame.BusGameScreen
import com.example.live.CallType
import com.example.persona.GirlProfiles
import com.example.ui.components.AyeshaIcons
import com.example.ui.components.RelationshipNoticeDialog
import com.example.ui.screens.ApiKeyScreen
import com.example.ui.screens.AudioCallScreen
import com.example.ui.screens.GirlChatScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PermissionsSetupScreen
import com.example.ui.screens.SettingsConnectionSubScreen
import com.example.ui.screens.SettingsHomeScreen
import com.example.ui.screens.SettingsMemorySubScreen
import com.example.ui.screens.SettingsPermissionsBatterySubScreen
import com.example.ui.screens.SettingsPersonaSubScreen
import com.example.ui.screens.SettingsSubPage
import com.example.ui.screens.SettingsThemeAboutSubScreen
import com.example.ui.screens.SettingsVoiceSubScreen
import com.example.ui.screens.VideoCallScreen
import com.example.ui.screens.WelcomeScreen
import com.example.ui.theme.AyeshaTheme
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavySurface
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf

enum class MainTab(
    val titleBn: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    HOME("চ্যাট", Icons.Filled.Home, AyeshaIcons.HomeOutlined, "tab_home"),
    BUS_GAME("বাস গেম", AyeshaIcons.DirectionsBus, AyeshaIcons.DirectionsBus, "tab_bus_game"),
    HISTORY("ইতিহাস", AyeshaIcons.History, AyeshaIcons.History, "tab_history"),
    SETTINGS("সেটিংস", Icons.Filled.Settings, AyeshaIcons.SettingsOutlined, "tab_settings")
}

@Composable
fun AyeshaAppRoot(viewModel: AyeshaViewModel) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val callState by viewModel.callState.collectAsStateWithLifecycle()
    val apiKeyVerifyState by viewModel.apiKeyVerifyState.collectAsStateWithLifecycle()
    val permissions by viewModel.permissions.collectAsStateWithLifecycle()
    val customCharacters by viewModel.customCharacters.collectAsStateWithLifecycle()
    val memories by viewModel.allMemories.collectAsStateWithLifecycle()
    val callHistory by viewModel.callHistory.collectAsStateWithLifecycle()
    val girlRelations by viewModel.girlRelations.collectAsStateWithLifecycle()
    val activeChatProfileId by viewModel.activeChatProfileId.collectAsStateWithLifecycle()
    val isSendingChatMessage by viewModel.isSendingChatMessage.collectAsStateWithLifecycle()
    val chatError by viewModel.chatError.collectAsStateWithLifecycle()
    val playingVoiceName by viewModel.playingVoiceName.collectAsStateWithLifecycle()
    val voiceSampleError by viewModel.voiceSampleError.collectAsStateWithLifecycle()
    val relationshipNoticeMode by viewModel.showRelationshipNoticeMode.collectAsStateWithLifecycle()

    val activeChatMessages by remember(activeChatProfileId) {
        val pid = activeChatProfileId
        if (pid != null) viewModel.observeChatMessages(pid) else flowOf(emptyList())
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    LaunchedEffect(Unit) {
        viewModel.refreshPermissions(context)
    }

    val isKeyVerified = settings.apiKeyVerified && viewModel.hasStoredApiKey()

    var currentTab by remember { mutableStateOf(MainTab.HOME) }
    var activeSettingsSubPage by remember { mutableStateOf<SettingsSubPage?>(null) }
    var showLaunchSplash by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        delay(1450)
        showLaunchSplash = false
    }

    AyeshaTheme(accentTheme = settings.accentTheme) {
        Box(modifier = Modifier.fillMaxSize()) {
            when {
                callState.isInCall && callState.callType == CallType.AUDIO -> {
                    AudioCallScreen(
                        callState = callState,
                        onToggleMute = { viewModel.liveSessionManager.toggleMute() },
                        onCycleAudioRoute = { viewModel.liveSessionManager.cycleAudioRoute() },
                        onEndCall = { viewModel.liveSessionManager.endCall() }
                    )
                }

                callState.isInCall && callState.callType == CallType.VIDEO -> {
                    VideoCallScreen(
                        callState = callState,
                        onSubmitCameraFrame = { viewModel.liveSessionManager.submitCameraFrame(it) },
                        onToggleCamera = { viewModel.liveSessionManager.toggleCamera() },
                        onSwitchCamera = { viewModel.liveSessionManager.switchCameraFacing() },
                        onToggleMute = { viewModel.liveSessionManager.toggleMute() },
                        onEndCall = { viewModel.liveSessionManager.endCall() }
                    )
                }

                !settings.welcomeCompleted -> {
                    WelcomeScreen(
                        onStart = { ageConfirmed ->
                            viewModel.completeWelcome(ageConfirmed)
                        }
                    )
                }

                !isKeyVerified -> {
                    ApiKeyScreen(
                        isKeyVerified = false,
                        initialMaskedPreview = viewModel.getMaskedApiKeyPreview(),
                        verifyState = apiKeyVerifyState,
                        onVerifyAndSave = { key -> viewModel.verifyAndSaveApiKey(key) }
                    )
                }

                !settings.permissionsStepCompleted -> {
                    PermissionsSetupScreen(
                        permissions = permissions,
                        onRefreshPermissions = { viewModel.refreshPermissions(context) },
                        onFinish = { viewModel.completePermissionsStep() }
                    )
                }

                else -> {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val useNavRail = maxWidth >= 700.dp

                        val subPage = activeSettingsSubPage
                        val chatPid = activeChatProfileId
                        if (currentTab == MainTab.BUS_GAME) {
                            BusGameScreen(
                                engine = viewModel.busGameEngine,
                                onExitGame = { currentTab = MainTab.HOME }
                            )
                        } else if (currentTab == MainTab.HOME && chatPid != null) {
                            val profile = GirlProfiles.findById(chatPid)
                            val relation = girlRelations.firstOrNull { it.profileId == profile.id }
                            GirlChatScreen(
                                profile = profile,
                                relation = relation,
                                messages = activeChatMessages,
                                isTyping = isSendingChatMessage,
                                chatError = chatError,
                                isKeyVerified = isKeyVerified,
                                onBack = { viewModel.closeGirlChat() },
                                onSendMessage = { text -> viewModel.sendChatMessage(profile.id, text) },
                                onStartAudioCall = { viewModel.startAudioCall(profile.id) },
                                onStartVideoCall = { viewModel.startVideoCall(profile.id) },
                                onChangeMode = { mode -> viewModel.setGirlMode(profile.id, mode) },
                                onChangeDateScenario = { scenario -> viewModel.setGirlDateScenario(profile.id, scenario) },
                                onSaveCustomConfig = { name, role, callUserAs, desc ->
                                    viewModel.saveGirlCustomConfig(profile.id, name, role, callUserAs, desc)
                                },
                                onClearChat = { viewModel.clearGirlChat(profile.id) },
                                onDismissError = { viewModel.dismissChatError() },
                                onOpenConnectionSettings = {
                                    viewModel.closeGirlChat()
                                    currentTab = MainTab.SETTINGS
                                    activeSettingsSubPage = SettingsSubPage.CONNECTION
                                },
                                fallbackMode = com.example.persona.AyeshaMode.fromId(settings.selectedModeId)
                            )
                        } else if (currentTab == MainTab.SETTINGS && subPage != null) {
                            Scaffold(
                                containerColor = NavyDeep
                            ) { innerPadding ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(innerPadding)
                                ) {
                                    when (subPage) {
                                        SettingsSubPage.CONNECTION -> SettingsConnectionSubScreen(
                                            isKeyVerified = isKeyVerified,
                                            maskedPreview = viewModel.getMaskedApiKeyPreview(),
                                            verifyState = apiKeyVerifyState,
                                            onVerifyAndSave = { viewModel.verifyAndSaveApiKey(it) },
                                            onDeleteKey = {
                                                activeSettingsSubPage = null
                                                viewModel.deleteApiKey()
                                            },
                                            onBack = {
                                                viewModel.resetVerifyState()
                                                activeSettingsSubPage = null
                                            }
                                        )

                                        SettingsSubPage.VOICE -> SettingsVoiceSubScreen(
                                            selectedVoice = settings.selectedVoice,
                                            voicePitch = settings.voicePitch,
                                            voiceSpeed = settings.voiceSpeed,
                                            playingVoiceName = playingVoiceName,
                                            sampleError = voiceSampleError,
                                            onSelectVoice = { viewModel.selectVoice(it) },
                                            onSetVoicePitch = { viewModel.setVoicePitch(it) },
                                            onSetVoiceSpeed = { viewModel.setVoiceSpeed(it) },
                                            onPlaySample = { viewModel.playVoiceSample(it) },
                                            onBack = {
                                                viewModel.stopVoiceSample()
                                                activeSettingsSubPage = null
                                            }
                                        )

                                        SettingsSubPage.PERSONA -> SettingsPersonaSubScreen(
                                            settings = settings,
                                            customCharacters = customCharacters,
                                            onSelectMode = { m, cId -> viewModel.selectMode(m, cId) },
                                            onSetLanguage = { viewModel.setPreferredLanguage(it) },
                                            onSetEmotionLevel = { viewModel.setEmotionLevel(it) },
                                            onSetVoiceMood = { viewModel.setVoiceMood(it) },
                                            onSetTurnPauseMs = { viewModel.setTurnPauseMs(it) },
                                            onSaveCustomCharacter = { id, n, r, cu, l, v, i, d, f, e, s, t ->
                                                viewModel.saveCustomCharacter(id, n, r, cu, l, v, i, d, f, e, s, t)
                                            },
                                            onDeleteCustomCharacter = { viewModel.deleteCustomCharacter(it) },
                                            onTestCustomCharacter = { viewModel.testCustomCharacterCall(it) },
                                            onBack = { activeSettingsSubPage = null }
                                        )

                                        SettingsSubPage.MEMORY -> SettingsMemorySubScreen(
                                            memoryEnabled = settings.memoryEnabled,
                                            memories = memories,
                                            customCharacters = customCharacters,
                                            onToggleMemory = { viewModel.setMemoryEnabled(it) },
                                            onUpdateMemory = { m, v -> viewModel.updateMemory(m, v) },
                                            onDeleteMemory = { viewModel.deleteMemory(it) },
                                            onDeleteAllMemories = { viewModel.deleteAllMemories() },
                                            onBack = { activeSettingsSubPage = null }
                                        )

                                        SettingsSubPage.PERMISSIONS_BATTERY -> SettingsPermissionsBatterySubScreen(
                                            permissions = permissions,
                                            onRefreshPermissions = { viewModel.refreshPermissions(context) },
                                            onBack = { activeSettingsSubPage = null }
                                        )

                                        SettingsSubPage.THEME_ABOUT -> SettingsThemeAboutSubScreen(
                                            accentTheme = settings.accentTheme,
                                            dailyGreetingEnabled = settings.dailyGreetingEnabled,
                                            onSelectTheme = { viewModel.setAccentTheme(it) },
                                            onToggleDailyGreeting = { viewModel.setDailyGreetingEnabled(it) },
                                            onDeleteAllAppData = {
                                                activeSettingsSubPage = null
                                                currentTab = MainTab.HOME
                                                viewModel.deleteAllAppData()
                                            },
                                            onBack = { activeSettingsSubPage = null }
                                        )
                                    }
                                }
                            }
                        } else {
                            Scaffold(
                                containerColor = NavyDeep,
                                bottomBar = {
                                    if (!useNavRail) {
                                        NavigationBar(
                                            containerColor = NavySurface
                                        ) {
                                            MainTab.entries.forEach { tab ->
                                                val selected = currentTab == tab
                                                NavigationBarItem(
                                                    selected = selected,
                                                    onClick = { currentTab = tab },
                                                    icon = {
                                                        Icon(
                                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                            contentDescription = tab.titleBn
                                                        )
                                                    },
                                                    label = { Text(tab.titleBn) },
                                                    colors = NavigationBarItemDefaults.colors(
                                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                                        indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                                    ),
                                                    modifier = Modifier.testTag(tab.testTag)
                                                )
                                            }
                                        }
                                    }
                                }
                            ) { innerPadding ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(innerPadding)
                                ) {
                                    if (useNavRail) {
                                        NavigationRail(containerColor = NavySurface) {
                                            MainTab.entries.forEach { tab ->
                                                val selected = currentTab == tab
                                                NavigationRailItem(
                                                    selected = selected,
                                                    onClick = { currentTab = tab },
                                                    icon = {
                                                        Icon(
                                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                            contentDescription = tab.titleBn
                                                        )
                                                    },
                                                    label = { Text(tab.titleBn) },
                                                    modifier = Modifier.testTag(tab.testTag)
                                                )
                                            }
                                        }
                                    }

                                    Box(modifier = Modifier.weight(1f)) {
                                        when (currentTab) {
                                            MainTab.HOME -> HomeScreen(
                                                activeMode = com.example.persona.AyeshaMode.fromId(settings.selectedModeId),
                                                customCharacters = customCharacters,
                                                selectedCustomCharacterId = settings.selectedCustomCharacterId,
                                                girlRelations = girlRelations,
                                                isKeyVerified = isKeyVerified,
                                                onSelectMode = { mode, customId -> viewModel.selectMode(mode, customId) },
                                                onOpenGirlChat = { profile -> viewModel.openGirlChat(profile.id) },
                                                onOpenPersonaSettings = {
                                                    currentTab = MainTab.SETTINGS
                                                    activeSettingsSubPage = SettingsSubPage.PERSONA
                                                },
                                                onOpenConnectionSettings = {
                                                    currentTab = MainTab.SETTINGS
                                                    activeSettingsSubPage = SettingsSubPage.CONNECTION
                                                }
                                            )

                                            MainTab.HISTORY -> HistoryScreen(
                                                historyItems = callHistory,
                                                onDeleteOne = { viewModel.deleteCallHistory(it) },
                                                onDeleteAll = { viewModel.deleteAllCallHistory() }
                                            )

                                            MainTab.SETTINGS -> SettingsHomeScreen(
                                                settings = settings,
                                                isKeyVerified = isKeyVerified,
                                                onOpenSubPage = { activeSettingsSubPage = it }
                                            )

                                            MainTab.BUS_GAME -> Unit
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // One-time 18+ AI entertainment disclosure dialog for relationship modes
            relationshipNoticeMode?.let { mode ->
                RelationshipNoticeDialog(
                    modeName = mode.titleBn,
                    onConfirm = { viewModel.confirmRelationshipNoticeAndSelect() },
                    onDismiss = { viewModel.dismissRelationshipNotice() }
                )
            }

            AnimatedVisibility(
                visible = showLaunchSplash && !callState.isInCall,
                exit = fadeOut(animationSpec = tween(durationMillis = 260))
            ) {
                LaunchCoverOverlay(onDismiss = { showLaunchSplash = false })
            }
        }
    }
}

@Composable
internal fun LaunchCoverOverlay(onDismiss: () -> Unit) {
    val bottomScrim = remember {
        Brush.verticalGradient(
            colors = listOf(Color.Transparent, Color(0xCC0C071B), Color(0xF20A0616))
        )
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF100A22))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .testTag("launch_cover_overlay")
    ) {
        Image(
            painter = painterResource(id = R.drawable.ayesha_launch_cover),
            contentDescription = "আয়শা বাংলা এআই সঙ্গী",
            contentScale = ContentScale.Crop,
            alignment = Alignment.TopCenter,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(bottomScrim)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 22.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "আয়শা",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "১৮+ বাংলা এআই সঙ্গী",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFE2D4FF)
                )
            }
        }
    }
}
