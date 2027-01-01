package app.wird.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.wird.data.MushafFonts
import app.wird.data.PaperStore
import app.wird.domain.Faith
import app.wird.domain.Fmt
import app.wird.domain.Habit
import app.wird.domain.InsightDo
import app.wird.domain.Istighfar
import app.wird.domain.Mushaf
import app.wird.domain.MushafText
import app.wird.domain.ReadWindow
import app.wird.ui.ScreenInsets
import app.wird.ui.WirdState
import app.wird.ui.components.AyahCard
import app.wird.ui.components.CheckSquare
import app.wird.ui.components.DialData
import app.wird.ui.components.DuaBlock
import app.wird.ui.components.Gutter
import app.wird.ui.components.Hairline
import app.wird.ui.components.LineButton
import app.wird.ui.components.ListRow
import app.wird.ui.components.OrnamentDivider
import app.wird.ui.components.SectionHeader
import app.wird.ui.components.Shamsa
import app.wird.ui.components.WirdDial
import app.wird.ui.components.fixedScale
import app.wird.ui.components.interlace
import app.wird.ui.components.still
import app.wird.ui.components.press
import app.wird.ui.theme.Alexandria
import app.wird.ui.theme.Amiri
import app.wird.ui.theme.DarkColors
import app.wird.ui.theme.LightColors
import app.wird.ui.theme.Wird
import app.wird.ui.theme.WirdType

/** لون أعلى السماء: يلبسه الشريط العلوي في «اليوم» فيتّصل بها بلا حافة. */
val SKY_NIGHT = Color(0xFF07110E)
val SKY_DAY = Color(0xFFF8CFA0)

private val CARD = DarkColors.night
private val CARD_INK = Color(0xFFF3EBD8)
private val CARD_MUTED = Color(0xFFB4AE9B)
private val GOLD = Color(0xFFE8BE6C)
private val ORANGE = LightColors.accent
private val INK = LightColors.ink

private const val BAQARA_MULK_PAGE = 562

/** عمل معروض في محطتك: الزر الكبير أولها، وما بعده «ثم …». */
private class StationAct(val title: String, val sub: String, val then: String, val run: () -> Unit)

/** ما تعرفه الشاشة عن يومك، محسوبًا مرة واحدة. */
private class Day(private val state: WirdState, baqaraPage: Int, reachedEnd: Boolean) {
    val slot = state.part.slot
    val plan = state.isgSettings.slots
    val got = state.isgToday.slots
    val baqaraDone = state.day.baqara > 0
    /** قرأ آخر صفحتها اليوم ولم يؤكّد بعد. */
    val baqaraWaits = reachedEnd && !baqaraDone && baqaraPage == Mushaf.BAQARA_LAST
    val baqaraRead = if (baqaraWaits) Mushaf.BAQARA else (baqaraPage - Mushaf.BAQARA_FIRST).coerceIn(0, Mushaf.BAQARA)
    val goal = state.isgToday.goal
    val complete = goal > 0 && state.isgToday.count >= goal && baqaraDone

    fun done(i: Int) = plan[i] > 0 && got[i] >= plan[i]
    fun left(i: Int) = (plan[i] - got[i]).coerceAtLeast(0)
    val next: Int? = (slot + 1..plan.lastIndex).firstOrNull { plan[it] > 0 }

    val dial: DialData
        get() {
            val juz = if (state.finished) 31 else Mushaf.juzOf(state.next)
            val start = if (juz <= 1) 1 else (juz - 1) * 20 + 2
            val end = if (juz >= 30) Mushaf.TOTAL else juz * 20 + 1
            return DialData(
                juzDone = (juz - 1).coerceIn(0, 30),
                juzPartial = if (state.finished) 0f else ((state.last - start + 1).coerceAtLeast(0)).toFloat() / (end - start + 1),
                baqaraPages = if (baqaraDone) Mushaf.BAQARA else baqaraRead,
                slots = plan.indices.map { if (plan[it] > 0) got[it].toFloat() / plan[it] else 0f },
                current = if (complete) -1 else slot,
            )
        }
}

