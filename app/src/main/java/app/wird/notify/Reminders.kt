package app.wird.notify

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.wird.MainActivity
import app.wird.R
import app.wird.data.SettingsEntity
import app.wird.domain.Habit
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** التنبيهات الثلاثة: الضحى يوميًا، والملك قبل النوم، والكهف يوم الجمعة. */
enum class Reminder(
    val id: Int,
    val key: String,
    val habit: Habit,
    val title: String,
    val text: String,
    val doneLabel: String,
) {
    DUHA(
        101, "duha", Habit.DUHA, "صلاة الضحى",
        "ركعتان على الأقل، ووقتها ممتد حتى قُبيل الظهر.", "صلّيتُها",
    ),
    MULK(
        102, "mulk", Habit.MULK, "سورة الملك",
        "ثلاثون آية تشفع لصاحبها، فاقرأها قبل أن تنام.", "قرأتُها",
    ),
    KAHF(
        103, "kahf", Habit.KAHF, "سورة الكهف",
        "اليوم الجمعة. من قرأها أضاء له من النور ما بين الجمعتين.", "قرأتُها",
    );

    fun isOn(s: SettingsEntity): Boolean = when (this) {
        DUHA -> s.duhaOn
        MULK -> s.mulkOn
        KAHF -> s.kahfOn
    }

    fun at(s: SettingsEntity): Int = when (this) {
        DUHA -> s.duhaAt
        MULK -> s.mulkAt
        KAHF -> s.kahfAt
    }

    fun update(s: SettingsEntity, on: Boolean, at: Int): SettingsEntity = when (this) {
        DUHA -> s.copy(duhaOn = on, duhaAt = at)
        MULK -> s.copy(mulkOn = on, mulkAt = at)
        KAHF -> s.copy(kahfOn = on, kahfAt = at)
    }

    companion object {
        fun byKey(key: String?): Reminder? = entries.firstOrNull { it.key == key }
    }
}

object Reminders {
    const val CHANNEL = "wird_reminders"
    const val ACTION_FIRE = "app.wird.REMINDER_FIRE"
    const val ACTION_DONE = "app.wird.REMINDER_DONE"
    const val EXTRA_KIND = "kind"
    const val EXTRA_DAY = "day"

    fun createChannel(context: Context) {
        val ch = NotificationChannel(CHANNEL, "تذكير الوِرد", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "تنبيهات الضحى وسورة الملك وسورة الكهف"
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
    }

    /** موعد التنبيه القادم بعد اللحظة الحالية. */
    fun nextTrigger(r: Reminder, minutes: Int, now: LocalDateTime): LocalDateTime {
        val base = now.toLocalDate().atTime(minutes / 60, minutes % 60)
        return if (r == Reminder.KAHF) {
            var t = now.toLocalDate().with(TemporalAdjusters.nextOrSame(DayOfWeek.FRIDAY)).atTime(minutes / 60, minutes % 60)
            if (!t.isAfter(now)) t = t.plusWeeks(1)
            t
        } else {
            if (base.isAfter(now)) base else base.plusDays(1)
        }
    }

    /** يعيد جدولة كل التنبيهات حسب الإعدادات. */
    fun schedule(context: Context, s: SettingsEntity) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val now = LocalDateTime.now()
        Reminder.entries.forEach { r ->
            val pi = firePending(context, r)
            am.cancel(pi)
            if (!r.isOn(s)) return@forEach
            val at = nextTrigger(r, r.at(s), now).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            if (canExact(context)) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            } else {
                // دون إذن التوقيت الدقيق: نافذة قصيرة مدتها عشر دقائق
                am.setWindow(AlarmManager.RTC_WAKEUP, at, 10 * 60_000L, pi)
            }
        }
        // تذكير جلسات الاستغفار وتحديث الويدجت عند الفجر
        runCatching { IsgReminders.schedule(context, s) }
        // تذكير البقرة بعد العصر
        runCatching { BaqaraNudge.schedule(context, s) }
    }

    fun canExact(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            context.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() == true

    fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun firePending(context: Context, r: Reminder): PendingIntent = PendingIntent.getBroadcast(
        context,
        r.id,
        Intent(context, ReminderReceiver::class.java).setAction(ACTION_FIRE).putExtra(EXTRA_KIND, r.key),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /** [day] يوم الورد الذي يخصّه التنبيه: «تمّ» تُسجَّل فيه ولو ضُغطت بعد الفجر. */
    fun show(context: Context, r: Reminder, day: String? = null) {
        if (!canNotify(context)) return
        val open = PendingIntent.getActivity(
            context,
            r.id,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val done = PendingIntent.getBroadcast(
            context,
            r.id + 1000,
            Intent(context, ReminderReceiver::class.java).setAction(ACTION_DONE).putExtra(EXTRA_KIND, r.key).putExtra(EXTRA_DAY, day),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notify)
            .setColor(0xFFFF5A1F.toInt())
            .setContentTitle(r.title)
            .setContentText(r.text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(r.text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .addAction(0, r.doneLabel, done)
            .apply {
                // الملك والكهف: تُفتح السورة في المصحف مباشرة
                mushafPage(r)?.let { p ->
                    val read = PendingIntent.getActivity(
                        context,
                        r.id + 2000,
                        Intent(context, MainActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                            .putExtra(app.wird.widget.IstighfarWidget.EXTRA_OPEN, "mushaf:$p"),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )
                    addAction(0, "اقرأها من المصحف", read)
                    setContentIntent(read)
                }
            }
            .build()
        try {
            NotificationManagerCompat.from(context).notify(r.id, n)
        } catch (_: SecurityException) {
            // أُلغي الإذن بين الفحص والإرسال
        }
    }

    /** أول صفحة للسورة في مصحف المدينة: الملك 562، والكهف 293. */
    fun mushafPage(r: Reminder): Int? = when (r) {
        Reminder.MULK -> 562
        Reminder.KAHF -> 293
        Reminder.DUHA -> null
    }

    fun dismiss(context: Context, r: Reminder) {
        NotificationManagerCompat.from(context).cancel(r.id)
    }
}
