package app.wird.domain

import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

/** طقم أصوات: من كل طقم نبضة ورنّة ونغمة ختام، ويمكن خلطها. */
enum class PaceSet(val key: String, val title: String, val short: String) {
    HABBA("habba", "حبّة السبحة", "حبّة"),
    QATRA("qatra", "قطرة", "قطرة"),
    ZAYTOUN("zaytoun", "خشب الزيتون", "زيتون"),
    NAFAS("nafas", "نَفَس", "نَفَس");

    companion object {
        fun of(key: String, fallback: PaceSet): PaceSet = entries.firstOrNull { it.key == key } ?: fallback
    }
}

/** القياس المعتمد: سرعة كل جولة في الدقيقة، ووقت القياس. */
@Serializable
data class PaceMeasure(val at: String, val rounds: List<Double>) {
    val perMinute: Double get() = Pace.median(rounds)

    /** الفرق بين أسرع جولة وأبطئها، منسوبًا إلى الوسط. */
    val spread: Double get() = if (rounds.isEmpty() || perMinute <= 0) 0.0 else (rounds.max() - rounds.min()) / perMinute
}

/**
 * السرعة المعتمدة ومصدرها: ثلاث جولات، أو اختبارات صفحة «قياس السرعة».
 * parts سرعة كل جولة أو اختبار، الأقدم أولًا.
 */
data class PaceBase(val perMinute: Double, val parts: List<Double>, val at: String, val fromTests: Boolean) {
    /** الفرق بين أسرعها وأبطئها، منسوبًا إلى المعتمد. */
    val spread: Double get() = if (parts.isEmpty() || perMinute <= 0) 0.0 else (parts.max() - parts.min()) / perMinute
}

/** إعدادات جلسة «بلا لمس». السرعة نفسها من [Pace.base]: ما قاسه صاحب الورد، ولا سرعة مفترضة قبله. */
@Serializable
data class PaceSettings(
    val measure: PaceMeasure? = null,
    /** السرعة التي تسير بها النبضة، إن ضبطها صاحبها على غير القياس. */
    val tuned: Double? = null,
    val pulse: String = PaceSet.QATRA.key,
    val hundred: String = PaceSet.ZAYTOUN.key,
    val end: String = PaceSet.ZAYTOUN.key,
    /** علوّ النبضة بالمئة. الرنّة والختام على مستواهما الأصلي. */
    val volume: Int = 30,
    /** تقف عند العدد؟ وإلا رنّت عنده وأكملت حتى يوقفها صاحبها. */
    val stopAtGoal: Boolean = false,
    /** «بدون صوت»: العدّ على الإيقاع نفسه بلا نبضة ولا رنّة ولا ختام. */
    val muted: Boolean = false,
) {
    val pulseSet: PaceSet get() = PaceSet.of(pulse, PaceSet.QATRA)
    val hundredSet: PaceSet get() = PaceSet.of(hundred, PaceSet.ZAYTOUN)
    val endSet: PaceSet get() = PaceSet.of(end, PaceSet.ZAYTOUN)
}

enum class PacePhase { IDLE, RUNNING, PAUSED, DONE }

/** لماذا توقفت الجلسة. */
enum class PaceStop(val text: String) {
    USER("أوقفتَها أنت"),
    GOAL("بلغتَ العدد الذي حدّدتَه"),
    CALL("أوقفها اتصال أو صوت تطبيق آخر"),
    HEADSET("انفصلت السماعة فتوقفت"),
    IDLE("بقيت متوقفة مدة فأنهيناها"),
    KILLED("أغلق الهاتف التطبيق أثناءها، وهذا آخر عدد محفوظ"),
    LONG("مضت ساعتان بلا لمسة، فتوقفنا حتى لا نعدّ وأنت بعيد"),
    FAILED("تعذّر تشغيل الصوت"),
}

