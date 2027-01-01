package app.wird.ui.screens

import android.Manifest
import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.wird.domain.Fmt
import app.wird.domain.Istighfar
import app.wird.domain.Pace
import app.wird.domain.Sittings
import app.wird.domain.PaceMeasure
import app.wird.domain.PacePhase
import app.wird.domain.PaceSession
import app.wird.domain.PaceSet
import app.wird.domain.PaceSettings
import app.wird.domain.PaceStop
import app.wird.notify.Reminders
import app.wird.pace.PaceAudio
import app.wird.pace.PaceService
import app.wird.pace.PaceStore
import app.wird.pace.PhoneCare
import app.wird.ui.WirdActions
import app.wird.ui.WirdState
import app.wird.ui.components.StatusBarIcons
import app.wird.ui.components.ConfirmDialog
import app.wird.ui.components.Gutter
import app.wird.ui.components.Hairline
import app.wird.ui.components.Note
import app.wird.ui.components.RepeatButton
import app.wird.ui.components.SectionHeader
import app.wird.ui.components.Shamsa
import app.wird.ui.components.fixedScale
import app.wird.ui.components.interlace
import app.wird.ui.components.still
import app.wird.ui.components.press
import app.wird.ui.theme.Alexandria
import app.wird.ui.theme.Amiri
import app.wird.ui.theme.Wird
import app.wird.ui.theme.WirdType
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import kotlin.math.roundToInt

// «بلا لمس»: الهاتف بجانبك، والنبضة تقودك، والتطبيق يعدّ. قياس، ثم جلسة، ثم مراجعة العدد.

private val GOLD = Color(0xFFE8C77A)
private val SAND = Color(0xFFCFC6AE)

/** لقطات المراجعة تفتح القياس مباشرة. */
internal var paceStartMeasuring = false

/** الرقم في قلب الشمسة، أصغر قليلًا من الألف فصاعدًا فلا يلمس الحافة. */
@Composable
private fun countStyle(n: Int) =
    WirdType.stat.copy(fontSize = if (n >= 10_000) 32.sp else if (n >= 1_000) 38.sp else 46.sp, lineHeight = 50.sp).fixedScale()

/** باب الجلسة في لوحة الاستغفار. يعرض الجلسة القائمة أو التي تنتظر الحفظ إن وُجدت. */
@Composable
internal fun PaceDoor(onOpen: () -> Unit) {
    val s by PaceStore.session.collectAsStateWithLifecycle()
    val text = when (s.phase) {
        PacePhase.IDLE -> "جلسة بلا لمس"
        PacePhase.RUNNING -> "الجلسة تعمل: ${Istighfar.num(s.count)}"
        PacePhase.PAUSED -> "الجلسة متوقفة: ${Istighfar.num(s.count)}"
        PacePhase.DONE -> "احفظ جلستك: ${Istighfar.num(s.count)}"
    }
    DarkButton(text, Modifier.fillMaxWidth(), onClick = onOpen)
}

@Composable
internal fun PacePage(slot: Int?, state: WirdState, vm: WirdActions, onClose: () -> Unit) {
    val s by PaceStore.session.collectAsStateWithLifecycle()
    var measuring by rememberSaveable { mutableStateOf(paceStartMeasuring) }
    when {
        s.active -> PaceRunning(s, state, vm, onClose)
        s.phase == PacePhase.DONE -> PaceDone(s, vm, onClose)
        measuring -> {
            BackHandler { measuring = false }
            PaceMeasuring(onBack = { measuring = false }) {
                // قياس جديد يلغي ضبطًا يدويًا قديمًا
                vm.isgPace(state.isg.pace.copy(measure = it, tuned = null))
                measuring = false
            }
        }
        else -> PaceSetup(slot, state, vm, onClose) { measuring = true }
    }
}

/* ───────────────────────── قبل الجلسة ───────────────────────── */

