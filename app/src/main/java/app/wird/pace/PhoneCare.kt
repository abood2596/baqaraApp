package app.wird.pace

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import app.wird.R

/**
 * جاهزية الهاتف: بعض الشركات (شاومي وريدمي وبوكو خاصة) تجمّد التطبيقات حين تُطفأ الشاشة.
 * العدد صحيح على كل حال، وهذه الإعدادات تجعل الصوت والهزّة والتذكيرات تصل في وقتها أيضًا.
 */
object PhoneCare {
    private const val FILE = "wird_pace"
    private const val FROZE = "froze_sec"
    private const val DONE = "care_done"

    val xiaomi: Boolean = listOf(Build.MANUFACTURER, Build.BRAND).any { b -> listOf("xiaomi", "redmi", "poco").any { it.equals(b, ignoreCase = true) } }

    /** استثنى صاحب الهاتف وِرد من توفير البطارية؟ */
    fun batteryFree(c: Context): Boolean =
        c.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(c.packageName) == true

    /** آخر تجمّد رأيناه، بالثواني. صفر: لم يحدث. */
    fun froze(c: Context): Int = prefs(c).getInt(FROZE, 0)

    fun noteFroze(c: Context, seconds: Int) {
        // تجمّد بعد أن قال صاحبه إنه ضبط هاتفه: نذكّره من جديد
        if (seconds >= 30) prefs(c).edit().putInt(FROZE, seconds).putBoolean(DONE, false).apply()
    }

    fun isDone(c: Context): Boolean = prefs(c).getBoolean(DONE, false)
    fun setDone(c: Context) = prefs(c).edit().putBoolean(DONE, true).remove(FROZE).apply()

    /** نعرض الإرشاد حين ينفع: هاتف معروف بالتجميد، أو تجمّد رأيناه، ولم يقل صاحبه إنه ضبطه. */
    fun worth(c: Context): Boolean = !isDone(c) && (froze(c) > 0 || xiaomi)

    /** صفحة بطارية وِرد نفسها، وإلا صفحة التطبيق في الإعدادات. */
    fun openBattery(c: Context) = open(
        c,
        Intent().setComponent(ComponentName("com.miui.powerkeeper", "com.miui.powerkeeper.ui.HiddenAppsConfigActivity"))
            .putExtra("package_name", c.packageName).putExtra("package_label", c.getString(R.string.app_name)),
        details(c),
    )

    fun openAutostart(c: Context) = open(
        c,
        Intent().setComponent(ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")),
        details(c),
    )

    private fun details(c: Context) = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + c.packageName))

    private fun open(c: Context, vararg tries: Intent) {
        for (i in tries) {
            try {
                c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return
            } catch (_: ActivityNotFoundException) {
            } catch (_: SecurityException) {
            }
        }
    }

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
}
