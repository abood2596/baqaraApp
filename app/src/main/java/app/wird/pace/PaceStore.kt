package app.wird.pace

import android.content.Context
import app.wird.domain.PacePhase
import app.wird.domain.PaceSession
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

    /** عند بدء التطبيق: جلسة لم تُحفظ (أو قطعها إغلاق مفاجئ) تعود منتهيةً تنتظر الحفظ. */
    fun restore(context: Context) {
        if (_session.value.phase != PacePhase.IDLE) return
        val raw = prefs(context).getString(KEY, null) ?: return
        val s = runCatching { json.decodeFromString(PaceSession.serializer(), raw) }.getOrNull() ?: return
        set(context, s.recovered())
    }

    @Synchronized
    fun set(context: Context, s: PaceSession) {
        _session.value = s
        write(context, s)
    }

    /** عدّة جديدة من خيط الصوت: الشاشة فورًا، والقرص كل خمس. */
    @Synchronized
    fun beat(context: Context, count: Int, seconds: Int) {
        val s = _session.value
        if (!s.active) return
        val n = s.copy(count = count, seconds = seconds, endAt = System.currentTimeMillis())
        _session.value = n
        if (count % EVERY == 0) write(context, n)
    }

    @Synchronized
    fun pace(context: Context, perMinute: Double) {
        val s = _session.value
        if (s.active) set(context, s.copy(perMinute = perMinute))
    }

    fun clear(context: Context) = set(context, PaceSession())

    private fun write(context: Context, s: PaceSession) {
        val e = prefs(context).edit()
        if (s.phase == PacePhase.IDLE) e.remove(KEY) else e.putString(KEY, json.encodeToString(PaceSession.serializer(), s))
        e.apply()
    }

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
}