@Composable
private fun PaceSetup(slot: Int?, state: WirdState, vm: WirdActions, onClose: () -> Unit, onMeasure: () -> Unit) {
    val c = Wird.colors
    val ctx = LocalContext.current
    val p = state.isg.pace
    val base = Pace.base(state.isg)
    val rate = Pace.rate(state.isg)
    val today = state.isgToday
    var goal by rememberSaveable(slot) {
        mutableIntStateOf(
            Pace.suggestGoal(
                slotDone = slot?.let { today.slots[it] } ?: 0,
                slotTarget = slot?.let { state.isgSettings.slots[it] } ?: 0,
                dayDone = today.count,
                dayGoal = state.isgSettings.goal,
                slot = slot,
            ),
        )
    }
    var editGoal by remember { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { PaceAudio.silence() } }

    fun begin() {
        PaceAudio.silence()
        PaceService.begin(
            ctx,
            PaceSession(day = state.todayKey, slot = slot, goal = goal, perMinute = rate ?: return, stopAtGoal = p.stopAtGoal && goal > 0),
        )
    }
    // الإشعار فيه زر الإيقاف. الجلسة تعمل من دونه أيضًا
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { begin() }
    fun start() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !Reminders.canNotify(ctx)) {
            ask.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            begin()
        }
    }
    fun hear(set: PaceSet, settings: PaceSettings = p) = PaceAudio.sample(ctx, set, rate ?: 50.0, settings.volume / 100f)

    Page("جلسة بلا لمس", onClose) {
        Spacer(Modifier.height(14.dp))
        Column(
            Modifier
                .padding(horizontal = Gutter)
                .fillMaxWidth()
                .background(if (c.isDark) c.night else INK_FIELD),
        ) {
            Box {
                Canvas(Modifier.matchParentSize().still()) {
                    interlace(Color(0xFFC9A24E).copy(alpha = 0.12f), 34.dp.toPx(), 0.8.dp.toPx(), fadeDown = false)
                }
                Column(Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Shamsa(size = 116.dp, plate = true, plateRadius = 48f) {
                            Text(
                                rate?.let { Pace.label(it) } ?: "؟",
                                style = WirdType.statSmall.copy(fontSize = 19.sp).fixedScale(),
                                color = INK_FIELD,
                                maxLines = 1,
                            )
                        }
                        Column(Modifier.weight(1f)) {
                            if (base == null) {
                                Text("لم نقس سرعتك بعد", style = WirdType.section.copy(fontSize = 18.sp), color = VELLUM)
                                Text(
                                    "ثلاث جولات، كل جولة 30 ثانية، ونأخذ الوسط. من دونها يكون العدد تخمينًا.",
                                    style = WirdType.small, color = SAND,
                                )
                            } else {
                                Text(
                                    if (p.tuned != null) "سرعة ضبطتَها أنت" else if (base.fromTests) "سرعتك من اختباراتك" else "سرعتك المقيسة في الدقيقة",
                                    style = WirdType.body.copy(fontWeight = FontWeight.SemiBold), color = VELLUM,
                                )
                                Text(
                                    (if (base.fromTests) "آخر الاختبارات: " else "الجولات: ") + base.parts.takeLast(3).joinToString("، ") { Pace.label(it) },
                                    style = WirdType.small, color = SAND,
                                )
                                Text(
                                    when {
                                        p.tuned != null -> "قياسك ${Pace.label(base.perMinute)}"
                                        base.spread > Pace.WIDE_SPREAD -> "بينها فرق واضح، والأدق أن تعيد القياس"
                                        base.fromTests -> "متوسطها هو المعتمد"
                                        else -> "الوسط هو المعتمد"
                                    },
                                    style = WirdType.small, color = SAND,
                                )
                                runCatching { Fmt.date(LocalDateTime.parse(base.at).toLocalDate()) }.getOrNull()?.let {
                                    Text("قيست $it", style = WirdType.small, color = SAND)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    if (rate == null) {
                        VellumButton("قِس سرعتك", onMeasure)
                    } else {
                        VellumButton("ابدأ الجلسة", ::start)
                        Spacer(Modifier.height(10.dp))
                        DarkButton(if (base?.fromTests == true) "قِس من جديد بثلاث جولات" else "أعد القياس", Modifier.fillMaxWidth(), onClick = onMeasure)
                    }
                }
            }
        }
        CareCard(Modifier.padding(top = 14.dp))
        if (rate != null) {
            Spacer(Modifier.height(14.dp))
            Segments(
                listOf("حتى أوقفها أنا", "تقف عند عدد"),
                if (p.stopAtGoal) 1 else 0,
                { vm.isgPace(p.copy(stopAtGoal = it == 1)); if (it == 1 && goal == 0) goal = 100 },
            )
            ValueRow(if (p.stopAtGoal) "تقف عند" else if (p.muted) "عددك" else "رنّة الختام عند", if (goal > 0) Istighfar.num(goal) else "بلا عدد") { editGoal = true }
            // على قدّ الوقت الباقي قبل الصلاة، من سرعة النبضة نفسها
            val (prayer, minutes) = state.nextPrayer
            val fit = Sittings.fit(minutes, rate)
            if (fit != null && fit != goal) {
                Text(
                    "${prayer.title} ${Fmt.inMinutes(minutes)}. على قدّ الوقت: ${Istighfar.num(fit)}",
                    style = WirdType.label,
                    color = c.accent,
                    modifier = Modifier
                        .padding(horizontal = Gutter)
                        .press(haptic = true, label = "اجعل العدد $fit") { goal = fit }
                        .padding(vertical = 13.dp),
                )
                Hairline(Modifier.padding(horizontal = Gutter))
            }
            StepRow(
                "سرعة النبضة",
                "${Pace.label(rate)} في الدقيقة",
                onLess = { vm.isgPace(p.copy(tuned = Pace.step(rate, -1))) },
                onMore = { vm.isgPace(p.copy(tuned = Pace.step(rate, 1))) },
            )
            TuneOffer(state, vm)
            if (p.tuned != null && base != null) {
                Text(
                    "ارجع إلى قياسك ${Pace.label(base.perMinute)}",
                    style = WirdType.label,
                    color = c.accent,
                    modifier = Modifier
                        .padding(horizontal = Gutter)
                        .press(label = "ارجع إلى قياسك") { vm.isgPace(p.copy(tuned = null)) }
                        .padding(vertical = 12.dp),
                )
            }
            Note(
                buildString {
                    val left = slot?.let { state.isgSettings.slots[it] - today.slots[it] } ?: (state.isgSettings.goal - today.count)
                    if (left > 0) append("باقي لك ${Istighfar.num(left)} ${if (slot != null) "من جلسة ${Istighfar.SLOTS[slot]}" else "من ورد اليوم"}. ")
                    if (goal > 0) append("العدد ${Istighfar.num(goal)} نحو ${Istighfar.durationMinutes((goal / rate).roundToInt().coerceAtLeast(1))}. ")
                    append(if (p.stopAtGoal) "تقف الجلسة عنده وحدها." else if (goal > 0 && !p.muted) "ترنّ عنده وتكمل العدّ حتى توقفها." else "تعدّ حتى توقفها.")
                    append(" وإن قاطعها اتصال أخبرناك فورًا.")
                },
            )
        }

        SectionHeader("الصوت", if (p.muted) "بيعدّ وهو ساكت" else "المس لتسمع")
        Segments(listOf("بصوت", "بدون صوت"), if (p.muted) 1 else 0, {
            PaceAudio.silence()
            vm.isgPace(p.copy(muted = it == 1))
        })
        if (p.muted) {
            Spacer(Modifier.height(8.dp))
            Note("لا نبضة ولا رنّة ولا ختام. العدّ ماشي على سرعتك، واستغفر معه. هزّة خفيفة كل 100، وإن وقفت عند عدد وصلك إشعار.")
        } else {
        SoundRow("النبضة، مع كل استغفار", p.pulseSet) {
            vm.isgPace(p.copy(pulse = it.key))
            hear(it)
        }
        SoundRow("الرنّة، كل مئة", p.hundredSet) {
            vm.isgPace(p.copy(hundred = it.key))
            PaceAudio.play(PaceAudio.clips(ctx, it).hundred)
        }
        SoundRow("الختام، عند تمام العدد", p.endSet) {
            vm.isgPace(p.copy(end = it.key))
            PaceAudio.play(PaceAudio.clips(ctx, it).end)
        }
        StepRow(
            "علوّ النبضة",
            "${p.volume}٪",
            onLess = { p.copy(volume = (p.volume - 5).coerceAtLeast(10)).let { n -> vm.isgPace(n); hear(n.pulseSet, n) } },
            onMore = { p.copy(volume = (p.volume + 5).coerceAtMost(150)).let { n -> vm.isgPace(n); hear(n.pulseSet, n) } },
        )
        Note("الصوت يتبع مستوى الوسائط في هاتفك.")
        }
        Spacer(Modifier.height(8.dp))
        Note("العدد من ساعة الهاتف نفسها: لو جمّد الهاتف التطبيق والشاشة مطفأة، يلحق العدّاد بما فات حين يستيقظ.")
    }
    if (editGoal) {
        NumberDialog(
            title = "عدد الجلسة",
            initial = goal,
            max = Pace.MAX_GOAL,
            note = if (p.stopAtGoal) "تقف الجلسة وحدها عنده." else "ترنّ الجلسة عنده وتكمل. اكتب 0 لتكون بلا عدد.",
            onDismiss = { editGoal = false },
        ) {
            goal = if (it == 0 && !p.stopAtGoal) 0 else it.coerceAtLeast(Pace.MIN_GOAL)
            editGoal = false
        }
    }
}

@Composable
internal fun VellumButton(text: String, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .background(VELLUM)
            .press(haptic = true, label = text, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = WirdType.body.copy(fontWeight = FontWeight.Bold, fontSize = 16.sp), color = INK_FIELD)
    }
}

/** خطوتان في إعدادات الهاتف حتى لا ينام التطبيق في الجيب. تظهر لمن يحتاجها، وتختفي بعد ضبطها. */
@Composable
internal fun CareCard(modifier: Modifier = Modifier) {
    val c = Wird.colors
    val ctx = LocalContext.current
    var shown by remember { mutableStateOf(PhoneCare.worth(ctx)) }
    if (!shown) return
    val froze = PhoneCare.froze(ctx)
    Column(
        modifier
            .padding(horizontal = Gutter)
            .fillMaxWidth()
            .background(c.gold.copy(alpha = 0.10f))
            .border(1.5.dp, c.gold.copy(alpha = 0.6f))
            .padding(16.dp),
    ) {
        Text("حتى لا ينام وِرد في جيبك", style = WirdType.title.copy(fontWeight = FontWeight.Bold), color = c.ink)
        Spacer(Modifier.height(4.dp))
        Text(
            (if (froze > 0) "جمّد هاتفك التطبيق ${Istighfar.duration(froze)} والشاشة مطفأة. " else "هاتفك من النوع الذي يجمّد التطبيقات حين تُطفأ الشاشة. ") +
                "العدد يبقى صحيحًا، لكن ليصلك الصوت والهزّة في وقتهما اضبط هاتفك مرة واحدة:",
            style = WirdType.label, color = c.ink,
        )
        Spacer(Modifier.height(12.dp))
        CareStep("1", "البطارية", "اختر «بلا قيود»") { PhoneCare.openBattery(ctx) }
        if (PhoneCare.xiaomi) {
            Spacer(Modifier.height(8.dp))
            CareStep("2", "التشغيل التلقائي", "فعّل وِرد في القائمة") { PhoneCare.openAutostart(ctx) }
        }
        Text(
            "ضبطتهما، لا تذكّرني",
            style = WirdType.label.copy(fontWeight = FontWeight.SemiBold),
            color = c.accent,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .press(haptic = true, label = "ضبطتهما، لا تذكّرني") { PhoneCare.setDone(ctx); shown = false }
                .padding(horizontal = 20.dp, vertical = 14.dp),
        )
    }
}

@Composable
private fun CareStep(n: String, title: String, hint: String, onOpen: () -> Unit) {
    val c = Wird.colors
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .background(c.ink)
            .press(haptic = true, label = "$title: $hint. افتح الإعداد", onClick = onOpen)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(n, style = WirdType.statSmall.fixedScale(), color = c.accent)
        Column(Modifier.weight(1f)) {
            Text(title, style = WirdType.body.copy(fontWeight = FontWeight.Bold), color = c.paper)
            Text(hint, style = WirdType.small, color = c.paper.copy(alpha = 0.7f))
        }
        Text("←", style = WirdType.value, color = c.accent)
    }
}

