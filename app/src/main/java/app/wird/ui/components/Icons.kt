package app.wird.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** أيقونات الشريط السفلي، مرسومة بالمسارات فلا حاجة لمكتبة أيقونات. */
enum class DockGlyph { SUN, BOOK, SHIELD, LAYERS, TREND, BEADS }

/** أيقونة خطية بإطار 24×24 تتمدد مع الحجم. */
@Composable
fun DockIcon(glyph: DockGlyph, color: Color, modifier: Modifier = Modifier, size: Dp = 24.dp, strokeUnits: Float = 1.7f) {
    Canvas(modifier.size(size)) {
        val s = this.size.minDimension / 24f
        val stroke = Stroke(width = strokeUnits * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun p(x: Float, y: Float) = Offset(x * s, y * s)
        when (glyph) {
            DockGlyph.SUN -> {
                drawCircle(color, radius = 4f * s, center = p(12f, 12f), style = stroke)
                for (k in 0 until 8) {
                    val a = k * PI / 4
                    val c = cos(a).toFloat()
                    val d = sin(a).toFloat()
                    drawLine(color, p(12f + 7.2f * c, 12f + 7.2f * d), p(12f + 9.6f * c, 12f + 9.6f * d), strokeWidth = stroke.width, cap = StrokeCap.Round)
                }
            }
            DockGlyph.BOOK -> {
                val path = Path().apply {
                    moveTo(12f * s, 7f * s)
                    cubicTo(9f * s, 4.8f * s, 5f * s, 4.4f * s, 2.5f * s, 5.8f * s)
                    lineTo(2.5f * s, 18.4f * s)
                    cubicTo(5f * s, 17f * s, 9f * s, 17.4f * s, 12f * s, 19.8f * s)
                    cubicTo(15f * s, 17.4f * s, 19f * s, 17f * s, 21.5f * s, 18.4f * s)
                    lineTo(21.5f * s, 5.8f * s)
                    cubicTo(19f * s, 4.4f * s, 15f * s, 4.8f * s, 12f * s, 7f * s)
                    close()
                }
                drawPath(path, color, style = stroke)
                drawLine(color, p(12f, 7f), p(12f, 19.8f), strokeWidth = stroke.width, cap = StrokeCap.Round)
            }
            DockGlyph.SHIELD -> {
                val path = Path().apply {
                    moveTo(12f * s, 2.8f * s)
                    lineTo(19.4f * s, 5.7f * s)
                    lineTo(19.4f * s, 11.4f * s)
                    cubicTo(19.4f * s, 16f * s, 16.4f * s, 19.4f * s, 12f * s, 21.2f * s)
                    cubicTo(7.6f * s, 19.4f * s, 4.6f * s, 16f * s, 4.6f * s, 11.4f * s)
                    lineTo(4.6f * s, 5.7f * s)
                    close()
                }
                drawPath(path, color, style = stroke)
                val tick = Path().apply {
                    moveTo(8.7f * s, 11.8f * s)
                    lineTo(11f * s, 14.1f * s)
                    lineTo(15.3f * s, 9.6f * s)
                }
                drawPath(tick, color, style = stroke)
            }
            DockGlyph.LAYERS -> {
                val top = Path().apply {
                    moveTo(12f * s, 3.2f * s)
                    lineTo(21f * s, 7.6f * s)
                    lineTo(12f * s, 12f * s)
                    lineTo(3f * s, 7.6f * s)
                    close()
                }
                drawPath(top, color, style = stroke)
                val mid = Path().apply {
                    moveTo(3f * s, 12f * s); lineTo(12f * s, 16.4f * s); lineTo(21f * s, 12f * s)
                }
                drawPath(mid, color, style = stroke)
                val low = Path().apply {
                    moveTo(3f * s, 16.4f * s); lineTo(12f * s, 20.8f * s); lineTo(21f * s, 16.4f * s)
                }
                drawPath(low, color, style = stroke)
            }
            DockGlyph.BEADS -> {
                // مسبحة: حبّات على دائرة وشرّابة صغيرة في الأسفل
                for (k in 0 until 9) {
                    val a = PI / 2 + (k + 1) * (2 * PI / 11)
                    drawCircle(color, radius = 1.35f * s, center = p(12f + 7f * cos(a).toFloat(), 10.5f + 7f * sin(a).toFloat()))
                }
                drawLine(color, p(12f, 17.5f), p(12f, 21.5f), strokeWidth = stroke.width, cap = StrokeCap.Round)
                drawCircle(color, radius = 1.6f * s, center = p(12f, 17.5f), style = stroke)
            }
            DockGlyph.TREND -> {
                val line = Path().apply {
                    moveTo(3f * s, 17.5f * s); lineTo(8.6f * s, 11.9f * s); lineTo(12.4f * s, 15.7f * s); lineTo(21f * s, 7f * s)
                }
                drawPath(line, color, style = stroke)
                val head = Path().apply {
                    moveTo(15.5f * s, 7f * s); lineTo(21f * s, 7f * s); lineTo(21f * s, 12.5f * s)
                }
                drawPath(head, color, style = stroke)
            }
        }
    }
}

/** مسار نجمة ثمانية الرؤوس (خاتم سليمان / ربع الحزب): مربعان متداخلان. */
fun octagramPath(center: Offset, radius: Float): Path {
    val path = Path()
    for (i in 0 until 16) {
        val r = if (i % 2 == 1) radius * 0.7654f else radius
        val a = (i * 22.5 - 90.0) * PI / 180.0
        val x = center.x + r * cos(a).toFloat()
        val y = center.y + r * sin(a).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

/** ينسخ نجمة ثمانية في منطقة الرسم، مملوءة أو بإطار. */
fun DrawScope.octagram(center: Offset, radius: Float, color: Color, filled: Boolean = false, strokeWidth: Float = 1.5f) {
    drawPath(
        octagramPath(center, radius),
        color,
        style = if (filled) Fill else Stroke(width = strokeWidth, join = StrokeJoin.Round),
    )
}

/** شعار النجمة الصغيرة بجوار اسم التطبيق وفي الزخارف. */
@Composable
fun OctagramMark(color: Color, modifier: Modifier = Modifier, size: Dp = 24.dp) {
    Canvas(modifier.size(size)) {
        val c = Offset(this.size.width / 2f, this.size.height / 2f)
        val r = this.size.minDimension / 2f - 1f
        octagram(c, r, color, strokeWidth = 1.4.dp.toPx())
        drawCircle(color, radius = r * 0.16f, center = c)
    }
}
