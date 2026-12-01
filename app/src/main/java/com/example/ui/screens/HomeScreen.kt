package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.db.GirlRelationEntity
import com.example.persona.AyeshaMode
import com.example.persona.BondStage
import com.example.persona.GirlProfile
import com.example.persona.GirlProfiles
import com.example.persona.VoiceCatalog
import com.example.ui.components.AyeshaBackground
import com.example.ui.components.AyeshaCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavySurfaceHigh
import com.example.ui.theme.TealSuccess
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    girlRelations: List<GirlRelationEntity>,
    isKeyVerified: Boolean,
    onOpenGirlChat: (GirlProfile) -> Unit,
    onOpenPersonaSettings: () -> Unit,
    onOpenConnectionSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedModeFilter by remember { mutableStateOf<AyeshaMode?>(null) }

    val relationMap = remember(girlRelations) {
        girlRelations.associateBy { it.profileId }
    }

    val sortedAndFilteredGirls = remember(relationMap, searchQuery, selectedModeFilter) {
        val q = searchQuery.trim().lowercase()
        GirlProfiles.all
            .mapIndexed { idx, profile -> idx to profile }
            .filter { (_, profile) ->
                val relation = relationMap[profile.id]
                val effectiveMode = AyeshaMode.fromId(relation?.modeId ?: profile.defaultMode.id)
                val matchesMode = selectedModeFilter == null || effectiveMode == selectedModeFilter
                val displayName = if (effectiveMode == AyeshaMode.CUSTOM) {
                    relation?.customName?.trim()?.takeIf { it.isNotEmpty() } ?: profile.nameBn
                } else {
                    profile.nameBn
                }
                val matchesQuery = q.isEmpty() ||
                    displayName.lowercase().contains(q) ||
                    profile.personalityTagBn.lowercase().contains(q) ||
                    profile.vibeSummaryBn.lowercase().contains(q) ||
                    profile.outfit.labelBn.lowercase().contains(q)
                matchesMode && matchesQuery
            }
            .sortedWith(
                compareByDescending<Pair<Int, GirlProfile>> { (_, profile) ->
                    relationMap[profile.id]?.lastMessageTime ?: 0L
                }.thenBy { (idx, _) -> idx }
            )
            .map { it.second }
    }

    AyeshaBackground(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 20.dp),
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxSize()
                    .testTag("girls_chat_list")
            ) {
                // Header
                item(key = "header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "আয়শা ও সঙ্গীরা",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "২৩ জন আলাদা স্বভাব ও কণ্ঠ • চ্যাট বা কল বেছে নিন",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (!isKeyVerified) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = AmberWarning.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.55f)),
                                modifier = Modifier.clickable { onOpenConnectionSettings() }
                            ) {
                                Text(
                                    text = "কী সেট করুন",
                                    color = AmberWarning,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        } else {
                            StatusBadge(label = "২৩ অনলাইন", color = TealSuccess)
                        }
                    }
                }

                // Search bar
                item(key = "search_bar") {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("নাম, স্বভাব বা স্টাইল দিয়ে খুঁজুন...") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "খুঁজুন",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "মুছুন"
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(24.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = NavySurfaceHigh,
                            unfocusedContainerColor = NavySurface,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = NavyBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .testTag("chat_search_input")
                    )
                    Spacer(Modifier.height(12.dp))
                }

                // Online Stories Strip (WhatsApp/imo style quick profiles across top)
                item(key = "online_story_strip") {
                    Text(
                        text = "এখন অনলাইন আছে",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                    )
                    Spacer(Modifier.height(6.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("online_girls_story_row")
                    ) {
                        items(GirlProfiles.all, key = { "story_${it.id}" }) { profile ->
                            val relation = relationMap[profile.id]
                            val effectiveMode = AyeshaMode.fromId(relation?.modeId ?: profile.defaultMode.id)
                            val name = if (effectiveMode == AyeshaMode.CUSTOM) {
                                relation?.customName?.trim()?.takeIf { it.isNotEmpty() } ?: profile.nameBn
                            } else {
                                profile.nameBn
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .width(64.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onOpenGirlChat(profile) }
                                    .padding(vertical = 4.dp)
                                    .testTag("story_avatar_${profile.id}")
                            ) {
                                Box(modifier = Modifier.size(56.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(CircleShape)
                                            .border(
                                                width = 2.dp,
                                                brush = Brush.linearGradient(
                                                    colors = listOf(
                                                        MaterialTheme.colorScheme.primary,
                                                        MaterialTheme.colorScheme.secondary
                                                    )
                                                ),
                                                shape = CircleShape
                                            )
                                            .padding(3.dp)
                                    ) {
                                        Image(
                                            painter = painterResource(id = profile.outfit.drawableRes),
                                            contentDescription = name,
                                            contentScale = ContentScale.Crop,
                                            alignment = Alignment.TopCenter,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(CircleShape)
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(13.dp)
                                            .align(Alignment.BottomEnd)
                                            .clip(CircleShape)
                                            .background(TealSuccess)
                                            .border(2.dp, NavyDeep, CircleShape)
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = name,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }

                // 3-Mode Filter Chips Row
                item(key = "mode_filter_chips") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_mode_chips_row")
                    ) {
                        item(key = "all") {
                            FilterChip(
                                selected = selectedModeFilter == null,
                                onClick = { selectedModeFilter = null },
                                label = { Text("সবাই (২৩)") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.24f),
                                    selectedLabelColor = MaterialTheme.colorScheme.secondary
                                ),
                                modifier = Modifier.testTag("mode_chip_all")
                            )
                        }
                        items(AyeshaMode.entries, key = { it.id }) { mode ->
                            FilterChip(
                                selected = selectedModeFilter == mode,
                                onClick = {
                                    selectedModeFilter = if (selectedModeFilter == mode) null else mode
                                },
                                label = { Text("${mode.titleBn} • ${mode.datingTagBn}") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.24f),
                                    selectedLabelColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.testTag("mode_chip_${mode.id}")
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }

                if (sortedAndFilteredGirls.isEmpty()) {
                    item(key = "empty_filter") {
                        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp)) {
                            AyeshaCard {
                                Text(
                                    text = "এই ফিল্টারে এখনো কেউ নেই",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "যেকোনো মেয়ের চ্যাটে ঢুকে উপরে প্রোফাইল থেকে তার মোড গার্লফ্রেন্ড, ওয়াইফ বা কাস্টমে পরিবর্তন করতে পারেন।",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(10.dp))
                                OutlinedButton(onClick = {
                                    selectedModeFilter = null
                                    searchQuery = ""
                                }) {
                                    Text("সবাইকে দেখুন")
                                }
                            }
                        }
                    }
                } else {
                    items(sortedAndFilteredGirls, key = { it.id }) { profile ->
                        val relation = relationMap[profile.id]
                        GirlChatListRow(
                            profile = profile,
                            relation = relation,
                            onClick = { onOpenGirlChat(profile) }
                        )
                        HorizontalDivider(
                            color = NavyBorder.copy(alpha = 0.4f),
                            modifier = Modifier.padding(start = 86.dp, end = 16.dp)
                        )
                    }
                }

                // Bottom quick link to Persona/Custom manager
                item(key = "custom_manage_footer") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        OutlinedButton(
                            onClick = onOpenPersonaSettings,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.testTag("home_create_custom_btn")
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("কাস্টম প্রোফাইল ও চরিত্র ম্যানেজ")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GirlChatListRow(
    profile: GirlProfile,
    relation: GirlRelationEntity?,
    onClick: () -> Unit
) {
    val effectiveMode = AyeshaMode.fromId(relation?.modeId ?: profile.defaultMode.id)
    val displayName = if (effectiveMode == AyeshaMode.CUSTOM) {
        relation?.customName?.trim()?.takeIf { it.isNotEmpty() } ?: profile.nameBn
    } else {
        profile.nameBn
    }
    val bondStage = BondStage.fromPoints(relation?.bondPoints ?: 0)
    val voiceOption = remember(profile.voiceName) { VoiceCatalog.findByName(profile.voiceName) }
    val previewText = relation?.lastMessagePreview?.takeIf { it.isNotBlank() } ?: profile.openingMessageBn
    val timeLabel = formatListTime(relation?.lastMessageTime ?: 0L)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp)
            .testTag("girl_chat_row_${profile.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(58.dp)) {
            Image(
                painter = painterResource(id = profile.outfit.drawableRes),
                contentDescription = displayName,
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f), CircleShape)
            )
            Box(
                modifier = Modifier
                    .size(13.dp)
                    .align(Alignment.BottomEnd)
                    .clip(CircleShape)
                    .background(TealSuccess)
                    .border(2.dp, NavyDeep, CircleShape)
            )
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "$displayName (${profile.age})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = effectiveMode.titleBn,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                Text(
                    text = timeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(2.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "${profile.personalityTagBn} • ${voiceOption.labelBn}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "Lv ${bondStage.level}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TealSuccess
                )
            }

            Spacer(Modifier.height(3.dp))

            Text(
                text = previewText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun formatListTime(timestamp: Long): String {
    if (timestamp <= 0L) return "এখনই"
    return try {
        SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(timestamp))
    } catch (_: Exception) {
        "এখনই"
    }
}
