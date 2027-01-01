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
        scope.launch {
            val repo = WirdRepository.get(this@WirdApp)
            runCatching { repo.dailySnapshot() }
            // ونسخة في المجلد الخارجي إن اختاره صاحبها
            runCatching { repo.outsideSnapshot() }
            runCatching { Shortcuts.publish(this@WirdApp) }
        }
    }

    fun rescheduleReminders() {
        scope.launch { runCatching { Reminders.schedule(this@WirdApp, WirdRepository.get(this@WirdApp).currentSettings()) } }
    }
}
