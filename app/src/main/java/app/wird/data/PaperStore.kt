package app.wird.data

import android.content.Context
import android.os.SystemClock

/**
 * ساعة القراءة من مصحف ورقي: تبقى محفوظة ولو أُغلق التطبيق، فلا حاجة لإبقاء الهاتف مفتوحًا.
 * الوقت من عدّاد الجهاز ما دام لم يُعد تشغيله، وإلا فمن ساعته.
 */
data class PaperClock(
    /** بداية القراءة بساعة الجهاز. */
    val startAt: Long,
    /** ما مضى قبل آخر توقف. */
    val doneMs: Long = 0,
    /** بداية الجري الحالي، بالعدّادين. صفر: متوقفة. */
    val sinceWall: Long = 0,
    val sinceBoot: Long = 0,
    val pauses: Int = 0,
) {
    val running: Boolean get() = sinceWall > 0

    fun elapsed(wall: Long, boot: Long): Long {
        if (!running) return doneMs
        val d = if (boot >= sinceBoot && sinceBoot > 0) boot - sinceBoot else wall - sinceWall
        return doneMs + d.coerceAtLeast(0)
    }

    fun pause(wall: Long, boot: Long): PaperClock = if (!running) this else copy(doneMs = elapsed(wall, boot), sinceWall = 0, sinceBoot = 0, pauses = pauses + 1)
    fun resume(wall: Long, boot: Long): PaperClock = if (running) this else copy(sinceWall = wall, sinceBoot = boot)

    companion object {
        fun start(wall: Long, boot: Long) = PaperClock(wall, 0, wall, boot)

        /** أطول من هذا غالبًا نسيان، فنسأل عن الوقت قبل الحفظ. */
        const val LONG_MS = 3 * 60 * 60_000L
    }
}

object PaperStore {
    private const val FILE = "wird_paper"

    fun load(c: Context): PaperClock? {
        val p = c.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val s = p.getLong("start", 0)
        if (s <= 0) return null
        return PaperClock(s, p.getLong("done", 0), p.getLong("wall", 0), p.getLong("boot", 0), p.getInt("pauses", 0))
    }

    fun save(c: Context, v: PaperClock?) {
        val e = c.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
        if (v == null) {
            e.clear()
        } else {
            e.putLong("start", v.startAt).putLong("done", v.doneMs).putLong("wall", v.sinceWall).putLong("boot", v.sinceBoot).putInt("pauses", v.pauses)
        }
        e.apply()
    }

    fun now(v: PaperClock): Long = v.elapsed(System.currentTimeMillis(), SystemClock.elapsedRealtime())
}
