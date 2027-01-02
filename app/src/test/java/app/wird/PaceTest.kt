package app.wird

import app.wird.domain.IsgData
import app.wird.domain.Istighfar
import app.wird.domain.Pace
import app.wird.domain.PaceMeasure
import app.wird.domain.PacePhase
import app.wird.domain.PaceSession
import app.wird.domain.PaceSettings
import app.wird.domain.PaceStop
import app.wird.domain.SpeedTest
import app.wird.pace.PACE_RATE
import app.wird.pace.PaceBank
import app.wird.pace.PaceBeat
import app.wird.pace.PaceClips
import app.wird.pace.PaceMixer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs
import kotlin.random.Random

/** «بلا لمس»: القياس، ودقة توقيت النبضات، والرنّة والختام، وملفات الأصوات. */
class PaceTest {
    private fun clip(n: Int, v: Short) = ShortArray(n) { v }
    private val clips = PaceClips(List(5) { clip(200, (100 + it).toShort()) }, clip(10, 0), clip(10, 0), clip(300, 5000), clip(4000, 9000))
    private val bank = PaceBank(clips, clips.hundred, clips.end)

    private fun mixer(rate: Double, goal: Int, count: Int = 0) =
        PaceMixer(bank, rate, 1f, goal, count, cue = false, lead = 1.5, random = Random(3))

    /** يشغّل المازج حتى ينتهي أو تنقضي المدة، ويعيد النبضات والصوت. */
    private fun run(m: PaceMixer, seconds: Int, block: Int = PACE_RATE / 20): Pair<List<PaceBeat>, ShortArray> {
        val out = ShortArray(seconds * PACE_RATE / block * block)
        val b = ShortArray(block)
        for (i in 0 until out.size / block) {
            m.render(b)
            b.copyInto(out, i * block)
        }
        return m.beats.toList() to out
    }

    @Test
    fun rateComesFromTapTimesNotFromTheClock() {
        // 24 فاصلًا، كل فاصل 1.25 ثانية = 48 في الدقيقة، ولو انتهت الجولة بين نقرتين
        val taps = List(25) { 5_000L + it * 1_250L }
        assertEquals(48.0, Pace.perMinute(taps)!!, 0.001)
        assertNull(Pace.perMinute(taps.take(Pace.MIN_TAPS - 1)))
        assertNull(Pace.perMinute(List(20) { 100L }))
    }

    @Test
    fun medianIgnoresOneOddRound() {
        val m = PaceMeasure("", listOf(47.0, 80.0, 48.0))
        assertEquals(48.0, m.perMinute, 0.0)
        assertTrue(m.spread > Pace.WIDE_SPREAD)
        assertTrue(PaceMeasure("", listOf(47.0, 49.0, 48.0)).spread < Pace.WIDE_SPREAD)
    }

    @Test
    fun noAssumedSpeedBeforeMeasuring() {
        assertNull(Pace.rate(IsgData()))
        // ضبط يدوي بلا قياس لا يصير سرعة
        assertNull(Pace.rate(IsgData(pace = PaceSettings(tuned = 60.0))))
        assertEquals("47.6", Pace.label(47.6))
        assertEquals("48", Pace.label(48.0))
        assertEquals(49.0, Pace.step(47.6, 1), 0.0)
    }

    @Test
    fun existingSpeedTestsAreEnough() {
        val tests = listOf(SpeedTest("2026-12-22T14:28:00", 100, 100_670), SpeedTest("2026-12-22T14:31:00", 100, 104_770))
        val b = Pace.base(null, tests)!!
        assertTrue(b.fromTests)
        assertEquals("58.4", Pace.label(b.perMinute))
        // الرقم نفسه الذي تعرضه صفحة «قياس السرعة»
        assertEquals(Istighfar.rate(tests)!!, b.perMinute, 0.0)
        assertEquals(2, b.parts.size)
    }

