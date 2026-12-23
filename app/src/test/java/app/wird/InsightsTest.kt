package app.wird

import app.wird.data.ActEntity
import app.wird.data.DayEntity
import app.wird.data.SessionEntity
import app.wird.domain.ActKind
import app.wird.domain.Ahd
import app.wird.domain.AhdPeriod
import app.wird.domain.DayBook
import app.wird.domain.DayClock
import app.wird.domain.DayPart
import app.wird.domain.DayTimes
import app.wird.domain.Facts
import app.wird.domain.Fmt
import app.wird.domain.InsightDo
import app.wird.domain.Insights
import app.wird.domain.IsgData
import app.wird.domain.IsgSettings
import app.wird.domain.Istighfar
import app.wird.domain.Marks
import app.wird.domain.Prayer
import app.wird.domain.ReadWindow
import app.wird.domain.Sittings
import app.wird.domain.SpeedTest
import app.wird.domain.Trust
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

/** الفهم: كل قاعدة تصمت حتى تكفيها الأيام، والأعداد القديمة لا يتغيّر منها شيء. */
class InsightsTest {
    private val t = DayTimes(300, 390, 700, 870, 1000, 1085)
    private val today: LocalDate = LocalDate.of(2026, 12, 23) // أربعاء

    private fun ms(d: LocalDate, minute: Int) = d.atStartOfDay().plusMinutes(minute.toLong()).toEpochSecond(ZoneOffset.UTC) * 1000

    private fun baqara(d: LocalDate, minute: Int = 330, sec: Int = 72, closed: Boolean = true) = ActEntity(
        day = Fmt.key(d), kind = ActKind.BAQARA.key, startAt = ms(d, minute), endAt = ms(d, minute) + 3_600_000, activeSec = sec * 48,
        amount = 48, fromPage = 2, toPage = 49, trust = Trust.MEASURED.key, runId = ms(d, minute), closed = closed, at = "09:00",
        marks = Marks.pages((2..49).associateWith { sec }),
    )

    private fun sitting(d: LocalDate, minute: Int, n: Int, sec: Int, trust: Trust = Trust.MEASURED, slot: Int = -1, h: List<Int> = emptyList()) = ActEntity(
        day = Fmt.key(d), kind = ActKind.ISTIGHFAR.key, startAt = ms(d, minute), endAt = ms(d, minute) + sec * 1000L,
        activeSec = sec, amount = n, trust = trust.key, slot = slot, marks = Marks.list(h),
    )

    private fun facts(
        acts: List<ActEntity> = emptyList(), days: List<DayEntity> = emptyList(), dhikr: Map<String, Map<String, Int>> = emptyMap(),
        d: LocalDate = today, minute: Int = 720, page: Int = 2, waiting: Int = 0, next: Pair<Prayer, Int> = Prayer.ASR to 150, slot: Int? = null,
        isg: IsgData = IsgData(tests = listOf(SpeedTest("2026-12-22T14:00", 100, 103_000), SpeedTest("2026-12-22T14:05", 100, 102_300))),
    ) = Facts(d, minute, DayPart.at(minute, t), next, acts, days.associateBy { it.key }, dhikr, isg, page, waiting, slot, { t }, ZoneOffset.UTC)

    /* ── أقسام اليوم: المصدر صار واحدًا، والنتائج كما كانت ── */

    @Test
    fun oneSplitOfTheDayGivesTheOldAnswers() {
        listOf(t, DayTimes(251, 341, 760, 975, 1181, 1270), DayTimes(298, 385, 697, 862, 1000, 1085)).forEach { t ->
            for (m in 0 until 1440) {
                val window = when {
                    m < t.fajr -> ReadWindow.NIGHT
                    m < t.dhuhr -> ReadWindow.FAJR
                    m < t.asr -> ReadWindow.DHUHR
                    m < t.maghrib -> ReadWindow.ASR
                    m < t.isha -> ReadWindow.MAGHRIB
                    else -> ReadWindow.NIGHT
                }
                assertEquals("$m", window, DayClock.windowAt(m, t))
                val period = when {
                    m in t.fajr until t.sunrise -> AhdPeriod.DAWN
                    m in t.sunrise until t.asr -> AhdPeriod.DAY
                    m in t.asr until t.isha -> AhdPeriod.EVENING
                    else -> AhdPeriod.NIGHT
                }
                assertEquals("$m", period, AhdPeriod.at(m, t))
                val i = Istighfar.slotStarts(t).indexOfLast { m >= it }
                assertEquals("$m", if (i < 0) Istighfar.SLOTS.lastIndex else i, Istighfar.slotAt(m, t))
            }
        }
    }

