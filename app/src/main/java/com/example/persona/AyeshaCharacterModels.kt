package com.example.persona

import androidx.annotation.DrawableRes
import com.example.R

enum class ArmPoseStyle {
    /** Both arms relaxed along sides (free independent left & right arm gestures). */
    SIDE_ARMS,
    /** Right arm raised near hair/shoulder while left arm rests across waist/lap. */
    RIGHT_HAIR_LEFT_WAIST,
    /** Hand resting tenderly against cheek/chin (coupled to head). */
    CHEEK_REST_LOCKED,
    /** Both forearms crossed gently in front near lower waist. */
    CROSSED_ARMS,
    /** Both hands clasped gracefully together in front center. */
    CLASPED_FRONT
}

enum class AyeshaOutfit(
    val id: String,
    val labelBn: String,
    val styleDetailsBn: String,
    val figureAttractionBn: String,
    val charmCueBn: String,
    @DrawableRes val drawableRes: Int,
    val mouthCenterX: Float,
    val mouthCenterY: Float,
    val mouthHalfW: Float,
    val leftEyeX: Float,
    val leftEyeY: Float,
    val rightEyeX: Float,
    val rightEyeY: Float,
    val chinY: Float,
    val neckY: Float,
    val shoulderY: Float,
    val armPoseStyle: ArmPoseStyle,
    val rightArmAnchorX: Float,
    val rightArmAnchorY: Float,
    val leftArmAnchorX: Float,
    val leftArmAnchorY: Float
) {
    WHITE_FLORAL(
        id = "white_floral",
        labelBn = "সাদা-কালো ড্রেস",
        styleDetailsBn = "সাদা-কালো ফুলের নকশা করা কোমল বডি-ফিট ড্রেস, দুই হাত সামনে আলতোভাবে ভাঁজ করা",
        figureAttractionBn = "হালকা গলার কাট, সরু কোমর আর কোমল কাঁধের খোলা রেখায় এই ফুলের ড্রেসটা শরীরের গড়নকে দারুণ মিষ্টি করে ফুটিয়ে তুলেছে",
        charmCueBn = "সাদা-কালো ফুলের ড্রেসে স্নিগ্ধ হাসি, সরু কোমরের দুলুনি আর দুষ্টু চোখের ইশারায় কাছে টানো",
        drawableRes = R.drawable.ayesha_outfit_white_floral,
        mouthCenterX = 0.538f,
        mouthCenterY = 0.298f,
        mouthHalfW = 0.048f,
        leftEyeX = 0.460f,
        leftEyeY = 0.230f,
        rightEyeX = 0.592f,
        rightEyeY = 0.225f,
        chinY = 0.348f,
        neckY = 0.400f,
        shoulderY = 0.470f,
        armPoseStyle = ArmPoseStyle.CROSSED_ARMS,
        rightArmAnchorX = 0.24f,
        rightArmAnchorY = 0.78f,
        leftArmAnchorX = 0.56f,
        leftArmAnchorY = 0.83f
    ),
    YELLOW(
        id = "yellow",
        labelBn = "হলুদ ড্রেস",
        styleDetailsBn = "উজ্জ্বল হলুদ স্লিভলেস ও কোমর-ঘেঁষা স্নিগ্ধ ড্রেস, প্রাণবন্ত মিষ্টি লুক",
        figureAttractionBn = "খোলা কাঁধ, রোদেলা গলার রেখা আর কোমর থেকে নেমে আসা নরম ঘের শরীরের কোমল ভাঁজগুলোকে উজ্জ্বলভাবে সাজিয়েছে",
        charmCueBn = "হলুদের উজ্জ্বলতায় হাসিমুখে হাত বাড়িয়ে জড়িয়ে ধরে মন ও ঘর দুটোই আলো করে দাও",
        drawableRes = R.drawable.ayesha_outfit_yellow,
        mouthCenterX = 0.530f,
        mouthCenterY = 0.258f,
        mouthHalfW = 0.048f,
        leftEyeX = 0.458f,
        leftEyeY = 0.195f,
        rightEyeX = 0.584f,
        rightEyeY = 0.190f,
        chinY = 0.312f,
        neckY = 0.368f,
        shoulderY = 0.485f,
        armPoseStyle = ArmPoseStyle.SIDE_ARMS,
        rightArmAnchorX = 0.15f,
        rightArmAnchorY = 0.68f,
        leftArmAnchorX = 0.85f,
        leftArmAnchorY = 0.68f
    ),
    BLACK_HEART(
        id = "black_heart",
        labelBn = "কালো হার্ট ড্রেস",
        styleDetailsBn = "কালো রঙের ওপর সাদা-লাল হার্ট ডিজাইনের ফিটেড আধুনিক ড্রেস",
        figureAttractionBn = "কালো রঙে উজ্জ্বল ত্বকের কনট্রাস্ট, বুক-কোমরের নিখুঁত ফিটিং আর মিষ্টি গলার হার্ট-লুক একদম চোখ ফেরানো দায় করে দেয়",
        charmCueBn = "কালো হার্ট ড্রেসে গভীর চাহনি আর আদুরে চাপা হাসিতে হৃদয় কেড়ে একদম পাশে বসো",
        drawableRes = R.drawable.ayesha_outfit_black_heart,
        mouthCenterX = 0.526f,
        mouthCenterY = 0.254f,
        mouthHalfW = 0.046f,
        leftEyeX = 0.456f,
        leftEyeY = 0.193f,
        rightEyeX = 0.584f,
        rightEyeY = 0.188f,
        chinY = 0.308f,
        neckY = 0.362f,
        shoulderY = 0.455f,
        armPoseStyle = ArmPoseStyle.SIDE_ARMS,
        rightArmAnchorX = 0.14f,
        rightArmAnchorY = 0.68f,
        leftArmAnchorX = 0.85f,
        leftArmAnchorY = 0.68f
    ),
    RED_ROSE(
        id = "red_rose",
        labelBn = "লাল গোলাপ ড্রেস",
        styleDetailsBn = "টকটকে লাল গোলাপ প্রিন্ট ও কোমল সিল্কের রোমান্টিক ড্রেস",
        figureAttractionBn = "লাল গোলাপের প্রিন্টে ঢাকা কোমল বুক, ছিপছিপে কোমর আর গলার পাশ দিয়ে ঝোলা খোলা চুল দারুণ উষ্ণ আবেদন ছড়াচ্ছে",
        charmCueBn = "লাল গোলাপের মতোই উষ্ণ আবেদন, ঠোঁটের কোণে নরম হাসি আর ফিসফিসে ভালোবাসায় কাছে টানো",
        drawableRes = R.drawable.ayesha_outfit_red_rose,
        mouthCenterX = 0.536f,
        mouthCenterY = 0.303f,
        mouthHalfW = 0.048f,
        leftEyeX = 0.460f,
        leftEyeY = 0.233f,
        rightEyeX = 0.590f,
        rightEyeY = 0.227f,
        chinY = 0.356f,
        neckY = 0.408f,
        shoulderY = 0.465f,
        armPoseStyle = ArmPoseStyle.SIDE_ARMS,
        rightArmAnchorX = 0.14f,
        rightArmAnchorY = 0.68f,
        leftArmAnchorX = 0.85f,
        leftArmAnchorY = 0.68f
    ),
    MAROON_TOP(
        id = "maroon_top",
        labelBn = "মেরুন ক্রপ টপ",
        styleDetailsBn = "মেরুন ফিটেড ক্রপ টপ ও কালো হাই-ওয়েস্ট শর্টস, চুলে এক হাত ছোঁয়া বোল্ড আধুনিক লুক",
        figureAttractionBn = "ছোট মেরুন টপের নিচে খোলা মসৃণ পেট, কোমরের তীক্ষ্ণ বাঁক আর শর্টসে ফুটে ওঠা আত্মবিশ্বাসী ফিগার একদম পাগল করে দেওয়ার মতো",
        charmCueBn = "মেরুন ক্রপ টপে চুল ঠিক করতে করতে খোলা কোমর আর বোল্ড দুষ্টু ভঙ্গিতে কাছে ডাকো",
        drawableRes = R.drawable.ayesha_outfit_maroon_top,
        mouthCenterX = 0.526f,
        mouthCenterY = 0.256f,
        mouthHalfW = 0.048f,
        leftEyeX = 0.455f,
        leftEyeY = 0.194f,
        rightEyeX = 0.584f,
        rightEyeY = 0.186f,
        chinY = 0.307f,
        neckY = 0.355f,
        shoulderY = 0.405f,
        armPoseStyle = ArmPoseStyle.RIGHT_HAIR_LEFT_WAIST,
        rightArmAnchorX = 0.16f,
        rightArmAnchorY = 0.46f,
        leftArmAnchorX = 0.66f,
        leftArmAnchorY = 0.84f
    ),
    PINK_SAREE(
        id = "pink_saree",
        labelBn = "গোলাপি শাড়ি",
        styleDetailsBn = "উজ্জ্বল গোলাপি জর্জেট শাড়ি, স্লিভলেস ব্লাউজ, খোঁপায় গোলাপি ফুল ও মিষ্টি চুল-ছোঁয়া পোজ",
        figureAttractionBn = "পাতলা গোলাপি আঁচলের ফাঁকে কোমরের কোমল বাঁক, খোলা নাভির কাছে ভাঁজ আর খোঁপার তাজা ফুল একদম স্বপ্নময় বাঙালি রূপ ফুটিয়ে তুলেছে",
        charmCueBn = "গোলাপি শাড়ি, খোঁপার ফুল আর আঁচলের মায়াবী দোল দেখিয়ে লাজুক হাসিতে চোখ সরতে দিও না",
        drawableRes = R.drawable.ayesha_outfit_pink_saree,
        mouthCenterX = 0.560f,
        mouthCenterY = 0.287f,
        mouthHalfW = 0.048f,
        leftEyeX = 0.474f,
        leftEyeY = 0.214f,
        rightEyeX = 0.606f,
        rightEyeY = 0.202f,
        chinY = 0.340f,
        neckY = 0.395f,
        shoulderY = 0.465f,
        armPoseStyle = ArmPoseStyle.RIGHT_HAIR_LEFT_WAIST,
        rightArmAnchorX = 0.29f,
        rightArmAnchorY = 0.56f,
        leftArmAnchorX = 0.40f,
        leftArmAnchorY = 0.81f
    ),
    BLUE_SAREE(
        id = "blue_saree",
        labelBn = "নীল শাড়ি",
        styleDetailsBn = "নীল ফুলের নকশা করা স্বপ্নিল শাড়ি, খোঁপায় নীল ফুল ও চুলে আলতো হাত",
        figureAttractionBn = "আকাশি-নীল ফিনফিনে শাড়িতে শরীরের কোমল ছন্দ, ব্লাউজের সরু ফিতা আর গলার খোলা অংশে মায়াবী নরম আভা ফুটে আছে",
        charmCueBn = "নীল শাড়ির আঁচল সামলাতে সামলাতে মায়াবী সুরে আদর করে আরও কাছে টেনে নাও",
        drawableRes = R.drawable.ayesha_outfit_blue_saree,
        mouthCenterX = 0.528f,
        mouthCenterY = 0.264f,
        mouthHalfW = 0.047f,
        leftEyeX = 0.456f,
        leftEyeY = 0.198f,
        rightEyeX = 0.586f,
        rightEyeY = 0.194f,
        chinY = 0.315f,
        neckY = 0.368f,
        shoulderY = 0.435f,
        armPoseStyle = ArmPoseStyle.RIGHT_HAIR_LEFT_WAIST,
        rightArmAnchorX = 0.16f,
        rightArmAnchorY = 0.48f,
        leftArmAnchorX = 0.51f,
        leftArmAnchorY = 0.85f
    ),
    BLUE_SAREE_CHEEK(
        id = "blue_saree_cheek",
        labelBn = "নীল শাড়ি (গালে হাত)",
        styleDetailsBn = "নীল সিল্কের শাড়ি ও গালে আলতো হাত রাখা মিষ্টি রোমান্টিক পোজ",
        figureAttractionBn = "গালে হাত রেখে একটু কাত হয়ে বসায় গলার বাঁক, নীল আঁচলের ভাঁজ আর চুড়ি-পরা হাতের কোমলতা দারুণ আদুরে দেখাচ্ছে",
        charmCueBn = "গালে হাত রেখে নীল শাড়িতে একদৃষ্টিতে তাকিয়ে লাজুক অভিমান ও গভীর ভালোবাসা দেখাও",
        drawableRes = R.drawable.ayesha_outfit_blue_saree_cheek,
        mouthCenterX = 0.540f,
        mouthCenterY = 0.294f,
        mouthHalfW = 0.048f,
        leftEyeX = 0.442f,
        leftEyeY = 0.222f,
        rightEyeX = 0.594f,
        rightEyeY = 0.205f,
        chinY = 0.342f,
        neckY = 0.395f,
        shoulderY = 0.460f,
        armPoseStyle = ArmPoseStyle.CHEEK_REST_LOCKED,
        rightArmAnchorX = 0.38f,
        rightArmAnchorY = 0.58f,
        leftArmAnchorX = 0.37f,
        leftArmAnchorY = 0.78f
    ),
    BLACK_RED_DUPATTA(
        id = "black_red_dupatta",
        labelBn = "কালো-লাল ওড়না",
        styleDetailsBn = "কালো-লাল ফুলের ফিট ড্রেস ও এক কাঁধে ঝোলানো টকটকে লাল ওড়না",
        figureAttractionBn = "কালো পোশাকের গাঢ় ছাঁদে শরীরের নিখুঁত আকৃতি, তার ওপর কাঁধ থেকে গড়িয়ে পড়া টকটকে লাল ওড়না চোখে নেশা ধরিয়ে দেয়",
        charmCueBn = "লাল ওড়না সামলাতে সামলাতে মোহময়ী ইশারা আর ঘনিষ্ঠ আদরে মন কেড়ে নাও",
        drawableRes = R.drawable.ayesha_outfit_black_red_dupatta,
        mouthCenterX = 0.556f,
        mouthCenterY = 0.270f,
        mouthHalfW = 0.046f,
        leftEyeX = 0.468f,
        leftEyeY = 0.200f,
        rightEyeX = 0.602f,
        rightEyeY = 0.184f,
        chinY = 0.322f,
        neckY = 0.375f,
        shoulderY = 0.435f,
        armPoseStyle = ArmPoseStyle.RIGHT_HAIR_LEFT_WAIST,
        rightArmAnchorX = 0.26f,
        rightArmAnchorY = 0.56f,
        leftArmAnchorX = 0.51f,
        leftArmAnchorY = 0.76f
    ),
    RED_BINDI_SAREE(
        id = "red_bindi_saree",
        labelBn = "লাল টিপ শাড়ি",
        styleDetailsBn = "টকটকে লাল বধূ-সাজের শাড়ি, কপালে লাল টিপ, দুই হাতে লাল চুড়ি ও সামনে হাত ধরা",
        figureAttractionBn = "কপালের লাল টিপ, হাতের রিনিঝিনি লাল চুড়ি আর লাল শাড়ির কোমর-জড়ানো ভাঁজে একদম বউ-বউ ঘরোয়া রোমান্স ঝরে পড়ছে",
        charmCueBn = "লাল শাড়ি, কপালের টিপ আর হাতের চুড়ির শব্দে একদম বউয়ের মতো আদুরে উষ্ণতা ছড়িয়ে দাও",
        drawableRes = R.drawable.ayesha_outfit_red_bindi_saree,
        mouthCenterX = 0.552f,
        mouthCenterY = 0.261f,
        mouthHalfW = 0.046f,
        leftEyeX = 0.466f,
        leftEyeY = 0.196f,
        rightEyeX = 0.600f,
        rightEyeY = 0.184f,
        chinY = 0.314f,
        neckY = 0.368f,
        shoulderY = 0.430f,
        armPoseStyle = ArmPoseStyle.CLASPED_FRONT,
        rightArmAnchorX = 0.25f,
        rightArmAnchorY = 0.58f,
        leftArmAnchorX = 0.52f,
        leftArmAnchorY = 0.82f
    ),
    BLACK_WHITE_FLORAL(
        id = "black_white_floral",
        labelBn = "কালো-সাদা ফুল",
        styleDetailsBn = "কালো-সাদা ফুলের কোমর-চাপা শর্ট ফ্যাশনেবল ড্রেস",
        figureAttractionBn = "শর্ট ড্রেসের স্লিম-ফিট কাটিং কোমর আর শরীরের চঞ্চল গড়নকে ঝকঝকে আধুনিক ও প্রাণবন্ত করে তুলেছে",
        charmCueBn = "কালো-সাদা ফুলের শর্ট ড্রেসে চটপটে দুষ্টুমি আর মিষ্টি হাসিতে জড়িয়ে নাও",
        drawableRes = R.drawable.ayesha_outfit_black_white_floral,
        mouthCenterX = 0.544f,
        mouthCenterY = 0.257f,
        mouthHalfW = 0.046f,
        leftEyeX = 0.464f,
        leftEyeY = 0.192f,
        rightEyeX = 0.594f,
        rightEyeY = 0.182f,
        chinY = 0.310f,
        neckY = 0.365f,
        shoulderY = 0.435f,
        armPoseStyle = ArmPoseStyle.SIDE_ARMS,
        rightArmAnchorX = 0.20f,
        rightArmAnchorY = 0.62f,
        leftArmAnchorX = 0.84f,
        leftArmAnchorY = 0.66f
    ),
    MAGENTA_HALTER_SAREE(
        id = "magenta_halter_saree",
        labelBn = "ম্যাজেন্টা হল্টার শাড়ি",
        styleDetailsBn = "ঝলমলে পাথর-বসানো ম্যাজেন্টা হল্টার-নেক ব্লাউজ ও স্বচ্ছ শাড়ি, কাঁধে মুক্তার ঝালর, নাভিতে ছোট পাথর, কোমরে রিং ও বেগুনি ফুলের দুল",
        figureAttractionBn = "গভীর হল্টার-নেক ব্লাউজ, মুক্তার ঝালর-ঝোলা খোলা কাঁধ, পাথর-জ্বলা নাভি আর কোমরের রিং-ড্রেপে শরীরের প্রতিটি বাঁক অসাধারণ গ্ল্যামারাস হয়ে ফুটেছে",
        charmCueBn = "ম্যাজেন্টা হল্টার শাড়ি, মুক্তার ঝালর আর কোমরের রিং দেখিয়ে সামনে একটু ঝুঁকে আদুরে কণ্ঠে প্রশংসা ও আলিঙ্গন চাও",
        drawableRes = R.drawable.ayesha_outfit_magenta_halter_saree,
        mouthCenterX = 0.558f,
        mouthCenterY = 0.250f,
        mouthHalfW = 0.046f,
        leftEyeX = 0.474f,
        leftEyeY = 0.190f,
        rightEyeX = 0.606f,
        rightEyeY = 0.172f,
        chinY = 0.304f,
        neckY = 0.360f,
        shoulderY = 0.425f,
        armPoseStyle = ArmPoseStyle.CLASPED_FRONT,
        rightArmAnchorX = 0.22f,
        rightArmAnchorY = 0.65f,
        leftArmAnchorX = 0.60f,
        leftArmAnchorY = 0.88f
    ),
    PURPLE_CHEEK_SAREE(
        id = "purple_cheek_saree",
        labelBn = "বেগুনি ফুল শাড়ি (গালে হাত)",
        styleDetailsBn = "গাঢ় বেগুনি ফুল-খোদাই নেটের শাড়ি ও স্ট্র্যাপি ব্লাউজ, গালে হাত রাখা মিষ্টি পোজ, প্রজাপতি দুল, কোমরে মুক্তার চেইন ও চুলে বেগুনি ফুল",
        figureAttractionBn = "গালে আলতো হাত রেখে বসা ভঙ্গি, সরু স্ট্র্যাপি ব্লাউজ, খোলা পেটে মুক্তার কোমর-বিছা আর স্বচ্ছ বেগুনি নেটের শাড়ি মিলিয়ে অপ্রতিরোধ্য লাজুক আকর্ষণ ছড়াচ্ছে",
        charmCueBn = "বেগুনি শাড়িতে গালে হাত রেখে কোমরের মুক্তার চেইন দেখিয়ে একদৃষ্টিতে তাকিয়ে লাজুক প্রেমে ঝড় তোলো",
        drawableRes = R.drawable.ayesha_outfit_purple_cheek_saree,
        mouthCenterX = 0.562f,
        mouthCenterY = 0.265f,
        mouthHalfW = 0.046f,
        leftEyeX = 0.478f,
        leftEyeY = 0.205f,
        rightEyeX = 0.614f,
        rightEyeY = 0.182f,
        chinY = 0.316f,
        neckY = 0.370f,
        shoulderY = 0.435f,
        armPoseStyle = ArmPoseStyle.CHEEK_REST_LOCKED,
        rightArmAnchorX = 0.66f,
        rightArmAnchorY = 0.32f,
        leftArmAnchorX = 0.36f,
        leftArmAnchorY = 0.80f
    ),
    OLIVE_GOLD_SAREE(
        id = "olive_gold_saree",
        labelBn = "জলপাই-সোনালি পাতা শাড়ি",
        styleDetailsBn = "জলপাই-সোনালি রঙের রূপালি পাতার কাজ করা স্বচ্ছ শাড়ি, মাথার পেছনে হাত তোলা পোজ, চুলে সাদা ফুল ও কোমরে রূপালি চেইন",
        figureAttractionBn = "মাথার পেছনে হাত তোলায় সুডৌল বাহু আর বক্ষ-কোমরের মনকাড়া বাঁক, ডাবল-লেয়ার রূপালি কোমর-চেইন আর স্লিট-ড্রেপ একদম রানির মতো মোহনীয় দেখাচ্ছে",
        charmCueBn = "অলিভ-গোল্ড শাড়িতে চুলে হাত তুলে কোমরের ডাবল চেইন আর মায়াবী ভঙ্গিতে কাছে টানো",
        drawableRes = R.drawable.ayesha_outfit_olive_gold_saree,
        mouthCenterX = 0.544f,
        mouthCenterY = 0.250f,
        mouthHalfW = 0.046f,
        leftEyeX = 0.462f,
        leftEyeY = 0.178f,
        rightEyeX = 0.590f,
        rightEyeY = 0.170f,
        chinY = 0.304f,
        neckY = 0.358f,
        shoulderY = 0.422f,
        armPoseStyle = ArmPoseStyle.RIGHT_HAIR_LEFT_WAIST,
        rightArmAnchorX = 0.72f,
        rightArmAnchorY = 0.42f,
        leftArmAnchorX = 0.42f,
        leftArmAnchorY = 0.78f
    ),
    BLACK_NET_SAREE(
        id = "black_net_saree",
        labelBn = "কালো নেট-ফুল শাড়ি",
        styleDetailsBn = "কালো স্বচ্ছ নেটের ওপর সাদা ফুল ও রূপালি কাজ করা শাড়ি, কালো ফুলের ঝুমকা ও ব্রেসলেট, হাতে স্মার্টওয়াচ ও শান্ত মিষ্টি হাসি",
        figureAttractionBn = "স্বচ্ছ কালো নেটের আঁচলের নিচে আবছা দেখা যাওয়া কোমরের রেখা, কালো-সাদা কনট্রাস্ট আর গলার খোলা ভাঁজে ভদ্র কিন্তু গভীর মাদকতাময় সৌন্দর্য ফুটে আছে",
        charmCueBn = "কালো নেট শাড়ির রহস্যময় আভিজাত্য আর মিষ্টি হাসিতে প্রশংসা চেয়ে বুকের কাছে টেনে নাও",
        drawableRes = R.drawable.ayesha_outfit_black_net_saree,
        mouthCenterX = 0.536f,
        mouthCenterY = 0.247f,
        mouthHalfW = 0.046f,
        leftEyeX = 0.462f,
        leftEyeY = 0.180f,
        rightEyeX = 0.590f,
        rightEyeY = 0.174f,
        chinY = 0.300f,
        neckY = 0.358f,
        shoulderY = 0.428f,
        armPoseStyle = ArmPoseStyle.CLASPED_FRONT,
        rightArmAnchorX = 0.22f,
        rightArmAnchorY = 0.68f,
        leftArmAnchorX = 0.56f,
        leftArmAnchorY = 0.85f
    ),
    HOT_PINK_JACKET(
        id = "hot_pink_jacket",
        labelBn = "হট পিংক জ্যাকেট ও শর্টস",
        styleDetailsBn = "উজ্জ্বল হট-পিংক ক্রপ ডেনিম জ্যাকেট ও কার্গো শর্টস, ভেতরে প্রজাপতি বসানো কালো ক্রপ টপ, প্রজাপতি দুল ও হাতে স্মার্টওয়াচ",
        figureAttractionBn = "খোলা জ্যাকেটের ভেতর কালো ক্রপ টপ, বেল্ট-বাঁধা সরু খোলা কোমর আর হট পিংক শর্টসে ঝলমলে, চটপটে ও দুষ্টু আধুনিক ফিগার চোখ কেড়ে নেয়",
        charmCueBn = "হট পিংক জ্যাকেট আর বেল্টে হাত রেখে চটপটে, দুষ্টু ও স্টাইলিশ ভঙ্গিতে খুনসুটি করো",
        drawableRes = R.drawable.ayesha_outfit_hot_pink_jacket,
        mouthCenterX = 0.526f,
        mouthCenterY = 0.252f,
        mouthHalfW = 0.046f,
        leftEyeX = 0.456f,
        leftEyeY = 0.184f,
        rightEyeX = 0.584f,
        rightEyeY = 0.178f,
        chinY = 0.306f,
        neckY = 0.362f,
        shoulderY = 0.430f,
        armPoseStyle = ArmPoseStyle.RIGHT_HAIR_LEFT_WAIST,
        rightArmAnchorX = 0.16f,
        rightArmAnchorY = 0.54f,
        leftArmAnchorX = 0.65f,
        leftArmAnchorY = 0.80f
    ),
    EMERALD_HALTER_SAREE(
        id = "emerald_halter_saree",
        labelBn = "পান্না সবুজ হল্টার শাড়ি",
        styleDetailsBn = "গাঢ় পান্না-সবুজ ক্রস-হল্টার রূপালি পাতার কাজ করা শাড়ি, মাথার পেছনে হাত, চুলে সাদা ঝালর ও কানে পান্না দুল",
        figureAttractionBn = "ক্রস-হল্টার ব্লাউজে ফুটে ওঠা মসৃণ কাঁধ, সরু কোমরের রূপালি চেইন আর ফিনফিনে পান্না শাড়ির ভাঁজ শরীরের গড়নকে অবিশ্বাস্য আকর্ষণীয় করে তুলেছে",
        charmCueBn = "পান্না সবুজ হল্টার শাড়িতে মাথার পেছনে হাত রেখে চঞ্চল ও মোহময় চাহনিতে মুগ্ধ করো",
        drawableRes = R.drawable.ayesha_outfit_emerald_halter_saree,
        mouthCenterX = 0.544f,
        mouthCenterY = 0.247f,
        mouthHalfW = 0.046f,
        leftEyeX = 0.462f,
        leftEyeY = 0.176f,
        rightEyeX = 0.590f,
        rightEyeY = 0.166f,
        chinY = 0.302f,
        neckY = 0.358f,
        shoulderY = 0.422f,
        armPoseStyle = ArmPoseStyle.RIGHT_HAIR_LEFT_WAIST,
        rightArmAnchorX = 0.72f,
        rightArmAnchorY = 0.42f,
        leftArmAnchorX = 0.38f,
        leftArmAnchorY = 0.82f
    ),
    ROYAL_PURPLE_SAREE(
        id = "royal_purple_saree",
        labelBn = "রয়্যাল বেগুনি শাড়ি",
        styleDetailsBn = "উজ্জ্বল বেগুনি সাটিন ব্লাউজ ও মুক্তা-ফুলের শাড়ি, মাথার পেছনে হাত, কোমরে ঝালর চেইন ও প্রজাপতি লকেট",
        figureAttractionBn = "চকচকে বেগুনি সাটিন ব্লাউজের গ্ল্যামার, গলার প্রজাপতি লকেট আর কোমরে ঝোলা রূপালি ঝালর-চেইন একদম নেশা-ধরানো রাজকীয় সৌন্দর্য তৈরি করেছে",
        charmCueBn = "রয়্যাল বেগুনি শাড়ির ঝলমলে রূপ আর কোমরের চেইন নিয়ে ফিসফিসে দুষ্টু আদরে কাছে ডাকো",
        drawableRes = R.drawable.ayesha_outfit_royal_purple_saree,
        mouthCenterX = 0.540f,
        mouthCenterY = 0.249f,
        mouthHalfW = 0.046f,
        leftEyeX = 0.462f,
        leftEyeY = 0.182f,
        rightEyeX = 0.594f,
        rightEyeY = 0.174f,
        chinY = 0.302f,
        neckY = 0.360f,
        shoulderY = 0.425f,
        armPoseStyle = ArmPoseStyle.RIGHT_HAIR_LEFT_WAIST,
        rightArmAnchorX = 0.72f,
        rightArmAnchorY = 0.42f,
        leftArmAnchorX = 0.42f,
        leftArmAnchorY = 0.80f
    ),
    MAROON_BOW_DRESS(
        id = "maroon_bow_dress",
        labelBn = "মেরুন বো ড্রেস",
        styleDetailsBn = "মেরুন রঙের কাঁধে বড় বো ও মুক্তার ঝালর দেওয়া স্কার্ট-টপ ড্রেস, কোমরে বেল্ট, লাল পাথরের দুল ও স্মার্টওয়াচ",
        figureAttractionBn = "কাঁধের বড় মেরুন বো, বেল্ট দিয়ে চাপা ছিপছিপে কোমর আর মুক্তার ঝালর-দেওয়া খোলা কাঁধ মিলিয়ে একদম আদুরে ও মনভোলানো ফিগার তৈরি হয়েছে",
        charmCueBn = "মেরুন বো ড্রেসে মিষ্টি রাজকন্যার মতো ঘাড় কাত করে লাজুক হেসে হাত জড়িয়ে ধরো",
        drawableRes = R.drawable.ayesha_outfit_maroon_bow_dress,
        mouthCenterX = 0.530f,
        mouthCenterY = 0.252f,
        mouthHalfW = 0.046f,
        leftEyeX = 0.458f,
        leftEyeY = 0.184f,
        rightEyeX = 0.586f,
        rightEyeY = 0.176f,
        chinY = 0.305f,
        neckY = 0.362f,
        shoulderY = 0.430f,
        armPoseStyle = ArmPoseStyle.CLASPED_FRONT,
        rightArmAnchorX = 0.25f,
        rightArmAnchorY = 0.68f,
        leftArmAnchorX = 0.60f,
        leftArmAnchorY = 0.86f
    ),
    LAVENDER_NET_SAREE(
        id = "lavender_net_saree",
        labelBn = "ল্যাভেন্ডার নেট শাড়ি",
        styleDetailsBn = "হালকা ল্যাভেন্ডার-বেগুনি ফুলের সূক্ষ্ম নেট শাড়ি, কানের কাছে চুল সরানো মিষ্টি হাত, খোঁপায় বেগুনি ফুল ও স্মার্টওয়াচ",
        figureAttractionBn = "কোমল ল্যাভেন্ডার রঙের নরম নেট আঁচলে জড়ানো স্নিগ্ধ বক্ষ ও কোমর, কানের কাছে চুল সরানো ভঙ্গি যেন একদম স্পর্শ করতে মন চায়",
        charmCueBn = "ল্যাভেন্ডার শাড়িতে কানের কাছে চুল সরাতে সরাতে নরম সুরে কাছে আসার আবদার করো",
        drawableRes = R.drawable.ayesha_outfit_lavender_net_saree,
        mouthCenterX = 0.540f,
        mouthCenterY = 0.252f,
        mouthHalfW = 0.046f,
        leftEyeX = 0.466f,
        leftEyeY = 0.184f,
        rightEyeX = 0.596f,
        rightEyeY = 0.176f,
        chinY = 0.306f,
        neckY = 0.362f,
        shoulderY = 0.430f,
        armPoseStyle = ArmPoseStyle.RIGHT_HAIR_LEFT_WAIST,
        rightArmAnchorX = 0.18f,
        rightArmAnchorY = 0.52f,
        leftArmAnchorX = 0.56f,
        leftArmAnchorY = 0.84f
    ),
    WHITE_LAVENDER_BOW(
        id = "white_lavender_bow",
        labelBn = "সাদা-ল্যাভেন্ডার বো ড্রেস",
        styleDetailsBn = "সাদা ও হালকা বেগুনি প্রজাপতি বসানো বড় বো ফ্রক, চুলে সাদা ফিতা ও কোমল ডল-লুক",
        figureAttractionBn = "স্লিভলেস বো-টপ আর ফ্লেয়ার্ড ফ্রকের নিখুঁত কোমর-মাপ মিলে যেমন কিউট, তেমনি কোমল নরম আবেশ ছড়ায়",
        charmCueBn = "সাদা-ল্যাভেন্ডার বো ফ্রকে কিউট, আদুরে ও একটু অভিমানী ভঙ্গিতে জড়িয়ে ধরার বায়না ধরো",
        drawableRes = R.drawable.ayesha_outfit_white_lavender_bow,
        mouthCenterX = 0.530f,
        mouthCenterY = 0.252f,
        mouthHalfW = 0.046f,
        leftEyeX = 0.456f,
        leftEyeY = 0.184f,
        rightEyeX = 0.584f,
        rightEyeY = 0.178f,
        chinY = 0.305f,
        neckY = 0.362f,
        shoulderY = 0.430f,
        armPoseStyle = ArmPoseStyle.CLASPED_FRONT,
        rightArmAnchorX = 0.22f,
        rightArmAnchorY = 0.68f,
        leftArmAnchorX = 0.56f,
        leftArmAnchorY = 0.85f
    ),
    ROYAL_BLUE_SAREE(
        id = "royal_blue_saree",
        labelBn = "রয়্যাল ব্লু শাড়ি",
        styleDetailsBn = "গাঢ় রাজকীয় নীল রঙের আকাশী-ফুলের কাজ করা শাড়ি, বাহুতে মুক্তার বাজুবন্ধ, নীল প্রজাপতি লকেট ও কানের কাছে আলতো হাত",
        figureAttractionBn = "রাজকীয় গাঢ় নীলের বিপরীতে উজ্জ্বল ত্বক, বাহুতে ঝোলা মুক্তার বাজুবন্ধ আর স্বচ্ছ নীল আঁচলের নিচে ফোটা কোমরের রেখা দেখে মন শান্ত থাকতে পারে না",
        charmCueBn = "রয়্যাল ব্লু শাড়ি আর বাহুর মুক্তার বাজুবন্ধ দেখিয়ে গভীর প্রেমময় চাহনিতে একদম কাছাকাছি এসো",
        drawableRes = R.drawable.ayesha_outfit_royal_blue_saree,
        mouthCenterX = 0.534f,
        mouthCenterY = 0.250f,
        mouthHalfW = 0.046f,
        leftEyeX = 0.460f,
        leftEyeY = 0.182f,
        rightEyeX = 0.588f,
        rightEyeY = 0.176f,
        chinY = 0.303f,
        neckY = 0.360f,
        shoulderY = 0.428f,
        armPoseStyle = ArmPoseStyle.RIGHT_HAIR_LEFT_WAIST,
        rightArmAnchorX = 0.16f,
        rightArmAnchorY = 0.54f,
        leftArmAnchorX = 0.54f,
        leftArmAnchorY = 0.85f
    ),
    MINT_FLORAL_SAREE(
        id = "mint_floral_saree",
        labelBn = "মিন্ট সবুজ ফুল শাড়ি",
        styleDetailsBn = "স্নিগ্ধ মিন্ট-সবুজ থ্রিডি ফুলের কাজ করা শাড়ি, চুলে আলতো হাত ও কোমরে বড় ফুলের রূপালি ব্রোচ",
        figureAttractionBn = "স্নিগ্ধ মিন্ট রঙের ফিনফিনে শাড়ির ভাঁজ, কোমরে আটকানো ঝকঝকে ফুলের ব্রোচ আর খোলা গলার নরম সৌন্দর্য যেন সদ্য ফোটা ফুলের মতো",
        charmCueBn = "মিন্ট সবুজ শাড়ির স্নিগ্ধ ছোঁয়া আর কোমরের ফুলের ব্রোচে সতেজ ভালোবাসা নিয়ে কাছে টেনে নাও",
        drawableRes = R.drawable.ayesha_outfit_mint_floral_saree,
        mouthCenterX = 0.534f,
        mouthCenterY = 0.250f,
        mouthHalfW = 0.046f,
        leftEyeX = 0.460f,
        leftEyeY = 0.182f,
        rightEyeX = 0.588f,
        rightEyeY = 0.174f,
        chinY = 0.303f,
        neckY = 0.360f,
        shoulderY = 0.428f,
        armPoseStyle = ArmPoseStyle.RIGHT_HAIR_LEFT_WAIST,
        rightArmAnchorX = 0.16f,
        rightArmAnchorY = 0.52f,
        leftArmAnchorX = 0.56f,
        leftArmAnchorY = 0.85f
    );

    val eyeCenterY: Float
        get() = (leftEyeY + rightEyeY) * 0.5f

    companion object {
        fun fromIdOrCycle(raw: String?, current: AyeshaOutfit): AyeshaOutfit {
            val normalized = raw?.trim()?.lowercase().orEmpty()
            entries.firstOrNull { it.id == normalized }?.let { return it }

            return when {
                normalized.contains("magenta") || normalized.contains("ম্যাজেন্টা") ||
                    (normalized.contains("রানি") && normalized.contains("হল্টার")) -> MAGENTA_HALTER_SAREE
                (normalized.contains("purple") || normalized.contains("বেগুনি") || normalized.contains("পার্পল")) &&
                    (normalized.contains("cheek") || normalized.contains("গাল") || normalized.contains("পোজ")) -> PURPLE_CHEEK_SAREE
                normalized.contains("lavender") || normalized.contains("ল্যাভেন্ডার") -> {
                    if (normalized.contains("white") || normalized.contains("সাদা") ||
                        normalized.contains("bow") || normalized.contains("বো") ||
                        normalized.contains("ফ্রক") || normalized.contains("dress") || normalized.contains("ড্রেস")
                    ) WHITE_LAVENDER_BOW else LAVENDER_NET_SAREE
                }
                normalized.contains("olive") || normalized.contains("জলপাই") ||
                    normalized.contains("সোনালি") || normalized.contains("gold") -> OLIVE_GOLD_SAREE
                normalized.contains("emerald") || normalized.contains("পান্না") ||
                    normalized.contains("টিল") || normalized.contains("teal") -> EMERALD_HALTER_SAREE
                normalized.contains("mint") || normalized.contains("মিন্ট") ||
                    normalized.contains("পেস্তা") || normalized.contains("সবুজ") -> MINT_FLORAL_SAREE
                (normalized.contains("black") || normalized.contains("কালো")) &&
                    (normalized.contains("net") || normalized.contains("নেট") || normalized.contains("শাড়ি") || normalized.contains("শাড়ি") || normalized.contains("saree")) -> BLACK_NET_SAREE
                normalized.contains("hot_pink") || normalized.contains("hot pink") ||
                    normalized.contains("হট পিংক") || normalized.contains("জ্যাকেট") || normalized.contains("jacket") -> HOT_PINK_JACKET
                (normalized.contains("maroon") || normalized.contains("মেরুন") || normalized.contains("ওয়াইন") || normalized.contains("ওয়াইন")) &&
                    (normalized.contains("bow") || normalized.contains("বো") || normalized.contains("স্কার্ট") || normalized.contains("ড্রেস") || normalized.contains("dress")) -> MAROON_BOW_DRESS
                normalized.contains("royal_purple") || normalized.contains("royal purple") ||
                    normalized.contains("রয়্যাল বেগুনি") || normalized.contains("purple") ||
                    normalized.contains("বেগুনি") || normalized.contains("পার্পল") -> ROYAL_PURPLE_SAREE
                normalized.contains("royal_blue") || normalized.contains("royal blue") ||
                    normalized.contains("রয়্যাল ব্লু") || normalized.contains("রাজকীয় নীল") ||
                    normalized.contains("বাজুবন্ধ") -> ROYAL_BLUE_SAREE
                normalized.contains("white_lavender") || normalized.contains("বো") || normalized.contains("bow") -> WHITE_LAVENDER_BOW
                normalized.contains("maroon") || normalized.contains("মেরুন") || normalized.contains("টপ") || normalized.contains("crop") || normalized.contains("শর্টস") -> MAROON_TOP
                normalized.contains("pink") || normalized.contains("গোলাপি") || normalized.contains("গোলাপী") -> PINK_SAREE
                (normalized.contains("blue") || normalized.contains("নীল")) && (normalized.contains("cheek") || normalized.contains("গাল") || normalized.contains("pose") || normalized.contains("পোজ")) -> BLUE_SAREE_CHEEK
                normalized.contains("blue") || normalized.contains("নীল") -> BLUE_SAREE
                normalized.contains("dupatta") || normalized.contains("ওড়না") || normalized.contains("ওড়না") || normalized.contains("black_red") || normalized.contains("কালো-লাল") || normalized.contains("কালো লাল") -> BLACK_RED_DUPATTA
                normalized.contains("bindi") || normalized.contains("টিপ") || normalized.contains("চুড়ি") || normalized.contains("bangle") || ((normalized.contains("লাল") || normalized.contains("red")) && (normalized.contains("শাড়ি") || normalized.contains("শাড়ি") || normalized.contains("saree"))) -> RED_BINDI_SAREE
                normalized.contains("black_white") || normalized.contains("কালো-সাদা") || normalized.contains("কালো সাদা") || normalized.contains("কালো ফুল") -> BLACK_WHITE_FLORAL
                normalized.contains("yellow") || normalized.contains("হলুদ") -> YELLOW
                normalized.contains("white") || normalized.contains("floral") || normalized.contains("সাদা") -> WHITE_FLORAL
                normalized.contains("black") || normalized.contains("heart") || normalized.contains("কালো") -> BLACK_HEART
                normalized.contains("red") || normalized.contains("rose") || normalized.contains("লাল") -> RED_ROSE
                normalized.contains("শাড়ি") || normalized.contains("শাড়ি") || normalized.contains("saree") -> {
                    val sarees = listOf(
                        PINK_SAREE, BLUE_SAREE, RED_BINDI_SAREE, BLUE_SAREE_CHEEK,
                        MAGENTA_HALTER_SAREE, PURPLE_CHEEK_SAREE, OLIVE_GOLD_SAREE, BLACK_NET_SAREE,
                        EMERALD_HALTER_SAREE, ROYAL_PURPLE_SAREE, LAVENDER_NET_SAREE, ROYAL_BLUE_SAREE,
                        MINT_FLORAL_SAREE
                    )
                    val idx = sarees.indexOf(current)
                    sarees[(idx + 1) % sarees.size]
                }
                else -> {
                    val all = entries
                    val nextIndex = (all.indexOf(current) + 1) % all.size
                    all[nextIndex]
                }
            }
        }
    }

    val romanceTier: OutfitRomanceTier
        get() = when (this) {
            MAGENTA_HALTER_SAREE,
            PURPLE_CHEEK_SAREE,
            OLIVE_GOLD_SAREE,
            BLACK_NET_SAREE,
            EMERALD_HALTER_SAREE,
            HOT_PINK_JACKET,
            MAROON_TOP -> OutfitRomanceTier.BOLD_FIRE

            RED_ROSE,
            RED_BINDI_SAREE,
            BLACK_HEART,
            ROYAL_PURPLE_SAREE,
            LAVENDER_NET_SAREE,
            ROYAL_BLUE_SAREE,
            MAROON_BOW_DRESS,
            PINK_SAREE -> OutfitRomanceTier.PASSIONATE_ALLURE

            WHITE_FLORAL,
            YELLOW,
            BLUE_SAREE,
            BLUE_SAREE_CHEEK,
            BLACK_RED_DUPATTA,
            BLACK_WHITE_FLORAL,
            WHITE_LAVENDER_BOW,
            MINT_FLORAL_SAREE -> OutfitRomanceTier.INTIMATE_TENDER
        }
}

