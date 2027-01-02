package app.wird.domain

/**
 * قياس صفحة المصحف على مساحتها. الأسطر خمسة عشر كالمطبوع، والقرار من القياس لا من اتجاه الشاشة:
 * إن اتّسع الارتفاع بقيت الصفحة كاملة، وإن ضاق قليلًا صغر عمودها كله، وإن ضاق كثيرًا كبرت وسُحبت لتحت.
 * كل القيم بالبكسل.
 */
data class PageFit(
    /** الصفحة أطول من الشاشة وتُسحب لتحت. */
    val scroll: Boolean,
    /** عرض عمود الأسطر. */
    val column: Float,
    /** حجم الخط. */
    val size: Float,
    /** ارتفاع السطر الواحد. */
    val slot: Float,
) {
    companion object {
        const val LINES = 15

        /** خط مجمع الملك فهد يحتاج ارتفاعًا 1.8 من حجمه حتى لا تُقص نقطة ولا علامة. */
        const val ROOM = 1.85f

        /** ارتفاع السطر المريح حين تُسحب الصفحة. */
        const val EASY = 2f

        /** أقصى تصغير تبقى معه الصفحة كاملة على الشاشة. */
        const val SHRINK = 0.85f

        /** ما يملؤه أطول سطر من العمود. الصفحتان الأوليان أسطرهما أقصر كالمطبوع. */
        fun fill(page: Int): Float = if (page <= 2) 0.78f else 0.96f

        /**
         * [width] و[height] مساحة الأسطر والصفحة كاملة، و[easyWidth] عرض العمود إن سُحبت،
         * و[longest] عرض أطول سطر منسوبًا إلى حجم الخط.
         */
        fun of(page: Int, width: Float, height: Float, easyWidth: Float, longest: Float): PageFit {
            val k = fill(page) / longest.coerceAtLeast(1f)
            val slot = height / LINES
            val full = width * k
            val room = slot / (ROOM * full)
            return when {
                // لا تُسحب صفحة إلا لتكبر: إن كان خطها كاملةً ليس أصغر من خطها مسحوبةً بقيت كاملة
                room >= 1f -> PageFit(false, width, full, slot)
                room >= SHRINK || full * room >= easyWidth * k -> PageFit(false, width * room, full * room, slot)
                else -> PageFit(true, easyWidth, easyWidth * k, easyWidth * k * EASY)
            }
        }
    }
}