/** ما فات والصوت مقطوع: سؤال واحد بجوابين، ولا يُضاف شيء وحده. */
@Composable
private fun MissedOffer(s: PaceSession, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    if (s.offer <= 0) return
    Column(
        modifier
            .padding(horizontal = Gutter)
            .fillMaxWidth()
            .background(Color(0xFF1E3129))
            .border(1.5.dp, GOLD.copy(alpha = 0.7f))
            .padding(14.dp),
    ) {
        Text(
            (if (s.stop == PaceStop.KILLED) "مضت ${Istighfar.duration(s.missedSec)} بعد أن أُغلق التطبيق. " else "انقطع الصوت ${Istighfar.duration(s.missedSec)} والشاشة مطفأة. ") +
                "إن كنت تستغفر وقتها فهي نحو ${Istighfar.num(s.offer)}.",
            style = WirdType.label, color = VELLUM,
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .background(GOLD)
                    .press(haptic = true, label = "أضف ${s.offer}") { PaceService.settle(ctx, take = true) },
                contentAlignment = Alignment.Center,
            ) { Text("أضف ${Istighfar.num(s.offer)}", style = WirdType.label.copy(fontWeight = FontWeight.Bold), color = INK_FIELD) }
            DarkButton("لا، اتركها", Modifier.weight(1f)) { PaceService.settle(ctx, take = false) }
        }
    }
}

