package app.wird.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.wird.domain.Faith
import app.wird.domain.Fmt
import app.wird.domain.Habit
import app.wird.domain.Mushaf
import app.wird.domain.ReadWindow
import app.wird.domain.Stats
import app.wird.ui.ScreenInsets
import app.wird.ui.WirdState
import app.wird.ui.components.AyahCard
import app.wird.ui.components.BaqaraBank
import app.wird.ui.components.BismillahBar
import app.wird.ui.components.CallToAction
import app.wird.ui.components.CheckSquare
import app.wird.ui.components.GiantNumber
import app.wird.ui.components.Gutter
import app.wird.ui.components.Hairline
import app.wird.ui.components.DuaBlock
import app.wird.ui.components.IslamicPattern
import app.wird.ui.components.FoldBody
import app.wird.ui.components.FoldHeader
import app.wird.ui.components.NudgeLine
import app.wird.ui.components.rememberFold
import app.wird.ui.components.HadithBlock
import app.wird.ui.components.Kicker
import app.wird.ui.components.LineButton
import app.wird.ui.components.ListRow
import app.wird.ui.components.Note
import app.wird.ui.components.Orb
import app.wird.ui.components.OrnamentDivider
import app.wird.ui.components.SectionHeader
import app.wird.ui.components.Stat
import app.wird.ui.components.StatsRow
import app.wird.ui.components.StrikeText
import app.wird.ui.components.VRule
import app.wird.ui.components.glassChip
import app.wird.ui.components.press
import app.wird.ui.theme.Alexandria
import app.wird.ui.theme.Wird
import app.wird.ui.theme.WirdType
import app.wird.ui.theme.motion

