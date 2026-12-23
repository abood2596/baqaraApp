package app.wird.domain

import app.wird.data.ActEntity
import app.wird.data.DayEntity
import app.wird.data.SessionEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

/** ما تفعله الجملة إن لُمست. */
enum class InsightDo { NONE, BAQARA, COUNTER, PACE, MULK, KAHF }

/**
 * جملة واحدة. [once] ملاحظة عنك لا تُعاد قبل أسبوع، وما سواها عن اللحظة نفسها.
 */
data class Insight(val id: String, val text: String, val action: InsightDo = InsightDo.NONE, val label: String = "", val once: Boolean = false)

/** كم بقي من وِرد اليوم بالدقائق، من سرعتك أنت. */
data class Remaining(val baqara: Int, val istighfar: Int) {
    val total: Int get() = baqara + istighfar
}

/** كل ما تقرؤه القواعد. لا تخزين ولا إنترنت. */
class Facts(
    val today: LocalDate,
    val minute: Int,
    val part: DayPart,
    val nextPrayer: Pair<Prayer, Int>,
    val acts: List<ActEntity>,
    val days: Map<String, DayEntity>,
    val dhikr: Map<String, Map<String, Int>>,
    val isg: IsgData,
    /** الصفحة التي تقف عندها البقرة في المصحف. */
    val baqaraPage: Int,
    /** عدد جلسة «بلا لمس» تنتظر الحفظ، أو صفر. */
    val waiting: Int = 0,
    /** جلسة الاستغفار التي يفتحها العدّاد الآن. */
    val slot: Int? = null,
    val times: (LocalDate) -> DayTimes,
    val zone: ZoneId = ZoneId.systemDefault(),
) {
    val key: String = Fmt.key(today)
    val full: List<Reading> by lazy { Readings.full(acts) }
    val isgToday: IsgDay by lazy { Istighfar.day(key, dhikr[key], isg.settings.goal) }
    val baqaraToday: Int get() = days[key]?.baqara ?: 0
    val minimum: Boolean get() = Ahd.minimumOn(dhikr[key] ?: emptyMap())
    val rate: Double? by lazy { Sittings.best(acts, isg) }

    fun partOf(ms: Long): Pair<LocalDate, DayPart> {
        val t = Instant.ofEpochMilli(ms).atZone(zone)
        return t.toLocalDate() to DayPart.at(t.hour * 60 + t.minute, times(t.toLocalDate()))
    }
}

/**
 * قواعد الفهم: كل قاعدة لا تتكلم قبل أن تكفيها الأيام، وتقارنك بنفسك فقط.
 * ومن كل ما تجده تظهر جملة واحدة.
 */
object Insights {
    const val PAGE_MIN = 2
    private const val STEADY_DAYS = 14
    private const val START_DAYS = 21
    private const val GROUP_MIN = 5

    /** ثواني الصفحة من القراءات الكاملة، بعد قراءتين. */
    fun pageSeconds(full: List<Reading>): Double? =
        if (full.size < PAGE_MIN) null else Pace.median(full.takeLast(14).map { it.seconds.toDouble() / it.covered })

    fun baqaraLeft(f: Facts): Int =
        if (f.baqaraToday > 0) 0 else (Mushaf.BAQARA_LAST - f.baqaraPage.coerceIn(Mushaf.BAQARA_FIRST, Mushaf.BAQARA_LAST) + 1)

    /** دقائق ما بقي من صفحات البقرة، أو null قبل أن نعرف وقتك. */
    fun baqaraMinutes(pages: Int, full: List<Reading>): Int? =
        pageSeconds(full)?.let { (pages * it / 60).roundToInt().coerceAtLeast(if (pages > 0) 1 else 0) }

    fun remaining(f: Facts): Remaining? {
        val b = baqaraMinutes(baqaraLeft(f), f.full) ?: return null
        val left = (f.isg.settings.goal - f.isgToday.count).coerceAtLeast(0)
        val i = if (left == 0) 0 else Istighfar.minutesFor(left, f.rate) ?: return null
        return Remaining(b, i)
    }