@Composable
fun TodayScreen(
    state: WirdState,
    insets: ScreenInsets,
    onOpenSession: () -> Unit,
    onToggle: (Habit) -> Unit,
    onUndo: () -> Unit,
    onSetup: () -> Unit,
    onPastDays: () -> Unit = {},
    ahd: AhdActions? = null,
    onStation: (Int) -> Unit = {},
    onIstighfar: () -> Unit = {},
    onOpenMushaf: (Int) -> Unit = {},
    onOpenBaqara: () -> Unit = {},
    onOpenPaper: () -> Unit = {},
    onOpenPace: () -> Unit = {},
    onOpenDay: () -> Unit = {},
    onShelter: () -> Unit = {},
) {
    val c = Wird.colors
    val ctx = LocalContext.current
    val day = Day(state, MushafPrefs.baqara(ctx), MushafPrefs.baqaraEnd(ctx) == state.todayKey)

    Column(
        Modifier
            .fillMaxSize()
            .background(c.paper)
            .verticalScroll(rememberScrollState())
            .padding(top = insets.top, bottom = insets.bottom),
    ) {
        Box(Modifier.fillMaxWidth()) {
        // السماء في طبقة وحدها: نجومها ونسيجها لا تُرسم من جديد مع كل سحبة
        Canvas(Modifier.matchParentSize().still()) { sky(night = c.isDark, paper = c.paper) }
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(8.dp))
            DayDial(state, day) { onOpenMushaf(state.next) }
            if (day.complete) {
                Finished(state, day)
            } else {
                Legend()
                Spacer(Modifier.height(10.dp))
                StationCard(state, day, onStation, onOpenBaqara, onOpenMushaf, onShelter)
                Peek(day)
            }
        }
        }

        if (state.isBlank) {
            Spacer(Modifier.height(10.dp))
            Hairline(Modifier.padding(horizontal = Gutter), thick = true)
            ListRow {
                Column(Modifier.weight(1f)) {
                    Text("هل بدأت ختمتك من قبل؟", style = WirdType.body, color = c.ink)
                    Text("اكتب آخر صفحة قرأتها لتبدأ الجلسات بعدها", style = WirdType.small, color = c.muted)
                }
                LineButton("ضبط", onClick = onSetup)
            }
        }

        Road(state, day, ahd, onStation, onOpenBaqara, onOpenMushaf, onShelter)

        DaySentence(state, onOpenDay) {
            when (it) {
                InsightDo.BAQARA -> onOpenBaqara()
                InsightDo.COUNTER -> onIstighfar()
                InsightDo.PACE -> onOpenPace()
                InsightDo.MULK -> onToggle(Habit.MULK)
                InsightDo.KAHF -> onToggle(Habit.KAHF)
                InsightDo.NONE -> {}
            }
        }
        Spacer(Modifier.height(10.dp))

        // القراءة من مصحفك: تسجيلها، وساعتها
        ListRow(onClick = onOpenSession, minHeight = 56.dp) {
            Column(Modifier.weight(1f)) {
                Text("سجّل قراءة من مصحفك", style = WirdType.label.copy(fontWeight = FontWeight.SemiBold), color = c.ink)
                Text("صفحات الختمة، والبقرة إن قرأتها", style = WirdType.small, color = c.muted)
            }
            Text("←", style = WirdType.value.copy(fontFamily = Alexandria), color = c.accent)
        }
        val paper = PaperStore.load(ctx)
        ListRow(onClick = onOpenPaper, minHeight = 56.dp) {
            Column(Modifier.weight(1f)) {
                Text("ساعة المصحف الورقي", style = WirdType.label.copy(fontWeight = FontWeight.SemiBold), color = c.ink)
                Text(
                    if (paper == null) "تقرأ من مصحف ورقي؟ شغّل ساعته"
                    else Istighfar.duration((PaperStore.now(paper) / 1000).toInt()) + if (paper.running) "" else " · متوقفة",
                    style = WirdType.small,
                    color = c.muted,
                )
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
        ListRow(onClick = onPastDays, minHeight = 52.dp) {
            Column(Modifier.weight(1f)) {
                Text("سجّل أيامًا سابقة", style = WirdType.label.copy(fontWeight = FontWeight.SemiBold), color = c.ink)
                Text("قراءات البقرة والعبادات لأيام فاتك تسجيلها", style = WirdType.small, color = c.muted)
            }
            Text("←", style = WirdType.value.copy(fontFamily = Alexandria), color = c.accent)
        }

        // بطاقة روحية واحدة: دعاء ختم القراءة بعد البقرة، وإلا آية اليوم
        Spacer(Modifier.height(30.dp))
        OrnamentDivider()
        Spacer(Modifier.height(16.dp))
        if (state.day.baqara > 0) DuaBlock(Faith.DUA_AFTER_READING) else AyahCard(Faith.ayahOf(state.today))
        Spacer(Modifier.height(12.dp))
    }
}

