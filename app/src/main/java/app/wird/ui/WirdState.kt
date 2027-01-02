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
import app.wird.data.ActEntity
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
import app.wird.domain.PaceSession
import app.wird.domain.PaceSettings
import app.wird.domain.Prayer
import app.wird.domain.ReadWindow
import app.wird.domain.Reading
import app.wird.domain.Readings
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
    /** اسم الوقت الآن كما يقوله الناس (الضحى، العصر…)، من المواقيت نفسها. */
    val part: DayPart = DayPart.FAJR,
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
    /** دفتر الجلسات: كل جلسة لها وقت، الأقدم أولًا. */
    val acts: List<ActEntity> = emptyList(),
) {
    /** قراءات البقرة بأوقاتها، الأقدم أولًا. */
    val readings: List<Reading> by lazy { Readings.all(acts) }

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
    /** يكتب نسخة في المجلد الخارجي الآن، ثم ينادي [then]. */
    fun backupOutside(then: () -> Unit = {}) {}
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
    /** يحفظ ما تراكم من الاستغفار في الذاكرة فورًا (عند إغلاق العدّاد أو الخروج). */
    fun isgFlush() {}
    /** تصحيح عدد اليوم يدويًا. */
    fun isgSetToday(count: Int)
    /** وقت الذكر المستغرق في العدّاد، يُضاف لليوم. */
    fun isgAddSeconds(seconds: Int)
    fun isgSettings(s: IsgSettings)
    fun isgNote(day: String, text: String)
    fun isgAddTest(t: SpeedTest)
    fun isgDeleteTest(index: Int)
    /** إعدادات «بلا لمس»: القياس والسرعة والأصوات. */
    fun isgPace(p: PaceSettings) {}
    /** يحفظ جلسة «بلا لمس» منتهية بعدد راجعه صاحبها. */
    fun isgSavePaced(s: PaceSession, count: Int) {}

    /** يحفظ جلسة في دفتر الجلسات، أو يحدّثها ببدايتها نفسها. */
    fun saveAct(a: ActEntity) {}
    /** أتمّ البقرة: تُسجَّل في يومها، وتُغلق القراءة [runId]. [keepStops] الوقفات الطويلة كانت تدبّرًا. */
    fun finishBaqara(slot: ReadWindow, runId: Long, keepStops: Boolean) {}
    /** يسجّل ما قرأه من المصحف جلسةً في الختمة، مع وقتها. */
    fun saveKhatma(slot: ReadWindow, toPage: Int, a: ActEntity) {}
    /** يحذف جلسة من الدفتر. الاستغفار ينقص من يومه، والقراءة يُحذف وقتها ويبقى عددها. */
    fun deleteAct(a: ActEntity) {}
    /** يصحّح عدد جلسة استغفار محفوظة، فيتعدّل يومها معها. */
    fun fixAct(a: ActEntity, count: Int) {}
}
