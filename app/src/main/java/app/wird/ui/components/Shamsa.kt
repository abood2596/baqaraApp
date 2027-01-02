package app.wird.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.wird.ui.theme.Wird
import app.wird.ui.theme.WirdColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * ألوان الشمسة. الأرضية حبر داكن في الوضعين، والذهب متدرّج، والحُمرة لون التمييز.
 * muted: شمسة لم تُبلغ بعد، بخطوط خافتة بلا ذهب.
 */
class ShamsaPalette(
    val gold: Brush,
    val goldLine: Color,
    val field: Color,
    val vermilion: Color,
    val ray: Color,
    val plate: Color,
)

fun shamsaPalette(c: WirdColors, muted: Boolean = false): ShamsaPalette {
    if (muted) {
        val f = c.faint
        return ShamsaPalette(Brush.linearGradient(listOf(f, f)), f, Color.Transparent, f, f, c.paper)
    }
    val stops = if (c.isDark) {
        listOf(Color(0xFFF6DE9C), Color(0xFFE2B865), Color(0xFFB8862B))
    } else {
        listOf(Color(0xFFF0D58C), Color(0xFFC9A24E), Color(0xFF8E6212))
    }
    return ShamsaPalette(
        gold = Brush.linearGradient(stops, start = Offset(-90f, -90f), end = Offset(90f, 90f)),
        goldLine = if (c.isDark) Color(0xFFE2B865) else Color(0xFFB8862B),
        field = if (c.isDark) Color(0xFF10201A) else Color(0xFF14211C),
        vermilion = c.accent,
        ray = if (c.isDark) Color(0xFFE2B865) else Color(0xFF14211C),
        plate = if (c.isDark) Color(0xFFEFE6D0) else Color(0xFFF6EFDD),
    )
}

private fun pt(r: Float, deg: Float): Offset {
    val a = (deg - 90f) * PI.toFloat() / 180f
    return Offset(r * cos(a), r * sin(a))
}

/** بتلة رمحية من نصف القطر inner إلى outer، عرضها w، ومتجهة للأعلى. */
internal fun lancet(inner: Float, outer: Float, w0: Float, w: Float): Path = Path().apply {
    val d = outer - inner
    moveTo(-w0, -inner)
    cubicTo(-w, -(inner + d * 0.29f), -w * 0.7f, -(inner + d * 0.71f), 0f, -outer)
    cubicTo(w * 0.7f, -(inner + d * 0.71f), w, -(inner + d * 0.29f), w0, -inner)
    close()
}

private val RAY_LONG = Path().apply { moveTo(-1.7f, -86f); lineTo(0f, -97f); lineTo(1.7f, -86f); close() }
private val RAY_SHORT = Path().apply { moveTo(-1.3f, -86f); lineTo(0f, -93f); lineTo(1.3f, -86f); close() }
private val PETAL = lancet(34f, 66f, 5f, 11.5f)
private val PETAL_IN = lancet(40f, 59f, 2.4f, 5.6f)
private val PETAL_BACK = lancet(34f, 56f, 3f, 7.5f)
private val PETAL_SIMPLE = lancet(26f, 62f, 4.5f, 10f)
private val LOBE = Path().apply {
    // فص بيضوي صغير حول القلب
    moveTo(0f, -10f)
    cubicTo(-7.5f, -13f, -7.5f, -27f, 0f, -30f)
    cubicTo(7.5f, -27f, 7.5f, -13f, 0f, -10f)
    close()
}

private inline fun DrawScope.around(n: Int, offset: Float = 0f, block: DrawScope.() -> Unit) {
    for (i in 0 until n) rotate(offset + i * 360f / n, pivot = Offset.Zero) { block() }
}

