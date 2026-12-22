package app.wird.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.wird.domain.Fmt
import app.wird.domain.Habit
import app.wird.domain.Mushaf
import app.wird.domain.Stats
import app.wird.ui.ScreenInsets
import app.wird.ui.WirdState
import app.wird.ui.components.GiantNumber
import app.wird.ui.components.FoldBody
import app.wird.ui.components.FoldHeader
import app.wird.ui.components.rememberFold
import app.wird.ui.components.Gutter
import app.wird.ui.components.Hairline
import app.wird.ui.components.Kicker
import app.wird.ui.components.ListRow
import app.wird.ui.components.Note
import app.wird.ui.components.Quote
import app.wird.ui.components.SectionHeader
import app.wird.ui.components.Stat
import app.wird.ui.components.StatsRow
import app.wird.ui.components.press
import app.wird.ui.theme.Alexandria
import app.wird.ui.theme.Wird
import app.wird.ui.theme.WirdEase
import app.wird.ui.theme.WirdType
import kotlin.math.roundToInt

private const val SPAN = 14

/** الأثر: قراءات البقرة يومًا بيوم، وثبات العبادات عبر الأيام. */
@Composable
fun TraceScreen(
    state: WirdState,
    insets: ScreenInsets,
    onToggle: (java.time.LocalDate, Habit) -> Unit = { _, _ -> },
    onEditDay: (java.time.LocalDate, Int, Set<Habit>) -> Unit = { _, _, _ -> },
    onIstighfar: () -> Unit = {},
    pastDays: Boolean = false,
) {
    val c = Wird.colors
    val since = state.sinceStart
    val bTotal = since.sumOf { it.baqara }
    val kTotal = state.sessions.filter { s -> state.startKey.let { it == null || s.day >= it } }.sumOf { it.pages }
    val days = Stats.lastDays(state.today, SPAN)
    val counts = days.map { state.days[Fmt.key(it)]?.baqara ?: 0 }
    val best = (since.maxOfOrNull { it.baqara } ?: 0)
    var editing by remember { mutableStateOf<java.time.LocalDate?>(null) }
    var showAll by remember { mutableStateOf(false) }

    val total = state.baqaraTotal
    val pagesAll = total * Mushaf.BAQARA + kTotal

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(top = insets.top, bottom = insets.bottom),
    ) {
        // منذ 1.9.0: «الأثر» و«الحساب» صفحة واحدة، والرقم الكبير مرة واحدة
        Spacer(Modifier.height(20.dp))
        Kicker("مجموع سور البقرة التي قرأتَها", Fmt.date(state.today))
        Spacer(Modifier.height(6.dp))
        GiantNumber(total)
        Note("$pagesAll صفحة إجمالًا مع الختمة · تعادل نحو ${(pagesAll + 10) / 20} جزءًا")
        NextMilestone(total)
        Spacer(Modifier.height(10.dp))
        StreakCard(Stats.streak(state.days, state.today), Stats.bestStreak(state.days))
        Spacer(Modifier.height(18.dp))
        StatsRow(
            listOf(
                Stat(Stats.baqaraIn(state.days, state.today, 7).toString(), "بقرة في آخر 7 أيام"),
                Stat(Stats.baqaraIn(state.days, state.today, 30).toString(), "بقرة في آخر 30 يومًا"),
                Stat(best.toString(), "أكثر قراءات في يوم واحد"),
            ),
        )

        // الاستغفار جزء من أثرك
        Spacer(Modifier.height(12.dp))
        IstighfarAtharRow(state, onIstighfar)

        AhdLog(state)

        SectionHeader("البقرة يومًا بيوم", "آخر $SPAN يومًا")
        Spacer(Modifier.height(14.dp))
        BaqaraBars(days.map { it == state.today }, counts, days.map { Fmt.shortDay(it) }) { i -> editing = days[i] }

        BaqaraTimes(state)

        var ledgerOpen by rememberFold("athar_ledger", default = false)
        FoldHeader("حساب اليوم بالصفحات", "${state.ledger.total} ص", ledgerOpen, onToggle = { ledgerOpen = !ledgerOpen })
        FoldBody(ledgerOpen) { LedgerToday(state) }

        SectionHeader("ثبات العبادات", "آخر $SPAN يومًا")
        val tracked = listOf(Habit.FAJR, Habit.DUHA, Habit.ISHA, Habit.QIYAM, Habit.MULK)
        tracked.forEach { h ->
            val marks = days.map { state.days[Fmt.key(it)]?.has(h) == true }
            ConsistencyRow(h.short, marks) { i -> onToggle(days[i], h) }
        }
        Note("كل مربع يوم، والأحدث في أقصى اليسار. اضغط على مربع لتسجيل عبادة فاتك تسجيلها في يومها أو إلغائها.")

        var logOpen by rememberFold("athar_days", default = false)
        // من «سجّل أيامًا سابقة» في اليوم: السجل يُفتح مباشرة
        androidx.compose.runtime.LaunchedEffect(pastDays) { if (pastDays) logOpen = true }
        FoldHeader("سجلّ الأيام", "اضغط على يوم لتعديله", logOpen, onToggle = { logOpen = !logOpen })
        FoldBody(logOpen) {
            val log = days.reversed().let { if (showAll) it else it.take(8) }
            log.forEach { d -> DayLogRow(d, d == state.today, state.days[Fmt.key(d)]) { editing = d } }
            if (!showAll) {
                ListRow(onClick = { showAll = true }, minHeight = 48.dp) {
                    Text("أيام أقدم", style = WirdType.label, color = c.muted, modifier = Modifier.weight(1f))
                    Text("↓", style = WirdType.label, color = c.muted)
                }
            }
            Note("نسيت أن تسجّل أيامًا سابقة، أو كانت مكتوبة في دفتر؟ اضغط على اليوم وأدخل عدد قراءات البقرة وما أدّيته من العبادات.")
        }

        Milestones(total)

        if (since.isEmpty() && state.sessions.isEmpty()) {
            Note("سيظهر أثرك هنا بعد أول يوم تسجّل فيه وِردك.")
        }

        editing?.let { d ->
            DayEditor(
                date = d,
                isToday = d == state.today,
                day = state.days[Fmt.key(d)],
                onDismiss = { editing = null },
                onSave = { b, h ->
                    onEditDay(d, b, h)
                    editing = null
                },
            )
        }

        Spacer(Modifier.height(26.dp))
        Quote("«يأتي القرآن يوم القيامة شفيعًا لأصحابه»", "رواه مسلم")
        Spacer(Modifier.height(12.dp))
    }
}

