package app.wird.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.wird.domain.Fmt
import app.wird.domain.IsgDay
import app.wird.domain.Istighfar
import app.wird.ui.WirdState
import app.wird.ui.components.Gutter
import app.wird.ui.components.Hairline
import app.wird.ui.components.Note
import app.wird.ui.components.SectionHeader
import app.wird.ui.components.Shamsa
import app.wird.ui.components.fixedScale
import app.wird.ui.theme.Alexandria
import app.wird.ui.theme.Wird
import app.wird.ui.theme.WirdType
import java.time.LocalDate
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput

// تقارير الاستغفار ورسومها.

/**
 * التقارير: اليوم في شمسة كبيرة، ثم الأسبوع بشمساته، ثم ما طال.
 * كل قسم يظهر حين يصير له معنى: لا أصفار متراصّة في اليوم الأول.
 */
@Composable
internal fun ReportsPage(state: WirdState, onClose: () -> Unit) {
    val c = Wird.colors
    val s = state.isgSettings
    val all = remember(state.dhikr, state.isg) { state.isgDays }
    val today = state.today
    val week = Istighfar.report(all, today.minusDays(6), today)
    val month = Istighfar.report(all, today.minusDays(29), today)
    val start = state.isgStart
    val met = remember(all) { all.filter { it.met }.map { it.key }.toSet() }
    val active = remember(all) { all.filter { it.count > 0 } }
    val oldest = active.minOfOrNull { it.key }?.let(Fmt::parseKey)
    val age = oldest?.let { java.time.temporal.ChronoUnit.DAYS.between(it, today).toInt() + 1 } ?: 0

    Page("التقارير", onClose) {
        TodayPanel(state)
        if (active.isEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(
                "أول جلسة ترسم أول شمسة هنا",
                style = WirdType.section.copy(fontSize = 22.sp, lineHeight = 32.sp), color = c.ink,
                modifier = Modifier.padding(horizontal = Gutter, vertical = 8.dp),
            )
            Text(
                "يظهر الأسبوع مع أول يوم، والشهر بعد أسبوع، ومعهما خط الاستغفار كله منذ البداية.",
                style = WirdType.bodyRegular, color = c.muted, modifier = Modifier.padding(horizontal = Gutter),
            )
        } else {
            SectionHeader("الأسبوع", "${week.metDays} من 7 اكتملت")
            WeekShamsas(all, today, s.goal)
            IsgStats(
                listOf(
                    Istighfar.num(week.total) to "استغفار",
                    Istighfar.num(week.total / age.coerceIn(1, 7)) to "متوسط اليوم",
                    Istighfar.durationShort(week.avgSeconds) to "متوسط الوقت",
                ),
            )
            SectionHeader("آخر 14 يومًا", "المس يومًا")
            DailyBars(all, today, s.goal)
            if (age > 7) {
                val span = age.coerceAtMost(30)
                SectionHeader("الشهر")
                IsgStats(
                    listOf(
                        "${month.metDays}" to "أيام الهدف من $span",
                        Istighfar.num(month.total) to "استغفار",
                        Istighfar.num(month.total / span) to "متوسط اليوم",
                    ),
                )
            }
            SectionHeader("منذ البداية")
            IsgStats(
                listOf(
                    Istighfar.num(state.isgTotal) to "الإجمالي",
                    "${Istighfar.streak(met, today)}" to "أيام متتالية الآن",
                    "${Istighfar.longest(met)}" to "أطول مواظبة",
                ),
            )
            CumulativeLine(all, s.target)
        }

        if (start != null) {
            listOf(1, 2).forEach { ph ->
                val first = (ph - 1) * Istighfar.PHASE
                // المرحلة الثانية تمتد إلى آخر المشروع، ولو زادت أيامه على المئتين
                val lastDay = if (ph == 1) minOf(Istighfar.PHASE, s.days) else s.days
                val from = start.plusDays(first.toLong())
                val to = start.plusDays((lastDay - 1).toLong())
                if (from <= today && lastDay > first) {
                    val r = Istighfar.report(all, from, minOf(to, today))
                    SectionHeader(
                        if (ph == 1) "المرحلة الأولى: تأسيس العادة" else "المرحلة الثانية: تثبيت العادة",
                        if (today > to) "اكتملت" else "حتى الآن",
                    )
                    IsgStats(
                        listOf(
                            Istighfar.num(r.total) to "استغفار",
                            "${r.metDays}" to "أيام اكتمل فيها الورد",
                            "${r.longest}" to "أطول مواظبة",
                        ),
                    )
                }
            }
        }

        SectionHeader("المحطات")
        val reached = remember(all) { Istighfar.reached(all) }
        Istighfar.MILESTONES.forEach { m ->
            val on = reached[m.count]
            Column(Modifier.padding(horizontal = Gutter)) {
                Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                    Shamsa(size = 40.dp, muted = on == null)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(m.title, style = WirdType.body, color = if (on != null) c.ink else c.muted)
                        Text(Istighfar.num(m.count), style = WirdType.small.copy(fontFamily = Alexandria), color = c.muted)
                    }
                    Text(on?.let { k -> Fmt.parseKey(k)?.let(Fmt::date) ?: k } ?: "لم تُبلغ بعد", style = WirdType.small, color = c.muted)
                }
                Hairline()
            }
        }
        Note("مؤشر المواظبة لتنظيم وقتك فقط، ولا يقيس صلاح أحد ولا قربه من الله. لا عقوبة على يوم فاتك.")
    }
}

