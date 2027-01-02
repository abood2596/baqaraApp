package app.wird.ui.screens

import android.content.res.Configuration
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.wird.data.MushafFonts
import app.wird.domain.Mushaf
import app.wird.domain.MushafLine
import app.wird.domain.MushafText
import app.wird.domain.PageFit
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

/** مساحة أشرطة النظام كما لو كانت ظاهرة دائمًا، مع ثقب الكاميرا، فلا تقفز الصفحة حين تظهر أو تختفي. */
@OptIn(ExperimentalLayoutApi::class)
internal val pageInsets: WindowInsets
    @Composable get() = WindowInsets.systemBarsIgnoringVisibility.union(WindowInsets.displayCutout)

/** أوسع عمود للقراءة حين تُسحب الصفحة: خط كبير بلا أن تركض العين من طرف لطرف. */
private val EASY_COLUMN = 620.dp

/** شريط الميدالية وخيط التقدّم على الطرف الخارجي. */
private val RAIL = 56.dp
private val HEAD = 46.dp
private val FOOT = 44.dp

/** موضعك من الصفحة حين تُسحب: أول سطر ظاهر، وهل بلغت آخر أسطرها. */
internal interface PageSpot {
    /** السطر الذي وقفت عليه في الصفحة [page]، من صفر. */
    fun line(page: Int): Int
    /** ظهرت الصفحة مسحوبة، فآخرها لم يُر بعد. */
    fun opened(page: Int)
    fun moved(page: Int, line: Int)
    fun ended(page: Int)

    object None : PageSpot {
        override fun line(page: Int) = 0
        override fun opened(page: Int) = Unit
        override fun moved(page: Int, line: Int) = Unit
        override fun ended(page: Int) = Unit
    }
}

/**
 * صفحة واحدة بالشكل المختار. الورق له عمق: ظل خفيف عند الكعب، وحافة أوراق عند الطرف الخارجي،
 * والذهب في الرأس والذيل وشارات السور فقط.
 * إن اتّسعت الشاشة لأسطرها الخمسة عشر بقيت كاملة، وإلا كبر خطها وسُحبت لتحت ([PageFit]).
 */
@Composable
internal fun MushafPageView(n: Int, text: MushafText, style: PageStyle, modifier: Modifier, spot: PageSpot = PageSpot.None) {
    val c = Wird.colors
    // الصفحة الفردية يمنى في المصحف المطبوع، فكعبها على اليسار
    val spineLeft = n % 2 == 1
    val system = LocalDensity.current
    val font = pageFont(n)
    val insets = pageInsets
    Box(
        modifier
            .fillMaxSize()
            .background(c.paper)
            .drawBehind { paperDepth(c.ink, spineLeft) }
            .windowInsetsPadding(insets.only(WindowInsetsSides.Horizontal)),
    ) {
        PageScale {
            val d = LocalDensity.current
            val top = insets.getTop(d)
            val bottom = insets.getBottom(d)
            val frame = style == PageStyle.FRAMED
            val lines = remember(n) { text.page(n) }
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val side = if (frame) 30.dp else 24.dp
                val edge = if (frame) 26.dp else 12.dp
                // الميدالية على الطرف تحتاج مكانًا، فإن ضاق العرض بقيت الصفحة بذيلها المعتاد
                val rail = maxWidth >= 560.dp
                val fit = font.face?.let { face ->
                    val family = remember(face) { pageFamily(face) }
                    val measurer = rememberTextMeasurer()
                    val longest = remember(face, d.density) { longestLine(lines, family, measurer, d) }
                    val width = (constraints.maxWidth - with(d) { side.roundToPx() } * 2).toFloat()
                    val height = constraints.maxHeight - top - bottom - with(d) { edge.roundToPx() * 2 + HEAD.roundToPx() + FOOT.roundToPx() + 4.dp.roundToPx() * 2 }
                    val easy = if (rail) with(d) { minOf(EASY_COLUMN, maxWidth - (RAIL + 8.dp) * 2).toPx() } else width
                    PageFit.of(n, width, height.toFloat(), easy, longest) to family
                }
                if (fit == null || !fit.first.scroll) {
                    FixedPage(n, text, frame, with(d) { top.toDp() }, with(d) { bottom.toDp() }, fit?.first?.column) {
                        if (fit == null) {
                            CompositionLocalProvider(LocalDensity provides system) {
                                PageSkeleton(n, text, failed = font.failed, onRetry = font.retry)
                            }
                        } else {
                            MushafLines(lines, fit.second, fit.first, Modifier.fillMaxHeight())
                            LaunchedEffect(n) { spot.ended(n) }
                        }
                    }
                } else {
                    ScrolledPage(n, text, lines, fit.second, fit.first, frame, rail, outerRight = spineLeft, top = top, bottom = bottom, height = constraints.maxHeight, spot = spot)
                }
            }
        }
    }
}