/** أعمدة بسيطة: عدد قراءات البقرة لكل يوم. */
@Composable
private fun BaqaraBars(isToday: List<Boolean>, counts: List<Int>, labels: List<String>, onTap: (Int) -> Unit = {}) {
    val c = Wird.colors
    val reduced = Wird.reducedMotion
    val max = counts.maxOrNull()?.coerceAtLeast(1) ?: 1
    val grow = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) { if (!reduced) grow.animateTo(1f, tween(700, easing = WirdEase)) }

    Column(Modifier.padding(horizontal = Gutter)) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(132.dp)
                .semantics { contentDescription = "قراءات البقرة في آخر $SPAN يومًا: ${counts.sum()}" },
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            counts.forEachIndexed { i, n ->
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .press(label = "${labels[i]}: $n") { onTap(i) },
                    verticalArrangement = Arrangement.Bottom,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (n > 0) {
                        Text(
                            n.toString(),
                            style = WirdType.small.copy(fontFamily = Alexandria, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp),
                            color = if (isToday[i]) c.accent else c.ink,
                        )
                        Spacer(Modifier.height(4.dp))
                    }
                    val frac = (n.toFloat() / max) * grow.value
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height((100 * frac).dp.coerceAtLeast(if (n > 0) 4.dp else 1.dp))
                            .background(
                                when {
                                    n == 0 -> c.line
                                    isToday[i] -> c.accent
                                    else -> c.ink
                                },
                            ),
                    )
                }
            }
        }
        Hairline(thick = true)
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            labels.forEachIndexed { i, l ->
                Text(
                    if (isToday[i]) "اليوم" else l,
                    style = WirdType.small.copy(fontSize = 9.sp, lineHeight = 12.sp),
                    color = if (isToday[i]) c.ink else c.muted,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun ConsistencyRow(name: String, marks: List<Boolean>, onTap: (Int) -> Unit) {
    val c = Wird.colors
    val pct = (marks.count { it } * 100f / marks.size).roundToInt()
    Column(Modifier.padding(horizontal = Gutter)) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .semantics { contentDescription = "$name: $pct٪ من آخر $SPAN يومًا".replace('٪', '%') },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(name, style = WirdType.label, color = c.ink, modifier = Modifier.width(54.dp))
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                marks.forEachIndexed { i, on ->
                    val last = i == marks.lastIndex
                    Box(
                        Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .background(if (on) (if (last) c.accent else c.ink) else Color.Transparent)
                            .border(1.dp, if (on) (if (last) c.accent else c.ink) else c.faint)
                            .press(haptic = true, label = "$name، اليوم ${i + 1} من $SPAN") { onTap(i) },
                    )
                }
            }
            Text(
                "$pct%",
                style = WirdType.label.copy(fontFamily = Alexandria, fontWeight = FontWeight.SemiBold),
                color = c.ink,
                textAlign = TextAlign.End,
                modifier = Modifier.width(48.dp),
            )
        }
        Hairline()
    }
}

