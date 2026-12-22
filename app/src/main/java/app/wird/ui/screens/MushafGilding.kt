package app.wird.ui.screens

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

/*
 * التذهيب في صفحة المصحف: ذهب معدني بتدرّج عمودي ناعم (ضوء من فوق، وظل من تحت)،
 * بلا خطوط قاطعة، وظلال خفيفة تحت الزخارف كأنها مرفوعة عن الورق.
 */

private val GoldDeep = Color(0xFF7A5205)
private val GoldMid = Color(0xFFC08F2E)
private val GoldBright = Color(0xFFE8BE6C)
private val GoldLight = Color(0xFFFBEBBB)

/** لوح الحبر الغامق تحت عناوين السور، نفسه في الفاتح والغامق. */
internal val InkPlate = Color(0xFF13201B)

/** ذهب معدني بين [top] و[bottom]: تدرّج عمودي متصل، فلا يبين الإطار مكسورًا. */
internal fun metallicGold(top: Float, bottom: Float): Brush = Brush.verticalGradient(
    0f to GoldMid,
    0.22f to GoldLight,
    0.45f to GoldBright,
    0.7f to GoldMid,
    1f to GoldDeep,
    startY = top,
    endY = bottom,
)

/** ظل ناعم تحت شكل مستدير الطرفين: ثلاث طبقات متدرّجة بدل التمويه. */
private fun DrawScope.softShadow(topLeft: Offset, size: Size, radius: Float, ink: Color, strength: Float) {
    for (i in 3 downTo 1) {
        val g = i * 1.2.dp.toPx()
        drawRoundRect(
            ink.copy(alpha = strength / (i + 1)),
            topLeft = Offset(topLeft.x - g / 2, topLeft.y + 1.5.dp.toPx() + g / 3),
            size = Size(size.width + g, size.height + g / 2),
            cornerRadius = CornerRadius(radius + g / 2),
        )
    }
}

/**
 * خرطوشة مذهّبة مستديرة الطرفين: أرضية ورقية مذهّبة قليلًا (أو حبر غامق إن [dark])،
 * إطار ذهب معدني عريض، وخيط ذهبي داخلي موازٍ له تمامًا.
 */
internal fun DrawScope.gildedCapsule(topLeft: Offset, size: Size, paper: Color, ink: Color, gold: Color, dark: Boolean) {
    val r = size.height / 2
    softShadow(topLeft, size, r, Color.Black, if (dark) 0.22f else 0.12f)
    val fill = if (dark) InkPlate else paper
    drawRoundRect(fill, topLeft, size, CornerRadius(r))
    if (!dark) {
        drawRoundRect(
            Brush.verticalGradient(listOf(gold.copy(alpha = 0.10f), gold.copy(alpha = 0.22f)), startY = topLeft.y, endY = topLeft.y + size.height),
            topLeft, size, CornerRadius(r),
        )
    } else {
        drawRoundRect(
            Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.05f), Color.Transparent), startY = topLeft.y, endY = topLeft.y + size.height),
            topLeft, size, CornerRadius(r),
        )
    }
    val brush = metallicGold(topLeft.y, topLeft.y + size.height)
    val outer = 2.6.dp.toPx()
    drawRoundRect(
        brush,
        Offset(topLeft.x + outer / 2, topLeft.y + outer / 2),
        Size(size.width - outer, size.height - outer),
        CornerRadius(r - outer / 2),
        style = Stroke(outer),
    )
    val inset = 4.6.dp.toPx()
    drawRoundRect(
        brush,
        Offset(topLeft.x + inset, topLeft.y + inset),
        Size(size.width - 2 * inset, size.height - 2 * inset),
        CornerRadius(r - inset),
        style = Stroke(0.8.dp.toPx()),
    )
}

