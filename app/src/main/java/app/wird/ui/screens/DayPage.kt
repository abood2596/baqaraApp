package app.wird.ui.screens

import android.content.Context
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.wird.data.SettingsEntity
import app.wird.data.timesFor
import app.wird.domain.ActKind
import app.wird.domain.Ahd
import app.wird.domain.AhdStatus
import app.wird.domain.DayBook
import app.wird.domain.DayEntry
import app.wird.domain.DayRecord
import app.wird.domain.DayTimes
import app.wird.domain.Facts
import app.wird.domain.Fmt
import app.wird.domain.Insight
import app.wird.domain.InsightDo
import app.wird.domain.Insights
import app.wird.domain.Istighfar
import app.wird.domain.Mushaf
import app.wird.domain.Pace
import app.wird.domain.PacePhase
import app.wird.domain.Trust
import app.wird.domain.kindOf
import app.wird.domain.perMinute
import app.wird.pace.PaceStore
import app.wird.ui.WirdActions
import app.wird.ui.WirdState
import app.wird.ui.components.ConfirmDialog
import app.wird.ui.components.DayShamsa
import app.wird.ui.components.EntryMark
import app.wird.ui.components.Gutter
import app.wird.ui.components.LineButton
import app.wird.ui.components.ListRow
import app.wird.ui.components.Note
import app.wird.ui.components.SectionHeader
import app.wird.ui.components.fixedScale
import app.wird.ui.components.interlace
import app.wird.ui.components.still
import app.wird.ui.components.press
import app.wird.ui.theme.Alexandria
import app.wird.ui.theme.Wird
import app.wird.ui.theme.WirdType
import java.time.LocalDate

// شمسة اليوم: بطاقتها في «اليوم»، وشبكة الشهر في «الأثر»، وصفحة اليوم كاملًا. ومعها الجملة الواحدة.

private val GOLD_ON_INK = Color(0xFFE8C77A)

/** لقطات المراجعة تفتح جلسة من اليوم مباشرة. */
internal var dayOpenStart: Long? = null

internal fun WirdState.record(d: LocalDate): DayRecord {
    val k = Fmt.key(d)
    return DayBook.of(k, days[k], sessions, acts, dhikr[k], TimesCache.of(settings, d))
}

/** مواقيت الأيام لا تتغيّر ما دامت الإعدادات كما هي، فلا نحسبها كل دقيقة. */
private object TimesCache {
    private var of: SettingsEntity? = null
    private val map = HashMap<LocalDate, DayTimes>()

    @Synchronized
    fun of(s: SettingsEntity, d: LocalDate): DayTimes {
        if (of != s) {
            map.clear()
            of = s
        }
        return map.getOrPut(d) { s.timesFor(d) }
    }
}

private fun WirdState.ahd(d: LocalDate): AhdStatus = Fmt.key(d).let { Ahd.status(days[it], dhikr[it] ?: emptyMap()) }

/** «108 صفحة · 2,500 استغفار · ساعة و12 دقيقة». */
private fun summary(r: DayRecord): String = listOfNotNull(
    if (r.pages > 0) Fmt.pages(r.pages) else null,
    if (r.istighfar > 0) "${Istighfar.num(r.istighfar)} استغفار" else null,
    if (r.seconds >= 60) Istighfar.duration(r.seconds) else null,
).joinToString(" · ")

/* ───────────────────────── الجملة ───────────────────────── */

private object SaidPrefs {
    private const val KEY = "insights_said"
    private fun p(c: Context) = c.getSharedPreferences("wird_ui", Context.MODE_PRIVATE)
    fun load(c: Context): Map<String, String> = p(c).getString(KEY, "").orEmpty().split(';').mapNotNull { e ->
        val i = e.lastIndexOf('=')
        if (i <= 0) null else e.substring(0, i) to e.substring(i + 1)
    }.toMap()

    fun say(c: Context, id: String, day: String) {
        // ما مضى عليه شهران لا يلزم حفظه
        val old = Fmt.parseKey(day)?.minusDays(60)?.let(Fmt::key) ?: ""
        val m = load(c).filterValues { it >= old } + (id to day)
        p(c).edit().putString(KEY, m.entries.joinToString(";") { "${it.key}=${it.value}" }).apply()
    }
}

private fun WirdState.facts(ctx: Context): Facts {
    val s = settings
    val pace = PaceStore.session.value
    return Facts(
        today = today, minute = now.hour * 60 + now.minute, part = part, nextPrayer = nextPrayer,
        acts = acts, days = days, dhikr = dhikr, isg = isg,
        baqaraPage = MushafPrefs.baqara(ctx),
        waiting = if (pace.phase == PacePhase.DONE) pace.count else 0,
        slot = isgNextSlot(this),
        times = { d -> TimesCache.of(s, d) },
    )
}

