package `in`.satishyadav.epustak.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Top-bar mini ePustak app icon matching the adaptive launcher icon:
 * Espresso dark (#18110D), concentric warm rings (#261B14, #5C341E),
 * and an open book silhouette with a Coffee Gold (#DFB48C / #F0CAA5) bookmark ribbon.
 */
@Composable
fun EPustakLogo(
    modifier: Modifier = Modifier,
    size: Dp = 32.dp
) {
    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "ePustak logo" }
    ) {
        val w = this.size.width
        val h = this.size.height
        val center = Offset(w / 2f, h / 2f)

        val espressoDark = Color(0xFF18110D)
        val warmRingOuter = Color(0xFF261B14)
        val warmRingInner = Color(0xFF5C341E)
        val coffeeGold = Color(0xFFDFB48C)
        val coffeeGoldLight = Color(0xFFF0CAA5)

        // Espresso dark badge
        drawCircle(color = espressoDark, radius = w * 0.48f, center = center)

        // Concentric warm rings
        drawCircle(
            color = warmRingOuter,
            radius = w * 0.40f,
            center = center,
            style = Stroke(width = w * 0.03f)
        )
        drawCircle(
            color = warmRingInner,
            radius = w * 0.30f,
            center = center,
            style = Stroke(width = w * 0.022f)
        )

        // Left open book page
        val leftPage = Path().apply {
            moveTo(w * 0.25f, h * 0.36f)
            cubicTo(w * 0.33f, h * 0.34f, w * 0.43f, h * 0.36f, w * 0.49f, h * 0.41f)
            lineTo(w * 0.49f, h * 0.68f)
            cubicTo(w * 0.42f, h * 0.63f, w * 0.33f, h * 0.61f, w * 0.25f, h * 0.63f)
            close()
        }
        drawPath(leftPage, color = coffeeGold)

        // Right open book page
        val rightPage = Path().apply {
            moveTo(w * 0.75f, h * 0.36f)
            cubicTo(w * 0.67f, h * 0.34f, w * 0.57f, h * 0.36f, w * 0.51f, h * 0.41f)
            lineTo(w * 0.51f, h * 0.68f)
            cubicTo(w * 0.58f, h * 0.63f, w * 0.67f, h * 0.61f, w * 0.75f, h * 0.63f)
            close()
        }
        drawPath(rightPage, color = coffeeGoldLight)

        // Bottom cover lip
        val coverLip = Path().apply {
            moveTo(w * 0.23f, h * 0.65f)
            cubicTo(w * 0.32f, h * 0.63f, w * 0.42f, h * 0.65f, w * 0.50f, h * 0.70f)
            cubicTo(w * 0.58f, h * 0.65f, w * 0.68f, h * 0.63f, w * 0.77f, h * 0.65f)
        }
        drawPath(
            path = coverLip,
            color = coffeeGold,
            style = Stroke(width = w * 0.025f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Golden bookmark ribbon
        val ribbon = Path().apply {
            moveTo(w * 0.47f, h * 0.30f)
            lineTo(w * 0.53f, h * 0.30f)
            lineTo(w * 0.53f, h * 0.58f)
            lineTo(w * 0.50f, h * 0.54f)
            lineTo(w * 0.47f, h * 0.58f)
            close()
        }
        drawPath(ribbon, color = coffeeGoldLight)
    }
}
