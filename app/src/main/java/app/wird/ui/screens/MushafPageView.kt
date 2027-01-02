package app.wird.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.wird.data.MushafFonts
import app.wird.domain.Mushaf
import app.wird.domain.MushafText
import app.wird.ui.components.LineButton
import app.wird.ui.components.ShamsaMark
import app.wird.ui.theme.Amiri
import app.wird.ui.theme.Wird
import app.wird.ui.theme.WirdType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** شكل صفحة المصحف: مفتوحة بلا إطار، أو بإطار مذهّب كامل. */
enum class PageStyle(val key: String, val title: String) {
    OPEN("open", "صفحة مفتوحة"),
    FRAMED("framed", "إطار مذهّب");

    companion object {
        // اختيارك: الصفحة المفتوحة هي الأساس
        fun of(key: String?): PageStyle = entries.firstOrNull { it.key == key } ?: OPEN
    }
}

/** أرقام عربية مشرقية لرقم الصفحة، كما في المصحف المطبوع. */
internal fun arabicDigits(n: Int): String = n.toString().map { '٠' + (it - '0') }.joinToString("")

/**
 * صفحة واحدة بالشكل المختار. الورق له عمق: ظل خفيف عند الكعب، وحافة أوراق عند الطرف الخارجي،
 * والذهب في الرأس والذيل وشارات السور فقط.
 */
@Composable
internal fun MushafPageView(n: Int, text: MushafText, style: PageStyle, modifier: Modifier) {
    val c = Wird.colors
    // الصفحة الفردية يمنى في المصحف المطبوع، فكعبها على اليسار
    val spineLeft = n % 2 == 1
    Box(
        modifier
            .fillMaxSize()
            .background(c.paper)
            .drawBehind { paperDepth(c.ink, spineLeft) }
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        val frame = style == PageStyle.FRAMED
        Column(
            Modifier
                .fillMaxSize()
                .then(if (frame) Modifier.padding(horizontal = 8.dp, vertical = 8.dp).drawBehind { illuminatedFrame(c.gold, c.ink) } else Modifier)
                .padding(horizontal = if (frame) 22.dp else 24.dp, vertical = if (frame) 18.dp else 12.dp),
        ) {
            PageHead(n, text, frame)
            Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = 4.dp), contentAlignment = Alignment.Center) {
                PageBody(n, text)
            }
            PageFoot(n, frame)
        }
    }
}

/** رأس الصفحة: اسم السورة في خرطوشة ذهب، ورقم الجزء في وردة على الطرف، وبينهما أشرطة زخرفة. */
@Composable
private fun PageHead(n: Int, text: MushafText, frame: Boolean) {
    val c = Wird.colors
    Box(Modifier.fillMaxWidth().height(46.dp).padding(bottom = 4.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val y = size.height / 2
            val cw = size.width * 0.24f
            val ch = 15.dp.toPx()
            val m = size.width / 2
            val rose = 15.dp.toPx()
            // أشرطة الزخرفة بين الخرطوشة ووردتَي الطرفين
            ornamentBand(c.gold, y, 2 * rose + 40.dp.toPx(), m - cw - 6.dp.toPx())
            ornamentBand(c.gold, y, m + cw + 6.dp.toPx(), size.width - rose - 6.dp.toPx())
            gildedCapsule(Offset(m - cw, y - ch), Size(2 * cw, 2 * ch), c.paper, c.ink, c.gold, dark = false)
            // وردة الجزء يسارًا، ووردة صغيرة يمينًا
            gildedRosette(Offset(rose + 1.dp.toPx(), y), rose, c.paper, c.ink, wide = true)
            gildedRosette(Offset(size.width - 7.dp.toPx(), y), 6.dp.toPx(), c.paper, c.ink, jewel = c.accent)
        }
        Text(
            "سورة ${MushafText.surahName(text.surahOf(n))}",
            style = TextStyle(fontFamily = Amiri, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = c.ink),
            maxLines = 1,
        )
        Row(Modifier.align(AbsoluteAlignment.CenterLeft), horizontalArrangement = Arrangement.Absolute.Left, verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(32.dp), contentAlignment = Alignment.Center) {
                Text(arabicDigits(Mushaf.juzOf(n)), style = TextStyle(fontFamily = Amiri, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = c.ink), maxLines = 1)
            }
            Text("الجزء", style = TextStyle(fontFamily = Amiri, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = c.ink.copy(alpha = 0.72f)), modifier = Modifier.absolutePadding(left = 3.dp), maxLines = 1)
        }
    }
}

