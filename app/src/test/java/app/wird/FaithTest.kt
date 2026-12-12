package app.wird

import app.wird.data.DayEntity
import app.wird.domain.Faith
import app.wird.domain.Fmt
import app.wird.domain.Hijri
import app.wird.domain.ReadWindow
import app.wird.domain.Stats
import app.wird.ui.theme.ThemeMode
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

    @Test
    fun streakGoalsAdvanceWithStreak() {
        assertEquals(3, Faith.nextStreakGoal(0)?.days)
        assertEquals(14, Faith.nextStreakGoal(7)?.days)
        assertNull(Faith.nextStreakGoal(365))
        assertNull(Faith.lastStreakGoal(2))
        assertEquals(7, Faith.lastStreakGoal(10)?.days)
        assertEquals(0f, Faith.streakProgress(0), 0.001f)
        assertEquals(0.5f, Faith.streakProgress(5), 0.001f)
        assertEquals(1f, Faith.streakProgress(400), 0.001f)
    }

    @Test
    fun milestoneCrossingIsDetectedOnlyAtTheThreshold() {
        assertEquals(1, Faith.milestoneCrossed(0, 1)?.count)
        assertNull(Faith.milestoneCrossed(1, 2))
        assertEquals(3, Faith.milestoneCrossed(2, 3)?.count)
        assertEquals(10, Faith.milestoneCrossed(9, 10)?.count)
        assertNull(Faith.milestoneCrossed(10, 10))
    }

    @Test
    fun nudgeFollowsTheStateOfTheDay() {
        // لم يقرأ بعد ولا سلسلة: دعوة للبدء
        assertTrue(Faith.nudge(0, 0, ReadWindow.FAJR).contains("ابدأ"))
        // سلسلة معرّضة للانقطاع في آخر اليوم تُذكَّر باسمها وعددها
        val risk = Faith.nudge(0, 5, ReadWindow.NIGHT)
        assertTrue(risk.contains("5 أيام"))
        assertTrue(risk.contains("ينتهي"))
        // بعد القراءة لا تذكير بالسلسلة
        assertTrue(Faith.nudge(1, 5, ReadWindow.NIGHT).contains("أتممتَ"))
        assertTrue(Faith.nudge(3, 5, ReadWindow.DHUHR).contains("أكثر من مرة"))
    }

    @Test
    fun dayCountReadsNaturallyInASentence() {
        assertEquals("يوم واحد", Fmt.dayCount(1))
        assertEquals("يومان", Fmt.dayCount(2))
        assertEquals("7 أيام", Fmt.dayCount(7))
        assertEquals("40 يومًا", Fmt.dayCount(40))
    }

    @Test
    fun themeModeResolvesAgainstTheDevice() {
        assertTrue(ThemeMode.SYSTEM.isDark(true))
        assertTrue(!ThemeMode.SYSTEM.isDark(false))
        assertTrue(!ThemeMode.LIGHT.isDark(true))
        assertTrue(ThemeMode.DARK.isDark(false))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.byKey(null))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.byKey("garbage"))
        assertEquals(ThemeMode.DARK, ThemeMode.byKey("dark"))
    }

    @Test
    fun dailyAyatAreDistinctAndWellFormed() {
        assertEquals(Faith.AYAT.size, Faith.AYAT.map { it.text }.toSet().size)
        assertTrue(Faith.AYAT.all { it.number in 1..286 && it.text.isNotBlank() && it.reflection.isNotBlank() })
        assertTrue(Faith.HADITH.all { it.text.isNotBlank() && it.source.isNotBlank() })
    }
}
