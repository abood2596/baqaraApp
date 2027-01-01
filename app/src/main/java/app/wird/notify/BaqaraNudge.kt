package app.wird.notify

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.wird.MainActivity
import app.wird.R
import app.wird.data.SettingsEntity
import app.wird.data.WirdRepository
import app.wird.data.appDay
import app.wird.data.timesFor
import app.wird.domain.Fmt
import app.wird.domain.Insights
import app.wird.domain.Istighfar
import app.wird.domain.Mushaf
import app.wird.domain.Reading
import app.wird.domain.Readings
import app.wird.ui.screens.MushafPrefs
import app.wird.widget.IstighfarWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * تذكير البقرة: بعد العصر بنصف ساعة، إن لم تُسجَّل بقرة اليوم بعد.
 * يُفتح من الإشعار على سورة البقرة في المصحف، من حيث وصلت فيها.
 */
object BaqaraNudge {
    private const val ID = 104
    private const val ACTION = "app.wird.BAQARA_NUDGE"
    private const val PREFS = "wird_ui"
    private const val KEY = "baqara_nudge"
    const val AFTER_ASR_MIN = 30

    fun isOn(c: Context): Boolean = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY, true)
    fun setOn(c: Context, on: Boolean) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY, on).apply()

    /** الموعد القادم: عصر اليوم + نصف ساعة إن لم يمضِ، وإلا عصر الغد. */
    fun next(s: SettingsEntity, now: LocalDateTime): LocalDateTime {
        fun at(d: LocalDate) = d.atStartOfDay().plusMinutes(s.timesFor(d).asr.toLong() + AFTER_ASR_MIN)
        val today = at(now.toLocalDate())
        return if (today.isAfter(now)) today else at(now.toLocalDate().plusDays(1))
    }

    fun schedule(context: Context, s: SettingsEntity) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = PendingIntent.getBroadcast(
            context,
            ID,
            Intent(context, BaqaraNudgeReceiver::class.java).setAction(ACTION),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        am.cancel(pi)
        if (!isOn(context)) return
        val ms = next(s, LocalDateTime.now()).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        if (Reminders.canExact(context)) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi)
        } else {
            am.setWindow(AlarmManager.RTC_WAKEUP, ms, 10 * 60_000L, pi)
        }
    }

    fun show(context: Context, full: List<Reading> = emptyList()) {
        if (!Reminders.canNotify(context)) return
        val page = MushafPrefs.baqara(context)
        val left = Mushaf.BAQARA_LAST - page + 1
        val minutes = Insights.baqaraMinutes(left, full)
        val text = if (minutes != null) {
            // من وقتك أنت: كم صفحة وكم دقيقة
            (if (page > Mushaf.BAQARA_FIRST) "بقي من البقرة ${Fmt.pages(left)}، " else "البقرة بانتظارك اليوم، ") + "نحو ${Istighfar.durationMinutes(minutes)} على قراءتك المعتادة."
        } else if (page > Mushaf.BAQARA_FIRST) {
            "ما قرأت البقرة اليوم بعد. كمّلها من الصفحة ${page - Mushaf.BAQARA_FIRST + 1} من ${Mushaf.BAQARA} في المصحف."
        } else {
            "ما قرأت البقرة اليوم بعد. افتحها من المصحف، ولو على دفعات حتى المغرب والعشاء."
        }
        val open = PendingIntent.getActivity(
            context,
            ID,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(IstighfarWidget.EXTRA_OPEN, "baqara"),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, Reminders.CHANNEL)
            .setSmallIcon(R.drawable.ic_notify)
            .setColor(0xFFFF5A1F.toInt())
            .setContentTitle("سورة البقرة")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .addAction(0, "افتحها من المصحف", open)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(ID, n)
        } catch (_: SecurityException) {
            // أُلغي الإذن بين الفحص والإرسال
        }
    }
}

class BaqaraNudgeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val app = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val repo = WirdRepository.get(app)
                val s = repo.currentSettings()
                val read = (repo.day(Fmt.key(s.appDay()))?.baqara ?: 0) > 0
                if (BaqaraNudge.isOn(app) && !read) BaqaraNudge.show(app, runCatching { Readings.full(repo.acts()) }.getOrDefault(emptyList()))
                BaqaraNudge.schedule(app, s)
            } catch (_: Exception) {
                // لا يُسقط خطأٌ في الخلفية التطبيقَ كله
            } finally {
                pending.finish()
            }
        }
    }
}