/** سماء يومك: ليل بنجوم وهلال، أو صباح بشمس، تذوب في ورق الشاشة. */
private fun DrawScope.sky(night: Boolean, paper: Color) {
    val glow = Offset(size.width / 2f, 200.dp.toPx())
    if (night) {
        drawRect(Brush.verticalGradient(0f to SKY_NIGHT, 0.45f to Color(0xFF17251B), 0.68f to Color(0xFF2A2314), 1f to paper))
        drawCircle(
            Brush.radialGradient(listOf(Color(0x30C9A24E), Color.Transparent), glow, 260.dp.toPx()),
            260.dp.toPx(), glow,
        )
        for (i in 0 until 34) {
            val x = (i * 137.5f % 360f) / 360f * size.width
            val y = ((i * 61 % 97) / 97f) * 250.dp.toPx()
            drawCircle(Color(0xFFF3EBD8).copy(alpha = 0.18f + (i % 4) * 0.13f), (0.6f + (i % 3) * 0.45f).dp.toPx(), Offset(x, y))
        }
        val m = Offset(30.dp.toPx(), 40.dp.toPx())
        val moon = Path().apply {
            fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd
            addOval(androidx.compose.ui.geometry.Rect(m, 13.dp.toPx()))
        }
        val bite = Path().apply { addOval(androidx.compose.ui.geometry.Rect(m + Offset(7.dp.toPx(), -5.dp.toPx()), 12.dp.toPx())) }
        drawPath(Path.combine(androidx.compose.ui.graphics.PathOperation.Difference, moon, bite), Color(0xFFF6DE9C))
    } else {
        drawRect(Brush.verticalGradient(0f to SKY_DAY, 0.35f to Color(0xFFF7E3C4), 0.75f to paper, 1f to paper))
        val s = Offset(26.dp.toPx(), 116.dp.toPx())
        drawCircle(Color(0x33F08A3A), 46.dp.toPx(), s)
        drawCircle(Color(0xFFF08A3A), 24.dp.toPx(), s)
        for (i in 0 until 16) {
            val a = i * Math.PI.toFloat() / 8f
            val d = Offset(kotlin.math.cos(a), kotlin.math.sin(a))
            drawLine(Color(0xFFE9531A), s + d * 30.dp.toPx(), s + d * 40.dp.toPx(), 2.dp.toPx(), StrokeCap.Round)
        }
    }
    interlace((if (night) Color(0xFFC9A24E) else Color(0xFF8A5E06)).copy(alpha = 0.10f), 36.dp.toPx(), 0.8.dp.toPx(), fadeDown = true)
}

