package app.wird.pace

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import app.wird.domain.Pace
import app.wird.domain.PacePhase
import app.wird.domain.PaceSession
import app.wird.notify.Reminders

/**
 * منبّه صامت يرافق الجلسة. الهاتف الذي يجمّد التطبيقات في الجيب يوقظها لمنبّهاتها،
 * فيلحق العدّاد بالساعة وتصلك هزّة المئة في وقتها. وإن أُغلق التطبيق كله عادت به الجلسة من حيث وصلت الساعة.
 */
object PaceTick {
    private const val ID = 301
    private const val ACTION = "app.wird.PACE_TICK"

    fun arm(context: Context, s: PaceSession) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val at = SystemClock.elapsedRealtime() + Pace.wakeIn(s)
        runCatching {
            if (Reminders.canExact(context)) {
                am.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, pending(context))
            } else {
                am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, pending(context))
            }
        }
    }

    fun cancel(context: Context) {
        context.getSystemService(AlarmManager::class.java)?.cancel(pending(context))
    }

    private fun pending(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context, ID, Intent(context, PaceTickReceiver::class.java).setAction(ACTION),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}

class PaceTickReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val s = PaceStore.session.value
        when {
            s.phase == PacePhase.RUNNING -> {
                PaceTick.arm(app, s)
                // لحظتان يبقى فيهما التطبيق مستيقظًا، فيقرأ خيط العدّ الساعة ويلحق بها
                val pending = goAsync()
                Handler(Looper.getMainLooper()).postDelayed({ pending?.finish() }, 2_000)
            }
            PaceStore.revivable(app) -> PaceService.revive(app)
        }
    }
}
