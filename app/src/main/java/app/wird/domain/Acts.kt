package app.wird.domain

import app.wird.data.ActEntity
import app.wird.data.SessionEntity
import kotlin.math.roundToInt

/** نوع الجلسة. */
enum class ActKind(val key: String, val title: String) {
    BAQARA("baqara", "البقرة"),
    KHATMA("khatma", "الختمة"),
    /** قراءة من المصحف خارج الختمة والبقرة، كالملك والكهف. */
    READ("read", "من المصحف"),
    ISTIGHFAR("isg", "استغفار");

    companion object {
        fun of(key: String): ActKind = entries.firstOrNull { it.key == key } ?: READ
    }
}

/**
 * كيف قيس الرقم. المقيس يدخل في كل شيء، وما بالساعة يدخل في الوقت المعتاد،
 * وما بالإيقاع لا يغيّر السرعة لأن النبضة هي التي تقود، وما باليد عدد بلا وقت.
 */
enum class Trust(val key: String, val title: String) {
    MEASURED("measured", "مقيسة"),
    CLOCKED("clocked", "بالساعة"),
    PACED("paced", "بالإيقاع"),
    HAND("hand", "باليد");

    companion object {
        fun of(key: String): Trust = entries.firstOrNull { it.key == key } ?: HAND
    }
}

val ActEntity.kindOf: ActKind get() = ActKind.of(kind)
val ActEntity.trustOf: Trust get() = Trust.of(trust)

/** أزمنة محفوظة نصًا، مثل «14:75,15:62». */
object Marks {
    fun pages(m: Map<Int, Int>): String = m.entries.joinToString(",") { "${it.key}:${it.value}" }

    fun pages(s: String): Map<Int, Int> {
        val out = LinkedHashMap<Int, Int>()
        s.split(',').forEach { e ->
            val p = e.substringBefore(':', "").toIntOrNull() ?: return@forEach
            val v = e.substringAfter(':').toIntOrNull() ?: return@forEach
            if (v >= 0) out[p] = (out[p] ?: 0) + v
        }
        return out
    }

    fun list(v: List<Int>): String = v.joinToString(",")
    fun list(s: String): List<Int> = s.split(',').mapNotNull { it.trim().toIntOrNull() }.filter { it >= 0 }
}

/** ثواني كل صفحة في جلسة قراءة. */
val ActEntity.pageSeconds: Map<Int, Int> get() = Marks.pages(marks)

/** ثواني كل مئة في جلسة استغفار. */
val ActEntity.hundreds: List<Int> get() = if (kindOf == ActKind.ISTIGHFAR) Marks.list(marks) else emptyList()

val ActEntity.stopSeconds: Int get() = Marks.pages(stops).values.sum()

/** سرعة جلسة الاستغفار في الدقيقة، من عددها ووقتها الفعلي. */
val ActEntity.perMinute: Double get() = if (activeSec <= 0) 0.0 else amount * 60.0 / activeSec

/** هل هذه الجلسة هي نفسها المسجّلة في جدول الجلسات؟ */
fun ActEntity.isOf(s: SessionEntity): Boolean = at.isNotEmpty() && day == s.day && at == s.at &&
    ((s.baqara && kindOf == ActKind.BAQARA && closed) || (s.pages > 0 && kindOf == ActKind.KHATMA && toPage == s.toPage))

/** قراءة واحدة للبقرة: دفعة أو أكثر بين الصلوات، وقتها مجموع دفعاتها. */
class Reading(val id: Long, val acts: List<ActEntity>) {
    val closed: Boolean get() = acts.any { it.closed }

    /** يوم إتمامها، أو يوم آخر دفعة إن لم تتم. */
    val day: String = (acts.firstOrNull { it.closed } ?: acts.last()).day
    val endAt: Long = acts.maxOf { it.endAt }
    val seconds: Int = acts.sumOf { it.activeSec }
    val minutes: Int = (seconds / 60.0).roundToInt()

    /** وقت كل صفحة عبر الدفعات كلها. */
    val pages: Map<Int, Int> = LinkedHashMap<Int, Int>().also { m ->
        acts.forEach { a -> a.pageSeconds.forEach { (p, s) -> m[p] = (m[p] ?: 0) + s } }
    }
    val stops: Map<Int, Int> = LinkedHashMap<Int, Int>().also { m ->
        acts.forEach { a -> Marks.pages(a.stops).forEach { (p, s) -> m[p] = (m[p] ?: 0) + s } }
    }

