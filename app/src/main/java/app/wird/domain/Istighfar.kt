package app.wird.domain

import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

/**
 * إعدادات نظام الاستغفار. الأعداد أهداف شخصية تنظيمية يختارها صاحبها، وليست مقادير شرعية.
 * start: يوم بداية المشروع (يُضبط مع أول استغفار)، ولا يُعاد ضبطه تلقائيًا.
 */
@Serializable
data class IsgSettings(
    val goal: Int = Istighfar.DEFAULT_GOAL,
    val days: Int = Istighfar.DEFAULT_DAYS,
    val target: Int = Istighfar.DEFAULT_TARGET,
    val start: String? = null,
    val form: String = Istighfar.FORMS.first(),
    val plan: List<Int> = Istighfar.DEFAULT_PLAN,
    val haptic: Boolean = true,
    val sound: Boolean = false,
    /** تذكير بالجلسة عند بداية وقتها، إن لم تكتمل. مطفأ حتى تفعّله. */
    val remind: Boolean = false,
) {
    /** توزيع الجلسات السبع بعد التحقق: سبعة أعداد غير سالبة. */
    val slots: List<Int>
        get() = List(Istighfar.SLOTS.size) { i -> plan.getOrNull(i)?.coerceIn(0, Istighfar.MAX_DAY) ?: 0 }
    val planTotal: Int get() = slots.sum()
}

/** اختبار سرعة: عدد الاستغفار في مدة بالمللي ثانية. */
@Serializable
data class SpeedTest(val at: String, val count: Int, val millis: Long) {
    val perMinute: Double get() = if (millis <= 0) 0.0 else count * 60_000.0 / millis
}

/** كل ما يخص النظام خارج أعداد الأيام: الإعدادات والملاحظات الخاصة واختبارات السرعة. */
@Serializable
data class IsgData(
    val settings: IsgSettings = IsgSettings(),
    val notes: Map<String, String> = emptyMap(),
    val tests: List<SpeedTest> = emptyList(),
    /** جلسة «بلا لمس»: القياس والأصوات. */
    val pace: PaceSettings = PaceSettings(),
)

/** يوم واحد من سجل الاستغفار. */
data class IsgDay(
    val key: String,
    val count: Int,
    val goal: Int,
    val slots: List<Int>,
    val seconds: Int,
    val note: String?,
    /** ما عُدّ من هذا اليوم على إيقاع «بلا لمس»، لا بالنقر. */
    val paced: Int = 0,
) {
    val met: Boolean get() = goal > 0 && count >= goal
    val extra: Int get() = (count - goal).coerceAtLeast(0)
    val sessions: Int get() = slots.count { it > 0 }
    val status: String
        get() = when {
            met -> "اكتمل"
            count > 0 -> "جزئي"
            else -> "لم يُسجَّل"
        }
}

/** محطة في الرحلة التراكمية. */
data class IsgMilestone(val count: Int, val title: String)

/** تقرير مدة: مرحلة من المشروع، أو أسبوع، أو شهر. */
data class IsgReport(
    val days: Int,
    val total: Int,
    val metDays: Int,
    val activeDays: Int,
    val longest: Int,
    val avgSeconds: Int,
) {
    val avgDaily: Int get() = if (days <= 0) 0 else total / days
    val metPercent: Int get() = if (days <= 0) 0 else (metDays * 100f / days).roundToInt()
}

object Istighfar {
    /** العدد الكلي لليوم يبقى في بند الاستغفار القديم، فيبقى العهد والنسخ القديمة كما هي. */
    const val TOTAL = Dhikr.ISTIGHFAR
    const val SECONDS = "isg.sec"
    const val GOAL = "isg.goal"

    /** عدد «بلا لمس» داخل العدد الكلي، ليبقى مميّزًا في السجل. */
    const val PACED = "isg.paced"
    fun slotKey(i: Int): String = "isg.s$i"

    const val DEFAULT_GOAL = 5_000
    const val DEFAULT_DAYS = 200
    const val DEFAULT_TARGET = 1_000_000
    const val PHASE = 100
    const val MAX_DAY = 100_000

    val SLOTS = listOf("بعد الفجر", "فترة الضحى", "بعد الظهر", "بعد العصر", "بعد المغرب", "بعد العشاء", "قبل النوم")
    val DEFAULT_PLAN = listOf(1_000, 500, 1_000, 500, 1_000, 500, 500)

    /** صيغ يختار منها صاحب الورد صيغته الأساسية. العدّاد واحد لصيغة واحدة. */
    val FORMS = listOf(
        "أستغفر الله العظيم",
        "أستغفر الله",
        "أستغفر الله وأتوب إليه",
        "أستغفر الله العظيم وأتوب إليه",
    )