    /* ── جلسات الاستغفار ── */

    @Test
    fun speedComesFromHisSittingsNotThePulse() {
        val l = listOf(sitting(today, 720, 1000, 1000), sitting(today, 800, 500, 500), sitting(today, 60, 900, 900, Trust.PACED), sitting(today, 900, 50, 10))
        assertNull(Sittings.rate(l))
        val r = Sittings.rate(l + sitting(today, 1010, 500, 500))!!
        assertEquals(60.0, r.perMinute, 0.01)
        assertEquals(3, r.sittings)
        val isg = facts().isg // 58.4
        assertNull(Sittings.tune(l + sitting(today, 1010, 500, 500), isg))
        val fast = (0..3).map { sitting(today, 700 + it, 600, 560) }
        assertEquals(64.3, Sittings.tune(fast, isg)!!, 0.01)
    }

    @Test
    fun fitsTheTimeBeforePrayer() {
        assertEquals(850, Sittings.fit(20, 58.4))
        assertNull(Sittings.fit(7, 58.4))
        assertNull(Sittings.fit(200, 58.4))
        assertNull(Sittings.fit(20, null))
    }

    @Test
    fun pulseIsDescribedNotJudged() {
        assertEquals("إيقاعك ثابت من أول مئة إلى آخرها.", Sittings.pulseLine(listOf(100, 101, 99, 103)))
        assertEquals("إيقاعك ثابت حتى 700، ثم يهدأ.", Sittings.pulseLine(listOf(100, 101, 99, 103, 100, 100, 101, 115, 117, 120)))
        assertNull(Sittings.pulseLine(listOf(100, 101)))
        val long = List(5) { sitting(today.minusDays(it.toLong()), 720, 900, 950, h = listOf(100, 100, 100, 100, 100, 100, 118, 120, 119)) }
        assertNull(Sittings.longRhythm(long.take(4)))
        assertEquals(6, Sittings.longRhythm(long))
    }

    @Test
    fun movingASlotNeedsFiveMissesAndRealUse() {
        val s = IsgSettings()
        fun row(duha: Int, free: Boolean = false) = if (free) mapOf(Istighfar.TOTAL to 4500) else
            mapOf(Istighfar.TOTAL to 4500 + duha) + listOf(1000, duha, 1000, 500, 1000, 500, 500).mapIndexed { i, n -> Istighfar.slotKey(i) to n }
        val dhikr = (1..7).associate { Fmt.key(today.minusDays(it.toLong())) to row(if (it <= 2) 500 else 0) }
        val m = Sittings.move(dhikr, s, today)!!
        assertEquals(1, m.from)
        assertEquals(5, m.missed)
        val after = Sittings.apply(m, s)
        assertEquals(s.planTotal, after.planTotal)
        assertEquals(0, after.slots[1])
        assertNull(Sittings.move((1..7).associate { Fmt.key(today.minusDays(it.toLong())) to row(if (it <= 3) 500 else 0) }, s, today))
        // من يستعمل العدّاد الحر لا نقول له إن كل جلساته فاتت
        assertNull(Sittings.move((1..7).associate { Fmt.key(today.minusDays(it.toLong())) to row(0, free = true) }, s, today))
    }

    /* ── دفتر اليوم ── */

