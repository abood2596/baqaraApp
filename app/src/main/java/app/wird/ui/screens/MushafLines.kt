package app.wird.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.wird.domain.MushafLine
import app.wird.domain.MushafText
import app.wird.ui.theme.Amiri
import app.wird.ui.theme.Wird

/**
 * أسطر الصفحة بخطها: كل سطر آيات مضبوط على عرض الصفحة كالمطبوع،
 * وحجم الخط محسوب من أطول سطر ومن ارتفاع الصفحة معًا.
 */
@Composable
fun MushafLines(page: Int, lines: List<MushafLine>, typeface: android.graphics.Typeface) {
    val c = Wird.colors
    val family = remember(page, typeface) { FontFamily(androidx.compose.ui.text.font.Typeface(typeface)) }
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxWidth().fillMaxHeight()) {
        val wPx = constraints.maxWidth.toFloat()
        val hPx = constraints.maxHeight.toFloat()
        val slots = 15
        val slotPx = hPx / slots
        val base = TextStyle(fontFamily = family, fontSize = 100.sp)
        val sizeSp = remember(page, wPx, hPx, family) {
            val widths = lines.filter { it.type == MushafLine.Type.AYAH && !it.centered }.ifEmpty { lines.filter { it.type == MushafLine.Type.AYAH } }
                .map { l -> l.words.sumOf { measurer.measure(it, base).size.width.toDouble() } }
            val longest = (widths.maxOrNull() ?: 1.0).coerceAtLeast(1.0)
            // الصفحتان الأوليان أسطرهما أقصر كالمطبوع، فلا نمدّها لعرض الصفحة كله
            val fill = if (page <= 2) 0.78 else 0.96
            val byWidth = 100.0 * wPx * fill / longest
            val byHeight = with(density) { (slotPx / 1.45f).toSp().value.toDouble() }
            minOf(byWidth, byHeight).toFloat()
        }
        val style = TextStyle(
            fontFamily = family,
            fontSize = sizeSp.sp,
            lineHeight = (sizeSp * 1.35f).sp,
            color = c.ink,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
            lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
        )
        val slotDp = with(density) { slotPx.toDp() }
        val gapDp = with(density) { (sizeSp * 0.28f).sp.toDp() }
        Column(Modifier.fillMaxWidth().fillMaxHeight(), verticalArrangement = Arrangement.Center) {
            lines.forEach { l ->
                Box(Modifier.fillMaxWidth().height(slotDp), contentAlignment = Alignment.Center) {
                    when (l.type) {
                        MushafLine.Type.SURAH -> SurahBand(l.surah, slotDp)
                        MushafLine.Type.BASMALA -> Text(
                            MushafText.BASMALA,
                            style = TextStyle(fontFamily = Amiri, fontSize = (sizeSp * 0.8f).sp, color = c.ink, textAlign = TextAlign.Center),
                            maxLines = 1,
                        )
                        MushafLine.Type.AYAH -> Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = if (l.centered) Arrangement.spacedBy(gapDp, Alignment.CenterHorizontally) else Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            l.words.forEach { w -> Text(w, style = style, maxLines = 1, softWrap = false) }
                        }
                    }
                }
            }
        }
    }
}

/** عنوان السورة في لوحة مذهّبة: أرضية ذهبية خفيفة، وإطار مزدوج، ومعيّنان عند الطرفين. */
@Composable
private fun SurahBand(surah: Int, height: androidx.compose.ui.unit.Dp) {
    val c = Wird.colors
    Box(
        Modifier
            .fillMaxWidth()
            .padding(vertical = height * 0.08f)
            .fillMaxHeight(),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            val r = size.height / 2
            val inset = 3.dp.toPx()
            val cr = androidx.compose.ui.geometry.CornerRadius(r)
            drawRoundRect(
                androidx.compose.ui.graphics.Brush.horizontalGradient(
                    listOf(c.gold.copy(alpha = 0.10f), c.gold.copy(alpha = 0.30f), c.gold.copy(alpha = 0.10f)),
                ),
                cornerRadius = cr,
            )
            drawRoundRect(c.gold, cornerRadius = cr, style = androidx.compose.ui.graphics.drawscope.Stroke(1.6.dp.toPx()))
            drawRoundRect(
                c.gold.copy(alpha = 0.7f),
                topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                size = androidx.compose.ui.geometry.Size(size.width - 2 * inset, size.height - 2 * inset),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(r - inset),
                style = androidx.compose.ui.graphics.drawscope.Stroke(0.7.dp.toPx()),
            )
            // معيّن عند كل طرف
            val d = size.height * 0.22f
            listOf(r, size.width - r).forEach { x ->
                val y = size.height / 2
                drawPath(
                    androidx.compose.ui.graphics.Path().apply { moveTo(x, y - d); lineTo(x + d, y); lineTo(x, y + d); lineTo(x - d, y); close() },
                    c.gold,
                )
                drawCircle(c.paper, radius = d * 0.3f, center = androidx.compose.ui.geometry.Offset(x, y))
            }
        }
        Text(
            "سورة ${MushafText.surahName(surah)}",
            style = TextStyle(
                fontFamily = Amiri,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                fontSize = (height.value * 0.44f).sp,
                color = c.ink,
            ),
            maxLines = 1,
        )
    }
}
