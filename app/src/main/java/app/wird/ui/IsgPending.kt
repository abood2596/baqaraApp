package app.wird.ui

/** أعداد الاستغفار التي لم تُكتب بعد، أو كُتبت وما زالت تُعرض فوق القاعدة. */
internal data class IsgPending(
    val day: String? = null,
    val values: Map<String, Int> = emptyMap(),
    val written: Boolean = true,
) {
    fun with(day: String, v: Map<String, Int>): IsgPending =
        IsgPending(day, (if (day == this.day) values else emptyMap()) + v, written = false)

    /** يضع القيم فوق ما في القاعدة لليوم نفسه. */
    fun over(db: Map<String, Map<String, Int>>): Map<String, Map<String, Int>> {
        val d = day ?: return db
        if (values.isEmpty()) return db
        val merged = (db[d] ?: emptyMap()).toMutableMap()
        values.forEach { (k, n) -> if (n == 0) merged.remove(k) else merged[k] = n }
        return db + (d to merged)
    }
}
