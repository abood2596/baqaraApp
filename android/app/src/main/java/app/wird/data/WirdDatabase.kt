package app.wird.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [DayEntity::class, SessionEntity::class, SettingsEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class WirdDatabase : RoomDatabase() {
    abstract fun dao(): WirdDao

    companion object {
        @Volatile private var instance: WirdDatabase? = null

        fun get(context: Context): WirdDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, WirdDatabase::class.java, "wird.db")
                .build()
                .also { instance = it }
        }
    }
}