/**
 * الجملة الواحدة مكان سطر التشجيع: ما ينفعك الآن، أو شيء جديد لاحظه وِرد، ومعها كم بقي من يومك.
 * تُحسب كل دقيقة من جلساتك على هاتفك.
 */
@Composable
internal fun DaySentence(state: WirdState, onOpenDay: () -> Unit, onDo: (InsightDo) -> Unit) {
    val c = Wird.colors
    val ctx = LocalContext.current
    val minute = state.now.hour * 60 + state.now.minute
    val r = remember(state.days, state.sessions, state.acts, state.dhikr, state.today) { state.record(state.today) }
    val pace by PaceStore.session.collectAsStateWithLifecycle()
    val waiting = pace.phase == PacePhase.DONE
    val f = remember(state.acts, state.days, state.dhikr, state.isg, state.today, minute, waiting) { state.facts(ctx) }
    val i = remember(f) { Insights.pick(f, SaidPrefs.load(ctx)) }
    val left = remember(f) { if (f.minimum) null else Insights.remaining(f)?.takeIf { it.total > 0 } }
    LaunchedEffect(i?.id) { if (i != null && i.once && SaidPrefs.load(ctx)[i.id] != f.key) SaidPrefs.say(ctx, i.id, f.key) }
    Column(
        Modifier
            .padding(horizontal = Gutter)
            .fillMaxWidth()
            .background(c.gold.copy(alpha = 0.10f))
            .border(1.dp, c.gold.copy(alpha = 0.35f))
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            // شمسة اليوم ترتسم مع كل جلسة، ولمسها يفتح اليوم كاملًا
            Box(Modifier.press(haptic = true, label = "شمسة اليوم: ${summary(r).ifEmpty { "لا شيء بعد" }}. افتح تفاصيله", onClick = onOpenDay)) {
                DayShamsa(r, state.times, size = 78.dp, status = state.ahd(state.today))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    i?.text ?: if (r.empty) "شمسة اليوم ترتسم مع أول جلسة." else "${summary(r)}.",
                    style = WirdType.label.copy(fontWeight = FontWeight.Medium), color = c.ink,
                )
                if (left != null) {
                    val parts = listOfNotNull(
                        if (left.baqara > 0) "البقرة ${left.baqara}" else null,
                        if (left.istighfar > 0) "الاستغفار ${left.istighfar}" else null,
                    )
                    Text(
                        "باقي ليومك نحو ${Istighfar.durationMinutes(left.total)}" + if (parts.size > 1) ": ${parts.joinToString("، و")}." else ".",
                        style = WirdType.small, color = c.muted, modifier = Modifier.padding(top = 3.dp),
                    )
                }
            }
        }
        if (i != null && i.action != InsightDo.NONE) {
            LineButton(i.label, Modifier.fillMaxWidth().padding(top = 10.dp), minHeight = 46.dp) { onDo(i.action) }
        }
    }
}

/** جملة «الأثر»: أهم ما لاحظه وِرد حتى الآن، ثابتة لا تنتظر أسبوعًا. */
@Composable
internal fun TraceSentence(state: WirdState) {
    val c = Wird.colors
    val ctx = LocalContext.current
    val f = remember(state.acts, state.days, state.dhikr, state.isg, state.today) { state.facts(ctx) }
    val notes = remember(f) { if (f.minimum) emptyList() else Insights.notes(f) }
    val first: Insight = notes.firstOrNull() ?: Insights.learning(f) ?: return
    Column(Modifier.padding(horizontal = Gutter, vertical = 6.dp)) {
        Text(first.text, style = WirdType.title, color = c.ink)
        notes.drop(1).take(2).forEach { Text(it.text, style = WirdType.label, color = c.muted, modifier = Modifier.padding(top = 6.dp)) }
    }
}

/* ───────────────────────── الشهر ───────────────────────── */