/** الصفحة كاملة على الشاشة: رأسها وأسطرها وذيلها. */
@Composable
private fun FixedPage(n: Int, text: MushafText, frame: Boolean, top: Dp, bottom: Dp, column: Float?, body: @Composable () -> Unit) {
    val c = Wird.colors
    val width = column?.let { with(LocalDensity.current) { it.toDp() } }
    Column(
        Modifier
            .fillMaxSize()
            .padding(top = top, bottom = bottom)
            .then(if (frame) Modifier.padding(horizontal = 8.dp, vertical = 8.dp).drawBehind { illuminatedFrame(c.gold, c.ink) } else Modifier)
            .padding(horizontal = if (frame) 22.dp else 24.dp, vertical = if (frame) 18.dp else 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val fill = if (width != null) Modifier.width(width) else Modifier.fillMaxWidth()
        PageHead(n, text, fill)
        Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = 4.dp), contentAlignment = Alignment.Center) { body() }
        PageFoot(n, fill)
    }
}

/**
 * الصفحة نفسها بأسطرها، مكبّرة وتُسحب لتحت. رأسها يمشي معها، ورقمها وخيط ذهبي يقول أين أنت منها
 * ثابتان على طرفها الخارجي.
 */
@Composable
private fun ScrolledPage(
    n: Int,
    text: MushafText,
    lines: List<MushafLine>,
    family: FontFamily,
    fit: PageFit,
    frame: Boolean,
    rail: Boolean,
    outerRight: Boolean,
    top: Int,
    bottom: Int,
    height: Int,
    spot: PageSpot,
) {
    val c = Wird.colors
    val d = LocalDensity.current
    val inset = if (frame) with(d) { 14.dp.roundToPx() } else 0
    // الآيات لا تمرّ تحت أيقونات ولا أزرار: بالعرض شريط الحالة مخفي فتملأ الأسطر مكانه،
    // وخط الإيماءة الرفيع لا يحجب شيئًا، أما الأزرار الثلاثة فتقف الأسطر فوقها
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val above = if (frame || !landscape) top else 0
    val below = if (frame || bottom > with(d) { 32.dp.roundToPx() }) bottom else 0
    val leadPx = (top - above) + with(d) { 10.dp.roundToPx() }
    val view = height - above - below - 2 * inset
    val before = leadPx + with(d) { HEAD.roundToPx() + 6.dp.roundToPx() }
    val slot = kotlin.math.ceil(fit.slot).toInt()
    val exact = remember(fit) { fit.copy(slot = slot.toFloat()) }
    val column = with(d) { fit.column.toDp() }
    // عند التدوير يرجع لنفس السطر، تحت شريط الحالة لا خلفه
    val keep = top - above
    val state = remember(n, before, slot) {
        val line = Snapshot.withoutReadObservation { spot.line(n) }
        ScrollState(if (line <= 0) 0 else (before + line * slot - keep).coerceAtLeast(0))
    }
    LaunchedEffect(state, view) {
        spot.opened(n)
        snapshotFlow { state.value }.collect { v ->
            val seen = (v + keep - before).toFloat() / slot
            spot.moved(n, if (v == 0) 0 else kotlin.math.ceil(seen - 0.35f).toInt().coerceIn(0, lines.lastIndex))
            if (v + view >= before + lines.size * slot - slot / 2) spot.ended(n)
        }
    }
    Box(
        Modifier
            .fillMaxSize()
            .padding(top = with(d) { above.toDp() }, bottom = with(d) { below.toDp() })
            .then(
                if (!frame) Modifier else Modifier
                    .padding(8.dp)
                    .drawBehind { illuminatedFrame(c.gold, c.ink) }
                    .padding(vertical = with(d) { inset.toDp() } - 8.dp),
            ),
    ) {
        Column(Modifier.fillMaxSize().verticalScroll(state), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(with(d) { leadPx.toDp() }))
            PageHead(n, text, Modifier.width(column))
            Spacer(Modifier.height(6.dp))
            MushafLines(lines, family, exact)
            Spacer(Modifier.height(8.dp))
            if (rail) Spacer(Modifier.height(20.dp)) else PageFoot(n, Modifier.width(column))
            Spacer(Modifier.height(12.dp + with(d) { (bottom - below).toDp() }))
        }
        val safe = Modifier.padding(top = with(d) { (top - above).toDp() }, bottom = with(d) { (bottom - below).toDp() })
        PageRail(n, state, rail, Modifier.align(if (outerRight) AbsoluteAlignment.CenterRight else AbsoluteAlignment.CenterLeft).then(safe))
    }
}