/** الشمسة، وفي قلبها صفحتك التالية. لمسها يفتح المصحف عليها. */
@Composable
private fun DayDial(state: WirdState, day: Day, onOpen: () -> Unit) {
    val ctx = LocalContext.current
    val surah = remember(state.next) { MushafText.surahName(MushafFonts.text(ctx).surahOf(state.next)) }
    WirdDial(
        day.dial,
        Modifier
            .padding(horizontal = 22.dp)
            // على الشاشات الأقصر تصغر الشمسة ليبقى طرف الطريق ظاهرًا فوق الشريط
            .widthIn(max = (LocalConfiguration.current.screenHeightDp * 0.38f).dp.coerceIn(240.dp, 352.dp))
            .fillMaxWidth()
            .semantics { contentDescription = "الصفحة التالية ${state.next}، سورة $surah" }
            .press(haptic = true, label = "افتح المصحف على صفحتك", onClick = onOpen),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (day.complete) {
                Text("تمّ عهدك", style = WirdType.quran.copy(fontSize = 30.sp, fontWeight = FontWeight.Bold).fixedScale(), color = Color(0xFF8A5E06))
                Text("تقبّل الله منك", style = WirdType.small.fixedScale(), color = LightColors.muted)
            } else {
                Text(
                    if (state.finished) "أتممتَ الختمة" else "صفحتك التالية",
                    style = WirdType.small.fixedScale(),
                    color = LightColors.muted,
                )
                Text(
                    state.next.toString(),
                    style = WirdType.stat.copy(fontSize = 46.sp, lineHeight = 50.sp, fontWeight = FontWeight.Black).fixedScale(),
                    color = INK,
                )
                Text(surah, style = WirdType.label.copy(fontFamily = Amiri, fontSize = 17.sp).fixedScale(), color = Color(0xFF8A5E06))
            }
        }
    }
}

@Composable
private fun Legend() {
    val c = Wird.colors
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(top = 8.dp)) {
        listOf("الإطار: الختمة" to Color(0xFFD9AE52), "البتلات: البقرة" to if (c.isDark) Color(0xFFF6DE9C) else Color(0xFFB8862B), "الأقواس: الاستغفار" to ORANGE)
            .forEach { (label, dot) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).background(dot, CircleShape))
                    Spacer(Modifier.width(5.dp))
                    Text(label, style = WirdType.small.copy(fontSize = 11.sp), color = c.muted)
                }
            }
    }
}

private fun stationActs(
    state: WirdState,
    day: Day,
    onStation: (Int) -> Unit,
    onOpenBaqara: () -> Unit,
    onOpenMushaf: (Int) -> Unit,
): List<StationAct> {
    val slot = day.slot
    val left = day.left(slot)
    val isg = if (left > 0) {
        val minutes = Istighfar.minutesFor(left, Istighfar.rate(state.isg.tests))
        StationAct(
            "استغفر " + Istighfar.num(left),
            minutes?.let { "نحو " + Istighfar.durationMinutes(it.coerceAtLeast(1)) } ?: "استغفار هذه المحطة",
            "استغفار " + Istighfar.num(left),
        ) { onStation(slot) }
    } else {
        null
    }
    val baqara = if (!day.baqaraDone) {
        StationAct(
            if (day.baqaraWaits) "احسب البقرة" else if (day.baqaraRead > 0) "تابِع البقرة" else "اقرأ البقرة",
            if (day.baqaraWaits) "وصلت آخرها، بقي تأكيدك" else if (day.baqaraRead > 0) "قرأت ${day.baqaraRead} من ${Mushaf.BAQARA} صفحة" else "${Mushaf.BAQARA} صفحة، على دفعات",
            "البقرة",
            onOpenBaqara,
        )
    } else {
        null
    }
    // صباحًا تُكمل البقرة التي بدأتها أولًا، وبقية اليوم استغفار المحطة أولًا
    val first = if (slot <= 1 && day.baqaraRead > 0) listOf(baqara, isg) else listOf(isg, baqara)
    val mulk = if (slot >= 5 && !state.day.mulk) {
        StationAct("اقرأ سورة الملك", "قبل النوم", "سورة الملك") { onOpenMushaf(BAQARA_MULK_PAGE) }
    } else {
        null
    }
    val khatma = if (!state.finished) {
        StationAct("اقرأ من صفحة ${state.next}", "ختمتك", "قراءة ختمتك") { onOpenMushaf(state.next) }
    } else {
        null
    }
    return (first + mulk + khatma).filterNotNull()
}

