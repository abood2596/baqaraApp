package app.wird

import app.wird.data.ActEntity
import app.wird.data.DayEntity
import app.wird.domain.Ahd
import app.wird.domain.Dhikr
import app.wird.domain.Fmt
import app.wird.domain.Istighfar
import app.wird.domain.Marks
import app.wird.domain.SpeedTest
import app.wird.ui.WirdState
import java.time.LocalDate
import java.time.ZoneId

/**
 * أسبوعان بدفتر كامل: البقرة على دفعتين مقيستين، وجلسات استغفار بنبضها، وأخرى بلا لمس،
 * وأيام قديمة قبل الدفتر، ويوم حد أدنى، ويوم عهد كامل.
 */
internal fun bookSample(st: WirdState, heavy: Boolean): WirdState {
    val zone = ZoneId.systemDefault()
    fun at(d: LocalDate, m: Int) = d.atStartOfDay(zone).toInstant().toEpochMilli() + m * 60_000L
    val acts = mutableListOf<ActEntity>()
    fun read(d: LocalDate, m: Int, run: Long, pages: IntRange, sec: Int, closed: Boolean, trust: String = "measured") {
        val marks = pages.associateWith { sec + (it * 7) % 13 - 6 }
        acts += ActEntity(
            day = Fmt.key(d), kind = "baqara", startAt = at(d, m), endAt = at(d, m) + marks.values.sum() * 1000L, activeSec = marks.values.sum(),
            amount = pages.count(), fromPage = pages.first, toPage = pages.last, trust = trust, runId = run, closed = closed,
            at = if (closed) "05:20" else "", marks = if (trust == "measured") Marks.pages(marks) else "",
        )
    }
    fun beads(d: LocalDate, m: Int, n: Int, slot: Int, trust: String = "measured") {
        val h = List(n / 100) { i -> 101 + (i * 5) % 4 + if (i >= 7) 13 + i else 0 }
        acts += ActEntity(
            day = Fmt.key(d), kind = "isg", startAt = at(d, m), endAt = at(d, m) + n * 1050L, activeSec = if (trust == "paced") n * 60 / 58 else h.sum(),
            amount = n, trust = trust, slot = slot, marks = if (trust == "measured") Marks.list(h) else "",
        )
    }
    val dhikr = st.dhikr.toMutableMap()
    for (i in 13 downTo 1) {
        val d = st.today.minusDays(i.toLong())
        val duha = if (i in 1..5) 0 else 500
        val slots = listOf(1000, duha, 1000, 500, 1000, 500, 500)
        dhikr[Fmt.key(d)] = mapOf(Istighfar.TOTAL to slots.sum(), Istighfar.SECONDS to slots.sum() * 60 / 58, Istighfar.PACED to 500) +
            slots.mapIndexed { k, n -> Istighfar.slotKey(k) to n } + if (i == 4) mapOf(Ahd.MIN_FLAG to 1) else emptyMap()
        if (i > 10) continue // قبل الدفتر
        read(d, 330, at(d, 330), 2..25, 58 + i % 4 * 2, false)
        read(d, 960, at(d, 330), 26..49, 62 + i % 3 * 2, true, if (i == 3) "clocked" else "measured")
        beads(d, 312, 1000, 0)
        beads(d, 735, 1000, 2)
        beads(d, 1020, 1000, 4)
        beads(d, 1320, 500, 6, "paced")
    }
    val t = st.today
    read(t, 330, at(t, 330), 2..36, 61, false)
    beads(t, 312, 1000, 0)
    beads(t, 560, 300, 1, "paced")
    beads(t, 740, 900, 2)
    dhikr[Fmt.key(t)] = mapOf(
        Istighfar.TOTAL to 2_500, Istighfar.slotKey(0) to 1_000, Istighfar.slotKey(1) to 500, Istighfar.slotKey(2) to 1_000,
        Istighfar.SECONDS to 2_600, Istighfar.PACED to 300,
    ) + if (heavy) mapOf(Ahd.MIN_FLAG to 1) else emptyMap()
    val full = Fmt.key(t.minusDays(2))
    dhikr[full] = dhikr.getValue(full) + Ahd.ALL.filter { it.id != "istighfar" }.associate { it.id to 1 } + (Dhikr.SAYYID.id to 1)
    val days = st.days.mapValues { (k, v) ->
        when (k) {
            Fmt.key(t) -> v.copy(baqara = 0)
            full -> DayEntity(k, baqara = 1, fajr = true, duha = true, isha = true, qiyam = true, mulk = true, kahf = true)
            else -> v.copy(baqara = 1)
        }
    }
    return st.copy(
        acts = acts, dhikr = dhikr, days = days,
        sessions = st.sessions.map { if (it.day == Fmt.key(t)) it.copy(baqara = false) else it.copy(baqara = true) },
        isg = st.isg.copy(tests = listOf(SpeedTest("2026-12-10T15:00:00", 100, 111_000)), pace = st.isg.pace.copy(measure = null, tuned = null)),
    )
}
