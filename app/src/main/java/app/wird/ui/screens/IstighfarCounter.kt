package app.wird.ui.screens

import android.os.SystemClock
import android.view.SoundEffectConstants
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.wird.domain.Fmt
import app.wird.domain.IsgDay
import app.wird.domain.IsgSettings
import app.wird.data.ActEntity
import app.wird.domain.ActKind
import app.wird.domain.Istighfar
import app.wird.domain.Marks
import app.wird.domain.Sittings
import app.wird.domain.TapMeter
import app.wird.domain.Trust
import app.wird.domain.SpeedTest
import app.wird.ui.WirdActions
import app.wird.ui.WirdState
import app.wird.ui.components.StatusBarIcons
import app.wird.ui.components.CheckSquare
import app.wird.ui.components.EditorialDialog
import app.wird.ui.components.FoldBody
import app.wird.ui.components.FoldHeader
import app.wird.ui.components.Gutter
import app.wird.ui.components.rememberFold
import app.wird.ui.components.Hairline
import app.wird.ui.components.InkButton
import app.wird.ui.components.LineButton
import app.wird.ui.components.Note
import app.wird.ui.components.SectionHeader
import app.wird.ui.components.Shamsa
import app.wird.ui.components.ShamsaMark
import app.wird.ui.components.Stat
import app.wird.ui.components.StatsRow
import app.wird.ui.components.fixedScale
import app.wird.ui.components.interlace
import app.wird.ui.components.still
import app.wird.ui.components.press
import app.wird.ui.components.westernDigits
import app.wird.ui.theme.Alexandria
import app.wird.ui.theme.Amiri
import app.wird.ui.theme.Wird
import app.wird.ui.theme.WirdType
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalDateTime

// المسبحة: صفحة العدّاد ولحظة «تمّ وردك اليوم».

/**
 * أبسط شاشة في التطبيق: رقم كبير، ومساحة لمس واسعة، والصيغة، والهدف، وتراجع وإيقاف ووقت.
 * يتوقف الوقت تلقائيًا بعد دقيقة بلا لمس، ولا يُحسب أي لمس أثناء الإيقاف.
 */
