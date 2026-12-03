package com.example.busgame

import androidx.compose.ui.graphics.Color

enum class BangladeshiRoute(
    val id: String,
    val titleBn: String,
    val bannerBn: String,
    val landmarksBn: List<String>,
    val bridgeNameBn: String,
    val fareTaka: Int
) {
    DHAKA_KISHOREGANJ(
        id = "dhaka_kishoreganj",
        titleBn = "ঢাকা ➔ কিশোরগঞ্জ",
        bannerBn = "সায়েদাবাদ • মহাখালী ➔ ভৈরব সেতু ➔ কিশোরগঞ্জ",
        landmarksBn = listOf(
            "সায়েদাবাদ টার্মিনাল (ঢাকা)",
            "মহাখালী ও কুড়িল ফ্লাইওভার",
            "নরসিংদী হাইওয়ে বাজার",
            "ভৈরব মেঘনা সেতু ও টোল প্লাজা",
            "হাইওয়ে তাজ হোটেল ও চা স্টল",
            "কিশোরগঞ্জ কেন্দ্রীয় বাস স্ট্যান্ড"
        ),
        bridgeNameBn = "ভৈরব সেতু",
        fareTaka = 320
    ),
    DHAKA_BARISHAL(
        id = "dhaka_barishal",
        titleBn = "ঢাকা ➔ বরিশাল",
        bannerBn = "গাবতলী • সায়েদাবাদ ➔ পদ্মা সেতু ➔ বরিশাল",
        landmarksBn = listOf(
            "গাবতলী ও সায়েদাবাদ হাব (ঢাকা)",
            "মাওয়া এক্সপ্রেসওয়ে টোল প্লাজা",
            "পদ্মা সেতু (মূল স্প্যান)",
            "হাইওয়ে পদ্মা ভিউ হোটেল",
            "ভাঙ্গা ইন্টারচেঞ্জ ও ফরিদপুর রোড",
            "বরিশাল নথুল্লাবাদ টার্মিনাল"
        ),
        bridgeNameBn = "পদ্মা সেতু",
        fareTaka = 550
    ),
    RURAL_HIGHWAY(
        id = "rural_highway",
        titleBn = "গ্রামীণ ও মফস্বল রুট",
        bannerBn = "সবুজ ধানক্ষেত • তালগাছ • হাটবাজার • নদী ও সেতু",
        landmarksBn = listOf(
            "গ্রামীণ বাসস্টপ ও চা স্টল",
            "সবুজ ধানক্ষেত ও তালগাছ সারি",
            "মফস্বল হাট ও মিষ্টি বাজার",
            "হাইওয়ে বাংলা হোটেল",
            "শীতলক্ষ্যা সেতু"
        ),
        bridgeNameBn = "শীতলক্ষ্যা সেতু",
        fareTaka = 180
    )
}

enum class BusLivery(
    val id: String,
    val nameBn: String,
    val bodyRed: Float,
    val bodyGreen: Float,
    val bodyBlue: Float,
    val stripeRed: Float,
    val stripeGreen: Float,
    val stripeBlue: Float,
    val previewColor: Color
) {
    GREEN_BANGLA(
        id = "green_bangla",
        nameBn = "সবুজ বাংলা এক্সপ্রেস",
        bodyRed = 0.08f, bodyGreen = 0.46f, bodyBlue = 0.25f,
        stripeRed = 0.92f, stripeGreen = 0.18f, stripeBlue = 0.22f,
        previewColor = Color(0xFF147540)
    ),
    PADMA_SUPER(
        id = "padma_super",
        nameBn = "পদ্মা সেতু সুপার",
        bodyRed = 0.10f, bodyGreen = 0.34f, bodyBlue = 0.72f,
        stripeRed = 0.96f, stripeGreen = 0.76f, stripeBlue = 0.16f,
        previewColor = Color(0xFF1A57B8)
    ),
    SONAR_BANGLA_AC(
        id = "sonar_bangla",
        nameBn = "সোনার বাংলা এসি",
        bodyRed = 0.78f, bodyGreen = 0.16f, bodyBlue = 0.24f,
        stripeRed = 0.98f, stripeGreen = 0.88f, stripeBlue = 0.42f,
        previewColor = Color(0xFFC7293D)
    ),
    HAOR_CLASSIC(
        id = "haor_classic",
        nameBn = "হাওর ক্লাসিক কোচ",
        bodyRed = 0.91f, bodyGreen = 0.92f, bodyBlue = 0.95f,
        stripeRed = 0.12f, stripeGreen = 0.52f, stripeBlue = 0.44f,
        previewColor = Color(0xFFE8EBF2)
    )
}

