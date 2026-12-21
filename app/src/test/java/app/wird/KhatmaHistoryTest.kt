package app.wird

import app.wird.data.SessionEntity
import app.wird.domain.Stats
import org.junit.Assert.assertEquals
import org.junit.Test

class KhatmaHistoryTest {
    private fun s(day: String, from: Int, to: Int, at: String = "${day}T10:00") =
        SessionEntity(day = day, slot = 0, baqara = false, fromPage = from, toPage = to, at = at)

    @Test
    fun completedKhatmasFromSessions() {
        val sessions = listOf(
            s("2026-10-01", 1, 300),
            s("2026-10-05", 2, 49, at = "2026-10-05T06:00").copy(baqara = true, fromPage = 0, toPage = -1),
            s("2026-10-20", 301, 604),
            s("2026-11-01", 1, 200),
            s("2026-11-30", 201, 604),
            s("2026-12-10", 1, 40),
        )
        val runs = Stats.khatmas(sessions)
        assertEquals(2, runs.size)
        assertEquals("2026-10-01", runs[0].start)
        assertEquals("2026-10-20", runs[0].end)
        assertEquals(20, runs[0].days)
        assertEquals("2026-11-01", runs[1].start)
        assertEquals(30, runs[1].days)
    }

    @Test
    fun noFinishNoHistory() {
        assertEquals(0, Stats.khatmas(listOf(s("2026-12-01", 1, 100))).size)
        assertEquals(0, Stats.khatmas(emptyList()).size)
    }
}
