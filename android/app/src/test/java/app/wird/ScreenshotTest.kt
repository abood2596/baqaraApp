package app.wird

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import app.wird.data.DayEntity
import app.wird.data.SessionEntity
import app.wird.data.SettingsEntity
import app.wird.domain.DayClock
import app.wird.domain.Fmt
import app.wird.domain.Habit
import app.wird.domain.Prayer
import app.wird.domain.PrayerCalc
import app.wird.domain.ReadWindow
import app.wird.notify.Reminder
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
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * لقطات شاشة لكل الشاشات في الوضعين الفاتح والداكن، تُحفظ في build/screenshots
 * لمراجعة التصميم دون جهاز.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-hdpi")
class ScreenshotTest(private val name: String, private val dark: Boolean, private val tall: Boolean) {

    @get:Rule
    val rule = createComposeRule()

    @Test
    fun capture() {
        val state = sampleState(blank = name == "empty")
        if (tall) RuntimeEnvironment.setQualifiers("+h1900dp")
        rule.setContent {
            WirdTheme(dark = dark) {
                WirdContent(
                    state = state,
                    messages = emptyFlow(),
                    vm = NoActions,
                    startTab = when (name) {
                        "khatma" -> Tab.KHATMA
                        "ledger" -> Tab.LEDGER
                        "trace" -> Tab.TRACE
                        "settings" -> Tab.SETTINGS
                        else -> Tab.TODAY
                    },
                    startShield = name == "shield",
                    startSheet = name == "session",
                    glass = false,
                )
            }
        }
        rule.waitForIdle()
        val bmp = rule.onRoot().captureToImage().asAndroidBitmap()
        val dir = File("build/screenshots").apply { mkdirs() }
        File(dir, "$name-${if (dark) "dark" else "light"}${if (tall) "-full" else ""}.png").outputStream().use {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}-dark={1}-tall={2}")
        fun params(): List<Array<Any>> =
            listOf("today", "empty", "session", "khatma", "ledger", "trace", "shield", "settings")
                .flatMap { listOf(arrayOf<Any>(it, false, false), arrayOf<Any>(it, true, false)) } +
                listOf("today", "khatma", "ledger", "trace", "settings").map { arrayOf<Any>(it, false, true) }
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
}

/** بيانات تجريبية: يوم جمعة بعد العصر، مع أسبوعين من السجل. */
private fun sampleState(blank: Boolean): WirdState {
    val now = LocalDateTime.of(2026, 12, 11, 15, 10)
    val times = PrayerCalc.forDate(now.toLocalDate(), ZoneId.of("Asia/Gaza"))
    val today = DayClock.appDay(now, times.fajr)
    val window = DayClock.windowAt(now.hour * 60 + now.minute, times)
    if (blank) {
        return WirdState(
            ready = true, now = now, settings = SettingsEntity(startDay = Fmt.key(today), mulkOn = true),
            today = today, times = times, window = window,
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
        days = days.associateBy { it.key },
        sessions = sessions,
    )
}
