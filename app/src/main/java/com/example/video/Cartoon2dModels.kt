package com.example.video

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

enum class CartoonRatioPreset(
    val id: String,
    val labelBn: String,
    val ratioW: Float,
    val ratioH: Float
) {
    AUTO("auto", "অটো", 9f, 16f),
    PORTRAIT_9_16("9:16", "9:16", 9f, 16f),
    LANDSCAPE_16_9("16:9", "16:9", 16f, 9f),
    SQUARE_1_1("1:1", "1:1", 1f, 1f),
    PORTRAIT_4_5("4:5", "4:5", 4f, 5f),
    CLASSIC_4_3("4:3", "4:3", 4f, 3f);

    companion object {
        fun fromId(id: String?): CartoonRatioPreset =
            entries.firstOrNull { it.id == id } ?: AUTO
    }
}

data class CartoonAspectSpec(
    val label: String,
    val ratioW: Float,
    val ratioH: Float,
    val widthPx: Int,
    val heightPx: Int
) {
    val aspectRatio: Float get() = widthPx.toFloat() / heightPx.toFloat().coerceAtLeast(1f)
    val isLandscape: Boolean get() = widthPx > heightPx
    val isSquare: Boolean get() = widthPx == heightPx
}

data class DialogueTurnInfo(
    val speakerId: String,
    val speakerNameBn: String,
    val text: String,
    val startSec: Float,
    val endSec: Float,
    val voicePresetId: String
)

data class CartoonAudioMeta(
    val pcmFilePath: String,
    val sampleRateHz: Int = CartoonSfxSynthesizer.SAMPLE_RATE,
    val dialogueTurns: List<DialogueTurnInfo> = emptyList(),
    val sfxCount: Int = 0
)

data class Cartoon2dArtifact(
    val id: String,
    val titleBn: String,
    val prompt: String,
    val sceneSummaryBn: String,
    val aspectSpec: CartoonAspectSpec,
    val durationSec: Int,
    val fps: Int = 24,
    val htmlDocument: String,
    val jsBody: String,
    val audioMeta: CartoonAudioMeta? = null,
    val exportedVideoUri: String? = null,
    val exportedFileName: String? = null
)

data class CartoonExportState(
    val artifactId: String? = null,
    val isExporting: Boolean = false,
    val progressFraction: Float = 0f,
    val statusBn: String = ""
)

object CartoonVideoSpecResolver {
    const val MIN_DURATION_SEC = 5
    const val MAX_DURATION_SEC = 180
    const val DEFAULT_DURATION_SEC = 15

    val quickDurationOptionsSec = listOf(10, 15, 30, 60, 120, 180)

    fun formatDurationChipBn(sec: Int): String = when {
        sec >= 60 && sec % 60 == 0 -> "${sec / 60}মি"
        else -> "${sec}সে"
    }

