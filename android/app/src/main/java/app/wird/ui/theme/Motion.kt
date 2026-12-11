package app.wird.ui.theme

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.runtime.staticCompositionLocalOf

/** منحنى الحركة الموحّد: انطلاقة سريعة وهبوط ناعم. */
val WirdEase = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)

val LocalReducedMotion = staticCompositionLocalOf { false }

/** يحترم إعداد «إزالة الرسوم المتحركة» في الجهاز. */
fun isReducedMotion(context: Context): Boolean {
    val scale = Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    return scale == 0f
}

fun <T> motion(reduced: Boolean, durationMs: Int = 380, delayMs: Int = 0): FiniteAnimationSpec<T> =
    if (reduced) snap() else tween(durationMs, delayMs, WirdEase)