@Composable
internal fun CounterPage(slot: Int?, state: WirdState, vm: WirdActions, onClose: () -> Unit, onPace: () -> Unit = {}) {
    val s = state.isgSettings
    val today = state.isgToday
    val slotCount = slot?.let { today.slots.getOrNull(it) } ?: 0
    val slotTarget = slot?.let { s.slots.getOrNull(it) } ?: 0
    val big = if (slot != null) slotCount else today.count
    val bigTarget = if (slot != null) slotTarget else s.goal

    var paused by rememberSaveable { mutableStateOf(false) }
    // وقف وحده بعد سكوت، لا بيدك: أول لمسة بعده استغفار يُحسب
    var idle by rememberSaveable { mutableStateOf(false) }
    var lastTap by remember { mutableLongStateOf(System.currentTimeMillis()) }
    // الوقت من فواصل النقرات نفسها، فالسكوت لا يُحسب ذكرًا
    var meter by remember(slot) { mutableStateOf(TapMeter.of(Sittings.rate(state.acts)?.perMinute)) }
    var startAt by remember(slot) { mutableLongStateOf(0L) }
    var reported by remember(slot) { mutableIntStateOf(0) }
    var pending by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current
    val add by rememberUpdatedState(vm::isgAddSeconds)

    // الشاشة تبقى مضاءة أثناء الذكر
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    var day by remember(slot) { mutableStateOf(state.todayKey) }
    /** الجلسة في الدفتر، وما زاد من وقتها إلى وقت اليوم. تُكتب كل مئة وعند الخروج، بالصف نفسه. */
    fun act() = ActEntity(
        day = day, kind = ActKind.ISTIGHFAR.key, startAt = startAt,
        endAt = startAt + meter.spanMs,
        activeSec = meter.activeSec, pausedSec = (meter.pausedMs / 1000).toInt(), pauses = meter.pauses,
        amount = meter.count, trust = Trust.MEASURED.key, slot = slot ?: -1, marks = Marks.list(meter.hundreds),
    )
    fun keep() {
        val more = meter.activeSec - reported
        if (more > 0) add(more)
        reported += more
        pending = 0
        // جلسة تُراجع عنها كلها تبقى بعدد صفر، فلا تظهر في الدفتر
        if (startAt == 0L) return
        vm.saveAct(act())
    }
    val keepNow by rememberUpdatedState(::keep)
    // الوقت المعروض ثانية بثانية، ويُحفظ كل 15 ثانية وعند الخروج
    LaunchedEffect(paused) {
        while (!paused) {
            delay(1_000)
            if (System.currentTimeMillis() - lastTap > 60_000) {
                paused = true
                idle = true
            } else {
                pending = meter.activeSec - reported
                if (pending >= 15) keepNow()
            }
        }
    }
    LifecycleStartEffect(slot) {
        onStopOrDispose { keepNow() }
    }
    LaunchedEffect(paused) { if (paused) keepNow() }

    fun tap() {
        if (paused) {
            paused = false
            lastTap = System.currentTimeMillis()
            if (!idle) return
        }
        idle = false
        lastTap = System.currentTimeMillis()
        // دخل الفجر والمسبحة مفتوحة: ما مضى جلسة أمس، وما بعده جلسة اليوم، كما تُحسب الأعداد
        if (day != state.todayKey) {
            keep()
            meter = TapMeter.of(Sittings.rate(state.acts)?.perMinute)
            startAt = 0L
            reported = 0
            day = state.todayKey
        }
        vm.isgTap(slot, 1)
        if (startAt == 0L) startAt = System.currentTimeMillis()
        meter.tap(SystemClock.elapsedRealtime())
        if (meter.count % 100 == 0) keep()
        if (s.haptic) {
            val n = today.count + 1
            haptic.performHapticFeedback(if (n % 100 == 0) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove)
        }
        if (s.sound) view.playSoundEffect(SoundEffectConstants.CLICK)
    }

    // الزخرفة تدور قليلًا مع كل استغفار، كحبّات السبحة
    val reduced = Wird.reducedMotion
    val turn by animateFloatAsState(
        if (reduced) 0f else (big % 240) * 1.5f,
        spring(dampingRatio = 0.8f, stiffness = 260f),
        label = "turn",
    )
    // لحظة إتمام الورد: تظهر مرة حين يُبلغ الهدف والعدّاد مفتوح
    var celebrate by remember { mutableStateOf(false) }
    var seen by remember { mutableIntStateOf(today.count) }
    LaunchedEffect(today.count) {
        if (seen < s.goal && today.count >= s.goal) celebrate = true
        seen = today.count
    }

    // عند الخروج: جلسة من مئة فأكثر تقول ما كانت، مرة واحدة
    var report by remember(slot) { mutableStateOf(sittingStart) }
    fun leave() {
        keep()
        if (report == null && meter.count >= Sittings.MIN_COUNT) {
            vm.isgFlush()
            report = act()
        } else {
            onClose()
        }
    }
    BackHandler(onBack = ::leave)
    report?.let {
        SittingReport(it, state, onClose)
        return
    }

    val title = slot?.let { Istighfar.SLOTS.getOrNull(it) } ?: "العدّاد الحر"
    val doneDay = today.count >= s.goal
    StatusBarIcons(dark = false)
    Box(
        Modifier
            .fillMaxSize()
            .background(INK_FIELD),
    ) {
        Canvas(Modifier.fillMaxSize().still()) {
            interlace(Color(0xFFC9A24E).copy(alpha = 0.07f), 40.dp.toPx(), 0.8.dp.toPx(), fadeDown = false)
        }
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars),
        ) {
            PageBar(title, ::leave, onDark = true) {
                Text(
                    Istighfar.duration(today.seconds + pending),
                    style = WirdType.label.copy(fontFamily = Alexandria),
                    color = Color(0xFFCFC6AE),
                )
            }
            // مساحة اللمس: كل ما بين الشريط والأزرار
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Button,
                    ) { tap() }
                    .semantics { contentDescription = "المس للاستغفار. العدد ${Istighfar.num(big)}" },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    s.form,
                    style = WirdType.quran.copy(fontFamily = Amiri, fontSize = 28.sp, lineHeight = 46.sp),
                    color = Color(0xFFE8C77A),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = Gutter),
                )
                Spacer(Modifier.height(18.dp))
                Shamsa(
                    size = 310.dp,
                    progress = if (bigTarget > 0) big.toFloat() / bigTarget else 0f,
                    plate = true,
                    plateRadius = 52f,
                    rotation = { turn },
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            Istighfar.num(big),
                            style = WirdType.stat.copy(fontSize = if (big >= 10_000) 38.sp else 46.sp, lineHeight = 50.sp).fixedScale(),
                            color = INK_FIELD,
                            maxLines = 1,
                        )
                        Text(
                            "من ${Istighfar.num(bigTarget)}",
                            style = WirdType.small.copy(fontSize = 12.sp).fixedScale(),
                            color = Color(0xFF5E5B4C),
                        )
                    }
                }
                Spacer(Modifier.height(18.dp))
                Text(
                    when {
                        paused && idle -> "الوقت متوقف، والعدّ جاهز. المس وأكمل"
                        paused -> "متوقف مؤقتًا. المس للمتابعة"
                        slot != null && slotTarget > 0 && slotCount >= slotTarget && !doneDay -> "تمّت جلسة $title. يمكنك المتابعة"
                        doneDay -> Istighfar.DONE
                        else -> "ورد اليوم: ${Istighfar.num(today.count)} من ${Istighfar.num(s.goal)}"
                    },
                    style = WirdType.label,
                    color = if (doneDay || paused) Color(0xFFE8C77A) else Color(0xFFCFC6AE),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = Gutter),
                )
            }
            // لمن تعبت يده: يكمل من هنا والهاتف بجانبه
            Text(
                "أكمل بلا لمس",
                style = WirdType.label.copy(fontWeight = FontWeight.SemiBold),
                color = Color(0xFFE8C77A),
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .press(haptic = true, label = "أكمل بلا لمس") {
                        vm.isgFlush()
                        onPace()
                    }
                    .padding(horizontal = 24.dp, vertical = 14.dp),
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = Gutter, end = Gutter, bottom = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                DarkButton("تراجع", Modifier.weight(1f), enabled = big > 0) {
                    vm.isgTap(slot, -1)
                    meter.undo()
                }
                DarkButton(if (paused) "متابعة" else "إيقاف", Modifier.weight(1f)) {
                    paused = !paused
                    idle = false
                    lastTap = System.currentTimeMillis()
                }
                DarkButton("تصحيح", Modifier.weight(1f)) { editing = true }
            }
        }
    }
    AnimatedVisibility(
        visible = celebrate,
        enter = fadeIn(tween(if (reduced) 0 else 420)),
        exit = fadeOut(tween(if (reduced) 0 else 260)),
    ) {
        DayDone(today.count, reduced) { celebrate = false }
    }
    if (editing) {
        NumberDialog(
            title = "عدد استغفار اليوم",
            initial = today.count,
            max = Istighfar.MAX_DAY,
            note = "يغيّر عدد اليوم كله، ولا يمسّ الأيام السابقة ولا الجلسات.",
            onDismiss = { editing = false },
        ) {
            vm.isgSetToday(it)
            editing = false
        }
    }
}

