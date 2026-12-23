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

// اختبار السرعة والسجل اليومي.

@Composable
internal fun SpeedPage(state: WirdState, vm: WirdActions, onClose: () -> Unit) {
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

        SittingSpeed(state, vm)
        SectionHeader("من اختباراتك", "${tests.size} اختبار", numeric = false)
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
            // رقم واحد معتمد في التطبيق كله: نقول هنا على أي سرعة تسير «بلا لمس» ومن أين جاءت
            app.wird.domain.Pace.base(state.isg)?.let { b ->
                Note(
                    "جلسة «بلا لمس» تعتمد ${app.wird.domain.Pace.label(b.perMinute)} في الدقيقة، " +
                        if (b.fromTests) "من هذه الاختبارات." else "من آخر قياس بثلاث جولات.",
                )
            }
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
internal fun LogPage(state: WirdState, vm: WirdActions, onClose: () -> Unit) {
    val c = Wird.colors
    val start = state.isgStart
    val days = remember(state.dhikr, state.isg) {
        // اليوم دائمًا في أعلى السجل، ولو بلا استغفار بعد
        (state.isgDays.associateBy { it.key } + (state.todayKey to state.isgToday)).values.sortedByDescending { it.key }
    }
    var noteFor by remember { mutableStateOf<IsgDay?>(null) }
    var open by remember { mutableStateOf<String?>(state.todayKey) }
    var opened by remember { mutableStateOf<Long?>(null) }
    state.acts.firstOrNull { it.startAt == opened && it.kind == app.wird.domain.ActKind.ISTIGHFAR.key }?.let {
        SittingReport(it, state, { opened = null }, vm)
        return
    }
    Page("سجل الاستغفار", onClose) {
        Spacer(Modifier.height(8.dp))
        Note("المس أي يوم لترى جلساته، وتكتب فيه ملاحظة لك وحدك.")
        days.forEach { d ->
            val date = Fmt.parseKey(d.key)
            val n = if (start != null && date != null) Istighfar.projectDay(start, date) else 0
            Column(Modifier.padding(horizontal = Gutter)) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .press(haptic = true, label = "جلسات ${d.key}") { open = if (open == d.key) null else d.key }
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
                                if (d.paced > 0) append(" · منها ${Istighfar.num(d.paced)} بالإيقاع")
                                if (d.sessions > 0) append(" · ${Fmt.sessions(d.sessions)}")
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
            if (open == d.key && date != null) {
                val rows = remember(d.key, state.acts, state.dhikr) { state.record(date).entries.filter { !it.reading } }
                rows.forEach { e -> EntryRow(e, onOpen = e.opens { opened = it }) }
                LineButton(
                    if (d.note == null) "اكتب ملاحظة" else "عدّل الملاحظة",
                    Modifier.padding(horizontal = Gutter, vertical = 10.dp).fillMaxWidth(), minHeight = 46.dp,
                ) { noteFor = d }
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
internal fun NoteDialog(d: IsgDay, onDismiss: () -> Unit, onSave: (String) -> Unit) {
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
