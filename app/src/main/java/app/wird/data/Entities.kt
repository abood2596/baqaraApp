package app.wird.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import app.wird.domain.DayTimes
import app.wird.domain.Habit
import app.wird.domain.Mushaf
import app.wird.domain.Prayer

/** يوم واحد في التطبيق (يبدأ عند الفجر). المفتاح بصيغة 2026-01-31. */
@Entity(tableName = "day")
data class DayEntity(
    @PrimaryKey val key: String,
    val baqara: Int = 0,
    val fajr: Boolean = false,
    val duha: Boolean = false,
    val isha: Boolean = false,
    val qiyam: Boolean = false,
    val mulk: Boolean = false,
    val kahf: Boolean = false,
) {
    fun has(h: Habit): Boolean = when (h) {
        Habit.FAJR -> fajr
        Habit.DUHA -> duha
        Habit.ISHA -> isha
        Habit.QIYAM -> qiyam
        Habit.MULK -> mulk
        Habit.KAHF -> kahf
    }

    fun with(h: Habit, on: Boolean): DayEntity = when (h) {
        Habit.FAJR -> copy(fajr = on)
        Habit.DUHA -> copy(duha = on)
        Habit.ISHA -> copy(isha = on)
        Habit.QIYAM -> copy(qiyam = on)
        Habit.MULK -> copy(mulk = on)
        Habit.KAHF -> copy(kahf = on)
    }

    val isEmpty: Boolean get() = baqara == 0 && Habit.entries.none { has(it) }
}

/** جلسة قراءة: قراءة البقرة (اختياريًا) ثم صفحات من الختمة من from إلى to. */
@Entity(tableName = "session", indices = [Index("day")])
data class SessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val day: String,
    val slot: Int,
    val baqara: Boolean,
    val fromPage: Int,
    val toPage: Int,
    val at: String,
) {
    /** صفحات الختمة في هذه الجلسة (صفر إن كانت للبقرة وحدها). */
    val pages: Int get() = if (toPage >= fromPage) toPage - fromPage + 1 else 0
}

/**
 * ذكر يوم واحد: عدد ما قيل من ذكر معيّن في يوم من أيام التطبيق.
 * البند «تمّ» يُحفظ بعدده المطلوب، والاستغفار بعدد ما قيل منه.
 */
@Entity(tableName = "dhikr", primaryKeys = ["day", "item"])
data class DhikrEntity(
    val day: String,
    val item: String,
    val count: Int,
)

/** صف واحد للإعدادات. */
@Entity(tableName = "settings")
data class SettingsEntity(
    @PrimaryKey val id: Int = 1,
    val lastPage: Int = 0,
    val startDay: String? = null,
    val autoTimes: Boolean = true,
    val fajr: Int = 4 * 60 + 55,
    val dhuhr: Int = 11 * 60 + 35,
    val asr: Int = 14 * 60 + 20,
    val maghrib: Int = 16 * 60 + 40,
    val isha: Int = 18 * 60,
    val duhaOn: Boolean = false,
    val duhaAt: Int = 9 * 60,
    val mulkOn: Boolean = false,
    val mulkAt: Int = 22 * 60,
    val kahfOn: Boolean = false,
    val kahfAt: Int = 10 * 60,
) {
    val last: Int get() = lastPage.coerceIn(0, Mushaf.TOTAL)

    /** المواقيت اليدوية؛ الشروق تقديري (قبل الظهر بست ساعات تقريبًا) ولا يظهر إلا في التلقائي. */
    fun manualTimes(): DayTimes = DayTimes(fajr, fajr + 80, dhuhr, asr, maghrib, isha)

    fun withTime(p: Prayer, minutes: Int): SettingsEntity = when (p) {
        Prayer.FAJR -> copy(fajr = minutes)
        Prayer.DHUHR -> copy(dhuhr = minutes)
        Prayer.ASR -> copy(asr = minutes)
        Prayer.MAGHRIB -> copy(maghrib = minutes)
        Prayer.ISHA -> copy(isha = minutes)
    }

    fun withTimes(t: DayTimes): SettingsEntity =
        copy(fajr = t.fajr, dhuhr = t.dhuhr, asr = t.asr, maghrib = t.maghrib, isha = t.isha)
}
