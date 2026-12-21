package app.wird.domain

import app.wird.data.DayEntity
import app.wird.data.SessionEntity
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.max
import kotlin.math.roundToInt

/** حساب صفحات يوم واحد. */
data class Ledger(
    val baqaraCount: Int,
    val khatmaPages: Int,
    val sessions: Int,
    val kahf: Boolean,
    val mulk: Boolean,
) {
    val baqaraPages: Int get() = baqaraCount * Mushaf.BAQARA
    val kahfPages: Int get() = if (kahf) Mushaf.KAHF else 0
    val mulkPages: Int get() = if (mulk) Mushaf.MULK else 0
    val total: Int get() = baqaraPages + khatmaPages + kahfPages + mulkPages
}

data class Rate(val perDay: Int, val estimate: Boolean)

/** ختمة أتممتها: من يوم أول جلسة فيها إلى يوم الجلسة التي بلغت آخر المصحف. */
data class KhatmaRun(val start: String, val end: String, val days: Int)

object Stats {
    /**
     * الختمات المكتملة، مستنتجة من الجلسات نفسها: كل جلسة بلغت الصفحة 604 تُنهي ختمة،
     * والختمة تبدأ بأول جلسة ختمة بعد التي قبلها. لا يحتاج تخزينًا جديدًا.
     */
    fun khatmas(sessions: List<SessionEntity>): List<KhatmaRun> {
        val runs = mutableListOf<KhatmaRun>()
        var start: String? = null
        sessions.filter { it.pages > 0 }.sortedWith(compareBy({ it.day }, { it.at }, { it.id })).forEach { s ->
            if (start == null) start = s.day
            if (s.toPage >= Mushaf.TOTAL) {
                val a = start!!
                val n = runCatching {
                    java.time.temporal.ChronoUnit.DAYS.between(java.time.LocalDate.parse(a), java.time.LocalDate.parse(s.day)).toInt() + 1
                }.getOrDefault(1)
                runs += KhatmaRun(a, s.day, n)
                start = null
            }
        }
        return runs
    }

    fun ledger(day: DayEntity?, sessions: List<SessionEntity>): Ledger = Ledger(
        baqaraCount = day?.baqara ?: 0,
        khatmaPages = sessions.sumOf { it.pages },
        sessions = sessions.size,
        kahf = day?.kahf == true,
        mulk = day?.mulk == true,
    )

    /** عدد الأيام المتتالية التي قُرئت فيها البقرة، ولا ينقطع العدّ إن لم تُقرأ اليوم بعد. */
    fun streak(days: Map<String, DayEntity>, today: LocalDate): Int {
        fun read(d: LocalDate) = (days[Fmt.key(d)]?.baqara ?: 0) > 0
        var d = today
        if (!read(d)) d = d.minusDays(1)
        var n = 0
        while (read(d)) {
            n++
            d = d.minusDays(1)
        }
        return n
    }

    /** متوسط صفحات الختمة يوميًا منذ أول جلسة؛ تقديري (20) قبل وجود جلسات. */
    fun rate(sessions: List<SessionEntity>, today: LocalDate): Rate {
        val withPages = sessions.filter { it.pages > 0 }
        val first = withPages.mapNotNull { Fmt.parseKey(it.day) }.minOrNull()
            ?: return Rate(20, true)
        val span = max(1L, ChronoUnit.DAYS.between(first, today) + 1).toInt()
        val pages = withPages.sumOf { it.pages }
        return Rate(max(1, (pages.toDouble() / span).roundToInt()), span < 3)
    }

    fun daysToFinish(last: Int, rate: Rate): Int {
        val left = Mushaf.TOTAL - last
        return if (left <= 0) 0 else (left + rate.perDay - 1) / rate.perDay
    }

    /** أطول سلسلة أيام متتالية قُرئت فيها البقرة في كل السجل. */
    fun bestStreak(days: Map<String, DayEntity>): Int {
        val read = days.values.filter { it.baqara > 0 }.mapNotNull { Fmt.parseKey(it.key) }.sorted()
        var best = 0
        var cur = 0
        var prev: LocalDate? = null
        for (d in read) {
            cur = if (prev != null && prev.plusDays(1) == d) cur + 1 else 1
            if (cur > best) best = cur
            prev = d
        }
        return best
    }

    /** مجموع مرات قراءة البقرة في آخر n يوم تنتهي باليوم الحالي. */
    fun baqaraIn(days: Map<String, DayEntity>, today: LocalDate, n: Int): Int =
        lastDays(today, n).sumOf { days[Fmt.key(it)]?.baqara ?: 0 }

    /** آخر n يوم تنتهي باليوم الحالي، من الأقدم إلى الأحدث. */
    fun lastDays(today: LocalDate, n: Int): List<LocalDate> =
        (n - 1 downTo 0).map { today.minusDays(it.toLong()) }
}