    val MILESTONES = listOf(
        IsgMilestone(1_000, "البداية"),
        IsgMilestone(10_000, "المحطة الأولى"),
        IsgMilestone(50_000, "المحطة الثانية"),
        IsgMilestone(100_000, "المحطة الثالثة"),
        IsgMilestone(200_000, "المحطة الرابعة"),
        IsgMilestone(500_000, "نصف المليون"),
        IsgMilestone(1_000_000, "المليون"),
        IsgMilestone(2_000_000, "المليون الثاني"),
    )

    val NOTE_IDEAS = listOf("اليوم كان هادئًا", "واجهت صعوبة في التركيز", "فاتني أحد الأوراد", "أحتاج إلى مراجعة سلوكي اليوم")

    const val PRINCIPLE = "الأعداد هنا أهداف شخصية تنظيمية، وليست مقادير شرعية. العبادة هي الغاية، والتطبيق وسيلة تنظيم."
    const val SPEED_NOTE = "وضوح اللفظ وحضور القلب أولى من السرعة. القياس لتقدير وقتك فقط."
    const val AYAH = "فَقُلْتُ اسْتَغْفِرُوا رَبَّكُمْ إِنَّهُ كَانَ غَفَّارًا"
    const val AYAH_SOURCE = "نوح 10"
    const val DONE = "أتممتَ وردك اليوم. يمكنك المتابعة، وكل زيادة تُسجَّل."

    /** يوم من السجل من صفوف الذكر. الهدف المحفوظ لليوم يبقى كما كان حين تغيّر الهدف لاحقًا. */
    fun day(key: String, row: Map<String, Int>?, fallbackGoal: Int, note: String? = null): IsgDay = IsgDay(
        key = key,
        count = row?.get(TOTAL) ?: 0,
        goal = row?.get(GOAL)?.takeIf { it > 0 } ?: fallbackGoal,
        slots = List(SLOTS.size) { row?.get(slotKey(it)) ?: 0 },
        seconds = row?.get(SECONDS) ?: 0,
        note = note?.takeIf { it.isNotBlank() },
        paced = (row?.get(PACED) ?: 0).coerceAtMost(row?.get(TOTAL) ?: 0),
    )

    /** كل أيام السجل التي فيها استغفار أو ملاحظة، الأقدم أولًا. */
    fun days(dhikr: Map<String, Map<String, Int>>, fallbackGoal: Int, notes: Map<String, String>): List<IsgDay> =
        (dhikr.filterValues { (it[TOTAL] ?: 0) > 0 }.keys + notes.filterValues { it.isNotBlank() }.keys)
            .toSortedSet()
            .map { day(it, dhikr[it], fallbackGoal, notes[it]) }

    /** الإجمالي التراكمي: كل استغفار سُجّل، لا يُصفَّر أبدًا. */
    fun total(dhikr: Map<String, Map<String, Int>>): Long = dhikr.values.sumOf { (it[TOTAL] ?: 0).toLong() }

    /** متى بُلغت كل محطة (مفتاح اليوم) أو null إن لم تُبلغ بعد. */
    fun reached(days: List<IsgDay>): Map<Int, String?> {
        var run = 0L
        val out = MILESTONES.associate { it.count to null as String? }.toMutableMap()
        days.sortedBy { it.key }.forEach { d ->
            run += d.count
            MILESTONES.forEach { m -> if (out[m.count] == null && run >= m.count) out[m.count] = d.key }
        }
        return out
    }

    fun nextMilestone(total: Long): IsgMilestone? = MILESTONES.firstOrNull { it.count > total }

    /** رقم اليوم في المشروع، من 1. صفر إن لم يبدأ. */
    fun projectDay(start: LocalDate?, today: LocalDate): Int =
        if (start == null || today < start) 0 else ChronoUnit.DAYS.between(start, today).toInt() + 1

    fun phase(day: Int): Int = if (day <= PHASE) 1 else 2

    /** الأيام المتتالية التي اكتمل فيها الورد حتى اليوم، أو حتى الأمس إن لم يكتمل اليوم بعد. */
    fun streak(met: Set<String>, today: LocalDate): Int {
        var d = if (Fmt.key(today) in met) today else today.minusDays(1)
        var n = 0
        while (Fmt.key(d) in met) {
            n++
            d = d.minusDays(1)
        }
        return n
    }

    /** أطول سلسلة أيام متتالية اكتمل فيها الورد. */
    fun longest(met: Collection<String>): Int {
        var best = 0
        var run = 0
        var prev: LocalDate? = null
        met.mapNotNull { Fmt.parseKey(it) }.sorted().forEach { d ->
            run = if (prev != null && prev!!.plusDays(1) == d) run + 1 else 1
            best = maxOf(best, run)
            prev = d
        }
        return best
    }

