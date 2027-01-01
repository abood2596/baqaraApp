package app.wird.ui.screens

import app.wird.domain.Pace
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.wird.domain.Fmt
import app.wird.domain.IsgDay
import app.wird.domain.Istighfar
import app.wird.ui.WirdActions
import app.wird.ui.WirdState
import app.wird.ui.components.EditorialDialog
import app.wird.ui.components.Gutter
import app.wird.ui.components.Hairline
import app.wird.ui.components.InkButton
import app.wird.ui.components.LineButton
import app.wird.ui.components.Note
import app.wird.ui.components.SectionHeader
import app.wird.ui.components.Shamsa
import app.wird.ui.components.fixedScale
import app.wird.ui.components.press
import app.wird.ui.theme.Alexandria
import app.wird.ui.theme.Wird
import app.wird.ui.theme.WirdType
import java.time.LocalDateTime

// اختبار السرعة والسجل اليومي.

@Composable
internal fun SpeedPage(state: WirdState, vm: WirdActions, onClose: () -> Unit) {
    val c = Wird.colors
    val tests = state.isg.tests
    val base = Pace.base(state.isg)
    val rate = Pace.rate(state.isg)
    var measuring by rememberSaveable { mutableStateOf(false) }

    if (measuring) {
        // القياس نفسه الذي في «بلا لمس»: رقم واحد للتطبيق كله
        BackHandler { measuring = false }
        PaceMeasuring(onBack = { measuring = false }) {
            vm.isgPace(state.isg.pace.copy(measure = it, tuned = null))
            vm.toast("سرعتك الآن ${Pace.label(it.perMinute)} في الدقيقة")
            measuring = false
        }
        return
    }

    Page("السرعة", onClose) {
        Row(
            Modifier
                .padding(horizontal = Gutter)
                .padding(top = 14.dp)
                .fillMaxWidth()
                .background(INK_FIELD)
                .border(1.dp, Color(0xFFC9992F))
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Shamsa(size = 128.dp, plate = true, plateRadius = 50f, muted = rate == null) {
                Text(
                    rate?.let(Pace::label) ?: "؟",
                    style = WirdType.stat.copy(fontSize = 26.sp, lineHeight = 30.sp).fixedScale(), color = INK_FIELD, maxLines = 1,
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    if (rate == null) "لم تقس سرعتك بعد" else "سرعتك في الدقيقة",
                    style = WirdType.section.copy(fontSize = 20.sp, lineHeight = 28.sp), color = VELLUM,
                )
                Text(
                    when {
                        base == null -> "ثلاث جولات، كل منها نصف دقيقة"
                        state.isg.pace.tuned != null -> "ضبطتها بنفسك، وقياسك ${Pace.label(base.perMinute)}"
                        base.fromTests -> "من اختباراتك السابقة"
                        else -> "وسط ثلاث جولات، " + (runCatching { Fmt.date(LocalDateTime.parse(base.at).toLocalDate()) }.getOrDefault(""))
                    },
                    style = WirdType.label, color = Color(0xFFCFC6AE),
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        InkButton(if (rate == null) "قِس سرعتك" else "قِس من جديد", Modifier.padding(horizontal = Gutter).fillMaxWidth()) { measuring = true }
        Note("بها تسير نبضة «بلا لمس» ويُحسب وقت وردك. " + Istighfar.SPEED_NOTE)
        if (rate != null) {
            val goal = state.isgSettings.goal
            SectionHeader("وقت وردك", "تقدير")
            IsgStats(
                listOf(
                    Istighfar.durationShort((Istighfar.minutesFor(goal, rate) ?: 0) * 60) to "ورد ${Istighfar.num(goal)}",
                    Istighfar.durationShort((1_000 * 60 / rate).toInt()) to "كل ألف",
                    Istighfar.durationShort((100 * 60 / rate).toInt()) to "كل مئة",
                ),
            )
        }

        SittingSpeed(state, vm)
        if (tests.isNotEmpty()) {
            SectionHeader("اختباراتك السابقة", "${tests.size}")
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
