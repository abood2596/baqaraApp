package app.wird.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.wird.domain.Ahd
import app.wird.domain.AhdItem
import app.wird.domain.AhdLink
import app.wird.domain.AhdPeriod
import app.wird.domain.AhdStatus
import app.wird.domain.Dhikr
import app.wird.domain.Fmt
import app.wird.domain.Habit
import app.wird.domain.Journey
import app.wird.ui.WirdState
import app.wird.ui.components.FoldBody
import app.wird.ui.components.FoldHeader
import app.wird.ui.components.rememberFold
import app.wird.ui.components.CheckSquare
import app.wird.ui.components.Gutter
import app.wird.ui.components.Hairline
import app.wird.ui.components.Note
import app.wird.ui.components.SectionHeader
import app.wird.ui.components.StrikeText
import app.wird.ui.components.press
import app.wird.ui.theme.Wird
import app.wird.ui.theme.WirdType

/** أفعال قسم العهد، مفصولة عن ViewModel لتسهيل الاختبار. */
class AhdActions(
    val setDhikr: (String, Int) -> Unit,
    val toggleHabit: (Habit) -> Unit,
    val openDhikr: () -> Unit,
    val openSession: () -> Unit,
    val hasHabit: (Habit) -> Boolean = { false },
)

/** اسم قصير للبند في سطر «ما بقي». */
private fun AhdItem.shortTitle(): String =
    (link as? AhdLink.OfHabit)?.habit?.short ?: title

/**
 * «وِرد اليوم»: منذ 1.8.0 قائمة واحدة تجمع عبادات الوِرد وبنود العهد، مقسومة على فترات الصلاة.
 * الفترة الحالية مفتوحة والباقي مطوي، وكل عبادة تظهر مرة واحدة.
 */
@Composable
fun AhdSection(state: WirdState, actions: AhdActions) {
    val c = Wird.colors
    val dhikr = state.dhikrToday
    val day = state.days[state.todayKey]
    val minimum = Ahd.minimumOn(dhikr)
    val items = if (minimum) Ahd.MINIMUM else Ahd.plan(state.friday)
    val done = items.count { Ahd.done(it, day, dhikr) }
    val status = Ahd.status(day, dhikr)
    val left = items.filterNot { Ahd.done(it, day, dhikr) }

    var open by rememberFold("today_wird")
    FoldHeader("وِرد اليوم", "$done من ${items.size}", open, onToggle = { open = !open })
    FoldBody(open) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = Gutter),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                when {
                    left.isEmpty() && minimum -> Ahd.DONE_MIN
                    left.isEmpty() -> "أتممتَ يومك كاملًا، تقبّل الله منك."
                    status == AhdStatus.FULL -> "أتممتَ العهد، وبقي من وِردك: " + left.joinToString("، ") { it.shortTitle() }
                    status == AhdStatus.MIN -> Ahd.DONE_MIN
                    done == 0 && missedYesterday(state) -> Ahd.WELCOME_BACK
                    done == 0 -> Ahd.NOT_STARTED
                    else -> Ahd.streak(state.days, state.dhikr, state.today).let { n ->
                        if (n == 0) "بدأت، أكمل ما تقدر عليه" else "${Fmt.dayCount(n)} على العهد"
                    }
                },
                style = WirdType.small,
                color = if (status == AhdStatus.FULL || status == AhdStatus.MIN) c.ink else c.muted,
                modifier = Modifier.weight(1f),
            )
            Box(
                Modifier
                    .heightIn(min = 36.dp)
                    .border(1.dp, if (minimum) c.gold else c.line)
                    .background(if (minimum) c.gold.copy(alpha = 0.12f) else c.paper.copy(alpha = 0f))
                    .press(haptic = true, role = Role.Switch, label = "وضع الحد الأدنى") {
                        actions.setDhikr(Ahd.MIN_FLAG, if (minimum) 0 else 1)
                    }
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (minimum) "رجوع للقائمة كاملة" else "يوم صعب؟ الحد الأدنى",
                    style = WirdType.label,
                    color = if (minimum) c.gold else c.ink,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Progress(done.toFloat() / items.size)

        if (minimum) {
            Spacer(Modifier.height(12.dp))
            Column(
                Modifier
                    .padding(horizontal = Gutter)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(Ahd.INTRO_MIN, style = WirdType.note, color = c.ink, textAlign = TextAlign.Center)
                Text(
                    "﴿${Ahd.MIN_AYAH}﴾",
                    style = WirdType.quran.copy(fontSize = 20.sp, lineHeight = 34.sp),
                    color = c.gold,
                    textAlign = TextAlign.Center,
                )
                Text(Ahd.MIN_AYAH_SOURCE, style = WirdType.small, color = c.muted)
            }
            Spacer(Modifier.height(6.dp))
            Ahd.MINIMUM.forEach { AhdRow(it, Ahd.done(it, day, dhikr), actions) }
        } else {
            val now = AhdPeriod.at(state.now.hour * 60 + state.now.minute, state.times)
            AhdPeriod.entries.forEach { p ->
                PeriodBlock(p, p == now, state, actions)
            }
            val station = Journey.pending(Journey.reachedPage(state.days, state.settings.lastPage), state.dhikr)
            if (station != null) {
                Spacer(Modifier.height(14.dp))
                StationCard(station, done = false) { actions.setDhikr(station.id, if (it) 1 else 0) }
            }
        }
        MoodRow(dhikr[Ahd.MOOD] ?: 0) { actions.setDhikr(Ahd.MOOD, it) }
    }
}

