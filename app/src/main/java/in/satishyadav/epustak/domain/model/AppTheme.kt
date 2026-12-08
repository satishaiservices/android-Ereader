package `in`.satishyadav.epustak.domain.model

enum class EPustakThemeId(
    val storageKey: String,
    val displayName: String,
    val dayTitle: String,
    val nightTitle: String,
    val supportsNightVariant: Boolean = true
) {
    COFFEE(
        storageKey = "coffee",
        displayName = "Coffee",
        dayTitle = "Daylight Latte",
        nightTitle = "Night Espresso"
    ),
    AQUATIC_BLUE(
        storageKey = "aquatic_blue",
        displayName = "Aquatic Blue",
        dayTitle = "Daylight Mist",
        nightTitle = "Night Abyss"
    ),
    LAVENDER(
        storageKey = "lavender",
        displayName = "Lavender",
        dayTitle = "Daylight Lilac",
        nightTitle = "Night Velvet"
    ),
    EMERALD_SAGE(
        storageKey = "emerald_sage",
        displayName = "Emerald Sage",
        dayTitle = "Daylight Mint",
        nightTitle = "Night Forest"
    ),
    CRIMSON_SLATE(
        storageKey = "crimson_slate",
        displayName = "Crimson Slate",
        dayTitle = "Daylight Alabaster",
        nightTitle = "Night Obsidian"
    ),
    SEPIA_EINK(
        storageKey = "sepia_eink",
        displayName = "Sepia E-Ink",
        dayTitle = "Warm Matte Paper",
        nightTitle = "Warm Matte Paper",
        supportsNightVariant = false
    ),
    PURE_MONOCHROME(
        storageKey = "pure_monochrome",
        displayName = "Pure Black & White",
        dayTitle = "High-Contrast Paper",
        nightTitle = "OLED Black"
    );

    companion object {
        fun fromKey(key: String?): EPustakThemeId =
            entries.firstOrNull { it.storageKey == key } ?: COFFEE
    }
}

enum class ThemeMode(val storageKey: String, val label: String) {
    AUTO("auto", "Auto (06:00 / 18:00)"),
    DAY("day", "Day"),
    NIGHT("night", "Night");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.storageKey == key } ?: AUTO
    }
}

data class ReaderSettings(
    val themeId: EPustakThemeId = EPustakThemeId.COFFEE,
    val themeMode: ThemeMode = ThemeMode.AUTO,
    val fontSizeSp: Float = 18f,
    val lineHeightMultiplier: Float = 1.55f,
    val horizontalMarginDp: Float = 22f,
    val useSerifFont: Boolean = true,
    val screenPrivacyEnabled: Boolean = false,
    val keepScreenOn: Boolean = false
)
