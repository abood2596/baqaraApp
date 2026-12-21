package app.wird

import androidx.room.Room
import app.wird.data.Backup
import app.wird.data.DhikrEntity
import app.wird.data.SettingsEntity
import app.wird.data.Snapshots
import app.wird.data.WirdDatabase
import app.wird.data.WirdRepository
import app.wird.domain.IsgData
import app.wird.domain.IsgSettings
import app.wird.domain.Istighfar
import app.wird.domain.SpeedTest
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate

/** مواصفات قبول نظام الاستغفار. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class IstighfarTest {
    private fun repo(): Pair<WirdRepository, WirdDatabase> {
        val ctx = RuntimeEnvironment.getApplication()
        val db = Room.inMemoryDatabaseBuilder(ctx, WirdDatabase::class.java).allowMainThreadQueries().build()
        return WirdRepository(db, Snapshots(ctx.filesDir), ctx) to db
    }

    private suspend fun rows(db: WirdDatabase, day: String): Map<String, Int> =
        db.dao().dhikrAll().filter { it.day == day }.associate { it.item to it.count }

    @Test
    fun hundredTapsGiveExactlyHundred() = runBlocking<Unit> {
        val (r, db) = repo()
        repeat(100) { r.istighfar("2026-12-21", 0, 1, 5_000) }
        val row = rows(db, "2026-12-21")
        assertEquals(100, row[Istighfar.TOTAL])
        assertEquals(100, row[Istighfar.slotKey(0)])
        assertEquals(5_000, row[Istighfar.GOAL])
        db.close()
    }

    @Test
    fun undoRemovesOneAndNeverGoesBelowZero() = runBlocking<Unit> {
        val (r, db) = repo()
        repeat(3) { r.istighfar("2026-12-21", 2, 1, 5_000) }
        assertEquals(2, r.istighfar("2026-12-21", 2, -1, 5_000))
        repeat(5) { r.istighfar("2026-12-21", 2, -1, 5_000) }
        val row = rows(db, "2026-12-21")
        assertNull(row[Istighfar.TOTAL])
        assertNull(row[Istighfar.slotKey(2)])
        db.close()
    }

    @Test
    fun passingTheGoalKeepsCounting() = runBlocking<Unit> {
        val (r, db) = repo()
        repeat(15) { r.istighfar("2026-12-21", null, 1, 10) }
        val d = Istighfar.day("2026-12-21", rows(db, "2026-12-21"), 10)
        assertEquals(15, d.count)
        assertTrue(d.met)
        assertEquals(5, d.extra)
        db.close()
    }

    @Test
    fun newDayStartsNewRecordAndTotalIsKept() = runBlocking<Unit> {
        val (r, db) = repo()
        repeat(50) { r.istighfar("2026-12-20", null, 1, 5_000) }
        repeat(30) { r.istighfar("2026-12-21", 1, 1, 5_000) }
        val map = db.dao().dhikrAll().groupBy { it.day }.mapValues { (_, l) -> l.associate { it.item to it.count } }
        assertEquals(80L, Istighfar.total(map))
        assertEquals(80L, r.dhikrSum(Istighfar.TOTAL))
        assertEquals(listOf(50, 30), Istighfar.days(map, 5_000, emptyMap()).map { it.count })
        db.close()
    }

    @Test
    fun changingTheGoalKeepsPastDays() = runBlocking<Unit> {
        val (r, db) = repo()
        r.istighfar("2026-12-20", null, 1, 5_000)
        r.istighfar("2026-12-21", null, 1, 3_000)
        val map = db.dao().dhikrAll().groupBy { it.day }.mapValues { (_, l) -> l.associate { it.item to it.count } }
        val days = Istighfar.days(map, 3_000, emptyMap())
        assertEquals(listOf(5_000, 3_000), days.map { it.goal })
        assertEquals(listOf(1, 1), days.map { it.count })
        db.close()
    }

    @Test
    fun speedIsComputedFromCountAndTime() {
        val a = SpeedTest("2026-12-20T15:00:00", 60, 63_260)
        val b = SpeedTest("2026-12-20T15:05:00", 62, 60_700)
        assertEquals(56.9, a.perMinute, 0.05)
        assertEquals(61.29, b.perMinute, 0.01)
        val rate = Istighfar.rate(listOf(a, b))!!
        assertEquals(122 * 60_000.0 / 123_960, rate, 0.001)
        assertEquals(85, Istighfar.minutesFor(5_000, rate))
        assertNull(Istighfar.rate(emptyList()))
    }

    @Test
    fun backupBringsBackDaysSessionsNotesAndTests() {
        val isg = IsgData(
            settings = IsgSettings(goal = 4_000, start = "2026-12-01"),
            notes = mapOf("2026-12-20" to "اليوم كان هادئًا"),
            tests = listOf(SpeedTest("2026-12-20T15:00:00", 60, 63_260)),
        )
        val dhikr = listOf(
            DhikrEntity("2026-12-20", Istighfar.TOTAL, 4_200),
            DhikrEntity("2026-12-20", Istighfar.slotKey(0), 1_000),
            DhikrEntity("2026-12-20", Istighfar.SECONDS, 4_300),
        )
        val back = Backup.parse(Backup.export(SettingsEntity(), emptyList(), emptyList(), dhikr, isg), SettingsEntity())
        assertEquals(isg.settings.goal, back.isg!!.settings.goal)
        assertEquals("2026-12-01", back.isg!!.settings.start)
        assertEquals(isg.notes, back.isg!!.notes)
        assertEquals(1, back.isg!!.tests.size)
        assertEquals(dhikr.toSet(), back.dhikr!!.toSet())
        // نسخة قديمة بلا نظام الاستغفار تترك الحالي كما هو
        assertNull(Backup.parse("""{"v":1,"last":3}""", SettingsEntity()).isg)
    }

    @Test
    fun milestonesAreDatedWhenReached() {
        val map = mapOf(
            "2026-12-01" to mapOf(Istighfar.TOTAL to 600),
            "2026-12-02" to mapOf(Istighfar.TOTAL to 600),
            "2026-12-03" to mapOf(Istighfar.TOTAL to 9_000),
        )
        val reached = Istighfar.reached(Istighfar.days(map, 5_000, emptyMap()))
        assertEquals("2026-12-02", reached[1_000])
        assertEquals("2026-12-03", reached[10_000])
        assertNull(reached[50_000])
        assertNotNull(Istighfar.nextMilestone(10_200))
        assertEquals(50_000, Istighfar.nextMilestone(10_200)!!.count)
    }

    @Test
    fun planScalesToTheGoal() {
        assertEquals(5_000, Istighfar.DEFAULT_PLAN.sum())
        val p = Istighfar.scalePlan(Istighfar.DEFAULT_PLAN, 3_000)
        assertEquals(3_000, p.sum())
        assertEquals(7, p.size)
        assertTrue(p.all { it >= 0 })
    }

    @Test
    fun reportsAndStreaksNeverPunishAMissedDay() {
        val map = mapOf(
            "2026-12-15" to mapOf(Istighfar.TOTAL to 5_000),
            "2026-12-16" to mapOf(Istighfar.TOTAL to 5_100),
            "2026-12-18" to mapOf(Istighfar.TOTAL to 5_000),
            "2026-12-19" to mapOf(Istighfar.TOTAL to 5_000),
            "2026-12-20" to mapOf(Istighfar.TOTAL to 5_000),
            "2026-12-21" to mapOf(Istighfar.TOTAL to 200),
        )
        val all = Istighfar.days(map, 5_000, emptyMap())
        val met = all.filter { it.met }.map { it.key }.toSet()
        val today = LocalDate.of(2026, 12, 21)
        assertEquals(3, Istighfar.streak(met, today))
        assertEquals(3, Istighfar.longest(met))
        val week = Istighfar.report(all, today.minusDays(6), today)
        assertEquals(7, week.days)
        assertEquals(5, week.metDays)
        assertEquals(25_300, week.total)
        assertEquals(1, Istighfar.projectDay(LocalDate.of(2026, 12, 21), today))
        assertEquals(101, Istighfar.projectDay(LocalDate.of(2026, 9, 12), today))
        assertEquals(2, Istighfar.phase(101))
    }
}
