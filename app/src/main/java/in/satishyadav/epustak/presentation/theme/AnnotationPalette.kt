package `in`.satishyadav.epustak.presentation.theme

import androidx.compose.ui.graphics.Color

data class AdaptiveSwatch(
    val id: Int,
    val label: String,
    val dayColor: Color,
    val nightColor: Color
) {
    fun resolve(isDark: Boolean): Color = if (isDark) nightColor else dayColor
}

/**
 * Exact 5-color Highlighter and 5-color Pen/Pencil palettes
 * with Day and high-contrast Night/E-Ink adaptive shades.
 */
object AnnotationPalettes {

    val highlightColors: List<AdaptiveSwatch> = listOf(
        AdaptiveSwatch(1, "Warm Yellow", Color(0xFFFFF176), Color(0xFF665C00)),
        AdaptiveSwatch(2, "Mint Green", Color(0xFFA5D6A7), Color(0xFF1B5E20)),
        AdaptiveSwatch(3, "Sky Blue", Color(0xFF81D4FA), Color(0xFF01579B)),
        AdaptiveSwatch(4, "Rose Pink", Color(0xFFF48FB1), Color(0xFF880E4F)),
        AdaptiveSwatch(5, "Soft Amber", Color(0xFFFFCC80), Color(0xFF8D4004))
    )

    val penColors: List<AdaptiveSwatch> = listOf(
        AdaptiveSwatch(1, "Crimson Red", Color(0xFFC62828), Color(0xFFFF8A80)),
        AdaptiveSwatch(2, "Royal Blue", Color(0xFF1565C0), Color(0xFF82B1FF)),
        AdaptiveSwatch(3, "Emerald Teal", Color(0xFF00695C), Color(0xFF64FFDA)),
        AdaptiveSwatch(4, "Forest Green", Color(0xFF2E7D32), Color(0xFFA5D6A7)),
        AdaptiveSwatch(5, "Carbon / Ivory", Color(0xFF1A1A1A), Color(0xFFF5F5F5))
    )

    fun highlightColor(colorId: Int, isDark: Boolean): Color =
        (highlightColors.firstOrNull { it.id == colorId } ?: highlightColors.first()).resolve(isDark)

    fun penColor(colorId: Int, isDark: Boolean): Color =
        (penColors.firstOrNull { it.id == colorId } ?: penColors.first()).resolve(isDark)
}