private fun missedYesterday(state: WirdState): Boolean {
    val y = Fmt.key(state.today.minusDays(1))
    val s = Ahd.status(state.days[y], state.dhikr[y] ?: emptyMap())
    // لا نرحّب بالعودة إلا لمن بدأ العهد من قبل
    return s == AhdStatus.NONE && state.dhikr.keys.any { it < state.todayKey }
}

@Composable
private fun PeriodBlock(p: AhdPeriod, current: Boolean, state: WirdState, actions: AhdActions) {
    val c = Wird.colors
    val dhikr = state.dhikrToday
    val day = state.days[state.todayKey]
    val items = Ahd.itemsOf(p, state.friday)
    val done = items.count { Ahd.done(it, day, dhikr) }
    var open by rememberSaveable(p, current) { mutableStateOf(current) }
    Spacer(Modifier.height(10.dp))
    Hairline(Modifier.padding(horizontal = Gutter))
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .press(label = p.title) { open = !open }
            .padding(horizontal = Gutter),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (current) {
            Box(
                Modifier
                    .size(7.dp)
                    .background(c.accent, CircleShape),
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            p.title,
            style = WirdType.label.copy(fontWeight = if (current) FontWeight.Bold else FontWeight.Medium),
            color = c.ink,
            modifier = Modifier.weight(1f),
        )
        Text(
            if (done == items.size) "تمّ ✓" else "$done من ${items.size}",
            style = WirdType.small,
            color = if (done == items.size) c.ink else c.muted,
        )
        Spacer(Modifier.width(8.dp))
        Text(if (open) "▴" else "▾", style = WirdType.small, color = c.muted)
    }
    if (open) {
        items.forEach { AhdRow(it, Ahd.done(it, day, dhikr), actions) }
        if (p == AhdPeriod.DAY) Note(Ahd.ON_THE_WAY)
        if (p == AhdPeriod.EVENING) {
            Spacer(Modifier.height(8.dp))
            AxisCard(state)
        }
    }
}

