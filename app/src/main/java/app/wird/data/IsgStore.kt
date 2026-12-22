package app.wird.data

import android.content.Context
import app.wird.domain.IsgData
import kotlinx.serialization.json.Json

/** بيانات نظام الاستغفار غير العددية (الإعدادات والملاحظات والاختبارات)، محفوظة على الجهاز وفي النسخ الاحتياطية. */
object IsgStore {
    private const val FILE = "wird_isg"
    private const val KEY = "data"
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun load(context: Context): IsgData {
        val raw = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, null) ?: return IsgData()
        return runCatching { json.decodeFromString(IsgData.serializer(), raw) }.getOrDefault(IsgData())
    }

    fun save(context: Context, data: IsgData) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putString(KEY, json.encodeToString(IsgData.serializer(), clean(data)))
            .commit()
    }

    /** حدود معقولة حتى لا تكبر البيانات بلا داع. */
    fun clean(d: IsgData): IsgData = d.copy(
        settings = d.settings.copy(
            goal = d.settings.goal.coerceIn(1, 100_000),
            days = d.settings.days.coerceIn(1, 3_650),
            target = d.settings.target.coerceIn(1, 100_000_000),
            form = d.settings.form.take(120).ifBlank { app.wird.domain.Istighfar.FORMS.first() },
            plan = d.settings.slots,
        ),
        notes = d.notes.filterValues { it.isNotBlank() }.mapValues { it.value.take(600) },
        tests = d.tests.filter { it.count in 1..10_000 && it.millis in 1..3_600_000 }.takeLast(200),
        pace = app.wird.domain.Pace.clean(d.pace),
    )
}
