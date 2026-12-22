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

/** رأس الصفحة: اسم السورة يمينًا، والجزء يسارًا، وبينهما خط ذهبي رفيع بمعيّن. */
@Composable
private fun PageHead(n: Int, text: MushafText, frame: Boolean) {
    val c = Wird.colors
    val label = WirdType.small.copy(fontFamily = Amiri, fontSize = 14.sp)
    Row(Modifier.fillMaxWidth().padding(bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("سورة ${MushafText.surahName(text.surahOf(n))}", style = label, color = c.ink.copy(alpha = 0.78f))
        Spacer(Modifier.weight(1f))
        Text("الجزء ${arabicDigits(Mushaf.juzOf(n))}", style = label, color = c.ink.copy(alpha = 0.78f))
    }
    if (!frame) HeadRule()
}

/** ذيل الصفحة: رقمها بالأرقام المشرقية بين جناحين ذهبيين. */
@Composable
private fun PageFoot(n: Int, frame: Boolean) {
    val c = Wird.colors
    Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Wing(Modifier.weight(1f), toEnd = false)
        Box(
            Modifier
                .padding(horizontal = 10.dp)
                .border(0.8.dp, c.gold.copy(alpha = 0.85f), RoundedCornerShape(50))
                .padding(horizontal = 12.dp, vertical = 1.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(arabicDigits(n), style = WirdType.small.copy(fontFamily = Amiri, fontSize = 14.sp), color = c.ink)
        }
        Wing(Modifier.weight(1f), toEnd = true)
    }
}

/** جناح ذهبي يرقّ نحو الطرف. */
@Composable
private fun Wing(modifier: Modifier, toEnd: Boolean) {
    val gold = Wird.colors.gold
    Canvas(modifier.height(8.dp)) {
        val y = size.height / 2
        val fade = Brush.horizontalGradient(
            if (toEnd) listOf(gold.copy(alpha = 0.8f), gold.copy(alpha = 0f)) else listOf(gold.copy(alpha = 0f), gold.copy(alpha = 0.8f)),
        )
        drawLine(fade, Offset(0f, y), Offset(size.width, y), strokeWidth = 0.9.dp.toPx())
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
        val got = withTimeoutOrNull(45_000) { MushafFonts.have.first { n in it } }
        if (got == null) failed = true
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
                        "ما في نت هلأ. على جهازك ${have.size} صفحة بتقدر تقرأها.",
                        style = WirdType.small,
                        color = c.muted,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(10.dp))
                    LineButton("جرّب كمان مرة", minHeight = 44.dp, onClick = onRetry)
                }
                failed -> {
                    Text("ما كمل تنزيل خط الصفحة.", style = WirdType.small, color = c.muted, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(10.dp))
                    LineButton("جرّب كمان مرة", minHeight = 44.dp, onClick = onRetry)
                }
                else -> {
                    val f = progress[n] ?: 0f
                    GoldProgress(f)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (f > 0f) "بنزّل خطها… ${arabicDigits((f * 100).toInt())}٪" else "بنزّل خطها، حوالي ثلث ميغا",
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

/** خط الرأس: شريطان ذهبيان رفيعان بينهما ثلاث معيّنات، أوضح من الفاصل العادي. */
@Composable
private fun HeadRule() {
    val gold = Wird.colors.gold
    Canvas(Modifier.fillMaxWidth().height(12.dp)) {
        val y = size.height / 2
        val m = size.width / 2
        val gap = 22.dp.toPx()
        val fadeL = Brush.horizontalGradient(listOf(gold.copy(alpha = 0.1f), gold), endX = m - gap)
        val fadeR = Brush.horizontalGradient(listOf(gold, gold.copy(alpha = 0.1f)), startX = m + gap, endX = size.width)
        drawLine(fadeL, Offset(0f, y - 1.5.dp.toPx()), Offset(m - gap, y - 1.5.dp.toPx()), strokeWidth = 1.dp.toPx())
        drawLine(fadeL, Offset(0f, y + 1.5.dp.toPx()), Offset(m - gap, y + 1.5.dp.toPx()), strokeWidth = 0.5.dp.toPx())
        drawLine(fadeR, Offset(m + gap, y - 1.5.dp.toPx()), Offset(size.width, y - 1.5.dp.toPx()), strokeWidth = 1.dp.toPx())
        drawLine(fadeR, Offset(m + gap, y + 1.5.dp.toPx()), Offset(size.width, y + 1.5.dp.toPx()), strokeWidth = 0.5.dp.toPx())
        listOf(-12f, 0f, 12f).forEach { dx ->
            val r = (if (dx == 0f) 4.5f else 2.5f).dp.toPx()
            val cx = m + dx.dp.toPx()
            drawPath(Path().apply { moveTo(cx, y - r); lineTo(cx + r, y); lineTo(cx, y + r); lineTo(cx - r, y); close() }, gold)
        }
    }
}
