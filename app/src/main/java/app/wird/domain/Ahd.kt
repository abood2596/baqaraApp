package app.wird.domain

import app.wird.data.DayEntity
import java.time.LocalDate

/** كيف يُحسب البند منجزًا: بتأشير خاص به، أو من عبادة يسجّلها وِرد أصلًا. */
sealed interface AhdLink {
    data object Own : AhdLink
    /** يُحسب من عبادة «وِرد اليوم». [legacy] بند قديم من «عهد اليوم» يُحسب معها حتى لا يضيع أي يوم مضى. */
    data class OfHabit(val habit: Habit, val legacy: String? = null) : AhdLink
    /** يُحسب حين يُسجَّل أي استغفار اليوم، ولمسه يفتح تبويب الذكر. */
    data object Istighfar : AhdLink
    /** يُحسب حين تُسجَّل قراءة للبقرة اليوم، ولمسه يفتح الجلسة. */
    data object Reading : AhdLink
    /** يُحسب من بطاقة سيد الاستغفار في تبويب الذكر. */
    data object Sayyid : AhdLink
}

data class AhdItem(
    val id: String,
    val title: String,
    val hint: String? = null,
    val text: String? = null,
    val source: String? = null,
    val link: AhdLink = AhdLink.Own,
    val quran: Boolean = false,
)

/** فترات العهد كما يحسبها وِرد من مواقيت اليوم. */
enum class AhdPeriod(val title: String) {
    DAWN("الفجر حتى الشروق"),
    DAY("النهار"),
    EVENING("العصر والمغرب"),
    NIGHT("العشاء وقبل النوم");

    companion object {
        fun at(minute: Int, t: DayTimes): AhdPeriod = when {
            minute in t.fajr until t.sunrise -> DAWN
            minute in t.sunrise until t.asr -> DAY
            minute in t.asr until t.isha -> EVENING
            else -> NIGHT
        }
    }
}

enum class AhdStatus { FULL, MIN, STARTED, NONE }

/** «عهد الثبات»: قائمة اليوم مرتبطة بأوقات الصلاة، مع وضع «الحد الأدنى» للأيام الثقيلة. */
object Ahd {
    const val MIN_FLAG = "a_min"
    const val MOOD = "a_mood"
    val MOODS = listOf("ثابت", "متعب", "صعب")

    const val INTRO_MIN = "اليوم ثقيل؟ هذا يكفي لتبقى على العهد."
    const val MIN_AYAH = "لَا يُكَلِّفُ اللَّهُ نَفْسًا إِلَّا وُسْعَهَا"
    const val MIN_AYAH_SOURCE = "البقرة 286"
    const val DONE_FULL = "أتممتَ عهد اليوم، تقبّل الله منك."
    const val DONE_MIN = "ثبتّ على العهد اليوم، والقليل الدائم خير."
    const val NOT_STARTED = "ابدأ بما تقدر عليه، ولو بندًا واحدًا."
    const val WELCOME_BACK = "العهد يبدأ من جديد كل فجر. أهلًا بعودتك."
    const val ON_THE_WAY = "في طريقك اليوم: «لا حول ولا قوة إلا بالله» و«حسبي الله ونعم الوكيل»، بلا عدد."

    private val musa = Dhikr.DUAS.flatMap { it.duas }.first { it.id == "d_musa" }

    private fun habit(h: Habit, title: String = h.title, hint: String? = h.hint, legacy: String? = null) =
        AhdItem(h.key, title, hint, link = AhdLink.OfHabit(h, legacy))

    /*
     * منذ 1.8.0 صار «وِرد اليوم» و«عهد اليوم» قائمة واحدة: كل عبادة مرة واحدة، في فترتها.
     * عبادات «وِرد اليوم» الست تُحفظ كما كانت في جدول الأيام، وبنود العهد في جدول الذكر،
     * فلا يتغيّر شيء من السجل القديم. «صلاة العشاء» كانت مكررة فصارت بندًا واحدًا يقرأ الاثنين.
     */
    val PERIODS: Map<AhdPeriod, List<AhdItem>> = mapOf(
        AhdPeriod.DAWN to listOf(
            habit(Habit.FAJR),
            AhdItem("a_am", "أذكار الصباح", "ما تحفظه منها، ولو القليل"),
            AhdItem("sayyid", "سيد الاستغفار", "صباحًا", Dhikr.SAYYID.text, Dhikr.SAYYID.source, AhdLink.Sayyid),
            AhdItem("istighfar", "الاستغفار", "يفتح المسبحة", link = AhdLink.Istighfar),
            AhdItem("a_musa", "دعاء موسى عليه السلام", musa.hint, musa.text, musa.source, quran = musa.quran),
            AhdItem("reading", "ورد البقرة", "يُحسب من جلسات القراءة", link = AhdLink.Reading),
        ),
        AhdPeriod.DAY to listOf(
            habit(Habit.DUHA),
            AhdItem("a_dhuhr", "صلاة الظهر"),
            habit(Habit.KAHF),
            AhdItem("a_sa3y", "خطوة سعي اليوم", "شيء نافع عملته لرزقك أو أهلك اليوم"),
        ),
        AhdPeriod.EVENING to listOf(
            AhdItem("a_asr", "صلاة العصر"),
            AhdItem("a_maghrib", "صلاة المغرب"),
            AhdItem("a_pm", "أذكار المساء", "ما تحفظه منها، ولو القليل"),
            AhdItem("a_sayyid_pm", "سيد الاستغفار", "مساءً", Dhikr.SAYYID.text, Dhikr.SAYYID.source),
        ),
        AhdPeriod.NIGHT to listOf(
            habit(Habit.ISHA, "صلاة العشاء", "في جماعة إن تيسّر", legacy = "a_isha"),
            AhdItem(
                "a_kursi", "آية الكرسي", "عند النوم",
                "«إذا أويتَ إلى فراشك فاقرأ آية الكرسي، لن يزال عليك من الله حافظ، ولا يقربك شيطان حتى تصبح»",
                "صحيح البخاري 5010",
            ),
            AhdItem(
                "a_baqara_end", "آخر آيتين من البقرة", null,
                "«من قرأ بالآيتين من آخر سورة البقرة في ليلة كفتاه»",
                "البخاري 5009، مسلم 807",
            ),
            AhdItem("a_qul", "الإخلاص والمعوذتان", "عند النوم", null, "صحيح البخاري 5017"),
            AhdItem(
                "a_tasbih", "التسبيح 33 والتحميد 33 والتكبير 34", "عند النوم",
                "سبحان الله 33، والحمد لله 33، والله أكبر 34",
                "البخاري 3113، مسلم 2727",
            ),
            AhdItem("a_sleep", "دعاء النوم", null, "باسمك اللهم أموت وأحيا", "صحيح البخاري 6324"),
            habit(Habit.MULK),
            habit(Habit.QIYAM),
        ),
    )

