package app.wird.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.wird.ui.theme.Wird
import app.wird.ui.theme.WirdColors
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeChild

/** حالة الزجاج المضبب المشتركة: المحتوى مصدرها، والأشرطة واللوحة تقرأ منها. */
val LocalHaze = compositionLocalOf<HazeState?> { null }

/** زجاج فاتح بلون الورق (للشريطين العلوي والسفلي). */
fun paperGlass(c: WirdColors) = HazeStyle(
    backgroundColor = c.paper,
    tint = HazeTint(c.paper.copy(alpha = 0.62f)),
    blurRadius = 22.dp,
    noiseFactor = 0f,
    fallbackTint = HazeTint(c.paper.copy(alpha = 0.95f)),
)

/** زجاج داكن (لوحة الجلسة والتنبيهات المؤقتة). */
fun nightGlass(c: WirdColors) = HazeStyle(
    backgroundColor = c.night,
    tint = HazeTint(c.night.copy(alpha = 0.80f)),
    blurRadius = 26.dp,
    noiseFactor = 0f,
    fallbackTint = HazeTint(c.night.copy(alpha = 0.97f)),
)

/** يطبّق الزجاج المضبب إن وُجد مصدر، وإلا خلفية شبه معتمة. */
@Composable
fun Modifier.glass(style: HazeStyle, fallback: Color): Modifier {
    val state = LocalHaze.current
    return if (state != null) this.hazeChild(state, style) else this.background(fallback)
}

/**
 * بطاقة زجاجية خفيفة فوق الرقم الكبير: ورق نصف شفاف بحافة بيضاء ولمعة علوية.
 * الضوء البرتقالي خلفها مضبب أصلًا، فتظهر كالزجاج المصنفر على كل الإصدارات.
 */
@Composable
fun Modifier.glassChip(): Modifier {
    val c = Wird.colors
    val edge = if (c.isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.75f)
    val face = if (c.isDark) Color.White.copy(alpha = 0.06f) else c.paper.copy(alpha = 0.55f)
    return this
        .drawBehind {
            // ظل ناعم جدًا أسفل البطاقة
            drawRect(Color.Black.copy(alpha = if (c.isDark) 0.25f else 0.05f), topLeft = Offset(0f, 6.dp.toPx()), size = size)
        }
        .background(face)
        .border(1.dp, edge)
        .drawBehind {
            drawLine(edge, Offset(0f, 1.dp.toPx()), Offset(size.width, 1.dp.toPx()), strokeWidth = 1.dp.toPx())
        }
}

/** الضوء البرتقالي الخافت خلف الرقم الكبير، ينجرف ببطء. */
@Composable
fun Orb(modifier: Modifier = Modifier, size: Dp = 280.dp) {
    val c = Wird.colors
    val reduced = Wird.reducedMotion
    val drift = if (reduced) {
        0f
    } else {
        val t = rememberInfiniteTransition(label = "orb")
        val v by t.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(7000, easing = LinearEasing), RepeatMode.Reverse),
            label = "drift",
        )
        v
    }
    val alpha = if (c.isDark) 0.34f else 0.5f
    Box(modifier.size(size)) {
        Canvas(Modifier.size(size)) {
            val r = this.size.minDimension / 2f
            val center = Offset(r - drift * 22.dp.toPx(), r + drift * 14.dp.toPx())
            drawCircle(
                brush = Brush.radialGradient(
                    0f to c.accent.copy(alpha = alpha),
                    0.45f to c.accent.copy(alpha = alpha * 0.55f),
                    1f to c.accent.copy(alpha = 0f),
                    center = center,
                    radius = r,
                ),
                radius = r,
                center = center,
            )
        }
    }
}
