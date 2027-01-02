package app.wird

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Looper
import app.wird.data.IsgStore
import app.wird.data.WirdRepository
import app.wird.domain.Istighfar
import app.wird.domain.PacePhase
import app.wird.domain.PaceSession
import app.wird.domain.PaceStop
import app.wird.pace.PaceService
import app.wird.pace.PaceStore
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration

/** الخدمة نفسها بصوت وهمي: بلوغ العدد، والاتصال، والإيقاف من الإشعار، والحفظ بعلامة الإيقاع. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PaceServiceTest {
    private val ctx: Context get() = RuntimeEnvironment.getApplication()
    private fun intent(a: String) = Intent(ctx, PaceService::class.java).setAction(a)
    private val now get() = PaceStore.session.value

    @Before
    fun clean() = PaceStore.clear(ctx)

    @After
    fun after() = PaceStore.clear(ctx)

    private fun waitFor(what: String, ok: () -> Boolean) {
        val until = System.currentTimeMillis() + 20_000
        while (!ok()) {
            assertTrue("$what: $now", System.currentTimeMillis() < until)
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(5)
        }
    }

    private fun ready(goal: Int) = PaceStore.set(ctx, PaceSession(PacePhase.PAUSED, "2026-12-22", 2, 0, goal, 60.0))

    @Test
    fun countsToTheGoalThenWaitsForReview() {
        ready(120)
        val c = Robolectric.buildService(PaceService::class.java, intent(PaceService.ACTION_PLAY)).create().startCommand(0, 1)
        waitFor("goal") { now.phase == PacePhase.DONE }
        assertEquals(120, now.count)
        assertEquals(PaceStop.GOAL, now.stop)
        assertTrue("${now.seconds}", now.seconds in 119..122)
        c.destroy()
        assertEquals(120, now.count)
    }

    @Test
    fun callPausesAndResumeContinuesFromSameNumber() {
        ready(1_000_000)
        val c = Robolectric.buildService(PaceService::class.java, intent(PaceService.ACTION_PLAY)).create().startCommand(0, 1)
        waitFor("beats") { now.count >= 3 }
        val am = ctx.getSystemService(AudioManager::class.java)
        shadowOf(am).lastAudioFocusRequest.listener.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
        assertEquals(PacePhase.PAUSED, now.phase)
        assertEquals(PaceStop.CALL, now.stop)
        val held = now.count
        Thread.sleep(50)
        assertEquals(held, now.count)
        c.withIntent(intent(PaceService.ACTION_PLAY)).startCommand(0, 2)
        waitFor("resume") { now.count > held }
        c.withIntent(intent(PaceService.ACTION_FINISH)).startCommand(0, 3)
        assertEquals(PacePhase.DONE, now.phase)
        assertEquals(PaceStop.USER, now.stop)
        c.destroy()
    }

    @Test
    fun shortInterruptionResumesByItself() {
        ready(1_000_000)
        val c = Robolectric.buildService(PaceService::class.java, intent(PaceService.ACTION_PLAY)).create().startCommand(0, 1)
        waitFor("beats") { now.count >= 3 }
        val l = shadowOf(ctx.getSystemService(AudioManager::class.java)).lastAudioFocusRequest.listener
        l.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
        assertEquals(PacePhase.PAUSED, now.phase)
        val held = now.count
        l.onAudioFocusChange(AudioManager.AUDIOFOCUS_GAIN)
        assertEquals(PacePhase.RUNNING, now.phase)
        waitFor("back") { now.count > held }
        // فقدان دائم: تبقى متوقفة حتى يتابع صاحبها
        l.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS)
        l.onAudioFocusChange(AudioManager.AUDIOFOCUS_GAIN)
        assertEquals(PacePhase.PAUSED, now.phase)
        c.destroy()
    }

    @Test
    fun finishedSessionCanGoOnPastItsNumber() {
        ready(20)
        val c = Robolectric.buildService(PaceService::class.java, intent(PaceService.ACTION_PLAY)).create().startCommand(0, 1)
        waitFor("goal") { now.phase == PacePhase.DONE }
        c.withIntent(intent(PaceService.ACTION_MORE)).startCommand(0, 2)
        waitFor("more") { now.count > 30 }
        assertEquals(PacePhase.RUNNING, now.phase)
        c.withIntent(intent(PaceService.ACTION_FINISH)).startCommand(0, 3)
        assertEquals(PaceStop.USER, now.stop)
        c.destroy()
    }

    private fun quiet(on: Boolean) = IsgStore.save(ctx, IsgStore.load(ctx).let { it.copy(pace = it.pace.copy(muted = on)) })

    /** الهاتف في الجيب والشاشة مطفأة، والنظام يجمّد التطبيق عشر دقائق: الصوت يقف والساعة لا تقف. */
    private fun freeze(minutes: Long) = ShadowSystemClock.advanceBy(Duration.ofMinutes(minutes))

    @Test
    fun frozenSilentSessionCatchesUpWithTheClock() {
        quiet(true)
        PaceStore.set(ctx, PaceSession(PacePhase.PAUSED, "2027-01-01", 2, 0, 0, 58.4, stopAtGoal = false))
        val c = Robolectric.buildService(PaceService::class.java, intent(PaceService.ACTION_PLAY)).create().startCommand(0, 1)
        waitFor("beats") { now.count >= 55 }
        freeze(10)
        waitFor("catch up") { now.filled > 0 }
        assertTrue("${now.filled}", now.filled in 580..584)
        assertTrue(now.count >= 55 + now.filled)
        assertEquals(0, now.missed)
        c.withIntent(intent(PaceService.ACTION_FINISH)).startCommand(0, 2)
        assertEquals(PacePhase.DONE, now.phase)
        c.destroy()
        quiet(false)
    }

    @Test
    fun frozenSilentSessionStopsExactlyAtItsNumber() {
        quiet(true)
        PaceStore.set(ctx, PaceSession(PacePhase.PAUSED, "2027-01-01", 2, 0, 90_000, 60.0))
        val c = Robolectric.buildService(PaceService::class.java, intent(PaceService.ACTION_PLAY)).create().startCommand(0, 1)
        waitFor("beats") { now.count >= 3 }
        freeze(60L * 40)
        waitFor("goal") { now.phase == PacePhase.DONE }
        assertEquals(90_000, now.count)
        assertEquals(PaceStop.GOAL, now.stop)
        c.destroy()
        quiet(false)
    }

    @Test
    fun frozenSoundSessionAsksInsteadOfAdding() {
        ready(1_000_000)
        val c = Robolectric.buildService(PaceService::class.java, intent(PaceService.ACTION_PLAY)).create().startCommand(0, 1)
        waitFor("beats") { now.count >= 3 }
        freeze(5)
        waitFor("missed") { now.missed > 0 }
        assertTrue("${now.missed}", now.missed in 295..300)
        assertEquals(0, now.filled)
        val before = now
        c.withIntent(intent(PaceService.ACTION_TAKE)).startCommand(0, 2)
        assertEquals(0, now.missed)
        assertTrue(now.count >= before.count + before.missed)
        val taken = now.count
        waitFor("goes on") { now.count > taken }
        c.withIntent(intent(PaceService.ACTION_FINISH)).startCommand(0, 3)
        c.destroy()
    }

    /** أُغلق التطبيق كله وسط جلسة صامتة: تعود وحدها وفيها ما مضى. */
    @Test
    fun killedSilentSessionComesBackByItself() {
        quiet(true)
        PaceStore.set(ctx, PaceSession(PacePhase.RUNNING, "2027-01-01", 2, 137, 0, 60.0, stopAtGoal = false, muted = true))
        PaceStore.forget()
        freeze(5)
        PaceStore.restore(ctx)
        assertEquals(PaceStop.KILLED, now.stop)
        assertEquals(300, now.missed)
        assertTrue(PaceStore.revivable(ctx))
        val c = Robolectric.buildService(PaceService::class.java).create()
        c.get().onStartCommand(null, 0, 1)
        assertEquals(PacePhase.RUNNING, now.phase)
        assertTrue("$now", now.count >= 437)
        assertEquals(300, now.filled)
        c.withIntent(intent(PaceService.ACTION_FINISH)).startCommand(0, 2)
        c.destroy()
        quiet(false)
    }

    @Test
    fun killedSessionWaitsOnceItsOwnerSawItOrTimePassed() {
        val s = PaceSession(PacePhase.RUNNING, "2027-01-01", 2, 137, 0, 60.0, stopAtGoal = false)
        PaceStore.set(ctx, s)
        PaceStore.forget()
        PaceStore.restore(ctx)
        assertTrue(PaceStore.revivable(ctx))
        PaceStore.seen = true
        assertEquals(false, PaceStore.revivable(ctx))
        PaceStore.clear(ctx)
        PaceStore.set(ctx, s)
        PaceStore.forget()
        freeze(60)
        PaceStore.restore(ctx)
        assertEquals(false, PaceStore.revivable(ctx))
        assertEquals(137, now.count)
        assertEquals(3_600, now.offer)
    }

    @Test
    fun systemKillIsToldWithItsNumber() {
        // عاد التطبيق بعد إغلاق مفاجئ: النظام يعيد الخدمة بلا طلب
        shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        PaceStore.set(ctx, PaceSession(PacePhase.RUNNING, "2026-12-22", 2, 137, 1_000, 60.0).recovered())
        Robolectric.buildService(PaceService::class.java).create().get().onStartCommand(null, 0, 1)
        val n = shadowOf(ctx.getSystemService(android.app.NotificationManager::class.java)).allNotifications.single()
        assertEquals("انتهت الجلسة عند 137", n.extras.getString(android.app.Notification.EXTRA_TITLE))
        assertEquals("pace_stop", n.channelId)
        assertEquals(137, now.count)
    }

    @Test
    fun savedCountIsMarkedAsPaced() = runBlocking {
        val repo = WirdRepository.get(ctx)
        val day = "2026-12-22"
        repo.istighfar(day, 2, 50, 5_000)
        repo.addPaced(day, 2, 300, 375, 5_000)
        assertEquals(350, repo.dhikrCount(day, Istighfar.TOTAL))
        assertEquals(350, repo.dhikrCount(day, Istighfar.slotKey(2)))
        assertEquals(300, repo.dhikrCount(day, Istighfar.PACED))
        assertEquals(375, repo.dhikrCount(day, Istighfar.SECONDS))
    }
}
