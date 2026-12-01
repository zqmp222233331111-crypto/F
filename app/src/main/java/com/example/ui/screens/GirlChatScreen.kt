package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.db.ChatMessageEntity
import com.example.data.db.GirlRelationEntity
import com.example.persona.AyeshaMode
import com.example.persona.BondStage
import com.example.persona.DateScenario
import com.example.persona.GirlProfile
import com.example.persona.VoiceCatalog
import com.example.ui.components.AyeshaBackground
import com.example.ui.components.AyeshaIcons
import com.example.ui.components.MAX_CUSTOM_DESCRIPTION_CHARS
import com.example.ui.components.StatusBadge
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavySurfaceHigh
import com.example.ui.theme.RoseDanger
import com.example.ui.theme.TealSuccess
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun GirlChatScreen(
    profile: GirlProfile,
    relation: GirlRelationEntity?,
    messages: List<ChatMessageEntity>,
    isTyping: Boolean,
    chatError: String?,
    isKeyVerified: Boolean,
    onBack: () -> Unit,
    onSendMessage: (String) -> Unit,
    onStartAudioCall: () -> Unit,
    onStartVideoCall: () -> Unit,
    onChangeMode: (AyeshaMode) -> Unit,
    onChangeDateScenario: (DateScenario) -> Unit,
    onSaveCustomConfig: (name: String, role: String, callUserAs: String, description: String) -> Unit,
    onClearChat: () -> Unit,
    onDismissError: () -> Unit,
    onOpenConnectionSettings: () -> Unit,
    modifier: Modifier = Modifier,
    fallbackMode: AyeshaMode = profile.defaultMode
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()

    val effectiveMode = AyeshaMode.fromId(relation?.modeId ?: fallbackMode.id)
    val bondPoints = relation?.bondPoints ?: 0
    val bondStage = remember(bondPoints) { BondStage.fromPoints(bondPoints) }
    val dateScenario = remember(relation?.dateScenarioId) { DateScenario.fromId(relation?.dateScenarioId) }

    val displayName = if (effectiveMode == AyeshaMode.CUSTOM) {
        relation?.customName?.trim()?.takeIf { it.isNotEmpty() } ?: profile.nameBn
    } else {
        profile.nameBn
    }

    var messageDraft by remember(profile.id) { mutableStateOf("") }
    var showProfileSettings by remember { mutableStateOf(false) }

    val audioPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onStartAudioCall()
        } else {
            scope.launch {
                snackbarHostState.showSnackbar("কলের জন্য মাইক্রোফোন অনুমতি প্রয়োজন। সেটিংস থেকে চালু করুন।")
            }
        }
    }

    val videoPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val micOk = results[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (micOk) {
            onStartVideoCall()
        } else {
            scope.launch {
                snackbarHostState.showSnackbar("ভিডিও কলের জন্য অন্তত মাইক্রোফোন অনুমতি প্রয়োজন।")
            }
        }
    }

    fun tryAudioCall() {
        if (!isKeyVerified) {
            onOpenConnectionSettings()
            return
        }
        val micGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (micGranted) {
            onStartAudioCall()
        } else {
            audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun tryVideoCall() {
        if (!isKeyVerified) {
            onOpenConnectionSettings()
            return
        }
        val micGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        val camGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (micGranted && camGranted) {
            onStartVideoCall()
        } else {
            videoPermLauncher.launch(
                arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
            )
        }
    }

    LaunchedEffect(messages.size, isTyping) {
        val total = messages.size + (if (messages.isEmpty()) 1 else 0) + (if (isTyping) 1 else 0)
        if (total > 0) {
            listState.animateScrollToItem(total)
        }
    }

    AyeshaBackground(modifier = modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
            // WhatsApp / imo-style Top Chat App Bar with direct Audio & Video Call Buttons
            Surface(
                color = NavySurface.copy(alpha = 0.97f),
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.statusBarsPadding()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("chat_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "চ্যাট তালিকায় ফিরুন",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }

                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showProfileSettings = true }
                                .padding(horizontal = 4.dp, vertical = 4.dp)
                                .testTag("chat_header_profile"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.size(44.dp)) {
                                Image(
                                    painter = painterResource(id = profile.outfit.drawableRes),
                                    contentDescription = displayName,
                                    contentScale = ContentScale.Crop,
                                    alignment = Alignment.TopCenter,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape)
                                        .border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                )
                                Box(
                                    modifier = Modifier
                                        .size(11.dp)
                                        .align(Alignment.BottomEnd)
                                        .clip(CircleShape)
                                        .background(TealSuccess)
                                        .border(1.5.dp, NavySurface, CircleShape)
                                )
                            }

                            Spacer(Modifier.width(10.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (isTyping) {
                                        "লিখছে..."
                                    } else {
                                        "অনলাইন • ${effectiveMode.titleBn} • লেভেল ${bondStage.level}"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isTyping) MaterialTheme.colorScheme.secondary else TealSuccess,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        IconButton(
                            onClick = ::tryAudioCall,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("audio_call_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Call,
                                contentDescription = "$displayName-কে অডিও কল করুন",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }

                        IconButton(
                            onClick = ::tryVideoCall,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("video_call_button")
                        ) {
                            Icon(
                                imageVector = AyeshaIcons.Videocam,
                                contentDescription = "$displayName-কে ভিডিও কল করুন",
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }

                        IconButton(
                            onClick = { showProfileSettings = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("chat_profile_menu_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "প্রোফাইল ও মোড সেটিংস",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    HorizontalDivider(color = NavyBorder.copy(alpha = 0.65f), thickness = 1.dp)
                }
            }

            // Optional warning banner if API key missing or chat error occurred
            if (!isKeyVerified) {
                Surface(
                    color = AmberWarning.copy(alpha = 0.16f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenConnectionSettings() }
                ) {
                    Text(
                        text = "মেসেজ বা কল করতে ভেরিফায়েড Gemini API কী সেট করুন (ট্যাপ করুন)",
                        style = MaterialTheme.typography.labelMedium,
                        color = AmberWarning,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }

            if (chatError != null) {
                Surface(
                    color = RoseDanger.copy(alpha = 0.18f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = chatError,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onDismissError,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "বন্ধ করুন",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Message Timeline (shared text + call history)
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("chat_messages_list")
            ) {
                item(key = "header_banner") {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = NavySurfaceHigh.copy(alpha = 0.9f),
                            border = BorderStroke(1.dp, NavyBorder)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Favorite,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "${profile.personalityTagBn} • ${dateScenario.titleBn}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (messages.isEmpty()) {
                    item(key = "opening_greeting") {
                        val openingText = when (effectiveMode) {
                            AyeshaMode.WIFE -> profile.openingMessageBn.replaceFirst("বস", "সোনা")
                            AyeshaMode.GIRLFRIEND -> profile.openingMessageBn.replaceFirst("সোনা", "বস")
                            AyeshaMode.CUSTOM -> profile.openingMessageBn
                        }
                        GirlIncomingBubble(
                            girlProfile = profile,
                            senderName = displayName,
                            text = openingText,
                            timestamp = null
                        )
                    }
                } else {
                    items(messages, key = { it.id }) { msg ->
                        when {
                            msg.source == ChatMessageEntity.SOURCE_CALL -> {
                                CallContinuityPill(
                                    text = msg.text,
                                    timestamp = msg.timestamp
                                )
                            }
                            msg.sender == ChatMessageEntity.SENDER_USER -> {
                                UserOutgoingBubble(
                                    text = msg.text,
                                    timestamp = msg.timestamp
                                )
                            }
                            else -> {
                                GirlIncomingBubble(
                                    girlProfile = profile,
                                    senderName = displayName,
                                    text = msg.text,
                                    timestamp = msg.timestamp
                                )
                            }
                        }
                    }
                }

                if (isTyping) {
                    item(key = "typing_indicator") {
                        GirlIncomingBubble(
                            girlProfile = profile,
                            senderName = displayName,
                            text = "$displayName লিখছে...",
                            timestamp = null,
                            isDimmed = true
                        )
                    }
                }
            }

            // WhatsApp / imo-style Bottom Composer
            Surface(
                color = NavySurface.copy(alpha = 0.98f),
                tonalElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .navigationBarsPadding()
                        .imePadding()
                ) {
                    HorizontalDivider(color = NavyBorder.copy(alpha = 0.6f), thickness = 1.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = messageDraft,
                            onValueChange = { messageDraft = it },
                            placeholder = {
                                Text(
                                    text = "${displayName}-কে মেসেজ লিখুন...",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            maxLines = 4,
                            shape = RoundedCornerShape(24.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = NavySurfaceHigh,
                                unfocusedContainerColor = NavySurfaceHigh,
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = NavyBorder
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("chat_message_input")
                        )

                        val canSend = messageDraft.isNotBlank() && !isTyping
                        IconButton(
                            onClick = {
                                val toSend = messageDraft.trim()
                                if (toSend.isNotEmpty()) {
                                    messageDraft = ""
                                    onSendMessage(toSend)
                                }
                            },
                            enabled = canSend,
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                disabledContainerColor = NavySurfaceHigh,
                                disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            modifier = Modifier
                                .size(50.dp)
                                .testTag("chat_send_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "পাঠান"
                            )
                        }
                    }
                }
            }
        }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 76.dp)
            )
        }
    }

    if (showProfileSettings) {
        GirlProfileModeDialog(
            profile = profile,
            relation = relation,
            currentMode = effectiveMode,
            currentScenario = dateScenario,
            bondStage = bondStage,
            bondPoints = bondPoints,
            onDismiss = { showProfileSettings = false },
            onSelectMode = { onChangeMode(it) },
            onSelectScenario = { onChangeDateScenario(it) },
            onSaveCustomConfig = onSaveCustomConfig,
            onClearChat = {
                onClearChat()
                showProfileSettings = false
                scope.launch {
                    snackbarHostState.showSnackbar("${displayName}-এর চ্যাট মুছে ফেলা হয়েছে।")
                }
            }
        )
    }
}

@Composable
private fun GirlIncomingBubble(
    girlProfile: GirlProfile,
    senderName: String,
    text: String,
    timestamp: Long?,
    isDimmed: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        Image(
            painter = painterResource(id = girlProfile.outfit.drawableRes),
            contentDescription = senderName,
            contentScale = ContentScale.Crop,
            alignment = Alignment.TopCenter,
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), CircleShape)
        )
        Spacer(Modifier.width(8.dp))
        Surface(
            color = if (isDimmed) NavySurface.copy(alpha = 0.8f) else NavySurfaceHigh,
            shape = RoundedCornerShape(topStart = 4.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 18.dp),
            border = BorderStroke(1.dp, NavyBorder.copy(alpha = 0.7f)),
            modifier = Modifier.widthIn(max = 285.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp)) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isDimmed) MaterialTheme.colorScheme.onSurfaceVariant else Color.White
                )
                if (timestamp != null) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = formatChatTime(timestamp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.End)
                    )
                }
            }
        }
    }
}