    /** بنود اليوم في فترة: الكهف يوم الجمعة فقط. */
    fun itemsOf(p: AhdPeriod, friday: Boolean): List<AhdItem> =
        PERIODS.getValue(p).filter { friday || (it.link as? AhdLink.OfHabit)?.habit != Habit.KAHF }

    /** القائمة الموحدة كاملة لليوم. */
    fun plan(friday: Boolean): List<AhdItem> = AhdPeriod.entries.flatMap { itemsOf(it, friday) }

    /** بنود «العهد» الأصلية (قبل الدمج): عليها يُحسب «العهد كاملًا» والسلسلة، فلا تتغيّر أيامك الماضية. */
    private val CORE_IDS = setOf(
        "a_am", "sayyid", "istighfar", "a_musa", "reading", "a_dhuhr", "a_sa3y",
        "a_asr", "a_maghrib", "a_pm", "a_sayyid_pm",
        Habit.ISHA.key, "a_kursi", "a_baqara_end", "a_qul", "a_tasbih", "a_sleep",
    )

    /** بنود الحد الأدنى الأربعة. */
    val MINIMUM: List<AhdItem> = listOf(
        AhdItem("m_prayers", "الصلوات الخمس"),
        AhdItem("m_quran", "آية الكرسي أو صفحة واحدة من القرآن"),
        AhdItem("istighfar", "استغفار بأي عدد", "يفتح تبويب الذكر", link = AhdLink.Istighfar),
        AhdItem("m_dua", "دعاء من قلبك"),
    )

    val ALL: List<AhdItem> = PERIODS.values.flatten().filter { it.id in CORE_IDS }

    fun done(item: AhdItem, day: DayEntity?, dhikr: Map<String, Int>): Boolean = when (val l = item.link) {
        AhdLink.Own -> (dhikr[item.id] ?: 0) > 0
        is AhdLink.OfHabit -> day?.has(l.habit) == true || (l.legacy != null && (dhikr[l.legacy] ?: 0) > 0)
        AhdLink.Istighfar -> (dhikr[Dhikr.ISTIGHFAR] ?: 0) > 0
        AhdLink.Reading -> (day?.baqara ?: 0) > 0
        AhdLink.Sayyid -> (dhikr[Dhikr.SAYYID.id] ?: 0) > 0
    }

    fun minimumOn(dhikr: Map<String, Int>): Boolean = (dhikr[MIN_FLAG] ?: 0) > 0

    fun status(day: DayEntity?, dhikr: Map<String, Int>): AhdStatus {
        val full = ALL.count { done(it, day, dhikr) }
        return when {
            full == ALL.size -> AhdStatus.FULL
            minimumOn(dhikr) && MINIMUM.all { done(it, day, dhikr) } -> AhdStatus.MIN
            full > 0 || MINIMUM.any { done(it, day, dhikr) } -> AhdStatus.STARTED
            else -> AhdStatus.NONE
        }
    }

    /** أيام العهد المتتالية: يوم كامل أو يوم حد أدنى، واليوم الجاري لا يقطعها إن لم يكتمل بعد. */
    fun streak(days: Map<String, DayEntity>, dhikr: Map<String, Map<String, Int>>, today: LocalDate): Int {
        fun kept(d: LocalDate): Boolean {
            val k = Fmt.key(d)
            val s = status(days[k], dhikr[k] ?: emptyMap())
            return s == AhdStatus.FULL || s == AhdStatus.MIN
        }
        var d = if (kept(today)) today else today.minusDays(1)
        var n = 0
        while (kept(d) && n < 3650) { n++; d = d.minusDays(1) }
        return n
    }
}
