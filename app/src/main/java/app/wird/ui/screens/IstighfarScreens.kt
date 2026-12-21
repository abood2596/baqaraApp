package app.wird.ui.screens

import android.view.SoundEffectConstants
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
import app.wird.domain.Istighfar
import app.wird.domain.SpeedTest
import app.wird.ui.WirdActions
import app.wird.ui.WirdState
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
import app.wird.ui.components.press
import app.wird.ui.components.westernDigits
import app.wird.ui.theme.Alexandria
import app.wird.ui.theme.Amiri
import app.wird.ui.theme.Wird
import app.wird.ui.theme.WirdType
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalDateTime

/** صفحات نظام الاستغفار التي تفتح فوق التطبيق كله. */
object IsgRoute {
    const val SPEED = "speed"
    const val LOG = "log"
    const val REPORTS = "reports"
    const val SETTINGS = "settings"
    fun counter(slot: Int?): String = "counter:${slot ?: -1}"
    fun slotOf(route: String): Int? = route.removePrefix("counter:").toIntOrNull()?.takeIf { it >= 0 }
}

private val INK_FIELD = Color(0xFF14211C)
private val VELLUM = Color(0xFFF6EFDD)

/* ───────────────────────── الصفحة الرئيسية للنظام ───────────────────────── */

/** نظام الاستغفار في تبويب الذكر: ورد اليوم، والجلسات، والرحلة. */
@Composable
fun IstighfarHome(state: WirdState, onOpen: (String) -> Unit) {
    val c = Wird.colors
    val s = state.isgSettings
    val today = state.isgToday
    val total = state.isgTotal
    val pday = state.isgProjectDay
    val pct = if (s.goal > 0) today.count.toFloat() / s.goal else 0f

    Spacer(Modifier.height(14.dp))
    // اللوحة الداكنة: الشمسة بتقدّم اليوم، والعدد، والزر الكبير
    Column(
        Modifier
            .padding(horizontal = Gutter)
            .fillMaxWidth()
            .background(if (c.isDark) c.night else INK_FIELD),
    ) {
        Box {
            Canvas(Modifier.matchParentSize()) {
                interlace(Color(0xFFC9A24E).copy(alpha = 0.12f), 34.dp.toPx(), 0.8.dp.toPx(), fadeDown = false)
            }
            Column(Modifier.padding(18.dp)) {
                Text("نظام الاستغفار", style = WirdType.section.copy(color = VELLUM))
                Text(
                    if (pday > 0) "اليوم $pday من ${s.days} · المرحلة ${Istighfar.phase(pday)}" else "يبدأ المشروع مع أول استغفار",
                    style = WirdType.small,
                    color = Color(0xFFCFC6AE),
                )
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Shamsa(size = 132.dp, progress = pct, plate = true, plateRadius = 46f) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                "${(pct * 100).toInt().coerceAtMost(999)}٪",
                                style = WirdType.statSmall.copy(fontSize = 17.sp).fixedScale(),
                                color = INK_FIELD,
                            )
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        Text("الورد اليومي", style = WirdType.small, color = Color(0xFFCFC6AE))
                        Text(
                            Istighfar.num(today.count),
                            style = WirdType.stat.copy(fontSize = 40.sp, lineHeight = 44.sp).fixedScale(),
                            color = VELLUM,
                            maxLines = 1,
                        )
                        Text("من ${Istighfar.num(s.goal)}", style = WirdType.label, color = Color(0xFFCFC6AE))
                        if (today.extra > 0) Text("+${Istighfar.num(today.extra)} زيادة", style = WirdType.small, color = Color(0xFFE8C77A))
                        if (today.seconds > 0) Text(Istighfar.duration(today.seconds), style = WirdType.small, color = Color(0xFFCFC6AE))
                    }
                }
                Spacer(Modifier.height(16.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .background(VELLUM)
                        .press(haptic = true, label = "ادخل المسبحة") { onOpen(IsgRoute.counter(isgNextSlot(state))) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("ادخل المسبحة", style = WirdType.body.copy(fontWeight = FontWeight.Bold, fontSize = 16.sp), color = INK_FIELD)
                }
            }
        }
    }

    var slotsOpen by rememberFold("isg_slots")
    FoldHeader("جلسات اليوم", "${Istighfar.num(s.planTotal)} على ${Istighfar.SLOTS.size}", slotsOpen, onToggle = { slotsOpen = !slotsOpen })
    FoldBody(slotsOpen) {
        Istighfar.SLOTS.forEachIndexed { i, name ->
            val target = s.slots[i]
            val done = today.slots[i]
            SlotRow(name, done, target) { onOpen(IsgRoute.counter(i)) }
        }
        Row(
            Modifier
                .padding(horizontal = Gutter)
                .fillMaxWidth()
                .press(haptic = true, label = "العدّاد الحر") { onOpen(IsgRoute.counter(null)) }
                .padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("العدّاد الحر", style = WirdType.body, color = c.ink)
                Text("بلا جلسات، يُضاف لورد اليوم مباشرة", style = WirdType.small, color = c.muted)
            }
            Text("←", style = WirdType.value, color = c.accent)
        }
        Hairline(Modifier.padding(horizontal = Gutter))
    }

    SectionHeader("رحلة ${shortNum(s.target)}", "${Istighfar.num(total)} حتى الآن", numeric = true)
    Column(Modifier.padding(horizontal = Gutter, vertical = 12.dp)) {
        Bar((total.toDouble() / s.target).toFloat())
        Spacer(Modifier.height(8.dp))
        val next = Istighfar.nextMilestone(total)
        Text(
            if (next != null) "المحطة القادمة: ${next.title}، بقي ${Istighfar.num(next.count - total)}" else "بلغتَ كل المحطات. الحمد لله.",
            style = WirdType.label,
            color = c.ink,
        )
        if (pday > 0) {
            val left = (s.target - total).coerceAtLeast(0)
            val daysLeft = (s.days - pday + 1).coerceAtLeast(0)
            Text(
                if (left > 0 && daysLeft > 0) {
                    "لتبلغ الهدف في مدة المشروع: نحو ${Istighfar.num((left + daysLeft - 1) / daysLeft)} في اليوم"
                } else {
                    "الأعداد تنظيمية، والعبادة هي الغاية"
                },
                style = WirdType.small,
                color = c.muted,
            )
        }
    }

    Spacer(Modifier.height(6.dp))
    Row(
        Modifier
            .padding(horizontal = Gutter)
            .fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        listOf("السجل" to IsgRoute.LOG, "التقارير" to IsgRoute.REPORTS, "السرعة" to IsgRoute.SPEED, "الإعدادات" to IsgRoute.SETTINGS)
            .forEach { (t, r) -> LineButton(t, Modifier.weight(1f), minHeight = 48.dp) { onOpen(r) } }
    }
    Spacer(Modifier.height(10.dp))
    Note(Istighfar.PRINCIPLE)
}

