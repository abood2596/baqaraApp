package app.wird.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.wird.data.WirdRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** يعيد جدولة التنبيهات بعد إعادة التشغيل أو تغيّر الوقت أو التحديث أو منح إذن التوقيت الدقيق. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val app = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                Reminders.schedule(app, WirdRepository.get(app).currentSettings())
            } catch (_: Exception) {
                // لا يُسقط خطأٌ في الخلفية التطبيقَ كله
            } finally {
                pending.finish()
            }
        }
    }
}
