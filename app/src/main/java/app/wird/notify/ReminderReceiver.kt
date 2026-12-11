package app.wird.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.wird.data.WirdRepository
import app.wird.data.appDay
import app.wird.domain.DayClock
import app.wird.domain.Fmt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** يُطلق التنبيه، أو يسجّل الإنجاز من زر «تمّ» في الإشعار. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val r = Reminder.byKey(intent.getStringExtra(Reminders.EXTRA_KIND)) ?: return
        val pending = goAsync()
        val app = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val repo = WirdRepository.get(app)
                val s = repo.currentSettings()
                val day = s.appDay()
                val key = Fmt.key(day)
                when (intent.action) {
                    Reminders.ACTION_FIRE -> {
                        // لا نذكّر بما أُنجز، ولا بالكهف في غير الجمعة
                        val done = repo.day(key)?.has(r.habit) == true
                        val wrongDay = r == Reminder.KAHF && !DayClock.isFriday(day)
                        if (r.isOn(s) && !done && !wrongDay) Reminders.show(app, r)
                        Reminders.schedule(app, s)
                    }
                    Reminders.ACTION_DONE -> {
                        repo.setHabit(key, r.habit, true)
                        Reminders.dismiss(app, r)
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }
}