/** بطاقة الاستغفار في شاشة اليوم: الشمسة بتقدّم الورد، ولمسة تفتح المسبحة. */
@Composable
fun IstighfarTodayCard(state: WirdState, onOpen: () -> Unit) {
    val c = Wird.colors
    val s = state.isgSettings
    val t = state.isgToday
    val pct = if (s.goal > 0) t.count.toFloat() / s.goal else 0f
    Row(
        Modifier
            .padding(horizontal = Gutter)
            .fillMaxWidth()
            .background(if (c.isDark) c.night else INK_FIELD)
            .press(haptic = true, label = "الاستغفار: ${t.count} من ${s.goal}. افتح المسبحة", onClick = onOpen)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Shamsa(size = 64.dp, progress = pct)
        Column(Modifier.weight(1f)) {
            Text("ورد الاستغفار", style = WirdType.body.copy(fontWeight = FontWeight.SemiBold), color = VELLUM)
            Text(
                isgNowLine(state),
                style = WirdType.small,
                color = Color(0xFFCFC6AE),
            )
        }
        Text("←", style = WirdType.value, color = Color(0xFFFF7A3D))
    }
}

/** سطر الجلسة الحالية في بطاقة اليوم: أين أنت الآن من وردك. */
fun isgNowLine(state: WirdState): String {
    val s = state.isgSettings
    val t = state.isgToday
    val total = "${Istighfar.num(t.count)} من ${Istighfar.num(s.goal)}"
    if (t.met) return "$total · تمّ وردك"
    val slot = isgNextSlot(state) ?: return "$total · افتح المسبحة"
    return "جلسة ${Istighfar.SLOTS[slot]}: ${Istighfar.num(t.slots[slot])} من ${Istighfar.num(s.slots[slot])} · اليوم $total"
}

/** أول جلسة لم تكتمل بعد، وإلا فالعدّاد الحر. */
fun isgNextSlot(state: WirdState): Int? {
    val s = state.isgSettings
    val t = state.isgToday
    return s.slots.indices.firstOrNull { s.slots[it] > 0 && t.slots[it] < s.slots[it] }
}

private fun shortNum(n: Int): String = when {
    n % 1_000_000 == 0 -> if (n == 1_000_000) "المليون" else "${n / 1_000_000} مليون"
    else -> Istighfar.num(n)
}

@Composable
private fun SlotRow(name: String, done: Int, target: Int, onClick: () -> Unit) {
    val c = Wird.colors
    val complete = target > 0 && done >= target
    Column(Modifier.padding(horizontal = Gutter)) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 58.dp)
                .press(haptic = true, label = "$name: $done من $target", onClick = onClick)
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(name, style = WirdType.body, color = c.ink)
                Spacer(Modifier.height(6.dp))
                Bar(if (target > 0) done.toFloat() / target else 0f, height = 3.dp)
            }
            Text(
                "${Istighfar.num(done)} من ${Istighfar.num(target)}",
                style = WirdType.label.copy(fontFamily = Alexandria),
                color = if (complete) c.ink else c.muted,
            )
            CheckSquare(complete, size = 22.dp)
        }
        Hairline()
    }
}

