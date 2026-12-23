package app.wird

import app.wird.data.ActEntity
import app.wird.data.PaperClock
import app.wird.data.SessionEntity
import app.wird.domain.ActKind
import app.wird.domain.Marks
import app.wird.domain.Mushaf
import app.wird.domain.ReadMeter
import app.wird.domain.Reading
import app.wird.domain.Readings
import app.wird.domain.TapMeter
import app.wird.domain.Trust
import app.wird.domain.hundreds
import app.wird.domain.isOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** دفتر الجلسات: ساعة القراءة، وساعة النقر، وجمع الدفعات في قراءة واحدة، والعادة. */
class ActsTest {
    private val all = Mushaf.BAQARA_FIRST..Mushaf.BAQARA_LAST

    private fun part(run: Long, start: Long, pages: IntRange, sec: Int, day: String = "2026-12-22", closed: Boolean = false, trust: Trust = Trust.MEASURED) =
        ActEntity(
            day = day, kind = ActKind.BAQARA.key, startAt = start, endAt = start + sec * pages.count() * 1000L,
            activeSec = sec * pages.count(), amount = pages.count(), fromPage = pages.first, toPage = pages.last, trust = trust.key,
            runId = run, closed = closed, at = if (closed) "15:00" else "",
            marks = if (trust == Trust.MEASURED) Marks.pages(pages.associateWith { sec }) else "",
        )

    @Test
    fun clockCountsPagesAndStopsWhenHidden() {
        val m = ReadMeter.of(null)
        m.open(2, 0)
        m.turn(3, 60_000)
        m.hide(90_000)
        m.show(690_000) // عشر دقائق خارج المصحف
        m.turn(4, 720_000)
        m.turn(5, 725_000) // تقليب سريع
        assertEquals(mapOf(2 to 60, 3 to 60), m.read(all))
        assertEquals(1, m.hides)
        assertEquals(600_000, m.hiddenMs)
        assertTrue(m.stops.isEmpty())
    }

    @Test
    fun longStayIsAskedAboutNotCountedSilently() {
        val m = ReadMeter.of(null)
        m.open(14, 0)
        m.turn(15, 8 * 60_000)
        assertEquals(75, m.read(all)[14])
        assertEquals(8 * 60 - 75, m.stopsIn(all)[14])
        // لمسة أثناء الصفحة تعني أن صاحبها حاضر
        val n = ReadMeter.of(null)
        n.open(14, 0)
        n.touch(4 * 60_000)
        n.turn(15, 8 * 60_000)
        assertEquals(480, n.read(all)[14])
        assertTrue(n.stops.isEmpty())
    }

    @Test
    fun limitFollowsHisOwnPace() {
        val m = ReadMeter.of(60.0)
        m.open(2, 0)
        m.turn(3, 170_000)
        m.turn(4, 170_000 + 190_000)
        assertEquals(170, m.read(all)[2])
        assertEquals(60, m.read(all)[3])
        assertEquals(130, m.stopsIn(all)[3])
    }

    @Test
    fun pagesOutsideTheSurahAreNotItsTime() {
        val m = ReadMeter.of(null)
        m.open(49, 0)
        m.turn(50, 60_000)
        m.turn(51, 120_000)
        assertEquals(setOf(49), m.read(all).keys)
    }

    @Test
    fun silenceIsNotDhikr() {
        val m = TapMeter()
        var t = 0L
        repeat(100) { m.tap(t); t += 1_000 }
        t += 50_000 // سكوت 51 ثانية
        repeat(100) { m.tap(t); t += 1_000 }
        assertEquals(200, m.count)
        assertEquals(1, m.pauses)
        // 198 فاصلًا مقيسًا وفاصل معتاد مكان السكوت
        assertEquals(199, m.activeSec)
        assertEquals(50_000, m.pausedMs)
        assertEquals(listOf(99, 100), m.hundreds)
    }

    @Test
    fun silenceFitsWhoeverIsCounting() {
        // سريع: سبع ثوانٍ عنده سكوت، وبطيء: ليست سكوتًا
        fun pauses(rate: Double?, gap: Long) = TapMeter.of(rate).run { tap(0); tap(1_000); tap(1_000 + gap); pauses }
        assertEquals(1, pauses(60.0, 7_000))
        assertEquals(0, pauses(30.0, 7_000))
        assertEquals(0, pauses(null, 7_000))
        assertEquals(1, pauses(10.0, 21_000))
        assertEquals(0, pauses(150.0, 4_900))
    }

    @Test
    fun undoTakesTheHundredBack() {
        val m = TapMeter()
        repeat(100) { m.tap(it * 1_000L) }
        assertEquals(1, m.hundreds.size)
        m.undo()
        assertEquals(99, m.count)
        assertTrue(m.hundreds.isEmpty())
        m.tap(100_000)
        assertEquals(listOf(100), m.hundreds)
        repeat(300) { m.undo() }
        assertEquals(0, m.count)
    }

