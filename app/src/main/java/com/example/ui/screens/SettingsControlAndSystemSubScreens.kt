package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.AccentTheme
import com.example.ui.PermissionSnapshot
import com.example.ui.components.AyeshaBackground
import com.example.ui.components.AyeshaCard
import com.example.ui.components.AyeshaIcons
import com.example.ui.components.StatusBadge
import com.example.ui.components.SubScreenTopBar
import com.example.ui.components.SystemIntentUtils
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.NavySurfaceHigh
import com.example.ui.theme.RoseDanger
import com.example.ui.theme.TealSuccess

@Composable
fun SettingsPermissionsBatterySubScreen(
    permissions: PermissionSnapshot,
    onRefreshPermissions: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) onRefreshPermissions()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onRefreshPermissions() }
    val camLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onRefreshPermissions() }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onRefreshPermissions() }

    AyeshaBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            SubScreenTopBar(title = "পারমিশন ও ব্যাটারি", onBack = onBack)
            Column(
                modifier = Modifier
                    .widthIn(max = 580.dp)
                    .padding(horizontal = 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LivePermissionRow("মাইক্রোফোন", permissions.hasMic) {
                    micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
                LivePermissionRow("ক্যামেরা", permissions.hasCamera) {
                    camLauncher.launch(Manifest.permission.CAMERA)
                }
                LivePermissionRow("নোটিফিকেশন", permissions.hasNotifications) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        SystemIntentUtils.openNotificationSettings(context)
                    }
                }

                Spacer(Modifier.height(6.dp))
                AyeshaCard(highlightBorder = AmberWarning.copy(alpha = 0.6f)) {
                    Text(
                        text = "দীর্ঘ কলের জন্য ব্যাটারি পরামর্শ",
                        style = MaterialTheme.typography.titleMedium,
                        color = AmberWarning
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "যদি অনেকক্ষণ কথা বলার সময় ফোনের পাওয়ার সেভার কল বন্ধ করে দেয়, তবে নিচের বোতাম থেকে App info > Battery-তে গিয়ে 'Unrestricted' বেছে নিতে পারেন।",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { SystemIntentUtils.openAppDetailsSettings(context) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("অ্যাপের ব্যাটারি তথ্য খুলুন")
                    }
                }
            }
        }
    }
}

@Composable
private fun LivePermissionRow(
    title: String,
    granted: Boolean,
    onFix: () -> Unit
) {
    AyeshaCard(highlightBorder = if (granted) TealSuccess.copy(alpha = 0.5f) else AmberWarning.copy(alpha = 0.5f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = if (granted) "অনুমতি দেওয়া আছে" else "চালু করা প্রয়োজন",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (granted) TealSuccess else AmberWarning
                )
            }
            if (!granted) {
                Button(onClick = onFix) {
                    Text("ঠিক করুন")
                }
            } else {
                StatusBadge(label = "ঠিক আছে", color = TealSuccess)
            }
        }
    }
}

@Composable
fun SettingsThemeAboutSubScreen(
    accentTheme: AccentTheme,
    dailyGreetingEnabled: Boolean,
    onSelectTheme: (AccentTheme) -> Unit,
    onToggleDailyGreeting: (Boolean) -> Unit,
    onDeleteAllAppData: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    var confirmWipe by remember { mutableStateOf(false) }

    AyeshaBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            SubScreenTopBar(title = "থিম ও তথ্য", onBack = onBack)
            Column(
                modifier = Modifier
                    .widthIn(max = 580.dp)
                    .padding(horizontal = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AyeshaCard {
                    Text("অ্যাকসেন্ট রঙ বেছে নিন", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AccentTheme.entries.take(2).forEach { theme ->
                            FilterChip(
                                selected = accentTheme == theme,
                                onClick = { onSelectTheme(theme) },
                                label = { Text(theme.labelBn) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AccentTheme.entries.drop(2).forEach { theme ->
                            FilterChip(
                                selected = accentTheme == theme,
                                onClick = { onSelectTheme(theme) },
                                label = { Text(theme.labelBn) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                AyeshaCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("দৈনিক শুভেচ্ছা নোটিফিকেশন", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "প্রতিদিন সকালে একটি সংক্ষিপ্ত শুভেচ্ছা বার্তা পাঠাবে (ডিফল্টভাবে বন্ধ)।",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = dailyGreetingEnabled, onCheckedChange = onToggleDailyGreeting)
                    }
                }

                AyeshaCard {
                    Text("গোপনীয়তা ও বিনোদন তথ্য", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "আপনার Gemini API কী অ্যান্ড্রয়েড Keystore-এ এনক্রিপ্টেড অবস্থায় শুধু এই ফোনে থাকে এবং ক্লাউড ব্যাকআপে যায় না। কোনো অডিও বা ভিডিও কল রেকর্ড করা হয় না। লাইভ কথোপকথন ও ক্যামেরার দৃশ্য কেবল রিয়েল-টাইম জবাবের জন্য Google Gemini Live API-তে যায়। আয়শা একটি ১৮+ কাল্পনিক AI বিনোদন সঙ্গী।",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                AyeshaCard {
                    Text("ব্যবহার নির্দেশিকা", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "• হোম থেকে গার্লফ্রেন্ড, ওয়াইফ অথবা কাস্টম মোড বেছে অডিও বা ভিডিও শুরু করুন।\n• কথা চলাকালে নতুন পোশাক বা শাড়ির রঙ বললে আয়শা সাথে সাথে পোশাক পরিবর্তন করবে।\n• আয়শা কথা বলার সময় আপনি কথা বললে সে সাথে সাথে থেমে আপনার কথা শুনবে।",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                OutlinedButton(
                    onClick = { confirmWipe = true },
                    border = BorderStroke(1.dp, RoseDanger),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("delete_all_app_data_button")
                ) {
                    Icon(AyeshaIcons.DeleteForever, contentDescription = null, tint = RoseDanger)
                    Spacer(Modifier.width(8.dp))
                    Text("অ্যাপের সব ডেটা মুছে ফেলুন", color = RoseDanger)
                }
            }
        }
    }

    if (confirmWipe) {
        AlertDialog(
            onDismissRequest = { confirmWipe = false },
            containerColor = NavySurfaceHigh,
            title = { Text("সব ডেটা স্থায়ীভাবে মুছবেন?") },
            text = { Text("আপনার API কী, সব স্মৃতি, কাস্টম চরিত্র, ইতিহাস এবং সেটিংস মুছে অ্যাপটি প্রথমবারের অবস্থায় ফিরে যাবে।") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmWipe = false
                        onDeleteAllAppData()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RoseDanger)
                ) { Text("হ্যাঁ, সব মুছুন") }
            },
            dismissButton = {
                TextButton(onClick = { confirmWipe = false }) { Text("বাতিল") }
            }
        )
    }
}