@Composable
fun TodayScreen(
    state: WirdState,
    insets: ScreenInsets,
    selectedWindow: ReadWindow,
    onSelectWindow: (ReadWindow) -> Unit,
    onOpenSession: () -> Unit,
    onToggle: (Habit) -> Unit,
    onUndo: () -> Unit,
    onSetup: () -> Unit,
    onPastDays: () -> Unit = {},
    onOpenLedger: () -> Unit = {},
    onQuickBaqara: () -> Unit = {},
    ahd: AhdActions? = null,
    onIstighfar: () -> Unit = {},
) {
    val c = Wird.colors
    val day = state.day
    val ledger = state.ledger
    val habits = Habit.entries.filter { it != Habit.KAHF || state.friday }
    val done = habits.count { day.has(it) }
    val streak = Stats.streak(state.days, state.today)

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(top = insets.top, bottom = insets.bottom),
    ) {
        Hero(state)

        if (state.isBlank) {
            Spacer(Modifier.height(18.dp))
            Hairline(Modifier.padding(horizontal = Gutter), thick = true)
            ListRow {
                Column(Modifier.weight(1f)) {
                    Text("هل بدأت ختمتك من قبل؟", style = WirdType.body, color = c.ink)
                    Text("اكتب آخر صفحة قرأتها لتبدأ الجلسات بعدها", style = WirdType.small, color = c.muted)
                }
                LineButton("ضبط", onClick = onSetup)
            }
        }

        PrayerRibbon(state, selectedWindow, onSelectWindow)

        Spacer(Modifier.height(18.dp))
        StatsRow(
            listOf(
                Stat(day.baqara.toString(), "البقرة اليوم"),
                Stat(ledger.total.toString(), "صفحة قرأتها اليوم"),
                Stat(streak.toString(), "${Fmt.days(streak)} متتالية مع البقرة"),
            ),
        )

        Spacer(Modifier.height(14.dp))
        NudgeLine(Faith.nudge(day.baqara, streak, state.window))

        Spacer(Modifier.height(14.dp))
        CallToAction(
            title = if (state.finished) "سجّل قراءة البقرة" else "سجّل جلسة قراءة",
            subtitle = selectedWindow.title + if (state.finished) " · أتممتَ الختمة" else " · من الصفحة ${state.next}",
            onClick = onOpenSession,
        )

        Spacer(Modifier.height(12.dp))
        BaqaraBank(total = state.baqaraTotal, today = day.baqara, onClick = onOpenLedger, onQuickAdd = onQuickBaqara)

        Spacer(Modifier.height(12.dp))
        IstighfarTodayCard(state, onIstighfar)

        var wirdOpen by rememberFold("today_wird")
        FoldHeader("وِرد اليوم", "$done من ${habits.size}", wirdOpen, onToggle = { wirdOpen = !wirdOpen })
        FoldBody(wirdOpen) {
            DayProgress(done.toFloat() / habits.size)
            Habit.entries.forEachIndexed { i, h ->
                val locked = h == Habit.KAHF && !state.friday
                HabitRow(
                    index = i + 1,
                    habit = h,
                    done = day.has(h),
                    locked = locked,
                    onClick = { onToggle(h) },
                )
            }
            if (done == habits.size) {
                Note("أتممتَ وِرد اليوم كاملًا، تقبّل الله منك.")
            }
        }
        ListRow(onClick = onPastDays, minHeight = 52.dp) {
            Column(Modifier.weight(1f)) {
                Text("سجّل أيامًا سابقة", style = WirdType.label.copy(fontWeight = FontWeight.SemiBold), color = c.ink)
                Text("قراءات البقرة والعبادات لأيام فاتك تسجيلها", style = WirdType.small, color = c.muted)
            }
            Text("←", style = WirdType.value.copy(fontFamily = Alexandria), color = c.accent)
        }

        if (ahd != null) AhdSection(state, ahd)

        // جلسة الليلة الماضية تبقى قابلة للتراجع حتى الظهر، ما دام لم تُسجَّل جلسة اليوم
        state.undoableFromLastNight?.let { s ->
            SectionHeader("جلسة الليلة الماضية", "يمكنك التراجع عنها حتى الظهر")
            ListRow(minHeight = 58.dp) {
                Column(Modifier.weight(1f)) {
                    val kind = when {
                        s.baqara && s.pages > 0 -> "البقرة والختمة"
                        s.baqara -> "البقرة"
                        else -> "الختمة"
                    }
                    Text(ReadWindow.at(s.slot).short + " · " + kind, style = WirdType.body, color = c.ink)
                    Text(Fmt.clockOf(s.at), style = WirdType.small, color = c.muted)
                }
                Text(if (s.pages > 0) "${s.fromPage}–${s.toPage}" else "—", style = WirdType.value, color = c.ink)
                Box(
                    Modifier
                        .size(44.dp)
                        .press(label = "التراجع عن جلسة الليلة الماضية", haptic = true, onClick = onUndo),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("×", style = WirdType.value.copy(fontWeight = FontWeight.Normal), color = c.muted)
                }
            }
        }
        if (state.todaySessions.isNotEmpty()) {
            SectionHeader("جلسات اليوم", "يمكنك التراجع عن آخر جلسة فقط")
            val sessions = state.todaySessions
            sessions.forEachIndexed { i, s ->
                ListRow(minHeight = 58.dp) {
                    Column(Modifier.weight(1f)) {
                        val kind = when {
                            s.baqara && s.pages > 0 -> "البقرة والختمة"
                            s.baqara -> "البقرة"
                            else -> "الختمة"
                        }
                        Text(
                            ReadWindow.at(s.slot).short + " · " + kind,
                            style = WirdType.body,
                            color = c.ink,
                        )
                        Text(Fmt.clockOf(s.at), style = WirdType.small, color = c.muted)
                    }
                    Text(
                        if (s.pages > 0) "${s.fromPage}–${s.toPage}" else "—",
                        style = WirdType.value,
                        color = c.ink,
                    )
                    if (i == sessions.lastIndex) {
                        Box(
                            Modifier
                                .size(44.dp)
                                .press(label = "التراجع عن آخر جلسة", haptic = true, onClick = onUndo),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("×", style = WirdType.value.copy(fontWeight = FontWeight.Normal), color = c.muted)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(34.dp))
        OrnamentDivider()
        Spacer(Modifier.height(16.dp))
        if (day.baqara > 0) {
            DuaBlock(Faith.DUA_AFTER_READING)
            Spacer(Modifier.height(16.dp))
        }
        AyahCard(Faith.ayahOf(state.today))
        Spacer(Modifier.height(20.dp))
        HadithBlock(Faith.hadithOf(state.today))
        Spacer(Modifier.height(12.dp))
    }
}

/** خط تقدّم رفيع تحت عنوان الوِرد يمتلئ بالبرتقالي مع كل إنجاز. */
@Composable
private fun DayProgress(fraction: Float) {
    val c = Wird.colors
    val reduced = Wird.reducedMotion
    val f by androidx.compose.animation.core.animateFloatAsState(fraction, motion(reduced, 500), label = "progress")
    Box(
        Modifier
            .padding(horizontal = Gutter)
            .fillMaxWidth()
            .height(3.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth(f.coerceIn(0f, 1f))
                .height(3.dp)
                .background(c.accent),
        )
    }
}

/** خط تقدّم الختمة أسفل البطاقة الزجاجية: الجزء المقروء بالبرتقالي، مع النسبة. */
@Composable
private fun KhatmaLine(last: Int) {
    val c = Wird.colors
    val reduced = Wird.reducedMotion
    val target = last.toFloat() / Mushaf.TOTAL
    val f by androidx.compose.animation.core.animateFloatAsState(target, motion(reduced, 700), label = "khatma")
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 14.dp, bottom = 12.dp)
            .semantics { stateDescription = "الختمة ${(target * 100).toInt()}%" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .weight(1f)
                .height(4.dp)
                .background(c.ink.copy(alpha = 0.10f)),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(f.coerceIn(0f, 1f))
                    .height(4.dp)
                    .background(c.accent),
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            if (last in 1..6) "أقل من 1% من الختمة" else "${(target * 100).toInt()}% من الختمة",
            style = WirdType.small.copy(fontSize = WirdType.small.fontSize * 0.92f),
            color = c.muted,
            maxLines = 1,
        )
    }
}

/** الرقم العملاق للصفحة التالية، والضوء خلفه، والبطاقة الزجاجية تحته. */
@Composable
private fun Hero(state: WirdState) {
    val juz = Mushaf.currentJuz(state.last)
    Box(Modifier.fillMaxWidth()) {
        IslamicPattern(Modifier.matchParentSize())
        Orb(
            Modifier
                .align(Alignment.TopEnd)
                .offset(x = (-30).dp, y = (-24).dp),
        )
        Column {
            Spacer(Modifier.height(16.dp))
            BismillahBar()
            Spacer(Modifier.height(14.dp))
            Kicker(
                if (state.finished) "أتممتَ الختمة، الحمد لله" else "الصفحة التالية في ختمتك",
                "${state.next} من ${Mushaf.TOTAL}",
            )
            Spacer(Modifier.height(6.dp))
            GiantNumber(state.next)
            Spacer(Modifier.height(10.dp))
            Column(
                Modifier
                    .padding(horizontal = Gutter)
                    .fillMaxWidth()
                    .glassChip(),
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    ChipCell(juz.toString(), "الجزء", Modifier.weight(1f))
                    VRule(color = Wird.colors.ink.copy(alpha = 0.14f))
                    ChipCell(Mushaf.hizbOf(state.next).toString(), "الحزب", Modifier.weight(1f).padding(start = 12.dp))
                    VRule(color = Wird.colors.ink.copy(alpha = 0.14f))
                    ChipCell(Mushaf.pagesToJuzEnd(state.last).toString(), "صفحة لنهاية الجزء", Modifier.weight(1.3f).padding(start = 12.dp))
                }
                KhatmaLine(state.last)
            }
        }
    }
}