    @Test
    fun oddTestsDoNotCount() {
        val short = SpeedTest("2026-12-22T14:00:00", 30, 12_000)
        val few = SpeedTest("2026-12-22T14:01:00", 9, 60_000)
        val wild = SpeedTest("2026-12-22T14:02:00", 400, 60_000)
        assertNull(Pace.base(null, listOf(short, few, wild)))
        val good = SpeedTest("2026-12-22T13:00:00", 60, 60_000)
        assertEquals(60.0, Pace.base(null, listOf(good, short, few, wild))!!.perMinute, 0.0)
    }

    @Test
    fun newestMeasurementWins() {
        val m = PaceMeasure("2026-12-22T15:00:00", listOf(47.0, 48.0, 49.0))
        val before = SpeedTest("2026-12-22T14:31:00", 100, 100_000)
        val after = SpeedTest("2026-12-22T16:00:00", 100, 100_000)
        assertEquals(48.0, Pace.base(m, listOf(before))!!.perMinute, 0.0)
        assertEquals(60.0, Pace.base(m, listOf(after))!!.perMinute, 0.0)
        assertEquals(55.0, Pace.rate(IsgData(tests = listOf(before), pace = PaceSettings(measure = m, tuned = 55.0)))!!, 0.0)
    }

    @Test
    fun beatsNeverDrift() {
        // ساعة كاملة بسرعة لا تقسم العينات بلا باقٍ: النبضة الأخيرة في موضعها بأقل من مللي ثانية
        val rate = 47.3
        val m = mixer(rate, goal = 100_000)
        val b = ShortArray(PACE_RATE)
        repeat(3_600) { m.render(b) }
        val beats = m.beats.toList()
        assertEquals((3_600 - 1.5) * rate / 60, beats.size.toDouble(), 1.0)
        val ideal = 1.5 * PACE_RATE + (beats.size - 1) * 60.0 * PACE_RATE / rate
        assertTrue(abs(beats.last().frame - ideal) < PACE_RATE / 1000.0)
        assertEquals(beats.size, beats.last().count)
    }

    @Test
    fun paceChangeStartsFromTheNextBeat() {
        val m = mixer(60.0, 1_000)
        run(m, 5)
        m.perMinute = 30.0
        run(m, 10)
        val gaps = m.beats.zipWithNext { a, b -> b.frame - a.frame }
        assertTrue(gaps.all { abs(it - PACE_RATE) <= 1 || abs(it - 2 * PACE_RATE) <= 1 })
        assertEquals(gaps.sorted(), gaps)
    }

    @Test
    fun chimeOnHundredAndEndOnGoal() {
        val (beats, out) = run(mixer(120.0, goal = 102, count = 97), 6)
        assertEquals(listOf(98, 99, 100, 101, 102), beats.map { it.count })
        fun peak(b: PaceBeat) = (b.frame.toInt() until b.frame.toInt() + 5_000).maxOf { out[it].toInt() }
        assertTrue(peak(beats[1]) < 200)
        assertTrue(peak(beats[2]) in 4_900..5_300)
        assertTrue(peak(beats[4]) in 8_900..9_300)
    }

    @Test
    fun stopsAtGoalAndResumesFromSameNumber() {
        val m = mixer(100.0, goal = 5, count = 3)
        val (beats, out) = run(m, 10)
        assertEquals(listOf(4, 5), beats.map { it.count })
        assertEquals(beats.last().frame + PACE_RATE / 20 + clips.end.size, m.endFrame)
        assertTrue(out.drop(m.endFrame!!.toInt()).all { it.toInt() == 0 })
    }

