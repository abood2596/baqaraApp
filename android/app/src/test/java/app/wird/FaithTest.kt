package app.wird

import app.wird.data.DayEntity
import app.wird.domain.Faith
import app.wird.domain.Hijri
import app.wird.domain.Stats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class FaithTest {
    @Test
    fun milestonesAdvanceWithTotal() {
        assertEquals(1, Faith.nextMilestone(0)?.count)
        assertEquals(3, Faith.nextMilestone(1)?.count)
        assertEquals(1000, Faith.nextMilestone(500)?.count)
        assertNull(Faith.nextMilestone(1000))
        assertNull(Faith.lastMilestone(0))
        assertEquals(1, Faith.lastMilestone(2)?.count)
        assertEquals(0.5f, Faith.progressToNext(2), 0.001f)
        assertEquals(1f, Faith.progressToNext(1000), 0.001f)
    }

    @Test
    fun dailyTextsAreStableWithinADay() {
        val d = LocalDate.of(2026, 12, 11)
        assertEquals(Faith.ayahOf(d), Faith.ayahOf(d))
        assertTrue(Faith.ayahOf(d) != Faith.ayahOf(d.plusDays(1)))
    }

    @Test
    fun bestStreakAndRecentCounts() {
        val keys = listOf("2026-12-01", "2026-12-02", "2026-12-03", "2026-12-05")
        val days = keys.associateWith { DayEntity(it, baqara = 1) }
        assertEquals(3, Stats.bestStreak(days))
        assertEquals(4, Stats.baqaraIn(days, LocalDate.of(2026, 12, 7), 7))
        assertEquals(1, Stats.baqaraIn(days, LocalDate.of(2026, 12, 7), 3))
    }

    @Test
    fun hijriDateIsFormatted() {
        assertTrue(Hijri.format(LocalDate.of(2026, 12, 11)).endsWith("هـ"))
    }
}