@Composable
private fun AhdRow(item: AhdItem, done: Boolean, actions: AhdActions) {
    val c = Wird.colors
    var show by rememberSaveable(item.id) { mutableStateOf(false) }
    val link = item.link
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = Gutter),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .semantics { stateDescription = if (done) "تمّ" else "لم يتم" }
                .press(haptic = true, role = Role.Checkbox, label = item.title) {
                    when (link) {
                        AhdLink.Own -> actions.setDhikr(item.id, if (done) 0 else 1)
                        is AhdLink.OfHabit -> {
                            // بند العشاء القديم في العهد يُمسح مع العبادة، فلا يبقى مؤشّرًا بعد إلغائه
                            if (done && link.legacy != null) actions.setDhikr(link.legacy, 0)
                            if (!done || actions.hasHabit(link.habit)) actions.toggleHabit(link.habit)
                        }
                        AhdLink.Istighfar -> actions.openDhikr()
                        AhdLink.Reading -> actions.openSession()
                        AhdLink.Sayyid -> actions.setDhikr(Dhikr.SAYYID.id, if (done) 0 else 1)
                    }
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                StrikeText(item.title, done = done, style = WirdType.body)
                if (item.hint != null) Text(item.hint, style = WirdType.small, color = c.muted)
            }
            if (item.text != null || item.source != null) {
                Box(
                    Modifier
                        .size(40.dp)
                        .press(label = "النص والمصدر") { show = !show },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(if (show) "−" else "نص", style = WirdType.small, color = c.accent)
                }
            }
            when (link) {
                AhdLink.Istighfar, AhdLink.Reading -> if (done) CheckSquare(true) else Text("←", style = WirdType.value, color = c.accent)
                else -> CheckSquare(done)
            }
        }
        if (show) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(c.gold.copy(alpha = 0.08f))
                    .border(1.dp, c.gold.copy(alpha = 0.4f))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                if (item.text != null) {
                    Text(
                        if (item.quran) "﴿${item.text}﴾" else item.text,
                        style = WirdType.quran.copy(fontSize = 18.sp, lineHeight = 32.sp),
                        color = c.ink,
                    )
                }
                if (item.source != null) Text(item.source, style = WirdType.small, color = c.muted)
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun MoodRow(mood: Int, onSet: (Int) -> Unit) {
    val c = Wird.colors
    Spacer(Modifier.height(14.dp))
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = Gutter),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("كيف كان يومك؟", style = WirdType.small, color = c.muted, modifier = Modifier.weight(1f))
        Ahd.MOODS.forEachIndexed { i, m ->
            val on = mood == i + 1
            Box(
                Modifier
                    .heightIn(min = 36.dp)
                    .border(1.dp, if (on) c.ink else c.line)
                    .background(if (on) c.ink else c.paper.copy(alpha = 0f))
                    .press(haptic = true, label = m) { onSet(if (on) 0 else i + 1) }
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(m, style = WirdType.label, color = if (on) c.paper else c.ink)
            }
        }
    }
}

@Composable
private fun Progress(fraction: Float) {
    val c = Wird.colors
    Box(
        Modifier
            .padding(horizontal = Gutter)
            .fillMaxWidth()
            .height(3.dp)
            .background(c.line),
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .height(3.dp)
                .background(c.accent),
        )
    }
}

/** سجل آخر 30 يومًا بنفس لغة شبكة الختمة: ممتلئ للعهد الكامل، إطار عريض للحد الأدنى، وفارغ بلا لوم. اليوم بإطار برتقالي. */
@Composable
fun AhdLog(state: WirdState) {
    val c = Wird.colors
    val days = (29 downTo 0).map { state.today.minusDays(it.toLong()) }
    val statuses = days.map { d ->
        val k = Fmt.key(d)
        Triple(d, Ahd.status(state.days[k], state.dhikr[k] ?: emptyMap()), state.dhikr[k]?.get(Ahd.MOOD) ?: 0)
    }
    val full = statuses.count { it.second == AhdStatus.FULL }
    val min = statuses.count { it.second == AhdStatus.MIN }

    SectionHeader("سجل العهد", "آخر 30 يومًا")
    Column(Modifier.padding(horizontal = Gutter), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        statuses.chunked(10).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { (d, s, mood) ->
                    Box(
                        Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .then(
                                when {
                                    s == AhdStatus.FULL -> Modifier.background(c.ink)
                                    d == state.today -> Modifier.border(2.dp, c.accent)
                                    s == AhdStatus.MIN -> Modifier.border(2.dp, c.ink)
                                    s == AhdStatus.STARTED -> Modifier.border(1.dp, c.faint)
                                    else -> Modifier.border(1.dp, c.line)
                                }.then(if (s == AhdStatus.FULL && d == state.today) Modifier.border(2.dp, c.accent) else Modifier),
                            )
                            .semantics { stateDescription = Fmt.date(d) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                "${d.dayOfMonth}",
                                style = WirdType.small.copy(fontSize = 10.sp, lineHeight = 12.sp),
                                color = if (s == AhdStatus.FULL) c.paper else c.muted,
                            )
                            if (mood > 0) {
                                Box(
                                    Modifier
                                        .size(4.dp)
                                        .background(if (s == AhdStatus.FULL) c.paper else c.ink.copy(alpha = 1f - (mood - 1) * 0.3f), CircleShape),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    Spacer(Modifier.height(10.dp))
    Text(
        "حصاد 30 يومًا: العهد كاملًا $full، والحد الأدنى $min، والاستغفار ${state.istighfarMonth}، ومحطات الرحلة التي تأملتها ${Journey.contemplatedCount(state.dhikr)} من ${Journey.STATIONS.size}.",
        style = WirdType.small,
        color = c.muted,
        modifier = Modifier.padding(horizontal = Gutter),
    )
}