/** ذيل الصفحة: رقمها في ميدالية مذهّبة من ست عشرة فصّة، فوقها جوهرة برتقالية، وعلى جانبيها أشرطة زخرفة. */
@Composable
private fun PageFoot(n: Int, frame: Boolean) {
    val c = Wird.colors
    Box(Modifier.fillMaxWidth().height(44.dp).padding(top = 2.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val y = size.height / 2
            val m = size.width / 2
            val r = 17.dp.toPx()
            ornamentBand(c.gold, y, 16.dp.toPx(), m - r - 8.dp.toPx())
            ornamentBand(c.gold, y, m + r + 8.dp.toPx(), size.width - 16.dp.toPx())
            gildedMedallion(Offset(m, y), r, c.paper, c.ink, c.accent)
        }
        Text(arabicDigits(n), style = TextStyle(fontFamily = Amiri, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = c.ink), maxLines = 1)
    }
}

/** جسم الصفحة: الأسطر بخطها إن نزل، وإلا هيكل الصفحة مع تقدّم التنزيل الحقيقي. */
@Composable
private fun PageBody(n: Int, text: MushafText) {
    val ctx = LocalContext.current
    val have by MushafFonts.have.collectAsState()
    var failed by remember(n) { mutableStateOf(false) }
    if (n in have) {
        val tf = remember(n) { MushafFonts.typeface(ctx, n) }
        if (tf != null) MushafLines(n, text.page(n), tf) else LaunchedEffect(n) { failed = true }
        return
    }
    LaunchedEffect(n, failed) {
        if (failed) return@LaunchedEffect
        launch { MushafFonts.ensure(ctx, n) }
        // قد تكون الصفحة قيد التنزيل من مكان آخر، فننتظر ظهورها قليلًا قبل إعلان الفشل
        // وعلى الشبكة الضعيفة نمهلها ما دام التنزيل يتقدّم
        while (n !in MushafFonts.have.value) {
            val before = MushafFonts.progress.value[n]
            val got = withTimeoutOrNull(20_000) { MushafFonts.have.first { n in it } }
            if (got == null && MushafFonts.progress.value[n] == before) {
                failed = true
                break
            }
        }
    }
    PageSkeleton(n, text, failed = failed, onRetry = { failed = false })
}

/** هيكل الصفحة أثناء التنزيل: أسطرها الخمسة عشر باهتة، وفوقها بطاقة صغيرة بالتقدّم. */
@Composable
private fun PageSkeleton(n: Int, text: MushafText, failed: Boolean, onRetry: () -> Unit) {
    val c = Wird.colors
    val ctx = LocalContext.current
    val progress by MushafFonts.progress.collectAsState()
    val have by MushafFonts.have.collectAsState()
    val lines = remember(n) { text.page(n) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val rows = maxOf(lines.size, 8)
        val rowH = maxHeight / rows
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) {
            lines.forEachIndexed { i, l ->
                val w = when (l.type) {
                    app.wird.domain.MushafLine.Type.SURAH -> 1f
                    app.wird.domain.MushafLine.Type.BASMALA -> 0.55f
                    else -> if (l.centered) 0.6f else if (i == lines.lastIndex) 0.82f else 1f
                }
                Box(Modifier.fillMaxWidth().height(rowH), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier
                            .fillMaxWidth(w)
                            .height(if (l.type == app.wird.domain.MushafLine.Type.SURAH) 22.dp else 7.dp)
                            .background(
                                if (l.type == app.wird.domain.MushafLine.Type.SURAH) c.gold.copy(alpha = 0.18f) else c.ink.copy(alpha = 0.07f),
                                RoundedCornerShape(50),
                            ),
                    )
                }
            }
        }
        Column(
            Modifier
                .align(Alignment.Center)
                .width(250.dp)
                .background(c.paper, RoundedCornerShape(14.dp))
                .border(0.8.dp, c.gold.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                .padding(horizontal = 18.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ShamsaMark(size = 40.dp)
            Spacer(Modifier.height(10.dp))
            Text(
                "سورة ${MushafText.surahName(text.surahOf(n))} · الصفحة ${arabicDigits(n)}",
                style = WirdType.body.copy(fontFamily = Amiri),
                color = c.ink,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            val online = remember(failed) { MushafFonts.online(ctx) }
            when {
                failed && !online -> {
                    Text(
                        "لا يوجد اتصال الآن. على جهازك ${have.size} صفحة تقرؤها بلا إنترنت.",
                        style = WirdType.small,
                        color = c.muted,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(10.dp))
                    LineButton("أعد المحاولة", minHeight = 44.dp, onClick = onRetry)
                }
                failed -> {
                    Text("لم يكتمل تنزيل خط الصفحة.", style = WirdType.small, color = c.muted, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(10.dp))
                    LineButton("أعد المحاولة", minHeight = 44.dp, onClick = onRetry)
                }
                else -> {
                    val f = progress[n] ?: 0f
                    GoldProgress(f)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (f > 0f) "ينزل خطها… ${arabicDigits((f * 100).toInt())}٪" else "ينزل خطها، نحو ثلث ميغا",
                        style = WirdType.small,
                        color = c.muted,
                    )
                }
            }
        }
    }
}

