package app.wird

import app.wird.data.SettingsEntity
import app.wird.data.timesFor
import app.wird.domain.DayTimes
import app.wird.domain.IsgSettings
import app.wird.domain.Istighfar
import app.wird.notify.IsgReminders
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class IsgTimingTest {
    private val t = DayTimes(fajr = 300, sunrise = 380, dhuhr = 690, asr = 870, maghrib = 1010, isha = 1090)

    @Test
    fun sessionFollowsTheClock() {
        assertEquals(0, Istighfar.slotAt(310, t)) // بعد الفجر
        assertEquals(1, Istighfar.slotAt(400, t)) // الضحى
        assertEquals(2, Istighfar.slotAt(700, t)) // بعد الظهر
        assertEquals(3, Istighfar.slotAt(900, t)) // بعد العصر
        assertEquals(4, Istighfar.slotAt(1020, t)) // بعد المغرب
        assertEquals(5, Istighfar.slotAt(1100, t)) // بعد العشاء
        assertEquals(6, Istighfar.slotAt(23 * 60, t)) // قبل النوم
        assertEquals(6, Istighfar.slotAt(60, t)) // بعد منتصف الليل
        val starts = Istighfar.slotStarts(t)
        assertTrue(starts.zipWithNext().all { (a, b) -> a < b })
    }

    @Test
    fun nextReminderSkipsEmptySessionsAndRollsOver() {
        val s = SettingsEntity()
        val now = LocalDateTime.of(2026, 12, 21, 23, 59)
        val isg = IsgSettings(plan = listOf(1000, 0, 0, 0, 0, 0, 0), remind = true)
        val next = IsgReminders.next(s, isg, now)
        assertNotNull(next)
        val (at, slot) = next!!
        assertEquals(0, slot)
        assertEquals(22, at.dayOfMonth)
        val fajr = s.timesFor(at.toLocalDate()).fajr
        assertEquals(fajr + IsgReminders.DELAY_MIN, at.hour * 60 + at.minute)
        // بلا أي جلسة لها هدف: لا تذكير
        assertEquals(null, IsgReminders.next(s, IsgSettings(plan = List(7) { 0 }), now))
    }
}
