package app.wird.domain

import app.wird.data.ActEntity
import app.wird.data.DayEntity
import app.wird.data.SessionEntity
import java.time.Instant
import java.time.ZoneId

/** شيء واحد عُمل في اليوم: دفعة قراءة، أو جلسة استغفار، أو ما كُتب باليد. */
data class DayEntry(
    val kind: ActKind,
    /** دقيقة البداية من منتصف الليل. null: لا نعرف وقته، فلا نرسم له مكانًا. */
    val minute: Int?,
    /** صفحات للقراءة، وعدد للاستغفار. */
    val amount: Int,
    val seconds: Int,
    val trust: Trust,
    val fromPage: Int = 0,
    val toPage: Int = 0,
    /** أُتمّت بها قراءة للبقرة. */
    val closed: Boolean = false,
    val slot: Int = -1,
    val act: ActEntity? = null,
) {
    val reading: Boolean get() = kind != ActKind.ISTIGHFAR
}

/** يوم واحد كما حدث، بترتيبه. */
data class DayRecord(
    val key: String,
    val entries: List<DayEntry>,
    val pages: Int,
    val baqara: Int,
    val istighfar: Int,
    /** وقت القراءة ووقت الاستغفار بالثواني، مما قيس فعلًا. */
    val readSeconds: Int,
    val isgSeconds: Int,
) {
    val seconds: Int get() = readSeconds + isgSeconds
    val empty: Boolean get() = entries.isEmpty()
}

/**
 * يجمع اليوم من مصادره: دفتر الجلسات، وجدول الجلسات القديم، والأعداد.
 * الأعداد هي الأصل: ما زاد منها على ما في الدفتر كُتب باليد أو قبل أن يوجد الدفتر، فيظهر بلا وقت.
 */
object DayBook {
    fun minuteOf(ms: Long, zone: ZoneId = ZoneId.systemDefault()): Int =
        Instant.ofEpochMilli(ms).atZone(zone).let { it.hour * 60 + it.minute }

    fun of(
        key: String,
        day: DayEntity?,
        sessions: List<SessionEntity>,
        acts: List<ActEntity>,
        row: Map<String, Int>?,
        times: DayTimes,
        zone: ZoneId = ZoneId.systemDefault(),
    ): DayRecord {
        val mine = acts.filter { it.day == key && it.amount > 0 }
        val out = mine.map { a ->
            DayEntry(
                a.kindOf, minuteOf(a.startAt, zone), a.amount, a.activeSec, a.trustOf,
                a.fromPage, a.toPage, a.closed, a.slot, a,
            )
        }.toMutableList()
        val rows = sessions.filter { it.day == key }
        rows.forEach { s ->
            val at = Fmt.parseTime(s.at)
            if (s.baqara && mine.none { it.kindOf == ActKind.BAQARA && it.isOf(s) }) {
                out += DayEntry(ActKind.BAQARA, at, Mushaf.BAQARA, 0, Trust.HAND, Mushaf.BAQARA_FIRST, Mushaf.BAQARA_LAST, closed = true)
            }
            if (s.pages > 0 && mine.none { it.kindOf == ActKind.KHATMA && it.isOf(s) }) {
                out += DayEntry(ActKind.KHATMA, at, s.pages, 0, Trust.HAND, s.fromPage, s.toPage)
            }
        }
        // قراءات أُضيفت من تعديل اليوم، بلا ساعة
        repeat((day?.baqara ?: 0) - rows.count { it.baqara }) {
            out += DayEntry(ActKind.BAQARA, null, Mushaf.BAQARA, 0, Trust.HAND, Mushaf.BAQARA_FIRST, Mushaf.BAQARA_LAST, closed = true)
        }
        val isg = mine.filter { it.kindOf == ActKind.ISTIGHFAR }
        val total = row?.get(Istighfar.TOTAL) ?: 0
        var paced = (row?.get(Istighfar.PACED) ?: 0) - isg.filter { it.trustOf == Trust.PACED }.sumOf { it.amount }
        var left = total - isg.sumOf { it.amount }
        val starts = Istighfar.slotStarts(times)
        fun rest(n: Int, minute: Int?, slot: Int) {
            if (n <= 0) return
            val byPace = paced >= n
            if (byPace) paced -= n
            left -= n
            out += DayEntry(ActKind.ISTIGHFAR, minute, n, 0, if (byPace) Trust.PACED else Trust.HAND, slot = slot)
        }
        Istighfar.SLOTS.indices.forEach { i ->
            val n = (row?.get(Istighfar.slotKey(i)) ?: 0) - isg.filter { it.slot == i }.sumOf { it.amount }
            rest(minOf(n, left), starts[i], i)
        }
        rest(left, null, -1)
        // اليوم يبدأ بالفجر: ما بعد منتصف الليل في آخره
        fun order(e: DayEntry) = e.minute?.let { (it - times.fajr + 1440) % 1440 } ?: Int.MAX_VALUE
        return DayRecord(
            key = key,
            entries = out.sortedBy(::order),
            // ومعها ما قُرئ اليوم من بقرة لم تتم بعد، فلا يبدو كأنه لم يُقرأ
            // والصفحة التي وقفتَ عندها ثم أكملتَ منها صفحة واحدة
            pages = Stats.ledger(day, rows).total + mine.filter { a -> a.kindOf == ActKind.BAQARA && acts.none { it.runId == a.runId && it.closed } }
                .flatMap { a -> a.pageSeconds.keys.ifEmpty { (a.fromPage..a.toPage).toSet() }.map { a.runId to it } }.distinct().size,
            baqara = day?.baqara ?: 0,
            istighfar = total,
            readSeconds = mine.filter { it.kindOf != ActKind.ISTIGHFAR }.sumOf { it.activeSec },
            isgSeconds = maxOf(row?.get(Istighfar.SECONDS) ?: 0, isg.sumOf { it.activeSec }),
        )
    }

    /** زاوية الوقت على شمسة اليوم: الفجر في أعلاها، والدورة يوم كامل. */
    fun angle(minute: Int, fajr: Int): Float = ((minute - fajr + 1440) % 1440) * 360f / 1440f

    /** يباعد بين المتجاورات حتى لا تركب إحداها الأخرى، مع بقاء ترتيبها وقربها من وقتها. */
    fun spread(angles: List<Float>, gap: Float): List<Float> {
        if (angles.size < 2) return angles
        val g = minOf(gap, 360f / angles.size)
        val out = angles.toMutableList()
        for (i in 1 until out.size) if (out[i] < out[i - 1] + g) out[i] = out[i - 1] + g
        // إن فاضت من آخر الدورة نرجعها إلى الوراء
        val over = out.last() - (out.first() + 360f - g)
        if (over > 0) {
            out[out.lastIndex] = out.last() - over
            for (i in out.lastIndex - 1 downTo 0) if (out[i] > out[i + 1] - g) out[i] = out[i + 1] - g
        }
        return out
    }
}
