package app.wird.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime

/** مواقيت يوم واحد بالدقائق منذ منتصف الليل. */
data class DayTimes(
    val fajr: Int,
    val sunrise: Int,
    val dhuhr: Int,
    val asr: Int,
    val maghrib: Int,
    val isha: Int,
) {
    fun of(prayer: Prayer): Int = when (prayer) {
        Prayer.FAJR -> fajr
        Prayer.DHUHR -> dhuhr
        Prayer.ASR -> asr
        Prayer.MAGHRIB -> maghrib
        Prayer.ISHA -> isha
    }

    fun with(prayer: Prayer, minutes: Int): DayTimes = when (prayer) {
        Prayer.FAJR -> copy(fajr = minutes)
        Prayer.DHUHR -> copy(dhuhr = minutes)
        Prayer.ASR -> copy(asr = minutes)
        Prayer.MAGHRIB -> copy(maghrib = minutes)
        Prayer.ISHA -> copy(isha = minutes)
    }
}

enum class Prayer(val key: String, val title: String) {
    FAJR("fajr", "الفجر"),
    DHUHR("dhuhr", "الظهر"),
    ASR("asr", "العصر"),
    MAGHRIB("maghrib", "المغرب"),
    ISHA("isha", "العشاء"),
}

/** أوقات القراءة في اليوم: من كل صلاة إلى التي بعدها، ثم الليل. */
enum class ReadWindow(val title: String, val short: String) {
    FAJR("من الفجر إلى الظهر", "فجر"),
    DHUHR("من الظهر إلى العصر", "ظهر"),
    ASR("من العصر إلى المغرب", "عصر"),
    MAGHRIB("من المغرب إلى العشاء", "مغرب"),
    NIGHT("الليل", "ليل");

    companion object {
        fun at(index: Int): ReadWindow = entries.getOrElse(index) { NIGHT }
    }
}

/**
 * أجزاء اليوم كما يعرفها التطبيق كله، بالأسماء التي يقولها الناس:
 * هي نفسها حدود جلسات الاستغفار، فلا يقول التطبيق «فجر» في مكان و«الضحى» في آخر.
 */
enum class DayPart(
    val title: String,
    /** وقت القراءة الذي يقع فيه، وفترة العهد، وجلسة الاستغفار: تقسيم واحد لليوم كله. */
    val window: ReadWindow,
    val period: AhdPeriod,
    val slot: Int,
) {
    LATE_NIGHT("آخر الليل", ReadWindow.NIGHT, AhdPeriod.NIGHT, 6),
    FAJR("الفجر", ReadWindow.FAJR, AhdPeriod.DAWN, 0),
    SUNRISE("الشروق", ReadWindow.FAJR, AhdPeriod.DAY, 0),
    DUHA("الضحى", ReadWindow.FAJR, AhdPeriod.DAY, 1),
    DHUHR("الظهر", ReadWindow.DHUHR, AhdPeriod.DAY, 2),
    ASR("العصر", ReadWindow.ASR, AhdPeriod.EVENING, 3),
    MAGHRIB("المغرب", ReadWindow.MAGHRIB, AhdPeriod.EVENING, 4),
    ISHA("العشاء", ReadWindow.NIGHT, AhdPeriod.NIGHT, 5),
    NIGHT("الليل", ReadWindow.NIGHT, AhdPeriod.NIGHT, 6);

    companion object {
        /** «الليل» يبدأ مع جلسة «قبل النوم» في الاستغفار: بعد العشاء بساعة ونصف، وليس قبل التاسعة والنصف. */
        fun nightStart(t: DayTimes): Int = maxOf(t.isha + 90, 21 * 60 + 30)

        fun at(minutes: Int, t: DayTimes): DayPart = when {
            minutes < t.fajr -> LATE_NIGHT
            minutes < t.sunrise -> FAJR
            minutes < t.sunrise + 15 -> SUNRISE
            minutes < t.dhuhr -> DUHA
            minutes < t.asr -> DHUHR
            minutes < t.maghrib -> ASR
            minutes < t.isha -> MAGHRIB
            minutes < nightStart(t) -> ISHA
            else -> NIGHT
        }
    }
}

object DayClock {
    /**
     * يبدأ اليوم في التطبيق عند الفجر: ما قبل الفجر من الليل يتبع اليوم السابق،
     * فقيام الليل بعد منتصف الليل يُحسب لليوم الذي قبله.
     */
    fun appDay(now: LocalDateTime, fajrMinutes: Int): LocalDate {
        val m = now.hour * 60 + now.minute
        val d = now.toLocalDate()
        return if (m < fajrMinutes) d.minusDays(1) else d
    }

    fun windowAt(minutes: Int, t: DayTimes): ReadWindow = DayPart.at(minutes, t).window

    fun isFriday(day: LocalDate): Boolean = day.dayOfWeek == DayOfWeek.FRIDAY

    /**
     * الصلاة القادمة وكم دقيقة بقيت عليها. بعد العشاء تكون الفجر القادمة من مواقيت الغد،
     * وبعد منتصف الليل من مواقيت اليوم نفسه.
     */
    fun nextPrayer(minutes: Int, today: DayTimes, tomorrow: DayTimes): Pair<Prayer, Int> {
        Prayer.entries.firstOrNull { today.of(it) > minutes }?.let { return it to today.of(it) - minutes }
        return Prayer.FAJR to (1440 - minutes + tomorrow.fajr)
    }
}

