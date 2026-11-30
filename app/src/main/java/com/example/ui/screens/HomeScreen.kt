package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.UserSettings
import com.example.data.db.CustomCharacterEntity
import com.example.persona.AyeshaMode
import com.example.persona.AyeshaOutfit
import com.example.persona.BondStage
import com.example.persona.DateScenario
import com.example.persona.VoiceCatalog
import com.example.ui.components.AyeshaBackground
import com.example.ui.components.AyeshaCard
import com.example.ui.components.AyeshaIcons
import com.example.ui.components.CustomCharacterEditorDialog
import com.example.ui.components.MAX_CUSTOM_DESCRIPTION_CHARS
import com.example.ui.components.StatusBadge
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.TealSuccess
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    settings: UserSettings,
    customCharacters: List<CustomCharacterEntity>,
    isKeyVerified: Boolean,
    onSelectMode: (AyeshaMode, String?) -> Unit,
    onSelectDateScenario: (DateScenario) -> Unit = {},
    onSelectOutfit: (AyeshaOutfit) -> Unit = {},
    onSaveCustomCharacter: (
        existingId: String?,
        name: String,
        role: String,
        callUserAs: String,
        lang: String,
        voice: String,
        interests: String,
        desc: String,
        funLevel: Float,
        emotionLevel: Float,
        seriousnessLevel: Float,
        talkativenessLevel: Float,
        onSaved: () -> Unit
    ) -> Unit,
    onOpenPersonaSettings: () -> Unit,
    onStartAudioCall: () -> Unit,
    onStartVideoCall: () -> Unit,
    onOpenConnectionSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val activeMode = AyeshaMode.fromId(settings.selectedModeId)
    val activeCustomChar = customCharacters.firstOrNull { it.id == settings.selectedCustomCharacterId }
        ?: customCharacters.firstOrNull()
    val activeVoice = VoiceCatalog.findByName(
        if (activeMode == AyeshaMode.CUSTOM && activeCustomChar != null) activeCustomChar.voiceName
        else settings.selectedVoice
    )
    val selectedOutfit = remember(settings.selectedOutfitId) {
        AyeshaOutfit.entries.firstOrNull { it.id.equals(settings.selectedOutfitId, ignoreCase = true) }
            ?: AyeshaOutfit.WHITE_FLORAL
    }
    val dateScenario = remember(settings.selectedDateScenarioId) {
        DateScenario.fromId(settings.selectedDateScenarioId)
    }
    val bondStage = remember(settings.bondPoints) { BondStage.fromPoints(settings.bondPoints) }
    val bondProgress = remember(settings.bondPoints) { BondStage.progressFraction(settings.bondPoints) }

    var draftName by remember { mutableStateOf("আয়শা") }
    var draftRole by remember { mutableStateOf("প্রিয়তমা") }
    var draftCallUserAs by remember { mutableStateOf("") }
    var draftDescription by remember { mutableStateOf("") }

    LaunchedEffect(
        activeCustomChar?.id,
        activeCustomChar?.name,
        activeCustomChar?.relationshipRole,
        activeCustomChar?.callUserAs,
        activeCustomChar?.description
    ) {
        draftName = activeCustomChar?.name ?: "আয়শা"
        draftRole = activeCustomChar?.relationshipRole ?: "প্রিয়তমা"
        draftCallUserAs = activeCustomChar?.callUserAs ?: ""
        draftDescription = (activeCustomChar?.description ?: "").take(MAX_CUSTOM_DESCRIPTION_CHARS)
    }

    val hasUnsavedCustomChanges = activeMode == AyeshaMode.CUSTOM && (
        draftName.trim() != (activeCustomChar?.name ?: "আয়শা") ||
            draftRole.trim() != (activeCustomChar?.relationshipRole ?: "প্রিয়তমা") ||
            draftCallUserAs.trim() != (activeCustomChar?.callUserAs ?: "") ||
            draftDescription.trim() != (activeCustomChar?.description ?: "")
        )

    var showCustomDialog by remember { mutableStateOf(false) }
    var dialogInitialChar by remember { mutableStateOf<CustomCharacterEntity?>(null) }

    fun persistInlineDraftIfNeeded(thenRun: () -> Unit) {
        if (hasUnsavedCustomChanges || (activeMode == AyeshaMode.CUSTOM && activeCustomChar == null && draftDescription.isNotBlank())) {
            onSaveCustomCharacter(
                activeCustomChar?.id,
                draftName.ifBlank { "আয়শা" },
                draftRole.ifBlank { "প্রিয়তমা" },
                draftCallUserAs,
                activeCustomChar?.language ?: settings.preferredLanguage,
                activeCustomChar?.voiceName ?: settings.selectedVoice,
                activeCustomChar?.interests ?: "",
                draftDescription.take(MAX_CUSTOM_DESCRIPTION_CHARS),
                activeCustomChar?.funLevel ?: 0.6f,
                activeCustomChar?.emotionLevel ?: settings.emotionLevel,
                activeCustomChar?.seriousnessLevel ?: 0.4f,
                activeCustomChar?.talkativenessLevel ?: 0.6f,
                thenRun
            )
        } else {
            thenRun()
        }
    }

    val audioPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            persistInlineDraftIfNeeded(onStartAudioCall)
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
            persistInlineDraftIfNeeded(onStartVideoCall)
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
            persistInlineDraftIfNeeded(onStartAudioCall)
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
            persistInlineDraftIfNeeded(onStartVideoCall)
        } else {
            videoPermLauncher.launch(
                arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
            )
        }
    }

    val displayPartnerName = if (activeMode == AyeshaMode.CUSTOM) {
        draftName.ifBlank { activeCustomChar?.name ?: "আয়শা" }
    } else {
        "আয়শা"
    }

    AyeshaBackground(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 580.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header: Partner Name + Dating Mode & Voice
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = displayPartnerName,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "${activeMode.titleBn} • ${activeMode.datingTagBn} • কণ্ঠ: ${activeVoice.labelBn}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (!isKeyVerified) {
                        StatusBadge(label = "কী প্রয়োজন", color = AmberWarning)
                    } else {
                        StatusBadge(label = bondStage.titleBn, color = MaterialTheme.colorScheme.primary)
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Dating Profile Hero Portrait Showcase Card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                        .clip(RoundedCornerShape(26.dp))
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.42f),
                            RoundedCornerShape(26.dp)
                        )
                        .testTag("dating_profile_hero")
                ) {
                    Image(
                        painter = painterResource(id = selectedOutfit.drawableRes),
                        contentDescription = "$displayPartnerName — ${selectedOutfit.labelBn}",
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.TopCenter,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Top live presence badge
                    Surface(
                        color = Color(0xAA100A22),
                        shape = RoundedCornerShape(50.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(TealSuccess)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "এখনই পাশে আছে • ${dateScenario.titleBn}",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White
                            )
                        }
                    }

                    // Outfit cycle arrows (48dp touch targets)
                    val outfitIndex = AyeshaOutfit.entries.indexOf(selectedOutfit).coerceAtLeast(0)
                    IconButton(
                        onClick = {
                            val prev = (outfitIndex - 1 + AyeshaOutfit.entries.size) % AyeshaOutfit.entries.size
                            onSelectOutfit(AyeshaOutfit.entries[prev])
                        },
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(8.dp)
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color(0x88100A22))
                            .testTag("outfit_prev_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "আগের পোশাক",
                            tint = Color.White
                        )
                    }

                    IconButton(
                        onClick = {
                            val next = (outfitIndex + 1) % AyeshaOutfit.entries.size
                            onSelectOutfit(AyeshaOutfit.entries[next])
                        },
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(8.dp)
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color(0x88100A22))
                            .testTag("outfit_next_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "পরের পোশাক",
                            tint = Color.White
                        )
                    }

                    // Bottom gradient overlay with outfit charm + attraction
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color(0xCC110922),
                                        Color(0xF00B0617)
                                    )
                                )
                            )
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Favorite,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = selectedOutfit.labelBn,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                            Text(
                                text = selectedOutfit.charmCueBn,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFE7DCFF),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Quick Outfit Look Strip (all 23 looks)
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(AyeshaOutfit.entries, key = { it.id }) { outfit ->
                        val isSelected = outfit == selectedOutfit
                        FilterChip(
                            selected = isSelected,
                            onClick = { onSelectOutfit(outfit) },
                            label = {
                                Text(
                                    text = outfit.labelBn,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.24f),
                                selectedLabelColor = MaterialTheme.colorScheme.secondary
                            )
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Two Big Primary Dating Call Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = ::tryAudioCall,
                        enabled = isKeyVerified,
                        shape = RoundedCornerShape(20.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(58.dp)
                            .testTag("audio_call_button")
                    ) {
                        Icon(
                            imageVector = if (isKeyVerified) Icons.Default.Call else Icons.Default.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "অডিও কল",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    OutlinedButton(
                        onClick = ::tryVideoCall,
                        enabled = isKeyVerified,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(
                            1.5.dp,
                            if (isKeyVerified) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(58.dp)
                            .testTag("video_call_button")
                    ) {
                        Icon(
                            imageVector = if (isKeyVerified) AyeshaIcons.Videocam else Icons.Default.Lock,
                            contentDescription = null,
                            tint = if (isKeyVerified) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "ভিডিও কল",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isKeyVerified) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                // 3-Mode Dating Selector Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ডেটিং মোড (৩টি)",
                        style = MaterialTheme.typography.titleMedium
                    )
                    TextButton(
                        onClick = {
                            dialogInitialChar = null
                            showCustomDialog = true
                        },
                        modifier = Modifier.testTag("home_create_custom_btn")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("কাস্টম তৈরি")
                    }
                }

                val orderedModes = remember { AyeshaMode.entries.toList() }

                LazyRow(
                    contentPadding = PaddingValues(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_mode_chips_row")
                ) {
                    items(orderedModes, key = { it.id }) { mode ->
                        val selected = activeMode == mode
                        FilterChip(
                            selected = selected,
                            onClick = {
                                onSelectMode(
                                    mode,
                                    if (mode == AyeshaMode.CUSTOM) {
                                        activeCustomChar?.id ?: customCharacters.firstOrNull()?.id
                                    } else {
                                        settings.selectedCustomCharacterId
                                    }
                                )
                            },
                            label = {
                                Text(
                                    text = "${mode.titleBn} • ${mode.datingTagBn}",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.24f),
                                selectedLabelColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.testTag("mode_chip_${mode.id}")
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Date Scenario Picker
                Text(
                    text = "আজকের ডেট মুড",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(4.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("date_scenario_row")
                ) {
                    items(DateScenario.entries, key = { it.id }) { scenario ->
                        val selected = dateScenario == scenario
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectDateScenario(scenario) },
                            label = { Text(scenario.titleBn) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.22f),
                                selectedLabelColor = MaterialTheme.colorScheme.secondary
                            )
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Deepening Bond Level Card
                AyeshaCard(
                    highlightBorder = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                    modifier = Modifier.testTag("bond_progress_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "সম্পর্কের গভীরতা: ${bondStage.titleBn}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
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
                            .height(7.dp)
                            .clip(RoundedCornerShape(50.dp))
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${bondStage.descriptionBn} • কথা বলার সাথে সাথে ওর টান ও ঘনিষ্ঠতা আরও বাড়বে",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Direct Custom Character Writing Box shown immediately when "কাস্টম" is selected
                if (activeMode == AyeshaMode.CUSTOM) {
                    Spacer(Modifier.height(12.dp))
                    AyeshaCard(highlightBorder = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "কাস্টম সঙ্গী নিজের মতো সাজান",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            TextButton(
                                onClick = {
                                    dialogInitialChar = null
                                    showCustomDialog = true
                                }
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("নতুন")
                            }
                        }

                        if (customCharacters.isNotEmpty()) {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(bottom = 8.dp)
                            ) {
                                items(customCharacters, key = { it.id }) { ch ->
                                    FilterChip(
                                        selected = ch.id == activeCustomChar?.id,
                                        onClick = { onSelectMode(AyeshaMode.CUSTOM, ch.id) },
                                        label = { Text("${ch.name} (${ch.relationshipRole})") }
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = draftName,
                                onValueChange = { draftName = it },
                                label = { Text("নাম") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("home_custom_name_input")
                            )
                            OutlinedTextField(
                                value = draftRole,
                                onValueChange = { draftRole = it },
                                label = { Text("সম্পর্ক / ভূমিকা") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("home_custom_role_input")
                            )
                        }

                        Spacer(Modifier.height(8.dp))

                        OutlinedTextField(
                            value = draftCallUserAs,
                            onValueChange = { draftCallUserAs = it },
                            label = { Text("আপনাকে কী নামে ডাকবে (ঐচ্ছিক)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(Modifier.height(10.dp))

                        OutlinedTextField(
                            value = draftDescription,
                            onValueChange = { draftDescription = it.take(MAX_CUSTOM_DESCRIPTION_CHARS) },
                            label = { Text("নিজের মতো সাজিয়ে লিখুন (কাস্টম নির্দেশনা)") },
                            placeholder = {
                                Text("এখানে বিস্তারিত লিখুন আপনার সঙ্গী কেমন স্বভাবের হবে, কীভাবে ভালোবাসা ও খুনসুটি করবে...")
                            },
                            minLines = 5,
                            maxLines = 12,
                            shape = RoundedCornerShape(16.dp),
                            supportingText = {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("সর্বোচ্চ ১০,০০০ অক্ষর পর্যন্ত লিখতে পারবেন")
                                    Text(
                                        text = "${draftDescription.length} / 10,000",
                                        color = if (draftDescription.length >= MAX_CUSTOM_DESCRIPTION_CHARS) {
                                            AmberWarning
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_custom_description_input")
                        )

                        Spacer(Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = {
                                    onSaveCustomCharacter(
                                        activeCustomChar?.id,
                                        draftName.ifBlank { "আয়শা" },
                                        draftRole.ifBlank { "প্রিয়তমা" },
                                        draftCallUserAs,
                                        activeCustomChar?.language ?: settings.preferredLanguage,
                                        activeCustomChar?.voiceName ?: settings.selectedVoice,
                                        activeCustomChar?.interests ?: "",
                                        draftDescription.take(MAX_CUSTOM_DESCRIPTION_CHARS),
                                        activeCustomChar?.funLevel ?: 0.6f,
                                        activeCustomChar?.emotionLevel ?: settings.emotionLevel,
                                        activeCustomChar?.seriousnessLevel ?: 0.4f,
                                        activeCustomChar?.talkativenessLevel ?: 0.6f
                                    ) {
                                        scope.launch {
                                            snackbarHostState.showSnackbar("কাস্টম নির্দেশনা সেভ হয়েছে!")
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("home_custom_save_button")
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("সেভ করুন")
                            }

                            OutlinedButton(
                                onClick = {
                                    dialogInitialChar = (activeCustomChar ?: CustomCharacterEntity(
                                        id = "",
                                        name = draftName.ifBlank { "আয়শা" },
                                        relationshipRole = draftRole.ifBlank { "প্রিয়তমা" },
                                        callUserAs = draftCallUserAs,
                                        language = settings.preferredLanguage,
                                        voiceName = settings.selectedVoice,
                                        interests = "",
                                        description = draftDescription,
                                        funLevel = 0.6f,
                                        emotionLevel = settings.emotionLevel,
                                        seriousnessLevel = 0.4f,
                                        talkativenessLevel = 0.6f
                                    ))
                                    showCustomDialog = true
                                },
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(AyeshaIcons.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("আরও")
                            }
                        }

                        TextButton(
                            onClick = onOpenPersonaSettings,
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Text("সব কাস্টম চরিত্র ম্যানেজ করুন")
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
            }
        }
        SnackbarHost(hostState = snackbarHostState)
    }

    if (showCustomDialog) {
        val editingId = dialogInitialChar?.id?.takeIf { it.isNotBlank() }
        CustomCharacterEditorDialog(
            initial = dialogInitialChar,
            onDismiss = { showCustomDialog = false },
            onSave = { name, role, callUserAs, lang, voice, interests, desc, funL, emoL, serL, talkL ->
                onSaveCustomCharacter(
                    editingId,
                    name,
                    role,
                    callUserAs,
                    lang,
                    voice,
                    interests,
                    desc,
                    funL,
                    emoL,
                    serL,
                    talkL
                ) {
                    showCustomDialog = false
                    scope.launch {
                        snackbarHostState.showSnackbar("কাস্টম চরিত্র সেভ ও সক্রিয় করা হয়েছে!")
                    }
                }
            }
        )
    }
}
