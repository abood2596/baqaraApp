package app.wird

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import app.wird.data.DayEntity
import app.wird.data.DhikrEntity
import app.wird.data.WirdDatabase
import app.wird.domain.Dhikr
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DhikrTest {

    /** قاعدة بيانات من النسخة 1 (بلا جدول الذكر) يجب أن تُرحَّل دون أن يضيع شيء من السجل. */
    @Test
    fun migrationKeepsDaysAndAddsDhikr() = runBlocking<Unit> {
        val ctx = RuntimeEnvironment.getApplication()
        val name = "migrate-test.db"
        ctx.deleteDatabase(name)
        val file = ctx.getDatabasePath(name)

        // ننشئ المخطط الحالي ثم نُرجعه إلى شكل النسخة 1
        var db = Room.databaseBuilder(ctx, WirdDatabase::class.java, name)
            .addMigrations(WirdDatabase.MIGRATION_1_2, WirdDatabase.MIGRATION_2_3).build()
        db.dao().saveDay(DayEntity(key = "2026-12-10", baqara = 3))
        db.close()
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use {
            it.execSQL("DROP TABLE dhikr")
            it.execSQL("DROP TABLE act")
            it.version = 1
        }

        db = Room.databaseBuilder(ctx, WirdDatabase::class.java, name)
            .addMigrations(WirdDatabase.MIGRATION_1_2, WirdDatabase.MIGRATION_2_3).build()
        val day = db.dao().day("2026-12-10")
        assertNotNull(day)
        assertEquals(3, day!!.baqara)
        db.dao().saveDhikr(DhikrEntity("2026-12-10", Dhikr.ISTIGHFAR, 70))
        assertEquals(70, db.dao().dhikr("2026-12-10", Dhikr.ISTIGHFAR)?.count)
        db.close()
        ctx.deleteDatabase(name)
    }

    @Test
    fun contentIsComplete() {
        val all = Dhikr.ISTIGHFAR_FORMS + Dhikr.ISTIGHFAR_MORE + Dhikr.TASBIH + Dhikr.DUAS.flatMap { it.duas } + Dhikr.SAYYID
        all.forEach {
            assertTrue("نص فارغ: ${it.id}", it.text.isNotBlank())
            assertTrue("مصدر فارغ: ${it.id}", it.source.isNotBlank())
            assertTrue(it.target >= 1)
        }
        // المعرّفات المختلفة لا تتكرر بنصوص مختلفة
        all.groupBy { it.id }.forEach { (id, list) -> assertEquals("معرّف مكرر: $id", 1, list.map { it.text }.distinct().size) }
        assertTrue(Dhikr.DEFAULT_GOAL in Dhikr.GOALS)
        assertEquals(10, Dhikr.roundStep(100))
        assertEquals(1, Dhikr.roundStep(3))
        val z = Dhikr.TASBIH.first { it.target == 100 }
        assertFalse(Dhikr.done(z, 99))
        assertTrue(Dhikr.done(z, 100))
    }
}
