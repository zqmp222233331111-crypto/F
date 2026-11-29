package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.VideoView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ui.components.AyeshaCard
import com.example.ui.components.AyeshaIcons
import com.example.ui.components.StatusBadge
import com.example.ui.components.formatDurationBn
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.TealSuccess
import com.example.video.EditedVideoArtifact

@Composable
fun EditedVideoArtifactCard(
    artifact: EditedVideoArtifact,
    onReEditVideo: (String) -> Unit,
    onUseForShortsAnalysis: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var isPlaying by remember(artifact.id) { mutableStateOf(false) }
    var videoViewRef by remember(artifact.id) { mutableStateOf<VideoView?>(null) }

    AyeshaCard(
        highlightBorder = TealSuccess.copy(alpha = 0.6f),
        modifier = Modifier.testTag("edited_video_card_${artifact.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = AyeshaIcons.Tune,
                    contentDescription = null,
                    tint = TealSuccess,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = artifact.titleBn,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2
                )
            }
            Spacer(Modifier.width(8.dp))
            StatusBadge(
                label = "${artifact.aspectLabel} • ${formatDurationBn((artifact.durationMs / 1000L).coerceAtLeast(1L))}",
                color = TealSuccess
            )
        }

        Spacer(Modifier.height(6.dp))
        Text(
            text = artifact.editSummaryBn,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF090B16))
                .border(1.dp, NavyBorder, RoundedCornerShape(14.dp))
        ) {
            AndroidView(
                factory = { ctx ->
                    VideoView(ctx).apply {
                        setOnPreparedListener { mp ->
                            mp.isLooping = true
                            seekTo(100)
                        }
                        setOnCompletionListener {
                            isPlaying = false
                        }
                        runCatching {
                            setVideoURI(Uri.parse(artifact.outputContentUri))
                        }
                        videoViewRef = this
                    }
                },
                update = { vv ->
                    videoViewRef = vv
                },
                onRelease = { vv ->
                    runCatching { vv.stopPlayback() }
                },
                modifier = Modifier.fillMaxSize()
            )

            Surface(
                shape = CircleShape,
                color = TealSuccess.copy(alpha = 0.88f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
            ) {
                IconButton(
                    onClick = {
                        val vv = videoViewRef
                        if (vv != null) {
                            if (isPlaying) {
                                vv.pause()
                                isPlaying = false
                            } else {
                                vv.start()
                                isPlaying = true
                            }
                        }
                    },
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = if (isPlaying) AyeshaIcons.Stop else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "বিরতি" else "ভিডিও চালান",
                        tint = Color.White
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = TealSuccess.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, TealSuccess.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Check, contentDescription = null, tint = TealSuccess, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "গ্যালারিতে সেভ হয়েছে: ${artifact.outputFileName}",
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    val uri = runCatching { Uri.parse(artifact.outputContentUri) }.getOrNull()
                    if (uri != null) {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "video/mp4"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            clipData = android.content.ClipData.newRawUri("video", uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        runCatching {
                            context.startActivity(Intent.createChooser(intent, "এডিটেড ভিডিও শেয়ার করুন"))
                        }.onFailure {
                            onShowMessage("শেয়ার মেনু খোলা যায়নি।")
                        }
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("edited_video_share_${artifact.id}")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("শেয়ার", style = MaterialTheme.typography.labelMedium)
            }

            OutlinedButton(
                onClick = {
                    onReEditVideo(artifact.outputContentUri)
                    onShowMessage("এডিটেড ভিডিও আবার এডিটের জন্য যুক্ত হয়েছে!")
                },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("edited_video_reedit_${artifact.id}")
            ) {
                Icon(AyeshaIcons.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("আবার এডিট", style = MaterialTheme.typography.labelMedium)
            }
        }

        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                onUseForShortsAnalysis(artifact.outputContentUri)
                onShowMessage("এডিটেড ভিডিওটি শর্টস বিশ্লেষণে যোগ হয়েছে!")
            },
            colors = ButtonDefaults.buttonColors(containerColor = TealSuccess),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("edited_video_analyze_${artifact.id}")
        ) {
            Icon(AyeshaIcons.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("টাইটেল, হ্যাশট্যাগ ও ভাইরাল স্কোর নিন")
        }
    }
}
