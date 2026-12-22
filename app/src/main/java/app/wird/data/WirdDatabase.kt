package app.wird.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [DayEntity::class, SessionEntity::class, SettingsEntity::class, DhikrEntity::class, ActEntity::class],
    version = 3,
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

        /** الإصدار 3 يضيف دفتر الجلسات (act) بجانب الجداول القديمة، ولا يغيّر فيها شيئًا. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `act` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `day` TEXT NOT NULL, " +
                        "`kind` TEXT NOT NULL, `startAt` INTEGER NOT NULL, `endAt` INTEGER NOT NULL, `activeSec` INTEGER NOT NULL, " +
                        "`pausedSec` INTEGER NOT NULL, `pauses` INTEGER NOT NULL, `amount` INTEGER NOT NULL, `fromPage` INTEGER NOT NULL, " +
                        "`toPage` INTEGER NOT NULL, `trust` TEXT NOT NULL, `slot` INTEGER NOT NULL, `runId` INTEGER NOT NULL, " +
                        "`closed` INTEGER NOT NULL, `at` TEXT NOT NULL, `marks` TEXT NOT NULL, `stops` TEXT NOT NULL)",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_act_day` ON `act` (`day`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_act_kind_startAt` ON `act` (`kind`, `startAt`)")
            }
        }

        @Volatile private var instance: WirdDatabase? = null

        fun get(context: Context): WirdDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, WirdDatabase::class.java, "wird.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()
                .also { instance = it }
        }
    }
}
