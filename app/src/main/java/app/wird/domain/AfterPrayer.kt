package app.wird.domain

/**
 * تسبيح ما بعد الصلاة المكتوبة، بصيغتيه الثابتتين:
 * 33 و33 و34 (صحيح مسلم 596)، أو 33 و33 و33 وتمام المئة بالتهليل (صحيح مسلم 597).
 */
object AfterPrayer {
    /** البند المحفوظ في اليوم: كم جلسة أتممتَ. */
    const val ID = "tasbih_salah"

    data class Step(val text: String, val target: Int)

    fun steps(tahlil: Boolean): List<Step> = buildList {
        add(Step("سبحان الله", 33))
        add(Step("الحمد لله", 33))
        add(Step("الله أكبر", if (tahlil) 33 else 34))
        if (tahlil) add(Step("لا إله إلا الله وحده لا شريك له، له الملك وله الحمد، وهو على كل شيء قدير", 1))
    }

    fun total(tahlil: Boolean): Int = steps(tahlil).sumOf { it.target }

    fun source(tahlil: Boolean): String = if (tahlil) "صحيح مسلم 597" else "صحيح مسلم 596"

    /** أين أنت بعد [n] لمسة: رقم الخطوة، وكم قلتَ منها. عند التمام تبقى على الأخيرة كاملة. */
    fun at(n: Int, tahlil: Boolean): Pair<Int, Int> {
        var left = n.coerceAtLeast(0)
        val s = steps(tahlil)
        s.forEachIndexed { i, step ->
            if (left < step.target) return i to left
            left -= step.target
        }
        return s.lastIndex to s.last().target
    }
}
