package app.wird.ui.theme

import android.content.Context

/** مظهر التطبيق: يتبع الجهاز، أو فاتح دائمًا، أو داكن دائمًا. */
enum class ThemeMode(val key: String, val title: String) {
    SYSTEM("system", "تلقائي"),
    LIGHT("light", "فاتح"),
    DARK("dark", "داكن");

    /** هل يكون المظهر داكنًا، علمًا بأن الجهاز نفسه داكن أو لا. */
    fun isDark(systemDark: Boolean): Boolean = when (this) {
        SYSTEM -> systemDark
        LIGHT -> false
        DARK -> true
    }

    companion object {
        fun byKey(key: String?): ThemeMode = entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

/** تفضيل المظهر، محفوظ على الجهاز خارج قاعدة البيانات حتى لا يمسّ النسخ الاحتياطية. */
object ThemePrefs {
    private const val FILE = "wird_ui"
    private const val KEY = "theme"

    fun load(context: Context): ThemeMode =
        ThemeMode.byKey(context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, null))

    fun save(context: Context, mode: ThemeMode) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(KEY, mode.key).apply()
    }
}