/** صف يوم في السجل: اسم اليوم وتاريخه، ومربعات العبادات، وعدد قراءات البقرة. */
@Composable
private fun DayLogRow(date: java.time.LocalDate, isToday: Boolean, day: app.wird.data.DayEntity?, onClick: () -> Unit) {
    val c = Wird.colors
    val tracked = Habit.entries.filter { it != Habit.KAHF || app.wird.domain.DayClock.isFriday(date) }
    val done = tracked.count { day?.has(it) == true }
    val b = day?.baqara ?: 0
    ListRow(onClick = onClick, minHeight = 62.dp) {
        Column(Modifier.weight(1f)) {
            Text(
                if (isToday) "اليوم" else Fmt.dayName(date),
                style = WirdType.body.copy(fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Medium),
                color = c.ink,
            )
            Text(
                Fmt.dayMonth(date) + if (day == null || day.isEmpty) " · لم يُسجَّل" else " · $done من ${tracked.size} عبادات",
                style = WirdType.small,
                color = c.muted,
            )
        }
        // مربع صغير لكل عبادة
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            tracked.forEach { h ->
                val on = day?.has(h) == true
                Box(
                    Modifier
                        .size(9.dp)
                        .background(if (on) (if (isToday) c.accent else c.ink) else Color.Transparent)
                        .border(1.dp, if (on) (if (isToday) c.accent else c.ink) else c.faint),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(44.dp)) {
            Text(
                b.toString(),
                style = WirdType.statSmall,
                color = when {
                    b == 0 -> c.muted
                    isToday -> c.accent
                    else -> c.ink
                },
            )
            Text("البقرة", style = WirdType.small.copy(fontSize = 10.sp), color = c.muted)
        }
    }
}

/** سطر الاستغفار في «الأثر»: المجموع منذ البداية، ويفتح التقارير. */
@Composable
private fun IstighfarAtharRow(state: WirdState, onClick: () -> Unit) {
    val c = Wird.colors
    ListRow(onClick = onClick, minHeight = 58.dp) {
        Column(Modifier.weight(1f)) {
            Text("الاستغفار", style = WirdType.body, color = c.ink)
            Text(
                "${app.wird.domain.Istighfar.num(state.isgTotal)} منذ البداية · التقارير",
                style = WirdType.small,
                color = c.muted,
            )
        }
        Text("←", style = WirdType.value, color = c.accent)
    }
}
