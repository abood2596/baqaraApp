package app.wird

import app.wird.domain.DayPart
import app.wird.domain.DayTimes
import app.wird.domain.Istighfar
import org.junit.Assert.assertEquals
import org.junit.Test

class DayPartTest {
    // مواقيت شتوية تقريبية: الفجر 5:04، الشروق 6:30، الظهر 11:42، العصر 2:26، المغرب 4:45، العشاء 6:09
    private val t = DayTimes(fajr = 304, sunrise = 390, dhuhr = 702, asr = 866, maghrib = 1005, isha = 1089)

    @Test fun nineInTheMorningIsDuha() = assertEquals(DayPart.DUHA, DayPart.at(9 * 60 + 6, t))

    @Test fun partsFollowPrayerTimes() {
        assertEquals(DayPart.LATE_NIGHT, DayPart.at(200, t))
        assertEquals(DayPart.FAJR, DayPart.at(320, t))
        assertEquals(DayPart.SUNRISE, DayPart.at(395, t))
        assertEquals(DayPart.DHUHR, DayPart.at(720, t))
        assertEquals(DayPart.ASR, DayPart.at(900, t))
        assertEquals(DayPart.MAGHRIB, DayPart.at(1010, t))
        assertEquals(DayPart.ISHA, DayPart.at(1100, t))
        assertEquals(DayPart.NIGHT, DayPart.at(22 * 60, t))
    }

    /** اسم الوقت والاستغفار يتفقان: في الضحى تكون جلسة «فترة الضحى». */
    @Test fun matchesIstighfarSession() {
        assertEquals(1, Istighfar.slotAt(9 * 60 + 6, t))
        assertEquals(6, Istighfar.slotAt(22 * 60, t))
    }
}