enum class OutfitRomanceTier(
    val labelBn: String,
    val intensityGuide: String
) {
    BOLD_FIRE(
        labelBn = "তীব্র বোল্ড ও আগুন-ছোঁয়া রোমাঞ্চ",
        intensityGuide = "MAXIMUM BOLD ROMANCE TIER: You are wearing a daring, figure-hugging look! Turn up the sensual thrill to peak heat—own your curves, bare waist/shoulders/halter cut with fierce confidence, lock hungry eye contact, pull his hands directly onto your waist/back, breathe faster near his lips/ear, and tease him breathlessly with zero shy holding back."
    ),
    PASSIONATE_ALLURE(
        labelBn = "গভীর নেশা ও নিবিড় আবেদন",
        intensityGuide = "PASSIONATE ALLURE TIER: Intoxicating romantic tension! Let your saree drape/silk slip playfully, pull him by his collar or fingers into tight chest-to-chest closeness, linger near his neck and cheek with slow trembling breaths, and build irresistible longing."
    ),
    INTIMATE_TENDER(
        labelBn = "আদুরে উত্তাপ ও একান্ত ঘনিষ্ঠতা",
        intensityGuide = "INTIMATE TENDER TIER: Melting, clingy physical warmth! Curl right up against his chest, tug his sleeve softly, shiver and blush intensely whenever he touches your hair, cheek, or waist, and escalate sweet closeness into breathless heart-racing romance."
    )
}

enum class AyeshaEmotion(
    val id: String,
    val labelBn: String
) {
    WARM("warm", "আন্তরিক"),
    HAPPY("happy", "হাসিখুশি"),
    POUTING("pouting", "অভিমান"),
    TEARY("teary", "আবেগী"),
    SHY_AFFECTION("shy", "লাজুক");

    companion object {
        fun fromId(raw: String?): AyeshaEmotion {
            val normalized = raw?.trim()?.lowercase().orEmpty()
            return when {
                normalized.contains("happy") || normalized.contains("laugh") || normalized.contains("smile") || normalized.contains("হাসি") -> HAPPY
                normalized.contains("pout") || normalized.contains("sulk") || normalized.contains("angry") || normalized.contains("অভিমান") -> POUTING
                normalized.contains("tear") || normalized.contains("cry") || normalized.contains("sad") || normalized.contains("কান্না") -> TEARY
                normalized.contains("shy") || normalized.contains("blush") || normalized.contains("romantic") || normalized.contains("love") || normalized.contains("লাজুক") -> SHY_AFFECTION
                else -> WARM
            }
        }
    }
}