/** الشمسة المذهّبة بطبقاتها، مرسومة في مربع منطقي من -100 إلى 100. */
fun DrawScope.drawShamsa(p: ShamsaPalette, ornate: Boolean, plate: Boolean, plateRadius: Float = 28f) {
    if (p.field.alpha == 0f) {
        // شمسة لم تُبلغ: خطوط خافتة فقط
        val line = Stroke(2.2f)
        drawCircle(p.goldLine, 86f, Offset.Zero, style = line)
        drawCircle(p.goldLine, 66f, Offset.Zero, style = Stroke(1.2f))
        around(16) { drawPath(PETAL_SIMPLE, p.goldLine, style = Stroke(1.6f)) }
        if (!plate) drawCircle(p.goldLine, 12f, Offset.Zero, style = line)
        return
    }
    if (!ornate) {
        for (i in 0 until 16) drawCircle(p.gold, 15f, pt(78f, i * 22.5f))
        drawCircle(p.gold, 80f, Offset.Zero)
        drawCircle(p.field, 66f, Offset.Zero)
        around(16) { drawPath(PETAL_SIMPLE, p.gold) }
        if (plate) {
            drawCircle(p.plate, maxOf(plateRadius, 30f), Offset.Zero)
        } else {
            drawCircle(p.gold, 15f, Offset.Zero)
            drawCircle(p.vermilion, 6.5f, Offset.Zero)
        }
        return
    }
    // ١. الأشعة: طويلة بالحبر (بالذهب ليلًا) وقصيرة بالحُمرة، وحبّة في طرف كل شعاع
    around(16) {
        drawPath(RAY_LONG, p.ray)
        drawCircle(p.ray, 1.5f, Offset(0f, -99f))
    }
    around(16, 11.25f) { drawPath(RAY_SHORT, p.vermilion) }
    // ٢. الحافة المسنّنة: فصوص ذهبية الحافة على أرضية الحبر
    val rim = Stroke(2.6f)
    for (i in 0 until 32) {
        val o = pt(82f, i * 11.25f)
        drawCircle(p.field, 8.5f, o)
        drawCircle(p.goldLine, 8.5f, o, style = rim)
    }
    drawCircle(p.field, 82f, Offset.Zero)
    drawCircle(p.goldLine, 79f, Offset.Zero, style = Stroke(0.8f))
    // ٣. حلقة النقاط
    for (i in 0 until 48) drawCircle(p.goldLine, 1.2f, pt(76f, i * 7.5f))
    // ٤. شريط الضفيرة: دوائر صغيرة متشابكة
    val chain = Stroke(0.7f)
    for (i in 0 until 36) drawCircle(p.goldLine, 3.4f, pt(70.5f, i * 10f), style = chain)
    drawCircle(p.goldLine, 67f, Offset.Zero, style = Stroke(0.6f))
    // ٥. بتلات خلفية بإطار ذهبي، ثم البتلات المذهّبة بقلب حبر ووريد ذهبي ونقطة حُمرة
    around(16, 11.25f) { drawPath(PETAL_BACK, p.goldLine, style = Stroke(0.9f)) }
    around(16) {
        drawPath(PETAL, p.gold)
        drawPath(PETAL_IN, p.field)
        drawLine(p.goldLine, Offset(0f, -47f), Offset(0f, -57f), 0.7f, StrokeCap.Round)
        drawCircle(p.vermilion, 1.9f, Offset(0f, -44f))
    }
    // براعم الحُمرة بين رؤوس البتلات
    around(16, 11.25f) {
        drawCircle(p.vermilion, 2.6f, Offset(0f, -61.5f))
        drawCircle(p.vermilion, 1.7f, Offset(-2.6f, -58f))
        drawCircle(p.vermilion, 1.7f, Offset(2.6f, -58f))
    }
    // ٦. القلب
    drawCircle(p.field, 34f, Offset.Zero)
    drawCircle(p.goldLine, 34f, Offset.Zero, style = Stroke(1.6f))
    drawCircle(p.goldLine, 30.5f, Offset.Zero, style = Stroke(0.6f))
    if (plate) {
        // صحن الورق في القلب، وكلما كبر غطّى أصول البتلات فبقيت رؤوسها تاجًا حوله
        val r = plateRadius
        if (r > 30f) {
            drawCircle(p.field, r + 5f, Offset.Zero)
            for (i in 0 until 32) drawCircle(p.goldLine, 0.9f, pt(r + 2.6f, i * 11.25f))
        }
        drawCircle(p.plate, r, Offset.Zero)
        drawCircle(p.goldLine, r, Offset.Zero, style = Stroke(1.4f))
        drawCircle(p.goldLine, r - 3f, Offset.Zero, style = Stroke(0.6f))
        return
    }
    around(8) { drawPath(LOBE, p.goldLine, style = Stroke(1.2f)) }
    for (i in 0 until 8) drawCircle(p.goldLine, 1.1f, pt(27f, 22.5f + i * 45f))
    drawCircle(p.gold, 9.5f, Offset.Zero)
    drawCircle(p.vermilion, 3.6f, Offset.Zero)
}

