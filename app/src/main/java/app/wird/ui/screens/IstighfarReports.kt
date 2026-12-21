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

// تقارير الاستغفار ورسومها.

@Composable
internal fun ReportsPage(state: WirdState, onClose: () -> Unit) {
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
internal fun WeekDots(all: List<IsgDay>, today: LocalDate) {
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
internal fun DailyBars(all: List<IsgDay>, today: LocalDate, goal: Int) {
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
internal fun CumulativeLine(all: List<IsgDay>, target: Int) {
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
