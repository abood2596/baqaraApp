package app.wird

import android.app.Application
import app.wird.data.WirdRepository
import app.wird.notify.Reminders
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class WirdApp : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        Reminders.createChannel(this)
        app.wird.pace.PaceStore.restore(this)
        rescheduleReminders()
        // نسخة احتياطية يومية تلقائية على الجهاز (آخر سبعة أيام)
        scope.launch { runCatching { WirdRepository.get(this@WirdApp).dailySnapshot() } }
    }

    fun rescheduleReminders() {
        scope.launch { runCatching { Reminders.schedule(this@WirdApp, WirdRepository.get(this@WirdApp).currentSettings()) } }
    }
}