enum class CameraMode(val id: String, val labelBn: String) {
    THIRD_PERSON("third_person", "বাইরের ভিউ"),
    COCKPIT("cockpit", "ককপিট"),
    INTERIOR_AISLE("interior", "ভেতরের ভিউ"),
    WALKING("walking", "হাঁটার ভিউ")
}

enum class PlayerRole(val labelBn: String) {
    DRIVER("চালক"),
    HELPER("হেল্পার")
}

enum class WeatherCycle(val id: String, val labelBn: String) {
    DAY("day", "রোদ্রোজ্জ্বল দিন"),
    EVENING("evening", "গোধূলি বিকেল"),
    NIGHT("night", "রাতের হাইওয়ে"),
    RAIN("rain", "বৃষ্টি ও ওয়াইপার"),
    FOG("fog", "ভোরের কুয়াশা")
}

enum class ScreenOrientationPref(val labelBn: String) {
    AUTO("অটো ঘোরানো"),
    PORTRAIT("সোজা লম্বা"),
    LANDSCAPE("আড়াআড়ি")
}

enum class HotelFoodItem(
    val id: String,
    val nameBn: String,
    val priceTaka: Int,
    val staminaRestore: Int,
    val commentBn: String
) {
    MILK_TEA("tea", "গরম দুধ চা ও বিস্কুট", 20, 18, "আহ! এক কাপ কড়া দুধ চায়ে সব ক্লান্তি উড়ে গেল!"),
    PARATHA_BHAJI("paratha", "ভাজি ও গরম পরোটা", 55, 32, "তাজা পরোটা আর আলু-ভাজি, একদম হাইওয়ে স্পেশাল!"),
    CHICKEN_BIRYANI("biryani", "মুরগির কাচ্চি বিরিয়ানি", 190, 58, "দারুণ ঝরঝরে বিরিয়ানি! এখন সারারাত বাস চালানো যাবে!"),
    RICE_FISH("rice_fish", "ভাত ও পদ্মার ইলিশ ভাজা", 240, 70, "গরম ভাত আর ইলিশ ভাজা—এর স্বাদ ভোলা যায় না!")
}

data class BusPassenger(
    val id: String,
    val seatLabel: String,
    val nameBn: String,
    val personaTagBn: String,
    val isModernFemale: Boolean,
    val destinationBn: String,
    val fareTaka: Int,
    val farePaid: Boolean = false,
    val servedSnack: Boolean = false,
    val moodLineBn: String
)

data class HighwayNpc(
    val id: String,
    val nameBn: String,
    val roleBn: String,
    val isModernFemale: Boolean,
    val greetingBn: String,
    val quickRepliesBn: List<String>,
    val cannedFunnyResponsesBn: List<String>
)

data class DialogueEntry(
    val speakerBn: String,
    val textBn: String,
    val isPlayer: Boolean
)

