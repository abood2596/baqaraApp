package app.wird.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

object Wird {
    val colors: WirdColors
        @Composable @ReadOnlyComposable get() = LocalWirdColors.current
    val reducedMotion: Boolean
        @Composable @ReadOnlyComposable get() = LocalReducedMotion.current
}

@Composable
fun WirdTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val c = if (dark) DarkColors else LightColors
    val scheme = if (dark) {
        darkColorScheme(
            primary = c.accent, onPrimary = c.onAccent, background = c.paper, onBackground = c.ink,
            surface = c.paper, onSurface = c.ink, surfaceVariant = c.paper, onSurfaceVariant = c.muted,
            outline = c.line, secondary = c.ink, onSecondary = c.paper,
        )
    } else {
        lightColorScheme(
            primary = c.accent, onPrimary = c.onAccent, background = c.paper, onBackground = c.ink,
            surface = c.paper, onSurface = c.ink, surfaceVariant = c.paper, onSurfaceVariant = c.muted,
            outline = c.line, secondary = c.ink, onSecondary = c.paper,
        )
    }
    val base = Typography()
    val typo = Typography(
        bodyLarge = WirdType.body, bodyMedium = WirdType.bodyRegular, bodySmall = WirdType.small,
        labelLarge = WirdType.label, titleMedium = WirdType.title,
        displayLarge = base.displayLarge.copy(fontFamily = Alexandria),
    )
    CompositionLocalProvider(
        LocalWirdColors provides c,
        LocalReducedMotion provides isReducedMotion(LocalContext.current),
        // الواجهة عربية بالكامل من اليمين إلى اليسار مهما كانت لغة الجهاز
        LocalLayoutDirection provides LayoutDirection.Rtl,
    ) {
        MaterialTheme(colorScheme = scheme, typography = typo, content = content)
    }
}