    /** الصفحات التي مرّ عليها الوقت: مقيسة في المصحف، أو قال صاحبها إنه قرأها من مصحفه. */
    val covered: Int = buildSet {
        addAll(pages.keys)
        acts.filter { it.trustOf == Trust.CLOCKED }.forEach { addAll(it.fromPage..it.toPage) }
    }.count { it in Mushaf.BAQARA_FIRST..Mushaf.BAQARA_LAST }

    /** قراءة كاملة كل وقتها معروف. وحدها تدخل في المقارنة والوقت المعتاد. */
    val full: Boolean get() = closed && covered >= Readings.FULL_PAGES && acts.all { it.activeSec > 0 && it.trustOf != Trust.HAND }

    fun plus(a: ActEntity): Reading = Reading(id, acts.filter { it.startAt != a.startAt } + a)
}

/** الوقت المعتاد: الوسط، ونصف المرات الأوسط حوله. فلا يفسده يوم شاذ. */
data class Usual(val mid: Double, val low: Double, val high: Double, val n: Int)

object Readings {
    /** أقل ما يُقرأ من الـ48 لتُحسب القراءة كاملة. الفرق يغطي صفحة قُلبت سريعًا. */
    const val FULL_PAGES = 45

    /** قبل هذا العدد لا نقول «عادتك». */
    const val USUAL_MIN = 5
    private const val USUAL_LAST = 14

    fun all(acts: List<ActEntity>): List<Reading> = acts
        .filter { it.kindOf == ActKind.BAQARA && it.runId != 0L }
        .groupBy { it.runId }
        .map { (id, l) -> Reading(id, l.sortedBy { it.startAt }) }
        .sortedBy { it.endAt }

    fun full(acts: List<ActEntity>): List<Reading> = all(acts).filter { it.full }

    /** القراءة التي لم تتم بعد، إن كان المتابع سيكمل منها لا من أول السورة. */
    fun open(acts: List<ActEntity>, startPage: Int): Reading? =
        all(acts).lastOrNull()?.takeIf { !it.closed && startPage > Mushaf.BAQARA_FIRST }

    /** ثواني الصفحة الواحدة عادةً، من آخر القراءات. null حتى تكفي الصفحات. */
    fun pageSeconds(acts: List<ActEntity>): Double? {
        val v = acts.filter { it.trustOf == Trust.MEASURED && it.kindOf != ActKind.ISTIGHFAR }
            .takeLast(30).flatMap { it.pageSeconds.values }.map { it.toDouble() }
        return if (v.size < 20) null else Pace.median(v)
    }

    fun usual(seconds: List<Int>): Usual? {
        if (seconds.size < USUAL_MIN) return null
        val s = seconds.takeLast(USUAL_LAST).sorted().map { it.toDouble() }
        return Usual(quantile(s, 0.5), quantile(s, 0.25), quantile(s, 0.75), s.size)
    }

    fun quantile(sorted: List<Double>, q: Double): Double {
        val at = (sorted.size - 1) * q
        val i = at.toInt()
        return if (i + 1 >= sorted.size) sorted[i] else sorted[i] + (sorted[i + 1] - sorted[i]) * (at - i)
    }

    /** سطر المقارنة تحت الوقت: مع المرة السابقة، ومع العادة إن عُرفت. رقم بلا مدح للسرعة. */
    fun compare(r: Reading, before: List<Reading>): String {
        val prev = before.lastOrNull() ?: return "أول قراءة يُقاس وقتها. من المرة القادمة نضع الوقتين جنبًا إلى جنب."
        val today = Fmt.parseKey(r.day)
        val then = Fmt.parseKey(prev.day)
        val whenText = when {
            today == null || then == null || today == then -> "المرة السابقة"
            then.plusDays(1) == today -> "أمس"
            then.plusDays(7) > today -> "يوم ${Fmt.dayName(then)}"
            else -> "في ${Fmt.dayMonth(then)}"
        }
        val u = usual(before.map { it.seconds })
        return "$whenText ${prev.minutes}." + if (u != null) " وعادتك حوالي ${(u.mid / 60).roundToInt()}." else ""
    }
}