    /** ما يخصّ اللحظة: حفظ ينتظر، أو يوم ثقيل، أو وقت يكفي قبل الصلاة. */
    private fun now(f: Facts): Insight? {
        if (f.waiting > 0) {
            return Insight("waiting", "جلستك «بلا لمس» عند ${Istighfar.num(f.waiting)} تنتظر أن تحفظها.", InsightDo.PACE, "احفظها")
        }
        if (f.minimum) return Insight("minimum", "اليوم ثقيل، والحد الأدنى يكفيك. القليل الدائم خير.")
        read(f)?.let { return it }
        val (prayer, left) = f.nextPrayer
        val room = left - Sittings.BEFORE_PRAYER
        val pages = baqaraLeft(f)
        val need = baqaraMinutes(pages, f.full)
        if (pages > 0 && need != null && need <= room && left <= 4 * 60) {
            return Insight(
                "fit-baqara",
                (if (pages < Mushaf.BAQARA) "بقي من البقرة ${Fmt.pages(pages)}، نحو ${Istighfar.durationMinutes(need)}" else "البقرة تأخذ منك نحو ${Istighfar.durationMinutes(need)}") +
                    "، و${prayer.title} ${Fmt.inMinutes(left)}. تتمّها قبله.",
                InsightDo.BAQARA, if (pages < Mushaf.BAQARA) "أكملها" else "ابدأها",
            )
        }
        val s = f.slot
        if (s != null && f.rate != null) {
            val n = f.isg.settings.slots[s] - f.isgToday.slots[s]
            val m = Istighfar.minutesFor(n, f.rate) ?: 0
            if (n > 0 && m in 1..room && left <= 4 * 60) {
                return Insight(
                    "fit-isg",
                    "بقي من جلسة «${Istighfar.SLOTS[s]}» ${Istighfar.num(n)}، نحو ${Istighfar.durationMinutes(m)}، و${prayer.title} ${Fmt.inMinutes(left)}.",
                    InsightDo.COUNTER, "ابدأها",
                )
            }
        }
        return null
    }

    /** قرأت الملك أو الكهف من المصحف ولم تعلّمها: نقترح، ولا نعلّم وحدنا. */
    fun read(f: Facts): Insight? {
        val seen = f.acts.filter { it.day == f.key && it.trustOf == Trust.MEASURED && it.kindOf != ActKind.ISTIGHFAR }
            .flatMap { it.pageSeconds.keys }.toSet()
        fun all(first: Int, n: Int, miss: Int) = (first until first + n).count { it in seen } >= n - miss
        val day = f.days[f.key]
        if (day?.mulk != true && all(Mushaf.MULK_FIRST, Mushaf.MULK, 0)) {
            return Insight("mulk", "قرأتَ سورة الملك من المصحف اليوم.", InsightDo.MULK, "علّمها")
        }
        if (DayClock.isFriday(f.today) && day?.kahf != true && all(Mushaf.KAHF_FIRST, Mushaf.KAHF, 1)) {
            return Insight("kahf", "قرأتَ سورة الكهف من المصحف اليوم.", InsightDo.KAHF, "علّمها")
        }
        return null
    }

    /** حصاد الأسبوع، يوم الجمعة وحده. */
    fun harvest(f: Facts): Insight? {
        if (!DayClock.isFriday(f.today)) return null
        val keys = (0..6L).map { Fmt.key(f.today.minusDays(it)) }.toSet()
        val b = keys.sumOf { f.days[it]?.baqara ?: 0 }
        val n = keys.sumOf { f.dhikr[it]?.get(Istighfar.TOTAL) ?: 0 }
        if (b == 0 && n == 0) return null
        val sec = keys.sumOf { k -> f.dhikr[k]?.get(Istighfar.SECONDS) ?: 0 } +
            f.acts.filter { it.day in keys && it.kindOf != ActKind.ISTIGHFAR }.sumOf { it.activeSec }
        val what = listOfNotNull(
            when (b) { 0 -> null; 1 -> "بقرة واحدة"; 2 -> "بقرتان"; in 3..10 -> "$b بقرات"; else -> "$b بقرة" },
            if (n > 0) "${Istighfar.num(n)} استغفار" else null,
        ).joinToString(" و")
        val time = if (sec >= 20 * 60) "، ونحو ${Istighfar.durationMinutes(((sec / 60.0) / 5).roundToInt() * 5)} مع وِردك" else ""
        return Insight("harvest-${f.key}", "حصاد أسبوعك: $what$time.", once = true)
    }

    fun usual(f: Facts): Insight? = Readings.usual(f.full.map { it.seconds })?.let { u ->
        val a = (u.low / 60).roundToInt()
        val b = (u.high / 60).roundToInt()
        Insight("usual", if (a == b) "البقرة تأخذ منك عادةً نحو ${Istighfar.durationMinutes(a)}." else "البقرة تأخذ منك عادةً من $a إلى $b ${minutes(b)}.", once = true)
    }

    fun rhythm(f: Facts): Insight? = Sittings.longRhythm(f.acts)?.let {
        Insight("rhythm", "في جلساتك الطويلة يهدأ إيقاعك بعد ${Istighfar.num(it * 100)}. جرّب أن تقسمها جلستين.", once = true)
    }

