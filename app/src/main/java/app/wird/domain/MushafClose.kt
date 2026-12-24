package app.wird.domain

import app.wird.data.ActEntity

/**
 * ماذا نسأل صاحب المصحف عمّا قرأه، من أي باب فتحه. لا يعتمد على أندرويد، فيُختبر كاملًا.
 * [read] هي الصفحات التي بقي عليها ما يكفي لقراءتها في هذه القعدة.
 */
object MushafClose {
    /**
     * آخر صفحة تُسجَّل للختمة: متتالية من صفحتك التالية، وتُغتفر صفحة واحدة قُلبت سريعًا.
     * صفحات بعيدة (الملك أو الكهف مثلًا) لا تقفز بالختمة إليها. null إن لم تقرأ من ختمتك.
     */
    fun khatmaTo(read: Collection<Int>, next: Int): Int? {
        var to = when {
            next in read -> next
            next + 1 in read -> next + 1
            else -> return null
        }
        while (to < Mushaf.TOTAL) {
            to = when {
                to + 1 in read -> to + 1
                to + 2 in read -> to + 2
                else -> break
            }
        }
        return to.coerceAtMost(Mushaf.TOTAL)
    }

    /** صفحات البقرة التي قُرئت في [day]: ما في الدفتر من كل الأبواب، ومعه قعدتك الآن. */
    fun baqaraPages(acts: List<ActEntity>, day: String, read: Collection<Int>): Int = buildSet {
        addAll(read)
        acts.filter { it.day == day && it.kindOf != ActKind.ISTIGHFAR }.forEach { a ->
            addAll(a.pageSeconds.keys)
            if (a.trustOf == Trust.CLOCKED) addAll(a.fromPage..a.toPage)
        }
    }.count { it in Mushaf.BAQARA_FIRST..Mushaf.BAQARA_LAST }

    /**
     * أتمّ البقرة من غير بابها (من زر المصحف أو من ختمته): قرأ آخر صفحتها الآن، وقرأ أكثرها اليوم،
     * ولم تُحسب له بقرة اليوم بعد.
     */
    fun finishedElsewhere(acts: List<ActEntity>, day: String, read: Collection<Int>, countedToday: Int): Boolean =
        countedToday == 0 && Mushaf.BAQARA_LAST in read && baqaraPages(acts, day, read) >= Readings.FULL_PAGES
}