data class BusGameUiState(
    val activeRoute: BangladeshiRoute = BangladeshiRoute.DHAKA_KISHOREGANJ,
    val busLivery: BusLivery = BusLivery.GREEN_BANGLA,
    val weather: WeatherCycle = WeatherCycle.DAY,
    val cameraMode: CameraMode = CameraMode.THIRD_PERSON,
    val role: PlayerRole = PlayerRole.DRIVER,
    val orientationPref: ScreenOrientationPref = ScreenOrientationPref.AUTO,
    val swapControlsLeftRight: Boolean = false,
    val speedKmh: Float = 0f,
    val distanceKm: Float = 0f,
    val stamina: Int = 92,
    val cashTaka: Int = 1450,
    val steeringAngle: Float = 0f,
    val headlightsOn: Boolean = false,
    val wipersOn: Boolean = false,
    val leftIndicatorOn: Boolean = false,
    val rightIndicatorOn: Boolean = false,
    val hornActive: Boolean = false,
    val isWalking: Boolean = false,
    val walkerX: Float = 0f,
    val walkerZ: Float = 0f,
    val currentLandmarkBn: String = BangladeshiRoute.DHAKA_KISHOREGANJ.landmarksBn.first(),
    val nearHotel: Boolean = true,
    val nearStopNpc: Boolean = true,
    val showHotelDialog: Boolean = false,
    val showInteriorPanel: Boolean = false,
    val showCustomizerDialog: Boolean = false,
    val activeDialogueNpc: HighwayNpc? = null,
    val dialogueHistory: List<DialogueEntry> = emptyList(),
    val isListeningVoice: Boolean = false,
    val isGeneratingNpcReply: Boolean = false,
    val isRecording: Boolean = false,
    val recordingSeconds: Long = 0L,
    val hideHudWhileRecording: Boolean = true,
    val statusToastBn: String? = null,
    val passengers: List<BusPassenger> = defaultPassengers()
)

fun defaultPassengers(): List<BusPassenger> = listOf(
    BusPassenger(
        id = "p1", seatLabel = "A1", nameBn = "তানিশা",
        personaTagBn = "আধুনিক কর্পোরেট যাত্রী", isModernFemale = true,
        destinationBn = "ভৈরব", fareTaka = 280,
        moodLineBn = "ড্রাইভার সাহেব, এসিটা একটু ঠিক রাখবেন প্লিজ—কানের হেডফোনেও আপনার বাসের হর্নের আওয়াজ আসছে!"
    ),
    BusPassenger(
        id = "p2", seatLabel = "A2", nameBn = "রিফাত ভাই",
        personaTagBn = "রসিক যাত্রী", isModernFemale = false,
        destinationBn = "কিশোরগঞ্জ", fareTaka = 320,
        moodLineBn = "ওস্তাদ, ব্রেকটা একটু আস্তে কইরেন—চায়ের কাপ হাতে নিলে কিন্তু ঝাঁকুনিতে শার্ট ভিজব!"
    ),
    BusPassenger(
        id = "p3", seatLabel = "B1", nameBn = "রিয়া",
        personaTagBn = "বিশ্ববিদ্যালয় ছাত্রী", isModernFemale = true,
        destinationBn = "বরিশাল", fareTaka = 550,
        moodLineBn = "ওয়াও! জানালা দিয়ে বাংলাদেশের সবুজ মাঠ দেখতে দারুণ লাগছে, নেক্সট হোটেল ব্রেক কখন দেবেন?"
    ),
    BusPassenger(
        id = "p4", seatLabel = "B2", nameBn = "করিম চাচা",
        personaTagBn = "বয়স্ক মজার যাত্রী", isModernFemale = false,
        destinationBn = "মাওয়া", fareTaka = 250,
        moodLineBn = "বাবা, পদ্মা সেতুর উপর উঠলে একটু ধীরে চালাইও, আমি সেলফি তুলব!"
    ),
    BusPassenger(
        id = "p5", seatLabel = "C1", nameBn = "মেহজাবিন",
        personaTagBn = "ফ্যাশন ব্লগার", isModernFemale = true,
        destinationBn = "কিশোরগঞ্জ", fareTaka = 320,
        moodLineBn = "হেল্পার ভাইয়া, আমার টিকিটটা একটু সুন্দর করে কেটে দিন তো—আজ ভ্লগ বানাচ্ছি!"
    )
)