/** شهر من الشمسات: كل يوم مرسوم من جلساته، ولمسه يفتحه. اليوم الفارغ حلقة هادئة. */
@Composable
internal fun MonthOfShamsas(state: WirdState, onDay: (LocalDate) -> Unit) {
    val c = Wird.colors
    var back by rememberSaveable { mutableIntStateOf(0) }
    val first = state.today.withDayOfMonth(1).minusMonths(back.toLong())
    val oldest = remember(state.days, state.sessions, state.dhikr) {
        listOfNotNull(state.startKey, state.dhikr.keys.minOrNull()).minOrNull()?.let(Fmt::parseKey) ?: state.today
    }
    val canBack = first.isAfter(oldest.withDayOfMonth(1).minusMonths(1))
    val days = (0 until first.lengthOfMonth()).map { first.plusDays(it.toLong()) }
    val records = remember(first, state.days, state.sessions, state.acts, state.dhikr, state.settings) {
        days.associateWith { d -> if (d.isAfter(state.today)) null else state.record(d) to state.settings.timesFor(d) }
    }
    SectionHeader("شمسات الشهر", null)
    Row(Modifier.padding(horizontal = Gutter).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Arrow("→", "الشهر السابق", canBack) { back++ }
        Text(
            Fmt.month(first), style = WirdType.body.copy(fontWeight = FontWeight.SemiBold), color = c.ink,
            textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
        )
        Arrow("←", "الشهر التالي", back > 0) { back-- }
    }
    // الأسبوع يبدأ بالسبت
    val lead = (first.dayOfWeek.value + 1) % 7
    val cells: List<LocalDate?> = List(lead) { null } + days
    Column(Modifier.padding(horizontal = Gutter), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (0..6L).forEach { i ->
                Text(
                    Fmt.shortDay(LocalDate.of(2026, 12, 19).plusDays(i)), style = WirdType.small.copy(fontSize = 10.sp).fixedScale(), color = c.muted,
                    textAlign = TextAlign.Center, maxLines = 1, softWrap = false, modifier = Modifier.weight(1f),
                )
            }
        }
        cells.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (0 until 7).forEach { i ->
                    val d = week.getOrNull(i)
                    val r = d?.let { records[it] }
                    if (d == null) Spacer(Modifier.weight(1f)) else DayCell(d, r?.first, r?.second, d == state.today, state.ahd(d), Modifier.weight(1f)) { onDay(d) }
                }
            }
        }
    }
    val seen = records.values.mapNotNull { it?.first }.filter { !it.empty }
    val st = days.filter { !it.isAfter(state.today) }.map { state.ahd(it) }
    Note(
        if (seen.isEmpty()) {
            "المس أي يوم لتسجّل فيه ما فاتك."
        } else {
            "${Fmt.dayCount(seen.size)} فيها أثر" +
                (st.count { it == AhdStatus.FULL }.takeIf { it > 0 }?.let { "، والعهد كاملًا $it" } ?: "") +
                (st.count { it == AhdStatus.MIN }.takeIf { it > 0 }?.let { "، والحد الأدنى $it" } ?: "") +
                ". المس أي يوم لتراه كاملًا، أو لتسجّل فيه ما فاتك."
        },
    )
}

