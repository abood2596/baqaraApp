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

/** إعدادات جلسة «بلا لمس». measure فارغ حتى يقيس صاحب الورد سرعته، ولا سرعة مفترضة قبله. */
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
) {
    val perMinute: Double? get() = tuned ?: measure?.perMinute
    val pulseSet: PaceSet get() = PaceSet.of(pulse, PaceSet.QATRA)
    val hundredSet: PaceSet get() = PaceSet.of(hundred, PaceSet.ZAYTOUN)
    val endSet: PaceSet get() = PaceSet.of(end, PaceSet.ZAYTOUN)
}

enum class PacePhase { IDLE, RUNNING, PAUSED, DONE }

/** لماذا توقفت الجلسة. */
enum class PaceStop(val text: String) {
    USER("أوقفتَها أنت"),
    GOAL("بلغتَ عدد الجلسة"),
    CALL("أوقفها اتصال أو صوت آخر"),
    HEADSET("انفصلت السماعة فتوقفت"),
    IDLE("بقيت متوقفة مدة فأنهيناها"),
    KILLED("أغلق الجهاز التطبيق أثناءها. هذا آخر عدد محفوظ"),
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
) {
    val active: Boolean get() = phase == PacePhase.RUNNING || phase == PacePhase.PAUSED

    /** بعد إغلاق مفاجئ: ما عُدّ يصير جلسة منتهية تنتظر الحفظ. */
    fun recovered(): PaceSession = when {
        phase == PacePhase.DONE && count > 0 -> this
        active && count > 0 -> copy(phase = PacePhase.DONE, stop = PaceStop.KILLED)
        else -> PaceSession()
    }
}

/** حساب السرعة: من أزمنة النقرات نفسها، لا من تقدير. */
object Pace {
    const val ROUNDS = 3
    const val ROUND_MS = 30_000L
    const val MIN_TAPS = 8
    const val SLOWEST = 10.0
    const val FASTEST = 150.0
    const val MIN_GOAL = 10
    const val MAX_GOAL = 10_000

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

    /** عدد الجلسة المقترح: ما بقي من الجلسة، أو من ورد اليوم في العدّاد الحر، وإلا مئة. */
    fun suggestGoal(slotDone: Int, slotTarget: Int, dayDone: Int, dayGoal: Int, slot: Int?): Int {
        val left = if (slot != null) slotTarget - slotDone else dayGoal - dayDone
        return if (left <= 0) 100 else left.coerceIn(MIN_GOAL, 1_000)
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