/** اختيار طقم من أربعة، ولمسه يُسمعه. */
@Composable
private fun SoundRow(title: String, selected: PaceSet, onPick: (PaceSet) -> Unit) {
    val c = Wird.colors
    Column(Modifier.padding(horizontal = Gutter)) {
        Text(title, style = WirdType.body, color = c.ink, modifier = Modifier.padding(top = 12.dp, bottom = 8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PaceSet.entries.forEach { set ->
                val on = set == selected
                Box(
                    Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .background(if (on) c.ink else Color.Transparent)
                        .border(1.5.dp, c.ink)
                        .press(role = Role.RadioButton, haptic = true, label = "$title: ${set.title}") { onPick(set) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(set.short, style = WirdType.label.copy(fontWeight = FontWeight.SemiBold), color = if (on) c.paper else c.ink, maxLines = 1)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Hairline()
    }
}

@Composable
private fun StepRow(label: String, value: String, onLess: () -> Unit, onMore: () -> Unit) {
    val c = Wird.colors
    Column(Modifier.padding(horizontal = Gutter)) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(label, style = WirdType.body, color = c.ink)
                Text(value, style = WirdType.label.copy(fontFamily = Alexandria), color = c.muted)
            }
            RepeatButton("−", "$label أقل", onStep = onLess)
            RepeatButton("+", "$label أكثر", onStep = onMore)
        }
        Hairline()
    }
}

/* ───────────────────────── الجلسة ───────────────────────── */

/** الإطار الداكن للجلسة، كصفحة المسبحة نفسها. */
@Composable
internal fun DarkPage(title: String, trailing: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    StatusBarIcons(dark = false)
    Box(Modifier.fillMaxSize().background(INK_FIELD)) {
        Canvas(Modifier.fillMaxSize().still()) {
            interlace(Color(0xFFC9A24E).copy(alpha = 0.07f), 40.dp.toPx(), 0.8.dp.toPx(), fadeDown = false)
        }
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars),
        ) {
            PageBar(title, onBack, onDark = true) {
                Text(trailing, style = WirdType.label.copy(fontFamily = Alexandria), color = SAND)
            }
            content()
        }
    }
}