    @Test
    fun dayKeepsItsTotalsAndShowsTheRestAsWritten() {
        val k = Fmt.key(today)
        val acts = listOf(
            baqara(today, 330).copy(at = "06:40"),
            sitting(today, 720, 600, 620, slot = 2),
            sitting(today, 60, 900, 950, Trust.PACED),
        )
        val sessions = listOf(
            SessionEntity(1, k, 0, true, 100, 99, "06:40"),
            SessionEntity(2, k, 1, true, 100, 104, "12:30"),
        )
        val row = mapOf(Istighfar.TOTAL to 2600, Istighfar.slotKey(2) to 1000, Istighfar.PACED to 900)
        val r = DayBook.of(k, DayEntity(k, baqara = 3), sessions, acts, row, t, ZoneOffset.UTC)
        assertEquals(3, r.baqara)
        assertEquals(3 * 48 + 5, r.pages)
        // المجموع في الصفوف هو العدد المحفوظ نفسه
        assertEquals(2600, r.entries.filter { !it.reading }.sumOf { it.amount })
        assertEquals(listOf(600, 400, 700, 900).sorted(), r.entries.filter { !it.reading }.map { it.amount }.sorted())
        assertEquals(3, r.entries.count { it.kind == ActKind.BAQARA })
        assertEquals(1, r.entries.count { it.kind == ActKind.KHATMA && it.trust == Trust.HAND })
        // ما بعد منتصف الليل آخر اليوم، وما لا وقت له بعده
        assertEquals(listOf<Int?>(330, 700, 720, 750, 750, 60, null, null), r.entries.map { it.minute })
    }

    @Test
    fun aPageResumedIsOnePage() {
        // وقف عند الصفحة 21 ثم أكمل منها: عشرون صفحة ثم خمس، لا ست
        val first = baqara(today, closed = false).copy(amount = 20, toPage = 21, at = "", marks = Marks.pages((2..21).associateWith { 60 }))
        val next = first.copy(startAt = first.startAt + 9_000_000, amount = 6, fromPage = 21, toPage = 26, marks = Marks.pages((21..26).associateWith { 60 }))
        val r = DayBook.of(Fmt.key(today), null, emptyList(), listOf(first, next), null, t, ZoneOffset.UTC)
        assertEquals(25, r.pages)
    }

    @Test
    fun oldDaysWithoutTheLedgerStillDraw() {
        val row = mapOf(Istighfar.TOTAL to 1500, Istighfar.slotKey(0) to 1000, Istighfar.slotKey(4) to 500, Istighfar.PACED to 500)
        val r = DayBook.of("2026-12-01", null, emptyList(), emptyList(), row, t, ZoneOffset.UTC)
        assertEquals(listOf(1000, 500), r.entries.map { it.amount })
        assertEquals(1500, r.istighfar)
        // عدد عُدِّل إلى أقل من جلساته: لا يظهر شيء زائد
        val low = DayBook.of("2026-12-01", null, emptyList(), listOf(sitting(LocalDate.of(2026, 12, 1), 720, 600, 600)), mapOf(Istighfar.TOTAL to 100), t, ZoneOffset.UTC)
        assertEquals(1, low.entries.size)
        assertEquals(100, low.istighfar)
    }

    @Test
    fun petalsDoNotSitOnEachOther() {
        val a = DayBook.spread(listOf(10f, 12f, 13f, 200f), 10f)
        assertEquals(listOf(10f, 20f, 30f, 200f), a)
        val b = DayBook.spread(listOf(340f, 350f, 355f, 358f), 10f)
        for (i in 1 until b.size) assertTrue(b[i] - b[i - 1] >= 9.99f)
        assertTrue(b.last() - b.first() <= 350f)
        assertEquals(90f, DayBook.angle(300 + 360, 300), 0.01f)
        assertEquals(DayBook.angle(10, 300), 360f * (1150f / 1440f), 0.01f)
    }

    /* ── الجملة ── */

    @Test
    fun silentUntilItKnows() {
        val f = facts()
        assertNull(Insights.remaining(f))
        assertTrue(Insights.notes(f).isEmpty())
        assertEquals("learn", Insights.pick(f, emptyMap())!!.id)
        val one = facts(listOf(baqara(today.minusDays(1))))
        assertNull(Insights.remaining(one))
        assertTrue(Insights.pick(one, emptyMap())!!.text.contains("1 من 5"))
    }

    @Test
    fun remainingUsesHisOwnSpeed() {
        val two = listOf(baqara(today.minusDays(1), sec = 60), baqara(today.minusDays(2), sec = 66))
        val f = facts(two, dhikr = mapOf(Fmt.key(today) to mapOf(Istighfar.TOTAL to 2500)), page = 37)
        val r = Insights.remaining(f)!!
        assertEquals(14, r.baqara) // 13 صفحة × 63 ثانية
        assertEquals(43, r.istighfar)
        val i = Insights.pick(f, emptyMap())!!
        assertEquals("بقي من البقرة 13 صفحة، نحو 14 دقيقة، والعصر بعد ساعتين و30 دقيقة. تتمّها قبله.", i.text)
        assertEquals(InsightDo.BAQARA, i.action)
        // الوقت لا يكفي: لا وعد
        val tight = facts(two, page = 37, next = Prayer.ASR to 12)
        assertFalse(Insights.pick(tight, emptyMap())!!.id == "fit-baqara")
        // أتمّها اليوم
        val done = facts(two, days = listOf(DayEntity(Fmt.key(today), baqara = 1)))
        assertEquals(0, Insights.remaining(done)!!.baqara)
    }

