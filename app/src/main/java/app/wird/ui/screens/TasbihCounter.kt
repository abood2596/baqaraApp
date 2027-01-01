package app.wird.ui.screens

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.wird.domain.AfterPrayer
import app.wird.domain.Dhikr
import app.wird.domain.Istighfar
import app.wird.domain.Zikr
import app.wird.ui.WirdActions
import app.wird.ui.WirdState
import app.wird.ui.components.Gutter
import app.wird.ui.components.Shamsa
import app.wird.ui.components.StatusBarIcons
import app.wird.ui.components.fixedScale
import app.wird.ui.components.interlace
import app.wird.ui.components.still
import app.wird.ui.components.press
import app.wird.ui.theme.Amiri
import app.wird.ui.theme.WirdType

private val GOLD = Color(0xFFE8C77A)
private val SAND = Color(0xFFCFC6AE)

/** مسبحة التسبيح بملء الشاشة: ذكر واحد، أو جلسة بعد الصلاة ([AfterPrayer.ID]). */
@Composable
internal fun TasbihOverlay(id: String, state: WirdState, vm: WirdActions, onClose: () -> Unit) {
    if (id == AfterPrayer.ID) {
        AfterPrayerPage(state, vm, onClose)
    } else {
        Dhikr.TRACKED.firstOrNull { it.id == id }?.let { ZikrPage(it, state, vm, onClose) }
    }
}

@Composable
private fun ZikrPage(z: Zikr, state: WirdState, vm: WirdActions, onClose: () -> Unit) {
    val count = state.dhikrToday[z.id] ?: 0
    val target = z.target.takeIf { it > 1 }
    val haptic = LocalHapticFeedback.current
    // هزّة أقوى عند تمام العدد وكل مئة
    var seen by remember { mutableIntStateOf(count) }
    LaunchedEffect(count) {
        if (target != null && seen < target && count >= target || count / 100 > seen / 100) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        seen = count
    }
    CounterFrame("التسبيح", onClose, onTap = {
        vm.addDhikr(z.id, 1)
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }, description = "المس للتسبيح. العدد $count", buttons = {
        DarkButton("تراجع", Modifier.fillMaxWidth(), enabled = count > 0) { vm.addDhikr(z.id, -1) }
    }) {
        Phrase(z.text)
        Spacer(Modifier.height(18.dp))
        Dial(count, target?.let { "من ${Istighfar.num(it)}" }, if (target != null) count.toFloat() / target else (count % 100) / 100f)
        Spacer(Modifier.height(18.dp))
        Line(if (target != null && count >= target) "تمّ العدد. يمكنك المتابعة" else "المس في أي مكان")
        Text(z.source, style = WirdType.small, color = Color(0xFF9C957F))
    }
}

private const val PREFS = "wird_ui"
private const val TAHLIL = "after_prayer_tahlil"

@Composable
private fun AfterPrayerPage(state: WirdState, vm: WirdActions, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    var tahlil by rememberSaveable { mutableStateOf(prefs.getBoolean(TAHLIL, false)) }
    var n by rememberSaveable { mutableIntStateOf(0) }
    val total = AfterPrayer.total(tahlil)
    val done = n >= total
    val (i, got) = AfterPrayer.at(n, tahlil)
    val step = AfterPrayer.steps(tahlil)[i]
    val haptic = LocalHapticFeedback.current

    fun tap() {
        val all = AfterPrayer.total(tahlil)
        if (n >= all) return
        n++
        // آخر لمسة: تُحسب الجلسة مرة واحدة
        if (n == all) vm.addDhikr(AfterPrayer.ID, 1)
        val turned = n == all || AfterPrayer.at(n, tahlil).second == 0
        haptic.performHapticFeedback(if (turned) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove)
    }

    CounterFrame("بعد الصلاة", onClose, onTap = { tap() }, description = "المس للتسبيح. ${step.text} $got من ${step.target}", buttons = {
        if (done) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DarkButton("من جديد", Modifier.weight(1f)) { n = 0 }
                DarkButton("إغلاق", Modifier.weight(1f), onClick = onClose)
            }
        } else {
            if (n == 0) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(false to "33 · 33 · 34", true to "33 · 33 · 33 والتهليل").forEach { (v, label) ->
                        Choice(label, tahlil == v, Modifier.weight(1f)) {
                            tahlil = v
                            prefs.edit().putBoolean(TAHLIL, v).apply()
                        }
                    }
                }
            } else {
                DarkButton("تراجع", Modifier.fillMaxWidth()) { n-- }
            }
        }
    }) {
        if (done) {
            Shamsa(size = 240.dp)
            Spacer(Modifier.height(20.dp))
            Text("تمّ تسبيح الصلاة", style = WirdType.section.copy(fontSize = 28.sp, lineHeight = 38.sp), color = VELLUM)
            Line("جلساتك اليوم: ${state.dhikrToday[AfterPrayer.ID] ?: 1}")
        } else {
            Phrase(step.text)
            Spacer(Modifier.height(18.dp))
            Dial(got, "من ${step.target}", got.toFloat() / step.target)
            Spacer(Modifier.height(18.dp))
            Line("${Istighfar.num(n)} من ${Istighfar.num(total)}")
        }
        Text(AfterPrayer.source(tahlil), style = WirdType.small, color = Color(0xFF9C957F))
    }
}

/** صفحة داكنة، كل ما فوق الأزرار مساحة لمس، والشاشة تبقى مضاءة. */
@Composable
private fun CounterFrame(
    title: String,
    onClose: () -> Unit,
    onTap: () -> Unit,
    description: String,
    buttons: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    BackHandler(onBack = onClose)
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
            PageBar(title, onClose, onDark = true)
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = onTap)
                    .semantics { contentDescription = description },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                content = content,
            )
            Box(Modifier.fillMaxWidth().padding(start = Gutter, end = Gutter, bottom = 14.dp)) { buttons() }
        }
    }
}

@Composable
private fun Phrase(text: String) {
    // الأذكار الطويلة بخط أصغر حتى تبقى المسبحة ظاهرة
    val long = text.length > 50
    Text(
        text,
        style = WirdType.quran.copy(fontFamily = Amiri, fontSize = if (long) 22.sp else 30.sp, lineHeight = if (long) 38.sp else 50.sp),
        color = GOLD,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(horizontal = Gutter),
    )
}

@Composable
private fun Dial(count: Int, of: String?, progress: Float) {
    Shamsa(size = 290.dp, progress = progress, plate = true, plateRadius = 52f) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                Istighfar.num(count),
                style = WirdType.stat.copy(fontSize = 46.sp, lineHeight = 50.sp).fixedScale(),
                color = INK_FIELD,
                maxLines = 1,
            )
            if (of != null) Text(of, style = WirdType.small.copy(fontSize = 12.sp).fixedScale(), color = Color(0xFF5E5B4C))
        }
    }
}

@Composable
private fun Line(text: String) {
    Text(text, style = WirdType.label, color = SAND, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = Gutter, vertical = 4.dp))
}

@Composable
private fun Choice(text: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .heightIn(min = 52.dp)
            .background(if (on) VELLUM else Color.Transparent)
            .border(1.5.dp, GOLD.copy(alpha = 0.7f))
            .press(haptic = true, label = text, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = WirdType.label.copy(fontWeight = FontWeight.SemiBold), color = if (on) INK_FIELD else VELLUM)
    }
}