@Composable
private fun PaceRunning(s: PaceSession, state: WirdState, vm: WirdActions, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val running = s.phase == PacePhase.RUNNING
    val turn by animateFloatAsState(
        if (Wird.reducedMotion) 0f else (s.count % 240) * 1.5f,
        spring(dampingRatio = 0.8f, stiffness = 260f),
        label = "turn",
    )
    DarkPage(s.slot?.let { Istighfar.SLOTS.getOrNull(it) } ?: "بلا لمس", "%d:%02d".format(java.util.Locale.US, s.seconds / 60, s.seconds % 60), onClose) {
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                state.isgSettings.form,
                style = WirdType.quran.copy(fontFamily = Amiri, fontSize = 28.sp, lineHeight = 46.sp),
                color = GOLD,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = Gutter),
            )
            Spacer(Modifier.height(14.dp))
            Shamsa(
                size = 300.dp,
                progress = if (s.goal > 0) s.count.toFloat() / s.goal else (s.count % 100) / 100f,
                plate = true,
                plateRadius = 52f,
                rotation = { turn },
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        Istighfar.num(s.count),
                        style = countStyle(s.count),
                        color = INK_FIELD,
                        maxLines = 1,
                    )
                    Text(Pace.ofGoal(s.count, s.goal), style = WirdType.small.fixedScale(), color = Color(0xFF5E5B4C), maxLines = 1)
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                when {
                    running && s.count == 0 -> "ضع الهاتف بجانبك. تبدأ النبضة الآن"
                    running && s.goal > 0 && s.count >= s.goal && !s.stopAtGoal -> "أتممتَ ${Istighfar.num(s.goal)}، والعدّ مستمر حتى توقفه"
                    running && state.isg.pace.muted -> "بدون صوت: استغفر على إيقاعك. يمكنك إطفاء الشاشة"
                    running -> "استغفار مع كل نبضة. يمكنك إطفاء الشاشة"
                    s.stop == null || s.stop == PaceStop.USER -> "متوقفة. تكمل من العدد نفسه"
                    else -> s.stop.text + ". تكمل من العدد نفسه"
                },
                style = WirdType.label,
                color = if (running) SAND else GOLD,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = Gutter),
            )
            FilledLine(s)
        }
        MissedOffer(s, Modifier.padding(bottom = 14.dp))
        // إن سبقتك النبضة أو تأخرت: تضبطها وأنت في الجلسة، وقياسك يبقى كما هو
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = Gutter),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            DarkButton("أبطأ", Modifier.widthIn(min = 84.dp)) { PaceService.tune(ctx, Pace.step(s.perMinute, -1)) }
            Column(Modifier.width(128.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(Pace.label(s.perMinute), style = WirdType.statSmall.fixedScale(), color = VELLUM)
                Text("في الدقيقة", style = WirdType.small, color = SAND)
            }
            DarkButton("أسرع", Modifier.widthIn(min = 84.dp)) { PaceService.tune(ctx, Pace.step(s.perMinute, 1)) }
        }
        val muted = state.isg.pace.muted
        Text(
            if (muted) "رجّع الصوت" else "اكتم الصوت",
            style = WirdType.label.copy(fontWeight = FontWeight.SemiBold),
            color = GOLD,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .press(haptic = true, label = if (muted) "رجّع الصوت" else "اكتم الصوت") {
                    vm.isgPace(state.isg.pace.copy(muted = !muted))
                    PaceService.sound(ctx)
                }
                .padding(horizontal = 24.dp, vertical = 12.dp),
        )
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = Gutter, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                Modifier
                    .weight(2f)
                    .heightIn(min = 52.dp)
                    .background(VELLUM)
                    .press(haptic = true, label = if (running) "إيقاف" else "متابعة") {
                        if (running) PaceService.pause(ctx) else PaceService.resume(ctx)
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(if (running) "إيقاف" else "متابعة", style = WirdType.body.copy(fontWeight = FontWeight.Bold), color = INK_FIELD)
            }
            DarkButton("إنهاء", Modifier.weight(1f)) { PaceService.finish(ctx) }
        }
    }
}

