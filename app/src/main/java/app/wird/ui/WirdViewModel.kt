package app.wird.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.wird.data.ActEntity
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
import app.wird.domain.ActKind
import app.wird.domain.DayClock
import app.wird.domain.DayPart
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
import app.wird.domain.PacePhase
import app.wird.domain.PaceSession
import app.wird.domain.PaceSettings
import app.wird.domain.Prayer
import app.wird.domain.ReadWindow
import app.wird.domain.Stats
import app.wird.domain.Trust
import app.wird.notify.Reminder
import app.wird.notify.Reminders
import app.wird.pace.PaceService
import app.wird.pace.PaceStore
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
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalDateTime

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

    /**
     * عدّاد الاستغفار في الذاكرة: كل لمسة تحدّث هذه الخريطة فورًا (قيم نهائية لليوم)،
     * وتُكتب في قاعدة البيانات دفعة واحدة كل ثانية تقريبًا، لا عند كل لمسة.
     */
    private val _pending = MutableStateFlow(IsgPending())
    private var flushJob: kotlinx.coroutines.Job? = null

    /** الذكر وتفضيلاته ولقطات النسخ معًا، لأن combine يقبل خمسة تدفقات. */
    private val extras = combine(
        snapshots,
        // الترتيب بالأيام يُحسب حين تتغيّر القاعدة فقط، لا مع كل لمسة، وخارج خيط الواجهة
        repo.dhikr.map { rows -> rows.groupBy { it.day }.mapValues { (_, l) -> l.associate { it.item to it.count } } }.flowOn(Dispatchers.Default),
        _dhikrSettings, _isg, _pending,
    ) { snaps, db, ds, isg, pending ->
        Extras(snaps, pending.over(db), ds, isg)
    }

    val state: StateFlow<WirdState> = combine(repo.settings, repo.days, combine(repo.sessions, repo.acts) { a, b -> a to b }, clock, extras) { s, days, (sessions, acts), now, ex ->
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
            part = DayPart.at(minute, times),
            nextPrayer = DayClock.nextPrayer(minute, times, s.timesFor(now.toLocalDate().plusDays(1))),
            days = days.associateBy { it.key },
            sessions = sessions,
            snapshots = snaps,
            dhikr = dhikr,
            dhikrSettings = ds,
            isg = isg,
            acts = acts,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WirdState())

    init {
        viewModelScope.launch {
            repo.ensureStarted()
            runCatching { IstighfarWidget.refresh(getApplication()) }
            runCatching { repo.dailySnapshot() }
            runCatching { repo.outsideSnapshot() }
            refreshSnapshots()
        }
    }

    override fun backupOutside(then: () -> Unit) {
        viewModelScope.launch {
            settle()
            val ok = runCatching { repo.outsideSnapshot(force = true) }.getOrDefault(false)
            say(if (ok == true) "حُفظت نسختك في المجلد، وتتجدّد كل يوم" else if (ok == null) "تُحفظ أول نسخة مع أول تسجيل" else "تعذّرت الكتابة في المجلد. اختر غيره")
            then()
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
        viewModelScope.launch { record(slot, withBaqara, toPage) }
    }

    override fun saveAct(a: ActEntity) {
        // يكتمل الحفظ ولو أُغلقت الشاشة. الترتيب محفوظ: القفل يخدم من سبق
        appScope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
            actLock.withLock { runCatching { repo.saveAct(a) } }
        }
    }

    override fun finishBaqara(slot: ReadWindow, runId: Long, keepStops: Boolean) {
        viewModelScope.launch {
            val saved = record(slot, true, state.value.last) ?: return@launch
            actLock.withLock { runCatching { repo.closeReading(runId, keepStops, saved) } }
        }
    }

    override fun saveKhatma(slot: ReadWindow, toPage: Int, a: ActEntity) {
        viewModelScope.launch {
            val saved = record(slot, false, toPage) ?: return@launch
            actLock.withLock { runCatching { repo.timeKhatma(a, saved) } }
        }
    }

    override fun deleteAct(a: ActEntity) {
        appScope.launch {
            settle()
            val ok = actLock.withLock { runCatching { repo.deleteAct(a) }.isSuccess }
            say(if (ok) "حُذفت الجلسة" else "تعذّر الحذف. حاول ثانية")
            if (ok) refreshWidget()
        }
    }

    override fun fixAct(a: ActEntity, count: Int) {
        appScope.launch {
            settle()
            val ok = actLock.withLock { runCatching { repo.fixAct(a, count) }.isSuccess }
            say(if (!ok) "تعذّر الحفظ. حاول ثانية" else if (count <= 0) "حُذفت الجلسة" else "صُحّح عدد الجلسة إلى ${Istighfar.num(count)}، ومعه عدد يومها")
            if (ok) refreshWidget()
        }
    }

    /** يكتب ما تراكم في الذاكرة ثم يرفعه عن القاعدة. بلا هذا تبقى الأعداد القديمة فوق ما حُذف أو صُحّح. */
    private suspend fun settle() {
        flushJob?.cancel()
        flushJob = null
        // لمسة تصل أثناء الكتابة لا تضيع: نكتب حتى لا يبقى جديد، ثم نرفع ما كُتب وحده
        repeat(20) {
            writePending()
            val p = _pending.value
            if (p.written && _pending.compareAndSet(p, IsgPending())) return
        }
        // تعذّرت الكتابة (ذاكرة ممتلئة مثلًا): تبقى الأعداد في الذاكرة وتُكتب لاحقًا
    }

    private val actLock = Mutex()

    /** يسجّل جلسة قراءة ويقول ما حدث، ويعيد صفّها. */
    private suspend fun record(slot: ReadWindow, withBaqara: Boolean, toPage: Int): SessionEntity? {
        val now = LocalDateTime.now()
        val before = state.value.baqaraTotal
        val saved = repo.saveSession(todayKey(), slot.ordinal, withBaqara, toPage, Fmt.time(now.hour * 60 + now.minute))
        // بقرة سُجّلت (من المصحف أو من الجلسة): القراءة التالية من المصحف تبدأ من أولها
        if (saved != null && withBaqara) app.wird.ui.screens.MushafPrefs.saveBaqara(getApplication(), app.wird.domain.Mushaf.BAQARA_FIRST)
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
        return saved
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
            settle()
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
        // يوم جديد: ما تراكم لليوم السابق يُحفظ أولًا
        if (_pending.value.day != null && _pending.value.day != key) isgFlush()
        // من الذاكرة لا من الشاشة: نقرتان متلاحقتان قبل أن تتحدّث الشاشة تُحسبان اثنتين
        val today = _pending.value.over(st.dhikr)[key] ?: emptyMap()
        val before = today[Istighfar.TOTAL] ?: 0
        val after = (before + delta).coerceIn(0, Istighfar.MAX_DAY)
        val real = after - before
        if (real == 0) return
        val values = buildMap {
            put(Istighfar.TOTAL, after)
            if (slot != null) {
                val k = Istighfar.slotKey(slot)
                put(k, ((today[k] ?: 0) + real).coerceAtLeast(0))
            }
        }
        _pending.update { it.with(key, values) }
        if (real > 0) {
            if (before < s.goal && after >= s.goal) say(Istighfar.DONE)
            val totalBefore = st.isgTotal
            val crossed = Istighfar.MILESTONES.lastOrNull { totalBefore < it.count && totalBefore + real >= it.count }
            if (crossed != null) say("بلغتَ «${crossed.title}»: ${Istighfar.num(crossed.count)} استغفار منذ البداية")
        }
        if (flushJob?.isActive != true) {
            flushJob = viewModelScope.launch {
                kotlinx.coroutines.delay(FLUSH_MS)
                writePending()
            }
        }
    }

    override fun isgFlush() {
        flushJob?.cancel()
        flushJob = null
        // ما تراكم يُلتقط الآن: لمسة بعد الفجر تبدأ يومًا جديدًا قبل أن تُكتب لمسات أمس
        val p = _pending.value
        // يُكمل الكتابة حتى لو أُغلقت الشاشة
        appScope.launch { write(p) }
    }

    private suspend fun writePending() = write(_pending.value)

    private suspend fun write(p: IsgPending) {
        val day = p.day ?: return
        if (p.written) return
        repo.saveIstighfar(day, p.values, _isg.value.settings.goal)
        // نترك القيم فوق القاعدة (تساويها الآن)، ونعلّم أنها كُتبت
        // تبديل ذرّي: الكتابة على خيط واللمس على خيط، فلا تمحو إحداهما الأخرى
        _pending.update { if (it.values == p.values && it.day == day) it.copy(written = true) else it }
        refreshWidget()
    }

    override fun onCleared() {
        isgFlush()
        super.onCleared()
    }

    override fun isgSetToday(count: Int) {
        val key = todayKey()
        viewModelScope.launch {
            settle()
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
        if (old.remind != s.remind || old.plan != s.plan) {
            viewModelScope.launch { Reminders.schedule(getApplication(), repo.currentSettings()) }
        }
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

    @Volatile private var savingPace = false

    override fun isgPace(p: PaceSettings) = saveIsg(_isg.value.copy(pace = p))

    override fun isgSavePaced(s: PaceSession, count: Int) {
        // لا تُحفظ الجلسة مرتين ولو تكرر الضغط
        if (savingPace || PaceStore.session.value.phase != PacePhase.DONE) return
        val n = count.coerceIn(0, Istighfar.MAX_DAY)
        if (n == 0) return PaceService.clear(getApplication())
        savingPace = true
        val day = s.day.ifBlank { todayKey() }
        val set = _isg.value.settings
        if (set.start == null) saveIsg(_isg.value.copy(settings = set.copy(start = day)))
        val totalBefore = state.value.isgTotal
        appScope.launch {
            settle()
            val ok = runCatching {
                val act = if (s.startAt <= 0) null else ActEntity(
                    day = day, kind = ActKind.ISTIGHFAR.key, startAt = s.startAt, endAt = maxOf(s.endAt, s.startAt),
                    activeSec = s.seconds, amount = n, trust = Trust.PACED.key, slot = s.slot ?: -1,
                    pausedSec = ((s.endAt - s.startAt) / 1000 - s.seconds).coerceAtLeast(0).toInt(),
                )
                repo.addPaced(day, s.slot, n, s.seconds, set.goal, act)
            }
            val after = ok.getOrNull()
            // تبقى الجلسة معلّقة حتى تُكتب فعلًا، فلا يضيع عددها إن فشل الحفظ
            if (after != null) PaceService.clear(getApplication())
            savingPace = false
            val crossed = Istighfar.MILESTONES.lastOrNull { totalBefore < it.count && totalBefore + n >= it.count }
            say(
                when {
                    after == null -> "تعذّر الحفظ، والعدد باقٍ. حاول ثانية"
                    crossed != null -> "بلغتَ «${crossed.title}»: ${Istighfar.num(crossed.count)} استغفار منذ البداية"
                    after >= set.goal && after - n < set.goal -> Istighfar.DONE
                    else -> "حُفظت الجلسة: ${Istighfar.num(n)} بالإيقاع"
                },
            )
            refreshWidget()
        }
    }

    override fun isgDeleteTest(index: Int) {
        val l = _isg.value.tests.toMutableList()
        if (index in l.indices) l.removeAt(index)
        saveIsg(_isg.value.copy(tests = l))
    }

    override fun restoreSnapshot(name: String) {
        viewModelScope.launch {
            settle()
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

private const val FLUSH_MS = 900L

/** تطبيق يبقى حيًا بعد إغلاق الشاشة، لإكمال حفظ الاستغفار. */
private val appScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO)

private data class Extras(
    val snaps: List<SnapshotInfo>,
    val dhikr: Map<String, Map<String, Int>>,
    val ds: DhikrSettings,
    val isg: IsgData,
)