/** عمق الورق: ظل خفيف عند الكعب، وأطراف أوراق رفيعة عند الحافة الخارجية. */
private fun DrawScope.paperDepth(ink: Color, spineLeft: Boolean) {
    val w = size.width
    // ضوء دافئ على وسط الورقة، وظلال ناعمة عند الرأس والذيل
    drawRect(Brush.verticalGradient(listOf(ink.copy(alpha = 0.06f), Color.Transparent, Color.Transparent, ink.copy(alpha = 0.07f))))
    // ملمس الورق: خطوط «الورق المضلّع» الرفيعة جدًا، تكاد لا تُرى إلا عن قرب
    val step = 3.dp.toPx()
    val laid = ink.copy(alpha = 0.018f)
    var ly = 0f
    while (ly < size.height) {
        drawLine(laid, Offset(0f, ly), Offset(w, ly), strokeWidth = 0.5.dp.toPx())
        ly += step
    }
    // الكعب: ظل أعمق قرب الخياطة، يذوب نحو الداخل
    val shade = 40.dp.toPx()
    val dark = ink.copy(alpha = 0.16f)
    val mid = ink.copy(alpha = 0.05f)
    val spine = Brush.horizontalGradient(
        if (spineLeft) listOf(dark, mid, Color.Transparent) else listOf(Color.Transparent, mid, dark),
        startX = if (spineLeft) 0f else w - shade,
        endX = if (spineLeft) shade else w,
    )
    drawRect(spine, topLeft = Offset(if (spineLeft) 0f else w - shade, 0f), size = Size(shade, size.height))
    // حافة الأوراق: خمس ورقات رفيعة متراصّة في الطرف المقابل للكعب
    val edgeX = if (spineLeft) w - 0.8.dp.toPx() else 0.8.dp.toPx()
    for (i in 0 until 5) {
        val x = if (spineLeft) edgeX - i * 1.8.dp.toPx() else edgeX + i * 1.8.dp.toPx()
        drawLine(ink.copy(alpha = 0.20f - i * 0.035f), Offset(x, 0f), Offset(x, size.height), strokeWidth = 0.7.dp.toPx())
    }
}

/**
 * إطار مذهّب مغلق: شريط خارجي، وشريط داخلي رفيع بينهما تذهيب خفيف،
 * ووردة ذهبية من ثماني بتلات مستديرة عند كل زاوية (بلا نجمة سداسية).
 */
private fun DrawScope.illuminatedFrame(gold: Color, ink: Color) {
    val outer = 1.dp.toPx()
    val band = 6.dp.toPx()
    val r = CornerRadius(3.dp.toPx())
    // التذهيب بين الشريطين
    val mid = outer + band / 2
    drawRoundRect(gold.copy(alpha = 0.16f), topLeft = Offset(mid, mid), size = Size(size.width - 2 * mid, size.height - 2 * mid), cornerRadius = r, style = Stroke(band))
    drawRoundRect(gold.copy(alpha = 0.95f), topLeft = Offset(outer, outer), size = Size(size.width - 2 * outer, size.height - 2 * outer), cornerRadius = r, style = Stroke(2.2.dp.toPx()))
    val inner = outer + band
    drawRoundRect(gold.copy(alpha = 0.75f), topLeft = Offset(inner, inner), size = Size(size.width - 2 * inner, size.height - 2 * inner), cornerRadius = r, style = Stroke(0.8.dp.toPx()))
    // زوايا: وردة من ثماني دوائر حول دائرة
    val cr = 7.dp.toPx()
    listOf(
        Offset(inner, inner), Offset(size.width - inner, inner),
        Offset(inner, size.height - inner), Offset(size.width - inner, size.height - inner),
    ).forEach { o ->
        for (k in 0 until 8) {
            val a = Math.toRadians(k * 45.0)
            drawCircle(gold.copy(alpha = 0.9f), radius = cr * 0.36f, center = Offset(o.x + (cr * 0.62f * Math.cos(a)).toFloat(), o.y + (cr * 0.62f * Math.sin(a)).toFloat()))
        }
        drawCircle(gold, radius = cr * 0.5f, center = o)
        drawCircle(ink.copy(alpha = 0.85f), radius = cr * 0.2f, center = o)
    }
    // وسط الضلعين العلوي والسفلي: معيّن صغير
    listOf(Offset(size.width / 2, outer + band / 2), Offset(size.width / 2, size.height - outer - band / 2)).forEach { m ->
        val d = 4.dp.toPx()
        drawPath(Path().apply { moveTo(m.x, m.y - d); lineTo(m.x + d * 1.6f, m.y); lineTo(m.x, m.y + d); lineTo(m.x - d * 1.6f, m.y); close() }, gold)
    }
}
