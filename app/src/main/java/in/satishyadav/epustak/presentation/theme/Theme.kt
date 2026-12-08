package `in`.satishyadav.epustak.presentation.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import `in`.satishyadav.epustak.domain.model.EPustakThemeId

val LocalEPustakPalette = staticCompositionLocalOf {
    EPustakPalettes.resolve(EPustakThemeId.COFFEE, isNight = false)
}

object EPustakTheme {
    val palette: EPustakPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalEPustakPalette.current
}

@Composable
fun EPustakTheme(
    themeId: EPustakThemeId,
    isNight: Boolean,
    content: @Composable () -> Unit
) {
    val palette = EPustakPalettes.resolve(themeId, isNight)

    val colorScheme = if (palette.isDark) {
        darkColorScheme(
            primary = palette.primary,
            onPrimary = palette.onPrimary,
            primaryContainer = palette.surface,
            onPrimaryContainer = palette.primary,
            secondary = palette.primary,
            onSecondary = palette.onPrimary,
            secondaryContainer = palette.surface,
            onSecondaryContainer = palette.text,
            background = palette.background,
            onBackground = palette.text,
            surface = palette.surface,
            onSurface = palette.text,
            surfaceVariant = palette.surface,
            onSurfaceVariant = palette.secondaryText,
            outline = palette.border,
            outlineVariant = palette.border,
            error = Color(0xFFCF6679),
            onError = Color(0xFF000000)
        )
    } else {
        lightColorScheme(
            primary = palette.primary,
            onPrimary = palette.onPrimary,
            primaryContainer = palette.surface,
            onPrimaryContainer = palette.primary,
            secondary = palette.primary,
            onSecondary = palette.onPrimary,
            secondaryContainer = palette.surface,
            onSecondaryContainer = palette.text,
            background = palette.background,
            onBackground = palette.text,
            surface = palette.surface,
            onSurface = palette.text,
            surfaceVariant = palette.surface,
            onSurfaceVariant = palette.secondaryText,
            outline = palette.border,
            outlineVariant = palette.border,
            error = Color(0xFFB00020),
            onError = Color(0xFFFFFFFF)
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !palette.isDark
            insetsController.isAppearanceLightNavigationBars = !palette.isDark
        }
    }

    CompositionLocalProvider(LocalEPustakPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = EPustakTypography,
            content = content
        )
    }
}
