package `in`.satishyadav.epustak.presentation.theme

import androidx.compose.ui.graphics.Color
import `in`.satishyadav.epustak.domain.model.EPustakThemeId

data class EPustakPalette(
    val themeId: EPustakThemeId,
    val variantName: String,
    val isDark: Boolean,
    val isFlatMatte: Boolean,
    val background: Color,
    val surface: Color,
    val primary: Color,
    val text: Color,
    val onPrimary: Color,
    val secondaryText: Color,
    val border: Color
)

object EPustakPalettes {

    fun resolve(themeId: EPustakThemeId, isNight: Boolean): EPustakPalette = when (themeId) {
        EPustakThemeId.COFFEE -> if (!isNight) {
            EPustakPalette(
                themeId = themeId,
                variantName = "Daylight Latte",
                isDark = false,
                isFlatMatte = false,
                background = Color(0xFFFAF4EE),
                surface = Color(0xFFEFE4D8),
                primary = Color(0xFF5C341E),
                text = Color(0xFF23150D),
                onPrimary = Color(0xFFFAF4EE),
                secondaryText = Color(0xFF6B4F3E),
                border = Color(0xFFD9C6B4)
            )
        } else {
            EPustakPalette(
                themeId = themeId,
                variantName = "Night Espresso",
                isDark = true,
                isFlatMatte = false,
                background = Color(0xFF18110D),
                surface = Color(0xFF261B14),
                primary = Color(0xFFDFB48C),
                text = Color(0xFFF4ECE4),
                onPrimary = Color(0xFF18110D),
                secondaryText = Color(0xFFC2B2A3),
                border = Color(0xFF3E2C20)
            )
        }

        EPustakThemeId.AQUATIC_BLUE -> if (!isNight) {
            EPustakPalette(
                themeId = themeId,
                variantName = "Daylight Mist",
                isDark = false,
                isFlatMatte = false,
                background = Color(0xFFF2F5F8),
                surface = Color(0xFFE1E8EF),
                primary = Color(0xFF0277BD),
                text = Color(0xFF102027),
                onPrimary = Color(0xFFFFFFFF),
                secondaryText = Color(0xFF455A64),
                border = Color(0xFFC5D2DF)
            )
        } else {
            EPustakPalette(
                themeId = themeId,
                variantName = "Night Abyss",
                isDark = true,
                isFlatMatte = false,
                background = Color(0xFF0E151B),
                surface = Color(0xFF18242E),
                primary = Color(0xFF4FC3F7),
                text = Color(0xFFE8F1F5),
                onPrimary = Color(0xFF0E151B),
                secondaryText = Color(0xFFA4B8C4),
                border = Color(0xFF283A49)
            )
        }

        EPustakThemeId.LAVENDER -> if (!isNight) {
            EPustakPalette(
                themeId = themeId,
                variantName = "Daylight Lilac",
                isDark = false,
                isFlatMatte = false,
                background = Color(0xFFF6F3FA),
                surface = Color(0xFFEAE2F5),
                primary = Color(0xFF6A1B9A),
                text = Color(0xFF1E102B),
                onPrimary = Color(0xFFFFFFFF),
                secondaryText = Color(0xFF5D4870),
                border = Color(0xFFD3C3E6)
            )
        } else {
            EPustakPalette(
                themeId = themeId,
                variantName = "Night Velvet",
                isDark = true,
                isFlatMatte = false,
                background = Color(0xFF16121E),
                surface = Color(0xFF231C30),
                primary = Color(0xFFCE93D8),
                text = Color(0xFFF2ECF8),
                onPrimary = Color(0xFF16121E),
                secondaryText = Color(0xFFB7A8C9),
                border = Color(0xFF392E4D)
            )
        }

        EPustakThemeId.EMERALD_SAGE -> if (!isNight) {
            EPustakPalette(
                themeId = themeId,
                variantName = "Daylight Mint",
                isDark = false,
                isFlatMatte = false,
                background = Color(0xFFF1F6F3),
                surface = Color(0xFFE0ECE5),
                primary = Color(0xFF1B5E20),
                text = Color(0xFF0E2412),
                onPrimary = Color(0xFFFFFFFF),
                secondaryText = Color(0xFF3F6146),
                border = Color(0xFFC2D7CA)
            )
        } else {
            EPustakPalette(
                themeId = themeId,
                variantName = "Night Forest",
                isDark = true,
                isFlatMatte = false,
                background = Color(0xFF0F1713),
                surface = Color(0xFF192720),
                primary = Color(0xFF81C784),
                text = Color(0xFFE6F2EA),
                onPrimary = Color(0xFF0F1713),
                secondaryText = Color(0xFFA7BFB0),
                border = Color(0xFF2B4135)
            )
        }

        EPustakThemeId.CRIMSON_SLATE -> if (!isNight) {
            EPustakPalette(
                themeId = themeId,
                variantName = "Daylight Alabaster",
                isDark = false,
                isFlatMatte = false,
                background = Color(0xFFF7F3F3),
                surface = Color(0xFFECE2E3),
                primary = Color(0xFF9A1B2E),
                text = Color(0xFF261013),
                onPrimary = Color(0xFFFFFFFF),
                secondaryText = Color(0xFF6B4A4F),
                border = Color(0xFFD9C5C8)
            )
        } else {
            EPustakPalette(
                themeId = themeId,
                variantName = "Night Obsidian",
                isDark = true,
                isFlatMatte = false,
                background = Color(0xFF171112),
                surface = Color(0xFF261C1D),
                primary = Color(0xFFEF9A9A),
                text = Color(0xFFF5EBEB),
                onPrimary = Color(0xFF171112),
                secondaryText = Color(0xFFC2AFAF),
                border = Color(0xFF3F2E30)
            )
        }

        EPustakThemeId.SEPIA_EINK -> EPustakPalette(
            themeId = themeId,
            variantName = "Warm Matte Paper",
            isDark = false,
            isFlatMatte = true,
            background = Color(0xFFF4ECD8),
            surface = Color(0xFFE9DEC4),
            primary = Color(0xFF4A3728),
            text = Color(0xFF1F1812),
            onPrimary = Color(0xFFF4ECD8),
            secondaryText = Color(0xFF5D4B3B),
            border = Color(0xFFD5C6A5)
        )

        EPustakThemeId.PURE_MONOCHROME -> if (!isNight) {
            EPustakPalette(
                themeId = themeId,
                variantName = "High-Contrast Day",
                isDark = false,
                isFlatMatte = true,
                background = Color(0xFFFFFFFF),
                surface = Color(0xFFF2F2F2),
                primary = Color(0xFF000000),
                text = Color(0xFF000000),
                onPrimary = Color(0xFFFFFFFF),
                secondaryText = Color(0xFF444444),
                border = Color(0xFFD0D0D0)
            )
        } else {
            EPustakPalette(
                themeId = themeId,
                variantName = "Night OLED",
                isDark = true,
                isFlatMatte = true,
                background = Color(0xFF000000),
                surface = Color(0xFF121212),
                primary = Color(0xFFFFFFFF),
                text = Color(0xFFFFFFFF),
                onPrimary = Color(0xFF000000),
                secondaryText = Color(0xFFB8B8B8),
                border = Color(0xFF2C2C2C)
            )
        }
    }
}
