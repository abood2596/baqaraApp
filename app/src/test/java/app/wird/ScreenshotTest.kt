package app.wird

import android.graphics.Bitmap
import android.net.Uri
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import app.wird.data.DayEntity
import app.wird.data.DhikrSettings
import app.wird.data.SessionEntity
import app.wird.data.SettingsEntity
import app.wird.data.SnapshotInfo
import app.wird.data.SnapshotKind
import app.wird.domain.DayClock
import app.wird.domain.Dhikr
import app.wird.domain.Fmt
import app.wird.domain.Habit
import app.wird.domain.PacePhase
import app.wird.domain.PaceSession
import app.wird.domain.PaceStop
import app.wird.domain.Prayer
import app.wird.domain.PrayerCalc
import app.wird.domain.ReadWindow
import app.wird.notify.Reminder
import app.wird.pace.PaceStore
import app.wird.ui.Tab
import app.wird.ui.WirdActions
import app.wird.ui.WirdContent
import app.wird.ui.WirdState
import app.wird.ui.theme.WirdTheme
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * لقطات شاشة لكل الشاشات في الوضعين الفاتح والداكن، تُحفظ في build/screenshots
 * لمراجعة التصميم دون جهاز.
 */
abstract class ScreenshotBase(private val name: String, private val dark: Boolean, private val suffix: String) {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun capture() {
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Asia/Gaza"))
        val state = sampleState(blank = name == "empty" || name == "first-reports").let {
            if (name == "dhikr" || name == "shield" || name == "today" || name.startsWith("today-") || name.startsWith("isg") || name.startsWith("pace")) isgSample(it, name) else it
        }.let { st ->
            when (name) {
                "today-night" -> st.copy(
                    now = st.now.withHour(20).withMinute(10), part = app.wird.domain.DayPart.ISHA,
                    window = ReadWindow.NIGHT, nextPrayer = Prayer.FAJR to 540,
                )
                "today-done" -> finished(st)
                else -> st
            }
        }.let { st ->
            // دفتر فيه ست قراءات سابقة، وقراءة اليوم دفعتان من ثلاث
            if (name in setOf("reading-done", "today-reading", "times")) st.copy(acts = readingSample(st.today, name == "reading-done"))
            else if (name.startsWith("book")) bookSample(isgSample(st, name), heavy = name == "book-heavy") else st
        }
        app.wird.ui.screens.sittingStart = if (name == "book-sitting") state.acts.last { it.kind == "isg" && it.trust == "measured" } else null
        app.wird.ui.screens.dayOpenStart = when (name) {
            "book-open-read" -> state.acts.last { it.kind == "baqara" && it.closed }.startAt
            "book-open-isg" -> state.acts.last { it.kind == "isg" && it.trust == "measured" && it.day != state.todayKey }.startAt
            "book-open-paced" -> state.acts.last { it.kind == "isg" && it.trust == "paced" && it.day != state.todayKey }.startAt
            else -> null
        }
        // جمل اليوم تبدأ من جديد في كل لقطة
        rule.activity.getSharedPreferences("wird_ui", android.content.Context.MODE_PRIVATE).edit().remove("insights_said").commit()
        if (name.startsWith("book")) app.wird.ui.screens.MushafPrefs.saveBaqara(rule.activity, 37)
        app.wird.ui.screens.paperStart = if (name == "paper-run") app.wird.data.PaperClock(1_797_940_000_000, 1_334_000) else null
        // جلسة «بلا لمس» في كل حالاتها
        app.wird.ui.screens.paceStartMeasuring = name == "pace-measure"
        val pace = PaceSession(day = state.todayKey, slot = 2, count = 240, goal = 350, perMinute = 47.6, seconds = 302)
        PaceStore.set(
            rule.activity,
            when (name) {
                "pace-run" -> pace.copy(phase = PacePhase.RUNNING)
                "pace-call" -> pace.copy(phase = PacePhase.PAUSED, stop = PaceStop.CALL)
                "pace-done" -> pace.copy(phase = PacePhase.DONE, count = 350, seconds = 441, stop = PaceStop.GOAL)
                "pace-filled" -> pace.copy(phase = PacePhase.RUNNING, muted = true, count = 604, goal = 1_000, filled = 312)
                "pace-missed" -> pace.copy(phase = PacePhase.RUNNING, count = 55, goal = 1_000, missed = 428, missedSec = 540)
                "pace-killed" -> pace.copy(phase = PacePhase.DONE, count = 55, goal = 1_000, seconds = 69, stop = PaceStop.KILLED, missed = 428, missedSec = 540)
                "strip-run" -> pace.copy(phase = PacePhase.RUNNING, muted = true)
                "strip-done" -> pace.copy(phase = PacePhase.DONE, count = 350, seconds = 441, stop = PaceStop.GOAL)
                "pace-over" -> pace.copy(phase = PacePhase.RUNNING, count = 412, stopAtGoal = false)
                else -> PaceSession()
            },
        )
        app.wird.data.MushafFonts.allowNetwork = false
        // خطوط صفحات للمراجعة، إن وفّرها سير اللقطات
        System.getenv("MUSHAF_FONTS")?.let { java.io.File(it) }?.listFiles()?.forEach { f ->
            f.copyTo(app.wird.data.MushafFonts.file(rule.activity, f.nameWithoutExtension.removePrefix("p").toInt()), overwrite = true)
        }
        // شكل صفحة المصحف للقطات المقارنة
        rule.activity.getSharedPreferences("wird_ui", android.content.Context.MODE_PRIVATE).edit()
            .putString("page_style", if (name == "mushaf-framed") "framed" else "open").commit()
        app.wird.ui.screens.readerChromeOnOpen = name !in setOf("mushaf", "mushaf-open", "mushaf-framed")
        app.wird.ui.screens.readerStartSheet = when (name) {
            "mushaf-library" -> "more"
            "reading-done" -> "baqara"
            else -> null
        }
        if (name == "mushaf-loading") {
            // نثبّت لحظة التنزيل: التقدّم عند منتصفه تقريبًا والساعة متوقفة
            rule.mainClock.autoAdvance = false
            app.wird.data.MushafFonts.progress.value = mapOf(3 to 0.42f)
        }
        if (name == "first-reports") app.wird.ui.screens.OnboardPrefs.finish(rule.activity)
        rule.setContent {
            WirdTheme(dark = dark) {
                WirdContent(
                    state = state,
                    messages = emptyFlow(),
                    vm = NoActions,
                    startTab = when (name) {
                        "khatma" -> Tab.KHATMA
                        "ledger", "trace", "times", "book-athar" -> Tab.TRACE
                        "dhikr", "book-dhikr", "isg-counter", "isg-reports", "isg-log", "isg-speed" -> Tab.DHIKR
                        "pace-setup", "pace-tests", "pace-first", "pace-measure", "pace-run", "pace-call", "pace-done", "pace-over", "pace-filled", "pace-missed", "pace-killed", "strip-run", "first-reports" -> Tab.DHIKR
                        "strip-done" -> Tab.TRACE
                        "settings" -> Tab.SETTINGS
                        else -> Tab.TODAY
                    },
                    startLedger = name == "ledger",
                    startShield = name == "shield",
                    startSheet = name == "session",
                    startIsg = when (name) {
                        "isg-counter" -> "counter:0"
                        "isg-reports", "first-reports" -> "reports"
                        "isg-log" -> "log"
                        "isg-speed", "book-speed" -> "speed"
                        "book-log" -> "log"
                        "book-pace" -> "pace:3"
                        "book-sitting" -> "counter:2"
                        else -> if (name.startsWith("pace")) "pace:2" else null
                    },
                    startMushaf = when (name) {
                        "mushaf" -> 2
                        "mushaf-mid" -> 250
                        "mushaf-baqara" -> 20
                        "mushaf-open", "mushaf-framed", "mushaf-library" -> 250
                        "mushaf-loading" -> 3
                        "reading-done" -> 49
                        else -> null
                    },
                    startBaqara = name == "mushaf-baqara" || name == "reading-done",
                    startPaper = name == "paper" || name == "paper-run",
                    startDay = when (name) {
                        "book-day" -> state.today
                        "book-yesterday", "book-open-read", "book-open-isg", "book-open-paced" -> state.today.minusDays(1)
                        "book-old" -> state.today.minusDays(12)
                        else -> null
                    },
                    glass = false,
                    news = name == "news",
                )
            }
        }
        if (name == "mushaf-loading") rule.mainClock.advanceTimeBy(800) else rule.waitForIdle()
        // captureToImage ينتظر رسمًا بالعتاد لا يحدث في Robolectric، فنرسم العرض مباشرة
        val view = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bmp))
        val dir = File("build/screenshots").apply { mkdirs() }
        File(dir, "$name-${if (dark) "dark" else "light"}$suffix.png").outputStream().use {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}