    /** تقرير مدة من from إلى to (شاملة). الأيام بلا تسجيل تُحسب بصفر، ولا عقوبة عليها. */
    fun report(all: List<IsgDay>, from: LocalDate, to: LocalDate): IsgReport {
        if (to < from) return IsgReport(0, 0, 0, 0, 0, 0)
        val a = Fmt.key(from)
        val b = Fmt.key(to)
        val inRange = all.filter { it.key in a..b }
        val active = inRange.filter { it.count > 0 }
        val n = ChronoUnit.DAYS.between(from, to).toInt() + 1
        return IsgReport(
            days = n,
            total = inRange.sumOf { it.count },
            metDays = inRange.count { it.met },
            activeDays = active.size,
            longest = longest(inRange.filter { it.met }.map { it.key }),
            avgSeconds = if (active.isEmpty()) 0 else active.sumOf { it.seconds } / active.size,
        )
    }

    /** متوسط السرعة الموزون من كل الاختبارات: مجموع العدد على مجموع الزمن. */
    fun rate(tests: List<SpeedTest>): Double? {
        val ok = tests.filter { it.millis > 0 && it.count > 0 }
        if (ok.isEmpty()) return null
        return ok.sumOf { it.count } * 60_000.0 / ok.sumOf { it.millis }
    }

    /** الدقائق التقديرية لعدد ما بسرعة ما. */
    fun minutesFor(count: Int, rate: Double?): Int? = rate?.takeIf { it > 0 }?.let { (count / it).roundToInt() }

    /** يوزّع هدفًا جديدًا على الجلسات بنسب التوزيع الحالي (أو الافتراضي)، مقرّبًا لأقرب 50. */
    /**
     * بداية كل جلسة من الجلسات السبع بالدقائق، من مواقيت اليوم:
     * الفجر، الضحى (بعد الشروق بربع ساعة)، الظهر، العصر، المغرب، العشاء، وقبل النوم.
     */
    fun slotStarts(t: DayTimes): List<Int> = listOf(
        t.fajr, t.sunrise + 15, t.dhuhr, t.asr, t.maghrib, t.isha, DayPart.nightStart(t),
    )

    /** الجلسة التي يقع فيها هذا الوقت، من أجزاء اليوم نفسها. ما بعد منتصف الليل وقبل الفجر يتبع «قبل النوم». */
    fun slotAt(minute: Int, t: DayTimes): Int = DayPart.at(minute, t).slot

    fun scalePlan(plan: List<Int>, goal: Int): List<Int> {
        val base = if (plan.sum() > 0) plan else DEFAULT_PLAN
        val sum = base.sum().toDouble()
        val out = base.map { ((it / sum * goal) / 50.0).roundToInt() * 50 }.toMutableList()
        // الفرق الناتج عن التقريب يذهب لأكبر جلسة
        val diff = goal - out.sum()
        val i = out.indices.maxByOrNull { out[it] } ?: 0
        out[i] = (out[i] + diff).coerceAtLeast(0)
        return out
    }

    /** مدة بالعربية من ثوانٍ: «85 دقيقة»، «ساعة و5 دقائق». */
    fun duration(seconds: Int): String {
        val m = (seconds + 30) / 60
        if (m < 1) return if (seconds > 0) "أقل من دقيقة" else "0 دقيقة"
        return durationMinutes(m)
    }

    fun durationMinutes(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        val hp = when (h) {
            0 -> ""
            1 -> "ساعة"
            2 -> "ساعتان"
            in 3..10 -> "$h ساعات"
            else -> "$h ساعة"
        }
        val mp = when (m) {
            0 -> ""
            1 -> "دقيقة"
            2 -> "دقيقتان"
            in 3..10 -> "$m دقائق"
            else -> "$m دقيقة"
        }
        return listOf(hp, mp).filter { it.isNotEmpty() }.joinToString(" و").ifEmpty { "0 دقيقة" }
    }

    /** مدة مختصرة للأرقام الكبيرة: «37 د»، «1 س 25 د». */
    fun durationShort(seconds: Int): String {
        val m = (seconds + 30) / 60
        return when {
            seconds <= 0 -> "—"
            m < 60 -> "$m د"
            m % 60 == 0 -> "${m / 60} س"
            else -> "${m / 60} س ${m % 60} د"
        }
    }

    /** ساعة إيقاف: 01:00.70 */
    fun stopwatch(millis: Long): String {
        val cs = (millis / 10) % 100
        val s = (millis / 1000) % 60
        val m = millis / 60_000
        return Fmt.pad(m.toInt()) + ":" + Fmt.pad(s.toInt()) + "." + Fmt.pad(cs.toInt())
    }

    /** «1:43» للمئة الواحدة. */
    fun stopwatchShort(seconds: Int): String = "${seconds / 60}:${Fmt.pad(seconds % 60)}"

    /** عدد بفواصل الآلاف: 5,000 */
    fun num(n: Number): String = "%,d".format(java.util.Locale.US, n.toLong())
}