    /**
     * Resolves the exact target aspect ratio for a 2D cartoon generation request.
     * Any explicit ratio or orientation requested inside the user's prompt ALWAYS
     * takes priority over the chip preset so the user gets the exact ratio they ask for.
     */
    fun resolveAspectSpec(
        prompt: String,
        selectedPreset: CartoonRatioPreset = CartoonRatioPreset.AUTO
    ): CartoonAspectSpec {
        val normalized = normalizeDigits(prompt)

        // 1. Explicit W:H or WxH or W×H ratio inside prompt (e.g. 16:9, 9:16, 4:5, 21:9, 3:2)
        val ratioRegex = Regex("""(?<!\d)(\d{1,2}(?:\.\d+)?)\s*[:×xX]\s*(\d{1,2}(?:\.\d+)?)(?!\d)""")
        val matches = ratioRegex.findAll(normalized)
        for (match in matches) {
            val afterIdx = match.range.last + 1
            val trailing = normalized.substring(afterIdx).trimStart().lowercase()
            // Ignore clock/duration expressions like "10:30 মিনিট" or "5:00 pm"
            if (trailing.startsWith("am") || trailing.startsWith("pm") ||
                trailing.startsWith("মিনিট") || trailing.startsWith("min") ||
                trailing.startsWith("টা")
            ) {
                continue
            }
            val rw = match.groupValues[1].toFloatOrNull() ?: continue
            val rh = match.groupValues[2].toFloatOrNull() ?: continue
            if (rw in 1f..32f && rh in 1f..32f) {
                val cleanLabel = "${formatRatioNum(rw)}:${formatRatioNum(rh)}"
                val (wPx, hPx) = computeExportDimensions(rw, rh)
                return CartoonAspectSpec(cleanLabel, rw, rh, wPx, hPx)
            }
        }

        // 2. Natural-language orientation keywords in Bengali/English inside prompt
        val lower = normalized.lowercase()
        val keywordPair: Triple<String, Float, Float>? = when {
            lower.contains("21:9") || lower.contains("সিনেম্যাটিক") || lower.contains("cinematic") ->
                Triple("21:9", 21f, 9f)
            lower.contains("landscape") || lower.contains("horizontal") || lower.contains("widescreen") ||
                lower.contains("ল্যান্ডস্কেপ") || lower.contains("আড়াআড়ি") || lower.contains("আড়াআড়ি") ||
                lower.contains("চওড়া") || lower.contains("চওড়া") ||
                (lower.contains("ইউটিউব") && !lower.contains("শর্ট")) ||
                (lower.contains("youtube") && !lower.contains("short")) ->
                Triple("16:9", 16f, 9f)
            lower.contains("square") || lower.contains("স্কয়ার") || lower.contains("স্কয়ার") ||
                lower.contains("বর্গ") || lower.contains("চারকোনা") ->
                Triple("1:1", 1f, 1f)
            lower.contains("shorts") || lower.contains("reels") || lower.contains("tiktok") ||
                lower.contains("vertical") || lower.contains("portrait") ||
                lower.contains("শর্টস") || lower.contains("শর্ট") ||
                lower.contains("রিলস") || lower.contains("টিকটক") ||
                lower.contains("লম্বা") || lower.contains("খাড়া") || lower.contains("খাড়া") ->
                Triple("9:16", 9f, 16f)
            else -> null
        }
        if (keywordPair != null) {
            val (wPx, hPx) = computeExportDimensions(keywordPair.second, keywordPair.third)
            return CartoonAspectSpec(keywordPair.first, keywordPair.second, keywordPair.third, wPx, hPx)
        }

        // 3. Selected UI chip preset (fallback to 9:16 when AUTO)
        val effectivePreset = if (selectedPreset == CartoonRatioPreset.AUTO) {
            CartoonRatioPreset.PORTRAIT_9_16
        } else {
            selectedPreset
        }
        val (wPx, hPx) = computeExportDimensions(effectivePreset.ratioW, effectivePreset.ratioH)
        return CartoonAspectSpec(
            label = effectivePreset.id,
            ratioW = effectivePreset.ratioW,
            ratioH = effectivePreset.ratioH,
            widthPx = wPx,
            heightPx = hPx
        )
    }

    /**
     * Computes clean MediaCodec-friendly dimensions (even / multiple-of-4 pixels)
     * preserving the requested aspect ratio accurately.
     */
    fun computeExportDimensions(ratioW: Float, ratioH: Float): Pair<Int, Int> {
        val safeW = ratioW.coerceIn(1f, 32f)
        val safeH = ratioH.coerceIn(1f, 32f)
        val ratio = safeW / safeH
        val nearSquare = ratio in 0.82f..1.22f
        val targetLongSide = if (nearSquare) 720f else 960f
        val scale = targetLongSide / max(safeW, safeH)
        val rawW = (safeW * scale).roundToInt()
        val rawH = (safeH * scale).roundToInt()
        return alignToMultipleOf4(rawW) to alignToMultipleOf4(rawH)
    }

    private fun alignToMultipleOf4(px: Int): Int {
        val clamped = px.coerceIn(256, 1088)
        return ((clamped + 2) / 4) * 4
    }

    private fun formatRatioNum(value: Float): String {
        val rounded = value.roundToInt()
        return if (abs(value - rounded) < 0.01f) rounded.toString() else "%.1f".format(java.util.Locale.US, value)
    }

    /**
     * Extracts duration in seconds (5..180) from Bengali/English prompts, falling back to UI selection.
     */
    fun resolveDurationSec(prompt: String, selectedDurationSec: Int = DEFAULT_DURATION_SEC): Int {
        val normalized = normalizeDigits(prompt).lowercase()

        val minRegex = Regex("""(\d+(?:\.\d+)?)\s*(?:মিনিট|minutes?|mins?|মি\b)""")
        minRegex.find(normalized)?.let { m ->
            val mins = m.groupValues[1].toFloatOrNull()
            if (mins != null && mins > 0f) {
                return (mins * 60f).roundToInt().coerceIn(MIN_DURATION_SEC, MAX_DURATION_SEC)
            }
        }

        val secRegex = Regex("""(\d+)\s*(?:সেকেন্ড|seconds?|secs?|সে\b)""")
        secRegex.find(normalized)?.let { m ->
            val secs = m.groupValues[1].toIntOrNull()
            if (secs != null && secs > 0) {
                return secs.coerceIn(MIN_DURATION_SEC, MAX_DURATION_SEC)
            }
        }

        return selectedDurationSec.coerceIn(MIN_DURATION_SEC, MAX_DURATION_SEC)
    }

