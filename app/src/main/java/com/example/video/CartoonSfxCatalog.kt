package com.example.video

enum class SfxCategory(val labelBn: String) {
    COMEDY_MEME("মিম ও কমেডি"),
    CARTOON_ACTION("কার্টুন অ্যাকশন"),
    REACTION_DRAMA("রিঅ্যাকশন ও নাটকীয়"),
    SCI_FI_GAME("গেম ও সাই-ফাই"),
    AMBIENT_CROWD("হাততালি ও পরিবেশ")
}

enum class SfxSynthKind {
    BOING,
    BONK,
    SLAP,
    WHOOSH,
    POP,
    SLIDE_UP,
    SLIDE_DOWN,
    COIN,
    BELL,
    VINE_BOOM,
    DUN_DUN_DUN,
    DRUM_ROLL,
    RIMSHOT,
    LASER,
    EXPLOSION,
    SPARKLE,
    GIGGLE,
    SAD_HORN,
    ALARM,
    HEARTBEAT,
    CRICKET,
    APPLAUSE,
    HONK,
    SCREECH,
    TYPING_ZIP,
    CHICKEN,
    DING_DONG,
    RECORD_SCRATCH,
    BRUH_BASS,
    GULP_SWALLOW,
    CHOMP_BITE,
    SPLAT,
    TADA_FANFARE,
    SPRING_WOBBLE,
    CASH_REGISTER
}

data class SoundEffectPreset(
    val id: String,
    val nameBn: String,
    val descriptionBn: String,
    val category: SfxCategory,
    val synthKind: SfxSynthKind,
    val durationMs: Int,
    val keywords: List<String>
)

data class OnlineSoundItem(
    val id: String,
    val title: String,
    val sourceLabel: String,
    val audioUrl: String,
    val mimeType: String = "audio/ogg"
)

data class AttachedSoundCue(
    val id: String,
    val nameBn: String,
    val atSec: Float? = null,
    val pitchScale: Float = 1.0f,
    val isOnline: Boolean = false,
    val onlineAudioUrl: String? = null,
    val presetId: String? = null
)

