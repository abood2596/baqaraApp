package app.wird.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.wird.data.BackupException
import app.wird.data.DayEntity
import app.wird.data.DhikrPrefs
import app.wird.data.DhikrSettings
import app.wird.data.IsgStore
import app.wird.data.SessionEntity
import app.wird.data.SettingsEntity
import app.wird.data.SnapshotInfo
import app.wird.data.WirdRepository
import app.wird.data.appDay
import app.wird.data.timesFor
import app.wird.domain.DayClock
import app.wird.domain.DayTimes
import app.wird.domain.Faith
import app.wird.domain.Fmt
import app.wird.domain.Habit
import app.wird.domain.Dhikr
import app.wird.domain.Hijri
import app.wird.domain.IsgData
import app.wird.domain.IsgDay
import app.wird.domain.IsgSettings
import app.wird.domain.Istighfar
import app.wird.domain.SpeedTest
import app.wird.widget.IstighfarWidget
import kotlinx.coroutines.Job
import app.wird.domain.Ledger
import app.wird.domain.Mushaf
import app.wird.domain.Prayer
import app.wird.domain.ReadWindow
import app.wird.domain.Stats
import app.wird.notify.Reminder
import app.wird.notify.Reminders
import app.wird.ui.theme.ThemeMode
import app.wird.ui.theme.ThemePrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalDateTime

