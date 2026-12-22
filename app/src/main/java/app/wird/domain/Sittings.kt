package app.wird.domain

import app.wird.data.ActEntity
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

/** سرعتك من جلساتك نفسها، لا من اختبار. */
data class SittingRate(val perMinute: Double, val sittings: Int, val count: Int)

/** اقتراح نقل جلسة تفوتك إلى وقت تثبت فيه. */
data class SlotMove(val from: Int, val to: Int, val count: Int, val missed: Int, val of: Int)

/** جلسات الاستغفار في الدفتر: سرعتها، ونبضها مئةً مئة، وما يناسب وقتك. */
object Sittings {
    /** أقصر جلسة لها تقرير، وتدخل في السرعة. */
    const val MIN_COUNT = 100
    const val RATE_MIN = 3
    private const val RATE_LAST = 10

    /** فرق عن النبضة يستحق أن نقترح ضبطها. */
    private const val TUNE_GAP = 0.04

    /** نترك هذه الدقائق قبل الصلاة. */
    const val BEFORE_PRAYER = 5

    fun all(acts: List<ActEntity>): List<ActEntity> =
        acts.filter { it.kindOf == ActKind.ISTIGHFAR && it.amount > 0 }.sortedBy { it.startAt }

    /** جلسات تصلح لحساب السرعة: بالنقر، ومئة فأكثر، وبسرعة معقولة. ما قادته النبضة لا يدخل. */
    fun measured(acts: List<ActEntity>): List<ActEntity> = all(acts).filter {
        it.trustOf == Trust.MEASURED && it.amount >= MIN_COUNT && it.perMinute in Pace.SLOWEST..Pace.FASTEST
    }

    /** السرعة من آخر الجلسات، موزونة بعددها. null حتى تكفي الجلسات. */
    fun rate(acts: List<ActEntity>): SittingRate? {
        val l = measured(acts).takeLast(RATE_LAST)
        if (l.size < RATE_MIN) return null
        val n = l.sumOf { it.amount }
        return SittingRate(n * 60.0 / l.sumOf { it.activeSec }, l.size, n)
    }

    /** أصدق سرعة معروفة: من الجلسات، وإلا من القياس. */
    fun best(acts: List<ActEntity>, isg: IsgData): Double? = rate(acts)?.perMinute ?: Pace.base(isg)?.perMinute

    /** سرعة نقترحها للنبضة إن ابتعدت عن جلساتك. null: النبضة على قدّك، أو لا نعرف بعد. */
    fun tune(acts: List<ActEntity>, isg: IsgData): Double? {
        val now = Pace.rate(isg) ?: return null
        val own = rate(acts)?.perMinute ?: return null
        val to = (own * 10).roundToInt() / 10.0
        return to.takeIf { abs(own - now) / now >= TUNE_GAP }
    }

    /** ما يكفيه الوقت الباقي قبل الصلاة، مقرّبًا لأسفل. null إن ضاق الوقت أو اتسع حتى لا يعني شيئًا. */
    fun fit(minutesLeft: Int, perMinute: Double?): Int? {
        val m = minutesLeft - BEFORE_PRAYER
        if (perMinute == null || perMinute <= 0 || m < 3 || minutesLeft > 90) return null
        val n = (m * perMinute).toInt()
        val step = if (n >= 200) 50 else 10
        return (n / step * step).takeIf { it >= 50 }
    }

    /** وصف النبض من أزمنة المئات: متى هدأ الإيقاع، أو أنه ثابت. وصف بلا حكم. */
    fun pulseLine(h: List<Int>): String? {
        if (h.size < 3) return null
        val base = Pace.median(h.map { it.toDouble() })
        if (base <= 0) return null
        val slow = slowAfter(h)
        return when {
            slow != null -> "إيقاعك ثابت حتى ${Istighfar.num(slow * 100)}، ثم يهدأ."
            (h.max() - h.min()) / base <= 0.12 -> "إيقاعك ثابت من أول مئة إلى آخرها."
            h.first() > base * 1.1 -> "بدأت على مهل، ثم استقرّ إيقاعك."
            else -> "إيقاعك يتغيّر بين المئات، والوسط ${Istighfar.stopwatchShort(base.roundToInt())} للمئة."
        }
    }

    /** كم مئة مضت قبل أن يهدأ الإيقاع حتى آخر الجلسة، أو null. */
    fun slowAfter(h: List<Int>): Int? {
        if (h.size < 4) return null
        for (k in 2 until h.size) {
            val before = Pace.median(h.take(k).map { it.toDouble() })
            if (before > 0 && h.drop(k).all { it >= before * SLOWER }) return k
        }
        return null
    }

    private const val SLOWER = 1.1

    /** أين يهدأ إيقاعك في الجلسات الطويلة عادةً: بعد خمس جلسات طويلة، وفي أكثرها. */
    fun longRhythm(acts: List<ActEntity>): Int? {
        val long = measured(acts).filter { it.hundreds.size >= 5 }.takeLast(10)
        if (long.size < 5) return null
        val slow = long.mapNotNull { slowAfter(it.hundreds) }
        if (slow.size * 3 < long.size * 2) return null
        return Pace.median(slow.map { it.toDouble() }).roundToInt()
    }

    /**
     * جلسة فاتت خمسة أيام من آخر سبعة، والورد نفسه قائم في غيرها: نقترح نقلها إلى أثبت أوقاتك.
     * لا يُحسب يوم لم تُستعمل فيه الجلسات (العدّاد الحر)، ولا يوم بلا استغفار أصلًا.
     */
    fun move(dhikr: Map<String, Map<String, Int>>, s: IsgSettings, today: LocalDate): SlotMove? {
        val days = (1..7L).mapNotNull { dhikr[Fmt.key(today.minusDays(it))] }
            .map { Istighfar.day("", it, s.goal) }
            .filter { it.count > 0 && it.slots.sum() * 2 >= it.count }
        if (days.size < 6) return null
        val slots = s.slots
        fun missed(i: Int) = days.count { it.slots[i] * 2 < slots[i] }
        val from = slots.indices.filter { slots[it] > 0 }.maxByOrNull { missed(it) } ?: return null
        if (missed(from) < 5) return null
        val to = slots.indices.filter { it != from && slots[it] > 0 }.minByOrNull { missed(it) } ?: return null
        if (missed(to) > 2) return null
        return SlotMove(from, to, slots[from], missed(from), days.size)
    }

    fun apply(m: SlotMove, s: IsgSettings): IsgSettings =
        s.copy(plan = s.slots.toMutableList().also { it[m.to] += it[m.from]; it[m.from] = 0 })
}