object CartoonSfxCatalog {
    val presets: List<SoundEffectPreset> = listOf(
        SoundEffectPreset(
            id = "boing",
            nameBn = "বয়িং (Boing)",
            descriptionBn = "লাফ বা স্প্রিংয়ের মজার কার্টুন সাউন্ড",
            category = SfxCategory.CARTOON_ACTION,
            synthKind = SfxSynthKind.BOING,
            durationMs = 520,
            keywords = listOf("boing", "jump", "spring", "লাফ", "বয়িং")
        ),
        SoundEffectPreset(
            id = "bonk",
            nameBn = "বংক (Bonk)",
            descriptionBn = "মাথায় মজার ধাক্কা বা কমেডি হিট",
            category = SfxCategory.COMEDY_MEME,
            synthKind = SfxSynthKind.BONK,
            durationMs = 340,
            keywords = listOf("bonk", "hit", "knock", "বংক", "ধাক্কা", "বাড়ি")
        ),
        SoundEffectPreset(
            id = "vine_boom",
            nameBn = "ভাইন বুম (Meme Boom)",
            descriptionBn = "অবাক হওয়া বা মিম টুইস্টের ভারী বেস",
            category = SfxCategory.COMEDY_MEME,
            synthKind = SfxSynthKind.VINE_BOOM,
            durationMs = 850,
            keywords = listOf("boom", "vine", "meme", "shock", "বুম", "টুইস্ট", "মিম")
        ),
        SoundEffectPreset(
            id = "dun_dun_dun",
            nameBn = "ডান ডান ডান! (Suspense)",
            descriptionBn = "নাটকীয় চমক বা সাসপেন্স",
            category = SfxCategory.REACTION_DRAMA,
            synthKind = SfxSynthKind.DUN_DUN_DUN,
            durationMs = 1150,
            keywords = listOf("suspense", "drama", "dun", "সাসপেন্স", "ভয়", "নাটক")
        ),
        SoundEffectPreset(
            id = "sad_horn",
            nameBn = "স্যাড হর্ন (Fail Trombone)",
            descriptionBn = "মজার ভুল বা ব্যর্থতায় কমেডি হর্ন",
            category = SfxCategory.COMEDY_MEME,
            synthKind = SfxSynthKind.SAD_HORN,
            durationMs = 1350,
            keywords = listOf("sad", "fail", "trombone", "wah", "ফেইল", "দুঃখ", "হর্ন")
        ),
        SoundEffectPreset(
            id = "rimshot",
            nameBn = "বা-ডুম-টিস (Joke Rimshot)",
            descriptionBn = "জোকস বলার পর ড্রাম রিঅ্যাকশন",
            category = SfxCategory.COMEDY_MEME,
            synthKind = SfxSynthKind.RIMSHOT,
            durationMs = 780,
            keywords = listOf("joke", "comedy", "drum", "rimshot", "জোক", "হাসি")
        ),
        SoundEffectPreset(
            id = "pop",
            nameBn = "পপ (Bubble Pop)",
            descriptionBn = "টেক্সট, ইমোজি বা বাবল ভেসে ওঠার শব্দ",
            category = SfxCategory.CARTOON_ACTION,
            synthKind = SfxSynthKind.POP,
            durationMs = 180,
            keywords = listOf("pop", "bubble", "text", "পপ", "বাবল")
        ),
        SoundEffectPreset(
            id = "whoosh",
            nameBn = "হুশ (Fast Whoosh)",
            descriptionBn = "দ্রুত এন্ট্রি বা দৃশ্য বদলের ঝড়ো হাওয়া",
            category = SfxCategory.CARTOON_ACTION,
            synthKind = SfxSynthKind.WHOOSH,
            durationMs = 420,
            keywords = listOf("whoosh", "swipe", "fast", "হুশ", "দৌড়", "বাতাস")
        ),
        SoundEffectPreset(
            id = "slide_up",
            nameBn = "স্লাইড আপ (Whistle Up)",
            descriptionBn = "উপরে ওঠা বা চমকে যাওয়ার কার্টুন হুইসেল",
            category = SfxCategory.CARTOON_ACTION,
            synthKind = SfxSynthKind.SLIDE_UP,
            durationMs = 480,
            keywords = listOf("up", "whistle", "fly", "ওঠা", "হুইসেল")
        ),
        SoundEffectPreset(
            id = "slide_down",
            nameBn = "স্লাইড ডাউন (Fall Whistle)",
            descriptionBn = "নিচে পড়ে যাওয়ার মজার হুইসেল",
            category = SfxCategory.CARTOON_ACTION,
            synthKind = SfxSynthKind.SLIDE_DOWN,
            durationMs = 620,
            keywords = listOf("fall", "drop", "down", "পড়া", "নিচে")
        ),
        SoundEffectPreset(
            id = "slap",
            nameBn = "চড় / থাপ্পড় (Cartoon Slap)",
            descriptionBn = "স্ল্যাপস্টিক কার্টুন অ্যাকশন সাউন্ড",
            category = SfxCategory.COMEDY_MEME,
            synthKind = SfxSynthKind.SLAP,
            durationMs = 260,
            keywords = listOf("slap", "smack", "whack", "থাপ্পড়", "চড়")
        ),
        SoundEffectPreset(
            id = "coin",
            nameBn = "কয়েন (Coin Ting)",
            descriptionBn = "পয়েন্ট পাওয়া বা আইডিয়া আসার শব্দ",
            category = SfxCategory.SCI_FI_GAME,
            synthKind = SfxSynthKind.COIN,
            durationMs = 450,
            keywords = listOf("coin", "win", "score", "কয়েন", "পয়েন্ট")
        ),
        SoundEffectPreset(
            id = "bell",
            nameBn = "ডিং বেল (Idea Ding)",
            descriptionBn = "হঠাৎ ভালো আইডিয়া বা নোটিফিকেশন বেল",
            category = SfxCategory.REACTION_DRAMA,
            synthKind = SfxSynthKind.BELL,
            durationMs = 700,
            keywords = listOf("ding", "bell", "idea", "বেল", "ঘণ্টা")
        ),
        SoundEffectPreset(
            id = "drum_roll",
            nameBn = "ড্রাম রোল (Suspense Build)",
            descriptionBn = "অপেক্ষা বা রেজাল্ট ঘোষণার আগে ড্রাম",
            category = SfxCategory.REACTION_DRAMA,
            synthKind = SfxSynthKind.DRUM_ROLL,
            durationMs = 1400,
            keywords = listOf("drum", "roll", "wait", "ড্রাম")
        ),
        SoundEffectPreset(
            id = "laser",
            nameBn = "লেজার পিউ (Laser Pew)",
            descriptionBn = "সাই-ফাই শট বা সুপারহিরো ইফেক্ট",
            category = SfxCategory.SCI_FI_GAME,
            synthKind = SfxSynthKind.LASER,
            durationMs = 360,
            keywords = listOf("laser", "scifi", "pew", "লেজার", "রকেট")
        ),
        SoundEffectPreset(
            id = "explosion",
            nameBn = "বিস্ফোরণ (Cartoon Boom)",
            descriptionBn = "বড় বিস্ফোরণ বা ধামাকা ইফেক্ট",
            category = SfxCategory.CARTOON_ACTION,
            synthKind = SfxSynthKind.EXPLOSION,
            durationMs = 1100,
            keywords = listOf("explosion", "blast", "bang", "বিস্ফোরণ", "ধামাকা")
        ),
        SoundEffectPreset(
            id = "sparkle",
            nameBn = "জাদুর ঝলক (Magic Sparkle)",
            descriptionBn = "রূপকথা, ম্যাজিক বা চমৎকার দৃশ্য",
            category = SfxCategory.SCI_FI_GAME,
            synthKind = SfxSynthKind.SPARKLE,
            durationMs = 750,
            keywords = listOf("magic", "sparkle", "fairy", "জাদু", "তারা")
        ),
        SoundEffectPreset(
            id = "giggle",
            nameBn = "খিলখিল হাসি (Cartoon Giggle)",
            descriptionBn = "মজার কার্টুন লাফ বা চপল সুর",
            category = SfxCategory.COMEDY_MEME,
            synthKind = SfxSynthKind.GIGGLE,
            durationMs = 680,
            keywords = listOf("laugh", "giggle", "happy", "হাসি", "মজা")
        ),
        SoundEffectPreset(
            id = "alarm",
            nameBn = "সতর্ক অ্যালার্ম (Alert)",
            descriptionBn = "জরুরি অ্যালার্ট বা চমকে যাওয়ার সাইরেন",
            category = SfxCategory.REACTION_DRAMA,
            synthKind = SfxSynthKind.ALARM,
            durationMs = 900,
            keywords = listOf("alarm", "siren", "warning", "অ্যালার্ম", "সাইরেন")
        ),
        SoundEffectPreset(
            id = "heartbeat",
            nameBn = "বুক ধুকপুক (Heartbeat)",
            descriptionBn = "উত্তেজনা বা ভয়ের দৃশ্যে হার্টবিট",
            category = SfxCategory.REACTION_DRAMA,
            synthKind = SfxSynthKind.HEARTBEAT,
            durationMs = 1100,
            keywords = listOf("heart", "tension", "fear", "হার্টবিট", "ভয়")
        ),
        SoundEffectPreset(
            id = "cricket",
            nameBn = "নীরব ঝিঁঝিঁ পোকা (Awkward Cricket)",
            descriptionBn = "খালি জোক বা অদ্ভুত নীরবতার কমেডি",
            category = SfxCategory.AMBIENT_CROWD,
            synthKind = SfxSynthKind.CRICKET,
            durationMs = 1200,
            keywords = listOf("cricket", "awkward", "silence", "ঝিঁঝিঁ", "চুপ")
        ),
        SoundEffectPreset(
            id = "applause",
            nameBn = "হাততালি ও উল্লাস (Applause)",
            descriptionBn = "দারুণ পারফরম্যান্স বা জয়ের পর করতালি",
            category = SfxCategory.AMBIENT_CROWD,
            synthKind = SfxSynthKind.APPLAUSE,
            durationMs = 1500,
            keywords = listOf("applause", "clap", "cheer", "হাততালি", "করতালি")
        ),
        SoundEffectPreset(
            id = "honk",
            nameBn = "হঁক / ক্লাউন হর্ন (Honk)",
            descriptionBn = "নাক টেপা বা বোকা কাণ্ডের মজার হর্ন",
            category = SfxCategory.COMEDY_MEME,
            synthKind = SfxSynthKind.HONK,
            durationMs = 420,
            keywords = listOf("honk", "clown", "nose", "হঁক", "নাক", "হর্ন")
        ),
        SoundEffectPreset(
            id = "screech",
            nameBn = "হঠাৎ ব্রেক স্ক্রিচ (Screech)",
            descriptionBn = "দৌড়ে এসে হঠাৎ ব্রেক কষার তীক্ষ্ণ শব্দ",
            category = SfxCategory.CARTOON_ACTION,
            synthKind = SfxSynthKind.SCREECH,
            durationMs = 520,
            keywords = listOf("screech", "brake", "skid", "ব্রেক", "স্ক্রিচ")
        ),
        SoundEffectPreset(
            id = "typing_zip",
            nameBn = "দ্রুত টাইপিং (Fast Typing)",
            descriptionBn = "ফোন বা ক্যালকুলেটরে ঝড়ের গতিতে চাপা",
            category = SfxCategory.CARTOON_ACTION,
            synthKind = SfxSynthKind.TYPING_ZIP,
            durationMs = 850,
            keywords = listOf("type", "typing", "calculator", "click", "টাইপ", "ক্যালকুলেটর")
        ),
        SoundEffectPreset(
            id = "chicken",
            nameBn = "মুরগির কক-কক (Chicken)",
            descriptionBn = "কমেডি টুইস্টে মুরগির ডাক",
            category = SfxCategory.COMEDY_MEME,
            synthKind = SfxSynthKind.CHICKEN,
            durationMs = 820,
            keywords = listOf("chicken", "cluck", "hen", "মুরগি", "কক")
        ),
        SoundEffectPreset(
            id = "ding_dong",
            nameBn = "ডিং-ডং নোটিফিকেশন (Ding Dong)",
            descriptionBn = "বিকাশ পেমেন্ট বা মেসেজ সফল হওয়ার সুর",
            category = SfxCategory.SCI_FI_GAME,
            synthKind = SfxSynthKind.DING_DONG,
            durationMs = 640,
            keywords = listOf("ding", "dong", "notification", "success", "ডিং", "বিকাশ")
        ),
        SoundEffectPreset(
            id = "record_scratch",
            nameBn = "রেকর্ড স্ক্র্যাচ (Plot Twist Stop)",
            descriptionBn = "হঠাৎ কাণ্ড ঘটে গেলে বা ফ্রিজ-ফ্রেম টুইস্টে",
            category = SfxCategory.COMEDY_MEME,
            synthKind = SfxSynthKind.RECORD_SCRATCH,
            durationMs = 460,
            keywords = listOf("scratch", "twist", "freeze", "pause", "হঠাৎ", "টুইস্ট")
        ),
        SoundEffectPreset(
            id = "bruh_bass",
            nameBn = "ব্রাহ বেস ড্রপ (Bruh Meme)",
            descriptionBn = "ভ্যাবলা বা বোকা চাহনিতে মজার মিম ড্রপ",
            category = SfxCategory.COMEDY_MEME,
            synthKind = SfxSynthKind.BRUH_BASS,
            durationMs = 580,
            keywords = listOf("bruh", "meme", "dumb", "stare", "বোকা", "মিম")
        ),
        SoundEffectPreset(
            id = "gulp_swallow",
            nameBn = "ভয়ে ঢোঁক গেলা (Cartoon Gulp)",
            descriptionBn = "বিপদ দেখে বা ভয় পেয়ে ঢোঁক গেলার শব্দ",
            category = SfxCategory.CARTOON_ACTION,
            synthKind = SfxSynthKind.GULP_SWALLOW,
            durationMs = 420,
            keywords = listOf("gulp", "swallow", "nervous", "fear", "ভয়", "ঢোঁক")
        ),
        SoundEffectPreset(
            id = "chomp_bite",
            nameBn = "কড়মড় কামড় (Cartoon Chomp)",
            descriptionBn = "খাবার খাওয়া বা মজার কামড় দেওয়ার শব্দ",
            category = SfxCategory.CARTOON_ACTION,
            synthKind = SfxSynthKind.CHOMP_BITE,
            durationMs = 340,
            keywords = listOf("chomp", "bite", "eat", "কামড়", "খাওয়া")
        ),
        SoundEffectPreset(
            id = "splat",
            nameBn = "থ্যাপ/পচাৎ (Cartoon Splat)",
            descriptionBn = "কলা, কেক বা কাদায় পিছলে পড়ার স্ল্যাপস্টিক শব্দ",
            category = SfxCategory.COMEDY_MEME,
            synthKind = SfxSynthKind.SPLAT,
            durationMs = 400,
            keywords = listOf("splat", "slip", "banana", "পিছলে", "কলা", "পড়া")
        ),
        SoundEffectPreset(
            id = "tada_fanfare",
            nameBn = "টা-ডা! ফ্যানফেয়ার (Ta-Da)",
            descriptionBn = "দারুণ সারপ্রাইজ বা জয়ের মুহূর্তের ফ্যানফেয়ার",
            category = SfxCategory.REACTION_DRAMA,
            synthKind = SfxSynthKind.TADA_FANFARE,
            durationMs = 950,
            keywords = listOf("tada", "fanfare", "win", "reveal", "সারপ্রাইজ", "জয়")
        ),
        SoundEffectPreset(
            id = "spring_wobble",
            nameBn = "থরথর কাঁপা (Wobble Shiver)",
            descriptionBn = "চেয়ার কাঁপা, ভয় বা অদ্ভুত ভঙ্গির কার্টুন শব্দ",
            category = SfxCategory.CARTOON_ACTION,
            synthKind = SfxSynthKind.SPRING_WOBBLE,
            durationMs = 760,
            keywords = listOf("wobble", "shake", "shiver", "কাঁপা", "চেয়ার")
        ),
        SoundEffectPreset(
            id = "cash_register",
            nameBn = "ক্যাশ রেজিস্টার চা-চিং! (Cha-Ching)",
            descriptionBn = "টাকা পাওয়া, কেনাবেচা বা ক্যাশআউট সফল হওয়ার শব্দ",
            category = SfxCategory.COMEDY_MEME,
            synthKind = SfxSynthKind.CASH_REGISTER,
            durationMs = 780,
            keywords = listOf("cash", "money", "register", "bkash", "টাকা", "দোকান", "বিকাশ")
        )
    )

    fun findById(id: String?): SoundEffectPreset =
        presets.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) } ?: presets.first()

    fun validIdsCsv(): String = presets.joinToString(", ") { it.id }

    fun promptCatalogSummary(): String =
        presets.joinToString("\n") { "- ${it.id} (${it.durationMs}ms): ${it.descriptionBn}" }
}