@Composable
private fun ChipCell(value: String, label: String, modifier: Modifier) {
    val c = Wird.colors
    Column(modifier) {
        Text(value, style = WirdType.statSmall, color = c.ink)
        Spacer(Modifier.height(4.dp))
        Text(label, style = WirdType.small.copy(fontSize = WirdType.small.fontSize * 0.92f), color = c.muted)
    }
}

/** شريط أوقات اليوم: ما مضى بالحبر، والوقت المختار بالبرتقالي، والحالي بنقطة. */
@Composable
private fun PrayerRibbon(state: WirdState, selected: ReadWindow, onSelect: (ReadWindow) -> Unit) {
    val c = Wird.colors
    val reduced = Wird.reducedMotion
    val t = state.times
    val starts = listOf(t.fajr, t.dhuhr, t.asr, t.maghrib, t.isha)
    Column(Modifier.padding(horizontal = Gutter)) {
        Spacer(Modifier.height(24.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            val (np, left) = state.nextPrayer
            Text(
                "${np.title} ${Fmt.inMinutes(left)}",
                style = WirdType.small.copy(fontWeight = FontWeight.Medium),
                color = c.ink,
            )
            Text(
                if (state.settings.autoTimes) "تلقائي" else "يدوي",
                style = WirdType.small,
                color = c.muted,
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            ReadWindow.entries.forEach { w ->
                val isSel = w == selected
                val isNow = w == state.window
                // الليل آخر أوقات اليوم، فكل ما قبله قد مضى (حتى بعد منتصف الليل وقبل الفجر)
                val past = w.ordinal < state.window.ordinal
                val fill by animateColorAsState(
                    when {
                        isSel -> c.accent
                        past -> c.ink
                        else -> Color.Transparent
                    },
                    motion(reduced, 300),
                    label = "seg",
                )
                Column(
                    Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .semantics { stateDescription = if (isSel) "مختار" else "" }
                        .press(role = Role.Button, haptic = true) { onSelect(w) },
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(12.dp)
                            .background(fill)
                            .border(1.dp, if (isSel) c.accent else if (past) c.ink else c.faint),
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            w.short,
                            style = WirdType.small.copy(fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal),
                            color = if (isSel || isNow) c.ink else c.muted,
                        )
                        if (isNow) {
                            Spacer(Modifier.width(4.dp))
                            Box(Modifier.size(5.dp).background(c.accent))
                        }
                    }
                    // بنظام 12 ساعة: الرقم بخط الأرقام، وص/م بعده
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            Fmt.hm12(starts[w.ordinal]),
                            style = WirdType.small.copy(fontFamily = Alexandria, fontSize = WirdType.small.fontSize * 0.92f),
                            color = c.muted,
                            maxLines = 1,
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            Fmt.meridiem(starts[w.ordinal]),
                            style = WirdType.small.copy(fontSize = WirdType.small.fontSize * 0.85f),
                            color = c.muted,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HabitRow(index: Int, habit: Habit, done: Boolean, locked: Boolean, onClick: () -> Unit) {
    val c = Wird.colors
    ListRow(
        modifier = Modifier
            .alpha(if (locked) 0.45f else 1f)
            .semantics { stateDescription = if (done) "تمّ" else if (locked) "مقفل حتى الجمعة" else "لم يتم" },
        role = Role.Checkbox,
        onClick = onClick,
    ) {
        Text(
            Fmt.pad(index),
            style = WirdType.small.copy(fontFamily = Alexandria),
            color = c.muted,
            modifier = Modifier.width(22.dp),
        )
        Column(Modifier.weight(1f)) {
            StrikeText(habit.title, done = done, style = WirdType.body)
            Text(if (locked) "تُفتح يوم الجمعة" else habit.hint, style = WirdType.small, color = c.muted)
        }
        CheckSquare(done)
    }
}
