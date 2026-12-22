package app.wird.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.wird.domain.AhdStatus
import app.wird.domain.DayBook
import app.wird.domain.DayRecord
import app.wird.domain.DayTimes
import app.wird.domain.Prayer
import app.wird.domain.Trust
import app.wird.ui.theme.Wird
import app.wird.ui.theme.WirdType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

// شمسة اليوم: الدورة يوم كامل يبدأ بالفجر من أعلاها. البتلات قراءة، والحبّات استغفار،
// وطول البتلة صفحاتها، وحجم الحبّة عددها. والمرسوم كاملًا مقيس، والمفرّغ بالإيقاع أو باليد.

private const val PETAL_GAP = 21f
private const val BEAD_GAP = 11f

private val GHOST = lancet(33f, 64f, 2.2f, 5.6f)

/** لون الحُمرة على أرضية الحبر، أفتح قليلًا فلا يغيب. */
private val EMBER = Color(0xFFFF7A3D)

private fun petalLength(pages: Int, mini: Boolean) = (if (mini) 24f else 16f) + 20f * sqrt((pages / 48f).coerceIn(0f, 1f))
private fun petalWidth(pages: Int, mini: Boolean) = (if (mini) 12f else 7f) + 6f * sqrt((pages / 48f).coerceIn(0f, 1f))
private fun beadRadius(n: Int, mini: Boolean) = (sqrt(n.toFloat()) * 0.17f).coerceIn(2.4f, 7.5f) * if (mini) 1.55f else 1f

/** بتلة قراءة في مكانها، بدرجة صدقها. */
internal fun DrawScope.drawPetal(p: ShamsaPalette, pages: Int, trust: Trust, closed: Boolean, inner: Float, mini: Boolean) {
    val len = petalLength(pages, mini)
    val w = petalWidth(pages, mini)
    val path = lancet(inner, inner + len, w * 0.36f, w)
    when (trust) {
        Trust.MEASURED -> {
            drawPath(path, p.gold)
            if (!mini) {
                // وريد البتلة، كبتلات الشمسة الأم
                drawLine(p.field.copy(alpha = 0.75f), Offset(0f, -(inner + len * 0.22f)), Offset(0f, -(inner + len * 0.78f)), 0.9f, StrokeCap.Round)
                drawCircle(EMBER, 1.5f, Offset(0f, -(inner + len * 0.2f)))
            }
        }
        Trust.CLOCKED -> {
            drawPath(path, p.gold)
            if (!mini) drawPath(lancet(inner + len * 0.18f, inner + len * 0.84f, w * 0.18f, w * 0.56f), p.field)
        }
        else -> {
            drawPath(path, p.goldLine.copy(alpha = 0.16f))
            drawPath(path, p.goldLine, style = Stroke(if (mini) 3f else 1.3f))
        }
    }
    // نقطة الحُمرة على رأس البتلة التي أُتمّت بها السورة
    if (closed && !mini) drawCircle(EMBER, 2.1f, Offset(0f, -(inner + len + 3f)))
}

/** حبّة استغفار بدرجة صدقها. */
internal fun DrawScope.drawBead(n: Int, trust: Trust, at: Offset, mini: Boolean) {
    val r = beadRadius(n, mini)
    when (trust) {
        Trust.MEASURED, Trust.CLOCKED -> {
            drawCircle(EMBER, r, at)
            if (!mini) drawCircle(Color(0xFFFFD9B8).copy(alpha = 0.55f), r * 0.28f, Offset(at.x - r * 0.3f, at.y - r * 0.3f))
        }
        Trust.PACED -> {
            drawCircle(EMBER.copy(alpha = 0.22f), r, at)
            drawCircle(EMBER, r - 0.8f, at, style = Stroke(if (mini) 3f else 1.8f))
        }
        Trust.HAND -> drawCircle(EMBER.copy(alpha = 0.75f), r - 0.4f, at, style = Stroke(if (mini) 2f else 0.9f))
    }
}

