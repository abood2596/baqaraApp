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
import app.wird.data.IsgStore
import app.wird.data.SettingsEntity
import app.wird.data.WirdRepository
import app.wird.data.appDay
import app.wird.data.timesFor
import app.wird.domain.Fmt
import app.wird.domain.IsgSettings
import app.wird.domain.Istighfar
import app.wird.widget.IstighfarWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * تذكير جلسات الاستغفار (اختياري): عند بداية وقت كل جلسة بعشر دقائق، إن لم تكتمل بعد.
 * ومعه تحديث الويدجت عند الفجر كل يوم، فيبدأ اليوم الجديد بصفر في وقته.
 */
object IsgReminders {
    private const val ACTION_SLOT = "app.wird.ISG_SLOT"
    private const val ACTION_FAJR = "app.wird.ISG_FAJR"
    private const val EXTRA_SLOT = "slot"
    private const val ID_SLOT = 201
    private const val ID_FAJR = 202
    private const val NOTE_BASE = 210
    const val DELAY_MIN = 10

    /** موعد التذكير القادم: أول جلسة لها هدف تبدأ بعد الآن، اليوم أو غدًا. */
    fun next(s: SettingsEntity, isg: IsgSettings, now: LocalDateTime): Pair<LocalDateTime, Int>? {
        for (offset in 0L..1L) {
            val date = now.toLocalDate().plusDays(offset)
            val starts = Istighfar.slotStarts(s.timesFor(date))
            starts.forEachIndexed { i, m ->
                if (isg.slots[i] <= 0) return@forEachIndexed
                val at = date.atStartOfDay().plusMinutes((m + DELAY_MIN).toLong())
                if (at.isAfter(now)) return at to i
            }
        }
        return null
    }

    /** الفجر القادم بعد الآن، لتحديث الويدجت. */
    fun nextFajr(s: SettingsEntity, now: LocalDateTime): LocalDateTime {
        val today = now.toLocalDate().atStartOfDay().plusMinutes(s.timesFor(now.toLocalDate()).fajr.toLong() + 1)
        if (today.isAfter(now)) return today
        val d = now.toLocalDate().plusDays(1)
        return d.atStartOfDay().plusMinutes(s.timesFor(d).fajr.toLong() + 1)
    }

    fun schedule(context: Context, s: SettingsEntity) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val isg = IsgStore.load(context).settings
        val now = LocalDateTime.now()
        val slotPi = pending(context, ACTION_SLOT, ID_SLOT, null)
        am.cancel(slotPi)
        if (isg.remind) {
            next(s, isg, now)?.let { (at, slot) ->
                set(context, am, at, pending(context, ACTION_SLOT, ID_SLOT, slot))
            }
        }
        set(context, am, nextFajr(s, now), pending(context, ACTION_FAJR, ID_FAJR, null))
    }

    private fun set(context: Context, am: AlarmManager, at: LocalDateTime, pi: PendingIntent) {
        val ms = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        if (Reminders.canExact(context)) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi)
        } else {
            am.setWindow(AlarmManager.RTC_WAKEUP, ms, 10 * 60_000L, pi)
        }
    }

    private fun pending(context: Context, action: String, id: Int, slot: Int?): PendingIntent = PendingIntent.getBroadcast(
        context,
        id,
        Intent(context, IsgReminderReceiver::class.java).setAction(action).apply { if (slot != null) putExtra(EXTRA_SLOT, slot) },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    internal suspend fun handle(context: Context, intent: Intent) {
        val repo = WirdRepository.get(context)
        val s = repo.currentSettings()
        when (intent.action) {
            ACTION_SLOT -> {
                val slot = intent.getIntExtra(EXTRA_SLOT, -1)
                val isg = IsgStore.load(context).settings
                if (isg.remind && slot in Istighfar.SLOTS.indices) {
                    val key = Fmt.key(s.appDay())
                    val done = repo.dhikrCount(key, Istighfar.slotKey(slot))
                    val target = isg.slots[slot]
                    if (target > 0 && done < target) show(context, slot, target - done, target)
                }
            }
            ACTION_FAJR -> runCatching { IstighfarWidget.refresh(context) }
        }
        schedule(context, s)
    }

    private fun show(context: Context, slot: Int, left: Int, target: Int) {
        if (!Reminders.canNotify(context)) return
        val open = PendingIntent.getActivity(
            context,
            NOTE_BASE + slot,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(IstighfarWidget.EXTRA_OPEN, "counter:$slot"),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val text = if (left == target) {
            "وقت جلستك: ${Istighfar.num(target)} استغفار. افتح المسبحة."
        } else {
            "بقي ${Istighfar.num(left)} من ${Istighfar.num(target)}. افتح المسبحة."
        }
        val n = NotificationCompat.Builder(context, Reminders.CHANNEL)
            .setSmallIcon(R.drawable.ic_notify)
            .setColor(0xFFFF5A1F.toInt())
            .setContentTitle("جلسة الاستغفار ${Istighfar.SLOTS[slot]}")
            .setContentText(text)
            .setContentIntent(open)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .build()
        // تذكير واحد للاستغفار في كل مرة: الجلسة الجديدة تحل محل السابقة (نفس الرقم)
        try {
            NotificationManagerCompat.from(context).notify(NOTE_BASE, n)
        } catch (_: SecurityException) {
        }
    }
}

class IsgReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val app = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                IsgReminders.handle(app, intent)
            } catch (_: Exception) {
                // لا يُسقط خطأٌ في الخلفية التطبيقَ كله
            } finally {
                pending.finish()
            }
        }
    }
}
