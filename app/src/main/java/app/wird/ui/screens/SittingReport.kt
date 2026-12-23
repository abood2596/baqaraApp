package app.wird.ui.screens

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.wird.data.ActEntity
import app.wird.domain.DayBook
import app.wird.domain.Fmt
import app.wird.domain.Istighfar
import app.wird.domain.Pace
import app.wird.domain.Sittings
import app.wird.domain.Trust
import app.wird.domain.hundreds
import app.wird.domain.perMinute
import app.wird.domain.trustOf
import app.wird.ui.WirdActions
import app.wird.ui.WirdState
import app.wird.ui.components.CallToAction
import app.wird.ui.components.Gutter
import app.wird.ui.components.Hairline
import app.wird.ui.components.LineButton
import app.wird.ui.components.Note
import app.wird.ui.components.SectionHeader
import app.wird.ui.components.fixedScale
import app.wird.ui.theme.Alexandria
import app.wird.ui.theme.Wird
import app.wird.ui.theme.WirdType
import kotlin.math.roundToInt

// نبض الاستغفار: ما تقوله الجلسة بعد أن تنتهي، لا أثناءها.

/** لقطات المراجعة تفتح التقرير مباشرة. */
internal var sittingStart: ActEntity? = null

/**
 * تقرير جلسة استغفار: بعد الخروج من المسبحة، أو حين تلمسها في صفحة يومها أو في السجل.
 * [vm] مع جلسة محفوظة: زر يصحّح عددها، فيتعدّل يومها معها.
 */
@Composable
internal fun SittingReport(a: ActEntity, state: WirdState, onClose: () -> Unit, vm: WirdActions? = null) {
    val c = Wird.colors
    val before = state.acts.filter { it.startAt < a.startAt }
    val own = Sittings.rate(before)
    val h = a.hundreds
    val now = a.day == state.todayKey
    val today = if (now) state.isgToday else Istighfar.day(a.day, state.dhikr[a.day], state.isgSettings.goal)
    var fixing by remember { mutableStateOf(false) }
    BackHandler(onBack = onClose)
    Column(Modifier.fillMaxSize().background(c.paper).statusBarsPadding()) {
        PageBar(if (a.slot >= 0) Istighfar.SLOTS[a.slot] else "العدّاد الحر", onClose) {
            Text(if (a.trustOf == Trust.PACED) "جلسة بالإيقاع" else "جلسة مقيسة", style = WirdType.small, color = c.muted)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Spacer(Modifier.height(24.dp))
            if (vm != null) {
                Text(
                    listOfNotNull(Fmt.parseKey(a.day)?.let(Fmt::date), "الساعة ${Fmt.clock(DayBook.minuteOf(a.startAt))}").joinToString("، "),
                    style = WirdType.label, color = c.muted, modifier = Modifier.padding(horizontal = Gutter),
                )
            }
            Text(
                Istighfar.num(a.amount),
                style = (if (a.amount >= 10_000) WirdType.shout.copy(fontSize = WirdType.shout.fontSize * 0.7f) else WirdType.shout).fixedScale(),
                color = c.ink, maxLines = 1, softWrap = false,
                modifier = Modifier.padding(horizontal = Gutter),
            )
            Spacer(Modifier.height(10.dp))
            Text(
                if (a.perMinute !in Pace.SLOWEST..Pace.FASTEST) Istighfar.duration(a.activeSec) else "${Istighfar.duration(a.activeSec)}، بمعدّل ${Pace.label(a.perMinute)} في الدقيقة",
                style = WirdType.title, color = c.ink, modifier = Modifier.padding(horizontal = Gutter),
            )
            val aside = listOfNotNull(
                own?.takeIf { a.trustOf == Trust.MEASURED }?.let { "عادتك ${Pace.label(it.perMinute)} من آخر ${Fmt.sessions(it.sittings)}." },
                if (a.trustOf == Trust.PACED) "قادتها النبضة، فلا تدخل في سرعتك." else null,
                if (a.pausedSec >= 60) "توقفت ${Istighfar.duration(a.pausedSec)}، ولم تُحسب." else null,
            ).joinToString(" ")
            if (aside.isNotEmpty()) {
                Text(aside, style = WirdType.label, color = c.muted, modifier = Modifier.padding(horizontal = Gutter, vertical = 4.dp))
            }
            if (h.size >= 2) {
                SectionHeader("نبض الجلسة", "ثواني كل مئة")
                Spacer(Modifier.height(14.dp))
                HundredBars(h)
                Sittings.pulseLine(h)?.let { Text(it, style = WirdType.body, color = c.ink, modifier = Modifier.padding(horizontal = Gutter, vertical = 12.dp)) }
            }
            SectionHeader(if (now) "وِرد اليوم" else "وِرد ذلك اليوم", "${Istighfar.num(today.count)} من ${Istighfar.num(today.goal)}", numeric = true)
            Column(Modifier.padding(horizontal = Gutter, vertical = 14.dp)) {
                Bar(if (today.goal > 0) today.count.toFloat() / today.goal else 0f, height = 6.dp)
            }
            val left = (today.goal - today.count).coerceAtLeast(0)
            val rate = Sittings.best(state.acts, state.isg)
            Note(
                when {
                    left == 0 -> if (now) Istighfar.DONE else "تمّ وِرده."
                    !now -> "بقي منه ${Istighfar.num(left)}."
                    rate != null -> "بقي ${Istighfar.num(left)}، نحو ${Istighfar.durationMinutes((left / rate).roundToInt().coerceAtLeast(1))} على سرعتك."
                    else -> "بقي ${Istighfar.num(left)}."
                },
            )
            if (vm != null) {
                LineButton("صحّح عدد الجلسة", Modifier.padding(horizontal = Gutter, vertical = 8.dp).fillMaxWidth(), minHeight = 48.dp) { fixing = true }
            }
            Spacer(Modifier.height(16.dp))
        }
        Hairline()
        Column(Modifier.navigationBarsPadding().padding(vertical = 12.dp)) {
            CallToAction("تمّ", "الجلسة محفوظة في سجلّك", onClick = onClose)
        }
    }
    if (fixing && vm != null) {
        NumberDialog(
            title = "عدد الجلسة",
            initial = a.amount,
            max = Istighfar.MAX_DAY,
            note = "يتغيّر عدد ذلك اليوم بالفرق نفسه، ووقتها يبقى. الصفر يحذفها.",
            onDismiss = { fixing = false },
        ) {
            fixing = false
            vm.fixAct(a, it)
        }
    }
}