/** لقطات بحجم هاتف عادي، في الوضعين. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h873dp-hdpi")
class ScreenshotTest(name: String, dark: Boolean) : ScreenshotBase(name, dark, "") {
    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}-dark={1}")
        fun params(): List<Array<Any>> =
            listOf("today", "today-night", "today-done", "book-today", "book-heavy", "book-athar", "book-day", "book-yesterday", "book-open-read", "book-open-isg", "book-sitting", "empty", "session", "khatma", "dhikr", "isg-counter", "isg-reports", "isg-speed", "pace-setup", "pace-tests", "pace-first", "pace-measure", "pace-run", "pace-call", "pace-done", "pace-over", "pace-filled", "pace-missed", "pace-killed", "strip-run", "strip-done", "first-reports", "news", "reading-done", "paper", "paper-run", "ledger", "trace", "shield", "settings", "mushaf", "mushaf-mid", "mushaf-baqara", "mushaf-open", "mushaf-framed", "mushaf-loading", "mushaf-library")
                .flatMap { listOf(arrayOf<Any>(it, false), arrayOf<Any>(it, true)) }
    }
}

/** لقطات بطول كبير لرؤية الشاشة كاملة دون تمرير. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h2700dp-hdpi")
class FullScreenshotTest(name: String) : ScreenshotBase(name, false, "-full") {
    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun params(): List<Array<Any>> =
            listOf("today", "today-night", "book-today", "book-athar", "book-day", "book-yesterday", "book-open-read", "book-open-isg", "book-open-paced", "book-old", "book-dhikr", "book-log", "book-speed", "book-pace", "book-sitting", "today-reading", "reading-done", "times", "khatma", "dhikr", "isg-reports", "isg-log", "pace-setup", "ledger", "trace", "settings").map { arrayOf<Any>(it) }
    }
}

private object NoActions : WirdActions {
    override fun toggleHabit(h: Habit) {}
    override fun saveSession(slot: ReadWindow, withBaqara: Boolean, toPage: Int) {}
    override fun undoLast() {}
    override fun setLastPage(p: Int) {}
    override fun newKhatma() {}
    override fun setAutoTimes(auto: Boolean) {}
    override fun setPrayerTime(p: Prayer, minutes: Int) {}
    override fun exportBackup(uri: Uri) {}
    override fun importBackup(uri: Uri) {}
    override fun setReminder(r: Reminder, on: Boolean, at: Int) {}
    override fun toast(msg: String) {}
    override fun toggleHabitOn(day: java.time.LocalDate, h: Habit) {}
    override fun restoreSnapshot(name: String) {}
    override fun editDay(day: java.time.LocalDate, baqara: Int, habits: Set<Habit>) {}
    override fun addDhikr(item: String, delta: Int) {}
    override fun setDhikr(item: String, count: Int) {}
    override fun setDhikrSettings(s: DhikrSettings) {}
    override fun isgTap(slot: Int?, delta: Int) {}
    override fun isgSetToday(count: Int) {}
    override fun isgAddSeconds(seconds: Int) {}
    override fun isgSettings(s: app.wird.domain.IsgSettings) {}
    override fun isgNote(day: String, text: String) {}
    override fun isgAddTest(t: app.wird.domain.SpeedTest) {}
    override fun isgDeleteTest(index: Int) {}
}

/** بيانات تجريبية: يوم جمعة بعد العصر، مع أسبوعين من السجل. */
private fun sampleState(blank: Boolean): WirdState {
    val now = LocalDateTime.of(2026, 12, 11, 15, 10)
    val times = PrayerCalc.forDate(now.toLocalDate(), ZoneId.of("Asia/Gaza"))
    val today = DayClock.appDay(now, times.fajr)
    val window = DayClock.windowAt(now.hour * 60 + now.minute, times)
    val part = app.wird.domain.DayPart.at(now.hour * 60 + now.minute, times)
    val nextPrayer = DayClock.nextPrayer(
        now.hour * 60 + now.minute, times, PrayerCalc.forDate(now.toLocalDate().plusDays(1), ZoneId.of("Asia/Gaza")),
    )
    if (blank) {
        return WirdState(
            ready = true, now = now, settings = SettingsEntity(startDay = Fmt.key(today), mulkOn = true),
            today = today, times = times, window = window, part = part, nextPrayer = nextPrayer,
        )
    }
    val days = mutableListOf<DayEntity>()
    val sessions = mutableListOf<SessionEntity>()
    var page = 0
    for (i in 13 downTo 0) {
        val d = today.minusDays(i.toLong())
        val k = Fmt.key(d)
        val b = listOf(1, 2, 1, 0, 1, 3, 2, 1, 1, 2, 0, 1, 2, 2)[13 - i]
        days += DayEntity(
            k, baqara = b, fajr = i % 4 != 2, duha = i % 3 != 0, isha = i % 5 != 1,
            qiyam = i % 2 == 0 && i != 0, mulk = i != 3, kahf = d.dayOfWeek.value == 5 && i != 0,
        )
        val n = if (i == 0) 9 else 14 + (i % 4) * 3
        sessions += SessionEntity(day = k, slot = 0, baqara = b > 0, fromPage = page + 1, toPage = page + n, at = "05:20")
        page += n
    }
    val settings = SettingsEntity(lastPage = page, startDay = Fmt.key(today.minusDays(13)), duhaOn = true, mulkOn = true, kahfOn = true)
    return WirdState(
        ready = true,
        now = now,
        settings = settings,
        today = today,
        times = times,
        window = window,
        part = part,
        nextPrayer = nextPrayer,
        days = days.associateBy { it.key },
        sessions = sessions,
        snapshots = listOf(
            SnapshotInfo("auto-20261211-051500.json", SnapshotKind.DAILY, now.withHour(5).withMinute(15), 4096),
            SnapshotInfo("auto-20261210-213000.json", SnapshotKind.DAILY, now.minusDays(1).withHour(21).withMinute(30), 4000),
        ),
    )
}

