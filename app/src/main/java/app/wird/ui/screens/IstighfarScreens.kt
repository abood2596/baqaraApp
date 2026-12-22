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
    fun pace(slot: Int?): String = "pace:${slot ?: -1}"
    fun paceSlotOf(route: String): Int? = route.removePrefix("pace:").toIntOrNull()?.takeIf { it in Istighfar.SLOTS.indices }
    fun slotOf(route: String): Int? = route.removePrefix("counter:").toIntOrNull()?.takeIf { it >= 0 }
}

internal val INK_FIELD = Color(0xFF14211C)
internal val VELLUM = Color(0xFFF6EFDD)

/* ───────────────────────── الصفحة الرئيسية للنظام ───────────────────────── */

/** نظام الاستغفار في تبويب الذكر: ورد اليوم، والجلسات، والرحلة. */
@Composable
fun IstighfarHome(state: WirdState, vm: WirdActions, onOpen: (String) -> Unit) {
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
                Spacer(Modifier.height(10.dp))
                PaceDoor { onOpen(IsgRoute.pace(isgNextSlot(state))) }
            }
        }
    }

    MoveCard(state, vm)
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
    val now = if (slot == isgSlotNow(state)) "الآن · " else ""
    return "$now${Istighfar.SLOTS[slot]}: ${Istighfar.num(t.slots[slot])} من ${Istighfar.num(s.slots[slot])}"
}

/** جلسة الوقت الحالي حسب مواقيت اليوم. */
fun isgSlotNow(state: WirdState): Int = Istighfar.slotAt(state.now.hour * 60 + state.now.minute, state.times)

/**
 * الجلسة التي يفتحها العدّاد: جلسة الوقت الحالي إن لم تكتمل،
 * وإلا أول جلسة فاتتك قبلها، وإلا التي بعدها، وإلا العدّاد الحر.
 */
fun isgNextSlot(state: WirdState): Int? {
    val s = state.isgSettings
    val t = state.isgToday
    fun open(i: Int) = s.slots[i] > 0 && t.slots[i] < s.slots[i]
    val now = isgSlotNow(state)
    if (open(now)) return now
    return s.slots.indices.firstOrNull { open(it) }
}

internal fun shortNum(n: Int): String = when {
    n % 1_000_000 == 0 -> if (n == 1_000_000) "المليون" else "${n / 1_000_000} مليون"
    else -> Istighfar.num(n)
}

@Composable
internal fun SlotRow(name: String, done: Int, target: Int, onClick: () -> Unit) {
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