    @Test
    fun partsBetweenPrayersAreOneReading() {
        val acts = listOf(
            part(1, 1, 2..21, 60),
            part(1, 5_000_000, 22..36, 64),
            part(1, 9_000_000, 37..49, 65, closed = true),
        )
        val r = Readings.all(acts).single()
        assertTrue(r.closed && r.full)
        assertEquals(48, r.covered)
        assertEquals(20 * 60 + 15 * 64 + 13 * 65, r.seconds)
        assertEquals(50, r.minutes)
    }

    @Test
    fun paperPartCountsButHandOrMissingPagesDoNotCompare() {
        val paper = listOf(part(1, 1, 2..21, 60), part(1, 5_000_000, 22..49, 62, closed = true, trust = Trust.CLOCKED))
        assertTrue(Readings.all(paper).single().full)
        val half = listOf(part(2, 1, 2..21, 60, closed = true))
        assertFalse(Readings.all(half).single().full)
        val open = listOf(part(3, 1, 2..49, 60))
        assertFalse(Readings.all(open).single().full)
    }

    @Test
    fun continuingKeepsTheSameReading() {
        val open = listOf(part(7, 1, 2..21, 60))
        assertEquals(7L, Readings.open(open, 22)?.id)
        // يبدأ من أول السورة: قراءة جديدة
        assertNull(Readings.open(open, 2))
        assertNull(Readings.open(listOf(part(7, 1, 2..49, 60, closed = true)), 22))
    }

    @Test
    fun usualIsTheMiddleAndNeedsEnoughReadings() {
        val m = listOf(58, 62, 55, 57, 61, 60).map { it * 60 }
        assertNull(Readings.usual(m.take(4)))
        val u = Readings.usual(m)!!
        assertEquals(59.0, u.mid / 60, 0.001)
        assertEquals(57.25, u.low / 60, 0.001)
        assertEquals(60.75, u.high / 60, 0.001)
        // يوم شاذ لا يفسد العادة
        assertEquals(60.0, Readings.usual(m + 600 * 60)!!.mid / 60, 0.001)
    }

    @Test
    fun comparisonSaysTheNumbersPlainly() {
        fun reading(day: String, min: Int, id: Long) = Reading(id, listOf(part(id, id, 2..49, min * 60 / 48, day, closed = true)))
        val today = reading("2026-12-22", 48, 9)
        assertTrue(Readings.compare(today, emptyList()).startsWith("أول قراءة"))
        assertEquals("أمس 60.", Readings.compare(today, listOf(reading("2026-12-21", 60, 1))))
        assertEquals("يوم السبت 60.", Readings.compare(today, listOf(reading("2026-12-19", 60, 1))))
        val before = (1..6).map { reading("2026-12-${15 + it}", listOf(56, 60, 56, 56, 60, 60)[it - 1], it.toLong()) }
        assertEquals("أمس 60. وعادتك حوالي 58.", Readings.compare(today, before))
    }

    @Test
    fun marksSurviveText() {
        assertEquals(mapOf(2 to 70, 3 to 0), Marks.pages(Marks.pages(mapOf(2 to 70, 3 to 0))))
        assertEquals(emptyMap<Int, Int>(), Marks.pages(""))
        assertEquals(mapOf(4 to 9), Marks.pages("x:1,4:9,5"))
        val a = part(0, 1, 2..3, 60).copy(kind = ActKind.ISTIGHFAR.key, marks = "97,98")
        assertEquals(listOf(97, 98), a.hundreds)
    }

    @Test
    fun linkToTheSessionRow() {
        val a = part(1, 1, 37..49, 60, closed = true)
        assertTrue(a.isOf(SessionEntity(3, "2026-12-22", 1, true, 10, 9, "15:00")))
        assertFalse(a.isOf(SessionEntity(3, "2026-12-22", 1, false, 10, 12, "15:00")))
        assertFalse(part(1, 1, 37..49, 60).isOf(SessionEntity(3, "2026-12-22", 1, true, 10, 9, "15:00")))
    }

    @Test
    fun paperClockSurvivesPauseAndReboot() {
        val c = PaperClock.start(1_000_000, 50_000)
        assertEquals(600_000, c.elapsed(1_600_000, 650_000))
        // ساعة الجهاز تغيّرت أثناء القراءة: العدّاد الداخلي هو الحكم
        assertEquals(600_000, c.elapsed(9_000_000, 650_000))
        val p = c.pause(1_600_000, 650_000)
        assertFalse(p.running)
        assertEquals(600_000, p.elapsed(5_000_000, 4_000_000))
        val r = p.resume(5_000_000, 4_000_000)
        assertEquals(660_000, r.elapsed(5_060_000, 4_060_000))
        // إعادة تشغيل: العدّاد الداخلي عاد من الصفر
        assertEquals(720_000, r.elapsed(5_120_000, 30_000))
        assertNotNull(r)
    }
}
