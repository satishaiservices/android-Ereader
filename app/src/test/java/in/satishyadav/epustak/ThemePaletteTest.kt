package `in`.satishyadav.epustak

import androidx.compose.ui.graphics.Color
import `in`.satishyadav.epustak.domain.model.EPustakThemeId
import `in`.satishyadav.epustak.presentation.theme.EPustakPalettes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemePaletteTest {

    @Test
    fun `all 7 themes resolve exact day and night colors`() {
        assertEquals(7, EPustakThemeId.entries.size)

        // 1. Coffee
        EPustakPalettes.resolve(EPustakThemeId.COFFEE, isNight = false).let {
            assertEquals(Color(0xFFFAF4EE), it.background)
            assertEquals(Color(0xFFEFE4D8), it.surface)
            assertEquals(Color(0xFF5C341E), it.primary)
            assertEquals(Color(0xFF23150D), it.text)
        }
        EPustakPalettes.resolve(EPustakThemeId.COFFEE, isNight = true).let {
            assertEquals(Color(0xFF18110D), it.background)
            assertEquals(Color(0xFF261B14), it.surface)
            assertEquals(Color(0xFFDFB48C), it.primary)
            assertEquals(Color(0xFFF4ECE4), it.text)
        }

        // 2. Aquatic Blue
        EPustakPalettes.resolve(EPustakThemeId.AQUATIC_BLUE, isNight = false).let {
            assertEquals(Color(0xFFF2F5F8), it.background)
            assertEquals(Color(0xFFE1E8EF), it.surface)
            assertEquals(Color(0xFF0277BD), it.primary)
            assertEquals(Color(0xFF102027), it.text)
        }
        EPustakPalettes.resolve(EPustakThemeId.AQUATIC_BLUE, isNight = true).let {
            assertEquals(Color(0xFF0E151B), it.background)
            assertEquals(Color(0xFF18242E), it.surface)
            assertEquals(Color(0xFF4FC3F7), it.primary)
            assertEquals(Color(0xFFE8F1F5), it.text)
        }

        // 3. Lavender
        EPustakPalettes.resolve(EPustakThemeId.LAVENDER, isNight = false).let {
            assertEquals(Color(0xFFF6F3FA), it.background)
            assertEquals(Color(0xFFEAE2F5), it.surface)
            assertEquals(Color(0xFF6A1B9A), it.primary)
            assertEquals(Color(0xFF1E102B), it.text)
        }
        EPustakPalettes.resolve(EPustakThemeId.LAVENDER, isNight = true).let {
            assertEquals(Color(0xFF16121E), it.background)
            assertEquals(Color(0xFF231C30), it.surface)
            assertEquals(Color(0xFFCE93D8), it.primary)
            assertEquals(Color(0xFFF2ECF8), it.text)
        }

        // 4. Emerald Sage
        EPustakPalettes.resolve(EPustakThemeId.EMERALD_SAGE, isNight = false).let {
            assertEquals(Color(0xFFF1F6F3), it.background)
            assertEquals(Color(0xFFE0ECE5), it.surface)
            assertEquals(Color(0xFF1B5E20), it.primary)
            assertEquals(Color(0xFF0E2412), it.text)
        }
        EPustakPalettes.resolve(EPustakThemeId.EMERALD_SAGE, isNight = true).let {
            assertEquals(Color(0xFF0F1713), it.background)
            assertEquals(Color(0xFF192720), it.surface)
            assertEquals(Color(0xFF81C784), it.primary)
            assertEquals(Color(0xFFE6F2EA), it.text)
        }

        // 5. Crimson Slate
        EPustakPalettes.resolve(EPustakThemeId.CRIMSON_SLATE, isNight = false).let {
            assertEquals(Color(0xFFF7F3F3), it.background)
            assertEquals(Color(0xFFECE2E3), it.surface)
            assertEquals(Color(0xFF9A1B2E), it.primary)
            assertEquals(Color(0xFF261013), it.text)
        }
        EPustakPalettes.resolve(EPustakThemeId.CRIMSON_SLATE, isNight = true).let {
            assertEquals(Color(0xFF171112), it.background)
            assertEquals(Color(0xFF261C1D), it.surface)
            assertEquals(Color(0xFFEF9A9A), it.primary)
            assertEquals(Color(0xFFF5EBEB), it.text)
        }

        // 6. Sepia E-Ink
        EPustakPalettes.resolve(EPustakThemeId.SEPIA_EINK, isNight = false).let {
            assertEquals(Color(0xFFF4ECD8), it.background)
            assertEquals(Color(0xFFE9DEC4), it.surface)
            assertEquals(Color(0xFF4A3728), it.primary)
            assertEquals(Color(0xFF1F1812), it.text)
            assertTrue(it.isFlatMatte)
        }

        // 7. Pure Black & White
        EPustakPalettes.resolve(EPustakThemeId.PURE_MONOCHROME, isNight = false).let {
            assertEquals(Color(0xFFFFFFFF), it.background)
            assertEquals(Color(0xFFF2F2F2), it.surface)
            assertEquals(Color(0xFF000000), it.primary)
            assertEquals(Color(0xFF000000), it.text)
        }
        EPustakPalettes.resolve(EPustakThemeId.PURE_MONOCHROME, isNight = true).let {
            assertEquals(Color(0xFF000000), it.background)
            assertEquals(Color(0xFF121212), it.surface)
            assertEquals(Color(0xFFFFFFFF), it.primary)
            assertEquals(Color(0xFFFFFFFF), it.text)
        }
    }
}
