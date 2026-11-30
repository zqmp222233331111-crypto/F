package com.example.persona

import androidx.annotation.DrawableRes
import com.example.R

enum class ArmPoseStyle {
    /** Both arms relaxed along sides (free independent left & right arm gestures). */
    SIDE_ARMS,
    /** Right arm raised near hair/shoulder while left arm rests across waist/lap. */
    RIGHT_HAIR_LEFT_WAIST,
    /** Right hand resting tenderly against cheek/chin (coupled to head), left arm across lap. */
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
        styleDetailsBn = "সাদা-কালো ফুলের নকশা করা কোমল ড্রেস, দুই হাত সামনে আলতোভাবে ভাঁজ করা",
        charmCueBn = "সাদা-কালো ফুলের ড্রেসে স্নিগ্ধ হাসি আর দুষ্টু চোখের ইশারায় কাছে টানো",
        drawableRes = R.drawable.ayesha_outfit_white_floral,
        mouthCenterX = 0.532f,
        mouthCenterY = 0.302f,
        mouthHalfW = 0.051f,
        leftEyeX = 0.459f,
        leftEyeY = 0.237f,
        rightEyeX = 0.583f,
        rightEyeY = 0.231f,
        chinY = 0.354f,
        neckY = 0.405f,
        shoulderY = 0.479f,
        armPoseStyle = ArmPoseStyle.CROSSED_ARMS,
        rightArmAnchorX = 0.24f,
        rightArmAnchorY = 0.78f,
        leftArmAnchorX = 0.56f,
        leftArmAnchorY = 0.83f
    ),
    YELLOW(
        id = "yellow",
        labelBn = "হলুদ ড্রেস",
        styleDetailsBn = "উজ্জ্বল হলুদ স্নিগ্ধ ড্রেস, প্রাণবন্ত মিষ্টি লুক",
        charmCueBn = "হলুদের উজ্জ্বলতায় হাসিমুখে জড়িয়ে ধরে মন ভালো করে দাও",
        drawableRes = R.drawable.ayesha_outfit_yellow,
        mouthCenterX = 0.531f,
        mouthCenterY = 0.257f,
        mouthHalfW = 0.050f,
        leftEyeX = 0.457f,
        leftEyeY = 0.192f,
        rightEyeX = 0.580f,
        rightEyeY = 0.187f,
        chinY = 0.312f,
        neckY = 0.370f,
        shoulderY = 0.504f,
        armPoseStyle = ArmPoseStyle.SIDE_ARMS,
        rightArmAnchorX = 0.15f,
        rightArmAnchorY = 0.68f,
        leftArmAnchorX = 0.85f,
        leftArmAnchorY = 0.68f
    ),
    BLACK_HEART(
        id = "black_heart",
        labelBn = "কালো হার্ট ড্রেস",
        styleDetailsBn = "কালো রঙের ওপর মিষ্টি হার্ট ডিজাইনের আধুনিক ড্রেস",
        charmCueBn = "কালো হার্ট ড্রেসে গভীর চাহনি আর আদুরে চাপা হাসিতে হৃদয় কেড়ে নাও",
        drawableRes = R.drawable.ayesha_outfit_black_heart,
        mouthCenterX = 0.528f,
        mouthCenterY = 0.252f,
        mouthHalfW = 0.050f,
        leftEyeX = 0.456f,
        leftEyeY = 0.192f,
        rightEyeX = 0.578f,
        rightEyeY = 0.186f,
        chinY = 0.308f,
        neckY = 0.365f,
        shoulderY = 0.479f,
        armPoseStyle = ArmPoseStyle.SIDE_ARMS,
        rightArmAnchorX = 0.14f,
        rightArmAnchorY = 0.68f,
        leftArmAnchorX = 0.85f,
        leftArmAnchorY = 0.68f
    ),
    RED_ROSE(
        id = "red_rose",
        labelBn = "লাল গোলাপ ড্রেস",
        styleDetailsBn = "লাল গোলাপের প্রিন্ট ও রোমান্টিক লাল ড্রেস",
        charmCueBn = "লাল গোলাপের মতোই উষ্ণ আবেদন আর ফিসফিসে ভালোবাসায় কাছে টানো",
        drawableRes = R.drawable.ayesha_outfit_red_rose,
        mouthCenterX = 0.538f,
        mouthCenterY = 0.308f,
        mouthHalfW = 0.051f,
        leftEyeX = 0.459f,
        leftEyeY = 0.236f,
        rightEyeX = 0.581f,
        rightEyeY = 0.230f,
        chinY = 0.362f,
        neckY = 0.415f,
        shoulderY = 0.458f,
        armPoseStyle = ArmPoseStyle.SIDE_ARMS,
        rightArmAnchorX = 0.14f,
        rightArmAnchorY = 0.68f,
        leftArmAnchorX = 0.85f,
        leftArmAnchorY = 0.68f
    ),
    MAROON_TOP(
        id = "maroon_top",
        labelBn = "মেরুন ক্রপ টপ",
        styleDetailsBn = "মেরুন স্টাইলিশ ক্রপ টপ ও কালো শর্টস, চুলে এক হাত ছোঁয়া বোল্ড আধুনিক লুক",
        charmCueBn = "মেরুন ক্রপ টপে চুল ঠিক করতে করতে দুষ্টু ও বোল্ড ভঙ্গিতে কাছে ডাকো",
        drawableRes = R.drawable.ayesha_outfit_maroon_top,
        mouthCenterX = 0.545f,
        mouthCenterY = 0.254f,
        mouthHalfW = 0.058f,
        leftEyeX = 0.456f,
        leftEyeY = 0.194f,
        rightEyeX = 0.589f,
        rightEyeY = 0.185f,
        chinY = 0.307f,
        neckY = 0.345f,
        shoulderY = 0.382f,
        armPoseStyle = ArmPoseStyle.RIGHT_HAIR_LEFT_WAIST,
        rightArmAnchorX = 0.16f,
        rightArmAnchorY = 0.46f,
        leftArmAnchorX = 0.66f,
        leftArmAnchorY = 0.84f
    ),
    PINK_SAREE(
        id = "pink_saree",
        labelBn = "গোলাপি শাড়ি",
        styleDetailsBn = "উজ্জ্বল গোলাপি শাড়ি, খোঁপায় গোলাপি ফুল ও মিষ্টি চুল-ছোঁয়া পোজ",
        charmCueBn = "গোলাপি শাড়ি আর খোঁপার ফুল দেখিয়ে লাজুক হাসিতে চোখ সরতে দিও না",
        drawableRes = R.drawable.ayesha_outfit_pink_saree,
        mouthCenterX = 0.567f,
        mouthCenterY = 0.273f,
        mouthHalfW = 0.048f,
        leftEyeX = 0.470f,
        leftEyeY = 0.207f,
        rightEyeX = 0.615f,
        rightEyeY = 0.169f,
        chinY = 0.338f,
        neckY = 0.372f,
        shoulderY = 0.405f,
        armPoseStyle = ArmPoseStyle.RIGHT_HAIR_LEFT_WAIST,
        rightArmAnchorX = 0.29f,
        rightArmAnchorY = 0.56f,
        leftArmAnchorX = 0.40f,
        leftArmAnchorY = 0.81f
    ),
    BLUE_SAREE(
        id = "blue_saree",
        labelBn = "নীল শাড়ি",
        styleDetailsBn = "নীল ফুলের নকশা করা স্বপ্নিল শাড়ি, খোঁপায় নীল ফুল ও চুলে হাত",
        charmCueBn = "নীল শাড়ির আঁচল সামলাতে সামলাতে মায়াবী সুরে আদর করে কাছে ডাকো",
        drawableRes = R.drawable.ayesha_outfit_blue_saree,
        mouthCenterX = 0.547f,
        mouthCenterY = 0.256f,
        mouthHalfW = 0.056f,
        leftEyeX = 0.456f,
        leftEyeY = 0.198f,
        rightEyeX = 0.600f,
        rightEyeY = 0.196f,
        chinY = 0.310f,
        neckY = 0.355f,
        shoulderY = 0.415f,
        armPoseStyle = ArmPoseStyle.RIGHT_HAIR_LEFT_WAIST,
        rightArmAnchorX = 0.16f,
        rightArmAnchorY = 0.48f,
        leftArmAnchorX = 0.51f,
        leftArmAnchorY = 0.85f
    ),
    BLUE_SAREE_CHEEK(
        id = "blue_saree_cheek",
        labelBn = "নীল শাড়ি (গালে হাত)",
        styleDetailsBn = "নীল শাড়ি ও গালে আলতো হাত রাখা মিষ্টি রোমান্টিক পোজ",
        charmCueBn = "গালে হাত রেখে নীল শাড়িতে একদৃষ্টিতে তাকিয়ে লাজুক অভিমান ও ভালোবাসা দেখাও",
        drawableRes = R.drawable.ayesha_outfit_blue_saree_cheek,
        mouthCenterX = 0.551f,
        mouthCenterY = 0.279f,
        mouthHalfW = 0.048f,
        leftEyeX = 0.446f,
        leftEyeY = 0.225f,
        rightEyeX = 0.622f,
        rightEyeY = 0.176f,
        chinY = 0.320f,
        neckY = 0.368f,
        shoulderY = 0.412f,
        armPoseStyle = ArmPoseStyle.CHEEK_REST_LOCKED,
        rightArmAnchorX = 0.38f,
        rightArmAnchorY = 0.58f,
        leftArmAnchorX = 0.37f,
        leftArmAnchorY = 0.78f
    ),
    BLACK_RED_DUPATTA(
        id = "black_red_dupatta",
        labelBn = "কালো-লাল ওড়না",
        styleDetailsBn = "কালো-লাল ফুলের ড্রেস ও কাঁধে ঝোলানো টকটকে লাল ওড়না",
        charmCueBn = "লাল ওড়না আর কালো ড্রেসের দারুণ মিশেলে মোহময়ী ইশারায় মন কেড়ে নাও",
        drawableRes = R.drawable.ayesha_outfit_black_red_dupatta,
        mouthCenterX = 0.563f,
        mouthCenterY = 0.266f,
        mouthHalfW = 0.047f,
        leftEyeX = 0.469f,
        leftEyeY = 0.191f,
        rightEyeX = 0.607f,
        rightEyeY = 0.184f,
        chinY = 0.322f,
        neckY = 0.360f,
        shoulderY = 0.395f,
        armPoseStyle = ArmPoseStyle.RIGHT_HAIR_LEFT_WAIST,
        rightArmAnchorX = 0.26f,
        rightArmAnchorY = 0.56f,
        leftArmAnchorX = 0.51f,
        leftArmAnchorY = 0.76f
    ),
    RED_BINDI_SAREE(
        id = "red_bindi_saree",
        labelBn = "লাল টিপ শাড়ি",
        styleDetailsBn = "টকটকে লাল শাড়ি, কপালে লাল টিপ, হাতে লাল চুড়ি ও দুই হাত সামনে ধরা",
        charmCueBn = "লাল শাড়ি, কপালের টিপ আর হাতের চুড়ির রিনিঝিনিতে ঘরোয়া রোমান্টিকতা ছড়িয়ে দাও",
        drawableRes = R.drawable.ayesha_outfit_red_bindi_saree,
        mouthCenterX = 0.567f,
        mouthCenterY = 0.255f,
        mouthHalfW = 0.044f,
        leftEyeX = 0.473f,
        leftEyeY = 0.184f,
        rightEyeX = 0.618f,
        rightEyeY = 0.170f,
        chinY = 0.308f,
        neckY = 0.348f,
        shoulderY = 0.382f,
        armPoseStyle = ArmPoseStyle.CLASPED_FRONT,
        rightArmAnchorX = 0.25f,
        rightArmAnchorY = 0.58f,
        leftArmAnchorX = 0.52f,
        leftArmAnchorY = 0.82f
    ),
    BLACK_WHITE_FLORAL(
        id = "black_white_floral",
        labelBn = "কালো-সাদা ফুল",
        styleDetailsBn = "কালো-সাদা ফুলের শর্ট ফ্যাশনেবল ড্রেস",
        charmCueBn = "কালো-সাদা ফুলের ড্রেসে চটপটে দুষ্টুমি আর মিষ্টি হাসিতে জড়িয়ে নাও",
        drawableRes = R.drawable.ayesha_outfit_black_white_floral,
        mouthCenterX = 0.562f,
        mouthCenterY = 0.252f,
        mouthHalfW = 0.047f,
        leftEyeX = 0.470f,
        leftEyeY = 0.207f,
        rightEyeX = 0.616f,
        rightEyeY = 0.170f,
        chinY = 0.300f,
        neckY = 0.345f,
        shoulderY = 0.412f,
        armPoseStyle = ArmPoseStyle.SIDE_ARMS,
        rightArmAnchorX = 0.20f,
        rightArmAnchorY = 0.62f,
        leftArmAnchorX = 0.84f,
        leftArmAnchorY = 0.66f
    ),
    MAGENTA_HALTER_SAREE(
        id = "magenta_halter_saree",
        labelBn = "ম্যাজেন্টা হল্টার শাড়ি",
        styleDetailsBn = "ঝলমলে পাথর-বসানো ম্যাজেন্টা হল্টার-নেক ব্লাউজ ও শাড়ি, কাঁধে মুক্তার ঝালর, নাভিতে ছোট পাথর, কোমরে রিং ও বেগুনি ফুলের কানের দুল",
        charmCueBn = "ম্যাজেন্টা হল্টার শাড়ি আর কাঁধের মুক্তার ঝালর দেখিয়ে সামনে একটু ঝুঁকে আদুরে কণ্ঠে প্রশংসা ও আলিঙ্গন চাও",
        drawableRes = R.drawable.ayesha_outfit_magenta_halter_saree,
        mouthCenterX = 0.568f,
        mouthCenterY = 0.252f,
        mouthHalfW = 0.046f,
        leftEyeX = 0.480f,
        leftEyeY = 0.185f,
        rightEyeX = 0.618f,
        rightEyeY = 0.168f,
        chinY = 0.308f,
        neckY = 0.348f,
        shoulderY = 0.388f,
        armPoseStyle = ArmPoseStyle.CLASPED_FRONT,
        rightArmAnchorX = 0.22f,
        rightArmAnchorY = 0.65f,
        leftArmAnchorX = 0.60f,
        leftArmAnchorY = 0.88f
    ),
    PURPLE_CHEEK_SAREE(
        id = "purple_cheek_saree",
        labelBn = "বেগুনি ফুল শাড়ি (গালে হাত)",
        styleDetailsBn = "গাঢ় বেগুনি ফুল-খোদাই নেটের শাড়ি ও স্ট্র্যাপি ব্লাউজ, গালে মিষ্টি হাত রাখা পোজ, প্রজাপতি দুল, কোমরে মুক্তার চেইন ও চুলে বেগুনি ফুল",
        charmCueBn = "বেগুনি শাড়িতে গালে হাত রেখে একদৃষ্টিতে তাকিয়ে লাজুক ও রোমান্টিক ভঙ্গিতে হৃদয়ে ঝড় তোলো",
        drawableRes = R.drawable.ayesha_outfit_purple_cheek_saree,
        mouthCenterX = 0.565f,
        mouthCenterY = 0.276f,
        mouthHalfW = 0.047f,
        leftEyeX = 0.460f,
        leftEyeY = 0.220f,
        rightEyeX = 0.625f,
        rightEyeY = 0.175f,
        chinY = 0.320f,
        neckY = 0.365f,
        shoulderY = 0.410f,
        armPoseStyle = ArmPoseStyle.CHEEK_REST_LOCKED,
        rightArmAnchorX = 0.40f,
        rightArmAnchorY = 0.58f,
        leftArmAnchorX = 0.38f,
        leftArmAnchorY = 0.78f
    ),
    OLIVE_GOLD_SAREE(
        id = "olive_gold_saree",
        labelBn = "জলপাই-সোনালি পাতা শাড়ি",
        styleDetailsBn = "জলপাই-সোনালি রঙের রূপালি পাতার কাজ করা শাড়ি, মাথার পেছনে হাত তোলা পোজ, চুলে সাদা ফুল ও কোমরে রূপালি চেইন",
        charmCueBn = "অলিভ-গোল্ড শাড়িতে চুলে হাত তুলে মায়াবী ভঙ্গিতে নিজের গ্ল্যামার দেখিয়ে কাছে টানো",
        drawableRes = R.drawable.ayesha_outfit_olive_gold_saree,
        mouthCenterX = 0.565f,
        mouthCenterY = 0.258f,
        mouthHalfW = 0.046f,
        leftEyeX = 0.475f,
        leftEyeY = 0.192f,
        rightEyeX = 0.612f,
        rightEyeY = 0.174f,
        chinY = 0.312f,
        neckY = 0.352f,
        shoulderY = 0.392f,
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
        charmCueBn = "কালো নেট শাড়ির রহস্যময় আভিজাত্য আর মিষ্টি হাসিতে প্রশংসা চেয়ে বুকের কাছে টেনে নাও",
        drawableRes = R.drawable.ayesha_outfit_black_net_saree,
        mouthCenterX = 0.558f,
        mouthCenterY = 0.264f,
        mouthHalfW = 0.046f,
        leftEyeX = 0.468f,
        leftEyeY = 0.196f,
        rightEyeX = 0.606f,
        rightEyeY = 0.184f,
        chinY = 0.316f,
        neckY = 0.360f,
        shoulderY = 0.402f,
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
        charmCueBn = "হট পিংক জ্যাকেট আর বেল্টে হাত রেখে চটপটে, দুষ্টু ও স্টাইলিশ ভঙ্গিতে খুনসুটি করো",
        drawableRes = R.drawable.ayesha_outfit_hot_pink_jacket,
        mouthCenterX = 0.538f,
        mouthCenterY = 0.265f,
        mouthHalfW = 0.047f,
        leftEyeX = 0.455f,
        leftEyeY = 0.195f,
        rightEyeX = 0.585f,
        rightEyeY = 0.190f,
        chinY = 0.318f,
        neckY = 0.360f,
        shoulderY = 0.405f,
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
        charmCueBn = "পান্না সবুজ হল্টার শাড়িতে মাথার পেছনে হাত রেখে চঞ্চল ও আকর্ষণীয় চাহনিতে মুগ্ধ করো",
        drawableRes = R.drawable.ayesha_outfit_emerald_halter_saree,
        mouthCenterX = 0.558f,
        mouthCenterY = 0.256f,
        mouthHalfW = 0.046f,
        leftEyeX = 0.470f,
        leftEyeY = 0.188f,
        rightEyeX = 0.606f,
        rightEyeY = 0.174f,
        chinY = 0.308f,
        neckY = 0.352f,
        shoulderY = 0.395f,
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
        charmCueBn = "রয়্যাল বেগুনি শাড়ির ঝলমলে রূপ আর কোমরের চেইন নিয়ে ফিসফিসে দুষ্টু আদরে কাছে ডাকো",
        drawableRes = R.drawable.ayesha_outfit_royal_purple_saree,
        mouthCenterX = 0.562f,
        mouthCenterY = 0.262f,
        mouthHalfW = 0.046f,
        leftEyeX = 0.472f,
        leftEyeY = 0.192f,
        rightEyeX = 0.608f,
        rightEyeY = 0.178f,
        chinY = 0.314f,
        neckY = 0.356f,
        shoulderY = 0.400f,
        armPoseStyle = ArmPoseStyle.RIGHT_HAIR_LEFT_WAIST,
        rightArmAnchorX = 0.72f,
        rightArmAnchorY = 0.42f,
        leftArmAnchorX = 0.42f,
        leftArmAnchorY = 0.80f
    ),
    MAROON_BOW_DRESS(
        id = "maroon_bow_dress",
        labelBn = "মেরুন বো ড্রেস",
        styleDetailsBn = "মেরুন রঙের কাঁধে বড় বো (bow) ও মুক্তার ঝালর দেওয়া স্কার্ট-টপ ড্রেস, কোমরে বেল্ট, লাল পাথরের দুল ও স্মার্টওয়াচ",
        charmCueBn = "মেরুন বো ড্রেসে মিষ্টি রাজকন্যার মতো ঘাড় কাত করে লাজুক হেসে হাত ধরো",
        drawableRes = R.drawable.ayesha_outfit_maroon_bow_dress,
        mouthCenterX = 0.545f,
        mouthCenterY = 0.266f,
        mouthHalfW = 0.046f,
        leftEyeX = 0.458f,
        leftEyeY = 0.198f,
        rightEyeX = 0.592f,
        rightEyeY = 0.188f,
        chinY = 0.318f,
        neckY = 0.360f,
        shoulderY = 0.405f,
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
        charmCueBn = "ল্যাভেন্ডার শাড়িতে কানের কাছে চুল সরাতে সরাতে নরম সুরে কাছে আসার আবদার করো",
        drawableRes = R.drawable.ayesha_outfit_lavender_net_saree,
        mouthCenterX = 0.556f,
        mouthCenterY = 0.264f,
        mouthHalfW = 0.046f,
        leftEyeX = 0.468f,
        leftEyeY = 0.196f,
        rightEyeX = 0.604f,
        rightEyeY = 0.184f,
        chinY = 0.315f,
        neckY = 0.358f,
        shoulderY = 0.400f,
        armPoseStyle = ArmPoseStyle.RIGHT_HAIR_LEFT_WAIST,
        rightArmAnchorX = 0.18f,
        rightArmAnchorY = 0.52f,
        leftArmAnchorX = 0.56f,
        leftArmAnchorY = 0.84f
    ),
    WHITE_LAVENDER_BOW(
        id = "white_lavender_bow",
        labelBn = "সাদা-ল্যাভেন্ডার বো ড্রেস",
        styleDetailsBn = "সাদা ও হালকা বেগুনি প্রজাপতি বসানো বড় বো (bow) ফ্রক, চুলে সাদা ফিতা ও কোমল ডল-লুক",
        charmCueBn = "সাদা-ল্যাভেন্ডার বো ফ্রকে কিউট, আদুরে ও একটু অভিমানী ভঙ্গিতে জড়িয়ে ধরার বায়না ধরো",
        drawableRes = R.drawable.ayesha_outfit_white_lavender_bow,
        mouthCenterX = 0.542f,
        mouthCenterY = 0.265f,
        mouthHalfW = 0.046f,
        leftEyeX = 0.458f,
        leftEyeY = 0.196f,
        rightEyeX = 0.590f,
        rightEyeY = 0.188f,
        chinY = 0.316f,
        neckY = 0.358f,
        shoulderY = 0.402f,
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
        charmCueBn = "রয়্যাল ব্লু শাড়ি আর বাহুর মুক্তার বাজুবন্ধ দেখিয়ে গভীর প্রেমময় চাহনিতে একদম কাছাকাছি এসো",
        drawableRes = R.drawable.ayesha_outfit_royal_blue_saree,
        mouthCenterX = 0.556f,
        mouthCenterY = 0.264f,
        mouthHalfW = 0.046f,
        leftEyeX = 0.468f,
        leftEyeY = 0.196f,
        rightEyeX = 0.605f,
        rightEyeY = 0.184f,
        chinY = 0.316f,
        neckY = 0.358f,
        shoulderY = 0.400f,
        armPoseStyle = ArmPoseStyle.RIGHT_HAIR_LEFT_WAIST,
        rightArmAnchorX = 0.16f,
        rightArmAnchorY = 0.54f,
        leftArmAnchorX = 0.54f,
        leftArmAnchorY = 0.85f
    ),
    MINT_FLORAL_SAREE(
        id = "mint_floral_saree",
        labelBn = "মিন্ট সবুজ ফুল শাড়ি",
        styleDetailsBn = "স্নিগ্ধ মিন্ট-সবুজ ৩ডি ফুলের কাজ করা শাড়ি, চুলে আলতো হাত ও কোমরে বড় ফুলের রূপালি ব্রোচ",
        charmCueBn = "মিন্ট সবুজ শাড়ির স্নিগ্ধ ছোঁয়া আর কোমরের ফুলের ব্রোচে সতেজ ভালোবাসা নিয়ে কাছে টেনে নাও",
        drawableRes = R.drawable.ayesha_outfit_mint_floral_saree,
        mouthCenterX = 0.556f,
        mouthCenterY = 0.260f,
        mouthHalfW = 0.046f,
        leftEyeX = 0.468f,
        leftEyeY = 0.192f,
        rightEyeX = 0.604f,
        rightEyeY = 0.180f,
        chinY = 0.312f,
        neckY = 0.355f,
        shoulderY = 0.398f,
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
                // Specific new & existing saree/dress matches (most specific first)
                normalized.contains("magenta") || normalized.contains("ম্যাজেন্টা") ||
                    normalized.contains("রানি") && normalized.contains("হল্টার") -> MAGENTA_HALTER_SAREE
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