/** جلسة «بلا لمس» الحالية. تُحفظ على الجهاز أثناء العدّ، فلا يضيع عددها إن أُغلق التطبيق. */
@Serializable
data class PaceSession(
    val phase: PacePhase = PacePhase.IDLE,
    /** يوم الورد الذي تُحسب له. */
    val day: String = "",
    val slot: Int? = null,
    val count: Int = 0,
    val goal: Int = 0,
    val perMinute: Double = 0.0,
    val seconds: Int = 0,
    val stop: PaceStop? = null,
    /** تقف عند [goal]. وإلا فهو رنّة ختام تكمل بعدها الجلسة. صفر: بلا عدد. */
    val stopAtGoal: Boolean = true,
    /** بداية الجلسة ونهايتها بساعة الجهاز. */
    val startAt: Long = 0,
    val endAt: Long = 0,
    /** «بدون صوت»: الساعة وحدها تعدّ، فما فات والهاتف يجمّد التطبيق يُحسب منها. */
    val muted: Boolean = false,
    /** ما أُكمل من الساعة بعد تجمّد، وهو داخل [count]. */
    val filled: Int = 0,
    /** ما فات والصوت مقطوع: لا نعرف إن كنت تستغفر وقتها، فنسأل. خارج [count] حتى تقبله. */
    val missed: Int = 0,
    val missedSec: Int = 0,
    /** ساعة الجهاز منذ إقلاعه عند آخر عدّة، ورقم هذا الإقلاع. */
    val mark: Long = 0,
    val boot: Int = 0,
) {
    val active: Boolean get() = phase == PacePhase.RUNNING || phase == PacePhase.PAUSED

    /** بلغت عددًا تقف عنده. */
    val reached: Boolean get() = stopAtGoal && goal > 0 && count >= goal

    /** ما يُضاف لو قبلتَ ما فات، دون أن تتجاوز عددًا تقف عنده. */
    val offer: Int get() = if (stopAtGoal && goal > 0) missed.coerceAtMost((goal - count).coerceAtLeast(0)) else missed

    /** قبول ما فات أو تركه. */
    fun settled(take: Boolean): PaceSession = copy(
        count = if (take) count + offer else count,
        seconds = if (take) seconds + missedSec else seconds,
        filled = if (take) filled + offer else filled,
        missed = 0, missedSec = 0,
    )

    /**
     * بعد إغلاق مفاجئ: ما عُدّ يصير جلسة منتهية تنتظر الحفظ.
     * [now] و[boot] ساعة الجهاز منذ إقلاعه: منهما نعرف كم مضى منذ آخر عدّة، فنعرضه لتقبله أو تتركه.
     */
    fun recovered(now: Long = 0, boot: Int = 0): PaceSession {
        if (phase == PacePhase.DONE && count > 0) return this
        if (!active) return PaceSession()
        val lost = if (phase == PacePhase.RUNNING && mark > 0 && boot == this.boot && now > mark) {
            Pace.gap(now - mark, perMinute, if (stopAtGoal && goal > 0) goal - count else null)
        } else {
            PaceGap(0, 0)
        }
        if (count + missed + lost.count <= 0) return PaceSession()
        return copy(phase = PacePhase.DONE, stop = PaceStop.KILLED, missed = missed + lost.count, missedSec = missedSec + lost.seconds)
    }
}

/** ما فات من الجلسة بعدده ووقته. */
data class PaceGap(val count: Int, val seconds: Int)

/** حساب السرعة: من أزمنة النقرات نفسها، لا من تقدير. */
object Pace {
    const val ROUNDS = 3
    const val ROUND_MS = 30_000L
    const val MIN_TAPS = 8
    const val SLOWEST = 10.0
    const val FASTEST = 150.0
    const val MIN_GOAL = 10
    const val MAX_GOAL = 10_000

    /** جلسة بلا حدّ لا تعدّ أطول من هذا بلا لمسة: قد يكون صاحبها نائمًا. */
    const val AWAY_SEC = 2 * 60 * 60

    /** تأخّر صوت الجلسة عن ساعة الجهاز أكثر من هذا يعني أن الهاتف جمّد التطبيق. */
    const val GAP_MS = 3_000L

    /** انقطاع مسموع أقصر من هذا لا يستحق سؤالًا. */
    const val ASK_SEC = 15

    /**
     * كم استغفارًا يمرّ في [ms] على هذا الإيقاع. العدد من الساعة لا من الشاشة ولا من الصوت.
     * [left] ما بقي على عدد تقف عنده الجلسة، و[secondsLeft] ما بقي على حدّ الساعتين.
     */
    fun gap(ms: Long, perMinute: Double, left: Int? = null, secondsLeft: Int = AWAY_SEC): PaceGap {
        if (ms <= 0 || perMinute <= 0) return PaceGap(0, 0)
        val capped = if (left != null) ms else minOf(ms, secondsLeft.coerceAtLeast(0) * 1_000L)
        var n = (capped * perMinute / 60_000).toLong().coerceAtMost(MAX_GOAL * 10L).toInt()
        if (left != null) n = n.coerceAtMost(left.coerceAtLeast(0))
        return PaceGap(n, (n * 60 / perMinute).roundToInt())
    }

    /**
     * متى نوقظ التطبيق لنلحق العدد إن جمّده الهاتف: مع المئة القادمة أو بلوغ العدد، حتى تصلك الهزّة في وقتها.
     * لا أقلّ من ثلث دقيقة، ولا أكثر من ثلاث دقائق.
     */
    fun wakeIn(s: PaceSession): Long {
        if (s.perMinute <= 0) return 180_000
        val beat = 60_000 / s.perMinute
        val hundred = (100 - s.count % 100) * beat
        val end = if (s.goal > s.count) (s.goal - s.count) * beat else Double.MAX_VALUE
        return (minOf(hundred, end) + 400).toLong().coerceIn(20_000, 180_000)
    }