/** لقطة كاملة لحالة التطبيق في لحظة ما. */
data class WirdState(
    val ready: Boolean = false,
    val now: LocalDateTime = LocalDateTime.now(),
    val settings: SettingsEntity = SettingsEntity(),
    val today: LocalDate = LocalDate.now(),
    val times: DayTimes = SettingsEntity().manualTimes(),
    val window: ReadWindow = ReadWindow.FAJR,
    /** الصلاة القادمة وعدد الدقائق الباقية عليها. */
    val nextPrayer: Pair<Prayer, Int> = Prayer.FAJR to 0,
    val days: Map<String, DayEntity> = emptyMap(),
    val sessions: List<SessionEntity> = emptyList(),
    /** النسخ التلقائية المحفوظة على الجهاز، الأحدث أولًا. */
    val snapshots: List<SnapshotInfo> = emptyList(),
    /** أعداد الذكر: مفتاح اليوم ثم البند ثم العدد. */
    val dhikr: Map<String, Map<String, Int>> = emptyMap(),
    val dhikrSettings: DhikrSettings = DhikrSettings(),
    /** نظام الاستغفار: الإعدادات والملاحظات واختبارات السرعة. */
    val isg: IsgData = IsgData(),
) {
    val isgSettings: IsgSettings get() = isg.settings

    /** سجل الاستغفار كله، الأقدم أولًا. */
    val isgDays: List<IsgDay> get() = Istighfar.days(dhikr, isg.settings.goal, isg.notes)

    /** استغفار اليوم بتفاصيله. */
    val isgToday: IsgDay get() = Istighfar.day(todayKey, dhikr[todayKey], isg.settings.goal, isg.notes[todayKey])

    /** الإجمالي التراكمي منذ البداية، لا يُصفَّر. */
    val isgTotal: Long get() = Istighfar.total(dhikr)

    val isgStart: LocalDate? get() = isg.settings.start?.let(Fmt::parseKey)

    /** رقم اليوم في المشروع (0 إن لم يبدأ). */
    val isgProjectDay: Int get() = Istighfar.projectDay(isgStart, today)

    /** أعداد ذكر اليوم. */
    val dhikrToday: Map<String, Int> get() = dhikr[todayKey] ?: emptyMap()
    val istighfarToday: Int get() = dhikrToday[Dhikr.ISTIGHFAR] ?: 0

    /** مجموع الاستغفار في آخر 30 يومًا من أيام التطبيق. */
    val istighfarMonth: Int
        get() = (0 until 30).sumOf { dhikr[Fmt.key(today.minusDays(it.toLong()))]?.get(Dhikr.ISTIGHFAR) ?: 0 }

    val todayKey: String get() = Fmt.key(today)
    val last: Int get() = settings.last
    val next: Int get() = Mushaf.nextPage(last)
    val finished: Boolean get() = last >= Mushaf.TOTAL
    val day: DayEntity get() = days[todayKey] ?: DayEntity(todayKey)
    val todaySessions: List<SessionEntity> get() = sessions.filter { it.day == todayKey }
    /** أيام يمكن التراجع عن آخر جلسة فيها: اليوم، والليلة الماضية حتى الظهر. */
    val undoDays: Set<String>
        get() = if (window == ReadWindow.FAJR) setOf(todayKey, Fmt.key(today.minusDays(1))) else setOf(todayKey)
    /** آخر جلسة إن أمكن التراجع عنها. */
    val undoable: SessionEntity? get() = sessions.lastOrNull()?.takeIf { it.day in undoDays }
    /** جلسة من الليلة الماضية يمكن التراجع عنها، حين لا جلسات اليوم بعد. */
    val undoableFromLastNight: SessionEntity? get() = undoable?.takeIf { it.day != todayKey }
    val friday: Boolean get() = DayClock.isFriday(today)
    val ledger: Ledger get() = Stats.ledger(days[todayKey], todaySessions)
    val isBlank: Boolean get() = last == 0 && sessions.isEmpty()

    /** مجموع مرات قراءة سورة البقرة منذ البداية. */
    val baqaraTotal: Int get() = days.values.sumOf { it.baqara }

    /** التاريخ الهجري: اليوم الهجري يبدأ عند المغرب. */
    val hijri: String
        get() = Hijri.format(if (now.hour * 60 + now.minute >= times.maghrib) now.toLocalDate().plusDays(1) else now.toLocalDate())

    fun ledgerOf(d: LocalDate): Ledger {
        val k = Fmt.key(d)
        return Stats.ledger(days[k], sessions.filter { it.day == k })
    }

    /** الأيام منذ بداية استخدام التطبيق. */
    val sinceStart: List<DayEntity>
        get() = startKey.let { k -> days.values.filter { k == null || it.key >= k } }

    /**
     * أول يوم يُحسب منه «منذ البداية»: يوم البداية، أو أقدم يوم سجّلت فيه شيئًا إن كان قبله
     * (يوم سابق أضفته يدويًا أو جاء من نسخة احتياطية)، فلا يختلف «الأثر» عن «الحساب».
     */
    val startKey: String?
        get() = listOfNotNull(settings.startDay, days.keys.minOrNull(), sessions.minOfOrNull { it.day }).minOrNull()
}

/** كل ما تطلبه الواجهة من منطق التطبيق. */
interface WirdActions {
    fun toggleHabit(h: Habit)
    fun saveSession(slot: ReadWindow, withBaqara: Boolean, toPage: Int)
    fun undoLast()
    fun setLastPage(p: Int)
    fun newKhatma()
    fun setAutoTimes(auto: Boolean)
    fun setPrayerTime(p: Prayer, minutes: Int)
    fun exportBackup(uri: Uri)
    fun importBackup(uri: Uri)
    fun setReminder(r: Reminder, on: Boolean, at: Int)
    fun toast(msg: String)
    fun toggleHabitOn(day: LocalDate, h: Habit)
    fun restoreSnapshot(name: String)
    fun editDay(day: LocalDate, baqara: Int, habits: Set<Habit>)
    /** يزيد عدد ذكر اليوم (أو ينقصه بقيمة سالبة). */
    fun addDhikr(item: String, delta: Int)
    /** يضبط عدد ذكر اليوم؛ الصفر يلغي «تمّ». */
    fun setDhikr(item: String, count: Int)
    fun setDhikrSettings(s: DhikrSettings)

