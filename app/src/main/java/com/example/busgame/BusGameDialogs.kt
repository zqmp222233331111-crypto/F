package com.example.busgame

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.AyeshaIcons
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavySurfaceHigh
import com.example.ui.theme.TealSuccess

@Composable
fun HighwayHotelDialog(
    stamina: Int,
    cashTaka: Int,
    onOrderFood: (HotelFoodItem) -> Unit,
    onTalkHotelManager: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NavySurfaceHigh,
        title = {
            Column {
                Text(
                    text = "হাইওয়ে বাংলা হোটেল ও চা স্টল",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "এনার্জি: $stamina% • আপনার টাকা: $cashTaka৳",
                    style = MaterialTheme.typography.labelMedium,
                    color = TealSuccess
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HotelFoodItem.entries.forEach { item ->
                    Surface(
                        color = NavySurface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, NavyBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.nameBn,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "দাম: ${item.priceTaka}৳ • +${item.staminaRestore}% এনার্জি",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                            Button(
                                onClick = { onOrderFood(item) },
                                enabled = cashTaka >= item.priceTaka,
                                modifier = Modifier.testTag("hotel_order_${item.id}")
                            ) {
                                Text("খান")
                            }
                        }
                    }
                }
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onTalkHotelManager()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("হোটেল ম্যানেজার করিম ভাইয়ের সাথে কথা বলুন")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("হোটেল থেকে বের হন") }
        }
    )
}