/** عمود لكل مئة، الأولى يمينًا، طوله ثوانيها. */
@Composable
internal fun HundredBars(h: List<Int>) {
    val c = Wird.colors
    val top = h.max().coerceAtLeast(1) * 1.05f
    val slow = Sittings.slowAfter(h) ?: Int.MAX_VALUE
    Column(Modifier.padding(horizontal = Gutter)) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(96.dp)
                .semantics { contentDescription = "ثواني كل مئة: ${h.joinToString("، ")}" },
        ) {
            val gap = if (h.size > 24) 2.dp.toPx() else 5.dp.toPx()
            // لا تعرض عمودين عريضين حين تكون الجلسة قصيرة
            val w = minOf((size.width - gap * (h.size - 1)) / h.size, 34.dp.toPx())
            h.forEachIndexed { i, s ->
                val bh = size.height * (s / top)
                drawRoundRect(
                    if (i >= slow) c.gold else c.ink,
                    Offset(size.width - (i + 1) * w - i * gap, size.height - bh), Size(w, bh), CornerRadius(minOf(3.dp.toPx(), w / 2)),
                )
            }
        }
        Hairline(thick = true)
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("الأولى ${Istighfar.stopwatchShort(h.first())}", style = WirdType.small, color = c.muted)
            Text("الأخيرة ${Istighfar.stopwatchShort(h.last())}", style = WirdType.small, color = c.muted)
        }
    }
}