object BusNpcCatalog {
    val helperSuman = HighwayNpc(
        id = "npc_helper",
        nameBn = "হেল্পার সুমন",
        roleBn = "বাসের হেল্পার ও কো-ড্রাইভার",
        isModernFemale = false,
        greetingBn = "ওস্তাদ! ডাইনে প্লাস্টিক, বামে ক্লিয়ার—আপনি চাইলে আমি স্টিয়ারিং ধরতে পারি, আপনি ভেতরে ভাড়া কাটেন!",
        quickRepliesBn = listOf(
            "সুমন, বাসটা সাবধানে চালাও, আমি ভেতরে যাচ্ছি",
            "সামনে যাত্রী ডাকো, সায়েদাবাদ-কিশোরগঞ্জ!",
            "হাইওয়ে হোটেলে চায়ের বিরতি দাও"
        ),
        cannedFunnyResponsesBn = listOf(
            "জি ওস্তাদ! একদম মখমলের মতো চালাচ্ছি, আপনি আরামসে যাত্রীদের সাথে আড্ডা আর ভাড়া সামলান!",
            "এই যে বাম ক্লিয়ার ওস্তাদ! ভৈরব সেতুর বাতাস কিন্তু দারুণ লাগছে!",
            "ডাইনে চাইপেন না ওস্তাদ, সামনে চায়ের দোকানের মুরগি রাস্তা পার হচ্ছে!"
        )
    )

    val hotelMaster = HighwayNpc(
        id = "npc_hotel",
        nameBn = "করিম ভাই (হাইওয়ে হোটেল)",
        roleBn = "হাইওয়ে হোটেল ও চা স্টল ম্যানেজার",
        isModernFemale = false,
        greetingBn = "আসসালামু আলাইকুম ওস্তাদ! গরম পরোটা, ভাজি, কড়া দুধ চা আর পদ্মার ইলিশ সব রেডি—কী খাবেন?",
        quickRepliesBn = listOf(
            "এক কাপ কড়া দুধ চা দাও তো ভাই",
            "বিরিয়ানি আর ঠান্ডা পানি দাও",
            "বাসের যাত্রীদের জন্য নাস্তা প্যাক করো"
        ),
        cannedFunnyResponsesBn = listOf(
            "এই নিন ওস্তাদ, ধোঁয়া ওঠা দুধ চা! বাসের চালকদের জন্য চিনি-পাতা একটু বেশি দিয়েছি!",
            "হাইওয়ের সেরা কাচ্চি বিরিয়ানি রেডি, পেট ভরে খেয়ে তারপর স্টিয়ারিংয়ে উঠুন!",
            "আরে ওস্তাদ, আপনার বাস থামলেই তো আমাদের হোটেল জমে ওঠে!"
        )
    )

    val tanishaStop = HighwayNpc(
        id = "npc_tanisha",
        nameBn = "তানিশা",
        roleBn = "আধুনিক যাত্রী (হাইওয়ে স্টপ)",
        isModernFemale = true,
        greetingBn = "হ্যালো! আপনার বাসটার লুক আর বাংলা ব্যানার তো দারুণ! ভৈরব-ঢাকা রুটে কি এখন সিট খালি আছে?",
        quickRepliesBn = listOf(
            "অবশ্যই ম্যাডাম, একদম জানালার পাশের সিট আছে!",
            "চায়ের ব্রেক চলছে, কিছু খাবেন?",
            "আমার সাথে কথা বলে কেমন লাগছে?"
        ),
        cannedFunnyResponsesBn = listOf(
            "থ্যাঙ্ক ইউ! আপনার কথা বলার স্টাইল আর ড্রাইভিং দুটোই খুব স্মার্ট লাগল!",
            "এক কাপ গরম চা হলে দারুণ হতো, তবে আপনার বাসের হাইড্রোলিক হর্নটা আমার ফেভারিট!",
            "অবশ্যই! পরের ট্রিপেও আমি আপনার এই কোচেই সিট বুক করব!"
        )
    )
}