    @Test
    fun openSessionRingsAtItsNumberAndGoesOn() {
        val m = PaceMixer(bank, 120.0, 1f, 5, 0, cue = false, random = Random(3), stopAtGoal = false)
        val (beats, out) = run(m, 10)
        assertNull(m.endFrame)
        assertTrue(beats.size > 12)
        fun peak(b: PaceBeat) = (b.frame.toInt() until b.frame.toInt() + 5_000).maxOf { out[it].toInt() }
        assertTrue(peak(beats[4]) in 8_900..9_300)
        assertTrue(peak(beats[7]) < 200)
        // بلا عدد: لا ختام
        val free = PaceMixer(bank, 120.0, 1f, 0, 0, cue = false, random = Random(3), stopAtGoal = false)
        assertTrue(run(free, 10).second.maxOf { it.toInt() } < 200)
        assertEquals("240 وزيادة 10", Pace.ofGoal(250, 240))
        assertEquals("بلا عدد محدد", Pace.ofGoal(250, 0))
    }

    @Test
    fun samePulseTakeNeverRepeats() {
        val m = PaceMixer(bank, 150.0, 1f, 1_000, cue = false, random = Random(1))
        val (beats, out) = run(m, 60)
        // مستوى النسخة يتغير قليلًا عشوائيًا، فنقارن الموجة نفسها في نبضتين متتاليتين
        val seen = beats.dropLast(1).map { out[it.frame.toInt() + 50] }
        assertTrue(seen.toSet().size > 5)
        assertNotEquals(seen[0], seen[1])
    }

    @Test
    fun bundledSoundsDecode() {
        for (k in listOf("habba", "qatra", "zaytoun", "nafas")) {
            val c = PaceClips.read(File("src/main/res/raw/pace_$k.bin").inputStream())
            assertEquals(5, c.pulses.size)
            for (p in c.pulses) {
                assertTrue("$k pulse ${p.size}", p.size in PACE_RATE / 5..PACE_RATE)
                val top = p.maxOf { abs(it.toInt()) }
                assertTrue("$k peak $top", top in 4_000..32_000)
                assertTrue("$k ends quiet", abs(p.last().toInt()) < 200)
            }
            assertTrue(c.end.size > c.hundred.size && c.hundred.size > c.start.size)
        }
    }

    @Test
    fun killedSessionKeepsItsCount() {
        val s = PaceSession(PacePhase.RUNNING, "2026-12-22", 2, 340, 1_000, 48.0, 425)
        val r = s.recovered()
        assertEquals(PacePhase.DONE, r.phase)
        assertEquals(340, r.count)
        assertEquals(PaceStop.KILLED, r.stop)
        assertEquals(PaceSession(), s.copy(count = 0).recovered())
    }

    /** الهاتف جمّد التطبيق والشاشة مطفأة: ما فات يُحسب من ساعة الجهاز، لا من الصوت الذي وقف. */
    @Test
    fun clockGivesTheCountTheScreenMissed() {
        // جلسته هو: 58.4 في الدقيقة، وقفت عند 55، ومشى بعدها عشر دقائق
        assertEquals(584, Pace.gap(600_000, 58.4).count)
        assertEquals(600, Pace.gap(600_000, 58.4).seconds)
        // تقف عند عددها ولا تتجاوزه
        assertEquals(45, Pace.gap(600_000, 58.4, left = 45).count)
        assertEquals(0, Pace.gap(600_000, 58.4, left = 0).count)
        // وبلا عدد لا تعدّ أكثر من ساعتين وصاحبها غائب
        assertEquals(7_200, Pace.gap(20 * 3_600_000L, 60.0).count)
        assertEquals(60, Pace.gap(20 * 3_600_000L, 60.0, secondsLeft = 60).count)
        assertEquals(0, Pace.gap(-5, 60.0).count)
        assertEquals(0, Pace.gap(900, 60.0).count)
    }

