package app.wird.data

import kotlinx.coroutines.sync.withLock
import android.content.Context
import androidx.room.withTransaction
import app.wird.domain.Istighfar
import app.wird.domain.DayClock
import app.wird.domain.DayTimes
import app.wird.domain.Fmt
import app.wird.domain.Habit
import app.wird.domain.Mushaf
import app.wird.domain.PrayerCalc
import app.wird.domain.ActKind
import app.wird.domain.Marks
import app.wird.domain.Trust
import app.wird.domain.isOf
import app.wird.domain.pageSeconds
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

class WirdRepository internal constructor(
    private val db: WirdDatabase,
    val snapshots: Snapshots,
    private val context: Context,
) {
    private val dao = db.dao()

    val settings: Flow<SettingsEntity> = dao.settingsFlow().map { it ?: SettingsEntity() }
    val days: Flow<List<DayEntity>> = dao.daysFlow()
    val sessions: Flow<List<SessionEntity>> = dao.sessionsFlow()
    val dhikr: Flow<List<DhikrEntity>> = dao.dhikrFlow()
    val acts: Flow<List<ActEntity>> = dao.actsFlow()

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

    /**
     * استغفار واحد (أو تراجع بقيمة سالبة) في معاملة واحدة: يزيد العدد الكلي لليوم، وعدد الجلسة إن كانت،
     * ويحفظ هدف اليوم كما هو الآن. لا ينزل أي عدد عن الصفر، ويعيد العدد الكلي الجديد.
     */
    suspend fun istighfar(day: String, slot: Int?, delta: Int, goal: Int): Int = db.withTransaction {
        val total = ((dao.dhikr(day, Istighfar.TOTAL)?.count ?: 0) + delta).coerceIn(0, MAX_DHIKR)
        if (total == 0) dao.deleteDhikr(day, Istighfar.TOTAL) else dao.saveDhikr(DhikrEntity(day, Istighfar.TOTAL, total))
        if (slot != null) {
            val k = Istighfar.slotKey(slot)
            val n = ((dao.dhikr(day, k)?.count ?: 0) + delta).coerceIn(0, MAX_DHIKR)
            if (n == 0) dao.deleteDhikr(day, k) else dao.saveDhikr(DhikrEntity(day, k, n))
        }
        if (goal > 0 && dao.dhikr(day, Istighfar.GOAL)?.count != goal) dao.saveDhikr(DhikrEntity(day, Istighfar.GOAL, goal))
        total
    }

    /** يحفظ جلسة في الدفتر، أو يحدّثها إن حُفظت من قبل ببدايتها نفسها. */
    suspend fun saveAct(a: ActEntity) = db.withTransaction {
        val old = dao.act(a.kind, a.startAt)
        // دفعة أُغلقت بها قراءة لا تعود مفتوحة إن وصل بعدها حفظ متأخر
        dao.saveAct(if (old == null) a.copy(id = 0) else a.copy(id = old.id, closed = a.closed || old.closed, at = a.at.ifEmpty { old.at }))
    }

    suspend fun acts(): List<ActEntity> = dao.acts()

    /** يحذف جلسة. الاستغفار ينقص من كلي يومه وجلسته ووقته معها، والقراءة يُحذف وقتها وحده. */
    suspend fun deleteAct(a: ActEntity) = db.withTransaction {
        val old = dao.act(a.kind, a.startAt) ?: return@withTransaction
        dao.deleteAct(old.id)
        if (old.kind == ActKind.ISTIGHFAR.key) {
            istighfar(old.day, old.slot.takeIf { it >= 0 }, -old.amount, 0)
            addDhikr(old.day, Istighfar.SECONDS, -old.activeSec)
            if (old.trust == Trust.PACED.key) addDhikr(old.day, Istighfar.PACED, -old.amount)
        }
    }

    /** يصحّح عدد جلسة استغفار، ومعه كلي يومها وجلستها بالفرق نفسه. الصفر يحذفها. */
    suspend fun fixAct(a: ActEntity, count: Int) = db.withTransaction {
        val old = dao.act(a.kind, a.startAt)?.takeIf { it.kind == ActKind.ISTIGHFAR.key } ?: return@withTransaction
        val n = count.coerceIn(0, MAX_DHIKR)
        if (n == 0) {
            deleteAct(old)
            return@withTransaction
        }
        val more = n - old.amount
        istighfar(old.day, old.slot.takeIf { it >= 0 }, more, 0)
        if (old.trust == Trust.PACED.key) addDhikr(old.day, Istighfar.PACED, more)
        // مئة لم تكتمل بعد التصحيح لا يبقى لها عمود
        dao.saveAct(old.copy(amount = n, marks = Marks.list(Marks.list(old.marks).take(n / 100))))
    }

    /** ما قُرئ من المصحف سُجّل جلسةً في الختمة: ينتقل وقته من «قراءة» إلى «ختمة» بصفحات الجلسة نفسها. */
    suspend fun timeKhatma(a: ActEntity, session: SessionEntity) = db.withTransaction {
        dao.act(ActKind.READ.key, a.startAt)?.let { dao.deleteAct(it.id) }
        saveAct(
            a.copy(
                kind = ActKind.KHATMA.key, day = session.day, at = session.at,
                fromPage = session.fromPage, toPage = session.toPage, amount = session.pages,
            ),
        )
    }

    /**
     * إتمام قراءة للبقرة: تُسجَّل بقرة في اليوم كما كانت تُسجَّل، وتُغلق آخر دفعة بها.
     * [keepStops] الوقفات الطويلة كانت تدبّرًا فتُضاف إلى الوقت. وإلا بقيت خارجه.
     */
    suspend fun closeReading(runId: Long, keepStops: Boolean, session: SessionEntity) = db.withTransaction {
        val l = dao.run(runId)
        if (keepStops) {
            l.filter { it.stops.isNotEmpty() }.forEach { a ->
                val add = Marks.pages(a.stops)
                val pages = LinkedHashMap(a.pageSeconds)
                add.forEach { (p, s) -> pages[p] = (pages[p] ?: 0) + s }
                dao.saveAct(a.copy(activeSec = a.activeSec + add.values.sum(), marks = Marks.pages(pages), stops = ""))
            }
        }
        dao.run(runId).lastOrNull()?.let { dao.saveAct(it.copy(closed = true, day = session.day, at = session.at)) }
    }

    /** جلسة «بلا لمس»: العدد في الكلي والجلسة، ومعه علامة الإيقاع ووقتها، في معاملة واحدة. */
    suspend fun addPaced(day: String, slot: Int?, count: Int, seconds: Int, goal: Int, act: ActEntity? = null): Int = db.withTransaction {
        val total = istighfar(day, slot, count, goal)
        if (act != null) saveAct(act)
        addDhikr(day, Istighfar.PACED, count)
        if (seconds > 0) addDhikr(day, Istighfar.SECONDS, seconds)
        total
    }

    /** يكتب أعداد الاستغفار المتراكمة في الذاكرة دفعة واحدة (قيم نهائية لا فروق). */
    suspend fun saveIstighfar(day: String, values: Map<String, Int>, goal: Int) = db.withTransaction {
        values.forEach { (item, n) ->
            val v = n.coerceIn(0, MAX_DHIKR)
            if (v == 0) dao.deleteDhikr(day, item) else dao.saveDhikr(DhikrEntity(day, item, v))
        }
        if (goal > 0 && dao.dhikr(day, Istighfar.GOAL)?.count != goal) dao.saveDhikr(DhikrEntity(day, Istighfar.GOAL, goal))
    }

    suspend fun dhikrCount(day: String, item: String): Int = dao.dhikr(day, item)?.count ?: 0

    suspend fun dhikrSum(item: String): Long = dao.dhikrSum(item)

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
        // الدفتر يتبع السجل: وقت القراءة حصل فيبقى، لكنه لا يُنسب إلى ختمة أو بقرة تراجعتَ عنها
        dao.acts().filter { it.isOf(l) }.forEach {
            dao.saveAct(it.copy(kind = if (it.kind == ActKind.KHATMA.key) ActKind.READ.key else it.kind, closed = false, at = ""))
        }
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
    suspend fun exportJson(): String = db.withTransaction { Backup.export(currentSettings(), dao.days(), dao.sessions(), dao.dhikrAll(), IsgStore.load(context), dao.acts()) }

    /** يستبدل كل البيانات بنسخة احتياطية، بعد حفظ نسخة أمان من البيانات الحالية يمكن الرجوع إليها. */
    suspend fun importJson(text: String) {
        // نتحقق من الملف أولًا، فلا نكتب نسخة أمان ولا نمسّ البيانات إن كان الملف غير صالح
        val r = Backup.parse(text, currentSettings())
        safetySnapshot()
        dao.replaceAll(r.settings, r.days, r.sessions, r.dhikr, r.acts)
        r.isg?.let { IsgStore.save(context, it) }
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

    /** نسخة اليوم في المجلد الذي اختاره صاحبها خارج التطبيق، مرة كل يوم. null: لا مجلد أو كُتبت. */
    suspend fun outsideSnapshot(force: Boolean = false): Boolean? = outside.withLock {
        if (!force && !OutsideBackup.due(context) || OutsideBackup.folder(context) == null || isEmpty()) return@withLock null
        val json = exportJson()
        withContext(Dispatchers.IO) { OutsideBackup.write(context, json) }
    }

    private val outside = kotlinx.coroutines.sync.Mutex()

    private suspend fun safetySnapshot() {
        if (isEmpty()) return
        val json = exportJson()
        withContext(Dispatchers.IO) { snapshots.write(SnapshotKind.SAFETY, json) }
    }

    private suspend fun isEmpty(): Boolean = currentSettings().last == 0 && dao.days().isEmpty() && dao.sessions().isEmpty() && dao.dhikrAll().isEmpty() && dao.acts().isEmpty()

    companion object {
        @Volatile private var instance: WirdRepository? = null

        fun get(context: Context): WirdRepository = instance ?: synchronized(this) {
            instance ?: WirdRepository(WirdDatabase.get(context), Snapshots(context.applicationContext.filesDir), context.applicationContext).also { instance = it }
        }
    }
}
