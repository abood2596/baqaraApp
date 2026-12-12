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
    /** الأخضر الزمردي: لمسة هادئة للتقدّم والاستمرار (السلسلة، ما أُنجز). */
    val emerald: Color = Color(0xFF39B88F),
)

/** فاتح: ورق مصحف دافئ، وحبر أخضر داكن، وذهب عميق يُقرأ بوضوح على الورق. */
val LightColors = WirdColors(
    paper = Color(0xFFF7F1E3),
    ink = Color(0xFF13201B),
    accent = Color(0xFFE9531A),
    muted = Color(0xFF6A685A),
    line = Color(0x3313201B),
    faint = Color(0x5213201B),
    night = Color(0xFF10211B),
    nightInk = Color(0xFFF3EBD8),
    nightLine = Color(0xFF2C4037),
    onAccent = Color(0xFF13201B),
    isDark = false,
    gold = Color(0xFF8A5E06),
    emerald = Color(0xFF0E6B52),
)

/** داكن: ليل أخضر عميق كمحراب مضاء بالذهب، والنص بلون العاج. */
val DarkColors = WirdColors(
    paper = Color(0xFF0B1411),
    ink = Color(0xFFEFE8D6),
    accent = Color(0xFFFF6A2B),
    muted = Color(0xFF93998F),
    line = Color(0x2EEFE8D6),
    faint = Color(0x4DEFE8D6),
    night = Color(0xFF14231D),
    nightInk = Color(0xFFEFE8D6),
    nightLine = Color(0xFF2F4339),
    onAccent = Color(0xFF0B1411),
    isDark = true,
    gold = Color(0xFFE9C47A),
    emerald = Color(0xFF39B88F),
)

val LocalWirdColors = staticCompositionLocalOf { LightColors }
