package app.wird

import app.wird.data.Backup
import app.wird.data.BackupException
import app.wird.data.DayEntity
import app.wird.data.DhikrEntity
import app.wird.data.SessionEntity
import app.wird.data.SettingsEntity
import app.wird.data.SnapshotKind
import app.wird.data.Snapshots
import app.wird.domain.DayClock
import app.wird.domain.Fmt
import app.wird.domain.Habit
import app.wird.domain.Mushaf
import app.wird.domain.Prayer
import app.wird.domain.PrayerCalc
import app.wird.domain.ReadWindow
import app.wird.domain.Stats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class LogicTest {
    @Test
    fun juzAndHizbMatchMadinahMushaf() {
        assertEquals(1, Mushaf.juzOf(1))
        assertEquals(1, Mushaf.juzOf(21))
        assertEquals(2, Mushaf.juzOf(22))
        assertEquals(30, Mushaf.juzOf(582))
        assertEquals(30, Mushaf.juzOf(604))
        assertEquals(21, Mushaf.juzEnd(1))
        assertEquals(41, Mushaf.juzEnd(2))
        assertEquals(604, Mushaf.juzEnd(30))
        assertEquals(1, Mushaf.hizbOf(1))
        assertEquals(60, Mushaf.hizbOf(604))
        // آخر صفحة 21 تعني أن الجزء الجاري هو الثاني، وبقي منه 20 صفحة
        assertEquals(2, Mushaf.currentJuz(21))
        assertEquals(20, Mushaf.pagesToJuzEnd(21))
        assertEquals(21, Mushaf.pagesToJuzEnd(0))
    }

    @Test
    fun dayStartsAtFajr() {
        val fajr = 4 * 60 + 30
        val night = LocalDateTime.of(2026, 3, 6, 2, 15)
        assertEquals(LocalDate.of(2026, 3, 5), DayClock.appDay(night, fajr))
        val morning = LocalDateTime.of(2026, 3, 6, 4, 30)
        assertEquals(LocalDate.of(2026, 3, 6), DayClock.appDay(morning, fajr))
    }

    @Test
    fun windowsFollowPrayerTimes() {
        val t = SettingsEntity().manualTimes()
        assertEquals(ReadWindow.NIGHT, DayClock.windowAt(60, t))
        assertEquals(ReadWindow.FAJR, DayClock.windowAt(t.fajr, t))
        assertEquals(ReadWindow.DHUHR, DayClock.windowAt(t.dhuhr + 1, t))
        assertEquals(ReadWindow.MAGHRIB, DayClock.windowAt(t.maghrib, t))
        assertEquals(ReadWindow.NIGHT, DayClock.windowAt(t.isha, t))
    }

    @Test
    fun ledgerAddsUpPages() {
        val day = DayEntity("2026-03-06", baqara = 2, kahf = true, mulk = true)
        val sessions = listOf(
            SessionEntity(day = day.key, slot = 0, baqara = true, fromPage = 1, toPage = 10, at = "05:00"),
            SessionEntity(day = day.key, slot = 4, baqara = true, fromPage = 11, toPage = 10, at = "22:00"),
        )
        val l = Stats.ledger(day, sessions)
        assertEquals(96, l.baqaraPages)
        assertEquals(10, l.khatmaPages)
        assertEquals(96 + 10 + 12 + 3, l.total)
    }

    @Test
    fun streakToleratesUnreadToday() {
        val today = LocalDate.of(2026, 3, 6)
        val days = listOf(
            DayEntity("2026-03-03", baqara = 1),
            DayEntity("2026-03-04", baqara = 1),
            DayEntity("2026-03-05", baqara = 2),
        ).associateBy { it.key }
        assertEquals(3, Stats.streak(days, today))
        assertEquals(0, Stats.streak(days, today.plusDays(2)))
    }

    @Test
    fun rateAndDaysToFinish() {
        val today = LocalDate.of(2026, 3, 6)
        assertTrue(Stats.rate(emptyList(), today).estimate)
        val s = listOf(SessionEntity(day = "2026-03-02", slot = 0, baqara = false, fromPage = 1, toPage = 100, at = ""))
        val r = Stats.rate(s, today)
        assertEquals(20, r.perDay)
        assertFalse(r.estimate)
        assertEquals(26, Stats.daysToFinish(100, r))
    }

    @Test
    fun importsWebBackup() {
        val web = """
            {"v":1,"last":57,"start":"2026-03-01",
             "times":{"fajr":"04:40","dhuhr":"11:40","asr":"15:05","maghrib":"17:40","isha":"19:00"},
             "days":{"2026-03-05":{"b":1,"h":{"fajr":true,"phone":true,"mulk":true},
               "log":[{"w":0,"b":true,"from":50,"to":57,"at":"05:10"}]}}}
        """.trimIndent()
        val r = Backup.parse(web, SettingsEntity())
        assertEquals(57, r.settings.lastPage)
        assertEquals(4 * 60 + 40, r.settings.fajr)
        assertEquals(1, r.days.size)
        assertTrue(r.days[0].has(Habit.FAJR) && r.days[0].has(Habit.MULK))
        assertEquals(8, r.sessions.single().pages)
    }

    @Test
    fun backupRoundTrip() {
        val s = SettingsEntity(lastPage = 120, startDay = "2026-03-01", autoTimes = false, mulkOn = true, mulkAt = 21 * 60 + 45)
        val days = listOf(DayEntity("2026-03-05", baqara = 3, qiyam = true))
        val sessions = listOf(SessionEntity(day = "2026-03-05", slot = 4, baqara = true, fromPage = 100, toPage = 120, at = "23:10"))
        val back = Backup.parse(Backup.export(s, days, sessions), SettingsEntity())
        assertEquals(s, back.settings)
        assertEquals(days, back.days)
        assertEquals(sessions, back.sessions)
    }

    @Test
    fun backupKeepsDhikr() {
        val dhikr = listOf(DhikrEntity("2026-03-05", "istighfar", 100), DhikrEntity("2026-03-05", "j_1", 1))
        val back = Backup.parse(Backup.export(SettingsEntity(), emptyList(), emptyList(), dhikr), SettingsEntity())
        assertEquals(dhikr.toSet(), back.dhikr!!.toSet())
    }

    @Test
    fun oldBackupLeavesDhikrAlone() {
        assertNull(Backup.parse("""{"v":1,"last":3}""", SettingsEntity()).dhikr)
    }

    @Test(expected = BackupException::class)
    fun rejectsGarbage() {
        Backup.parse("{\"hello\":1}", SettingsEntity())
    }

    @Test
    fun prayerTimesAreOrdered() {
        val t = PrayerCalc.forDate(LocalDate.of(2026, 6, 21), ZoneId.of("Asia/Gaza"))
        assertTrue(t.fajr < t.sunrise && t.sunrise < t.dhuhr && t.dhuhr < t.asr && t.asr < t.maghrib && t.maghrib < t.isha)
        // الظهر في الموقع المضبوط قرابة 12:45 صيفًا (أو 11:45 دون توقيت صيفي)
        assertTrue(t.dhuhr in (11 * 60 + 30)..(13 * 60))
    }

    @Test
    fun twelveHourClock() {
        assertEquals("12:00 ص", Fmt.clock(0))
        assertEquals("12:05 ص", Fmt.clock(5))
        assertEquals("4:58 ص", Fmt.clock(4 * 60 + 58))
        assertEquals("11:59 ص", Fmt.clock(11 * 60 + 59))
        assertEquals("12:00 م", Fmt.clock(12 * 60))
        assertEquals("1:37 م", Fmt.clock(13 * 60 + 37))
        assertEquals("6:05 م", Fmt.clock(18 * 60 + 5))
        assertEquals("11:59 م", Fmt.clock(23 * 60 + 59))
        assertEquals("مساءً", Fmt.meridiemLong(16 * 60 + 40))
        // الأوقات المخزّنة بصيغة 24 ساعة تُعرض بنظام 12 ساعة، وغير الصالح يبقى كما هو
        assertEquals("11:10 م", Fmt.clockOf("23:10"))
        assertEquals("", Fmt.clockOf(""))
        // التخزين والنسخ الاحتياطي يبقيان بصيغة 24 ساعة
        assertEquals("18:05", Fmt.time(18 * 60 + 5))
        for (m in 0 until 1440) assertEquals(m, Fmt.parseTime(Fmt.time(m)))
    }

    @Test
    fun countdownWording() {
        assertEquals("بعد 5 دقائق", Fmt.inMinutes(5))
        assertEquals("بعد ساعة", Fmt.inMinutes(60))
        assertEquals("بعد ساعتين و10 دقائق", Fmt.inMinutes(130))
        assertEquals("بعد 11 ساعة ودقيقة", Fmt.inMinutes(661))
    }

    @Test
    fun nextPrayerWrapsToTomorrowsFajr() {
        val t = SettingsEntity().manualTimes()
        val tomorrow = t.copy(fajr = t.fajr + 1)
        assertEquals(Prayer.ASR to 10, DayClock.nextPrayer(t.asr - 10, t, tomorrow))
        // بعد العشاء: الفجر من مواقيت الغد
        assertEquals(Prayer.FAJR to (1440 - t.isha + tomorrow.fajr), DayClock.nextPrayer(t.isha, t, tomorrow))
        // بعد منتصف الليل وقبل الفجر: فجر اليوم نفسه
        assertEquals(Prayer.FAJR to t.fajr - 60, DayClock.nextPrayer(60, t, tomorrow))
    }

    @Test
    fun snapshotsAreWrittenPrunedAndRead() {
        val root = java.nio.file.Files.createTempDirectory("wird").toFile()
        val snaps = Snapshots(root)
        val start = LocalDateTime.of(2026, 12, 1, 6, 0)
        for (i in 0 until 9) snaps.write(SnapshotKind.DAILY, "{\"v\":1,\"i\":$i}", start.plusDays(i.toLong()))
        val daily = snaps.list().filter { it.kind == SnapshotKind.DAILY }
        assertEquals(7, daily.size)
        assertEquals(start.plusDays(8), daily.first().at)
        assertTrue(snaps.read(daily.first().name).contains("\"i\":8"))
        assertTrue(snaps.hasDaily(start.plusDays(8).withHour(20)))
        assertFalse(snaps.hasDaily(start.plusDays(9)))
        // أسماء المسارات مرفوضة
        assertTrue(runCatching { snaps.read("../wird.db") }.isFailure)
        root.deleteRecursively()
    }

    @Test
    fun formatsWithWesternDigits() {
        assertEquals("04:05", Fmt.time(245))
        assertEquals("2026-03-06", Fmt.key(LocalDate.of(2026, 3, 6)))
        assertEquals("الجمعة 6 مارس", Fmt.date(LocalDate.of(2026, 3, 6)))
        assertEquals("صفحتان", Fmt.pages(2))
        assertEquals("7 صفحات", Fmt.pages(7))
    }
}