/** لوح ليلي بإطار ذهبي: لوح المحطة في المظهرين. */
private fun Modifier.stationBoard(): Modifier = this
    .background(CARD)
    .border(1.dp, Color(0xFFC9992F))
    .padding(3.dp)
    .border(0.5.dp, Color(0x55C9992F))

/** زر المحطة البرتقالي: العمل المطلوب الآن، بضغطة. */
@Composable
private fun BigAct(title: String, sub: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 62.dp)
            .background(ORANGE)
            .press(haptic = true, label = title, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = WirdType.section.copy(fontSize = 22.sp, fontWeight = FontWeight.ExtraBold), color = INK, maxLines = 1)
            Text(sub, style = WirdType.small.copy(fontWeight = FontWeight.Medium), color = INK, maxLines = 1)
        }
        Canvas(Modifier.size(18.dp)) {
            // مثلث التشغيل، كما في التصميم المعتمد
            val p = Path().apply {
                moveTo(size.width * 0.1f, 0f)
                lineTo(size.width, size.height / 2f)
                lineTo(size.width * 0.1f, size.height)
                close()
            }
            drawPath(p, INK)
        }
    }
}

@Composable
private fun ShelterLink(onShelter: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .press(haptic = true, label = "الملجأ: للحظة الضعف", onClick = onShelter),
        contentAlignment = Alignment.Center,
    ) {
        Text("لحظة ضعف؟ ادخل الملجأ", style = WirdType.small.copy(fontWeight = FontWeight.SemiBold), color = Color(0xFFFF9A66))
    }
}

@Composable
private fun StationCard(
    state: WirdState,
    day: Day,
    onStation: (Int) -> Unit,
    onOpenBaqara: () -> Unit,
    onOpenMushaf: (Int) -> Unit,
    onShelter: () -> Unit,
) {
    val acts = stationActs(state, day, onStation, onOpenBaqara, onOpenMushaf)
    val (prayer, minutes) = state.nextPrayer
    Column(
        Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .widthIn(max = 520.dp)
            .stationBoard()
            .padding(start = 12.dp, end = 12.dp, top = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "محطتك الآن: " + state.part.title,
                style = WirdType.section.copy(fontSize = 18.sp, fontWeight = FontWeight.ExtraBold),
                color = GOLD,
                modifier = Modifier.weight(1f),
            )
            Text("${prayer.title} ${Fmt.inMinutes(minutes)}", style = WirdType.small.copy(fontSize = 11.sp), color = CARD_MUTED)
        }
        Spacer(Modifier.height(8.dp))
        val main = acts.firstOrNull()
        if (main != null) {
            BigAct(main.title, main.sub, main.run)
        } else {
            BigAct("افتح المصحف", "محطتك تمّت، تقبّل الله") { onOpenMushaf(state.next) }
        }
        val then = acts.drop(1).take(2)
        if (then.isNotEmpty()) {
            Text(
                then.joinToString(" · ") { "ثم " + it.then },
                style = WirdType.small,
                color = CARD_MUTED,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
        }
        ShelterLink(onShelter)
    }
}

/** طرف الطريق تحت المحطة، ليُعرف أن وراءها يومًا يُسحب إليه. */
@Composable
private fun Peek(day: Day) {
    val c = Wird.colors
    val n = day.next
    Column(Modifier.fillMaxWidth().padding(horizontal = Gutter, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (n != null) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Marker(StationState.AHEAD)
                Spacer(Modifier.width(10.dp))
                Text(
                    "التالي: " + Istighfar.SLOTS[n],
                    style = WirdType.title.copy(fontWeight = FontWeight.Bold),
                    color = c.ink,
                    modifier = Modifier.weight(1f),
                )
                Text(Istighfar.num(day.plan[n]) + " استغفار", style = WirdType.small, color = c.muted)
            }
        }
        Spacer(Modifier.height(4.dp))
        Text("اسحب لتشوف طريق يومك ⌄", style = WirdType.small.copy(fontSize = 11.sp), color = c.muted)
    }
}

