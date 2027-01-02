package app.wird.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.wird.domain.MushafLine
import app.wird.domain.MushafText
import app.wird.domain.PageFit
import app.wird.ui.theme.Amiri
import app.wird.ui.theme.Wird

/**
 * صفحة المصحف لا تتبع حجم خط الجهاز: حجمها محسوب من عرضها وارتفاعها.
 * لو تبعته لقيس السطر على حجم ورُسم على آخر، فتضيع كلمات من آخره.
 */
@Composable
internal fun PageScale(content: @Composable () -> Unit) {
    val d = LocalDensity.current
    val page = remember(d) { Density(d.density, 1f) }
    CompositionLocalProvider(LocalDensity provides page, content = content)
}

/** عائلة خط الصفحة. */
internal fun pageFamily(typeface: android.graphics.Typeface): FontFamily =
    FontFamily(androidx.compose.ui.text.font.Typeface(typeface))

/** عرض أطول سطر في الصفحة منسوبًا إلى حجم الخط. */
internal fun longestLine(lines: List<MushafLine>, family: FontFamily, measurer: TextMeasurer, density: Density): Float {
    val base = TextStyle(fontFamily = family, fontSize = 100.sp)
    val px = with(density) { 100.sp.toPx() }
    val ayahs = lines.filter { it.type == MushafLine.Type.AYAH }
    return ayahs.filter { !it.centered }.ifEmpty { ayahs }
        .maxOfOrNull { l -> l.words.sumOf { measurer.measure(it, base, density = density).size.width } / px } ?: 1f
}

/**
 * أسطر الصفحة بخطها: كل سطر آيات مضبوط على عرض العمود كالمطبوع.
 * كل كلمة تُرسم كاملة ولو خرجت علامة منها عن مربعها، فلا نقطة تُقص ولا حركة.
 */
@Composable
internal fun MushafLines(lines: List<MushafLine>, family: FontFamily, fit: PageFit, modifier: Modifier = Modifier) {
    val c = Wird.colors
    val density = LocalDensity.current
    val size = with(density) { fit.size.toSp() }
    val style = TextStyle(
        fontFamily = family,
        fontSize = size,
        lineHeight = size * 1.35f,
        color = c.ink,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
    )
    val slot = with(density) { fit.slot.toDp() }
    val gap = with(density) { (fit.size * 0.28f).toDp() }
    val band = if (fit.scroll) (slot * 0.82f).coerceIn(40.dp, 64.dp) else slot
    Column(modifier.width(with(density) { fit.column.toDp() }), verticalArrangement = Arrangement.Center) {
        lines.forEach { l ->
            Box(Modifier.fillMaxWidth().height(slot), contentAlignment = Alignment.Center) {
                when (l.type) {
                    MushafLine.Type.SURAH -> SurahBand(l.surah, band)
                    MushafLine.Type.BASMALA -> Text(
                        MushafText.BASMALA,
                        style = TextStyle(fontFamily = Amiri, fontSize = size * 0.8f, color = c.ink, textAlign = TextAlign.Center),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Visible,
                        modifier = Modifier.wrapContentHeight(unbounded = true),
                    )
                    MushafLine.Type.AYAH -> Row(
                        Modifier.fillMaxWidth().wrapContentHeight(unbounded = true),
                        horizontalArrangement = if (l.centered) Arrangement.spacedBy(gap, Alignment.CenterHorizontally) else Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        l.words.forEach { w -> Text(w, style = style, maxLines = 1, softWrap = false, overflow = TextOverflow.Visible) }
                    }
                }
            }
        }
    }
}

/** عنوان السورة على لوح حبر غامق بإطار ذهب معدني، وعلى طرفيه وردتان بقلب برتقالي، والاسم بالذهب. */
@Composable
private fun SurahBand(surah: Int, height: Dp) {
    val c = Wird.colors
    Box(
        Modifier
            .fillMaxWidth()
            .height(height)
            .padding(vertical = height * 0.06f)
            .fillMaxHeight(),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            gildedCapsule(androidx.compose.ui.geometry.Offset.Zero, size, c.paper, c.ink, c.gold, dark = true)
            val rr = size.height * 0.26f
            val y = size.height / 2
            listOf(size.height * 0.62f, size.width - size.height * 0.62f).forEach { x ->
                gildedRosette(androidx.compose.ui.geometry.Offset(x, y), rr, c.paper, c.ink, jewel = c.accent)
            }
        }
        Text(
            "سورة ${MushafText.surahName(surah)}",
            style = TextStyle(
                color = androidx.compose.ui.graphics.Color(0xFFEBC777),
                fontFamily = Amiri,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                fontSize = (height.value * 0.5f).sp,
            ),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Visible,
            modifier = Modifier.wrapContentHeight(unbounded = true),
        )
    }
}
