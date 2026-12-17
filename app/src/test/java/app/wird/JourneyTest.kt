package app.wird

import app.wird.data.DayEntity
import app.wird.domain.Journey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class JourneyTest {
    @Test
    fun stationsUnlockByPage() {
        val p = Journey.reachedPage(emptyMap(), 2)
        assertEquals(1, Journey.STATIONS.count { Journey.reached(it, p) })
        val read = mapOf("2026-12-16" to DayEntity(key = "2026-12-16", baqara = 1))
        assertEquals(49, Journey.reachedPage(read, 0))
    }

    @Test
    fun pendingSkipsContemplated() {
        val dhikr = mapOf("2026-12-15" to mapOf("j_1" to 1))
        assertEquals(2, Journey.pending(49, dhikr)?.n)
        assertNull(Journey.pending(1, dhikr))
        assertEquals(1, Journey.contemplatedCount(dhikr))
    }

    @Test
    fun everyDayHasAnAxis() {
        val start = LocalDate.of(2026, 12, 12)
        (0L until 14L).forEach { Journey.axis(start.plusDays(it)).title.isNotBlank().let(::assert) }
        assertEquals("الإيمان بالغيب", Journey.axis(start).title)
    }
}
