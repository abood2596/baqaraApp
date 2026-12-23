package app.wird.domain

/** وقفة طويلة على صفحة، لم تُحسب حتى يقول صاحبها ما كانت. */
data class ReadStop(val page: Int, val ms: Long)

/**
 * ساعة القراءة: وقت كل صفحة وهي مفتوحة أمامك.
 * تقف حين تغيب الشاشة، وإن بقيت على صفحة أطول من [limitMs] بلا لمسة حُسب منها المعتاد [usualMs]
 * وسُجّل الباقي وقفةً نسأل عنها. الأوقات كلها من عدّاد الجهاز، فلا يؤثر فيها تغيير الساعة.
 */
class ReadMeter(private val limitMs: Long, private val usualMs: Long) {
    private var page = 0
    private var since = -1L
    private var hiddenAt = -1L
    private val times = LinkedHashMap<Int, Long>()

    val stops = ArrayList<ReadStop>()
    var hiddenMs = 0L
        private set
    var hides = 0
        private set

    fun open(p: Int, t: Long) {
        page = p
        since = t
    }

    fun turn(p: Int, t: Long) {
        settle(t)
        page = p
    }

    /** لمسة على الصفحة: صاحبها حاضر. */
    fun touch(t: Long) = settle(t)

    fun hide(t: Long) {
        if (since < 0) return
        settle(t)
        since = -1
        hiddenAt = t
    }

    fun show(t: Long) {
        if (since >= 0 || hiddenAt < 0) return
        hiddenMs += t - hiddenAt
        hides++
        since = t
        hiddenAt = -1
    }

    private fun settle(t: Long) {
        if (since < 0) return
        val d = (t - since).coerceAtLeast(0)
        val counted = if (d > limitMs) minOf(usualMs, d) else d
        if (counted < d) stops += ReadStop(page, d - counted)
        times[page] = (times[page] ?: 0) + counted
        since = t
    }

    /** ثواني الصفحات التي بقيتَ عليها ما يكفي لقراءتها، ضمن [range]. */
    fun read(range: IntRange): Map<Int, Int> = times.filter { (p, ms) -> p in range && ms >= DWELL_MS }
        .mapValues { (_, ms) -> (ms / 1000).toInt() }.toSortedMap()

    fun stopsIn(range: IntRange): Map<Int, Int> {
        val m = LinkedHashMap<Int, Int>()
        stops.filter { it.page in range }.forEach { m[it.page] = (m[it.page] ?: 0) + (it.ms / 1000).toInt() }
        return m
    }

    companion object {
        /** البقاء على صفحة أقل من هذا تقليب لا قراءة. */
        const val DWELL_MS = 12_000L
        private const val FIRST_LIMIT = 5 * 60_000L
        private const val FIRST_USUAL = 75_000L

        /** ساعة على مقاس صاحبها: الحد ثلاثة أضعاف وقته في الصفحة، وخمس دقائق حتى يُعرف وقته. */
        fun of(pageSeconds: Double?): ReadMeter {
            if (pageSeconds == null) return ReadMeter(FIRST_LIMIT, FIRST_USUAL)
            val usual = (pageSeconds * 1000).toLong().coerceIn(15_000L, 300_000L)
            return ReadMeter((usual * 3).coerceIn(120_000L, 15 * 60_000L), usual)
        }
    }
}

/**
 * ساعة الاستغفار بالنقر: الوقت من فواصل النقرات نفسها. السكوت أطول من [silenceMs] لا يُحسب ذكرًا،
 * بل يُحسب مكانه فاصل واحد معتاد.
 */
class TapMeter(private val silenceMs: Long = 10_000L) {
    private var last = -1L
    private var markMs = 0L
    private val marks = ArrayList<Long>()

    var count = 0
        private set
    var activeMs = 0L
        private set
    var pausedMs = 0L
        private set
    var pauses = 0
        private set
    private var firstAt = -1L

    /** من أول نقرة إلى آخرها، بالتوقفات. */
    val spanMs: Long get() = if (firstAt < 0) 0 else last - firstAt

    val activeSec: Int get() = (activeMs / 1000).toInt()

    /** ثواني كل مئة اكتملت. */
    val hundreds: List<Int> get() = marks.map { ((it + 500) / 1000).toInt() }

    fun tap(t: Long) {
        if (last >= 0) {
            val gap = (t - last).coerceAtLeast(0)
            if (gap <= silenceMs) {
                activeMs += gap
            } else {
                val usual = usual()
                activeMs += usual
                pausedMs += gap - usual
                pauses++
            }
        }
        if (firstAt < 0) firstAt = t
        last = t
        count++
        if (count % 100 == 0) {
            marks += activeMs - markMs
            markMs = activeMs
        }
    }

    /** تراجع عن نقرة: ينقص العدد ويبقى الوقت. */
    fun undo() {
        if (count == 0) return
        count--
        if (marks.size > count / 100) markMs -= marks.removeAt(marks.size - 1)
    }

    companion object {
        /** سكوت على مقاس صاحبها: ستة أضعاف ما بين نقرتيه، وعشر ثوانٍ حتى تُعرف سرعته. */
        fun of(perMinute: Double?): TapMeter =
            if (perMinute == null || perMinute <= 0) TapMeter() else TapMeter((6 * 60_000 / perMinute).toLong().coerceIn(5_000L, 20_000L))
    }

    private fun usual(): Long = if (count < 2) 1_000L else (activeMs / (count - 1)).coerceIn(200L, silenceMs)
}
