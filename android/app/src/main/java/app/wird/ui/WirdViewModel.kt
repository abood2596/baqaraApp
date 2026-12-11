package app.wird.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.wird.data.BackupException
import app.wird.data.DayEntity
import app.wird.data.SessionEntity
import app.wird.data.SettingsEntity
import app.wird.data.WirdRepository
import app.wird.data.appDay
import app.wird.data.timesFor
import app.wird.domain.DayClock
import app.wird.domain.DayTimes
import app.wird.domain.Fmt
import app.wird.domain.Habit
import app.wird.domain.Ledger
import app.wird.domain.Mushaf
import app.wird.domain.Prayer
import app.wird.domain.ReadWindow
import app.wird.domain.Stats
import app.wird.notify.Reminder
import app.wird.notify.Reminders
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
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
    val days: Map<String, DayEntity> = emptyMap(),
    val sessions: List<SessionEntity> = emptyList(),
) {
    val todayKey: String get() = Fmt.key(today)
    val last: Int get() = settings.last
    val next: Int get() = Mushaf.nextPage(last)
    val finished: Boolean get() = last >= Mushaf.TOTAL
    val day: DayEntity get() = days[todayKey] ?: DayEntity(todayKey)
    val todaySessions: List<SessionEntity> get() = sessions.filter { it.day == todayKey }
    val friday: Boolean get() = DayClock.isFriday(today)
    val ledger: Ledger get() = Stats.ledger(days[todayKey], todaySessions)
    val isBlank: Boolean get() = last == 0 && sessions.isEmpty()

    fun ledgerOf(d: LocalDate): Ledger {
        val k = Fmt.key(d)
        return Stats.ledger(days[k], sessions.filter { it.day == k })
    }

    /** الأيام منذ بداية استخدام التطبيق. */
    val sinceStart: List<DayEntity>
        get() = days.values.filter { settings.startDay == null || it.key >= settings.startDay }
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
}

private const val MAX_BACKUP = 5 * 1024 * 1024

class WirdViewModel(app: Application) : AndroidViewModel(app), WirdActions {
    private val repo = WirdRepository.get(app)

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages

    /** نبضة كل عشرين ثانية لتحديث الساعة والوقت الحالي وبداية اليوم عند الفجر. */
    private val clock = flow {
        while (true) {
            emit(LocalDateTime.now())
            delay(20_000)
        }
    }

    val state: StateFlow<WirdState> = combine(repo.settings, repo.days, repo.sessions, clock) { s, days, sessions, now ->
        val times = s.timesFor(now.toLocalDate())
        WirdState(
            ready = true,
            now = now,
            settings = s,
            today = DayClock.appDay(now, times.fajr),
            times = times,
            window = DayClock.windowAt(now.hour * 60 + now.minute, times),
            days = days.associateBy { it.key },
            sessions = sessions,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WirdState())

    init {
        viewModelScope.launch { repo.ensureStarted() }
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
            val saved = repo.saveSession(todayKey(), slot.ordinal, withBaqara, toPage, Fmt.time(now.hour * 60 + now.minute))
            when {
                saved == null -> say("لم تسجّل شيئًا في هذه الجلسة")
                saved.toPage >= Mushaf.TOTAL && saved.pages > 0 -> say("أتممتَ الختمة، تقبّل الله منك")
                else -> say("حُفظت الجلسة. التالية من الصفحة ${Mushaf.nextPage(saved.toPage)}")
            }
        }
    }

    override fun undoLast() {
        viewModelScope.launch {
            val l = repo.undoLast(todayKey())
            say(if (l == null) "لا توجد جلسة للتراجع عنها" else "تراجعتَ عن آخر جلسة")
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
                    onSuccess = { "استُعيدت بياناتك" },
                    onFailure = { (it as? BackupException)?.message ?: "تعذّرت قراءة الملف" },
                ),
            )
            if (result.isSuccess) onRestored()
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
            if (on) say("سيصلك تنبيه ${r.title} ${if (r == Reminder.KAHF) "كل جمعة" else "كل يوم"} الساعة ${Fmt.time(at)}")
        }
    }

    private suspend fun onRestored() {
        Reminders.schedule(getApplication(), repo.currentSettings())
    }
}
