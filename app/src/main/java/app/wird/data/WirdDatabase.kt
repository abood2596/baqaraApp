package app.wird.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [DayEntity::class, SessionEntity::class, SettingsEntity::class, DhikrEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class WirdDatabase : RoomDatabase() {
    abstract fun dao(): WirdDao

    companion object {
        /** الإصدار 2 يضيف جدول الذكر، ولا يمسّ شيئًا من بيانات القراءة. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `dhikr` (`day` TEXT NOT NULL, `item` TEXT NOT NULL, " +
                        "`count` INTEGER NOT NULL, PRIMARY KEY(`day`, `item`))",
                )
            }
        }

        @Volatile private var instance: WirdDatabase? = null

        fun get(context: Context): WirdDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, WirdDatabase::class.java, "wird.db")
                .addMigrations(MIGRATION_1_2)
                .build()
                .also { instance = it }
        }
    }
}