    /** استغفار واحد في جلسة (أو في العدّاد الحر إن كانت null)، أو تراجع بقيمة سالبة. */
    fun isgTap(slot: Int?, delta: Int)
    /** تصحيح عدد اليوم يدويًا. */
    fun isgSetToday(count: Int)
    /** وقت الذكر المستغرق في العدّاد، يُضاف لليوم. */
    fun isgAddSeconds(seconds: Int)
    fun isgSettings(s: IsgSettings)
    fun isgNote(day: String, text: String)
    fun isgAddTest(t: SpeedTest)
    fun isgDeleteTest(index: Int)
}

private const val MAX_BACKUP = 5 * 1024 * 1024

class WirdViewModel(app: Application) : AndroidViewModel(app), WirdActions {
    private val repo = WirdRepository.get(app)

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages

    /**
     * نبضة عند بداية كل دقيقة بالضبط، فيتبدل وقت القراءة ويبدأ اليوم عند الفجر في دقيقته،
     * ويبقى العدّ التنازلي للصلاة القادمة دقيقًا.
     */
    private val clock = flow {
        while (true) {
            val now = LocalDateTime.now()
            emit(now)
            val intoMinute = now.second * 1000L + now.nano / 1_000_000L
            delay((60_000L - intoMinute).coerceIn(250L, 60_000L))
        }
    }

    private val snapshots = MutableStateFlow<List<SnapshotInfo>>(emptyList())

    private val _themeMode = MutableStateFlow(ThemePrefs.load(app))

    /** مظهر التطبيق المختار (تلقائي، فاتح، داكن). */
    val themeMode: StateFlow<ThemeMode> = _themeMode

    fun setThemeMode(mode: ThemeMode) {
        ThemePrefs.save(getApplication(), mode)
        _themeMode.value = mode
    }

    private val _dhikrSettings = MutableStateFlow(DhikrPrefs.load(app))
    private val _isg = MutableStateFlow(IsgStore.load(app))

    /** الذكر وتفضيلاته ولقطات النسخ معًا، لأن combine يقبل خمسة تدفقات. */
    private val extras = combine(snapshots, repo.dhikr, _dhikrSettings, _isg) { snaps, rows, ds, isg ->
        Extras(snaps, rows.groupBy { it.day }.mapValues { (_, l) -> l.associate { it.item to it.count } }, ds, isg)
    }