/** شريط تقدّم بالحُمرة على خط رفيع. */
@Composable
private fun Bar(value: Float, height: androidx.compose.ui.unit.Dp = 4.dp, onDark: Boolean = false) {
    val c = Wird.colors
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(height),
    ) {
        drawRect(if (onDark) Color.White.copy(alpha = 0.2f) else c.line)
        val w = size.width * value.coerceIn(0f, 1f)
        // من اليمين في الواجهة العربية
        drawRect(c.accent, topLeft = Offset(size.width - w, 0f), size = Size(w, size.height))
    }
}

/* ───────────────────────── إطار الصفحات الكاملة ───────────────────────── */

/** يعرض صفحة النظام المطلوبة فوق التطبيق كله. */
@Composable
fun IsgOverlay(route: String, state: WirdState, vm: WirdActions, onClose: () -> Unit, onOpen: (String) -> Unit) {
    BackHandler(onBack = onClose)
    when {
        route.startsWith("counter") -> CounterPage(IsgRoute.slotOf(route), state, vm, onClose)
        route == IsgRoute.SPEED -> SpeedPage(state, vm, onClose)
        route == IsgRoute.LOG -> LogPage(state, vm, onClose)
        route == IsgRoute.REPORTS -> ReportsPage(state, onClose)
        route == IsgRoute.SETTINGS -> SettingsPage(state, vm, onClose)
        else -> onClose()
    }
}

@Composable
private fun Page(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val c = Wird.colors
    Column(
        Modifier
            .fillMaxSize()
            .background(c.paper)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        PageBar(title, onBack)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(bottom = 32.dp),
            content = content,
        )
    }
}

@Composable
private fun PageBar(title: String, onBack: () -> Unit, onDark: Boolean = false, trailing: @Composable () -> Unit = {}) {
    val c = Wird.colors
    val ink = if (onDark) VELLUM else c.ink
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .height(60.dp)
                .padding(start = 6.dp, end = Gutter),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(48.dp)
                    .press(label = "رجوع", onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Text("→", style = WirdType.value, color = ink)
            }
            ShamsaMark(size = 22.dp)
            Spacer(Modifier.width(8.dp))
            Text(title, style = WirdType.section, color = ink, modifier = Modifier.weight(1f), maxLines = 1)
            trailing()
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(if (onDark) Color(0xFFB8862B).copy(alpha = 0.6f) else c.ink),
        )
    }
}

/* ───────────────────────── المسبحة ───────────────────────── */

/**
 * أبسط شاشة في التطبيق: رقم كبير، ومساحة لمس واسعة، والصيغة، والهدف، وتراجع وإيقاف ووقت.
 * يتوقف الوقت تلقائيًا بعد دقيقة بلا لمس، ولا يُحسب أي لمس أثناء الإيقاف.
 */
