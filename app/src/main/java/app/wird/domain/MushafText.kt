package app.wird.domain

/** سطر من صفحة مصحف المدينة (طبعة 1421هـ، خطوط مجمع الملك فهد QPC V2). */
data class MushafLine(
    val type: Type,
    val centered: Boolean,
    /** للعنوان: رقم السورة. */
    val surah: Int,
    /** أكواد كلمات السطر في خط صفحته، كلمة كلمة. */
    val words: List<String>,
    /** موضع أول كلمة (سورة:آية:كلمة) لأسطر الآيات. */
    val location: String,
) {
    enum class Type { AYAH, SURAH, BASMALA }
}

/** صفحات المصحف من ملف الأصول mushaf/v2.txt. */
class MushafText(raw: String) {
    private val pages: Map<Int, List<MushafLine>>

    init {
        val map = HashMap<Int, MutableList<MushafLine>>(700)
        raw.lineSequence().filter { it.isNotBlank() }.forEach { row ->
            val f = row.split('|')
            if (f.size < 7) return@forEach
            val type = when (f[2]) {
                "s" -> MushafLine.Type.SURAH
                "b" -> MushafLine.Type.BASMALA
                else -> MushafLine.Type.AYAH
            }
            map.getOrPut(f[0].toInt()) { mutableListOf() } += MushafLine(
                type = type,
                centered = f[3] == "1",
                surah = f[4].toIntOrNull() ?: 0,
                words = if (f[5].isEmpty()) emptyList() else f[5].split(' '),
                location = f[6],
            )
        }
        pages = map
    }

    fun page(n: Int): List<MushafLine> = pages[n].orEmpty()

    /** السورة التي تبدأ بها الصفحة (أول آية فيها). */
    fun surahOf(n: Int): Int =
        page(n).firstOrNull { it.type == MushafLine.Type.AYAH }?.location?.substringBefore(':')?.toIntOrNull()
            ?: page(n).firstOrNull { it.surah > 0 }?.surah ?: 1

    /** أول صفحة لكل سورة. */
    fun startPage(surah: Int): Int =
        (1..Mushaf.TOTAL).firstOrNull { p -> page(p).any { it.type == MushafLine.Type.SURAH && it.surah == surah } } ?: 1

    companion object {
        val SURAHS = listOf(
            "الفاتحة", "البقرة", "آل عمران", "النساء", "المائدة", "الأنعام", "الأعراف", "الأنفال", "التوبة", "يونس",
            "هود", "يوسف", "الرعد", "إبراهيم", "الحجر", "النحل", "الإسراء", "الكهف", "مريم", "طه",
            "الأنبياء", "الحج", "المؤمنون", "النور", "الفرقان", "الشعراء", "النمل", "القصص", "العنكبوت", "الروم",
            "لقمان", "السجدة", "الأحزاب", "سبأ", "فاطر", "يس", "الصافات", "ص", "الزمر", "غافر",
            "فصلت", "الشورى", "الزخرف", "الدخان", "الجاثية", "الأحقاف", "محمد", "الفتح", "الحجرات", "ق",
            "الذاريات", "الطور", "النجم", "القمر", "الرحمن", "الواقعة", "الحديد", "المجادلة", "الحشر", "الممتحنة",
            "الصف", "الجمعة", "المنافقون", "التغابن", "الطلاق", "التحريم", "الملك", "القلم", "الحاقة", "المعارج",
            "نوح", "الجن", "المزمل", "المدثر", "القيامة", "الإنسان", "المرسلات", "النبأ", "النازعات", "عبس",
            "التكوير", "الانفطار", "المطففين", "الانشقاق", "البروج", "الطارق", "الأعلى", "الغاشية", "الفجر", "البلد",
            "الشمس", "الليل", "الضحى", "الشرح", "التين", "العلق", "القدر", "البينة", "الزلزلة", "العاديات",
            "القارعة", "التكاثر", "العصر", "الهمزة", "الفيل", "قريش", "الماعون", "الكوثر", "الكافرون", "النصر",
            "المسد", "الإخلاص", "الفلق", "الناس",
        )

        fun surahName(n: Int): String = SURAHS.getOrElse(n - 1) { "" }

        const val BASMALA = "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ"
        const val CREDIT = "خطوط صفحات مصحف المدينة (QPC V2) من مجمع الملك فهد لطباعة المصحف الشريف، كما هي بلا تعديل. ترتيب الأسطر وأكواد الكلمات من المكتبة القرآنية الشاملة (QUL)، وترتيب الأسطر برخصة CC BY 4.0."
    }
}
