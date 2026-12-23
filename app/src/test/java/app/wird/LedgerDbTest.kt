package app.wird

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import app.wird.data.ActEntity
import app.wird.data.Backup
import app.wird.data.SettingsEntity
import app.wird.data.Snapshots
import app.wird.data.WirdDatabase
import app.wird.data.WirdRepository
import app.wird.domain.ActKind
import app.wird.domain.Istighfar
import app.wird.domain.Marks
import app.wird.domain.Readings
import app.wird.domain.Trust
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** الدفتر في القاعدة: الترقية لا تمسّ القديم، والإتمام والتراجع والنسخ تبقي المجاميع والأوقات متفقة. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LedgerDbTest {
    private val ctx: Context get() = RuntimeEnvironment.getApplication()
    private val day = "2026-12-22"

    /** مستودع على قاعدة في الذاكرة، فلا يرث اختبارٌ ما كتبه غيره. */
    private fun freshRepo() = WirdRepository(
        Room.inMemoryDatabaseBuilder(ctx, WirdDatabase::class.java).build(), Snapshots(ctx.cacheDir), ctx,
    )

    private fun act(start: Long, pages: IntRange, run: Long, stops: String = "") = ActEntity(
        day = day, kind = ActKind.BAQARA.key, startAt = start, endAt = start + 1_000, activeSec = pages.count() * 60,
        amount = pages.count(), fromPage = pages.first, toPage = pages.last, trust = Trust.MEASURED.key, runId = run,
        marks = Marks.pages(pages.associateWith { 60 }), stops = stops,
    )

    @Test
    fun upgradeKeepsEverythingAndMatchesTheNewSchema() = runBlocking<Unit> {
        val name = "upgrade.db"
        val old = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(ctx).name(name).callback(object : SupportSQLiteOpenHelper.Callback(2) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL("CREATE TABLE IF NOT EXISTS `day` (`key` TEXT NOT NULL, `baqara` INTEGER NOT NULL, `fajr` INTEGER NOT NULL, `duha` INTEGER NOT NULL, `isha` INTEGER NOT NULL, `qiyam` INTEGER NOT NULL, `mulk` INTEGER NOT NULL, `kahf` INTEGER NOT NULL, PRIMARY KEY(`key`))")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `session` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `day` TEXT NOT NULL, `slot` INTEGER NOT NULL, `baqara` INTEGER NOT NULL, `fromPage` INTEGER NOT NULL, `toPage` INTEGER NOT NULL, `at` TEXT NOT NULL)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_session_day` ON `session` (`day`)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `settings` (`id` INTEGER NOT NULL, `lastPage` INTEGER NOT NULL, `startDay` TEXT, `autoTimes` INTEGER NOT NULL, `fajr` INTEGER NOT NULL, `dhuhr` INTEGER NOT NULL, `asr` INTEGER NOT NULL, `maghrib` INTEGER NOT NULL, `isha` INTEGER NOT NULL, `duhaOn` INTEGER NOT NULL, `duhaAt` INTEGER NOT NULL, `mulkOn` INTEGER NOT NULL, `mulkAt` INTEGER NOT NULL, `kahfOn` INTEGER NOT NULL, `kahfAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `dhikr` (`day` TEXT NOT NULL, `item` TEXT NOT NULL, `count` INTEGER NOT NULL, PRIMARY KEY(`day`, `item`))")
                    db.execSQL("INSERT INTO day VALUES ('2026-12-20', 2, 1, 0, 1, 0, 1, 0)")
                    db.execSQL("INSERT INTO session (day, slot, baqara, fromPage, toPage, at) VALUES ('2026-12-20', 0, 1, 10, 14, '05:20')")
                    db.execSQL("INSERT INTO dhikr VALUES ('2026-12-20', 'istighfar', 5000)")
                }
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            }).build(),
        )
        old.writableDatabase
        old.close()
        // Room يقارن الجداول بعد الترقية، ويرفض الفتح إن اختلف شيء
        val db = Room.databaseBuilder(ctx, WirdDatabase::class.java, name)
            .addMigrations(WirdDatabase.MIGRATION_1_2, WirdDatabase.MIGRATION_2_3).build()
        assertEquals(2, db.dao().days().single().baqara)
        assertEquals(14, db.dao().sessions().single().toPage)
        assertEquals(5000, db.dao().dhikrAll().single().count)
        assertTrue(db.dao().acts().isEmpty())
        db.dao().saveAct(act(5, 2..10, 5))
        assertEquals(9, db.dao().acts().single().amount)
        db.close()
    }

    @Test
    fun finishingClosesTheReadingAndUndoReopensNothingElse() = runBlocking<Unit> {
        val repo = freshRepo()
        repo.saveAct(act(100, 2..21, 100))
        repo.saveAct(act(100, 2..25, 100)) // الدفعة نفسها كُتبت ثانية
        repo.saveAct(act(900, 26..49, 100, stops = "30:420"))
        assertEquals(2, repo.acts().size)
        val s = repo.saveSession(day, 1, true, 0, "15:00")!!
        repo.closeReading(100, keepStops = true, session = s)
        val r = Readings.full(repo.acts()).single()
        assertEquals(48 * 60 + 420, r.seconds)
        assertTrue(r.stops.isEmpty())
        // حفظ متأخر من إغلاق الشاشة لا يفتحها من جديد
        repo.saveAct(repo.acts().last().copy(id = 0, closed = false, at = ""))
        assertTrue(Readings.all(repo.acts()).single().closed)

        repo.undoLast(setOf(day))
        assertEquals(0, repo.day(day)!!.baqara)
        assertTrue(Readings.full(repo.acts()).isEmpty())
        assertEquals(2, repo.acts().size)
    }

    @Test
    fun khatmaTimeMovesWithItsSession() = runBlocking<Unit> {
        val repo = freshRepo()
        val a = act(5_000, 1..5, 0).copy(kind = ActKind.READ.key)
        repo.saveAct(a)
        val s = repo.saveSession(day, 0, false, 5, "06:00")!!
        repo.timeKhatma(a, s)
        val k = repo.acts().single()
        assertEquals(ActKind.KHATMA.key, k.kind)
        assertEquals(5, k.amount)
        repo.undoLast(setOf(day))
        assertEquals(ActKind.READ.key, repo.acts().single().kind)
    }

    @Test
    fun deletingASittingTakesItsNumbersToo() = runBlocking<Unit> {
        val repo = freshRepo()
        repo.istighfar(day, 2, 700, 5000)
        repo.addDhikr(day, Istighfar.SECONDS, 720)
        val a = act(700, 2..3, 0).copy(kind = ActKind.ISTIGHFAR.key, fromPage = 0, toPage = 0, amount = 500, activeSec = 510, slot = 2, marks = "")
        repo.saveAct(a)
        repo.deleteAct(a)
        repo.deleteAct(a) // مرة ثانية لا تنقص شيئًا
        assertEquals(200, repo.dhikrCount(day, Istighfar.TOTAL))
        assertEquals(200, repo.dhikrCount(day, Istighfar.slotKey(2)))
        assertEquals(210, repo.dhikrCount(day, Istighfar.SECONDS))
        // القراءة يُحذف وقتها وحده
        repo.saveAct(act(100, 2..49, 100))
        val s = repo.saveSession(day, 1, true, 0, "15:00")!!
        repo.closeReading(100, false, s)
        repo.deleteAct(repo.acts().single())
        assertTrue(repo.acts().isEmpty())
        assertEquals(1, repo.day(day)!!.baqara)
    }

    @Test
    fun fixingASittingFixesItsDay() = runBlocking<Unit> {
        val repo = freshRepo()
        repo.istighfar(day, 2, 700, 5000)
        val a = act(700, 2..3, 0).copy(kind = ActKind.ISTIGHFAR.key, fromPage = 0, toPage = 0, amount = 500, activeSec = 510, slot = 2, marks = "100,101,102,103,104")
        repo.saveAct(a)
        repo.fixAct(a, 350)
        assertEquals(550, repo.dhikrCount(day, Istighfar.TOTAL))
        assertEquals(550, repo.dhikrCount(day, Istighfar.slotKey(2)))
        assertEquals(350, repo.acts().single().amount)
        assertEquals("100,101,102", repo.acts().single().marks)
        // بالإيقاع: علامته تتبع عدده
        val p = a.copy(startAt = 900, amount = 300, trust = Trust.PACED.key, marks = "")
        repo.addPaced(day, 2, 300, 310, 5000, p)
        repo.fixAct(p, 320)
        assertEquals(870, repo.dhikrCount(day, Istighfar.TOTAL))
        assertEquals(320, repo.dhikrCount(day, Istighfar.PACED))
        repo.fixAct(p, 0)
        assertEquals(1, repo.acts().size)
        assertEquals(0, repo.dhikrCount(day, Istighfar.PACED))
        assertEquals(550, repo.dhikrCount(day, Istighfar.TOTAL))
    }

    @Test
    fun backupCarriesTheLedgerAndOldOnesLeaveIt() {
        val acts = listOf(act(100, 2..21, 100, stops = "14:300"), act(900, 22..49, 100).copy(closed = true, at = "15:00"))
        val text = Backup.export(SettingsEntity(), emptyList(), emptyList(), acts = acts)
        assertEquals(acts, Backup.parse(text, SettingsEntity()).acts)
        assertNull(Backup.parse("""{"v":1,"last":3}""", SettingsEntity()).acts)
    }
}