/** وردة ذهبية من ثماني بتلات، وسطها ورقي (أو جوهرة برتقالية إن أُعطيت [jewel]). */
internal fun DrawScope.gildedRosette(center: Offset, r: Float, paper: Color, ink: Color, jewel: Color? = null, wide: Boolean = false) {
    val brush = metallicGold(center.y - r, center.y + r)
    drawCircle(Color.Black.copy(alpha = 0.10f), radius = r * 1.02f, center = center + Offset(0f, 1.5.dp.toPx()))
    val pr = r * 0.42f
    for (k in 0 until 8) {
        val a = Math.PI * 2 * k / 8
        drawCircle(brush, radius = pr, center = center + Offset((r * 0.6f * cos(a)).toFloat(), (r * 0.6f * sin(a)).toFloat()))
    }
    drawCircle(brush, radius = r * 0.66f, center = center)
    if (jewel != null) {
        drawCircle(jewel, radius = r * 0.34f, center = center)
        drawCircle(Color.White.copy(alpha = 0.45f), radius = r * 0.11f, center = center + Offset(-r * 0.1f, -r * 0.12f))
    } else {
        // قلب أوسع حين يحمل رقمًا، كرقم الجزء
        val hole = if (wide) r * 0.64f else r * 0.5f
        drawCircle(paper, radius = hole, center = center)
        drawCircle(brush, radius = hole, center = center, style = Stroke(0.7.dp.toPx()))
    }
}

/** ميدالية رقم الصفحة: ست عشرة فصّة ذهبية حول قرص ورقي بخيطين، وجوهرة برتقالية فوقها. */
internal fun DrawScope.gildedMedallion(center: Offset, r: Float, paper: Color, ink: Color, jewel: Color) {
    val brush = metallicGold(center.y - r, center.y + r)
    drawCircle(Color.Black.copy(alpha = 0.12f), radius = r * 1.05f, center = center + Offset(0f, 2.dp.toPx()))
    val lobe = r * 0.2f
    for (k in 0 until 16) {
        val a = Math.PI * 2 * k / 16
        drawCircle(brush, radius = lobe, center = center + Offset(((r - lobe) * cos(a)).toFloat(), ((r - lobe) * sin(a)).toFloat()))
    }
    drawCircle(brush, radius = r - lobe * 0.9f, center = center)
    drawCircle(paper, radius = r * 0.7f, center = center)
    drawCircle(Brush.radialGradient(listOf(Color.Transparent, GoldBright.copy(alpha = 0.18f)), center = center, radius = r * 0.7f), radius = r * 0.7f, center = center)
    drawCircle(brush, radius = r * 0.7f, center = center, style = Stroke(1.dp.toPx()))
    drawCircle(brush, radius = r * 0.6f, center = center, style = Stroke(0.5.dp.toPx()))
    // الجوهرة البرتقالية في رأس الميدالية
    val j = center + Offset(0f, -r * 0.98f)
    drawCircle(brush, radius = 3.4.dp.toPx(), center = j)
    drawCircle(jewel, radius = 2.3.dp.toPx(), center = j)
    drawCircle(Color.White.copy(alpha = 0.5f), radius = 0.8.dp.toPx(), center = j + Offset(-0.6.dp.toPx(), -0.6.dp.toPx()))
}

/** شريط زخرفة أفقي: خيطان ذهبيان رفيعان، بينهما سلسلة معيّنات ونقاط، يذوبان نحو الطرفين. */
internal fun DrawScope.ornamentBand(gold: Color, y: Float, x0: Float, x1: Float) {
    if (x1 - x0 < 8.dp.toPx()) return
    val fade = Brush.horizontalGradient(
        0f to gold.copy(alpha = 0.25f), 0.2f to gold, 0.8f to gold, 1f to gold.copy(alpha = 0.25f),
        startX = x0, endX = x1,
    )
    val off = 3.dp.toPx()
    drawLine(fade, Offset(x0, y - off), Offset(x1, y - off), strokeWidth = 0.9.dp.toPx())
    drawLine(fade, Offset(x0, y + off), Offset(x1, y + off), strokeWidth = 0.9.dp.toPx())
    val step = 7.dp.toPx()
    var x = x0 + step
    var k = 0
    while (x < x1 - step / 2) {
        val t = ((x - x0) / (x1 - x0)).coerceIn(0f, 1f)
        val a = (1f - kotlin.math.abs(t - 0.5f) * 1.4f).coerceIn(0.3f, 1f)
        if (k % 3 == 1) {
            val d = 1.9.dp.toPx()
            drawPath(Path().apply { moveTo(x, y - d); lineTo(x + d, y); lineTo(x, y + d); lineTo(x - d, y); close() }, gold.copy(alpha = a))
        } else {
            drawCircle(gold.copy(alpha = a * 0.85f), radius = 0.9.dp.toPx(), center = Offset(x, y))
        }
        x += step
        k++
    }
}
