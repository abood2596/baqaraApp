package app.wird.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import app.wird.MainActivity
import app.wird.R
import app.wird.data.IsgStore
import app.wird.data.WirdRepository
import app.wird.data.appDay
import app.wird.domain.Fmt
import app.wird.domain.Istighfar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** ويدجت الاستغفار: عدد اليوم من الهدف والإجمالي، ولمسة تفتح المسبحة. يقرأ من الجهاز فقط. */
class IstighfarWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                update(context, manager, ids)
            } catch (_: Exception) {
                // لا يُسقط خطأٌ في الخلفية التطبيقَ كله
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val EXTRA_OPEN = "app.wird.OPEN_ISG"
        const val OPEN_NEXT = "next"

        suspend fun refresh(context: Context) {
            val m = AppWidgetManager.getInstance(context)
            val ids = m.getAppWidgetIds(ComponentName(context, IstighfarWidget::class.java))
            if (ids.isNotEmpty()) update(context, m, ids)
        }

        private suspend fun update(context: Context, m: AppWidgetManager, ids: IntArray) {
            val repo = WirdRepository.get(context)
            val key = Fmt.key(repo.currentSettings().appDay())
            val count = repo.dhikrCount(key, Istighfar.TOTAL)
            val total = repo.dhikrSum(Istighfar.TOTAL)
            val goal = IsgStore.load(context).settings.goal.coerceAtLeast(1)
            val open = Intent(context, MainActivity::class.java)
                .putExtra(EXTRA_OPEN, OPEN_NEXT)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            val pi = PendingIntent.getActivity(
                context, 7, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            val v = RemoteViews(context.packageName, R.layout.widget_istighfar).apply {
                setTextViewText(R.id.w_count, Istighfar.num(count))
                setTextViewText(R.id.w_goal, "من ${Istighfar.num(goal)}" + if (count >= goal) " · تمّ وردك" else "")
                setProgressBar(R.id.w_bar, 1000, ((count.toLong() * 1000) / goal).toInt().coerceIn(0, 1000), false)
                setTextViewText(R.id.w_total, "الإجمالي ${Istighfar.num(total)}")
                setOnClickPendingIntent(R.id.w_root, pi)
            }
            m.updateAppWidget(ids, v)
        }
    }
}
