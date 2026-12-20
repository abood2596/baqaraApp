package app.wird.data

import android.content.Context
import androidx.room.withTransaction
import app.wird.domain.DayClock
import app.wird.domain.DayTimes
import app.wird.domain.Fmt
import app.wird.domain.Habit
import app.wird.domain.Mushaf
import app.wird.domain.PrayerCalc
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalDateTime

/** المواقيت المعتمدة ليوم ما: محسوبة تلقائيًا، أو اليدوية إن اختارها المستخدم. */
fun SettingsEntity.timesFor(date: LocalDate): DayTimes =
    if (autoTimes) PrayerCalc.forDate(date) else manualTimes()

/** اليوم الحالي في التطبيق، ويبدأ عند الفجر. */
fun SettingsEntity.appDay(now: LocalDateTime = LocalDateTime.now()): LocalDate =
    DayClock.appDay(now, timesFor(now.toLocalDate()).fajr)

/** حد معقول لعدد قراءات البقرة في يوم واحد، يمنع رقمًا خاطئًا من إفساد الإحصاءات. */
const val MAX_BAQARA_PER_DAY = 30

/** حد أعلى لعدد ذكر واحد في اليوم، يمنع رقمًا خاطئًا من إفساد المجموع. */
const val MAX_DHIKR = 100_000

/** نتيجة التراجع: الجلسة المحذوفة، وهل بقيت الختمة كما هي لأن آخر صفحة عُدّلت يدويًا. */
data class UndoResult(val session: SessionEntity, val khatmaKept: Boolean, val lastPage: Int)

class WirdRepository private constructor(private val db: WirdDatabase, val snapshots: Snapshots) {
    private val dao = db.dao()

    val settings: Flow<SettingsEntity> = dao.settingsFlow().map { it ?: SettingsEntity() }
    val days: Flow<List<DayEntity>> = dao.daysFlow()
    val sessions: Flow<List<SessionEntity>> = dao.sessionsFlow()
    val dhikr: Flow<List<DhikrEntity>> = dao.dhikrFlow()

    /** يضبط عدد ذكر في يوم ما؛ الصفر يمحوه. */
    suspend fun setDhikr(day: String, item: String, count: Int) {
        val n = count.coerceIn(0, MAX_DHIKR)
        if (n == 0) dao.deleteDhikr(day, item) else dao.saveDhikr(DhikrEntity(day, item, n))
    }

    /** يزيد عدد ذكر في يوم ما، ويعيد العدد الجديد. */
    suspend fun addDhikr(day: String, item: String, delta: Int): Int = db.withTransaction {
        val n = ((dao.dhikr(day, item)?.count ?: 0) + delta).coerceIn(0, MAX_DHIKR)
        if (n == 0) dao.deleteDhikr(day, item) else dao.saveDhikr(DhikrEntity(day, item, n))
        n
    }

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
                dao.saveDay(d.copy(baqara = (d.baqara + 1).coerceAtMost(MAX_BAQARA_PER_DAY)))
            }
            dao.saveSettings(s.copy(lastPage = to))
            session.copy(id = id)
        }

    /**
     * التراجع عن آخر جلسة مسجّلة إن كانت من أحد الأيام [dayKeys]:
     * تُعاد الختمة إلى ما قبلها ويُنقص عدّاد البقرة في يوم الجلسة نفسه.
     */
    suspend fun undoLast(dayKeys: Set<String>): UndoResult? = db.withTransaction {
        val l = dao.latestSession()?.takeIf { it.day in dayKeys } ?: return@withTransaction null
        dao.deleteSession(l.id)
        if (l.baqara) {
            dao.day(l.day)?.let { dao.saveDay(it.copy(baqara = (it.baqara - 1).coerceAtLeast(0))) }
        }
        val s = currentSettings()
        // نعيد الختمة إلى ما قبل الجلسة فقط إن لم تُعدَّل آخر صفحة يدويًا بعدها
        val restored = l.pages > 0 && s.last == l.toPage
        if (restored) {
            dao.saveSettings(s.copy(lastPage = (l.fromPage - 1).coerceIn(0, Mushaf.TOTAL)))
        }
        UndoResult(l, khatmaKept = l.pages > 0 && !restored, lastPage = if (restored) l.fromPage - 1 else s.last)
    }

    /** تعديل يوم كامل (عدد قراءات البقرة والعبادات)، لتسجيل أيام سابقة لم تُسجَّل في يومها. */
    suspend fun editDay(dayKey: String, baqara: Int, habits: Set<Habit>) = db.withTransaction {
        var d = (dao.day(dayKey) ?: DayEntity(dayKey)).copy(baqara = baqara.coerceIn(0, MAX_BAQARA_PER_DAY))
        Habit.entries.forEach { h -> d = d.with(h, h in habits) }
        dao.saveDay(d)
    }

    /** تعديل عبادة في يوم سابق (من شاشة الأثر). */
    suspend fun toggleHabitOn(dayKey: String, habit: Habit): Boolean = toggleHabit(dayKey, habit)

    suspend fun update(transform: (SettingsEntity) -> SettingsEntity) = db.withTransaction {
        dao.saveSettings(transform(currentSettings()))
    }

    /** قراءة الإعدادات والأيام والجلسات في معاملة واحدة، فتكون النسخة متسقة حتى لو حُفظت جلسة في اللحظة نفسها. */
    suspend fun exportJson(): String = db.withTransaction { Backup.export(currentSettings(), dao.days(), dao.sessions(), dao.dhikrAll()) }

    /** يستبدل كل البيانات بنسخة احتياطية، بعد حفظ نسخة أمان من البيانات الحالية يمكن الرجوع إليها. */
    suspend fun importJson(text: String) {
        // نتحقق من الملف أولًا، فلا نكتب نسخة أمان ولا نمسّ البيانات إن كان الملف غير صالح
        val r = Backup.parse(text, currentSettings())
        safetySnapshot()
        dao.replaceAll(r.settings, r.days, r.sessions, r.dhikr)
    }

    /** يستعيد نسخة تلقائية محفوظة على الجهاز. */
    suspend fun restoreSnapshot(name: String) = importJson(withContext(Dispatchers.IO) { snapshots.read(name) })

    suspend fun listSnapshots(): List<SnapshotInfo> = withContext(Dispatchers.IO) { snapshots.list() }

    /** نسخة يومية واحدة على الأكثر، وتُتجاهل إن لم يكن في التطبيق أي بيانات بعد. */
    suspend fun dailySnapshot() {
        if (withContext(Dispatchers.IO) { snapshots.hasDaily() } || isEmpty()) return
        val json = exportJson()
        withContext(Dispatchers.IO) { snapshots.write(SnapshotKind.DAILY, json) }
    }

    private suspend fun safetySnapshot() {
        if (isEmpty()) return
        val json = exportJson()
        withContext(Dispatchers.IO) { snapshots.write(SnapshotKind.SAFETY, json) }
    }

    private suspend fun isEmpty(): Boolean = currentSettings().last == 0 && dao.days().isEmpty() && dao.sessions().isEmpty() && dao.dhikrAll().isEmpty()

    companion object {
        @Volatile private var instance: WirdRepository? = null

        fun get(context: Context): WirdRepository = instance ?: synchronized(this) {
            instance ?: WirdRepository(WirdDatabase.get(context), Snapshots(context.applicationContext.filesDir)).also { instance = it }
        }
    }
}