private object MovePrefs {
    private const val KEY = "isg_move_no"
    private fun p(c: Context) = c.getSharedPreferences("wird_ui", Context.MODE_PRIVATE)
    fun quiet(c: Context, today: java.time.LocalDate): Boolean =
        p(c).getString(KEY, null)?.let(Fmt::parseKey)?.isAfter(today.minusDays(14)) == true
    fun no(c: Context, today: java.time.LocalDate) = p(c).edit().putString(KEY, Fmt.key(today)).apply()
}

/** جلسة تفوتك كثيرًا: نسأل هل ننقلها. لا يتغيّر شيء من غيرك. */
@Composable
internal fun MoveCard(state: WirdState, vm: WirdActions) {
    val c = Wird.colors
    val ctx = LocalContext.current
    var gone by remember { mutableStateOf(MovePrefs.quiet(ctx, state.today)) }
    if (gone) return
    val m = remember(state.dhikr, state.isg.settings, state.today) { Sittings.move(state.dhikr, state.isg.settings, state.today) } ?: return
    val from = Istighfar.SLOTS[m.from]
    val to = Istighfar.SLOTS[m.to]
    Column(
        Modifier
            .padding(horizontal = Gutter, vertical = 12.dp)
            .fillMaxWidth()
            .border(1.dp, c.gold.copy(alpha = 0.6f))
            .padding(16.dp),
    ) {
        Text("«$from» فاتتك ${m.missed} من آخر ${Fmt.dayCount(m.of)}", style = WirdType.body.copy(fontWeight = FontWeight.SemiBold), color = c.ink)
        Text("ننقل ${Istighfar.num(m.count)} منها إلى «$to»؟ وِردك اليومي يبقى كما هو.", style = WirdType.label, color = c.muted)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LineButton("انقلها", Modifier.weight(1f), minHeight = 48.dp) {
                vm.isgSettings(Sittings.apply(m, state.isg.settings))
                vm.toast("صارت «$to» ${Istighfar.num(state.isg.settings.slots[m.to] + m.count)}. تعدّلها من الإعدادات متى شئت")
                gone = true
            }
            LineButton("اتركها", Modifier.weight(1f), color = c.muted, minHeight = 48.dp) {
                MovePrefs.no(ctx, state.today)
                gone = true
            }
        }
    }
}

/** «من جلساتك» في صفحة السرعة: السرعة الفعلية، واقتراح ضبط النبضة عليها. */
@Composable
internal fun SittingSpeed(state: WirdState, vm: WirdActions) {
    val c = Wird.colors
    val r = Sittings.rate(state.acts)
    val n = Sittings.measured(state.acts).size
    SectionHeader("من جلساتك", if (r != null) "آخر ${Fmt.sessions(r.sittings)}" else null)
    if (r == null) {
        Note(
            "سرعتك في عبادتك نفسها، لا في اختبار. " +
                if (n == 0) "تظهر بعد ${Sittings.RATE_MIN} جلسات بالنقر، كل منها مئة فأكثر." else "بقيت ${Fmt.sessions(Sittings.RATE_MIN - n)} وتظهر.",
        )
        return
    }
    Row(Modifier.padding(horizontal = Gutter, vertical = 10.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(Pace.label(r.perMinute), style = WirdType.stat.copy(fontFamily = Alexandria).fixedScale(), color = c.ink)
        Text("في الدقيقة، من ${Istighfar.num(r.count)} استغفار", style = WirdType.label, color = c.muted, modifier = Modifier.padding(bottom = 6.dp))
    }
    TuneOffer(state, vm)
}

/** النبضة ابتعدت عن سرعة جلساتك: زر يضبطها، ولا تتغيّر وحدها. */
@Composable
internal fun TuneOffer(state: WirdState, vm: WirdActions) {
    val to = Sittings.tune(state.acts, state.isg) ?: return
    val now = Pace.rate(state.isg) ?: return
    Note("نبضة «بلا لمس» على ${Pace.label(now)}، وسرعتك في جلساتك ${Pace.label(to)}.")
    LineButton("اضبط النبضة على ${Pace.label(to)}", Modifier.padding(horizontal = Gutter).fillMaxWidth(), minHeight = 48.dp) {
        vm.isgPace(state.isg.pace.copy(tuned = to))
        vm.toast("النبضة الآن ${Pace.label(to)} في الدقيقة")
    }
}