/** الطرف الخارجي: ميدالية رقم الصفحة، وتحتها خيط ذهبي ووردة تنزل معك. على الشاشة الضيقة الخيط وحده. */
@Composable
private fun PageRail(n: Int, state: ScrollState, full: Boolean, modifier: Modifier) {
    val c = Wird.colors
    Box(modifier.width(if (full) RAIL else 24.dp).fillMaxHeight()) {
        Canvas(Modifier.fillMaxSize()) {
            val x = size.width / 2
            val from = (if (full) 78.dp else 20.dp).toPx()
            val to = size.height - 20.dp.toPx()
            if (full) gildedMedallion(Offset(x, 40.dp.toPx()), 20.dp.toPx(), c.paper, c.ink, c.accent)
            if (to <= from) return@Canvas
            drawLine(c.gold.copy(alpha = 0.35f), Offset(x, from), Offset(x, to), (if (full) 1.2.dp else 0.8.dp).toPx())
            val f = if (state.maxValue == 0 || state.maxValue == Int.MAX_VALUE) 0f else state.value.toFloat() / state.maxValue
            val y = from + (to - from) * f
            drawLine(c.gold, Offset(x, from), Offset(x, y), (if (full) 2.4.dp else 1.6.dp).toPx())
            gildedRosette(Offset(x, y), (if (full) 7.dp else 4.5.dp).toPx(), c.paper, c.ink, jewel = c.accent)
        }
        if (full) {
            Box(Modifier.fillMaxWidth().height(80.dp), contentAlignment = Alignment.Center) {
                Text(arabicDigits(n), style = TextStyle(fontFamily = Amiri, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = c.ink), maxLines = 1)
            }
        }
    }
}

/** رأس الصفحة: اسم السورة في خرطوشة ذهب، ورقم الجزء في وردة على الطرف، وبينهما أشرطة زخرفة. */
@Composable
private fun PageHead(n: Int, text: MushafText, modifier: Modifier) {
    val c = Wird.colors
    Box(modifier.height(HEAD).padding(bottom = 4.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val y = size.height / 2
            // على العمود العريض تبقى الخرطوشة بحجمها ولا تتمطّط
            val cw = minOf(size.width * 0.24f, 112.dp.toPx())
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
private fun PageFoot(n: Int, modifier: Modifier) {
    val c = Wird.colors
    Box(modifier.height(FOOT).padding(top = 2.dp), contentAlignment = Alignment.Center) {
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

/** خط الصفحة: مفتوح، أو ينزل، أو تعذّر تنزيله. */
private class PageFont(val face: android.graphics.Typeface?, val failed: Boolean, val retry: () -> Unit)

/** يفتح خط الصفحة بعد فحص بصمته، وينزّله إن غاب أو تلف. */
@Composable
private fun pageFont(n: Int): PageFont {
    val ctx = LocalContext.current
    val have by MushafFonts.have.collectAsState()
    var failed by remember(n) { mutableStateOf(false) }
    val here = n in have
    val face = remember(n, here) { if (here) MushafFonts.typeface(ctx, n) else null }
    if (face == null) {
        LaunchedEffect(n, here, failed) {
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
            // الملف سليم والجهاز لا يفتحه: لا نرسم الآيات بخط غيره
            if (here && n in MushafFonts.have.value) failed = true
        }
    }
    return PageFont(face, failed) { failed = false }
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
