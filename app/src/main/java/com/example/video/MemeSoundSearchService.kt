package com.example.video

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.URLEncoder
import java.nio.ByteOrder
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

sealed class MemeSearchOutcome {
    data class Success(val items: List<OnlineSoundItem>) : MemeSearchOutcome()
    data class Failure(val messageBn: String) : MemeSearchOutcome()
}

/**
 * Zero-API-key searchable online meme & real-world sound effect client
 * querying Wikimedia Commons Audio + Internet Archive Audio libraries,
 * with local cache + MediaCodec PCM decoder into 24kHz mono ShortArray.
 */
class MemeSoundSearchService(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()
) {

    suspend fun searchOnlineSounds(query: String): MemeSearchOutcome = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim().ifBlank { "funny cartoon meme sound" }
        val collected = mutableListOf<OnlineSoundItem>()

        // 1. Wikimedia Commons Audio Search
        runCatching {
            val encoded = URLEncoder.encode("filetype:audio $cleanQuery", "UTF-8")
            val url = "https://commons.wikimedia.org/w/api.php" +
                "?action=query&generator=search&gsrnamespace=6&gsrlimit=14" +
                "&gsrsearch=$encoded&prop=imageinfo&iiprop=url|mime|size&format=json"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "AyeshaAndroidStudio/1.0")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    collected += parseWikimediaAudioJson(body)
                }
            }
        }

        // 2. Internet Archive Public Audio Search (fallback/expansion)
        if (collected.size < 8) {
            runCatching {
                val q = URLEncoder.encode("($cleanQuery) AND mediatype:(audio)", "UTF-8")
                val url = "https://archive.org/advancedsearch.php?q=$q&fl[]=identifier,title&rows=10&output=json"
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", "AyeshaAndroidStudio/1.0")
                    .get()
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val body = resp.body?.string().orEmpty()
                        val ids = parseInternetArchiveSearchIds(body)
                        for ((id, title) in ids.take(5)) {
                            resolveArchiveAudioUrl(id, title)?.let { collected += it }
                        }
                    }
                }
            }
        }

        val unique = collected.distinctBy { it.audioUrl }
        if (unique.isEmpty()) {
            MemeSearchOutcome.Failure("অনলাইনে «$cleanQuery»-এর কোনো অডিও পাওয়া যায়নি। অন্য ইংরেজি শব্দ যেমন 'laugh', 'cat', 'boom', 'horn' লিখে খুঁজুন।")
        } else {
            MemeSearchOutcome.Success(unique)
        }
    }

    private fun resolveArchiveAudioUrl(identifier: String, title: String): OnlineSoundItem? {
        return runCatching {
            val url = "https://archive.org/metadata/${URLEncoder.encode(identifier, "UTF-8")}/files"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "AyeshaAndroidStudio/1.0")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val raw = resp.body?.string().orEmpty()
                val root = mapAdapter.fromJson(raw) ?: return@runCatching null
                val files = root["result"] as? List<*> ?: return@runCatching null
                val picked = files.mapNotNull { it as? Map<*, *> }.firstOrNull { f ->
                    val name = (f["name"] as? String)?.lowercase().orEmpty()
                    val size = (f["size"] as? String)?.toLongOrNull() ?: 0L
                    (name.endsWith(".mp3") || name.endsWith(".ogg") || name.endsWith(".wav")) &&
                        size in 1_000L..4_500_000L
                } ?: return@runCatching null
                val fileName = (picked["name"] as? String).orEmpty()
                val safePath = fileName.split("/").joinToString("/") {
                    URLEncoder.encode(it, "UTF-8").replace("+", "%20")
                }
                OnlineSoundItem(
                    id = "ia_$identifier",
                    title = title.take(55).ifBlank { identifier },
                    sourceLabel = "Archive Audio",
                    audioUrl = "https://archive.org/download/$identifier/$safePath",
                    mimeType = if (fileName.endsWith(".mp3")) "audio/mpeg" else "audio/ogg"
                )
            }
        }.getOrNull()
    }

    suspend fun downloadAndDecodePcm24k(
        context: Context,
        audioUrl: String,
        maxSeconds: Int = 8
    ): ShortArray? = withContext(Dispatchers.IO) {
        val cacheDir = File(context.cacheDir, "meme_sfx_cache").apply { mkdirs() }
        val keyHash = audioUrl.hashCode().toUInt().toString(16)
        val cachedFile = File(cacheDir, "sfx_$keyHash.audio")

        if (!cachedFile.exists() || cachedFile.length() == 0L) {
            val ok = runCatching {
                val req = Request.Builder()
                    .url(audioUrl)
                    .header("User-Agent", "AyeshaAndroidStudio/1.0")
                    .get()
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@runCatching false
                    val bytes = resp.body?.bytes() ?: return@runCatching false
                    if (bytes.isEmpty() || bytes.size > 6_000_000) return@runCatching false
                    cachedFile.writeBytes(bytes)
                    true
                }
            }.getOrDefault(false)
            if (!ok) return@withContext null
        }

        decodeFileTo24kMonoPcm(cachedFile, maxSeconds)
    }

    companion object {
        private val moshi = Moshi.Builder().build()
        private val mapType = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
        private val mapAdapter = moshi.adapter<Map<String, Any?>>(mapType)

        fun parseWikimediaAudioJson(rawJson: String): List<OnlineSoundItem> {
            return try {
                val root = mapAdapter.fromJson(rawJson) ?: return emptyList()
                val query = root["query"] as? Map<*, *> ?: return emptyList()
                val pages = query["pages"] as? Map<*, *> ?: return emptyList()
                val out = mutableListOf<OnlineSoundItem>()
                for ((_, value) in pages) {
                    val page = value as? Map<*, *> ?: continue
                    val title = (page["title"] as? String)
                        ?.removePrefix("File:")
                        ?.substringBeforeLast('.')
                        ?.replace('_', ' ')
                        ?.trim()
                        .orEmpty()
                    val infos = page["imageinfo"] as? List<*> ?: continue
                    val info = infos.firstOrNull() as? Map<*, *> ?: continue
                    val url = (info["url"] as? String)?.trim().orEmpty()
                    val mime = (info["mime"] as? String)?.trim().orEmpty()
                    val size = (info["size"] as? Number)?.toLong() ?: 0L
                    if (url.startsWith("https://") && size in 500L..5_000_000L) {
                        out += OnlineSoundItem(
                            id = "wm_${url.hashCode()}",
                            title = title.ifBlank { "Meme Sound" },
                            sourceLabel = "Wikimedia Commons",
                            audioUrl = url,
                            mimeType = mime.ifBlank { "audio/ogg" }
                        )
                    }
                }
                out
            } catch (_: Exception) {
                emptyList()
            }
        }

        fun parseInternetArchiveSearchIds(rawJson: String): List<Pair<String, String>> {
            return try {
                val root = mapAdapter.fromJson(rawJson) ?: return emptyList()
                val resp = root["response"] as? Map<*, *> ?: return emptyList()
                val docs = resp["docs"] as? List<*> ?: return emptyList()
                docs.mapNotNull { doc ->
                    val map = doc as? Map<*, *> ?: return@mapNotNull null
                    val id = (map["identifier"] as? String)?.trim().orEmpty()
                    val title = (map["title"] as? String)?.trim().orEmpty()
                    if (id.isNotBlank()) id to title else null
                }
            } catch (_: Exception) {
                emptyList()
            }
        }

        fun decodeFileTo24kMonoPcm(file: File, maxSeconds: Int = 10): ShortArray? {
            if (!file.exists() || file.length() == 0L) return null
            val extractor = MediaExtractor()
            var codec: MediaCodec? = null
            return try {
                extractor.setDataSource(file.absolutePath)
                var audioTrackIdx = -1
                var inputFormat: MediaFormat? = null
                for (i in 0 until extractor.trackCount) {
                    val fmt = extractor.getTrackFormat(i)
                    val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                    if (mime.startsWith("audio/")) {
                        audioTrackIdx = i
                        inputFormat = fmt
                        break
                    }
                }
                if (audioTrackIdx < 0 || inputFormat == null) return null
                extractor.selectTrack(audioTrackIdx)

                val mime = inputFormat.getString(MediaFormat.KEY_MIME).orEmpty()
                val dec = MediaCodec.createDecoderByType(mime)
                codec = dec
                dec.configure(inputFormat, null, null, 0)
                dec.start()

                var sampleRate = inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                var channels = if (inputFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                    inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                } else 1

                val pcmRaw = ByteArrayOutputStream()
                val info = MediaCodec.BufferInfo()
                var sawInputEos = false
                var sawOutputEos = false
                val maxOutputBytes = sampleRate * channels * 2 * maxSeconds

                while (!sawOutputEos && pcmRaw.size() < maxOutputBytes) {
                    if (!sawInputEos) {
                        val inIdx = dec.dequeueInputBuffer(5_000L)
                        if (inIdx >= 0) {
                            val inBuf = dec.getInputBuffer(inIdx)
                            val sampleSize = if (inBuf != null) extractor.readSampleData(inBuf, 0) else -1
                            if (sampleSize < 0) {
                                dec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                sawInputEos = true
                            } else {
                                dec.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }

                    val outIdx = dec.dequeueOutputBuffer(info, 5_000L)
                    when {
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            val outFmt = dec.outputFormat
                            if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                                sampleRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                            }
                            if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                                channels = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                            }
                        }
                        outIdx >= 0 -> {
                            val outBuf = dec.getOutputBuffer(outIdx)
                            if (outBuf != null && info.size > 0) {
                                outBuf.position(info.offset)
                                outBuf.limit(info.offset + info.size)
                                val chunk = ByteArray(info.size)
                                outBuf.get(chunk)
                                pcmRaw.write(chunk)
                            }
                            dec.releaseOutputBuffer(outIdx, false)
                            if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                sawOutputEos = true
                            }
                        }
                    }
                }

                val bytes = pcmRaw.toByteArray()
                if (bytes.size < 4) return null
                val bb = java.nio.ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
                val totalShorts = bytes.size / 2
                val totalFrames = totalShorts / channels
                if (totalFrames <= 0) return null

                val mono = ShortArray(totalFrames)
                for (f in 0 until totalFrames) {
                    var sum = 0
                    for (c in 0 until channels) {
                        sum += bb.short.toInt()
                    }
                    mono[f] = (sum / channels).coerceIn(-32767, 32767).toShort()
                }
                resampleTo24k(mono, sampleRate)
            } catch (_: Exception) {
                null
            } finally {
                runCatching { codec?.stop() }
                runCatching { codec?.release() }
                runCatching { extractor.release() }
            }
        }

        fun resampleTo24k(input: ShortArray, srcRate: Int): ShortArray {
            if (input.isEmpty() || srcRate <= 0 || srcRate == CartoonSfxSynthesizer.SAMPLE_RATE) return input
            val targetRate = CartoonSfxSynthesizer.SAMPLE_RATE
            val ratio = srcRate.toDouble() / targetRate.toDouble()
            val outLen = ((input.size / ratio).roundToInt()).coerceAtLeast(1)
            val out = ShortArray(outLen)
            for (i in 0 until outLen) {
                val srcPos = i * ratio
                val i0 = srcPos.toInt().coerceIn(0, input.lastIndex)
                val i1 = (i0 + 1).coerceIn(0, input.lastIndex)
                val frac = srcPos - i0
                val sample = input[i0] * (1.0 - frac) + input[i1] * frac
                out[i] = sample.roundToInt().coerceIn(-32767, 32767).toShort()
            }
            return out
        }
    }
}