    fun shouldGenerateVoiceAudio(prompt: String, uiToggleEnabled: Boolean, hasMicClip: Boolean, hasSfx: Boolean): Boolean {
        if (uiToggleEnabled || hasMicClip || hasSfx) return true
        val lower = normalizeDigits(prompt).lowercase()
        return listOf(
            "কথা বল", "ভয়েস", "ভয়েস", "voice", "dialogue", "সংলাপ", "কণ্ঠ", "ডাবিং",
            "সাউন্ড", "sound", "sfx", "মিম", "গল্প বল"
        ).any { lower.contains(it) }
    }

    /**
     * Routes user prompts in the Shorts chat either to 2D Cartoon generation or to text coach Q&A.
     */
    fun shouldRoutePromptToCartoon(
        prompt: String,
        isCartoonMode: Boolean,
        hasPreviousCartoon: Boolean
    ): Boolean {
        if (isCartoonMode) return true
        val lower = normalizeDigits(prompt).lowercase()
        val hasVisualSubject = listOf(
            "২ডি", "2d", "কার্টুন", "cartoon", "অ্যানিমেশন", "animation",
            "এনিমেশন", "অ্যানিমেটেড", "animated"
        ).any { lower.contains(it) }

        val hasCreateIntent = listOf(
            "বানা", "তৈরি", "বানিয়ে", "বানিয়ে", "দাও", "দিন", "করো", "করুন",
            "create", "make", "generate", "draw", "render", "animate"
        ).any { lower.contains(it) }

        val isPureAdviceQuestion = listOf(
            "কিভাবে", "কীভাবে", "কেন", "ভাইরাল", "টিপস", "আইডিয়া", "আইডিয়া",
            "হ্যাশট্যাগ", "ক্যাপশন", "টাইটেল"
        ).any { lower.contains(it) } && !lower.contains("বানা") && !lower.contains("তৈরি")

        if (hasVisualSubject && hasCreateIntent && !isPureAdviceQuestion) return true

        val hasFollowUpEditIntent = hasPreviousCartoon && listOf(
            "রেশিও", "aspect", "16:9", "9:16", "1:1", "4:5", "4:3", "21:9",
            "রঙ", "রং", "দৃশ্য", "বদলাও", "পরিবর্তন", "সেকেন্ড করো", "মিনিট করো",
            "পার্ট ২", "পার্ট 2", "part 2", "পরের সিন", "আরেকটু", "ভয়েস", "ভয়েস", "কথা বল", "সংলাপ", "সাউন্ড", "sfx", "মিম"
        ).any { lower.contains(it) } && !isPureAdviceQuestion

        return hasFollowUpEditIntent
    }

    /**
     * Distinguishes a short tweak/part-2 instruction referencing the previous cartoon from a fresh new story prompt.
     */
    fun isFollowUpRefinement(prompt: String): Boolean {
        val trimmed = prompt.trim()
        if (trimmed.length > 140) return false
        val lower = normalizeDigits(trimmed).lowercase()
        val explicitNewStory = listOf(
            "নতুন", "আরেকটা", "আরেকটি", "গল্প", "কাহিনী", "সেটিং", "চরিত্র 1", "চরিত্র 2"
        ).any { lower.contains(it) }
        if (explicitNewStory) return false
        return listOf(
            "আগের", "এটাকে", "এটা", "বদলাও", "পরিবর্তন", "চেঞ্জ", "পার্ট ২", "পার্ট 2", "part 2",
            "রেশিও", "aspect", "16:9", "9:16", "1:1", "4:5", "21:9",
            "আরেকটু", "আরও", "ধীরে", "দ্রুত", "ভয়েস যোগ", "ভয়েস যোগ", "রঙ", "রং"
        ).any { lower.contains(it) }
    }

    fun normalizeDigits(input: String): String {
        val bn = "০১২৩৪৫৬৭৮৯"
        val sb = StringBuilder(input.length)
        for (ch in input) {
            val idx = bn.indexOf(ch)
            sb.append(if (idx >= 0) ('0' + idx) else ch)
        }
        return sb.toString()
    }
}
