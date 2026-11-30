package com.example.persona

enum class AyeshaMode(
    val id: String,
    val titleBn: String,
    val subtitleBn: String,
    val isRelationshipMode: Boolean = false,
    val isCustomMode: Boolean = false,
    val isPrimaryHomeChip: Boolean = true
) {
    GIRLFRIEND(
        id = "girlfriend",
        titleBn = "গার্লফ্রেন্ড",
        subtitleBn = "আবেগী প্রেমিকা ও প্রিয় সঙ্গী (১৮+)",
        isRelationshipMode = true,
        isPrimaryHomeChip = true
    ),
    WIFE(
        id = "wife",
        titleBn = "ওয়াইফ",
        subtitleBn = "উষ্ণ ও যত্নশীল জীবনসঙ্গী (১৮+)",
        isRelationshipMode = true,
        isPrimaryHomeChip = true
    ),
    CUSTOM(
        id = "custom",
        titleBn = "কাস্টম",
        subtitleBn = "নিজের পছন্দের চরিত্র ও মেজাজ (১৮+)",
        isCustomMode = true,
        isPrimaryHomeChip = true
    );

    companion object {
        fun fromId(id: String?): AyeshaMode =
            entries.firstOrNull { it.id == id } ?: GIRLFRIEND

        val homeQuickChips: List<AyeshaMode> = listOf(
            GIRLFRIEND, WIFE, CUSTOM
        )
    }
}
