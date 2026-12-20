package app.wird

import app.wird.data.DayEntity
import app.wird.domain.Ahd
import app.wird.domain.AhdLink
import app.wird.domain.AhdPeriod
import app.wird.domain.AhdStatus
import app.wird.domain.DayTimes
import app.wird.domain.Dhikr
import app.wird.domain.Fmt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AhdTest {
    private val today = LocalDate.of(2026, 12, 16)

    private fun fullDay(key: String): Pair<DayEntity, Map<String, Int>> {
        val day = DayEntity(key, baqara = 1, fajr = true, duha = true, mulk = true)
        val own = Ahd.ALL.filter { it.link == AhdLink.Own }.associate { it.id to 1 }
        return day to own + mapOf(Dhikr.ISTIGHFAR to 100, Dhikr.SAYYID.id to 1)
    }

    @Test
    fun fullDayCounts() {
        val (d, m) = fullDay(Fmt.key(today))
        assertEquals(AhdStatus.FULL, Ahd.status(d, m))
        assertEquals(AhdStatus.NONE, Ahd.status(null, emptyMap()))
    }

    @Test
    fun minimumKeepsTheStreak() {
        val k = Fmt.key(today)
        val min = mapOf(Ahd.MIN_FLAG to 1, "m_prayers" to 1, "m_quran" to 1, Dhikr.ISTIGHFAR to 3, "m_dua" to 1)
        assertEquals(AhdStatus.MIN, Ahd.status(DayEntity(k), min))
        // بلا تفعيل الوضع لا يُحسب يوم حد أدنى
        assertEquals(AhdStatus.STARTED, Ahd.status(DayEntity(k), min - Ahd.MIN_FLAG))

        val y = Fmt.key(today.minusDays(1))
        val (yd, ym) = fullDay(y)
        val days = mapOf(k to DayEntity(k), y to yd)
        val dhikr = mapOf(k to min, y to ym)
        assertEquals(2, Ahd.streak(days, dhikr, today))
        // اليوم الجاري غير المكتمل لا يقطع السلسلة
        assertEquals(1, Ahd.streak(days, dhikr - k, today))
    }

    @Test
    fun noHabitShownTwice() {
        // عبادات «وِرد اليوم» لا تتكرر داخل «عهد اليوم»
        assertTrue(Ahd.ALL.none { it.link is AhdLink.OfHabit })
    }

    @Test
    fun periodsFollowPrayerTimes() {
        val t = DayTimes(fajr = 300, sunrise = 380, dhuhr = 690, asr = 870, maghrib = 1010, isha = 1090)
        assertEquals(AhdPeriod.DAWN, AhdPeriod.at(320, t))
        assertEquals(AhdPeriod.DAY, AhdPeriod.at(700, t))
        assertEquals(AhdPeriod.EVENING, AhdPeriod.at(1000, t))
        assertEquals(AhdPeriod.NIGHT, AhdPeriod.at(1200, t))
        assertEquals(AhdPeriod.NIGHT, AhdPeriod.at(100, t))
        assertTrue(Ahd.ALL.map { it.id }.distinct().size == Ahd.ALL.size)
    }
}
