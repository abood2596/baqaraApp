package app.wird.domain

import kotlin.math.max
import kotlin.math.min

/** أرقام الصفحات حسب مصحف المدينة (604 صفحات). */
object Mushaf {
    const val TOTAL = 604
    const val BAQARA = 48 // الصفحات 2–49
    const val BAQARA_FIRST = 2
    const val BAQARA_LAST = 49
    const val KAHF = 12 // الصفحات 293–304
    const val MULK = 3 // الصفحات 562–564
    const val KAHF_FIRST = 293
    const val MULK_FIRST = 562
    const val PAGES_PER_ROW = 20

    /** الجزء الذي تقع فيه الصفحة: الجزء الأول 1–21 ثم كل جزء 20 صفحة. */
    fun juzOf(page: Int): Int = if (page < 22) 1 else min(30, (page - 2) / 20 + 1)

    /** الحزب الذي تقع فيه الصفحة (60 حزبًا). */
    fun hizbOf(page: Int): Int = min(60, (max(page, 2) - 2) / 10 + 1)

    /** آخر صفحة في الجزء. */
    fun juzEnd(juz: Int): Int = if (juz >= 30) TOTAL else 21 + (juz - 1) * 20

    fun nextPage(last: Int): Int = min(TOTAL, last + 1)

    /** الجزء الجاري قراءته: جزء الصفحة التالية. */
    fun currentJuz(last: Int): Int = juzOf(nextPage(last))

    fun pagesToJuzEnd(last: Int): Int = max(0, juzEnd(currentJuz(last)) - last)
}

/** عبادات الوِرد اليومي، بالترتيب الذي تظهر به. */
enum class Habit(val key: String, val title: String, val hint: String, val short: String) {
    FAJR("fajr", "صلاة الفجر في وقتها", "الفجر", "الفجر"),
    DUHA("duha", "الضحى، ركعتان على الأقل", "بعد الشروق بربع ساعة", "الضحى"),
    ISHA("isha", "العشاء في جماعة", "العشاء", "العشاء"),
    QIYAM("qiyam", "قيام الليل بسورة البقرة", "الليل، ولو بعد منتصفه", "القيام"),
    MULK("mulk", "سورة الملك", "كل ليلة قبل النوم", "الملك"),
    KAHF("kahf", "سورة الكهف", "يوم الجمعة", "الكهف");

    companion object {
        fun byKey(key: String): Habit? = entries.firstOrNull { it.key == key }
    }
}
