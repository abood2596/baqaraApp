package app.wird.pace

import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.random.Random

const val PACE_RATE = 24_000

/** أصوات طقم واحد بعد فكّها. النبضة خمس نسخ متقاربة حتى لا تتكرر كآلة. */
class PaceClips(
    val pulses: List<ShortArray>,
    val start: ShortArray,
    val pause: ShortArray,
    val hundred: ShortArray,
    val end: ShortArray,
) {
    companion object {
        private const val CLIPS = 9
        private val TABLE = ShortArray(256) { i ->
            val z = (i - 128) / 127.0
            (sign(z) * (exp(abs(z) * ln(256.0)) - 1) / 255 * 32767).roundToInt().coerceIn(-32768, 32767).toShort()
        }

        /** تسعة أطوال ثم العينات بضغط µ-law (انظر tools/build_pace_sounds.py). */
        fun read(input: InputStream): PaceClips {
            val b = input.use { it.readBytes() }
            val head = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN)
            var at = CLIPS * 4
            val c = List(CLIPS) { i ->
                val n = head.getInt(i * 4)
                ShortArray(n) { TABLE[b[at + it] + 128] }.also { at += n }
            }
            return PaceClips(c.subList(0, 5), c[5], c[6], c[7], c[8])
        }
    }
}

/** ما يُسمع في الجلسة: النبضة من طقم، والرنّة من طقم، والختام من طقم. */
class PaceBank(val pulse: PaceClips, val hundred: ShortArray, val end: ShortArray)

/** نبضة وُضعت في الصوت عند إطار معيّن، ورقمها في الجلسة. */
data class PaceBeat(val frame: Long, val count: Int)

/**
 * يصنع صوت الجلسة قطعة قطعة. الوقت هنا عدد عينات الصوت نفسه، لا ساعة الجهاز،
 * فلا تتأخر النبضات ولا تتراكم الأخطاء مهما طالت الجلسة. لا يعتمد على أندرويد، فيُختبر كاملًا.
 */
class PaceMixer(
    private val bank: PaceBank,
    @Volatile var perMinute: Double,
    @Volatile var pulseGain: Float,
    private val goal: Int,
    count: Int = 0,
    cue: Boolean = true,
    lead: Double = 1.5,
    private val random: Random = Random.Default,
    /** تقف الجلسة عند العدد، أو ترنّ عنده وتكمل. */
    private val stopAtGoal: Boolean = true,
    /** بلا صوت: المواضع والعدّ كما هي، والخارج لا يُسمع. */
    val muted: Boolean = false,
) {
    private class Voice(val data: ShortArray, val gain: Float, val at: Long)

    private val voices = ArrayList<Voice>()
    private var frame = 0L
    private var last = lead * PACE_RATE
    private var first = true
    private var take = -1

    /** آخر رقم وُضع في الصوت (قد يسبق ما سُمع بجزء من الثانية). */
    var scheduled = count
        private set

    /** الإطار الذي ينتهي عنده صوت الختام، بعد بلوغ العدد. */
    var endFrame: Long? = null
        private set

    val beats = ArrayDeque<PaceBeat>()

    init {
        if (cue) voices += Voice(bank.pulse.start, CUE_GAIN, 0)
    }

    fun render(out: ShortArray) {
        val until = frame + out.size
        while (endFrame == null) {
            // الفاصل يُحسب من آخر نبضة بالسرعة الحالية، فيسري تغيير السرعة من النبضة التالية
            val due = if (first) last else last + 60.0 * PACE_RATE / perMinute
            if (due >= until) break
            val at = maxOf(due, frame.toDouble())
            first = false
            last = at
            place(at.toLong())
        }
        for (i in out.indices) {
            var s = 0f
            val f = frame + i
            for (k in voices.indices) {
                val v = voices[k]
                val p = f - v.at
                if (!muted && p >= 0 && p < v.data.size) s += v.data[p.toInt()] * v.gain
            }
            out[i] = if (muted) hush() else s.coerceIn(-32768f, 32767f).toInt().toShort()
        }
        frame = until
        voices.removeAll { it.at + it.data.size <= frame }
    }

    private var seed = 1

    /**
     * «بدون صوت» ليس صمتًا تامًّا: رجفة بأصغر وحدة صوت، لا تُسمع ولو رفعتَ الصوت كله.
     * بعض الهواتف ترى الصمت التام تطبيقًا لا يعمل فتجمّده.
     */
    private fun hush(): Short {
        seed = seed * 1_103_515_245 + 12_345
        return ((seed ushr 16) % 3 - 1).toShort()
    }

    /** يقفز بالعدد حين تسبقنا الساعة، ومعه ما وُضع في الصوت ولم يُسمع بعد. */
    fun jump(n: Int) {
        if (n <= 0) return
        scheduled += n
        for (i in beats.indices) beats[i] = beats[i].let { it.copy(count = it.count + n) }
    }

    private fun place(at: Long) {
        // الساعة أوصلتنا إلى العدد تمامًا: يبقى الختام وحده، بلا نبضة زائدة
        if (goal > 0 && stopAtGoal && scheduled >= goal) {
            voices += Voice(bank.end, 1f, at)
            endFrame = at + bank.end.size
            return
        }
        scheduled++
        beats.addLast(PaceBeat(at, scheduled))
        var t = random.nextInt(bank.pulse.pulses.size)
        if (t == take) t = (t + 1) % bank.pulse.pulses.size
        take = t
        voices += Voice(bank.pulse.pulses[t], pulseGain * (0.94f + random.nextFloat() * 0.12f), at)
        if (goal > 0 && scheduled == goal) {
            val s = at + PACE_RATE / 20
            voices += Voice(bank.end, 1f, s)
            if (stopAtGoal) endFrame = s + bank.end.size
        } else if (scheduled % 100 == 0) {
            voices += Voice(bank.hundred, 1f, at + PACE_RATE / 50)
        }
    }

    companion object {
        const val CUE_GAIN = 0.8f
    }
}