/** يوم تمّ: الجلسات السبع كاملة، والبقرة مقروءة. */
private fun finished(st: WirdState): WirdState {
    val plan = st.isgSettings.slots
    val row = mapOf(app.wird.domain.Istighfar.TOTAL to plan.sum()) +
        plan.mapIndexed { i, n -> app.wird.domain.Istighfar.slotKey(i) to n }
    val today = st.days.getValue(st.todayKey).copy(baqara = 1)
    return st.copy(
        dhikr = st.dhikr + (st.todayKey to row), days = st.days + (st.todayKey to today),
        now = st.now.withHour(22).withMinute(30), part = app.wird.domain.DayPart.NIGHT, window = ReadWindow.NIGHT,
    )
}

/** أسبوعان من الاستغفار بنظام الـ 5,000، واليوم في منتصف ورده. */
private fun isgSample(st: WirdState, shot: String): WirdState {
    val rows = mutableMapOf<String, Map<String, Int>>()
    for (i in 13 downTo 1) {
        val k = Fmt.key(st.today.minusDays(i.toLong()))
        val n = listOf(5_000, 5_200, 3_100, 5_000, 0, 4_800, 5_000, 5_000, 5_300, 2_000, 5_000, 5_000, 5_100)[13 - i]
        if (n > 0) rows[k] = mapOf(app.wird.domain.Istighfar.TOTAL to n, app.wird.domain.Istighfar.SECONDS to n * 60 / 59)
    }
    rows[Fmt.key(st.today)] = mapOf(
        app.wird.domain.Istighfar.TOTAL to 2_150,
        app.wird.domain.Istighfar.slotKey(0) to 1_000,
        app.wird.domain.Istighfar.slotKey(1) to 500,
        app.wird.domain.Istighfar.slotKey(2) to 650,
        app.wird.domain.Istighfar.SECONDS to 2_200,
        app.wird.domain.Istighfar.PACED to 300,
        "t1" to 1,
    )
    return st.copy(
        dhikr = rows,
        isg = app.wird.domain.IsgData(
            settings = app.wird.domain.IsgSettings(start = Fmt.key(st.today.minusDays(13))),
            notes = mapOf(Fmt.key(st.today.minusDays(1)) to "اليوم كان هادئًا"),
            tests = if (shot == "pace-first") emptyList() else listOf(
                app.wird.domain.SpeedTest("2026-12-10T15:00:00", 60, 63_260),
                app.wird.domain.SpeedTest("2026-12-10T15:05:00", 62, 60_700),
            ),
            pace = app.wird.domain.PaceSettings(
                measure = if (shot !in setOf("pace-first", "pace-tests")) app.wird.domain.PaceMeasure("2026-12-10T16:00:00", listOf(46.2, 47.6, 49.1)) else null,
            ),
        ),
    )
}