/** تنسيق ثابت بالأرقام الغربية في كل مكان، مهما كانت لغة الجهاز. */
object Fmt {
    private val DAYS = mapOf(
        DayOfWeek.SUNDAY to "الأحد", DayOfWeek.MONDAY to "الاثنين", DayOfWeek.TUESDAY to "الثلاثاء",
        DayOfWeek.WEDNESDAY to "الأربعاء", DayOfWeek.THURSDAY to "الخميس", DayOfWeek.FRIDAY to "الجمعة",
        DayOfWeek.SATURDAY to "السبت",
    )
    private val SHORT_DAYS = mapOf(
        DayOfWeek.SUNDAY to "أحد", DayOfWeek.MONDAY to "اثنين", DayOfWeek.TUESDAY to "ثلاثاء",
        DayOfWeek.WEDNESDAY to "أربعاء", DayOfWeek.THURSDAY to "خميس", DayOfWeek.FRIDAY to "جمعة",
        DayOfWeek.SATURDAY to "سبت",
    )
    private val MONTHS = listOf(
        "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
        "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر",
    )

    fun pad(n: Int): String = if (n < 10) "0$n" else n.toString()

    /** صيغة التخزين والنسخ الاحتياطي: 24 ساعة دائمًا (04:05، 18:30) لتبقى متوافقة مع نسخة الويب. */
    fun time(minutes: Int): String {
        val m = ((minutes % 1440) + 1440) % 1440
        return pad(m / 60) + ":" + pad(m % 60)
    }

    /** الساعة بنظام 12 ساعة دون اللاحقة: 4:05، 12:30. */
    fun hm12(minutes: Int): String {
        val m = ((minutes % 1440) + 1440) % 1440
        val h = (m / 60) % 12
        return (if (h == 0) 12 else h).toString() + ":" + pad(m % 60)
    }

    /** ص قبل الظهر، وم بعده (12:00 ظهرًا م، و12:00 ليلًا ص). */
    fun meridiem(minutes: Int): String = if (((minutes % 1440) + 1440) % 1440 < 720) "ص" else "م"

    fun meridiemLong(minutes: Int): String = if (meridiem(minutes) == "ص") "صباحًا" else "مساءً"

    /** صيغة العرض بنظام 12 ساعة: 4:05 ص، 6:30 م. */
    fun clock(minutes: Int): String = hm12(minutes) + " " + meridiem(minutes)

    /** يعرض وقتًا مخزّنًا بصيغة 24 ساعة بنظام 12 ساعة، ويتركه كما هو إن لم يكن وقتًا صالحًا. */
    fun clockOf(stored: String): String = parseTime(stored)?.let(::clock) ?: stored

    /** المدة الباقية بعبارة قصيرة: بعد 5 دقائق، بعد ساعة، بعد ساعتين و10 دقائق. */
    fun inMinutes(total: Int): String {
        val n = total.coerceAtLeast(0)
        if (n == 0) return "الآن"
        val h = n / 60
        val m = n % 60
        val hp = when (h) {
            0 -> ""
            1 -> "ساعة"
            2 -> "ساعتين"
            in 3..10 -> "$h ساعات"
            else -> "$h ساعة"
        }
        val mp = when (m) {
            0 -> ""
            1 -> "دقيقة"
            2 -> "دقيقتين"
            in 3..10 -> "$m دقائق"
            else -> "$m دقيقة"
        }
        return "بعد " + listOf(hp, mp).filter { it.isNotEmpty() }.joinToString(" و")
    }

    fun parseTime(s: String): Int? {
        val p = s.split(":")
        if (p.size != 2) return null
        val h = p[0].toIntOrNull() ?: return null
        val m = p[1].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }

    fun dayName(d: LocalDate): String = DAYS.getValue(d.dayOfWeek)
    fun shortDay(d: LocalDate): String = SHORT_DAYS.getValue(d.dayOfWeek)
    fun dayMonth(d: LocalDate): String = "${d.dayOfMonth} ${MONTHS[d.monthValue - 1]}"
    fun month(d: LocalDate): String = "${MONTHS[d.monthValue - 1]} ${d.year}"
    fun date(d: LocalDate): String = "${dayName(d)} ${d.dayOfMonth} ${MONTHS[d.monthValue - 1]}"
    fun key(d: LocalDate): String = "${d.year}-${pad(d.monthValue)}-${pad(d.dayOfMonth)}"

    fun parseKey(k: String): LocalDate? = runCatching { LocalDate.parse(k) }.getOrNull()

    /** صيغة العدد مع المعدود: صفحة واحدة، صفحتان، 3 صفحات، 11 صفحة. */
    fun pages(n: Int): String = when {
        n == 1 -> "صفحة واحدة"
        n == 2 -> "صفحتان"
        n in 3..10 -> "$n صفحات"
        else -> "$n صفحة"
    }

    fun days(n: Int): String = when {
        n == 1 -> "يوم"
        n == 2 -> "يومان"
        n in 3..10 -> "أيام"
        else -> "يومًا"
    }

    /** عدد الأيام بصيغة تصلح وسط الجملة: يوم واحد، يومان، 5 أيام، 12 يومًا. */
    fun dayCount(n: Int): String = when {
        n == 1 -> "يوم واحد"
        n == 2 -> "يومان"
        n in 3..10 -> "$n أيام"
        else -> "$n يومًا"
    }

    fun sessions(n: Int): String = when {
        n == 1 -> "جلسة واحدة"
        n == 2 -> "جلستان"
        n in 3..10 -> "$n جلسات"
        else -> "$n جلسة"
    }

    fun times(n: Int): String = when {
        n == 1 -> "مرة"
        n == 2 -> "مرتان"
        n in 3..10 -> "مرات"
        else -> "مرة"
    }
}
