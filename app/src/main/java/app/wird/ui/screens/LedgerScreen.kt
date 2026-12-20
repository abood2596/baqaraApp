package app.wird.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.wird.domain.Faith
import app.wird.domain.Fmt
import app.wird.domain.Mushaf
import app.wird.domain.Stats
import app.wird.ui.ScreenInsets
import app.wird.ui.WirdState
import app.wird.ui.components.GiantNumber
import app.wird.ui.components.HadithBlock
import app.wird.ui.components.MilestoneBadge
import app.wird.ui.components.OrnamentDivider
import app.wird.ui.components.Stat
import app.wird.ui.components.StatsRow
import app.wird.ui.components.Gutter
import app.wird.ui.components.Hairline
import app.wird.ui.components.Kicker
import app.wird.ui.components.ListRow
import app.wird.ui.components.Note
import app.wird.ui.components.SectionHeader
import app.wird.ui.theme.Alexandria
import app.wird.ui.theme.Wird
import app.wird.ui.theme.WirdType

/** الحساب اليومي: جدول يجمع صفحات اليوم من البقرة والكهف والملك والختمة. */
@Composable
fun LedgerScreen(state: WirdState, insets: ScreenInsets) {
    val c = Wird.colors
    val l = state.ledger
    val total = state.baqaraTotal
    val pagesAll = total * Mushaf.BAQARA + state.sessions.sumOf { it.pages }
    val rows = listOf(
        Triple("سورة البقرة", "${l.baqaraCount} × ${Mushaf.BAQARA} صفحة", l.baqaraPages),
        Triple("سورة الكهف", if (l.kahf) "الصفحات 293–304" else if (state.friday) "لم تُقرأ بعد" else "يوم الجمعة", l.kahfPages),
        Triple("سورة الملك", if (l.mulk) "الصفحات 562–564" else "لم تُقرأ بعد", l.mulkPages),
        Triple("الختمة", if (l.sessions == 0) "لا جلسات بعد" else Fmt.sessions(l.sessions), l.khatmaPages),
    )

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(top = insets.top, bottom = insets.bottom),
    ) {
        Spacer(Modifier.height(20.dp))
        Kicker("مجموع سور البقرة التي قرأتَها", Fmt.date(state.today))
        Spacer(Modifier.height(6.dp))
        GiantNumber(total, color = c.gold)
        Note("$pagesAll صفحة · تعادل نحو ${(pagesAll + 10) / 20} جزءًا")
        NextMilestone(total)
        Spacer(Modifier.height(10.dp))
        StreakCard(Stats.streak(state.days, state.today), Stats.bestStreak(state.days))
        Spacer(Modifier.height(18.dp))
        StatsRow(
            listOf(
                Stat(Stats.baqaraIn(state.days, state.today, 7).toString(), "بقرة في آخر 7 أيام"),
                Stat(Stats.baqaraIn(state.days, state.today, 30).toString(), "بقرة في آخر 30 يومًا"),
                Stat(Stats.bestStreak(state.days).toString(), "أطول سلسلة أيام", accent = true),
            ),
        )

        SectionHeader("حساب اليوم", "بالصفحات، مصحف المدينة")
        rows.forEach { (name, detail, value) ->
            ListRow(Modifier.alpha(if (value == 0) 0.5f else 1f), minHeight = 58.dp) {
                Column(Modifier.weight(1f)) {
                    Text(name, style = WirdType.body, color = c.ink)
                    Text(detail, style = WirdType.small, color = c.muted)
                }
                Text("$value ص", style = WirdType.value, color = c.ink)
            }
        }
        Column(Modifier.padding(horizontal = Gutter)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("المجموع", style = WirdType.body.copy(fontWeight = FontWeight.SemiBold), color = c.ink, modifier = Modifier.weight(1f))
                Text("${l.total} ص", style = WirdType.statSmall.copy(fontSize = 26.sp, fontWeight = FontWeight.Black), color = c.accent)
            }
            Hairline(thick = true)
        }
        Note(
            if (l.total > 0) {
                "كل قراءة كاملة للبقرة تساوي 48 صفحة، أي جزءين وثلثي جزء تقريبًا."
            } else {
                "لم تسجّل قراءة اليوم بعد. أول جلسة تبدأ من الصفحة ${state.next}."
            },
        )

        SectionHeader("آخر سبعة أيام", "المجموع بالصفحات")
        val week = Stats.lastDays(state.today, 7).reversed()
        val max = week.maxOf { state.ledgerOf(it).total }.coerceAtLeast(1)
        week.forEach { d ->
            val t = state.ledgerOf(d)
            val isToday = d == state.today
            ListRow(minHeight = 52.dp) {
                Text(
                    if (isToday) "اليوم" else Fmt.dayName(d),
                    style = WirdType.body.copy(fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Medium),
                    color = c.ink,
                    modifier = Modifier.weight(0.9f),
                )
                // شريط نسبي بسيط
                Row(Modifier.weight(1.4f)) {
                    val frac = t.total.toFloat() / max
                    if (frac > 0f) {
                        Box(
                            Modifier
                                .fillMaxWidth(frac)
                                .height(6.dp)
                                .background(if (isToday) c.accent else c.ink),
                        )
                    }
                }
                Text(
                    t.total.toString(),
                    style = WirdType.value.copy(fontFamily = Alexandria),
                    color = if (t.total == 0) c.muted else c.ink,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
        val reached = Faith.MILESTONES.count { it.count <= total }
        SectionHeader("المنازل", "$reached من ${Faith.MILESTONES.size}", numeric = true)
        Spacer(Modifier.height(14.dp))
        Faith.MILESTONES.chunked(4).forEach { rowItems ->
            Row(
                Modifier
                    .padding(horizontal = Gutter)
                    .fillMaxWidth()
                    .padding(bottom = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                rowItems.forEach { m -> MilestoneBadge(m, reached = m.count <= total, modifier = Modifier.weight(1f)) }
                repeat(4 - rowItems.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Spacer(Modifier.height(10.dp))
        OrnamentDivider()
        Spacer(Modifier.height(16.dp))
        HadithBlock(Faith.HADITH[4])
        Spacer(Modifier.height(12.dp))
    }
}

/** المنزلة القادمة من مراكمة البقرة، مع شريط تقدّم ذهبي. */
@Composable
private fun NextMilestone(total: Int) {
    val c = Wird.colors
    val next = Faith.nextMilestone(total)
    val f = Faith.progressToNext(total)
    Column(
        Modifier
            .padding(horizontal = Gutter)
            .fillMaxWidth()
            .border(1.dp, c.line)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (next != null) "المنزلة القادمة" else "المنازل", style = WirdType.small, color = c.muted)
                Text(next?.title ?: "أتممتَ كل المنازل", style = WirdType.title, color = c.ink)
            }
            Text(
                if (next != null) "بقي ${next.count - total}" else "تقبّل الله منك",
                style = WirdType.label.copy(fontWeight = FontWeight.SemiBold),
                color = c.gold,
            )
        }
        Spacer(Modifier.height(12.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(4.dp)
                .background(c.ink.copy(alpha = 0.10f)),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(f)
                    .height(4.dp)
                    .background(c.gold),
            )
        }
    }
}

/** سلسلة الأيام المتتالية مع البقرة، وتقدّمك نحو المحطة القادمة (أسبوع، أربعون يومًا، سنة). */
@Composable
private fun StreakCard(streak: Int, best: Int) {
    val c = Wird.colors
    val next = Faith.nextStreakGoal(streak)
    val f = Faith.streakProgress(streak)
    Column(
        Modifier
            .padding(horizontal = Gutter)
            .fillMaxWidth()
            .border(1.dp, c.line)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("سلسلة الاستمرار", style = WirdType.small, color = c.muted)
                Text(
                    if (streak == 0) "ابدأ سلسلتك اليوم" else Fmt.dayCount(streak) + " متتالية",
                    style = WirdType.title,
                    color = c.ink,
                )
            }
            Text(
                if (next != null) "الهدف ${next.days}" else "أتممتَ السنة",
                style = WirdType.label.copy(fontWeight = FontWeight.SemiBold),
                color = c.emerald,
            )
        }
        Spacer(Modifier.height(12.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(4.dp)
                .background(c.ink.copy(alpha = 0.10f)),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(f)
                    .height(4.dp)
                    .background(c.emerald),
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            if (next != null) {
                "بقي ${Fmt.dayCount(next.days - streak)} لمحطة «${next.title}». أطول سلسلة لك $best."
            } else {
                "بلغتَ كل المحطات، أطول سلسلة لك $best."
            },
            style = WirdType.small,
            color = c.muted,
        )
    }
}