@Composable
private fun CounterPage(slot: Int?, state: WirdState, vm: WirdActions, onClose: () -> Unit) {
    val s = state.isgSettings
    val today = state.isgToday
    val slotCount = slot?.let { today.slots.getOrNull(it) } ?: 0
    val slotTarget = slot?.let { s.slots.getOrNull(it) } ?: 0
    val big = if (slot != null) slotCount else today.count
    val bigTarget = if (slot != null) slotTarget else s.goal

    var paused by rememberSaveable { mutableStateOf(false) }
    var lastTap by remember { mutableLongStateOf(System.currentTimeMillis()) }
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
    // الوقت: ثانية بثانية ما دام العدّاد يعمل، ويُحفظ كل 15 ثانية وعند الخروج
    LaunchedEffect(paused) {
        while (!paused) {
            delay(1_000)
            if (System.currentTimeMillis() - lastTap > 60_000) {
                paused = true
            } else {
                pending++
                if (pending >= 15) {
                    add(pending)
                    pending = 0
                }
            }
        }
    }
    DisposableEffect(Unit) {
        onDispose { if (pending > 0) add(pending) }
    }
    LaunchedEffect(paused) {
        if (paused && pending > 0) {
            add(pending)
            pending = 0
        }
    }

    fun tap() {
        if (paused) {
            paused = false
            lastTap = System.currentTimeMillis()
            return
        }
        lastTap = System.currentTimeMillis()
        vm.isgTap(slot, 1)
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

    val title = slot?.let { Istighfar.SLOTS.getOrNull(it) } ?: "العدّاد الحر"
    val doneDay = today.count >= s.goal
    Box(
        Modifier
            .fillMaxSize()
            .background(INK_FIELD),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            interlace(Color(0xFFC9A24E).copy(alpha = 0.07f), 40.dp.toPx(), 0.8.dp.toPx(), fadeDown = false)
        }
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars),
        ) {
            PageBar(title, onClose, onDark = true) {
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
                    rotation = turn,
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
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Gutter, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                DarkButton("تراجع", Modifier.weight(1f), enabled = big > 0) { vm.isgTap(slot, -1) }
                DarkButton(if (paused) "متابعة" else "إيقاف", Modifier.weight(1f)) {
                    paused = !paused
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
private fun DayDone(count: Int, reduced: Boolean, onDismiss: () -> Unit) {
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
                Shamsa(size = 240.dp, rotation = spin)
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

@Composable
private fun DarkButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier
            .heightIn(min = 52.dp)
            .border(1.5.dp, Color(0xFFE8C77A).copy(alpha = if (enabled) 0.7f else 0.25f))
            .press(enabled = enabled, haptic = true, label = text, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = WirdType.label.copy(fontWeight = FontWeight.SemiBold), color = VELLUM.copy(alpha = if (enabled) 1f else 0.4f))
    }
}

/* ───────────────────────── اختبار السرعة ───────────────────────── */

@Composable
private fun SpeedPage(state: WirdState, vm: WirdActions, onClose: () -> Unit) {
    val c = Wird.colors
    val tests = state.isg.tests
    val rate = Istighfar.rate(tests)
    var running by remember { mutableStateOf(false) }
    var startAt by remember { mutableLongStateOf(0L) }
    var elapsed by remember { mutableLongStateOf(0L) }
    var count by remember { mutableIntStateOf(0) }
    var last by remember { mutableStateOf<SpeedTest?>(null) }
    val haptic = LocalHapticFeedback.current

    LaunchedEffect(running) {
        while (running) {
            elapsed = System.currentTimeMillis() - startAt
            delay(37)
        }
    }

    Page("قياس السرعة", onClose) {
        Spacer(Modifier.height(14.dp))
        Note(Istighfar.SPEED_NOTE)
        Spacer(Modifier.height(14.dp))
        Column(
            Modifier
                .padding(horizontal = Gutter)
                .fillMaxWidth()
                .heightIn(min = 260.dp)
                .background(INK_FIELD)
                .press(enabled = running, label = "المس مع كل استغفار") {
                    count++
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(Istighfar.stopwatch(elapsed), style = WirdType.stat.copy(fontSize = 44.sp, lineHeight = 48.sp).fixedScale(), color = VELLUM)
            Spacer(Modifier.height(8.dp))
            Text(Istighfar.num(count), style = WirdType.stepper.fixedScale(), color = Color(0xFFE8C77A))
            Text(if (running) "المس هنا مع كل استغفار" else "عدد الاختبار", style = WirdType.small, color = Color(0xFFCFC6AE))
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.padding(horizontal = Gutter), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!running) {
                InkButton("ابدأ الاختبار", Modifier.weight(1f)) {
                    count = 0
                    elapsed = 0
                    startAt = System.currentTimeMillis()
                    last = null
                    running = true
                }
            } else {
                InkButton("أنهِ الاختبار", Modifier.weight(1f)) {
                    running = false
                    val ms = System.currentTimeMillis() - startAt
                    elapsed = ms
                    if (count > 0 && ms > 0) {
                        val t = SpeedTest(LocalDateTime.now().withNano(0).toString(), count, ms)
                        vm.isgAddTest(t)
                        last = t
                    }
                }
            }
        }
        last?.let { t ->
            Spacer(Modifier.height(12.dp))
            Text(
                "${Istighfar.num(t.count)} استغفارًا في ${Istighfar.stopwatch(t.millis)}: ${"%.1f".format(java.util.Locale.US, t.perMinute)} في الدقيقة",
                style = WirdType.body,
                color = c.ink,
                modifier = Modifier.padding(horizontal = Gutter),
            )
        }

        SectionHeader("متوسط سرعتك", "${tests.size} اختبار", numeric = false)
        if (rate == null) {
            Note("لم تجرِ اختبارًا بعد. جرّب دقيقة واحدة بلفظ واضح، وكرّرها في أوقات مختلفة.")
        } else {
            val mins = Istighfar.minutesFor(state.isgSettings.goal, rate) ?: 0
            IsgStats(
            listOf(
                    "%.1f".format(java.util.Locale.US, rate) to "استغفار في الدقيقة",
                    Istighfar.durationShort(mins * 60) to "تقدير ورد ${Istighfar.num(state.isgSettings.goal)}",
                ),
            )
            Note("المتوسط موزون من كل الاختبارات. التقدير حسابي، والتعب والراحة يزيدان المدة.")
            Spacer(Modifier.height(6.dp))
            tests.withIndex().reversed().forEach { (i, t) ->
                Column(Modifier.padding(horizontal = Gutter)) {
                    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "${Istighfar.num(t.count)} في ${Istighfar.stopwatch(t.millis)}",
                                style = WirdType.body.copy(fontFamily = Alexandria),
                                color = c.ink,
                            )
                            Text(
                                (runCatching { Fmt.date(LocalDateTime.parse(t.at).toLocalDate()) }.getOrDefault(t.at.take(10))) +
                                    " · " + "%.1f".format(java.util.Locale.US, t.perMinute) + " في الدقيقة",
                                style = WirdType.small,
                                color = c.muted,
                            )
                        }
                        Text(
                            "حذف",
                            style = WirdType.label,
                            color = c.accent,
                            modifier = Modifier
                                .press(label = "حذف الاختبار") { vm.isgDeleteTest(i) }
                                .padding(12.dp),
                        )
                    }
                    Hairline()
                }
            }
        }
    }
}

