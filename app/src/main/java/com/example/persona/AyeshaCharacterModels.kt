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
    );

    val eyeCenterY: Float
        get() = (leftEyeY + rightEyeY) * 0.5f

    companion object {
        fun fromIdOrCycle(raw: String?, current: AyeshaOutfit): AyeshaOutfit {
            val normalized = raw?.trim()?.lowercase().orEmpty()
            return when {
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
                    val sarees = listOf(PINK_SAREE, BLUE_SAREE, RED_BINDI_SAREE, BLUE_SAREE_CHEEK)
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
