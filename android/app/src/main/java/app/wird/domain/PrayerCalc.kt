package app.wird.domain

import com.batoulapps.adhan.CalculationMethod
import com.batoulapps.adhan.Coordinates
import com.batoulapps.adhan.Madhab
import com.batoulapps.adhan.PrayerTimes
import com.batoulapps.adhan.data.DateComponents
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date

/**
 * حساب المواقيت تلقائيًا لمدينة خان يونس بمكتبة adhan،
 * بطريقة الهيئة المصرية العامة للمساحة والمذهب الشافعي في العصر.
 */
object PrayerCalc {
    private val CITY = Coordinates(31.3462, 34.3061)
    const val CITY_NAME = "خان يونس"

    // ذاكرة صغيرة: الحساب نفسه يتكرر مع كل نبضة ساعة، والنتيجة لا تتغير إلا بتغير اليوم أو المنطقة الزمنية
    private val cache = object : LinkedHashMap<Pair<LocalDate, ZoneId>, DayTimes>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Pair<LocalDate, ZoneId>, DayTimes>?) = size > 8
    }

    fun forDate(date: LocalDate, zone: ZoneId = ZoneId.systemDefault()): DayTimes =
        synchronized(cache) { cache.getOrPut(date to zone) { compute(date, zone) } }

    private fun compute(date: LocalDate, zone: ZoneId): DayTimes {
        val params = CalculationMethod.EGYPTIAN.parameters.apply { madhab = Madhab.SHAFI }
        val pt = PrayerTimes(CITY, DateComponents(date.year, date.monthValue, date.dayOfMonth), params)
        fun m(d: Date): Int = d.toInstant().atZone(zone).let { it.hour * 60 + it.minute }
        return DayTimes(
            fajr = m(pt.fajr),
            sunrise = m(pt.sunrise),
            dhuhr = m(pt.dhuhr),
            asr = m(pt.asr),
            maghrib = m(pt.maghrib),
            isha = m(pt.isha),
        )
    }
}