@Composable
private fun Arrow(s: String, label: String, on: Boolean, tint: Color = Color.Unspecified, onClick: () -> Unit) {
    val c = Wird.colors
    val ink = if (tint == Color.Unspecified) c.ink else tint
    Box(
        Modifier.size(44.dp).press(enabled = on, haptic = true, label = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(s, style = WirdType.value, color = ink.copy(alpha = if (on) 1f else 0.25f))
    }
}

@Composable
private fun DayCell(
    d: LocalDate, r: DayRecord?, times: app.wird.domain.DayTimes?, today: Boolean, status: AhdStatus, modifier: Modifier, onClick: () -> Unit,
) {
    val c = Wird.colors
    val soon = r == null || times == null
    Column(
        modifier.then(
            if (soon) Modifier else Modifier.press(haptic = true, label = "${Fmt.date(d)}: ${r?.let(::summary)?.ifEmpty { "لا شيء مسجّل" }}", onClick = onClick),
        ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .then(if (today) Modifier.border(2.dp, c.accent, CircleShape).padding(3.dp) else Modifier.padding(1.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (r == null || times == null || r.empty && status == AhdStatus.NONE) {
                Box(Modifier.fillMaxSize().border(1.dp, if (soon) c.line.copy(alpha = c.line.alpha * 0.5f) else c.faint, CircleShape))
            } else {
                DayShamsa(r, times, size = 44.dp, status = status)
            }
        }
        Text(
            "${d.dayOfMonth}",
            style = WirdType.small.copy(fontFamily = Alexandria, fontSize = 10.sp, fontWeight = if (today) FontWeight.ExtraBold else FontWeight.Normal).fixedScale(),
            color = if (today) c.ink else if (soon) c.faint else c.muted,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

/* ───────────────────────── صفحة اليوم ───────────────────────── */

/** اليوم كاملًا: شمسته الكبيرة، وأرقامه، وكل ما عُمل فيه بترتيبه، وتعديله. */
@Composable
internal fun DayPage(date: LocalDate, state: WirdState, vm: WirdActions, onDay: (LocalDate) -> Unit, onClose: () -> Unit) {
    val c = Wird.colors
    val today = date == state.today
    val r = remember(date, state.days, state.sessions, state.acts, state.dhikr) { state.record(date) }
    val times = remember(date, state.settings) { state.settings.timesFor(date) }
    var editing by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<DayEntry?>(null) }
    // جلسة لُمست: تفتح تقريرها، وتبقى مربوطة بما في الدفتر فتتغيّر إن صُحّحت
    var opened by remember(date) { mutableStateOf<Long?>(dayOpenStart) }
    state.acts.firstOrNull { it.startAt == opened && it.day == r.key }?.let { a ->
        if (a.kindOf == ActKind.ISTIGHFAR) {
            SittingReport(a, state, { opened = null }, vm)
            return
        }
        state.readings.firstOrNull { it.id == a.runId }?.let { one ->
            ReadingPage(one, state.readings.filter { it.full && it.endAt < one.endAt }) { opened = null }
            return
        }
    }
    BackHandler(onBack = onClose)
    Column(Modifier.fillMaxSize().background(c.paper).statusBarsPadding()) {
        PageBar(if (today) "اليوم" else Fmt.date(date), onClose) {
            if (today) Text(Fmt.date(date), style = WirdType.small, color = c.muted)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding()) {
            Box(
                Modifier.fillMaxWidth().background(if (c.isDark) c.night else INK_FIELD)
                    .semantics { contentDescription = "شمسة ${Fmt.date(date)}: ${summary(r).ifEmpty { "لا شيء مسجّل" }}" },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(Modifier.matchParentSize().still()) {
                    interlace(Color(0xFFC9A24E).copy(alpha = 0.10f), 40.dp.toPx(), 0.8.dp.toPx(), fadeDown = false)
                }
                // الأيام كما تُقرأ العربية: السابق يمينًا، والتالي يسارًا
                Box(Modifier.align(Alignment.BottomStart).padding(start = 4.dp)) { Arrow("→", "اليوم السابق", true, GOLD_ON_INK) { onDay(date.minusDays(1)) } }
                Box(Modifier.align(Alignment.BottomEnd).padding(end = 4.dp)) { Arrow("←", "اليوم التالي", !today, GOLD_ON_INK) { onDay(date.plusDays(1)) } }
                DayShamsa(r, times, Modifier.padding(vertical = 18.dp), size = 272.dp, status = state.ahd(date), names = true) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        val n = if (r.pages > 0) r.pages else r.istighfar
                        Text(
                            Istighfar.num(n),
                            style = WirdType.stat.copy(fontSize = if (n >= 1000) 19.sp else 27.sp, lineHeight = 30.sp).fixedScale(),
                            color = INK_FIELD, maxLines = 1,
                        )
                        Text(if (r.pages > 0) "صفحة" else "استغفار", style = WirdType.small.copy(fontSize = 10.sp, lineHeight = 13.sp).fixedScale(), color = Color(0xFF5E5B4C))
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            IsgStats(
                listOf(
                    r.pages.toString() to (if (r.baqara > 0) "صفحة، منها البقرة ×${r.baqara}" else "صفحة"),
                    Istighfar.num(r.istighfar) to "استغفار",
                    "${(r.seconds + 30) / 60}" to "دقيقة مقيسة",
                ),
            )
            if (r.empty) {
                Note(if (today) "لم يُسجَّل شيء بعد. أول جلسة ترسم أول بتلة." else "لا شيء مسجّل في هذا اليوم. إن فاتك التسجيل فأضفه من هنا.")
            } else {
                SectionHeader("بالترتيب", Fmt.sessions(r.entries.size))
                r.entries.forEach { e -> EntryRow(e, onOpen = e.opens { opened = it }, onDelete = e.act?.let { { deleting = e } }) }
                if (r.entries.any { it.detailed }) Note("المس جلسة لترى تفاصيلها.")
                Legend(r.entries.map { it.trust }.toSet())
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.padding(horizontal = Gutter), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LineButton("عدّل البقرة والعبادات", Modifier.weight(1f), minHeight = 50.dp) { editing = true }
                if (state.undoable?.day == r.key) {
                    LineButton("تراجع عن آخر جلسة قراءة", Modifier.weight(1f), minHeight = 50.dp, onClick = vm::undoLast)
                }
            }
            Spacer(Modifier.height(28.dp))
        }
    }
    if (editing) {
        DayEditor(date, today, state.days[r.key], onDismiss = { editing = false }) { b, h ->
            vm.editDay(date, b, h)
            editing = false
        }
    }
    deleting?.let { e ->
        val a = e.act ?: return@let
        ConfirmDialog(
            "حذف الجلسة",
            if (e.reading) {
                "يُحذف وقتها من سجلّك، ويبقى عدد قراءاتك وصفحاتك كما هو."
            } else {
                "يُحذف وقتها، وينقص ${Istighfar.num(e.amount)} من استغفار ذلك اليوم. لا يمكن استعادتها."
            },
            "احذفها",
            onDismiss = { deleting = null },
        ) {
            vm.deleteAct(a)
            deleting = null
        }
    }
}

private fun title(e: DayEntry): String = when (e.kind) {
    ActKind.BAQARA -> if (e.closed) "أتممتَ البقرة" else "من البقرة"
    ActKind.KHATMA -> "الختمة"
    ActKind.READ -> when {
        e.fromPage >= Mushaf.MULK_FIRST && e.toPage < Mushaf.MULK_FIRST + Mushaf.MULK -> "سورة الملك"
        e.fromPage >= Mushaf.KAHF_FIRST && e.toPage < Mushaf.KAHF_FIRST + Mushaf.KAHF -> "سورة الكهف"
        else -> "من المصحف"
    }
    ActKind.ISTIGHFAR -> "${Istighfar.num(e.amount)} استغفار"
}

/** لها ما يُفتح: جلسة استغفار، أو دفعة من قراءة للبقرة. */
internal val DayEntry.detailed: Boolean get() = act != null && seconds > 0 && (!reading || kind == ActKind.BAQARA && act.runId != 0L)

internal fun DayEntry.opens(open: (Long) -> Unit): (() -> Unit)? = act?.takeIf { detailed }?.let { a -> { open(a.startAt) } }

/** سطر واحد من اليوم: علامته، وما كان، ومتى، وكم أخذ، وكيف قيس. ولمسه يفتح تفاصيله إن كانت. */
@Composable
internal fun EntryRow(e: DayEntry, onOpen: (() -> Unit)? = null, onDelete: (() -> Unit)? = null) {
    val c = Wird.colors
    ListRow(minHeight = 62.dp, onClick = onOpen) {
        EntryMark(e.reading, e.trust)
        Column(Modifier.weight(1f)) {
            Text(title(e), style = WirdType.body, color = c.ink)
            Text(
                listOfNotNull(
                    if (e.act != null || e.reading) e.minute?.let(Fmt::clock) else null,
                    if (!e.reading) (if (e.slot >= 0) Istighfar.SLOTS[e.slot] else if (e.act != null) "العدّاد الحر" else null) else null,
                    if (e.kind == ActKind.BAQARA && e.act == null) null else if (e.reading) "ص ${e.fromPage}" + if (e.toPage != e.fromPage) " إلى ${e.toPage}" else "" else null,
                    if (e.seconds > 0) Istighfar.duration(e.seconds) else null,
                    e.act?.takeIf { !e.reading && e.seconds >= 30 }?.let { "${Pace.label(it.perMinute)} بالدقيقة" },
                    if (e.act == null) (if (e.trust == Trust.PACED) "بالإيقاع، بلا تفاصيل" else if (e.reading && e.minute != null) "كُتبت باليد" else "بلا وقت") else if (e.trust != Trust.MEASURED) e.trust.title else null,
                ).joinToString(" · "),
                style = WirdType.small, color = c.muted,
            )
        }
        if (onDelete != null) {
            Box(Modifier.size(44.dp).press(label = "حذف ${title(e)}", haptic = true, onClick = onDelete), contentAlignment = Alignment.Center) {
                Text("×", style = WirdType.value.copy(fontWeight = FontWeight.Normal), color = c.muted)
            }
        }
    }
}

/** مفتاح الرسم: ما ظهر من درجات الصدق في هذا اليوم فقط. */
@Composable
private fun Legend(seen: Set<Trust>) {
    if (seen == setOf(Trust.MEASURED)) return
    Note(
        listOfNotNull(
            if (Trust.MEASURED in seen) "الممتلئ مقيس" else null,
            if (Trust.CLOCKED in seen) "المفرّغ من وسطه بالساعة" else null,
            if (Trust.PACED in seen) "الحلقة على إيقاع النبضة" else null,
            if (Trust.HAND in seen) "الخط الرفيع كُتب باليد أو سبق الدفتر" else null,
        ).joinToString("، و") + ".",
        Modifier.heightIn(min = 1.dp),
    )
}
