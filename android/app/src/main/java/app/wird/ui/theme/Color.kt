package app.wird.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** لوحة الألوان التحريرية: ورق، حبر، ولون تمييز واحد. */
@Immutable
data class WirdColors(
    val paper: Color,
    val ink: Color,
    val accent: Color,
    val muted: Color,
    val line: Color,
    val faint: Color,
    /** لوحات داكنة (الجلسة والإشعار) تبقى داكنة في الوضعين. */
    val night: Color,
    val nightInk: Color,
    val nightLine: Color,
    /** الحبر فوق البرتقالي (الدرع) */
    val onAccent: Color,
    val isDark: Boolean,
    /** الذهبي للعناصر الروحية (البسملة والآيات والمنازل). */
    val gold: Color = Color(0xFFE8BE6C),
)

val LightColors = WirdColors(
    paper = Color(0xFFECEAE4),
    ink = Color(0xFF0B0B0B),
    accent = Color(0xFFFF5A1F),
    muted = Color(0xFF6E6A62),
    line = Color(0x2E0B0B0B),
    faint = Color(0x4D0B0B0B),
    night = Color(0xFF121212),
    nightInk = Color(0xFFECEAE4),
    nightLine = Color(0xFF3A3936),
    onAccent = Color(0xFF0B0B0B),
    isDark = false,
    gold = Color(0xFF946509),
)

val DarkColors = WirdColors(
    paper = Color(0xFF0F0F0E),
    ink = Color(0xFFECEAE4),
    accent = Color(0xFFFF6326),
    muted = Color(0xFF8E897F),
    line = Color(0x2EECEAE4),
    faint = Color(0x4DECEAE4),
    night = Color(0xFF1C1C1A),
    nightInk = Color(0xFFECEAE4),
    nightLine = Color(0xFF3A3936),
    onAccent = Color(0xFF0B0B0B),
    isDark = true,
    gold = Color(0xFFE8BE6C),
)

val LocalWirdColors = staticCompositionLocalOf { LightColors }