/**
 * الشمسة: علامة وِرد. تُرسم مزخرفة في الأحجام الكبيرة، ومختصرة تحت 40dp.
 * progress: حلقة تقدّم حولها (0 إلى 1)، وplate: صحن بلون الورق في القلب لرقم أو كلمة.
 */
@Composable
fun Shamsa(
    modifier: Modifier = Modifier,
    size: Dp = 120.dp,
    progress: Float? = null,
    plate: Boolean = false,
    plateRadius: Float = 28f,
    /** تدوير الزخرفة وحدها، لا ما في القلب. دالة حتى تدور الطبقة المرسومة بلا إعادة رسم. */
    rotation: () -> Float = { 0f },
    muted: Boolean = false,
    ornate: Boolean = size >= 40.dp,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val c = Wird.colors
    val pal = remember(c, muted) { shamsaPalette(c, muted) }
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        // الزخرفة مئات الأشكال: تُرسم مرة في طبقة وحدها، وما يتغيّر مع كل استغفار حلقةٌ وزاوية
        Spacer(
            Modifier
                .fillMaxSize()
                .clearAndSetSemantics {}
                .graphicsLayer {
                    rotationZ = rotation()
                    if (ornate) compositingStrategy = CompositingStrategy.Offscreen
                }
                .drawBehind {
                    val half = this.size.minDimension / 2f
                    val extent = if (progress != null) 116f else 100.6f
                    translate(this.size.width / 2f, this.size.height / 2f) {
                        scale(half / extent, half / extent, pivot = Offset.Zero) { drawShamsa(pal, ornate, plate, plateRadius) }
                    }
                },
        )
        if (progress != null) {
            Spacer(
                Modifier.fillMaxSize().clearAndSetSemantics {}.drawBehind {
                    val half = this.size.minDimension / 2f
                    translate(this.size.width / 2f, this.size.height / 2f) {
                        scale(half / 116f, half / 116f, pivot = Offset.Zero) {
                            drawCircle(pal.goldLine.copy(alpha = 0.3f), 110f, Offset.Zero, style = Stroke(1.6f))
                            val sweep = 360f * progress.coerceIn(0f, 1f)
                            if (sweep > 0f) {
                                drawArc(
                                    c.accent, -90f, sweep, false,
                                    topLeft = Offset(-110f, -110f),
                                    size = androidx.compose.ui.geometry.Size(220f, 220f),
                                    style = Stroke(3.6f, cap = StrokeCap.Round),
                                )
                            }
                        }
                    }
                },
            )
        }
        content()
    }
}

/** العلامة الصغيرة بجوار اسم التطبيق وفي العناوين: الشمسة المختصرة. */
@Composable
fun ShamsaMark(modifier: Modifier = Modifier, size: Dp = 24.dp) {
    Shamsa(modifier, size = size, ornate = false)
}

/** زخرفة لا تتغيّر: تُرسم مرة في طبقة وحدها، فلا تُعاد مئات خطوطها مع كل إطار يتحرّك فوقها. */
fun Modifier.still(): Modifier = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }

/** نسيج الدوائر المتشابكة: خلفية خافتة لرؤوس الصفحات، بدل النجوم. */
fun DrawScope.interlace(color: Color, tile: Float, stroke: Float, fadeDown: Boolean = true) {
    clipRect { interlaceInside(color, tile, stroke, fadeDown) }
}

private fun DrawScope.interlaceInside(color: Color, tile: Float, stroke: Float, fadeDown: Boolean) {
    val r = tile / 2f
    val rows = (size.height / tile).toInt() + 2
    val cols = (size.width / tile).toInt() + 2
    for (row in 0..rows) {
        val fade = if (fadeDown) (1f - row.toFloat() / (rows + 1)).let { it * it } else 1f
        val col0 = color.copy(alpha = color.alpha * fade)
        for (col in 0..cols) {
            drawCircle(col0, r, Offset(col * tile, row * tile), style = Stroke(stroke))
            drawCircle(col0, r, Offset(col * tile + r, row * tile + r), style = Stroke(stroke))
        }
    }
}