    /** أثبت أوقاتك في آخر أسبوعين: الوقت الذي فيه جلسة في أكثر الأيام. */
    fun steady(f: Facts): Insight? {
        val first = f.acts.minOfOrNull { it.day }?.let(Fmt::parseKey) ?: return null
        if (first.isAfter(f.today.minusDays(STEADY_DAYS - 1L))) return null
        val keys = (0 until STEADY_DAYS).map { Fmt.key(f.today.minusDays(it.toLong())) }.toSet()
        val by = f.acts.filter { it.day in keys && it.amount > 0 }
            .groupBy { group(f.partOf(it.startAt).second) }
            .mapValues { (_, l) -> l.map { it.day }.distinct().size }
        val (name, n) = by.maxByOrNull { it.value }?.toPair() ?: return null
        if (n < 9) return null
        return Insight("steady-$name", "$name أثبت أوقاتك: ${Fmt.dayCount(n)} من آخر $STEADY_DAYS.", once = true)
    }

    private fun group(p: DayPart): String = when (p) {
        DayPart.FAJR, DayPart.SUNRISE -> "بعد الفجر"
        DayPart.DUHA -> "الضحى"
        DayPart.DHUHR -> "بعد الظهر"
        DayPart.ASR -> "بعد العصر"
        DayPart.MAGHRIB -> "بعد المغرب"
        DayPart.ISHA -> "بعد العشاء"
        DayPart.NIGHT, DayPart.LATE_NIGHT -> "الليل"
    }

    /** أثر وقت البداية: متى بدأتَ البقرة، وهل أتممتها في يومها. */
    fun start(f: Facts): Insight? {
        val runs = Readings.all(f.acts).takeLast(60).filter { it.acts.first().fromPage <= Mushaf.BAQARA_FIRST + 1 && it.acts.first().day != f.key }
        val first = runs.minOfOrNull { it.acts.first().day }?.let(Fmt::parseKey) ?: return null
        if (first.isAfter(f.today.minusDays(START_DAYS.toLong()))) return null
        fun late(r: Reading) = f.partOf(r.acts.first().startAt).second.let { it != DayPart.FAJR && it != DayPart.SUNRISE && it != DayPart.DUHA }
        val done = { r: Reading -> r.closed && r.day == r.acts.first().day }
        val (b, a) = runs.partition(::late)
        if (a.size < GROUP_MIN || b.size < GROUP_MIN) return null
        val pa = a.count(done) * 100 / a.size
        val pb = b.count(done) * 100 / b.size
        if (kotlin.math.abs(pa - pb) < 25) return null
        return Insight(
            "start",
            "حين تبدأ البقرة قبل الظهر تتمّها في يومها ${a.count(done)} من ${a.size}، وبعده ${b.count(done)} من ${b.size}.",
            once = true,
        )
    }

    /** الملاحظات الجديدة عنك، الأهم أولًا. */
    fun notes(f: Facts): List<Insight> = listOfNotNull(harvest(f), start(f), steady(f), rhythm(f), usual(f))

    /** ما نقوله قبل أن نعرفك، بلا تخمين. */
    fun learning(f: Facts): Insight? {
        val n = f.full.size
        return when {
            n == 0 -> Insight("learn", "اقرأ البقرة من مصحف وِرد، فيُقاس وقتها وحده. ومن هنا أبدأ أعرف يومك.")
            n < Readings.USUAL_MIN -> Insight("learn", "ما زلتُ أتعرّف عليك: قيست $n من ${Readings.USUAL_MIN} قراءات، وبعدها أقول لك عادتك.")
            else -> null
        }
    }

    /**
     * الجملة الواحدة. [said] متى قيلت كل ملاحظة أول مرة: تبقى يومها، ثم لا تعود قبل أسبوع.
     */
    fun pick(f: Facts, said: Map<String, String>): Insight? {
        now(f)?.let { return it }
        val fresh = notes(f).firstOrNull { n ->
            val at = said[n.id]?.let(Fmt::parseKey) ?: return@firstOrNull true
            at == f.today || !at.isAfter(f.today.minusDays(7))
        }
        if (fresh != null) return fresh
        val streak = Stats.streak(f.days, f.today)
        if (f.baqaraToday > 0 || streak > 0 && f.part in listOf(DayPart.MAGHRIB, DayPart.ISHA, DayPart.NIGHT)) {
            return Insight("nudge", Faith.nudge(f.baqaraToday, streak, f.part.window))
        }
        return learning(f)
    }

    private fun minutes(n: Int) = if (n in 3..10) "دقائق" else "دقيقة"
}