/** ست قراءات كاملة سابقة، وقراءة اليوم على دفعتين (وثالثة تكملها إن كانت [whole]). */
internal fun readingSample(today: java.time.LocalDate, whole: Boolean): List<app.wird.data.ActEntity> {
    fun part(day: java.time.LocalDate, run: Long, start: Long, pages: IntRange, sec: Int, closed: Boolean, stops: String = "") = app.wird.data.ActEntity(
        day = Fmt.key(day), kind = "baqara", startAt = start, endAt = start + 60_000,
        activeSec = pages.sumOf { sec + (it * 7) % 13 - 6 }, amount = pages.count(), fromPage = pages.first, toPage = pages.last,
        trust = "measured", runId = run, closed = closed, at = if (closed) "15:00" else "",
        marks = app.wird.domain.Marks.pages(pages.associateWith { sec + (it * 7) % 13 - 6 }), stops = stops,
    )
    val old = listOf(58, 62, 55, 57, 61, 60).mapIndexed { i, m ->
        part(today.minusDays(6L - i), 1_000L + i, 1_000L + i, 2..49, m * 60 / 48, true)
    }
    val now = listOf(part(today, 9_000, 9_000, 2..21, 60, false), part(today, 9_000, 9_500, 22..36, 64, false, stops = "30:420"))
    return old + now + if (whole) listOf(part(today, 9_000, 9_900, 37..49, 64, false)) else emptyList()
}