@Composable
private fun UserOutgoingBubble(
    text: String,
    timestamp: Long
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 4.dp, bottomEnd = 18.dp, bottomStart = 18.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
            modifier = Modifier.widthIn(max = 285.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp)) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = formatChatTime(timestamp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.align(Alignment.End)
                )
            }
        }
    }
}

@Composable
private fun CallContinuityPill(
    text: String,
    timestamp: Long
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.42f))
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Call,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "$text • ${formatChatTime(timestamp)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun GirlProfileModeDialog(
    profile: GirlProfile,
    relation: GirlRelationEntity?,
    currentMode: AyeshaMode,
    currentScenario: DateScenario,
    bondStage: BondStage,
    bondPoints: Int,
    onDismiss: () -> Unit,
    onSelectMode: (AyeshaMode) -> Unit,
    onSelectScenario: (DateScenario) -> Unit,
    onSaveCustomConfig: (name: String, role: String, callUserAs: String, description: String) -> Unit,
    onClearChat: () -> Unit
) {
    val voiceOption = remember(profile.voiceName) { VoiceCatalog.findByName(profile.voiceName) }
    val bondProgress = remember(bondPoints) { BondStage.progressFraction(bondPoints) }

    var customName by remember(profile.id, relation?.customName) {
        mutableStateOf(relation?.customName?.ifBlank { profile.nameBn } ?: profile.nameBn)
    }
    var customRole by remember(profile.id, relation?.customRole) {
        mutableStateOf(relation?.customRole?.ifBlank { "প্রিয়তমা" } ?: "প্রিয়তমা")
    }
    var customCallAs by remember(profile.id, relation?.customCallUserAs) {
        mutableStateOf(relation?.customCallUserAs ?: "")
    }
    var customDesc by remember(profile.id, relation?.customDescription) {
        mutableStateOf((relation?.customDescription ?: "").take(MAX_CUSTOM_DESCRIPTION_CHARS))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NavySurfaceHigh,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Image(
                    painter = painterResource(id = profile.outfit.drawableRes),
                    contentDescription = profile.nameBn,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${profile.nameBn} (${profile.age})",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${profile.personalityTagBn} • কণ্ঠ: ${voiceOption.labelBn}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "${profile.vibeSummaryBn} • পোশাক: ${profile.outfit.labelBn}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Bond card
                Surface(
                    color = NavySurface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, NavyBorder)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "সম্পর্ক: ${bondStage.titleBn}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "লেভেল ${bondStage.level}/৫",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { bondProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50))
                        )
                    }
                }

                Text("সম্পর্কের মোড (৩টি)", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AyeshaMode.entries, key = { it.id }) { mode ->
                        FilterChip(
                            selected = currentMode == mode,
                            onClick = { onSelectMode(mode) },
                            label = { Text("${mode.titleBn} • ${mode.datingTagBn}") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.24f),
                                selectedLabelColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.testTag("chat_mode_chip_${mode.id}")
                        )
                    }
                }

                Text("আজকের ডেট মুড", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(DateScenario.entries, key = { it.id }) { scenario ->
                        FilterChip(
                            selected = currentScenario == scenario,
                            onClick = { onSelectScenario(scenario) },
                            label = { Text(scenario.titleBn) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.22f),
                                selectedLabelColor = MaterialTheme.colorScheme.secondary
                            )
                        )
                    }
                }

                if (currentMode == AyeshaMode.CUSTOM) {
                    OutlinedTextField(
                        value = customName,
                        onValueChange = { customName = it },
                        label = { Text("কাস্টম নাম") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = customRole,
                        onValueChange = { customRole = it },
                        label = { Text("সম্পর্ক / ভূমিকা") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = customCallAs,
                        onValueChange = { customCallAs = it },
                        label = { Text("আপনাকে কী বলে ডাকবে") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = customDesc,
                        onValueChange = { customDesc = it.take(MAX_CUSTOM_DESCRIPTION_CHARS) },
                        label = { Text("কাস্টম নির্দেশনা") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onSaveCustomConfig(customName, customRole, customCallAs, customDesc)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("কাস্টম সেভ করুন")
                    }
                }

                OutlinedButton(
                    onClick = onClearChat,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(AyeshaIcons.DeleteSweep, contentDescription = null, tint = RoseDanger, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("এই চ্যাট ইতিহাস মুছুন", color = RoseDanger)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("ঠিক আছে")
            }
        }
    )
}

private fun formatChatTime(timestamp: Long): String {
    return try {
        SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(timestamp))
    } catch (_: Exception) {
        ""
    }
}
