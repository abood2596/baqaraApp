package app.wird.pace

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Process
import android.os.SystemClock
import app.wird.R
import app.wird.domain.Pace
import app.wird.domain.PaceSet
import app.wird.domain.PaceSettings
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.roundToInt

/** تحميل الأصوات وتشغيلها. الأصوات كلها داخل التطبيق، بلا تنزيل. */
object PaceAudio {
    private val cache = HashMap<PaceSet, PaceClips>()

    @Synchronized
    fun clips(context: Context, set: PaceSet): PaceClips = cache.getOrPut(set) {
        val id = when (set) {
            PaceSet.HABBA -> R.raw.pace_habba
            PaceSet.QATRA -> R.raw.pace_qatra
            PaceSet.ZAYTOUN -> R.raw.pace_zaytoun
            PaceSet.NAFAS -> R.raw.pace_nafas
        }
        PaceClips.read(context.resources.openRawResource(id))
    }

    fun bank(context: Context, s: PaceSettings): PaceBank =
        PaceBank(clips(context, s.pulseSet), clips(context, s.hundredSet).hundred, clips(context, s.endSet).end)

    val attributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()

    fun track(mode: Int, bytes: Int): AudioTrack = AudioTrack.Builder()
        .setAudioAttributes(attributes)
        .setAudioFormat(
            AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(PACE_RATE)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build(),
        )
        .setTransferMode(mode)
        .setBufferSizeInBytes(bytes)
        .build()

    private var preview: AudioTrack? = null

    /** يُسمع صوتًا واحدًا، ويقطع ما قبله. */
    @Synchronized
    fun play(data: ShortArray, gain: Float = 1f) {
        silence()
        if (data.isEmpty()) return
        runCatching {
            val out = ShortArray(data.size) { (data[it] * gain).roundToInt().coerceIn(-32768, 32767).toShort() }
            val t = track(AudioTrack.MODE_STATIC, out.size * 2)
            preview = t
            t.write(out, 0, out.size)
            t.play()
        }
    }

    /** ثلاث نبضات متتابعة بالسرعة والعلوّ المختارين، كما ستُسمع في الجلسة. */
    fun sample(context: Context, set: PaceSet, perMinute: Double, gain: Float) {
        val pulses = clips(context, set).pulses
        val gap = (60.0 * PACE_RATE / perMinute).roundToInt()
        val out = ShortArray(gap * 2 + pulses.maxOf { it.size })
        for (i in 0..2) pulses[i].forEachIndexed { k, v ->
            val at = gap * i + k
            if (at < out.size) out[at] = (out[at] + v).coerceIn(-32768, 32767).toShort()
        }
        play(out, gain)
    }

    @Synchronized
    fun silence() {
        preview?.let { t -> runCatching { t.pause(); t.release() } }
        preview = null
    }
}

/**
 * خيط يكتب صوت الجلسة في AudioTrack. العدد المعلن هو ما خرج من السماعة فعلًا (playbackHeadPosition)،
 * لا ما كُتب في الذاكرة.
 *
 * والصوت وحده لا يكفي: بعض الهواتف تجمّد التطبيق كله بعد دقيقة من إطفاء الشاشة، فيقف الصوت والعدّ معه
 * ثم يكملان من مكانهما حين تُضاء. لذلك نقارن الصوت بساعة الجهاز التي لا تقف، وما سبقتنا به نبلّغ عنه [onGap].
 */
class PacePlayer(
    private val mixer: PaceMixer,
    private val onBeat: (count: Int, seconds: Int) -> Unit,
    private val onEnd: () -> Unit,
    private val onError: () -> Unit,
    /** سبقتنا ساعة الجهاز بهذه المدة. يعيد ما حُسب منها. */
    private val onGap: (ms: Long) -> Long = { it },
    private val clock: () -> Long = SystemClock::elapsedRealtime,
) {
    /** أقلّ تأخّر رأيناه بين الساعة والصوت: تأخّر السماعة المعتاد. */
    private var base = Long.MAX_VALUE
    private var credited = 0L
    private val extra = AtomicInteger(0)

    /** يضيف إلى العدد من خارج الخيط (ما فات وقبله صاحبه). */
    fun jump(n: Int) {
        extra.addAndGet(n)
    }

    @Volatile private var running = true
    private var heard = 0
    private val thread = Thread({ loop() }, "wird-pace")

    fun start() = thread.start()

    /** يوقف الصوت فورًا، ولا يرجع حتى يكتمل آخر عدّ سُمع. */
    fun stop() {
        running = false
        if (Thread.currentThread() !== thread) runCatching { thread.join(1_000) }
    }

    private fun loop() {
        Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
        val block = ShortArray(PACE_RATE / 20)
        val bytes = ByteArray(block.size * 2)
        var track: AudioTrack? = null
        var ended = false
        var failed = false
        try {
            val min = AudioTrack.getMinBufferSize(
                PACE_RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT,
            )
            val t = PaceAudio.track(AudioTrack.MODE_STREAM, maxOf(min * 2, PACE_RATE * 2 * 2 / 5))
            track = t
            t.play()
            while (running) {
                mixer.render(block)
                ByteBuffer.wrap(bytes).order(ByteOrder.nativeOrder()).asShortBuffer().put(block)
                // رقم سالب (أو صفر): انقطع مخرج الصوت، فنتوقف بدل أن نعدّ بلا صوت
                if (t.write(bytes, 0, bytes.size) <= 0) {
                    failed = true
                    break
                }
                val head = head(t)
                announce(head)
                extra.getAndSet(0).let { if (it > 0) mixer.jump(it) }
                if (head > 0) catchUp(head)
                val end = mixer.endFrame
                if (end != null && head >= end) {
                    ended = true
                    break
                }
            }
            runCatching { t.pause() }
            announce(head(t))
        } catch (_: Exception) {
            failed = true
        } finally {
            runCatching { track?.release() }
        }
        if (running && ended) onEnd()
        if (running && failed) onError()
    }

    private fun catchUp(head: Long) {
        val lag = clock() - head * 1_000 / PACE_RATE - credited
        if (lag < base) base = lag
        if (lag - base >= Pace.GAP_MS) credited += onGap(lag - base)
    }

    private var raw = 0L
    private var turns = 0L

    /** موضع السماعة عدّاد من 32 بتًّا يعود إلى الصفر، فنعدّ دوراته حتى لا نظن العودة فجوة في الساعة. */
    private fun head(t: AudioTrack): Long {
        val now = t.playbackHeadPosition.toLong() and 0xFFFFFFFFL
        if (now < raw - (1L shl 31)) turns += 1L shl 32
        raw = now
        return turns + now
    }

    private fun announce(head: Long) {
        while (true) {
            val b = mixer.beats.firstOrNull() ?: return
            if (b.frame > head) return
            mixer.beats.removeFirst()
            heard = b.count
            onBeat(heard, (head / PACE_RATE).toInt())
        }
    }
}
