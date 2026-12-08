package `in`.satishyadav.epustak

import androidx.compose.ui.graphics.Color
import `in`.satishyadav.epustak.presentation.theme.AnnotationPalettes
import org.junit.Assert.assertEquals
import org.junit.Test

class AnnotationPaletteTest {

    @Test
    fun `highlighter has exact 5 day and night shades`() {
        assertEquals(5, AnnotationPalettes.highlightColors.size)

        assertEquals(Color(0xFFFFF176), AnnotationPalettes.highlightColor(1, isDark = false))
        assertEquals(Color(0xFF665C00), AnnotationPalettes.highlightColor(1, isDark = true))

        assertEquals(Color(0xFFA5D6A7), AnnotationPalettes.highlightColor(2, isDark = false))
        assertEquals(Color(0xFF1B5E20), AnnotationPalettes.highlightColor(2, isDark = true))

        assertEquals(Color(0xFF81D4FA), AnnotationPalettes.highlightColor(3, isDark = false))
        assertEquals(Color(0xFF01579B), AnnotationPalettes.highlightColor(3, isDark = true))

        assertEquals(Color(0xFFF48FB1), AnnotationPalettes.highlightColor(4, isDark = false))
        assertEquals(Color(0xFF880E4F), AnnotationPalettes.highlightColor(4, isDark = true))

        assertEquals(Color(0xFFFFCC80), AnnotationPalettes.highlightColor(5, isDark = false))
        assertEquals(Color(0xFF8D4004), AnnotationPalettes.highlightColor(5, isDark = true))
    }

    @Test
    fun `pen has exact 5 day and night shades`() {
        assertEquals(5, AnnotationPalettes.penColors.size)

        assertEquals(Color(0xFFC62828), AnnotationPalettes.penColor(1, isDark = false))
        assertEquals(Color(0xFFFF8A80), AnnotationPalettes.penColor(1, isDark = true))

        assertEquals(Color(0xFF1565C0), AnnotationPalettes.penColor(2, isDark = false))
        assertEquals(Color(0xFF82B1FF), AnnotationPalettes.penColor(2, isDark = true))

        assertEquals(Color(0xFF00695C), AnnotationPalettes.penColor(3, isDark = false))
        assertEquals(Color(0xFF64FFDA), AnnotationPalettes.penColor(3, isDark = true))

        assertEquals(Color(0xFF2E7D32), AnnotationPalettes.penColor(4, isDark = false))
        assertEquals(Color(0xFFA5D6A7), AnnotationPalettes.penColor(4, isDark = true))

        assertEquals(Color(0xFF1A1A1A), AnnotationPalettes.penColor(5, isDark = false))
        assertEquals(Color(0xFFF5F5F5), AnnotationPalettes.penColor(5, isDark = true))
    }
}