    val state: StateFlow<WirdState> = combine(repo.settings, repo.days, repo.sessions, clock, extras) { s, days, sessions, now, ex ->
        val (snaps, dhikr, ds, isg) = ex
        val times = s.timesFor(now.toLocalDate())
        val minute = now.hour * 60 + now.minute
        WirdState(
            ready = true,
            now = now,
            settings = s,
            today = DayClock.appDay(now, times.fajr),
            times = times,
            window = DayClock.windowAt(minute, times),
            nextPrayer = DayClock.nextPrayer(minute, times, s.timesFor(now.toLocalDate().plusDays(1))),
            days = days.associateBy { it.key },
            sessions = sessions,
            snapshots = snaps,
            dhikr = dhikr,
            dhikrSettings = ds,
            isg = isg,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WirdState())

    init {
        viewModelScope.launch {
            repo.ensureStarted()
            runCatching { IstighfarWidget.refresh(getApplication()) }
            runCatching { repo.dailySnapshot() }
            refreshSnapshots()
        }
    }

    private suspend fun refreshSnapshots() {
        snapshots.value = runCatching { repo.listSnapshots() }.getOrDefault(emptyList())
    }

    private fun say(msg: String) {
        _messages.tryEmit(msg)
    }

    private fun todayKey(): String = state.value.let { if (it.ready) it.todayKey else Fmt.key(it.settings.appDay()) }

    override fun toggleHabit(h: Habit) {
        val st = state.value
        if (h == Habit.KAHF && !st.friday) {
            say("سورة الكهف تُفتح يوم الجمعة")
            return
        }
        viewModelScope.launch { repo.toggleHabit(st.todayKey, h) }
    }

    override fun saveSession(slot: ReadWindow, withBaqara: Boolean, toPage: Int) {
        viewModelScope.launch {
            val now = LocalDateTime.now()
            val before = state.value.baqaraTotal
            val saved = repo.saveSession(todayKey(), slot.ordinal, withBaqara, toPage, Fmt.time(now.hour * 60 + now.minute))
            // قراءة البقرة تزيد المجموع واحدًا، فإن عبر منزلة نهنّئه بها
            val reached = if (saved != null && withBaqara) Faith.milestoneCrossed(before, before + 1) else null
            when {
                saved == null -> say("لم تسجّل شيئًا في هذه الجلسة")
                saved.toPage >= Mushaf.TOTAL && saved.pages > 0 -> say("أتممتَ الختمة، تقبّل الله منك")
                reached != null -> say("بلغتَ منزلة «${reached.title}»، تقبّل الله منك")
                withBaqara && saved.pages == 0 -> say("حُسبت بقرة جديدة، تقبّل الله منك")
                else -> say("حُفظت الجلسة. التالية من الصفحة ${Mushaf.nextPage(saved.toPage)}")
            }
            // يضمن وجود نسخة تلقائية لكل يوم سُجّلت فيه قراءة، حتى لو بقي التطبيق مفتوحًا أيامًا
            if (saved != null && runCatching { repo.dailySnapshot() }.isSuccess) refreshSnapshots()
        }
    }

    override fun undoLast() {
        viewModelScope.launch {
            val r = repo.undoLast(state.value.let { if (it.ready) it.undoDays else setOf(todayKey()) })
            say(
                when {
                    r == null -> "لا توجد جلسة للتراجع عنها"
                    r.khatmaKept -> "تراجعتَ عن آخر جلسة، وبقيت الختمة عند الصفحة ${r.lastPage} لأنك عدّلتها يدويًا"
                    else -> "تراجعتَ عن آخر جلسة"
                },
            )
        }
    }

    override fun setLastPage(p: Int) {
        val v = p.coerceIn(0, Mushaf.TOTAL)
        viewModelScope.launch {
            repo.update { it.copy(lastPage = v) }
            say(if (v == 0) "ستبدأ الختمة من الصفحة الأولى" else "آخر صفحة الآن $v")
        }
    }

    override fun newKhatma() {
        viewModelScope.launch {
            repo.update { it.copy(lastPage = 0) }
            say("بدأتَ ختمة جديدة، بارك الله فيك")
        }
    }

    override fun setAutoTimes(auto: Boolean) {
        viewModelScope.launch {
            val today = LocalDate.now()
            repo.update { s ->
                // عند التحويل إلى اليدوي نبدأ من مواقيت اليوم المحسوبة
                if (!auto && s.autoTimes) s.withTimes(s.timesFor(today)).copy(autoTimes = false) else s.copy(autoTimes = auto)
            }
            say(if (auto) "المواقيت تُحسب تلقائيًا" else "المواقيت يدوية الآن")
        }
    }

    override fun setPrayerTime(p: Prayer, minutes: Int) {
        viewModelScope.launch {
            val today = LocalDate.now()
            repo.update { s ->
                val base = if (s.autoTimes) s.withTimes(s.timesFor(today)) else s
                base.withTime(p, minutes).copy(autoTimes = false)
            }
            say("حُفظ وقت ${p.title}")
        }
    }

    override fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            val ok = runCatching {
                val text = repo.exportJson()
                withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openOutputStream(uri, "wt")!!.use {
                        it.write(text.toByteArray(Charsets.UTF_8))
                    }
                }
            }.isSuccess
            say(if (ok) "حُفظت النسخة الاحتياطية" else "تعذّر حفظ الملف")
        }
    }

    override fun importBackup(uri: Uri) {
        viewModelScope.launch {
            val result = runCatching {
                val text = withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openInputStream(uri)!!.use {
                        // حدّ أعلى للحجم يمنع ملفًا ضخمًا من استهلاك الذاكرة
                        val out = java.io.ByteArrayOutputStream()
                        val buf = ByteArray(8192)
                        while (true) {
                            val n = it.read(buf)
                            if (n < 0) break
                            if (out.size() + n > MAX_BACKUP) throw BackupException("الملف أكبر من أن يكون نسخة احتياطية")
                            out.write(buf, 0, n)
                        }
                        out.toByteArray().toString(Charsets.UTF_8)
                    }
                }
                repo.importJson(text)
            }
            say(
                result.fold(
                    onSuccess = { "استُعيدت بياناتك، وحُفظت السابقة نسخةَ أمان على الجهاز" },
                    onFailure = { (it as? BackupException)?.message ?: "تعذّرت قراءة الملف" },
                ),
            )
            if (result.isSuccess) onRestored()
            refreshSnapshots()
        }
    }

    override fun editDay(day: LocalDate, baqara: Int, habits: Set<Habit>) {
        val st = state.value
        if (day > st.today) {
            say("لا يمكن تسجيل يوم لم يأتِ بعد")
            return
        }
        // الكهف لا تُسجَّل إلا يوم الجمعة
        val clean = if (DayClock.isFriday(day)) habits else habits - Habit.KAHF
        viewModelScope.launch {
            val ok = runCatching { repo.editDay(Fmt.key(day), baqara, clean) }.isSuccess
            say(if (ok) "حُفظ يوم ${Fmt.date(day)}" else "تعذّر الحفظ")
            if (ok && runCatching { repo.dailySnapshot() }.isSuccess) refreshSnapshots()
        }
    }

    override fun addDhikr(item: String, delta: Int) {
        val key = todayKey()
        val goal = _dhikrSettings.value.goal
        viewModelScope.launch {
            val before = state.value.dhikr[key]?.get(item) ?: 0
            val after = repo.addDhikr(key, item, delta)
            if (item == Dhikr.ISTIGHFAR && before < goal && after >= goal) say(Dhikr.GOAL_DONE)
        }
    }

    override fun setDhikr(item: String, count: Int) {
        val key = todayKey()
        val goal = _dhikrSettings.value.goal
        viewModelScope.launch {
            val before = state.value.dhikr[key]?.get(item) ?: 0
            repo.setDhikr(key, item, count)
            if (item == Dhikr.ISTIGHFAR && before < goal && count >= goal) say(Dhikr.GOAL_DONE)
        }
    }

    override fun setDhikrSettings(s: DhikrSettings) {
        DhikrPrefs.save(getApplication(), s)
        _dhikrSettings.value = s
    }

    private var widgetJob: Job? = null

    /** يحدّث الويدجت بعد هدوء اللمس قليلًا، لا مع كل لمسة. */
    private fun refreshWidget() {
        widgetJob?.cancel()
        widgetJob = viewModelScope.launch {
            delay(1_500)
            runCatching { IstighfarWidget.refresh(getApplication()) }
        }
    }

    private fun saveIsg(d: IsgData) {
        IsgStore.save(getApplication(), d)
        _isg.value = IsgStore.load(getApplication())
    }

    override fun isgTap(slot: Int?, delta: Int) {
        val key = todayKey()
        val st = state.value
        val s = _isg.value.settings
        if (delta > 0 && s.start == null) saveIsg(_isg.value.copy(settings = s.copy(start = key)))
        viewModelScope.launch {
            val before = st.dhikr[key]?.get(Istighfar.TOTAL) ?: 0
            val totalBefore = st.isgTotal
            val after = repo.istighfar(key, slot, delta, s.goal)
            if (delta > 0) {
                if (before < s.goal && after >= s.goal) say(Istighfar.DONE)
                val crossed = Istighfar.MILESTONES.lastOrNull { totalBefore < it.count && totalBefore + (after - before) >= it.count }
                if (crossed != null) say("بلغتَ «${crossed.title}»: ${Istighfar.num(crossed.count)} استغفار منذ البداية")
            }
            refreshWidget()
        }
    }

    override fun isgSetToday(count: Int) {
        val key = todayKey()
        viewModelScope.launch {
            val now = state.value.dhikr[key]?.get(Istighfar.TOTAL) ?: 0
            repo.istighfar(key, null, count.coerceIn(0, Istighfar.MAX_DAY) - now, _isg.value.settings.goal)
            say("صُحّح عدد اليوم إلى ${Istighfar.num(count)}")
            refreshWidget()
        }
    }

    override fun isgAddSeconds(seconds: Int) {
        if (seconds <= 0) return
        val key = todayKey()
        viewModelScope.launch { repo.addDhikr(key, Istighfar.SECONDS, seconds.coerceAtMost(3_600)) }
    }

    override fun isgSettings(s: IsgSettings) {
        val old = _isg.value.settings
        saveIsg(_isg.value.copy(settings = s))
        // هدف اليوم يتبع الهدف الجديد، والأيام السابقة تبقى بأهدافها
        if (old.goal != s.goal) {
            val key = todayKey()
            viewModelScope.launch {
                if ((state.value.dhikr[key]?.get(Istighfar.TOTAL) ?: 0) > 0) repo.setDhikr(key, Istighfar.GOAL, s.goal)
                refreshWidget()
            }
        }
    }

    override fun isgNote(day: String, text: String) {
        val notes = _isg.value.notes.toMutableMap()
        if (text.isBlank()) notes.remove(day) else notes[day] = text.trim()
        saveIsg(_isg.value.copy(notes = notes))
    }

    override fun isgAddTest(t: SpeedTest) {
        saveIsg(_isg.value.copy(tests = _isg.value.tests + t))
    }

    override fun isgDeleteTest(index: Int) {
        val l = _isg.value.tests.toMutableList()
        if (index in l.indices) l.removeAt(index)
        saveIsg(_isg.value.copy(tests = l))
    }

    override fun restoreSnapshot(name: String) {
        viewModelScope.launch {
            val result = runCatching { repo.restoreSnapshot(name) }
            say(
                result.fold(
                    onSuccess = { "استُعيدت النسخة. حُفظت بياناتك السابقة نسخةَ أمان يمكنك الرجوع إليها" },
                    onFailure = { (it as? BackupException)?.message ?: "تعذّرت استعادة النسخة" },
                ),
            )
            if (result.isSuccess) onRestored()
            refreshSnapshots()
        }
    }

    override fun toast(msg: String) = say(msg)

    override fun toggleHabitOn(day: LocalDate, h: Habit) {
        val st = state.value
        if (day > st.today) return
        if (h == Habit.KAHF && !DayClock.isFriday(day)) return
        viewModelScope.launch {
            val on = repo.toggleHabitOn(Fmt.key(day), h)
            if (day != st.today) say("${h.short} ${Fmt.date(day)}: ${if (on) "سُجّلت" else "أُلغيت"}")
        }
    }

    override fun setReminder(r: Reminder, on: Boolean, at: Int) {
        viewModelScope.launch {
            repo.update { r.update(it, on, at) }
            Reminders.schedule(getApplication(), repo.currentSettings())
            if (on) say("سيصلك تنبيه ${r.title} ${if (r == Reminder.KAHF) "كل جمعة" else "كل يوم"} الساعة ${Fmt.clock(at)}")
        }
    }

    private suspend fun onRestored() {
        _isg.value = IsgStore.load(getApplication())
        refreshWidget()
        Reminders.schedule(getApplication(), repo.currentSettings())
    }
}

private data class Extras(
    val snaps: List<SnapshotInfo>,
    val dhikr: Map<String, Map<String, Int>>,
    val ds: DhikrSettings,
    val isg: IsgData,
)