private fun DrawScope.drawDay(p: ShamsaPalette, r: DayRecord, t: DayTimes, status: AhdStatus, mini: Boolean) {
    // الحافة: مسنّنة مذهّبة حين يكتمل العهد، وخطّان للحد الأدنى، وخط رفيع لما سواهما
    when (status) {
        AhdStatus.FULL -> {
            val n = if (mini) 16 else 32
            val lobe = if (mini) 15f else 7.5f
            val rim = if (mini) 82f else 89f
            for (i in 0 until n) {
                val o = polar(rim, i * 360f / n)
                drawCircle(p.field, lobe, o)
                drawCircle(p.goldLine, lobe, o, style = Stroke(if (mini) 5f else 2.2f))
            }
            drawCircle(p.field, rim, Offset.Zero)
        }
        AhdStatus.MIN -> {
            drawCircle(p.field, 96f, Offset.Zero)
            drawCircle(p.goldLine, 95f, Offset.Zero, style = Stroke(if (mini) 4f else 1.4f))
            drawCircle(p.goldLine, if (mini) 86f else 91f, Offset.Zero, style = Stroke(if (mini) 2f else 0.7f))
        }
        else -> {
            if (!mini) {
                // الحافة نفسها قبل أن تُذهَّب
                for (i in 0 until 32) {
                    val o = polar(89f, i * 11.25f)
                    drawCircle(p.field, 7.5f, o)
                    drawCircle(p.goldLine.copy(alpha = 0.42f), 7.5f, o, style = Stroke(1.2f))
                }
                drawCircle(p.field, 89f, Offset.Zero)
            } else {
                drawCircle(p.field, 96f, Offset.Zero)
                drawCircle(p.goldLine.copy(alpha = 0.5f), 95f, Offset.Zero, style = Stroke(2.5f))
            }
        }
    }
    if (!mini) {
        // بتلات لم تُرسم بعد: مكان ما يمكن أن يكون
        for (i in 0 until 24) rotate(i * 15f, pivot = Offset.Zero) {
            drawPath(GHOST, p.goldLine.copy(alpha = 0.16f), style = Stroke(0.7f))
        }
        // قوس الليل من المغرب إلى الفجر، وعلامة عند كل صلاة
        val from = DayBook.angle(t.maghrib, t.fajr)
        drawArc(p.goldLine.copy(alpha = 0.28f), from - 90f, 360f - from, false, Offset(-83f, -83f), Size(166f, 166f), style = Stroke(4.2f))
        drawCircle(p.goldLine.copy(alpha = 0.45f), 83f, Offset.Zero, style = Stroke(0.6f))
        for (i in 0 until 48) drawCircle(p.goldLine.copy(alpha = 0.35f), 0.7f, polar(66f, i * 7.5f))
        Prayer.entries.forEach { pr ->
            val a = DayBook.angle(t.of(pr), t.fajr)
            drawLine(p.goldLine, polar(79f, a), polar(87f, a), 1.6f, StrokeCap.Round)
        }
    }
    val inner = if (mini) 15f else 31f
    val reads = r.entries.filter { it.reading && it.minute != null }
    DayBook.spread(reads.map { DayBook.angle(it.minute!!, t.fajr) }, if (mini) 30f else PETAL_GAP).forEachIndexed { i, a ->
        rotate(a, pivot = Offset.Zero) { drawPetal(p, reads[i].amount, reads[i].trust, reads[i].closed, inner, mini) }
    }
    val beads = r.entries.filter { !it.reading && it.minute != null }
    DayBook.spread(beads.map { DayBook.angle(it.minute!!, t.fajr) }, if (mini) 20f else BEAD_GAP).forEachIndexed { i, a ->
        drawBead(beads[i].amount, beads[i].trust, polar(if (mini) 73f else 74.5f, a), mini)
    }
    if (mini) {
        drawCircle(if (r.empty) p.goldLine.copy(alpha = 0.35f) else p.goldLine, 9f, Offset.Zero)
    } else {
        drawCircle(p.plate, 28f, Offset.Zero)
        drawCircle(p.goldLine, 28f, Offset.Zero, style = Stroke(1.3f))
        drawCircle(p.goldLine, 25.5f, Offset.Zero, style = Stroke(0.5f))
    }
}

private fun polar(r: Float, deg: Float): Offset {
    val a = (deg - 90f) * PI.toFloat() / 180f
    return Offset(r * cos(a), r * sin(a))
}

/**
 * شمسة يوم واحد مرسومة من جلساته. الصغيرة (أقل من 100dp) بلا تفاصيل، لشبكة الشهر.
 * [names] أسماء الصلوات حولها، في الكبيرة وحدها.
 */
@Composable
fun DayShamsa(
    record: DayRecord,
    times: DayTimes,
    modifier: Modifier = Modifier,
    size: Dp = 260.dp,
    status: AhdStatus = AhdStatus.NONE,
    names: Boolean = false,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val pal = shamsaPalette(Wird.colors)
    val mini = size < 100.dp
    Box(modifier.size(if (names) size + 64.dp else size), contentAlignment = Alignment.Center) {
        Spacer(
            Modifier
                .size(size)
                .clearAndSetSemantics {}
                .drawBehind {
                    val k = this.size.minDimension / 200f
                    translate(this.size.width / 2f, this.size.height / 2f) {
                        scale(k, k, pivot = Offset.Zero) { drawDay(pal, record, times, status, mini) }
                    }
                },
        )
        if (names) {
            Prayer.entries.forEach { p ->
                val o = polar(size.value / 2f + 17f, DayBook.angle(times.of(p), times.fajr))
                Text(
                    p.title,
                    style = WirdType.small.copy(fontSize = 11.sp).fixedScale(),
                    color = Color(0xFFCFC6AE),
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.absoluteOffset(o.x.dp, o.y.dp).clearAndSetSemantics {},
                )
            }
        }
        content()
    }
}

/** علامة صغيرة للصف: بتلة أو حبّة بدرجة صدقها. */
@Composable
fun EntryMark(reading: Boolean, trust: Trust, modifier: Modifier = Modifier) {
    val pal = shamsaPalette(Wird.colors)
    val field = pal.field
    Spacer(
        modifier
            .size(34.dp)
            .clearAndSetSemantics {}
            .drawBehind {
                drawCircle(field, size.minDimension / 2f)
                translate(size.width / 2f, size.height / 2f) {
                    val k = size.minDimension / 60f
                    scale(k, k, pivot = Offset.Zero) {
                        if (reading) {
                            translate(0f, 20f) { drawPetal(pal, 48, trust, false, 0f, false) }
                        } else {
                            scale(1.9f, 1.9f, pivot = Offset.Zero) { drawBead(1200, trust, Offset.Zero, false) }
                        }
                    }
                }
            },
    )
}