/** سطر يقول إن جزءًا من العدد جاء من الساعة والهاتف نائم، فلا يبدو الرقم غريبًا. */
@Composable
private fun FilledLine(s: PaceSession) {
    if (s.filled <= 0) return
    Text(
        "منها ${Istighfar.num(s.filled)} من ساعة الهاتف، حين جمّد التطبيق والشاشة مطفأة",
        style = WirdType.small, color = GOLD, textAlign = TextAlign.Center,
        modifier = Modifier.padding(horizontal = 32.dp, vertical = 6.dp),
    )
}

/* ───────────────────────── بعد الجلسة ───────────────────────── */

@Composable
private fun PaceDone(s: PaceSession, vm: WirdActions, onClose: () -> Unit) {
    val ctx = LocalContext.current
    var count by rememberSaveable(s.count) { mutableIntStateOf(s.count) }
    var editing by remember { mutableStateOf(false) }
    var dropping by remember { mutableStateOf(false) }
    // رآها صاحبها: لا تعود إلى العدّ وحدها
    LaunchedEffect(Unit) { PaceStore.seen = true }
    DarkPage("راجع العدد", "", onClose) {
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text("توقفت عند ${Istighfar.num(s.count)}", style = WirdType.section.copy(fontSize = 24.sp, lineHeight = 32.sp), color = VELLUM, textAlign = TextAlign.Center)
            Spacer(Modifier.height(4.dp))
            Text(s.stop?.text ?: "انتهت الجلسة", style = WirdType.body, color = GOLD, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 32.dp))
            Spacer(Modifier.height(16.dp))
            Shamsa(size = 280.dp, plate = true, plateRadius = 54f) {
                Column(
                    Modifier.press(haptic = true, label = "عدّل العدد: $count") { editing = true },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(Istighfar.num(count), style = countStyle(count), color = INK_FIELD, maxLines = 1)
                    Text("المس لتكتبه", style = WirdType.small.fixedScale(), color = Color(0xFF5E5B4C))
                }
            }
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(-10, -1, 1, 10).forEach { d ->
                    DarkButton("\u200E" + if (d > 0) "+$d" else "−${-d}", Modifier.width(66.dp)) { count = (count + d).coerceIn(0, Istighfar.MAX_DAY) }
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                "${Istighfar.duration(s.seconds)} على إيقاع ${Pace.label(s.perMinute)} في الدقيقة. إن سبقتك النبضة أو سبقتَها، فعدّل العدد بما تعرفه.",
                style = WirdType.label,
                color = SAND,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 32.dp),
            )
            FilledLine(s)
        }
        MissedOffer(s)
        Column(Modifier.padding(horizontal = Gutter, vertical = 14.dp)) {
            VellumButton(if (count > 0) "احفظ ${Istighfar.num(count)}" else "أغلق بلا حفظ") { vm.isgSavePaced(s, count) }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DarkButton("أكمل العدّ", Modifier.weight(1f)) { PaceService.more(ctx) }
                DarkButton("لا تحفظها", Modifier.weight(1f)) { dropping = true }
            }
        }
    }
    if (editing) {
        NumberDialog(
            title = "عدد الجلسة",
            initial = count,
            max = Istighfar.MAX_DAY,
            note = "العدد الذي سيُضاف إلى ورد اليوم.",
            onDismiss = { editing = false },
        ) {
            count = it
            editing = false
        }
    }
    if (dropping) {
        ConfirmDialog(
            "ترك الجلسة",
            "لن يُضاف ${Istighfar.num(s.count)} استغفار إلى وردك، ولا يمكن استعادتها.",
            "اتركها",
            onDismiss = { dropping = false },
        ) {
            dropping = false
            PaceService.clear(ctx)
        }
    }
}