    /** فرق بين الجولات يستحق إعادة القياس. */
    const val WIDE_SPREAD = 0.15

    /**
     * سرعة الجولة في الدقيقة من أزمنة نقراتها (مللي ثانية): عدد الفواصل على زمنها.
     * هكذا لا يضيف كسر النقرة الأخيرة ولا بدايتها خطأً، كما لو قسمنا العدد على 30 ثانية.
     */
    fun perMinute(taps: List<Long>): Double? {
        if (taps.size < MIN_TAPS) return null
        val span = taps.last() - taps.first()
        if (span <= 0) return null
        return ((taps.size - 1) * 60_000.0 / span).takeIf { it in SLOWEST..FASTEST }
    }

    /** اختبار يصلح قياسًا: نصف دقيقة وعشرون استغفارًا على الأقل، وبسرعة معقولة. */
    fun usable(t: SpeedTest): Boolean = t.millis >= ROUND_MS && t.count >= 20 && t.perMinute in SLOWEST..FASTEST

    /**
     * السرعة المعتمدة: أحدث قياس لصاحبها. إن كان آخرها الجولات الثلاث فوسطها،
     * وإن كان اختبارًا في «قياس السرعة» فالمتوسط الموزون نفسه الذي تعرضه تلك الصفحة. null إن لم يقس بعد.
     */
    fun base(measure: PaceMeasure?, tests: List<SpeedTest>): PaceBase? {
        val ok = tests.filter(::usable).sortedBy { it.at }
        val last = ok.lastOrNull()
        val m = measure?.takeIf { it.perMinute > 0 }
        if (m != null && (last == null || m.at >= last.at)) return PaceBase(m.perMinute, m.rounds, m.at, fromTests = false)
        val rate = Istighfar.rate(ok) ?: return null
        return PaceBase(rate, ok.map { it.perMinute }, last!!.at, fromTests = true)
    }

    fun base(d: IsgData): PaceBase? = base(d.pace.measure, d.tests)

    /** سرعة النبضة: ما ضبطه صاحبها، أو قياسه. بلا قياس لا سرعة. */
    fun rate(d: IsgData): Double? = base(d)?.let { d.pace.tuned ?: it.perMinute }

    fun median(v: List<Double>): Double {
        if (v.isEmpty()) return 0.0
        val s = v.sorted()
        val m = s.size / 2
        return if (s.size % 2 == 1) s[m] else (s[m - 1] + s[m]) / 2
    }

    /** خطوة واحدة أسرع أو أبطأ، على أرقام صحيحة. */
    fun step(perMinute: Double, by: Int): Double = (perMinute.roundToInt() + by).toDouble().coerceIn(SLOWEST, FASTEST)

    /** «47.6» أو «48». */
    fun label(perMinute: Double): String {
        val tenths = (perMinute * 10).roundToInt()
        return if (tenths % 10 == 0) "${tenths / 10}" else "${tenths / 10}.${tenths % 10}"
    }

    /** العدد المقترح: ما بقي من الجلسة، أو من ورد اليوم في العدّاد الحر. صفر: لم يبق شيء، فالجلسة بلا عدد. */
    fun suggestGoal(slotDone: Int, slotTarget: Int, dayDone: Int, dayGoal: Int, slot: Int?): Int {
        val left = if (slot != null) slotTarget - slotDone else dayGoal - dayDone
        return if (left <= 0) 0 else left.coerceIn(MIN_GOAL, 1_000)
    }

    /** ما تعرضه الجلسة تحت عددها. */
    fun ofGoal(count: Int, goal: Int): String = when {
        goal <= 0 -> "بلا عدد محدد"
        count > goal -> "${Istighfar.num(goal)} وزيادة ${Istighfar.num(count - goal)}"
        else -> "من ${Istighfar.num(goal)}"
    }

    fun clean(p: PaceSettings): PaceSettings = p.copy(
        measure = p.measure?.let { m -> m.copy(at = m.at.take(30), rounds = m.rounds.filter { it in SLOWEST..FASTEST }.take(ROUNDS)) }
            ?.takeIf { it.rounds.isNotEmpty() },
        tuned = p.tuned?.coerceIn(SLOWEST, FASTEST),
        pulse = p.pulseSet.key,
        hundred = p.hundredSet.key,
        end = p.endSet.key,
        volume = p.volume.coerceIn(10, 150),
    )
}