    @Test
    fun heavyDayGetsNoNumbers() {
        val acts = (1..6L).map { baqara(today.minusDays(it)) }
        val f = facts(acts, dhikr = mapOf(Fmt.key(today) to mapOf(Ahd.MIN_FLAG to 1)))
        val i = Insights.pick(f, emptyMap())!!
        assertEquals("minimum", i.id)
        assertFalse(i.text.any { it.isDigit() })
        assertEquals("waiting", Insights.pick(facts(acts, waiting = 412), emptyMap())!!.id)
    }

    @Test
    fun aNoteStaysItsDayThenRestsAWeek() {
        val acts = (1..6L).map { baqara(today.minusDays(it), sec = 70 + it.toInt()) }
        val f = facts(acts, days = listOf(DayEntity(Fmt.key(today), baqara = 1)))
        assertEquals("usual", Insights.pick(f, emptyMap())!!.id)
        assertEquals("usual", Insights.pick(f, mapOf("usual" to Fmt.key(today)))!!.id)
        assertEquals("nudge", Insights.pick(f, mapOf("usual" to Fmt.key(today.minusDays(3))))!!.id)
        assertEquals("usual", Insights.pick(f, mapOf("usual" to Fmt.key(today.minusDays(7))))!!.id)
    }

    @Test
    fun steadyTimeNeedsTwoWeeks() {
        val short = (0..11L).map { sitting(today.minusDays(it), 320, 200, 200) }
        assertNull(Insights.steady(facts(short)))
        val long = (0..13L).filter { it != 3L && it != 5L }.map { sitting(today.minusDays(it), 320, 200, 200) }
        assertEquals("بعد الفجر أثبت أوقاتك: 12 يومًا من آخر 14.", Insights.steady(facts(long))!!.text)
    }

    @Test
    fun startEffectNeedsBothSides() {
        val early = (1..12L).map { baqara(today.minusDays(it * 2), 330) }
        assertNull(Insights.start(facts(early)))
        val late = (1..9L).map { d -> baqara(today.minusDays(d * 2 + 1), 900, closed = d <= 4) }
        assertEquals("حين تبدأ البقرة قبل الظهر تتمّها في يومها 12 من 12، وبعده 4 من 9.", Insights.start(facts(early + late))!!.text)
    }

    @Test
    fun harvestIsForFridayOnly() {
        val fri = LocalDate.of(2026, 12, 25)
        val days = (0..5L).map { DayEntity(Fmt.key(fri.minusDays(it)), baqara = 1) }
        val dhikr = (0..6L).associate { Fmt.key(fri.minusDays(it)) to mapOf(Istighfar.TOTAL to 4500, Istighfar.SECONDS to 4600) }
        assertNull(Insights.harvest(facts(days = days, dhikr = dhikr)))
        assertEquals("حصاد أسبوعك: 6 بقرات و31,500 استغفار، ونحو 8 ساعات و55 دقيقة مع وِردك.", Insights.harvest(facts(days = days, dhikr = dhikr, d = fri))!!.text)
        assertNull(Insights.harvest(facts(d = fri)))
    }

    @Test
    fun mulkIsOfferedNotTicked() {
        val a = baqara(today).copy(kind = ActKind.READ.key, runId = 0, closed = false, marks = Marks.pages(mapOf(562 to 60, 563 to 60, 564 to 50)))
        assertEquals(InsightDo.MULK, Insights.read(facts(listOf(a)))!!.action)
        assertNull(Insights.read(facts(listOf(a), days = listOf(DayEntity(Fmt.key(today), mulk = true)))))
        assertNull(Insights.read(facts(listOf(a.copy(marks = "562:60,563:60")))))
        assertNotNull(a)
    }
}
