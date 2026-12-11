package app.wird.data

import android.content.Context
import androidx.room.withTransaction
import app.wird.domain.DayClock
import app.wird.domain.DayTimes
import app.wird.domain.Fmt
import app.wird.domain.Habit
import app.wird.domain.Mushaf
import app.wird.domain.PrayerCalc
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.LocalDateTime

/** المواقيت المعتمدة ليوم ما: محسوبة تلقائيًا، أو اليدوية إن اختارها المستخدم. */
fun SettingsEntity.timesFor(date: LocalDate): DayTimes =
    if (autoTimes) PrayerCalc.forDate(date) else manualTimes()

/** اليوم الحالي في التطبيق، ويبدأ عند الفجر. */
fun SettingsEntity.appDay(now: LocalDateTime = LocalDateTime.now()): LocalDate =
    DayClock.appDay(now, timesFor(now.toLocalDate()).fajr)

class WirdRepository private constructor(private val db: WirdDatabase) {
    private val dao = db.dao()

    val settings: Flow<SettingsEntity> = dao.settingsFlow().map { it ?: SettingsEntity() }
    val days: Flow<List<DayEntity>> = dao.daysFlow()
    val sessions: Flow<List<SessionEntity>> = dao.sessionsFlow()

    suspend fun currentSettings(): SettingsEntity = dao.settings() ?: SettingsEntity()

    /** أول تشغيل: التطبيق يبدأ فارغًا، ونحفظ فقط يوم البداية. */
    suspend fun ensureStarted() {
        if (dao.settings() == null) {
            val s = SettingsEntity()
            dao.saveSettings(s.copy(startDay = Fmt.key(s.appDay())))
        }
    }

    suspend fun day(key: String): DayEntity? = dao.day(key)

    suspend fun toggleHabit(dayKey: String, habit: Habit): Boolean = db.withTransaction {
        val d = dao.day(dayKey) ?: DayEntity(dayKey)
        val on = !d.has(habit)
        dao.saveDay(d.with(habit, on))
        on
    }

    suspend fun setHabit(dayKey: String, habit: Habit, on: Boolean) = db.withTransaction {
        val d = dao.day(dayKey) ?: DayEntity(dayKey)
        dao.saveDay(d.with(habit, on))
    }

    /**
     * تسجيل جلسة: قراءة البقرة (إن وُجدت) ثم صفحات الختمة من الصفحة التالية لآخر صفحة حتى [toPage].
     * تعيد الجلسة المحفوظة، أو null إن لم يكن فيها شيء.
     */
    suspend fun saveSession(dayKey: String, slot: Int, withBaqara: Boolean, toPage: Int, at: String): SessionEntity? =
        db.withTransaction {
            val s = currentSettings()
            val last = s.last
            val to = toPage.coerceIn(last, Mushaf.TOTAL)
            if (!withBaqara && to <= last) return@withTransaction null
            val session = SessionEntity(day = dayKey, slot = slot, baqara = withBaqara, fromPage = last + 1, toPage = to, at = at)
            val id = dao.insertSession(session)
            if (withBaqara) {
                val d = dao.day(dayKey) ?: DayEntity(dayKey)
                dao.saveDay(d.copy(baqara = d.baqara + 1))
            }
            dao.saveSettings(s.copy(lastPage = to))
            session.copy(id = id)
        }

    /** التراجع عن آخر جلسة في اليوم: تُعاد الختمة إلى ما قبلها ويُنقص عدّاد البقرة. */
    suspend fun undoLast(dayKey: String): SessionEntity? = db.withTransaction {
        val l = dao.lastSession(dayKey) ?: return@withTransaction null
        dao.deleteSession(l.id)
        if (l.baqara) {
            dao.day(dayKey)?.let { dao.saveDay(it.copy(baqara = (it.baqara - 1).coerceAtLeast(0))) }
        }
        val s = currentSettings()
        // نعيد الختمة إلى ما قبل الجلسة فقط إن لم تُعدَّل آخر صفحة يدويًا بعدها
        if (l.pages > 0 && s.last == l.toPage) {
            dao.saveSettings(s.copy(lastPage = (l.fromPage - 1).coerceIn(0, Mushaf.TOTAL)))
        }
        l
    }

    /** تعديل عبادة في يوم سابق (من شاشة الأثر). */
    suspend fun toggleHabitOn(dayKey: String, habit: Habit): Boolean = toggleHabit(dayKey, habit)

    suspend fun update(transform: (SettingsEntity) -> SettingsEntity) = db.withTransaction {
        dao.saveSettings(transform(currentSettings()))
    }

    suspend fun exportJson(): String = Backup.export(currentSettings(), dao.days(), dao.sessions())

    suspend fun importJson(text: String) {
        val r = Backup.parse(text, currentSettings())
        dao.replaceAll(r.settings, r.days, r.sessions)
    }

    companion object {
        @Volatile private var instance: WirdRepository? = null

        fun get(context: Context): WirdRepository = instance ?: synchronized(this) {
            instance ?: WirdRepository(WirdDatabase.get(context)).also { instance = it }
        }
    }
}
