package app.wird.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.wird.domain.Fmt
import app.wird.domain.Mushaf
import app.wird.domain.Stats
import app.wird.ui.ScreenInsets
import app.wird.ui.WirdState
import app.wird.ui.components.CallToAction
import app.wird.ui.components.GiantNumber
import app.wird.ui.components.Gutter
import app.wird.ui.components.Kicker
import app.wird.ui.components.LineButton
import app.wird.ui.components.Note
import app.wird.ui.components.Orb
import app.wird.ui.components.Stat
import app.wird.ui.components.StatsRow
import app.wird.ui.theme.Wird
import app.wird.ui.theme.WirdEase
import app.wird.ui.theme.WirdType
import kotlin.math.roundToInt

@Composable
fun KhatmaScreen(
    state: WirdState,
    insets: ScreenInsets,
    onOpenSession: () -> Unit,
    onNewKhatma: () -> Unit,
    onOpenMushaf: (Int) -> Unit = {},
) {
    val c = Wird.colors
    val last = state.last
    val rate = Stats.rate(state.sessions, state.today)
    val left = Mushaf.TOTAL - last
    val juz = Mushaf.currentJuz(last)
    val todayPages = remember(state.todaySessions) {
        buildSet { state.todaySessions.forEach { s -> if (s.pages > 0) for (p in s.fromPage..s.toPage) add(p) } }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(top = insets.top, bottom = insets.bottom),
    ) {
        Box(Modifier.fillMaxWidth()) {
            Orb(Modifier.align(Alignment.TopEnd).offset(x = (-40).dp, y = (-30).dp), size = 240.dp)
            Column {
                Spacer(Modifier.height(20.dp))
                // نفس صياغة «اليوم»: آخر صفحة قرأتها، والتالية
                Kicker(
                    if (state.finished) "أتممتَ الختمة، الحمد لله" else "آخر صفحة قرأتها · التالية ${state.next}",
                    "${(last * 100f / Mushaf.TOTAL).roundToInt()}%",
                )
                Spacer(Modifier.height(6.dp))
                GiantNumber(last)
            }
        }

        if (!state.finished) {
            Spacer(Modifier.height(14.dp))
            CallToAction("اقرأ من المصحف", "مصحف المدينة · من الصفحة ${state.next}") { onOpenMushaf(state.next) }
        }

        Text(
            "كل مربع صفحة، وكل سطر عشرون صفحة، أي جزء تقريبًا.",
            style = WirdType.label,
            color = c.ink,
            modifier = Modifier.padding(horizontal = Gutter).padding(top = 18.dp, bottom = 12.dp),
        )

        PageGrid(last, todayPages)

        Row(
            Modifier
                .padding(horizontal = Gutter)
                .padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Legend(c.ink, "مقروءة")
            Legend(c.accent, "اليوم")
            Legend(Color.Transparent, "متبقية")
        }

        Spacer(Modifier.height(24.dp))
        StatsRow(
            listOf(
                Stat(juz.toString(), "الجزء الحالي · الحزب ${Mushaf.hizbOf(state.next)}"),
                Stat(Mushaf.pagesToJuzEnd(last).toString(), "صفحة لتختم الجزء $juz"),
            ),
        )
        StatsRow(
            listOf(
                Stat(left.toString(), "صفحة متبقية من المصحف"),
                Stat(Stats.daysToFinish(last, rate).toString(), "${Fmt.days(Stats.daysToFinish(last, rate))} تقريبًا حتى تختم", accent = true),
            ),
            topRule = false,
        )
        StatsRow(
            listOf(Stat(rate.perDay.toString(), "صفحة يوميًا في المتوسط")),
            topRule = false,
        )
        Note(
            (if (rate.estimate) "المعدّل تقديري، ويصبح أدق كلما سجّلت جلسات أكثر. " else "المعدّل محسوب من جلساتك المسجّلة. ") +
                "في مصحف المدينة: البقرة 48 صفحة (2–49)، والكهف 12 صفحة (293–304)، والملك 3 صفحات (562–564).",
        )

        Spacer(Modifier.height(8.dp))
        if (state.finished) {
            Text(
                "أتممتَ الختمة، تقبّل الله منك.",
                style = WirdType.section,
                color = c.ink,
                modifier = Modifier.padding(horizontal = Gutter, vertical = 8.dp),
            )
            LineButton("ابدأ ختمة جديدة", Modifier.padding(horizontal = Gutter).fillMaxWidth(), minHeight = 54.dp, onClick = onNewKhatma)
        } else {
            LineButton("سجّل جلسة قرأتها من مصحفك", Modifier.padding(horizontal = Gutter).fillMaxWidth(), minHeight = 54.dp, onClick = onOpenSession)
        }

        // سجلّ الختمات المكتملة
        val runs = remember(state.sessions) { Stats.khatmas(state.sessions) }
        if (runs.isNotEmpty()) {
            app.wird.ui.components.SectionHeader("ختماتك", "${runs.size}", numeric = true)
            runs.asReversed().forEachIndexed { i, r ->
                app.wird.ui.components.ListRow(minHeight = 56.dp) {
                    Column(Modifier.weight(1f)) {
                        Text("الختمة ${runs.size - i}", style = WirdType.body, color = c.ink)
                        Text(
                            "من ${Fmt.date(java.time.LocalDate.parse(r.start))} إلى ${Fmt.date(java.time.LocalDate.parse(r.end))}",
                            style = WirdType.small,
                            color = c.muted,
                        )
                    }
                    Text("${r.days} ${Fmt.days(r.days)}", style = WirdType.value, color = c.ink)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

/** شبكة 604 مربعًا، عشرون في كل سطر، تمتلئ بحركة متتابعة عند الظهور. */
@Composable
private fun PageGrid(last: Int, today: Set<Int>) {
    val c = Wird.colors
    val reduced = Wird.reducedMotion
    val reveal = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!reduced) reveal.animateTo(1f, androidx.compose.animation.core.tween(900, easing = WirdEase))
    }
    val rows = (Mushaf.TOTAL + Mushaf.PAGES_PER_ROW - 1) / Mushaf.PAGES_PER_ROW
    Canvas(
        Modifier
            .padding(horizontal = Gutter)
            .fillMaxWidth()
            .aspectRatio(Mushaf.PAGES_PER_ROW.toFloat() / rows)
            .semantics { contentDescription = "$last صفحة مقروءة من ${Mushaf.TOTAL}" },
    ) {
        val gap = 3.dp.toPx()
        val cell = (size.width - gap * (Mushaf.PAGES_PER_ROW - 1)) / Mushaf.PAGES_PER_ROW
        val radius = CornerRadius(2.5.dp.toPx())
        val stroke = Stroke(1.dp.toPx())
        val shown = (reveal.value * Mushaf.TOTAL).roundToInt()
        for (p in 1..Mushaf.TOTAL) {
            val i = p - 1
            val col = i % Mushaf.PAGES_PER_ROW
            val row = i / Mushaf.PAGES_PER_ROW
            // الصفحة الأولى في أقصى اليمين مع اتجاه القراءة
            val x = size.width - (col + 1) * cell - col * gap
            val y = row * (cell + gap)
            val tl = Offset(x, y)
            val sz = Size(cell, cell)
            val filled = p <= shown
            when {
                filled && p in today -> drawRoundRect(c.accent, tl, sz, radius)
                filled && p <= last -> drawRoundRect(c.ink, tl, sz, radius)
                else -> drawRoundRect(c.faint, tl, sz, radius, style = stroke)
            }
        }
    }
}

@Composable
private fun Legend(color: Color, label: String) {
    val c = Wird.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(11.dp)
                .background(color)
                .border(1.dp, if (color == Color.Transparent) c.faint else color),
        )
        Spacer(Modifier.width(6.dp))
        Text(label, style = WirdType.small, color = c.muted)
    }
}