/** لحظة هادئة: الشمسة تتذهّب وتستقر، ثم «تمّ وردك اليوم». */
@Composable
internal fun DayDone(count: Int, reduced: Boolean, onDismiss: () -> Unit) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val grow by animateFloatAsState(if (shown || reduced) 1f else 0.55f, tween(if (reduced) 0 else 900), label = "grow")
    val spin by animateFloatAsState(if (shown || reduced) 0f else -45f, tween(if (reduced) 0 else 1100), label = "spin")
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(Unit) { haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
    Box(
        Modifier
            .fillMaxSize()
            .background(INK_FIELD.copy(alpha = 0.97f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(
                androidx.compose.ui.graphics.Brush.radialGradient(
                    listOf(Color(0xFFE8C77A).copy(alpha = 0.28f), Color.Transparent),
                    center = center,
                    radius = size.minDimension * 0.6f,
                ),
                radius = size.minDimension * 0.6f,
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 32.dp)) {
            Box(Modifier.graphicsLayer { scaleX = grow; scaleY = grow }) {
                Shamsa(size = 240.dp, rotation = { spin })
            }
            Spacer(Modifier.height(24.dp))
            Text("تمّ وردك اليوم", style = WirdType.section.copy(fontSize = 34.sp, lineHeight = 44.sp), color = VELLUM)
            Spacer(Modifier.height(8.dp))
            Text(
                "${Istighfar.num(count)} استغفار. يمكنك المتابعة، وكل زيادة تُسجَّل.",
                style = WirdType.body,
                color = Color(0xFFCFC6AE),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(14.dp))
            Text(
                "﴿${Istighfar.AYAH}﴾",
                style = WirdType.quran.copy(fontSize = 21.sp, lineHeight = 38.sp),
                color = Color(0xFFE8C77A),
                textAlign = TextAlign.Center,
            )
            Text(Istighfar.AYAH_SOURCE, style = WirdType.small, color = Color(0xFF9C957F))
            Spacer(Modifier.height(26.dp))
            Box(
                Modifier
                    .heightIn(min = 52.dp)
                    .background(VELLUM)
                    .press(haptic = true, label = "الحمد لله", onClick = onDismiss)
                    .padding(horizontal = 36.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("الحمد لله", style = WirdType.body.copy(fontWeight = FontWeight.Bold), color = INK_FIELD)
            }
        }
    }
}
