package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.AyeshaIcons
import com.example.ui.components.StatusBadge
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavySurfaceHigh
import com.example.ui.theme.RoseDanger
import com.example.ui.theme.TealSuccess
import com.example.video.AttachedSoundCue
import com.example.video.CartoonSfxCatalog
import com.example.video.CartoonSfxSynthesizer
import com.example.video.MemeSearchOutcome
import com.example.video.MemeSoundSearchService
import com.example.video.OnlineSoundItem
import com.example.video.SfxCategory
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SoundEffectPickerSheet(
    attachedCues: List<AttachedSoundCue>,
    memeSearchService: MemeSoundSearchService = remember { MemeSoundSearchService() },
    onAttachCue: (AttachedSoundCue) -> Unit,
    onRemoveCue: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedCategory by remember { mutableStateOf<SfxCategory?>(null) }
    var offlineQuery by remember { mutableStateOf("") }
    var pitchScale by remember { mutableFloatStateOf(1.0f) }

    var onlineQuery by remember { mutableStateOf("") }
    var onlineResults by remember { mutableStateOf<List<OnlineSoundItem>>(emptyList()) }
    var isSearchingOnline by remember { mutableStateOf(false) }
    var onlineErrorBn by remember { mutableStateOf<String?>(null) }
    var playingId by remember { mutableStateOf<String?>(null) }
    var previewJob by remember { mutableStateOf<Job?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            previewJob?.cancel()
            CartoonSfxSynthesizer.stopPreview()
        }
    }

    fun triggerOnlineSearch(query: String) {
        val q = query.trim().ifBlank { "funny meme" }
        onlineQuery = q
        isSearchingOnline = true
        onlineErrorBn = null
        scope.launch {
            when (val res = memeSearchService.searchOnlineSounds(q)) {
                is MemeSearchOutcome.Success -> {
                    onlineResults = res.items
                    isSearchingOnline = false
                }
                is MemeSearchOutcome.Failure -> {
                    onlineResults = emptyList()
                    onlineErrorBn = res.messageBn
                    isSearchingOnline = false
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = NavySurface,
        modifier = Modifier.testTag("sound_picker_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = AyeshaIcons.VolumeUp,
                        contentDescription = null,
                        tint = TealSuccess
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "সাউন্ড ইফেক্ট ও মিম স্টুডিও",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "অফলাইন কার্টুন সাউন্ড + অনলাইনে হাজার হাজার মিম অডিও",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(44.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "বন্ধ করুন")
                }
            }

            if (attachedCues.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(attachedCues, key = { it.id }) { cue ->
                        FilterChip(
                            selected = true,
                            onClick = { onRemoveCue(cue.id) },
                            label = {
                                Text(
                                    text = "${cue.nameBn} (${(cue.pitchScale * 100).roundToInt()}%)",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            trailingIcon = {
                                Icon(Icons.Default.Close, contentDescription = "সরান", modifier = Modifier.size(14.dp))
                            }
                        )
                    }
                }
            }

            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = NavySurfaceHigh
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("কার্টুন SFX (অফলাইন)") },
                    modifier = Modifier.testTag("sfx_tab_offline")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = {
                        selectedTab = 1
                        if (onlineResults.isEmpty() && !isSearchingOnline && onlineErrorBn == null) {
                            triggerOnlineSearch("cartoon funny")
                        }
                    },
                    text = { Text("অনলাইন মিম সাউন্ড") },
                    modifier = Modifier.testTag("sfx_tab_online")
                )
            }

            if (selectedTab == 0) {
                // Offline procedural SFX library + pitch slider
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "পিচ: ${"%.2f".format(pitchScale)}x",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Slider(
                        value = pitchScale,
                        onValueChange = { pitchScale = it },
                        valueRange = 0.7f..1.5f,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = offlineQuery,
                    onValueChange = { offlineQuery = it },
                    placeholder = { Text("খুঁজুন (যেমন: bonk, সাসপেন্স, বুম, হাসি)...") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { selectedCategory = null },
                            label = { Text("সব (${CartoonSfxCatalog.presets.size})") }
                        )
                    }
                    items(SfxCategory.entries) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat.labelBn) }
                        )
                    }
                }

                val filtered = CartoonSfxCatalog.presets.filter { preset ->
                    val catOk = selectedCategory == null || preset.category == selectedCategory
                    val q = offlineQuery.trim().lowercase()
                    val qOk = q.isEmpty() ||
                        preset.nameBn.lowercase().contains(q) ||
                        preset.descriptionBn.lowercase().contains(q) ||
                        preset.keywords.any { it.lowercase().contains(q) }
                    catOk && qOk
                }

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 310.dp)
                ) {
                    items(filtered, key = { it.id }) { preset ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = NavySurfaceHigh,
                            border = BorderStroke(1.dp, NavyBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = TealSuccess.copy(alpha = 0.16f)
                                ) {
                                    IconButton(
                                        onClick = {
                                            previewJob?.cancel()
                                            playingId = preset.id
                                            previewJob = scope.launch {
                                                CartoonSfxSynthesizer.playPreview(preset, pitchScale)
                                                if (playingId == preset.id) playingId = null
                                            }
                                        },
                                        modifier = Modifier
                                            .size(44.dp)
                                            .testTag("sfx_preset_play_${preset.id}")
                                    ) {
                                        Icon(
                                            imageVector = if (playingId == preset.id) AyeshaIcons.Stop else Icons.Default.PlayArrow,
                                            contentDescription = "শুনুন",
                                            tint = TealSuccess
                                        )
                                    }
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = preset.nameBn,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = preset.descriptionBn,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }

                                Button(
                                    onClick = {
                                        onAttachCue(
                                            AttachedSoundCue(
                                                id = "cue_${preset.id}_${UUID.randomUUID().toString().take(5)}",
                                                nameBn = preset.nameBn.substringBefore(" ("),
                                                pitchScale = pitchScale,
                                                isOnline = false,
                                                presetId = preset.id
                                            )
                                        )
                                    },
                                    modifier = Modifier
                                        .height(40.dp)
                                        .testTag("sfx_preset_add_${preset.id}")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("যোগ", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            } else {
                // Online Meme & Sound Library search (Wikimedia Commons + Internet Archive)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = onlineQuery,
                        onValueChange = { onlineQuery = it },
                        placeholder = { Text("ইংরেজিতে খুঁজুন: laugh, boom, cat, horn...") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sfx_search_input")
                    )
                    IconButton(
                        onClick = { triggerOnlineSearch(onlineQuery) },
                        enabled = !isSearchingOnline,
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("sfx_search_button")
                    ) {
                        Icon(Icons.Default.Search, contentDescription = "অনলাইনে খুঁজুন")
                    }
                }

                val quickOnlineTags = listOf("cartoon", "laugh", "boom", "cat", "horn", "applause", "cricket", "thunder")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(quickOnlineTags) { tag ->
                        FilterChip(
                            selected = onlineQuery.equals(tag, ignoreCase = true),
                            onClick = { triggerOnlineSearch(tag) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = TealSuccess.copy(alpha = 0.22f)
                            ),
                            label = { Text(tag, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                when {
                    isSearchingOnline -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(10.dp))
                            Text("অনলাইন সাউন্ড লাইব্রেরি থেকে খোঁজা হচ্ছে...")
                        }
                    }

                    onlineErrorBn != null -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = RoseDanger.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, RoseDanger.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = onlineErrorBn.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    else -> {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 280.dp)
                        ) {
                            items(onlineResults, key = { it.id }) { item ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = NavySurfaceHigh,
                                    border = BorderStroke(1.dp, NavyBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                        ) {
                                            IconButton(
                                                onClick = {
                                                    previewJob?.cancel()
                                                    playingId = item.id
                                                    previewJob = scope.launch {
                                                        val pcm = memeSearchService.downloadAndDecodePcm24k(context, item.audioUrl)
                                                        if (pcm != null) {
                                                            CartoonSfxSynthesizer.playShortArrayPreview(pcm)
                                                        }
                                                        if (playingId == item.id) playingId = null
                                                    }
                                                },
                                                modifier = Modifier.size(44.dp)
                                            ) {
                                                if (playingId == item.id) {
                                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                                } else {
                                                    Icon(Icons.Default.PlayArrow, contentDescription = "শুনুন", tint = MaterialTheme.colorScheme.primary)
                                                }
                                            }
                                        }

                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.title,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1
                                            )
                                            StatusBadge(label = item.sourceLabel, color = TealSuccess)
                                        }

                                        Button(
                                            onClick = {
                                                onAttachCue(
                                                    AttachedSoundCue(
                                                        id = "online_${UUID.randomUUID().toString().take(6)}",
                                                        nameBn = item.title.take(18),
                                                        pitchScale = 1.0f,
                                                        isOnline = true,
                                                        onlineAudioUrl = item.audioUrl
                                                    )
                                                )
                                            },
                                            modifier = Modifier.height(40.dp)
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("যোগ", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
