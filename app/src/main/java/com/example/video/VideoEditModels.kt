package com.example.video

enum class VideoColorFilter(val id: String, val labelBn: String) {
    NONE("none", "স্বাভাবিক"),
    WARM_CINEMA("warm", "ওয়ার্ম সিনেমা"),
    COOL_VIVID("cool", "কুল ভিভিড"),
    HIGH_CONTRAST("contrast", "হাই কনট্রাস্ট"),
    BLACK_WHITE("bw", "সাদা-কালো"),
    BRIGHT_POP("bright", "উজ্জ্বল পপ");

    companion object {
        fun fromId(id: String?): VideoColorFilter =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) } ?: NONE
    }
}

enum class VideoOverlayPosition(val id: String, val anchorY: Float) {
    TOP("top", 0.78f),
    CENTER("center", 0.0f),
    BOTTOM("bottom", -0.76f);

    companion object {
        fun fromId(id: String?): VideoOverlayPosition =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) } ?: TOP
    }
}

data class VideoTextOverlaySpec(
    val text: String,
    val startMs: Long = 0L,
    val endMs: Long = 4000L,
    val position: VideoOverlayPosition = VideoOverlayPosition.TOP,
    val bgHex: String = "#D90F172A",
    val textHex: String = "#FFFFFF"
)

data class VideoEditPlan(
    val titleBn: String,
    val summaryBn: String,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = -1L,
    val speedMultiplier: Float = 1.0f,
    val targetAspectLabel: String? = null,
    val targetAspectRatio: Float? = null,
    val colorFilter: VideoColorFilter = VideoColorFilter.NONE,
    val brightnessDelta: Float = 0.0f,
    val contrastDelta: Float = 0.0f,
    val muteOriginalAudio: Boolean = false,
    val originalAudioVolume: Float = 1.0f,
    val textOverlays: List<VideoTextOverlaySpec> = emptyList(),
    val sfxCues: List<SfxCueSpec> = emptyList()
)

data class EditedVideoArtifact(
    val id: String,
    val titleBn: String,
    val editSummaryBn: String,
    val sourceName: String,
    val outputContentUri: String,
    val outputFileName: String,
    val aspectLabel: String,
    val durationMs: Long
)

data class VideoEditProgressState(
    val isEditing: Boolean = false,
    val progressFraction: Float = 0f,
    val statusBn: String = ""
)

object VideoEditorIntentRouter {

    /**
     * Determines whether a prompt alongside an attached video requests on-device video editing
     * vs. Shorts title/tag/doctor analysis.
     */
    fun shouldRouteAttachedVideoToEdit(
        prompt: String,
        isVideoEditMode: Boolean,
        hasAttachedSfxOrMic: Boolean
    ): Boolean {
        if (isVideoEditMode) return true
        val lower = CartoonVideoSpecResolver.normalizeDigits(prompt).lowercase()

        val strongAnalysisKeywords = listOf(
            "টাইটেল", "হ্যাশট্যাগ", "ডেসক্রিপশন", "বিশ্লেষণ", "ভাইরাল স্কোর",
            "title", "hashtag", "description", "analyze", "analysis", "caption", "ডক্টর"
        )
        val strongEditKeywords = listOf(
            "এডিট", "কাটো", "কাট", "কেটে", "বাদ দে", "বাদ দাও", "ছোট কর", "trim", "cut", "crop", "ক্রপ",
            "স্পিড", "speed", "স্লো", "slow", "fast", "ফাস্ট", "রেশিও", "aspect", "9:16", "16:9", "1:1", "4:5",
            "ফিল্টার", "filter", "সাদা কালো", "সাদা-কালো", "grayscale", "brightness", "আলো",
            "টেক্সট বসা", "লিখে দাও ভিডিওতে", "উপরে লিখ", "নিচে লিখ", "ক্যাপশন বসা",
            "মিউট", "mute", "আওয়াজ বন্ধ", "আওয়াজ বন্ধ", "অডিও বন্ধ", "সাউন্ড বসা", "সাউন্ড দাও", "সাউন্ড যোগ",
            "ভয়েস বসা", "ভয়েস বসা", "ভয়েস যোগ", "ভয়েস যোগ", "মিম সাউন্ড", "sfx"
        )

        val wantsEdit = strongEditKeywords.any { lower.contains(it) }
        val wantsAnalysisOnly = strongAnalysisKeywords.any { lower.contains(it) } && !wantsEdit

        if (wantsEdit) return true
        if (hasAttachedSfxOrMic && !wantsAnalysisOnly && lower.isNotBlank()) return true
        return false
    }

    fun parseAspectRatioLabel(label: String?): Pair<String, Float>? {
        val clean = label?.trim()?.lowercase()?.takeIf { it.isNotBlank() && it != "original" } ?: return null
        return when {
            clean.contains("9:16") -> "9:16" to (9f / 16f)
            clean.contains("16:9") -> "16:9" to (16f / 9f)
            clean.contains("1:1") -> "1:1" to 1f
            clean.contains("4:5") -> "4:5" to (4f / 5f)
            clean.contains("4:3") -> "4:3" to (4f / 3f)
            clean.contains("21:9") -> "21:9" to (21f / 9f)
            else -> {
                val m = Regex("""(\d{1,2})\s*[:×x]\s*(\d{1,2})""").find(clean) ?: return null
                val w = m.groupValues[1].toFloatOrNull() ?: return null
                val h = m.groupValues[2].toFloatOrNull() ?: return null
                if (w > 0f && h > 0f) "${w.toInt()}:${h.toInt()}" to (w / h) else null
            }
        }
    }
}