    @Test
    fun killedWhileCountingOffersWhatTheClockSaw() {
        val s = PaceSession(PacePhase.RUNNING, "2027-01-01", 2, 55, 0, 60.0, 57, mark = 1_000_000, boot = 7)
        val r = s.recovered(now = 1_600_000, boot = 7)
        assertEquals(55, r.count)
        assertEquals(600, r.missed)
        assertEquals(655, r.settled(true).count)
        assertEquals(657, r.settled(true).seconds)
        assertEquals(55, r.settled(false).count)
        assertEquals(0, r.settled(false).missed)
        // أُعيد تشغيل الجهاز: ساعته بدأت من جديد، فلا نخترع عددًا
        assertEquals(0, s.recovered(now = 1_600_000, boot = 8).missed)
        // كانت متوقفة بيده: لم يفته شيء
        assertEquals(0, s.copy(phase = PacePhase.PAUSED).recovered(now = 1_600_000, boot = 7).missed)
        // والعرض لا يتجاوز عددًا تقف عنده
        assertEquals(45, s.copy(goal = 100).recovered(now = 1_600_000, boot = 7).offer)
    }

    @Test
    fun wakesForTheNextHundredOrTheGoal() {
        val s = PaceSession(PacePhase.RUNNING, "2027-01-01", 2, 55, 0, 60.0)
        assertEquals(45_400, Pace.wakeIn(s))
        assertEquals(30_400, Pace.wakeIn(s.copy(goal = 85)))
        assertEquals(20_000, Pace.wakeIn(s.copy(count = 99)))
        assertEquals(180_000, Pace.wakeIn(s.copy(count = 0, perMinute = 20.0)))
    }

    @Test
    fun jumpMovesTheCountButNotTheRhythm() {
        val m = mixer(60.0, 0)
        val (a, _) = run(m, 10)
        m.beats.clear()
        m.jump(584)
        val (b, _) = run(m, 10)
        assertEquals(a.last().count + 585, b.first().count)
        assertEquals(PACE_RATE.toLong(), b.first().frame - a.last().frame)
    }

    /** الساعة أوصلتنا إلى العدد: الختام وحده، ولا عدّة بعده. */
    @Test
    fun jumpToTheGoalAddsNoBeatAfterIt() {
        val m = mixer(60.0, 100)
        run(m, 10)
        m.beats.clear()
        m.jump(100 - m.scheduled)
        val (after, _) = run(m, 5)
        assertEquals(emptyList<Any>(), after)
        assertEquals(100, m.scheduled)
        assertTrue(m.endFrame != null)
    }

    @Test
    fun pacedCountStaysMarkedAndNeverExceedsTotal() {
        val row = mapOf(Istighfar.TOTAL to 500, Istighfar.PACED to 300)
        assertEquals(300, Istighfar.day("2026-12-22", row, 5_000).paced)
        assertEquals(100, Istighfar.day("2026-12-22", row + (Istighfar.TOTAL to 100), 5_000).paced)
        assertEquals(350, Pace.suggestGoal(650, 1_000, 2_150, 5_000, 2))
        // 900 من الألف: الباقي 100. وإن لم يبق شيء فالجلسة بلا عدد، لا مئة
        assertEquals(100, Pace.suggestGoal(900, 1_000, 900, 5_000, 2))
        assertEquals(0, Pace.suggestGoal(1_000, 1_000, 2_150, 5_000, 2))
        assertEquals(1_000, Pace.suggestGoal(0, 0, 2_150, 5_000, null))
    }

    /** «بدون صوت»: العدّ نفسه في المواضع نفسها، ولا يخرج أي صوت، ويقف عند العدد. */
    @Test
    fun silentSessionCountsTheSameAndMakesNoSound() {
        val loud = mixer(60.0, 120)
        val quiet = PaceMixer(bank, 60.0, 1f, 120, 0, cue = true, lead = 1.5, random = Random(3), muted = true)
        val (a, _) = run(loud, 130)
        val (b, out) = run(quiet, 130)
        assertEquals(a, b)
        assertEquals(loud.endFrame, quiet.endFrame)
        // رجفة بأصغر وحدة: لا تُسمع، ولا يراها الهاتف صمتًا تامًّا فيجمّد التطبيق
        assertTrue(out.all { it in -1..1 })
        assertTrue(out.any { it.toInt() != 0 })
    }
}