/* ───────────────────────── القياس ───────────────────────── */

/**
 * ثلاث جولات، كل جولة 30 ثانية تبدأ مع أول لمسة. السرعة من أزمنة اللمسات نفسها، والمعتمد هو الوسط،
 * فلا تفسده جولة أسرعتَ فيها أو سهوت.
 */
@Composable
internal fun PaceMeasuring(onBack: () -> Unit, onDone: (PaceMeasure) -> Unit) {
    var rounds by remember { mutableStateOf(listOf<Double>()) }
    var taps by remember { mutableStateOf(listOf<Long>()) }
    var open by remember { mutableStateOf(true) } // الجولة تنتظر اللمس أو تعمل
    var weak by remember { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(0L) }
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current
    val all = rounds.size == Pace.ROUNDS
    val started = taps.isNotEmpty()

    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    LaunchedEffect(open, started) {
        if (!open || !started) return@LaunchedEffect
        val first = taps.first()
        while (true) {
            now = SystemClock.uptimeMillis() - first
            if (now >= Pace.ROUND_MS) break
            delay(50)
        }
        open = false
        val r = Pace.perMinute(taps)
        weak = r == null
        if (r != null) rounds = rounds + r
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }
    fun tap() {
        if (!open) return
        taps = taps + SystemClock.uptimeMillis()
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
    fun next() {
        taps = emptyList()
        now = 0
        weak = false
        open = true
    }

    val round = (rounds.size + if (open || weak) 1 else 0).coerceIn(1, Pace.ROUNDS)
    DarkPage("قياس السرعة", "$round من ${Pace.ROUNDS}", onBack) {
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(Unit) { detectTapGestures(onPress = { tap() }) }
                .semantics {
                    contentDescription = "المس مع كل استغفار"
                    role = Role.Button
                    onClick { tap(); true }
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                when {
                    all -> "سرعتك"
                    weak -> "اللمسات قليلة في هذه الجولة"
                    !open -> "الجولة ${rounds.size}: ${Pace.label(rounds.last())} في الدقيقة"
                    else -> "الجولة $round"
                },
                style = WirdType.section, color = GOLD, textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = Gutter),
            )
            Spacer(Modifier.height(14.dp))
            Shamsa(
                size = 290.dp,
                progress = if (all) 1f else (now.toFloat() / Pace.ROUND_MS).coerceIn(0f, 1f),
                plate = true,
                plateRadius = 52f,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        if (all) Pace.label(Pace.median(rounds)) else taps.size.toString(),
                        style = WirdType.stat.copy(fontSize = 46.sp, lineHeight = 50.sp).fixedScale(),
                        color = INK_FIELD,
                        maxLines = 1,
                    )
                    Text(
                        when {
                            all -> "في الدقيقة"
                            open && !started -> "المس لتبدأ"
                            open -> "بقي ${((Pace.ROUND_MS - now + 999) / 1000).coerceAtLeast(0)} ث"
                            else -> "لمسة"
                        },
                        style = WirdType.small.fixedScale(), color = Color(0xFF5E5B4C),
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                when {
                    all && PaceMeasure("", rounds).spread > Pace.WIDE_SPREAD ->
                        "الجولات: ${rounds.joinToString("، ") { Pace.label(it) }}. بينها فرق واضح، والأدق أن تعيد القياس وأنت هادئ."
                    all -> "الجولات: ${rounds.joinToString("، ") { Pace.label(it) }}. اعتمدنا الوسط."
                    weak -> "أعد الجولة، والمس مرة مع كل استغفار."
                    !open -> "خذ نفسًا، ثم ابدأ التالية حين تستعد."
                    else -> "استغفر بلسانك بسرعتك المعتادة، والمس الشاشة مرة مع كل استغفار. الجولة 30 ثانية من أول لمسة."
                },
                style = WirdType.label, color = SAND, textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 32.dp),
            )
        }
        Column(Modifier.padding(horizontal = Gutter, vertical = 14.dp).heightIn(min = 118.dp), verticalArrangement = Arrangement.Bottom) {
            when {
                all -> {
                    VellumButton("اعتمد هذه السرعة") { onDone(PaceMeasure(LocalDateTime.now().withNano(0).toString(), rounds)) }
                    Spacer(Modifier.height(10.dp))
                    DarkButton("أعد القياس", Modifier.fillMaxWidth()) {
                        rounds = emptyList()
                        next()
                    }
                }
                !open -> VellumButton(if (weak) "أعد الجولة" else "الجولة التالية", ::next)
                else -> Text(
                    Istighfar.SPEED_NOTE, style = WirdType.small, color = SAND, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