/** اليوم: لوح حبر فيه شمسة تكتمل مع الورد، والعدد الكبير بجانبها. */
@Composable
private fun TodayPanel(state: WirdState) {
    val d = state.isgToday
    val goal = state.isgSettings.goal
    val p = if (goal > 0) (d.count.toFloat() / goal).coerceIn(0f, 1f) else 0f
    Row(
        Modifier
            .padding(horizontal = Gutter)
            .padding(top = 14.dp)
            .fillMaxWidth()
            .background(INK_FIELD)
            .border(1.dp, Color(0xFFC9992F))
            .padding(18.dp)
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Shamsa(size = 124.dp, progress = p, plate = true, plateRadius = 46f) {
            Text(
                "${(p * 100).toInt()}٪", style = WirdType.statSmall.copy(fontSize = 21.sp, lineHeight = 26.sp).fixedScale(),
                color = INK_FIELD, maxLines = 1,
            )
        }
        Column(Modifier.weight(1f)) {
            Text("اليوم", style = WirdType.label, color = Color(0xFFE8C77A))
            Text(
                Istighfar.num(d.count), style = WirdType.stat.copy(fontSize = if (d.count > 9_999) 36.sp else 44.sp, lineHeight = 50.sp).fixedScale(),
                color = VELLUM, maxLines = 1,
            )
            Text(
                when {
                    goal <= 0 -> "استغفار"
                    d.count >= goal -> "اكتمل وردك" + (if (d.extra > 0) "، وزيادة ${Istighfar.num(d.extra)}" else "")
                    else -> "من ${Istighfar.num(goal)}، بقي ${Istighfar.num(goal - d.count)}"
                },
                style = WirdType.label, color = Color(0xFFCFC6AE),
            )
            if (d.seconds > 0) Text(Istighfar.duration(d.seconds), style = WirdType.small, color = Color(0xFFCFC6AE))
        }
    }
}

/** سبعة أيام، لكل يوم شمسة يمتلئ طوقها بقدر ورده. اليوم الفارغ شمسة هادئة. */
@Composable
internal fun WeekShamsas(all: List<IsgDay>, today: LocalDate, goal: Int) {
    val c = Wird.colors
    val map = remember(all) { all.associateBy { it.key } }
    Row(
        Modifier
            .padding(horizontal = Gutter, vertical = 10.dp)
            .fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        (6 downTo 0).forEach { i ->
            val d = today.minusDays(i.toLong())
            val day = map[Fmt.key(d)]
            val n = day?.count ?: 0
            val g = day?.goal?.takeIf { it > 0 } ?: goal
            val p = if (day?.met == true) 1f else if (g > 0) (n.toFloat() / g).coerceIn(0f, 1f) else 0f
            Column(
                Modifier
                    .weight(1f)
                    .semantics(mergeDescendants = true) { contentDescription = "${Fmt.date(d)}: ${Istighfar.num(n)}" },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Shamsa(size = 42.dp, progress = p, muted = n == 0)
                Spacer(Modifier.height(4.dp))
                Text(
                    Fmt.shortDay(d),
                    style = WirdType.small.copy(fontSize = 11.sp, fontWeight = if (i == 0) FontWeight.Bold else FontWeight.Normal).fixedScale(),
                    color = if (i == 0) c.accent else c.muted, maxLines = 1, softWrap = false,
                )
            }
        }
    }
}