/** يوم تمّ: آية الختام، وجلساتك السبع، وحصيلة اليوم، ومتى يبدأ الغد. */
@Composable
private fun Finished(state: WirdState, day: Day) {
    val c = Wird.colors
    Column(Modifier.fillMaxWidth().padding(horizontal = Gutter), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(14.dp))
        Text(
            "﴿سَمِعْنَا وَأَطَعْنَا ۖ غُفْرَانَكَ رَبَّنَا وَإِلَيْكَ الْمَصِيرُ﴾",
            style = WirdType.quran.copy(fontSize = 21.sp, lineHeight = 38.sp),
            color = c.gold,
            textAlign = TextAlign.Center,
        )
        Text("البقرة · الآية 285", style = WirdType.small.copy(fontSize = 11.sp), color = c.muted)
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Istighfar.SLOTS.indices.forEach { i ->
                Shamsa(size = 40.dp, muted = !day.done(i))
            }
        }
        Spacer(Modifier.height(18.dp))
        val pages = state.todaySessions.sumOf { it.pages }
        Text(
            "اليوم: ${Fmt.pages(pages)} من الختمة · ${state.day.baqara} بقرة · ${Istighfar.num(state.isgToday.count)} استغفار",
            style = WirdType.body.copy(fontWeight = FontWeight.SemiBold),
            color = c.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().border(1.dp, c.gold.copy(alpha = 0.6f)).padding(12.dp),
        )
        Spacer(Modifier.height(12.dp))
        Text("غدًا يبدأ طريقك مع الفجر " + Fmt.clock(state.times.fajr), style = WirdType.small, color = c.muted)
        Spacer(Modifier.height(14.dp))
    }
}

private enum class StationState { DONE, NOW, MISSED, AHEAD }

@Composable
private fun Marker(s: StationState) {
    val c = Wird.colors
    Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) {
        when (s) {
            StationState.DONE -> Shamsa(size = 34.dp, ornate = false)
            StationState.NOW -> {
                Canvas(Modifier.size(34.dp)) { drawCircle(ORANGE, style = Stroke(3.dp.toPx())) }
                Shamsa(size = 26.dp, ornate = false)
            }
            else -> Canvas(Modifier.size(22.dp)) {
                val dash = if (s == StationState.MISSED) PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())) else null
                drawCircle(c.paper)
                drawCircle(Color(0xFFC9992F), style = Stroke(2.dp.toPx(), pathEffect = dash))
            }
        }
    }
}

/** طريق اليوم: محطاته السبع، ومحطتك الحالية مفتوحة على ما فيها. */
@Composable
private fun Road(
    state: WirdState,
    day: Day,
    ahd: AhdActions?,
    onStation: (Int) -> Unit,
    onOpenBaqara: () -> Unit,
    onOpenMushaf: (Int) -> Unit,
    onShelter: () -> Unit,
) {
    val c = Wird.colors
    SectionHeader("طريق يومك", Fmt.date(state.today))
    Istighfar.SLOTS.forEachIndexed { i, name ->
        val s = when {
            day.done(i) -> StationState.DONE
            i == day.slot -> StationState.NOW
            i < day.slot -> StationState.MISSED
            else -> StationState.AHEAD
        }
        val line = when {
            day.plan[i] == 0 -> if (day.got[i] > 0) Istighfar.num(day.got[i]) else "بلا عدد"
            day.done(i) -> Istighfar.num(day.got[i]) + " · تمّت"
            day.got[i] == 0 && i >= day.slot -> Istighfar.num(day.plan[i])
            else -> Istighfar.num(day.got[i]) + " من " + Istighfar.num(day.plan[i])
        }
        Row(
            Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(horizontal = Gutter),
        ) {
            // خط الطريق ومحطته
            Box(Modifier.width(34.dp).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
                Box(
                    Modifier
                        .width(3.dp)
                        .fillMaxHeight()
                        .background(if (i < day.slot) Color(0xFFC9992F) else c.line),
                )
                Box(Modifier.padding(top = 9.dp)) { Marker(s) }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .press(haptic = true, label = "$name: $line. افتح المسبحة") { onStation(i) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        name,
                        style = WirdType.section.copy(fontSize = if (i == day.slot) 20.sp else 17.sp, fontWeight = FontWeight.ExtraBold),
                        color = if (s == StationState.MISSED || s == StationState.AHEAD) c.muted else c.ink,
                        modifier = Modifier.weight(1f),
                    )
                    Text(line, style = WirdType.small, color = c.muted)
                }
                if (i == day.slot) OpenStation(state, day, ahd, onStation, onOpenBaqara, onOpenMushaf, onShelter)
            }
        }
    }
    Spacer(Modifier.height(10.dp))
}

