package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.net.Uri
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.unit.min
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.components.AyeshaCard
import com.example.ui.components.AyeshaIcons
import com.example.ui.components.StatusBadge
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavySurfaceHigh
import com.example.ui.theme.TealSuccess
import com.example.video.Cartoon2dArtifact
import com.example.video.CartoonExportState
import com.example.video.CartoonSfxSynthesizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun Cartoon2dArtifactCard(
    artifact: Cartoon2dArtifact,
    exportState: CartoonExportState,
    onExportMp4: (String) -> Unit,
    onUseForShortsAnalysis: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var isPaused by remember(artifact.id) { mutableStateOf(false) }
    var isMuted by remember(artifact.id) { mutableStateOf(false) }
    var audioRestartNonce by remember(artifact.id) { mutableIntStateOf(0) }
    var showFullscreen by remember(artifact.id) { mutableStateOf(false) }
    var cardWebView by remember(artifact.id) { mutableStateOf<WebView?>(null) }

    var fullscreenWebView by remember(artifact.id) { mutableStateOf<WebView?>(null) }

    val hasAudio = artifact.audioMeta != null
    val isExportingThis = exportState.isExporting && exportState.artifactId == artifact.id
    val ratio = artifact.aspectSpec.aspectRatio.coerceIn(0.35f, 2.8f)

    // Synchronized AudioTrack loop playback + live Audio->Canvas clock lock (<45ms drift) for exact lip-sync
    LaunchedEffect(artifact.id, isPaused, isMuted, audioRestartNonce) {
        val pcmPath = artifact.audioMeta?.pcmFilePath ?: return@LaunchedEffect
        if (isPaused || isMuted) return@LaunchedEffect
        val file = File(pcmPath)
        if (!file.exists() || file.length() < 4) return@LaunchedEffect

        val audioBytes = withContext(Dispatchers.IO) { runCatching { file.readBytes() }.getOrNull() }
            ?: return@LaunchedEffect
        val totalSamples = (audioBytes.size / 2).toLong().coerceAtLeast(1L)
        val sampleRate = artifact.audioMeta.sampleRateHz.coerceAtLeast(8000)
        val activeTrackRef = java.util.concurrent.atomic.AtomicReference<AudioTrack?>(null)

        val audioJob = launch(Dispatchers.IO) {
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4800)

            var track: AudioTrack? = null
            try {
                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(maxOf(minBuf * 2, 9600))
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
                activeTrackRef.set(track)
                track.play()

                var offset = 0
                while (isActive) {
                    if (offset >= audioBytes.size) {
                        offset = 0
                    }
                    val chunk = minOf(4800, audioBytes.size - offset)
                    val written = track.write(audioBytes, offset, chunk)
                    if (written <= 0) break
                    offset += written
                }
            } catch (_: Exception) {
            } finally {
                activeTrackRef.set(null)
                runCatching {
                    track?.stop()
                    track?.release()
                }
            }
        }

        try {
            while (kotlinx.coroutines.currentCoroutineContext().isActive) {
                kotlinx.coroutines.delay(65L)
                val track = activeTrackRef.get() ?: continue
                val headFrames = track.playbackHeadPosition.toLong() and 0xFFFFFFFFL
                val loopedFrames = headFrames % totalSamples
                val sec = loopedFrames.toDouble() / sampleRate.toDouble()
                val syncJs = "if (window.__ayeshaSyncAudioTime) window.__ayeshaSyncAudioTime($sec);"
                cardWebView?.evaluateJavascript(syncJs, null)
                if (showFullscreen) {
                    fullscreenWebView?.evaluateJavascript(syncJs, null)
                }
            }
        } finally {
            audioJob.cancel()
        }
    }

    DisposableEffect(artifact.id) {
        onDispose {
            CartoonSfxSynthesizer.stopPreview()
        }
    }

    AyeshaCard(
        highlightBorder = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
        modifier = Modifier.testTag("cartoon_artifact_card_${artifact.id}")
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
                    imageVector = AyeshaIcons.Movie,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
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
                label = "${artifact.aspectSpec.label} • ${artifact.durationSec}সে",
                color = MaterialTheme.colorScheme.primary
            )
        }

        if (hasAudio) {
            Spacer(Modifier.height(6.dp))
            val dialogueCount = artifact.audioMeta?.dialogueTurns?.size ?: 0
            val sfxCount = artifact.audioMeta?.sfxCount ?: 0
            Text(
                text = buildString {
                    append("ভয়েস ও অডিও সক্রিয়")
                    if (dialogueCount > 0) append(" • ${dialogueCount}টি সংলাপ")
                    if (sfxCount > 0) append(" • ${sfxCount}টি SFX")
                },
                style = MaterialTheme.typography.labelSmall,
                color = TealSuccess,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(Modifier.height(10.dp))

        // Live HTML5 Canvas 2D stage matching the exact requested aspect ratio
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val maxCardHeight = 360.dp
            val targetWidth = min(maxWidth, maxCardHeight * ratio)
            val targetHeight = targetWidth / ratio

            Box(
                modifier = Modifier
                    .size(width = targetWidth, height = targetHeight)
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF090B16))
                    .border(1.dp, NavyBorder, RoundedCornerShape(14.dp))
                    .testTag("cartoon_stage_${artifact.id}")
            ) {
                CartoonWebViewStage(
                    artifact = artifact,
                    onWebViewReady = { cardWebView = it },
                    modifier = Modifier.fillMaxSize()
                )

                // Top-right fullscreen + mute toggle
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                ) {
                    if (hasAudio) {
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.55f)
                        ) {
                            IconButton(
                                onClick = { isMuted = !isMuted },
                                modifier = Modifier
                                    .size(40.dp)
                                    .testTag("cartoon_mute_${artifact.id}")
                            ) {
                                Icon(
                                    imageVector = if (isMuted) AyeshaIcons.MicOff else AyeshaIcons.VolumeUp,
                                    contentDescription = if (isMuted) "সাউন্ড চালু করুন" else "সাউন্ড মিউট করুন",
                                    tint = if (isMuted) Color.White.copy(alpha = 0.6f) else TealSuccess,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.55f)
                    ) {
                        IconButton(
                            onClick = { showFullscreen = true },
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("cartoon_fullscreen_${artifact.id}")
                        ) {
                            Icon(
                                imageVector = AyeshaIcons.OpenInNew,
                                contentDescription = "বড় পর্দায় দেখুন",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Bottom-right play/pause + restart overlay controls
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.6f)
                    ) {
                        IconButton(
                            onClick = {
                                cardWebView?.evaluateJavascript("window.__ayeshaSeek(0); window.__ayeshaSetPaused(false);", null)
                                isPaused = false
                                audioRestartNonce++
                            },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "প্রথম থেকে চালান",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.88f)
                    ) {
                        IconButton(
                            onClick = {
                                val nextPaused = !isPaused
                                isPaused = nextPaused
                                cardWebView?.evaluateJavascript("window.__ayeshaSetPaused($nextPaused);", null)
                            },
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("cartoon_play_pause_${artifact.id}")
                        ) {
                            Icon(
                                imageVector = if (isPaused) Icons.Default.PlayArrow else AyeshaIcons.Stop,
                                contentDescription = if (isPaused) "চালান" else "বিরতি",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Text(
            text = "রেশিও: ${artifact.aspectSpec.label} (${artifact.aspectSpec.widthPx}×${artifact.aspectSpec.heightPx}) • ২৪ FPS" +
                if (hasAudio) " • AAC অডিও" else "",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))

        when {
            isExportingThis -> {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LinearProgressIndicator(
                        progress = { exportState.progressFraction.coerceIn(0.02f, 1f) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = exportState.statusBn.ifBlank { "MP4 তৈরি হচ্ছে..." },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            artifact.exportedVideoUri != null -> {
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
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = TealSuccess,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "গ্যালারিতে সেভ হয়েছে: ${artifact.exportedFileName ?: "Movies/Ayesha"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val uri = runCatching { Uri.parse(artifact.exportedVideoUri) }.getOrNull()
                            if (uri != null) {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "video/mp4"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    clipData = android.content.ClipData.newRawUri("video", uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(sendIntent, "২ডি ভিডিও পাঠান"))
                                }.onFailure {
                                    onShowMessage("শেয়ার মেনু খোলা যায়নি।")
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("cartoon_share_mp4_${artifact.id}")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("শেয়ার", style = MaterialTheme.typography.labelLarge)
                    }

                    Button(
                        onClick = {
                            onUseForShortsAnalysis(artifact.exportedVideoUri)
                            onShowMessage("ভিডিওটি শর্টস বিশ্লেষণে যোগ হয়েছে—এবার পাঠালেই টাইটেল ও হ্যাশট্যাগ তৈরি হবে!")
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = TealSuccess),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("cartoon_analyze_mp4_${artifact.id}")
                    ) {
                        Icon(AyeshaIcons.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("টাইটেল-ট্যাগ", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            else -> {
                Button(
                    onClick = { onExportMp4(artifact.id) },
                    enabled = !exportState.isExporting,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("cartoon_export_mp4_${artifact.id}")
                ) {
                    Icon(AyeshaIcons.VideoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("গ্যালারিতে MP4 সেভ করুন (${artifact.durationSec}সে)")
                }
            }
        }
    }

    if (showFullscreen) {
        Dialog(
            onDismissRequest = { showFullscreen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                color = NavyDeep,
                modifier = Modifier.fillMaxSize()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = artifact.titleBn,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "${artifact.aspectSpec.label} • ${artifact.durationSec}সে",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.7f)
                            )
                        }
                        IconButton(
                            onClick = { showFullscreen = false },
                            colors = IconButtonDefaults.iconButtonColors(containerColor = NavySurfaceHigh),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "বন্ধ করুন", tint = Color.White)
                        }
                    }

                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(vertical = 12.dp)
                    ) {
                        val targetWidth = min(maxWidth, maxHeight * ratio)
                        val targetHeight = targetWidth / ratio
                        Box(
                            modifier = Modifier
                                .size(width = targetWidth, height = targetHeight)
                                .align(Alignment.Center)
                                .clip(RoundedCornerShape(16.dp))
                                .border(1.dp, NavyBorder, RoundedCornerShape(16.dp))
                        ) {
                            CartoonWebViewStage(
                                artifact = artifact,
                                onWebViewReady = { fullscreenWebView = it },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun CartoonWebViewStage(
    artifact: Cartoon2dArtifact,
    onWebViewReady: (WebView) -> Unit,
    modifier: Modifier = Modifier
) {
    val baseUrl = "https://ayesha.local/"
    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                setBackgroundColor(android.graphics.Color.parseColor("#090B16"))
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = false
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.cacheMode = WebSettings.LOAD_NO_CACHE
                settings.useWideViewPort = false
                settings.loadWithOverviewMode = false
                isVerticalScrollBarEnabled = false
                isHorizontalScrollBarEnabled = false
                webChromeClient = WebChromeClient()
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean = true
                }
                tag = artifact.id
                loadDataWithBaseURL(baseUrl, artifact.htmlDocument, "text/html", "utf-8", baseUrl)
                onWebViewReady(this)
            }
        },
        update = { webView ->
            if (webView.tag != artifact.id) {
                webView.tag = artifact.id
                webView.loadDataWithBaseURL(baseUrl, artifact.htmlDocument, "text/html", "utf-8", baseUrl)
            }
            onWebViewReady(webView)
        },
        onRelease = { webView ->
            runCatching {
                webView.stopLoading()
                webView.destroy()
            }
        },
        modifier = modifier
    )
}