/* ───────────────────────── السجل اليومي ───────────────────────── */

@Composable
private fun LogPage(state: WirdState, vm: WirdActions, onClose: () -> Unit) {
    val c = Wird.colors
    val start = state.isgStart
    val days = remember(state.dhikr, state.isg) {
        // اليوم دائمًا في أعلى السجل، ولو بلا استغفار بعد
        (state.isgDays.associateBy { it.key } + (state.todayKey to state.isgToday)).values.sortedByDescending { it.key }
    }
    var noteFor by remember { mutableStateOf<IsgDay?>(null) }
    Page("سجل الاستغفار", onClose) {
        Spacer(Modifier.height(8.dp))
        Note("المس أي يوم لتكتب ملاحظة خاصة. الملاحظات على جهازك وفي نسختك الاحتياطية فقط.")
        days.forEach { d ->
            val date = Fmt.parseKey(d.key)
            val n = if (start != null && date != null) Istighfar.projectDay(start, date) else 0
            Column(Modifier.padding(horizontal = Gutter)) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .press(haptic = true, label = "ملاحظة ${d.key}") { noteFor = d }
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            (if (n > 0) "اليوم $n · " else "") + (date?.let { Fmt.date(it) } ?: d.key),
                            style = WirdType.body.copy(fontWeight = FontWeight.SemiBold),
                            color = c.ink,
                        )
                        Text(
                            buildString {
                                append("${Istighfar.num(d.count)} من ${Istighfar.num(d.goal)}")
                                if (d.extra > 0) append(" · زيادة ${Istighfar.num(d.extra)}")
                                if (d.sessions > 0) append(" · ${d.sessions} جلسات")
                                if (d.seconds > 0) append(" · ${Istighfar.duration(d.seconds)}")
                            },
                            style = WirdType.small,
                            color = c.muted,
                        )
                        d.note?.let { Text("«$it»", style = WirdType.note, color = c.ink) }
                    }
                    StatusTag(d)
                }
                Hairline()
            }
        }
    }
    noteFor?.let { d ->
        NoteDialog(d, onDismiss = { noteFor = null }) {
            vm.isgNote(d.key, it)
            noteFor = null
        }
    }
}

@Composable
private fun StatusTag(d: IsgDay) {
    val c = Wird.colors
    val on = d.met
    Box(
        Modifier
            .background(if (on) c.ink else Color.Transparent)
            .border(1.dp, if (on) c.ink else c.line)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(d.status, style = WirdType.small.copy(fontWeight = FontWeight.SemiBold), color = if (on) c.paper else c.muted)
    }
}

@Composable
private fun NoteDialog(d: IsgDay, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    val c = Wird.colors
    var text by remember { mutableStateOf(d.note.orEmpty()) }
    EditorialDialog("ملاحظة اليوم", onDismiss, { onSave(text) }) {
        Text("خاصة بك، لا تظهر لأحد.", style = WirdType.small, color = c.muted)
        Spacer(Modifier.height(10.dp))
        BasicTextField(
            value = text,
            onValueChange = { text = it.take(600) },
            textStyle = WirdType.body.copy(color = c.ink),
            cursorBrush = SolidColor(c.accent),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 96.dp)
                .border(1.dp, c.line)
                .padding(12.dp)
                .semantics { contentDescription = "نص الملاحظة" },
        )
        Spacer(Modifier.height(10.dp))
        Istighfar.NOTE_IDEAS.forEach { idea ->
            Text(
                "+ $idea",
                style = WirdType.label,
                color = c.ink,
                modifier = Modifier
                    .fillMaxWidth()
                    .press(label = idea) { text = if (text.isBlank()) idea else "$text، $idea" }
                    .padding(vertical = 8.dp),
            )
        }
    }
}

/* ───────────────────────── التقارير ───────────────────────── */

