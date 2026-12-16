package app.wird.data

import android.content.Context
import app.wird.domain.Dhikr
import app.wird.domain.DhikrMode

/** تفضيلات الذكر: طريقة الذكر وهدف الاستغفار اليومي. محفوظة على الجهاز مثل المظهر. */
data class DhikrSettings(
    val mode: DhikrMode = DhikrMode.TAP,
    val goal: Int = Dhikr.DEFAULT_GOAL,
)

object DhikrPrefs {
    private const val FILE = "wird_ui"
    private const val MODE = "dhikr_mode"
    private const val GOAL = "istighfar_goal"

    fun load(context: Context): DhikrSettings {
        val p = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        return DhikrSettings(
            mode = DhikrMode.byKey(p.getString(MODE, null)),
            goal = p.getInt(GOAL, Dhikr.DEFAULT_GOAL).coerceIn(1, 10_000),
        )
    }

    fun save(context: Context, s: DhikrSettings) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putString(MODE, s.mode.key)
            .putInt(GOAL, s.goal)
            .apply()
    }
}
