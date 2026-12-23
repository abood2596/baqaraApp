package app.wird.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
abstract class WirdDao {
    @Query("SELECT * FROM settings WHERE id = 1")
    abstract fun settingsFlow(): Flow<SettingsEntity?>

    @Query("SELECT * FROM settings WHERE id = 1")
    abstract suspend fun settings(): SettingsEntity?

    @Upsert
    abstract suspend fun saveSettings(s: SettingsEntity)

    @Query("SELECT * FROM day ORDER BY `key`")
    abstract fun daysFlow(): Flow<List<DayEntity>>

    @Query("SELECT * FROM day ORDER BY `key`")
    abstract suspend fun days(): List<DayEntity>

    @Query("SELECT * FROM day WHERE `key` = :key")
    abstract suspend fun day(key: String): DayEntity?

    @Upsert
    abstract suspend fun saveDay(d: DayEntity)

    @Upsert
    abstract suspend fun saveDays(d: List<DayEntity>)

    @Query("SELECT * FROM session ORDER BY id")
    abstract fun sessionsFlow(): Flow<List<SessionEntity>>

    @Query("SELECT * FROM session ORDER BY id")
    abstract suspend fun sessions(): List<SessionEntity>

    @Query("SELECT * FROM session WHERE day = :day ORDER BY id DESC LIMIT 1")
    abstract suspend fun lastSession(day: String): SessionEntity?

    @Query("SELECT * FROM session ORDER BY id DESC LIMIT 1")
    abstract suspend fun latestSession(): SessionEntity?

    @Insert
    abstract suspend fun insertSession(s: SessionEntity): Long

    @Query("DELETE FROM session WHERE id = :id")
    abstract suspend fun deleteSession(id: Long)

    @Query("SELECT * FROM dhikr ORDER BY day")
    abstract fun dhikrFlow(): Flow<List<DhikrEntity>>

    @Query("SELECT * FROM dhikr WHERE day = :day AND item = :item")
    abstract suspend fun dhikr(day: String, item: String): DhikrEntity?

    @Upsert
    abstract suspend fun saveDhikr(d: DhikrEntity)

    @Query("SELECT COALESCE(SUM(count), 0) FROM dhikr WHERE item = :item")
    abstract suspend fun dhikrSum(item: String): Long

    @Query("DELETE FROM dhikr WHERE day = :day AND item = :item")
    abstract suspend fun deleteDhikr(day: String, item: String)

    @Query("DELETE FROM session")
    abstract suspend fun clearSessions()

    @Query("SELECT * FROM dhikr ORDER BY day")
    abstract suspend fun dhikrAll(): List<DhikrEntity>

    @Query("DELETE FROM dhikr")
    abstract suspend fun clearDhikr()

    @Query("SELECT * FROM act ORDER BY startAt")
    abstract fun actsFlow(): Flow<List<ActEntity>>

    @Query("SELECT * FROM act ORDER BY startAt")
    abstract suspend fun acts(): List<ActEntity>

    @Query("SELECT * FROM act WHERE kind = :kind AND startAt = :startAt")
    abstract suspend fun act(kind: String, startAt: Long): ActEntity?

    @Query("SELECT * FROM act WHERE runId = :runId ORDER BY startAt")
    abstract suspend fun run(runId: Long): List<ActEntity>

    @Upsert
    abstract suspend fun saveAct(a: ActEntity)

    @Query("DELETE FROM act WHERE id = :id")
    abstract suspend fun deleteAct(id: Long)

    @Query("DELETE FROM act")
    abstract suspend fun clearActs()

    @Query("DELETE FROM day")
    abstract suspend fun clearDays()

    @Transaction
    open suspend fun replaceAll(
        settings: SettingsEntity,
        days: List<DayEntity>,
        sessions: List<SessionEntity>,
        dhikr: List<DhikrEntity>? = null,
        acts: List<ActEntity>? = null,
    ) {
        clearSessions()
        clearDays()
        saveSettings(settings)
        saveDays(days)
        sessions.forEach { insertSession(it.copy(id = 0)) }
        if (dhikr != null) {
            clearDhikr()
            dhikr.forEach { saveDhikr(it) }
        }
        if (acts != null) {
            clearActs()
            acts.forEach { saveAct(it.copy(id = 0)) }
        }
    }
}