@Composable
private fun ReportsPage(state: WirdState, onClose: () -> Unit) {
    val c = Wird.colors
    val s = state.isgSettings
    val all = remember(state.dhikr, state.isg) { state.isgDays }
    val today = state.today
    val week = Istighfar.report(all, today.minusDays(6), today)
    val month = Istighfar.report(all, today.minusDays(29), today)
    val start = state.isgStart
    val pday = state.isgProjectDay
    val met = all.filter { it.met }.map { it.key }.toSet()

    Page("التقارير", onClose) {
        SectionHeader("اليوم")
        IsgStats(
            listOf(
                Istighfar.num(state.isgToday.count) to "من ${Istighfar.num(s.goal)}",
                "${if (s.goal > 0) state.isgToday.count * 100 / s.goal else 0}٪" to "من الهدف",
                Istighfar.durationShort(state.isgToday.seconds) to "الوقت",
            ),
        )
        SectionHeader("الأسبوع")
        IsgStats(
            listOf(
                "${week.metDays}/7" to "أيام اكتمل فيها الورد",
                Istighfar.num(week.total) to "استغفار",
                Istighfar.num(week.avgDaily) to "متوسط اليوم",
            ),
        )
        WeekDots(all, today)
        SectionHeader("آخر 14 يومًا", "الخط: هدفك")
        DailyBars(all, today, s.goal)
        SectionHeader("الشهر")
        IsgStats(
            listOf(
                "${month.metPercent}٪" to "أيام الهدف من 30",
                Istighfar.num(month.total) to "استغفار",
                Istighfar.durationShort(month.avgSeconds) to "متوسط الوقت",
            ),
        )
        SectionHeader("منذ البداية")
        IsgStats(
            listOf(
                Istighfar.num(state.isgTotal) to "الإجمالي",
                "${Istighfar.streak(met, today)}" to "أيام متتالية الآن",
                "${Istighfar.longest(met)}" to "أطول مواظبة",
            ),
        )
        CumulativeLine(all, s.target)

        if (start != null) {
            listOf(1, 2).forEach { ph ->
                val from = start.plusDays(((ph - 1) * Istighfar.PHASE).toLong())
                val lastDay = (ph * Istighfar.PHASE).coerceAtMost(s.days)
                val to = start.plusDays((lastDay - 1).toLong())
                if (from <= today && lastDay > (ph - 1) * Istighfar.PHASE) {
                    val r = Istighfar.report(all, from, minOf(to, today))
                    val finished = today > to
                    SectionHeader(
                        if (ph == 1) "المرحلة الأولى: تأسيس العادة" else "المرحلة الثانية: تثبيت العادة",
                        if (finished) "اكتملت" else "حتى الآن",
                    )
                    IsgStats(
            listOf(
                            Istighfar.num(r.total) to "استغفار",
                            "${r.metDays}" to "أيام اكتمل فيها الورد",
                            Istighfar.num(r.avgDaily) to "متوسط اليوم",
                        ),
                    )
                    IsgStats(
            listOf(
                            "${r.longest}" to "أطول مواظبة",
                            Istighfar.durationShort(r.avgSeconds) to "متوسط الوقت",
                            (Istighfar.rate(state.isg.tests)?.let { "%.1f".format(java.util.Locale.US, it) } ?: "—") to "السرعة/دقيقة",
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
        if (pday > 0) Spacer(Modifier.height(8.dp))
        Note("مؤشر المواظبة لتنظيم وقتك فقط، ولا يقيس صلاح أحد ولا قربه من الله. لا عقوبة على يوم فاتك.")
    }
}

@Composable
private fun WeekDots(all: List<IsgDay>, today: LocalDate) {
    val c = Wird.colors
    val map = all.associateBy { it.key }
    Row(
        Modifier
            .padding(horizontal = Gutter, vertical = 10.dp)
            .fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        (6 downTo 0).forEach { i ->
            val d = today.minusDays(i.toLong())
            val day = map[Fmt.key(d)]
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier
                        .size(30.dp)
                        .background(
                            when {
                                day?.met == true -> c.ink
                                (day?.count ?: 0) > 0 -> c.accent.copy(alpha = 0.25f)
                                else -> Color.Transparent
                            },
                        )
                        .border(1.dp, if (i == 0) c.accent else c.line),
                )
                Spacer(Modifier.height(4.dp))
                Text(Fmt.shortDay(d), style = WirdType.small.copy(fontSize = 10.sp), color = c.muted)
            }
        }
    }
}

@Composable
private fun DailyBars(all: List<IsgDay>, today: LocalDate, goal: Int) {
    val c = Wird.colors
    val map = all.associateBy { it.key }
    val values = (13 downTo 0).map { map[Fmt.key(today.minusDays(it.toLong()))]?.count ?: 0 }
    val top = maxOf(values.maxOrNull() ?: 0, goal, 1).toFloat()
    Canvas(
        Modifier
            .padding(horizontal = Gutter, vertical = 12.dp)
            .fillMaxWidth()
            .height(140.dp)
            .semantics { contentDescription = "الاستغفار في آخر 14 يومًا" },
    ) {
        val n = values.size
        val gap = 4.dp.toPx()
        val w = (size.width - gap * (n - 1)) / n
        values.forEachIndexed { i, v ->
            val h = size.height * (v / top)
            // الأحدث على اليسار في الواجهة العربية
            val x = size.width - (i + 1) * w - i * gap
            drawRect(
                if (v >= goal && goal > 0) c.ink else c.accent.copy(alpha = if (v > 0) 0.7f else 0.15f),
                topLeft = Offset(x, size.height - h),
                size = Size(w, maxOf(h, 2f)),
            )
        }
        val gy = size.height * (1f - goal / top)
        drawLine(c.gold, Offset(0f, gy), Offset(size.width, gy), 1.5.dp.toPx(), StrokeCap.Butt)
    }
}

@Composable
private fun CumulativeLine(all: List<IsgDay>, target: Int) {
    val c = Wird.colors
    if (all.isEmpty()) return
    var run = 0L
    val pts = all.sortedBy { it.key }.map { run += it.count; run }
    val top = maxOf(pts.last(), 1L).toFloat()
    Column(Modifier.padding(horizontal = Gutter, vertical = 12.dp)) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(120.dp)
                .semantics { contentDescription = "الاستغفار التراكمي" },
        ) {
            val path = Path()
            pts.forEachIndexed { i, v ->
                val x = if (pts.size == 1) size.width else size.width - size.width * i / (pts.size - 1)
                val y = size.height * (1f - v / top)
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawLine(c.line, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
            val fill = Path().apply {
                addPath(path)
                lineTo(0f, size.height)
                lineTo(size.width, size.height)
                close()
            }
            drawPath(
                fill,
                androidx.compose.ui.graphics.Brush.verticalGradient(listOf(c.accent.copy(alpha = 0.22f), Color.Transparent)),
            )
            drawPath(path, c.accent, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "${Istighfar.num(pts.last())} من ${Istighfar.num(target)} · ${(pts.last() * 100 / maxOf(target, 1))}٪",
            style = WirdType.small.copy(fontFamily = Alexandria),
            color = c.muted,
        )
    }
}

/** صف أرقام مختصر يتسع لأعداد طويلة دون قصّ. */
@Composable
private fun IsgStats(items: List<Pair<String, String>>) {
    val c = Wird.colors
    Row(
        Modifier
            .padding(horizontal = Gutter)
            .fillMaxWidth()
            .height(androidx.compose.foundation.layout.IntrinsicSize.Min),
    ) {
        items.forEachIndexed { i, (v, l) ->
            if (i > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(c.line))
            Column(
                Modifier
                    .weight(1f)
                    .padding(top = 14.dp, bottom = 12.dp)
                    .padding(start = if (i > 0) 12.dp else 0.dp, end = 6.dp),
            ) {
                Text(v, style = WirdType.statSmall.copy(fontSize = 24.sp, lineHeight = 28.sp).fixedScale(), color = c.ink, maxLines = 1)
                Spacer(Modifier.height(4.dp))
                Text(l, style = WirdType.small, color = c.muted)
            }
        }
    }
    Hairline(Modifier.padding(horizontal = Gutter))
}

/* ───────────────────────── الإعدادات ───────────────────────── */

@Composable
private fun SettingsPage(state: WirdState, vm: WirdActions, onClose: () -> Unit) {
    val c = Wird.colors
    val s = state.isgSettings
    var edit by remember { mutableStateOf<String?>(null) }
    Page("إعدادات الاستغفار", onClose) {
        SectionHeader("الأهداف")
        ValueRow("الهدف اليومي", Istighfar.num(s.goal)) { edit = "goal" }
        ValueRow("مدة المشروع", "${s.days} يوم") { edit = "days" }
        ValueRow("الهدف التراكمي", Istighfar.num(s.target)) { edit = "target" }
        Note("تغيير الهدف لا يمسّ الأيام السابقة ولا الإجمالي. هدف اليوم يتبع الجديد.")

        SectionHeader("توزيع الجلسات", "${Istighfar.num(s.planTotal)} من ${Istighfar.num(s.goal)}")
        Istighfar.SLOTS.forEachIndexed { i, name -> ValueRow(name, Istighfar.num(s.slots[i])) { edit = "slot$i" } }
        Row(Modifier.padding(horizontal = Gutter, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LineButton("وزّع الهدف على الجلسات", Modifier.weight(1f)) {
                vm.isgSettings(s.copy(plan = Istighfar.scalePlan(s.slots, s.goal)))
            }
        }
        Note("أسماء الجلسات اقتراحات للتنظيم، وليست أوقاتًا مخصوصة. يمكنك ترك الجلسات واستعمال العدّاد الحر.")

        SectionHeader("الصيغة")
        Istighfar.FORMS.forEach { f ->
            Column(Modifier.padding(horizontal = Gutter)) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .press(role = Role.RadioButton, haptic = true, label = f) { vm.isgSettings(s.copy(form = f)) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(f, style = WirdType.quran.copy(fontSize = 20.sp, lineHeight = 34.sp), color = c.ink, modifier = Modifier.weight(1f))
                    CheckSquare(s.form == f, size = 22.dp)
                }
                Hairline()
            }
        }
        Note("العدّاد لصيغة واحدة تختارها. الصيغ الأخرى في تبويب الذكر لها عدّها الخاص ولا تُخلط بهذا العدّاد.")

        SectionHeader("اللمس")
        ToggleRow("اهتزاز خفيف مع كل استغفار", s.haptic) { vm.isgSettings(s.copy(haptic = it)) }
        ToggleRow("صوت لمسة خفيف", s.sound) { vm.isgSettings(s.copy(sound = it)) }
        Note("الصوت يتبع إعداد «أصوات اللمس» في هاتفك.")

        SectionHeader("المشروع")
        ValueRow(
            "بداية المشروع",
            state.isgStart?.let { Fmt.date(it) } ?: "مع أول استغفار",
        ) { edit = "start" }
    }

    when (val e = edit) {
        null -> Unit
        "start" -> EditorialDialog(
            "ابدأ المشروع من اليوم",
            onDismiss = { edit = null },
            onConfirm = {
                vm.isgSettings(s.copy(start = state.todayKey))
                edit = null
            },
            confirmText = "ابدأ من اليوم",
        ) {
            Text(
                "يصير اليوم هو اليوم الأول. السجل والإجمالي يبقيان كما هما ولا يُحذف شيء.",
                style = WirdType.bodyRegular,
                color = c.ink,
            )
        }
        else -> {
            val (title, initial, max) = when {
                e == "goal" -> Triple("الهدف اليومي", s.goal, Istighfar.MAX_DAY)
                e == "days" -> Triple("مدة المشروع بالأيام", s.days, 3_650)
                e == "target" -> Triple("الهدف التراكمي", s.target, 100_000_000)
                else -> {
                    val i = e.removePrefix("slot").toIntOrNull() ?: 0
                    Triple(Istighfar.SLOTS.getOrElse(i) { "" }, s.slots.getOrElse(i) { 0 }, Istighfar.MAX_DAY)
                }
            }
            NumberDialog(title, initial, max, if (e.startsWith("slot")) "صفر يعني تخطي هذه الجلسة." else "عدد تختاره أنت، ويمكن تغييره متى شئت.", { edit = null }) { v ->
                val n = if (e.startsWith("slot")) v else v.coerceAtLeast(1)
                vm.isgSettings(
                    when {
                        e == "goal" -> s.copy(goal = n)
                        e == "days" -> s.copy(days = n)
                        e == "target" -> s.copy(target = n)
                        else -> {
                            val i = e.removePrefix("slot").toIntOrNull() ?: 0
                            s.copy(plan = s.slots.toMutableList().also { it[i] = n })
                        }
                    },
                )
                edit = null
            }
        }
    }
}

@Composable
private fun ValueRow(label: String, value: String, onClick: () -> Unit) {
    val c = Wird.colors
    Column(Modifier.padding(horizontal = Gutter)) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .press(haptic = true, label = "$label: $value", onClick = onClick),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = WirdType.body, color = c.ink, modifier = Modifier.weight(1f))
            Text(value, style = WirdType.value.copy(fontSize = 17.sp), color = c.ink)
            Spacer(Modifier.width(8.dp))
            Text("←", style = WirdType.label, color = c.accent)
        }
        Hairline()
    }
}

@Composable
private fun ToggleRow(label: String, on: Boolean, onChange: (Boolean) -> Unit) {
    val c = Wird.colors
    Column(Modifier.padding(horizontal = Gutter)) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .press(role = Role.Switch, haptic = true, label = label) { onChange(!on) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = WirdType.body, color = c.ink, modifier = Modifier.weight(1f))
            CheckSquare(on, size = 22.dp)
        }
        Hairline()
    }
}

/** محرّر عدد كبير بالأرقام الغربية. */
@Composable
private fun NumberDialog(title: String, initial: Int, max: Int, note: String, onDismiss: () -> Unit, onSave: (Int) -> Unit) {
    val c = Wird.colors
    var text by remember { mutableStateOf(initial.toString()) }
    val value = text.westernDigits().filter { it.isDigit() }.take(9).toIntOrNull()
    val valid = value != null && value in 0..max
    EditorialDialog(title, onDismiss, { if (valid) onSave(value!!) }) {
        BasicTextField(
            value = text,
            onValueChange = { v -> text = v.westernDigits().filter { it.isDigit() }.take(9) },
            singleLine = true,
            textStyle = WirdType.stat.copy(color = if (valid) c.ink else c.accent, textAlign = TextAlign.Center),
            cursorBrush = SolidColor(c.accent),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, c.line)
                .padding(vertical = 14.dp)
                .semantics { contentDescription = title },
        )
        Spacer(Modifier.height(10.dp))
        Text(if (valid) note else "اكتب رقمًا من 0 إلى ${Istighfar.num(max)}", style = WirdType.note, color = if (valid) c.muted else c.accent)
    }
}