@Composable
fun InteriorPassengersDialog(
    passengers: List<BusPassenger>,
    cashTaka: Int,
    role: PlayerRole,
    onCollectFare: (String) -> Unit,
    onServeSnack: (String) -> Unit,
    onTalkPassenger: (BusPassenger) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NavySurfaceHigh,
        title = {
            Column {
                Text(
                    text = "গাড়ির ভেতরের যাত্রী ও ভাড়া কাটা",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "বর্তমান দায়িত্ব: ${role.labelBn} • মোট আয়: $cashTaka৳",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        text = {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(320.dp)
            ) {
                items(passengers, key = { it.id }) { p ->
                    Surface(
                        color = NavySurface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, NavyBorder)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${p.seatLabel} • ${p.nameBn}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "গন্তব্য: ${p.destinationBn}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                            Text(
                                text = p.personaTagBn,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Button(
                                    onClick = { onCollectFare(p.id) },
                                    enabled = !p.farePaid,
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.testTag("fare_btn_${p.id}")
                                ) {
                                    Text(
                                        text = if (p.farePaid) "টিকিট কাটা ✓" else "ভাড়া ${p.fareTaka}৳",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                                OutlinedButton(
                                    onClick = { onServeSnack(p.id) },
                                    enabled = !p.servedSnack,
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = if (p.servedSnack) "নাস্তা ✓" else "নাস্তা +৩০৳",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                                OutlinedButton(
                                    onClick = { onTalkPassenger(p) },
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text("কথা", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("বন্ধ করুন") }
        }
    )
}

@Composable
fun NpcDialogueDialog(
    npc: HighwayNpc,
    history: List<DialogueEntry>,
    isListeningVoice: Boolean,
    isGeneratingReply: Boolean,
    onStartMic: () -> Unit,
    onSendText: (String) -> Unit,
    onSwitchNpc: (HighwayNpc) -> Unit,
    onDismiss: () -> Unit
) {
    var draft by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NavySurfaceHigh,
        title = {
            Column {
                Text(
                    text = npc.nameBn,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = npc.roleBn,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val npcs = listOf(BusNpcCatalog.helperSuman, BusNpcCatalog.tanishaStop, BusNpcCatalog.hotelMaster)
                    items(npcs, key = { it.id }) { candidate ->
                        FilterChip(
                            selected = candidate.id == npc.id,
                            onClick = { onSwitchNpc(candidate) },
                            label = { Text(candidate.nameBn.substringBefore(" (")) }
                        )
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(125.dp)
                ) {
                    items(history) { item ->
                        Surface(
                            color = if (item.isPlayer) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f) else NavySurface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, NavyBorder)
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text(
                                    text = item.speakerBn,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (item.isPlayer) MaterialTheme.colorScheme.primary else TealSuccess
                                )
                                Text(
                                    text = item.textBn,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }

                // Quick Bengali funny replies
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(npc.quickRepliesBn) { quick ->
                        FilterChip(
                            selected = false,
                            onClick = { onSendText(quick) },
                            label = { Text(quick, maxLines = 1) }
                        )
                    }
                }

                // Voice Mic + Text input row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = onStartMic,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(if (isListeningVoice) AmberWarning else MaterialTheme.colorScheme.secondary)
                            .testTag("npc_mic_button")
                    ) {
                        Icon(
                            imageVector = AyeshaIcons.Mic,
                            contentDescription = "মাইক্রোফোনে বাংলায় কথা বলুন",
                            tint = Color.Black
                        )
                    }

                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        placeholder = {
                            Text(
                                if (isListeningVoice) "শুনছি... বাংলায় বলুন"
                                else if (isGeneratingReply) "উত্তর আসছে..."
                                else "বাংলায় লিখুন..."
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )

                    IconButton(
                        onClick = {
                            val msg = draft.trim()
                            if (msg.isNotEmpty()) {
                                draft = ""
                                onSendText(msg)
                            }
                        },
                        enabled = draft.isNotBlank() && !isGeneratingReply,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "পাঠান")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("বন্ধ করুন") }
        }
    )
}

@Composable
fun BusCustomizerDialog(
    state: BusGameUiState,
    onSelectRoute: (BangladeshiRoute) -> Unit,
    onSelectLivery: (BusLivery) -> Unit,
    onSelectWeather: (WeatherCycle) -> Unit,
    onSelectOrientation: (ScreenOrientationPref) -> Unit,
    onToggleSwapControls: () -> Unit,
    onToggleHideHudOnRecord: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NavySurfaceHigh,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("বাস, রুট ও কন্ট্রোল সেটিংস", style = MaterialTheme.typography.titleLarge)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "বন্ধ")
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
                Text("বাংলাদেশি রুট নির্বাচন", style = MaterialTheme.typography.titleSmall)
                BangladeshiRoute.entries.forEach { route ->
                    FilterChip(
                        selected = state.activeRoute == route,
                        onClick = { onSelectRoute(route) },
                        label = { Text("${route.titleBn} (${route.bridgeNameBn})") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Text("বাসের রঙ ও ডিজাইন", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(BusLivery.entries, key = { it.id }) { livery ->
                        FilterChip(
                            selected = state.busLivery == livery,
                            onClick = { onSelectLivery(livery) },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(livery.previewColor)
                                )
                            },
                            label = { Text(livery.nameBn) }
                        )
                    }
                }

                Text("দিন-রাত ও আবহাওয়া", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(WeatherCycle.entries, key = { it.id }) { w ->
                        FilterChip(
                            selected = state.weather == w,
                            onClick = { onSelectWeather(w) },
                            label = { Text(w.labelBn) }
                        )
                    }
                }

                Text("স্ক্রিন ঘোরানো (সোজা / আড়াআড়ি)", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ScreenOrientationPref.entries, key = { it.name }) { pref ->
                        FilterChip(
                            selected = state.orientationPref == pref,
                            onClick = { onSelectOrientation(pref) },
                            label = { Text(pref.labelBn) }
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleHideHudOnRecord() }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("রেকর্ডিংয়ের সময় স্ক্রিনের বাটনও লুকান", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "সেভ হওয়া ভিডিওতে এমনিতেও কোনো বাটন থাকবে না; এটি চালু করলে খেলার সময় স্ক্রিনেও বাটন দেখা যাবে না",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = state.hideHudWhileRecording, onCheckedChange = { onToggleHideHudOnRecord() })
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleSwapControls() }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("বাম-ডান বাটন অদলবদল", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "ডিফল্ট: বামে টান ও ব্রেক, ডানে ◀ বামে ও ডানে ▶",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = state.swapControlsLeftRight, onCheckedChange = { onToggleSwapControls() })
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("ঠিক আছে")
            }
        }
    )
}
