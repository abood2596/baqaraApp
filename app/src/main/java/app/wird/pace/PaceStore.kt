package app.wird.pace

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import app.wird.domain.PaceGap
import app.wird.domain.PacePhase
import app.wird.domain.PaceSession
import app.wird.domain.PaceStop
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.Json

/** الجلسة الحالية: تقرؤها الواجهة والخدمة، وتُحفظ على الجهاز أثناء العدّ. */
object PaceStore {
    private const val FILE = "wird_pace"
    private const val KEY = "session"
    private const val EVERY = 5
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val _session = MutableStateFlow(PaceSession())
    val session: StateFlow<PaceSession> = _session

    /** جلسة أغلقها الهاتف ورآها صاحبها: لا تعود وحدها بعد ذلك. */
    @Volatile var seen = false

    /** بعد الإغلاق بمدة أطول من هذه ننتظر صاحبها بدل أن نكمل وحدنا. */
    private const val REVIVE_MS = 20 * 60_000L

    /** رقم إقلاع الجهاز: بعد إعادة التشغيل تبدأ ساعته من الصفر فلا يُقاس بها ما فات. */
    @Volatile private var bootId = -1
    private fun boot(context: Context): Int {
        if (bootId < 0) bootId = runCatching { Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT) }.getOrDefault(0)
        return bootId
    }

    /** عند بدء التطبيق: جلسة لم تُحفظ (أو قطعها إغلاق مفاجئ) تعود منتهيةً تنتظر الحفظ. */
    fun restore(context: Context) {
        if (_session.value.phase != PacePhase.IDLE) return
        val raw = prefs(context).getString(KEY, null) ?: return
        val s = runCatching { json.decodeFromString(PaceSession.serializer(), raw) }.getOrNull() ?: return
        seen = false
        set(context, s.recovered(SystemClock.elapsedRealtime(), boot(context)))
    }

    /** جلسة قطعها الهاتف قبل قليل ولم يرها صاحبها بعد: تكمل وحدها من ساعة الجهاز. */
    fun revivable(context: Context): Boolean {
        val s = _session.value
        return s.phase == PacePhase.DONE && s.stop == PaceStop.KILLED && !seen && s.mark > 0 && s.boot == boot(context) &&
            SystemClock.elapsedRealtime() - s.mark in 0..REVIVE_MS
    }

    @Synchronized
    fun set(context: Context, s: PaceSession) {
        // أثناء العدّ نختم الجلسة بساعة الجهاز، فيُعرف ما فات إن قُطعت. والمتوقفة لا يفوتها شيء
        val n = when (s.phase) {
            PacePhase.RUNNING -> s.copy(mark = SystemClock.elapsedRealtime(), boot = boot(context))
            PacePhase.PAUSED -> s.copy(mark = 0)
            else -> s
        }
        _session.value = n
        write(context, n)
    }

    /** عدّة جديدة من خيط الصوت: الشاشة فورًا، والقرص كل خمس. */
    @Synchronized
    fun beat(context: Context, count: Int, seconds: Int) {
        val s = _session.value
        if (!s.active) return
        // العدد لا يرجع إلى الوراء: عدّة في الطريق قد تصل بعد أن أُضيف ما فات
        val n = s.copy(
            count = maxOf(count, s.count), seconds = maxOf(seconds, s.seconds),
            endAt = System.currentTimeMillis(), mark = SystemClock.elapsedRealtime(), boot = boot(context),
        )
        _session.value = n
        if (count % EVERY == 0) write(context, n)
    }

    /** «بدون صوت»: ما مضى والهاتف يجمّد التطبيق يُحسب من الساعة. */
    @Synchronized
    fun fill(context: Context, g: PaceGap) {
        val s = _session.value
        if (s.phase == PacePhase.RUNNING) set(context, s.copy(count = s.count + g.count, seconds = s.seconds + g.seconds, filled = s.filled + g.count, endAt = System.currentTimeMillis()))
    }

    /** بصوت: انقطع الصوت مدةً، فنعرض ما فات ولا نضيفه وحدنا. */
    @Synchronized
    fun miss(context: Context, g: PaceGap) {
        val s = _session.value
        if (s.phase == PacePhase.RUNNING) set(context, s.copy(missed = s.missed + g.count, missedSec = s.missedSec + g.seconds))
    }

    /** جواب صاحب الجلسة عمّا فات. يعيد ما أُضيف. */
    @Synchronized
    fun settle(context: Context, take: Boolean): PaceGap {
        val s = _session.value
        val g = if (take) PaceGap(s.offer, s.missedSec) else PaceGap(0, 0)
        set(context, s.settled(take))
        return g
    }

    @Synchronized
    fun pace(context: Context, perMinute: Double) {
        val s = _session.value
        if (s.active) set(context, s.copy(perMinute = perMinute))
    }

    /** للاختبار: ينسى ما في الذاكرة ويبقى ما على القرص، كما يحدث حين يُغلق الهاتف التطبيق. */
    @Synchronized
    internal fun forget() {
        _session.value = PaceSession()
    }

    fun clear(context: Context) = set(context, PaceSession())

    private fun write(context: Context, s: PaceSession) {
        val e = prefs(context).edit()
        if (s.phase == PacePhase.IDLE) e.remove(KEY) else e.putString(KEY, json.encodeToString(PaceSession.serializer(), s))
        e.apply()
    }

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
}
