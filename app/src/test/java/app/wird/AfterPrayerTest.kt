package app.wird

import app.wird.domain.AfterPrayer
import org.junit.Assert.assertEquals
import org.junit.Test

/** تسبيح بعد الصلاة: كلتا الصيغتين مئة، والانتقال عند تمام كل ذكر. */
class AfterPrayerTest {
    @Test
    fun bothFormsMakeAHundred() {
        assertEquals(100, AfterPrayer.total(false))
        assertEquals(100, AfterPrayer.total(true))
        assertEquals(listOf(33, 33, 34), AfterPrayer.steps(false).map { it.target })
        assertEquals(listOf(33, 33, 33, 1), AfterPrayer.steps(true).map { it.target })
    }

    @Test
    fun movesToTheNextPhraseAtItsCount() {
        assertEquals(0 to 0, AfterPrayer.at(0, false))
        assertEquals(0 to 32, AfterPrayer.at(32, false))
        assertEquals(1 to 0, AfterPrayer.at(33, false))
        assertEquals(2 to 0, AfterPrayer.at(66, false))
        assertEquals(2 to 34, AfterPrayer.at(100, false))
        assertEquals(3 to 0, AfterPrayer.at(99, true))
        assertEquals(3 to 1, AfterPrayer.at(100, true))
    }
}
