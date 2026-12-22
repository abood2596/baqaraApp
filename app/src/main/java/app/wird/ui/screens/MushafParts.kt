package app.wird.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.wird.domain.Mushaf
import app.wird.ui.WirdState
import app.wird.ui.components.CallToAction
import app.wird.ui.components.Gutter
import app.wird.ui.components.Hairline
import app.wird.ui.components.LineButton
import app.wird.ui.components.ShamsaMark
import app.wird.ui.components.press
import app.wird.ui.theme.Alexandria
import app.wird.ui.theme.Amiri
import app.wird.ui.theme.Wird
import app.wird.ui.theme.WirdType

/** شريط أسفل القارئ: أين أنت من ختمتك، أو من سورة البقرة. معتم حتى لا يركب فوق إطار الصفحة. */
@Composable
internal fun ReaderBottom(page: Int, baqara: Boolean, state: WirdState, onKhatma: () -> Unit) {
    val c = Wird.colors
    Column(Modifier.fillMaxWidth().background(c.paper)) {
        Hairline(color = c.gold.copy(alpha = 0.4f))
        Box(
            Modifier.fillMaxWidth().navigationBarsPadding().heightIn(min = 56.dp).padding(horizontal = Gutter, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            when {
                baqara -> {
                    val inSurah = page in Mushaf.BAQARA_FIRST..Mushaf.BAQARA_LAST
                    val done = (page - Mushaf.BAQARA_FIRST + 1).coerceIn(0, Mushaf.BAQARA)
                    Column(Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("سورة البقرة", style = WirdType.label.copy(fontFamily = Amiri), color = c.ink, modifier = Modifier.weight(1f))
                            Text(
                                if (inSurah) "الصفحة $done من ${Mushaf.BAQARA}" else "خارج سورة البقرة",
                                style = WirdType.small,
                                color = c.muted,
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        GoldProgress(if (inSurah) done / Mushaf.BAQARA.toFloat() else 0f)
                    }
                }
                state.finished -> Text("أتممتَ الختمة، تقبّل الله منك", style = WirdType.small, color = c.muted)
                page == state.next -> Text(
                    "هنا وقفت في ختمتك",
                    style = WirdType.small.copy(fontWeight = FontWeight.SemiBold),
                    color = c.paper,
                    modifier = Modifier.background(c.accent, RoundedCornerShape(50)).padding(horizontal = 16.dp, vertical = 7.dp),
                )
                else -> Row(
                    Modifier.fillMaxWidth().press(label = "ارجع لصفحة ختمتك", onClick = onKhatma).padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("صفحة ختمتك التالية ${state.next}", style = WirdType.body, color = c.ink, modifier = Modifier.weight(1f))
                    Text("ارجع لها ←", style = WirdType.small.copy(fontWeight = FontWeight.SemiBold), color = c.accent)
                }
            }
        }
    }
}

/** شريط تقدّم رفيع بالذهبي، بطرف برتقالي حيث وصلت. */
@Composable
internal fun GoldProgress(fraction: Float, modifier: Modifier = Modifier, track: Color = Wird.colors.line) {
    val c = Wird.colors
    Box(modifier.fillMaxWidth().height(4.dp).background(track, RoundedCornerShape(50))) {
        val f = fraction.coerceIn(0f, 1f)
        if (f > 0f) {
            Box(Modifier.fillMaxWidth(f).fillMaxHeight().background(c.gold, RoundedCornerShape(50))) {
                Box(Modifier.align(Alignment.CenterEnd).size(4.dp).background(c.accent, CircleShape))
            }
        }
    }
}

/** خط فاصل مذهّب بمعيّن صغير في وسطه، كفواصل المصاحف المطبوعة. */
@Composable
internal fun OrnateRule(modifier: Modifier = Modifier) {
    val gold = Wird.colors.gold
    Canvas(modifier.fillMaxWidth().height(9.dp)) {
        val y = size.height / 2
        val mid = size.width / 2
        val gap = 9.dp.toPx()
        drawLine(gold.copy(alpha = 0.45f), Offset(0f, y), Offset(mid - gap, y), strokeWidth = 0.8.dp.toPx())
        drawLine(gold.copy(alpha = 0.45f), Offset(mid + gap, y), Offset(size.width, y), strokeWidth = 0.8.dp.toPx())
        diamond(Offset(mid, y), 4.dp.toPx(), gold.copy(alpha = 0.85f))
        diamond(Offset(mid - gap + 2.dp.toPx(), y), 1.5.dp.toPx(), gold.copy(alpha = 0.6f))
        diamond(Offset(mid + gap - 2.dp.toPx(), y), 1.5.dp.toPx(), gold.copy(alpha = 0.6f))
    }
}

/** رقم الصفحة داخل وسام صغير بحلقتين ذهبيتين. */
@Composable
internal fun PageMedallion(n: Int) {
    val c = Wird.colors
    Box(
        Modifier
            .size(30.dp)
            .border(1.dp, c.gold.copy(alpha = 0.8f), CircleShape)
            .padding(2.dp)
            .border(0.5.dp, c.gold.copy(alpha = 0.5f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text("$n", style = WirdType.small.copy(fontFamily = Alexandria, fontSize = if (n > 99) 10.sp else 11.sp), color = c.ink)
    }
}

/** معيّنات ذهبية على زوايا إطار الصفحة. */
internal fun DrawScope.cornerJewels(gold: Color) {
    val r = 3.5.dp.toPx()
    listOf(Offset(0f, 0f), Offset(size.width, 0f), Offset(0f, size.height), Offset(size.width, size.height)).forEach {
        diamond(it, r, gold.copy(alpha = 0.9f))
    }
}

private fun DrawScope.diamond(center: Offset, r: Float, color: Color) {
    val p = Path().apply {
        moveTo(center.x, center.y - r)
        lineTo(center.x + r, center.y)
        lineTo(center.x, center.y + r)
        lineTo(center.x - r, center.y)
        close()
    }
    drawPath(p, color)
}

/** عند إغلاق البقرة بعد آخر صفحاتها: هل أتممتها؟ */
@Composable
internal fun BaqaraDoneSheet(onYes: () -> Unit, onNo: () -> Unit) {
    val c = Wird.colors
    Box(Modifier.fillMaxSize().background(c.ink.copy(alpha = 0.35f)), contentAlignment = Alignment.BottomCenter) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(c.paper, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                .navigationBarsPadding()
                .padding(vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ShamsaMark(size = 48.dp)
            Spacer(Modifier.height(12.dp))
            Text("أتممتَ سورة البقرة؟", style = WirdType.section, color = c.ink)
            Spacer(Modifier.height(6.dp))
            Text(
                "بسجّلها لك بقرة اليوم، والمرة الجاية بتبدأ من أولها.",
                style = WirdType.body,
                color = c.muted,
                modifier = Modifier.padding(horizontal = Gutter),
            )
            Spacer(Modifier.height(16.dp))
            CallToAction("نعم، أتممتها", "تُضاف إلى عدّاد البقرة") { onYes() }
            Spacer(Modifier.height(8.dp))
            LineButton("ليس بعد", Modifier.padding(horizontal = Gutter).fillMaxWidth(), minHeight = 50.dp, onClick = onNo)
        }
    }
}

/**
 * بطاقة «المصحف» في اليوم: بابان، ختمتك من حيث وقفت، وسورة البقرة من حيث وصلت فيها اليوم.
 */
@Composable
internal fun MushafTodayCard(state: WirdState, onKhatma: () -> Unit, onBaqara: () -> Unit) {
    val c = Wird.colors
    val ctx = LocalContext.current
    val bPage = MushafPrefs.baqara(ctx)
    val bDone = bPage - Mushaf.BAQARA_FIRST
    val readToday = state.day.baqara
    Column(
        Modifier
            .padding(horizontal = Gutter)
            .fillMaxWidth()
            .background(c.ink)
            .border(1.dp, c.gold.copy(alpha = 0.55f))
            .padding(3.dp)
            .border(0.5.dp, c.gold.copy(alpha = 0.3f)),
    ) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("المصحف", style = WirdType.label.copy(fontFamily = Amiri, fontSize = 20.sp), color = c.gold, modifier = Modifier.weight(1f))
            Text("مصحف المدينة", style = WirdType.small, color = c.paper.copy(alpha = 0.55f))
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MushafDoor(
                title = "ختمتك",
                line = if (state.finished) "أتممتها، تقبّل الله" else "من الصفحة ${state.next}",
                fraction = state.last / Mushaf.TOTAL.toFloat(),
                modifier = Modifier.weight(1f),
                onClick = onKhatma,
            )
            MushafDoor(
                title = "سورة البقرة",
                line = when {
                    bDone > 0 -> "كمّل من الصفحة ${bDone + 1} من ${Mushaf.BAQARA}"
                    readToday > 0 -> "قرأتها اليوم ×$readToday، اقرأها مرة أخرى"
                    else -> "ابدأها من أولها"
                },
                fraction = bDone / Mushaf.BAQARA.toFloat(),
                modifier = Modifier.weight(1f),
                onClick = onBaqara,
            )
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun MushafDoor(title: String, line: String, fraction: Float, modifier: Modifier, onClick: () -> Unit) {
    val c = Wird.colors
    Column(
        modifier
            .heightIn(min = 96.dp)
            .background(c.paper.copy(alpha = 0.06f), RoundedCornerShape(4.dp))
            .press(haptic = true, label = title, onClick = onClick)
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = WirdType.body.copy(fontFamily = Amiri, fontWeight = FontWeight.Bold, fontSize = 17.sp), color = c.paper, modifier = Modifier.weight(1f))
            Text("←", style = WirdType.body.copy(fontWeight = FontWeight.Bold), color = c.accent)
        }
        Spacer(Modifier.height(4.dp))
        Text(line, style = WirdType.small, color = c.paper.copy(alpha = 0.7f), minLines = 2, maxLines = 2)
        Spacer(Modifier.height(10.dp))
        GoldProgress(fraction, track = c.paper.copy(alpha = 0.14f))
    }
}

/** شريطة العلامة: محدّدة بالذهبي، وممتلئة بالبرتقالي حين تكون الصفحة معلّمة. */
@Composable
internal fun BookmarkGlyph(on: Boolean) {
    val c = Wird.colors
    Canvas(Modifier.size(width = 16.dp, height = 22.dp)) {
        val w = size.width
        val h = size.height
        val p = Path().apply {
            moveTo(0f, 0f); lineTo(w, 0f); lineTo(w, h); lineTo(w / 2, h * 0.74f); lineTo(0f, h); close()
        }
        if (on) drawPath(p, c.accent)
        else drawPath(p, c.ink.copy(alpha = 0.75f), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx()))
    }
}

/** إغلاق: خطّان متقاطعان بسماكة أيقونات القارئ نفسها. */
@Composable
internal fun CloseGlyph() {
    val ink = Wird.colors.ink
    Canvas(Modifier.size(18.dp)) {
        val w = 1.6.dp.toPx()
        drawLine(ink, Offset(0f, 0f), Offset(size.width, size.height), strokeWidth = w, cap = androidx.compose.ui.graphics.StrokeCap.Round)
        drawLine(ink, Offset(size.width, 0f), Offset(0f, size.height), strokeWidth = w, cap = androidx.compose.ui.graphics.StrokeCap.Round)
    }
}

/** المزيد: ثلاث نقاط بحجم واحد. */
@Composable
internal fun MoreGlyph() {
    val ink = Wird.colors.ink
    Canvas(Modifier.size(width = 20.dp, height = 6.dp)) {
        val r = 2.dp.toPx()
        listOf(r, size.width / 2, size.width - r).forEach { x -> drawCircle(ink, r, Offset(x, size.height / 2)) }
    }
}