/** أعمدة آخر أربعة عشر يومًا، وخط الهدف مسمّى. لمس العمود يقول يومه وعدده. */
@Composable
internal fun DailyBars(all: List<IsgDay>, today: LocalDate, goal: Int) {
    val c = Wird.colors
    val map = remember(all) { all.associateBy { it.key } }
    val dates = (13 downTo 0).map { today.minusDays(it.toLong()) }
    val days = dates.map { map[Fmt.key(it)] }
    val values = days.map { it?.count ?: 0 }
    val peak = values.maxOrNull() ?: 0
    if (peak == 0) {
        Note("لا استغفار مسجّل في آخر 14 يومًا. أول جلسة ترسم أول عمود.")
        return
    }
    var pick by remember(today) { mutableIntStateOf(13) }
    // هدف بعيد لا يسحق الأعمدة: خطّه يُرسم حين يقترب المسجّل منه
    val showGoal = goal in 1..(peak * 4)
    val top = (maxOf(peak, if (showGoal) goal else 0) * 1.06f)
    Column(Modifier.padding(horizontal = Gutter, vertical = 10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Text(Istighfar.num(values[pick]), style = WirdType.statSmall.copy(fontSize = 30.sp, lineHeight = 36.sp).fixedScale(), color = c.ink)
            Spacer(Modifier.width(10.dp))
            Text(
                if (pick == 13) "اليوم" else Fmt.date(dates[pick]), style = WirdType.label, color = c.muted,
                modifier = Modifier.weight(1f).padding(bottom = 6.dp),
            )
            if (goal > 0) Text("هدفك ${Istighfar.num(goal)}", style = WirdType.label, color = c.muted, modifier = Modifier.padding(bottom = 6.dp))
        }
        Spacer(Modifier.height(8.dp))
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(150.dp)
                .pointerInput(today) {
                    detectTapGestures { o -> pick = ((size.width - o.x) / size.width * 14).toInt().coerceIn(0, 13) }
                }
                .semantics { contentDescription = "الاستغفار في آخر 14 يومًا، أعلاها ${Istighfar.num(peak)}" },
        ) {
            val cell = size.width / values.size
            val w = cell * 0.72f
            values.forEachIndexed { i, v ->
                // الأحدث على اليسار في الواجهة العربية
                val x = size.width - (i + 1) * cell + (cell - w) / 2
                if (i == pick) drawRect(c.ink.copy(alpha = 0.06f), Offset(x - (cell - w) / 2, 0f), Size(cell, size.height))
                val h = maxOf(size.height * (v / top), 3.dp.toPx())
                drawRect(
                    when {
                        v == 0 -> c.line
                        days[i]?.met == true -> c.ink
                        else -> c.accent
                    },
                    topLeft = Offset(x, size.height - h),
                    size = Size(w, h),
                )
            }
            if (showGoal) {
                val gy = size.height * (1f - goal / top)
                drawLine(
                    c.gold, Offset(0f, gy), Offset(size.width, gy), 1.5.dp.toPx(), StrokeCap.Butt,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth()) {
            dates.forEachIndexed { i, d ->
                Text(
                    "${d.dayOfMonth}",
                    style = WirdType.small.copy(fontSize = 10.sp, fontFamily = Alexandria, fontWeight = if (i == pick) FontWeight.Bold else FontWeight.Normal).fixedScale(),
                    color = if (i == pick) c.ink else c.muted, textAlign = TextAlign.Center, maxLines = 1, softWrap = false,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** الاستغفار التراكمي. يحتاج يومين على الأقل حتى يكون خطًا. */
@Composable
internal fun CumulativeLine(all: List<IsgDay>, target: Int) {
    val c = Wird.colors
    val pts = remember(all) {
        var run = 0L
        all.sortedBy { it.key }.dropWhile { it.count == 0 }.map { run += it.count; run }
    }
    if (pts.isEmpty()) return
    val top = maxOf(pts.last(), 1L).toFloat()
    Column(Modifier.padding(horizontal = Gutter, vertical = 12.dp)) {
        if (pts.size >= 2) {
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .semantics { contentDescription = "الاستغفار التراكمي" },
            ) {
                val dot = 4.5.dp.toPx()
                val path = Path()
                pts.forEachIndexed { i, v ->
                    val x = size.width - (size.width - dot) * i / (pts.size - 1)
                    val y = dot + (size.height - dot) * (1f - v / top)
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawLine(c.line, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
                val fill = Path().apply {
                    addPath(path)
                    lineTo(dot, size.height)
                    lineTo(size.width, size.height)
                    close()
                }
                drawPath(fill, Brush.verticalGradient(listOf(c.accent.copy(alpha = 0.22f), Color.Transparent)))
                drawPath(path, c.accent, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
                drawCircle(c.accent, dot, Offset(dot, dot))
            }
            Spacer(Modifier.height(6.dp))
        }
        Text(
            "${Istighfar.num(pts.last())} من ${Istighfar.num(target)} · ${"%.1f".format(java.util.Locale.US, pts.last() * 100.0 / maxOf(target, 1))}٪",
            style = WirdType.small.copy(fontFamily = Alexandria),
            color = c.muted,
        )
    }
}