@Composable
private fun OpenStation(
    state: WirdState,
    day: Day,
    ahd: AhdActions?,
    onStation: (Int) -> Unit,
    onOpenBaqara: () -> Unit,
    onOpenMushaf: (Int) -> Unit,
    onShelter: () -> Unit,
) {
    val slot = day.slot
    val left = day.left(slot)
    Column(
        Modifier
            .fillMaxWidth()
            .stationBoard()
            .padding(start = 12.dp, end = 12.dp, top = 12.dp),
    ) {
        BigAct(
            if (left > 0) "استغفر " + Istighfar.num(left) else "استغفر زيادة",
            if (left > 0) "${Istighfar.num(day.got[slot])} حتى الآن" else "استغفار المحطة تمّ",
        ) { onStation(slot) }
        DoorRow("البقرة", if (day.baqaraDone) "تمّت اليوم" else "${day.baqaraRead} من ${Mushaf.BAQARA} صفحة", onOpenBaqara)
        DoorRow("ختمتك", if (state.finished) "أتممتها" else "من الصفحة ${state.next}") { onOpenMushaf(state.next) }
        if (ahd != null) {
            fun done(h: Habit) = ahd.hasHabit(h)
            val habits = buildList {
                if (slot == 0) add(Habit.FAJR)
                if (slot == 1) add(Habit.DUHA)
                if (state.friday && slot in 1..3) add(Habit.KAHF)
                if (slot == 5) add(Habit.ISHA)
                if (slot >= 5) add(Habit.MULK)
                if (slot == 6) add(Habit.QIYAM)
            }
            habits.forEach { h -> TickRow(h.title, h.hint, done(h)) { ahd.toggleHabit(h) } }
            if (slot >= 5) {
                val kursi = (state.dhikrToday["a_kursi"] ?: 0) > 0
                TickRow("آية الكرسي", "عند النوم", kursi) { ahd.setDhikr("a_kursi", if (kursi) 0 else 1) }
            }
        }
        ShelterLink(onShelter)
    }
}

@Composable
private fun DoorRow(title: String, line: String, onClick: () -> Unit) {
    Hairline(color = Color(0x33F3EBD8))
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .press(haptic = true, label = title, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = WirdType.body.copy(fontWeight = FontWeight.Bold), color = CARD_INK)
            Text(line, style = WirdType.small, color = CARD_MUTED)
        }
        Text("←", style = WirdType.value.copy(fontFamily = Alexandria), color = ORANGE)
    }
}

@Composable
private fun TickRow(title: String, hint: String, checked: Boolean, onClick: () -> Unit) {
    Hairline(color = Color(0x33F3EBD8))
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .press(role = Role.Checkbox, haptic = true, label = title, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = WirdType.body.copy(fontWeight = FontWeight.Bold), color = CARD_INK)
            Text(hint, style = WirdType.small, color = CARD_MUTED)
        }
        CheckSquare(checked, onDark = true)
    }
}
