package app.wird

import app.wird.domain.Istighfar
import app.wird.ui.IsgPending
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IsgPendingTest {
    private val day = "2026-12-21"

    @Test
    fun overlayShowsLatestValuesOverDatabase() {
        val db = mapOf(day to mapOf(Istighfar.TOTAL to 100, "other" to 1), "2026-12-20" to mapOf(Istighfar.TOTAL to 5))
        val p = IsgPending().with(day, mapOf(Istighfar.TOTAL to 101, Istighfar.slotKey(0) to 1))
            .with(day, mapOf(Istighfar.TOTAL to 102, Istighfar.slotKey(0) to 2))
        val shown = p.over(db)
        assertEquals(102, shown[day]!![Istighfar.TOTAL])
        assertEquals(2, shown[day]!![Istighfar.slotKey(0)])
        assertEquals(1, shown[day]!!["other"])
        assertEquals(5, shown["2026-12-20"]!![Istighfar.TOTAL])
        assertFalse(p.written)
    }

    @Test
    fun newDayDropsOldValues() {
        val p = IsgPending().with("2026-12-20", mapOf(Istighfar.TOTAL to 9)).with(day, mapOf(Istighfar.TOTAL to 1))
        assertEquals(mapOf(Istighfar.TOTAL to 1), p.values)
        assertEquals(day, p.day)
    }

    @Test
    fun zeroRemovesAndEmptyIsNoop() {
        val db = mapOf(day to mapOf(Istighfar.TOTAL to 1))
        assertTrue(IsgPending().with(day, mapOf(Istighfar.TOTAL to 0)).over(db)[day]!!.isEmpty())
        assertEquals(db, IsgPending().over(db))
    }

    @Test
    fun thousandTapsStayFast() {
        // ألف لمسة في الذاكرة مع إعادة البناء فوق قاعدة فيها سنة كاملة: أقل بكثير من 50 مللي ثانية للمسة
        val db = (0 until 365).associate { "d$it" to mapOf(Istighfar.TOTAL to it) } + (day to emptyMap())
        var p = IsgPending()
        val t0 = System.nanoTime()
        for (i in 1..1000) {
            p = p.with(day, mapOf(Istighfar.TOTAL to i))
            p.over(db)
        }
        val perTapMs = (System.nanoTime() - t0) / 1_000_000.0 / 1000
        assertTrue("per tap $perTapMs ms", perTapMs < 5.0)
    }
}
