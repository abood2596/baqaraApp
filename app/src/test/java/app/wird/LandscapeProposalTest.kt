package app.wird

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.wird.data.MushafFonts
import app.wird.domain.Mushaf
import app.wird.domain.MushafLine
import app.wird.domain.MushafText
import app.wird.ui.screens.*
import app.wird.ui.theme.Amiri
import app.wird.ui.theme.Wird
import app.wird.ui.theme.WirdTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** مؤقت للمراجعة: يرسم اقتراح القراءة بالعرض بخطوط الصفحات الحقيقية، ويقيس سبب القص. لا يُدمج. */
abstract class LandBase(private val name: String, private val dark: Boolean) {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun run() {
        val ctx = rule.activity
        MushafFonts.allowNetwork = false
        File(System.getenv("MUSHAF_FONTS")!!).listFiles()!!.forEach { f ->
            f.copyTo(MushafFonts.file(ctx, f.nameWithoutExtension.removePrefix("p").toInt()), overwrite = true)
        }
        MushafFonts.scan(ctx)
        val text = MushafFonts.text(ctx)
        val out = File("build/land").apply { mkdirs() }
        val log = StringBuilder()
        val scroll = ScrollState(0)
        rule.setContent {
            WirdTheme(dark = dark) {
                when {
                    name.startsWith("now") -> MushafPageView(185, text, PageStyle.OPEN, Modifier)
                    name.startsWith("two") -> Row(Modifier.fillMaxSize()) {
                        Box(Modifier.weight(1f)) { Spread(185, text) }
                        Box(Modifier.weight(1f)) { Spread(186, text) }
                    }
                    else -> Wide(185, text, if (name.contains("full")) 745.dp else 620.dp, scroll)
                }
                if (name == "now") Measure(text, log)
            }
        }
        rule.waitForIdle()
        if (name.endsWith("mid")) { rule.runOnIdle { kotlinx.coroutines.runBlocking { scroll.scrollTo((scroll.maxValue * 0.42f).toInt()) } }; rule.waitForIdle() }
        val v = rule.activity.window.decorView
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(b))
        File(out, "land-$name-${if (dark) "dark" else "light"}.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        if (log.isNotEmpty()) File(out, "measure.txt").writeText("$log\nscrollMax ${scroll.maxValue}")
    }
}

@Composable private fun Measure(text: MushafText, log: StringBuilder) {
    val m = rememberTextMeasurer()
    val d = LocalDensity.current
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val fam = FontFamily(androidx.compose.ui.text.font.Typeface(MushafFonts.typeface(ctx, 185)!!))
    val w = text.page(185)[0].words[1]
    log.append("density ${d.density} fontScale ${d.fontScale}\n")
    for (ratio in listOf(1.45f, 1.6f, 1.8f, 1.85f, 2.1f)) {
        val size = 40f
        val st = TextStyle(fontFamily = fam, fontSize = size.sp, lineHeight = (size * 1.35f).sp, platformStyle = PlatformTextStyle(includeFontPadding = false),
            lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None))
        val px = with(d) { size.sp.toPx() }
        val r = m.measure(w, st, maxLines = 1, softWrap = false, constraints = Constraints(maxHeight = (px * ratio).toInt()))
        log.append("slot/size $ratio: paragraphHeight/size ${r.multiParagraph.height / px} box ${r.size} overflowH ${r.didOverflowHeight} overflowW ${r.didOverflowWidth} visual ${r.hasVisualOverflow}\n")
    }
}

/** أسطر الصفحة على عرض معلوم: الخط من العرض وحده، وللسطر ارتفاع يتّسع لكل علامة، ولا قص. */
@Composable private fun Lines(page: Int, text: MushafText, width: Dp, slot: Float) {
    val c = Wird.colors
    val d = LocalDensity.current
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val tf = remember(page) { MushafFonts.typeface(ctx, page)!! }
    val fam = remember(tf) { FontFamily(androidx.compose.ui.text.font.Typeface(tf)) }
    val m = rememberTextMeasurer()
    val lines = text.page(page)
    val px = with(d) { width.toPx() }
    val base = TextStyle(fontFamily = fam, fontSize = 100.sp)
    val longest = lines.filter { it.type == MushafLine.Type.AYAH }.maxOf { l -> l.words.sumOf { m.measure(it, base).size.width } }
    val size = 100f * px * 0.96f / longest
    val st = TextStyle(fontFamily = fam, fontSize = size.sp, color = c.ink, platformStyle = PlatformTextStyle(includeFontPadding = false))
    val h = with(d) { (size.sp.toPx() * slot).toDp() }
    Column(Modifier.width(width)) {
        lines.forEach { l ->
            Row(Modifier.fillMaxWidth().height(h).wrapContentHeight(unbounded = true), horizontalArrangement = if (l.centered) Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally) else Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                l.words.forEach { Text(it, style = st, maxLines = 1, softWrap = false, overflow = TextOverflow.Visible) }
            }
        }
    }
}

@Composable private fun Head(n: Int, text: MushafText, modifier: Modifier) {
    val c = Wird.colors
    Box(modifier.height(50.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val y = size.height / 2; val m = size.width / 2; val cw = minOf(size.width * 0.24f, 112.dp.toPx()); val ch = 16.dp.toPx(); val r = 16.dp.toPx()
            ornamentBand(c.gold, y, 2 * r + 42.dp.toPx(), m - cw - 6.dp.toPx())
            ornamentBand(c.gold, y, m + cw + 6.dp.toPx(), size.width - r - 6.dp.toPx())
            gildedCapsule(Offset(m - cw, y - ch), Size(2 * cw, 2 * ch), c.paper, c.ink, c.gold, dark = false)
            gildedRosette(Offset(r + 1.dp.toPx(), y), r, c.paper, c.ink, wide = true)
            gildedRosette(Offset(size.width - 7.dp.toPx(), y), 6.dp.toPx(), c.paper, c.ink, jewel = c.accent)
        }
        Text("سورة ${MushafText.surahName(text.surahOf(n))}", style = TextStyle(fontFamily = Amiri, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = c.ink), maxLines = 1)
        Row(Modifier.align(AbsoluteAlignment.CenterLeft), horizontalArrangement = Arrangement.Absolute.Left, verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(34.dp), contentAlignment = Alignment.Center) { Text(arabicDigits(Mushaf.juzOf(n)), style = TextStyle(fontFamily = Amiri, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = c.ink)) }
            Text("الجزء", style = TextStyle(fontFamily = Amiri, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = c.ink.copy(alpha = 0.72f)), modifier = Modifier.absolutePadding(left = 4.dp))
        }
    }
}

@Composable private fun Paper(spineLeft: Boolean, content: @Composable BoxScope.() -> Unit) {
    val c = Wird.colors
    Box(Modifier.fillMaxSize().background(c.paper).drawBehind {
        drawRect(Brush.verticalGradient(listOf(c.ink.copy(alpha = 0.06f), Color.Transparent, Color.Transparent, c.ink.copy(alpha = 0.07f))))
        var y = 0f
        while (y < size.height) { drawLine(c.ink.copy(alpha = 0.018f), Offset(0f, y), Offset(size.width, y), 0.5.dp.toPx()); y += 3.dp.toPx() }
        val s = 44.dp.toPx()
        drawRect(Brush.horizontalGradient(if (spineLeft) listOf(c.ink.copy(alpha = 0.16f), c.ink.copy(alpha = 0.05f), Color.Transparent) else listOf(Color.Transparent, c.ink.copy(alpha = 0.05f), c.ink.copy(alpha = 0.16f)),
            startX = if (spineLeft) 0f else size.width - s, endX = if (spineLeft) s else size.width), topLeft = Offset(if (spineLeft) 0f else size.width - s, 0f), size = Size(s, size.height))
        for (i in 0 until 5) { val x = if (spineLeft) size.width - 0.8.dp.toPx() - i * 1.8.dp.toPx() else 0.8.dp.toPx() + i * 1.8.dp.toPx(); drawLine(c.ink.copy(alpha = 0.20f - i * 0.035f), Offset(x, 0f), Offset(x, size.height), 0.7.dp.toPx()) }
    }, content = content)
}

/** الاقتراح: الصفحة نفسها بأسطرها، مكبّرة على العرض، تُسحب لتحت، ورقمها وتقدّمك ثابتان على الطرف. */
@Composable private fun Wide(n: Int, text: MushafText, width: Dp, scroll: ScrollState) {
    val c = Wird.colors
    Paper(spineLeft = n % 2 == 1) {
        Column(Modifier.fillMaxSize().verticalScroll(scroll), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(10.dp))
            Head(n, text, Modifier.width(width))
            Spacer(Modifier.height(6.dp))
            Lines(n, text, width, 2.0f)
            Spacer(Modifier.height(70.dp))
        }
        // ميدالية الصفحة على الطرف الخارجي، وخيط ذهبي يقول أين أنت من الصفحة
        Box(Modifier.align(AbsoluteAlignment.CenterRight).width(56.dp).fillMaxHeight()) {
            Canvas(Modifier.fillMaxSize()) {
                val x = size.width / 2; val top = 78.dp.toPx(); val bot = size.height - 24.dp.toPx()
                gildedMedallion(Offset(x, 40.dp.toPx()), 20.dp.toPx(), c.paper, c.ink, c.accent)
                drawLine(c.gold.copy(alpha = 0.35f), Offset(x, top), Offset(x, bot), 1.2.dp.toPx())
                val f = if (scroll.maxValue == 0 || scroll.maxValue == Int.MAX_VALUE) 0f else scroll.value.toFloat() / scroll.maxValue
                val y = top + (bot - top) * (0.02f + 0.96f * f)
                drawLine(c.gold, Offset(x, top), Offset(x, y), 2.4.dp.toPx())
                gildedRosette(Offset(x, y), 7.dp.toPx(), c.paper, c.ink, jewel = c.accent)
            }
            Text(arabicDigits(n), style = TextStyle(fontFamily = Amiri, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = c.ink), modifier = Modifier.align(Alignment.TopCenter).height(80.dp).wrapContentHeight(Alignment.CenterVertically).offset(y = (-1).dp))
        }
    }
}

/** شاشة كبيرة: صفحتان متقابلتان كالمصحف المفتوح. */
@Composable private fun Spread(n: Int, text: MushafText) {
    val c = Wird.colors
    Paper(spineLeft = n % 2 == 1) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 30.dp, vertical = 14.dp), contentAlignment = Alignment.Center) {
            val w = minOf(maxWidth, (maxHeight - 104.dp) / 1.86f)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Head(n, text, Modifier.width(w))
                Lines(n, text, w, 1.86f)
                Box(Modifier.width(w).height(46.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        val y = size.height / 2; val m = size.width / 2; val r = 18.dp.toPx()
                        ornamentBand(c.gold, y, 16.dp.toPx(), m - r - 8.dp.toPx()); ornamentBand(c.gold, y, m + r + 8.dp.toPx(), size.width - 16.dp.toPx())
                        gildedMedallion(Offset(m, y), r, c.paper, c.ink, c.accent)
                    }
                    Text(arabicDigits(n), style = TextStyle(fontFamily = Amiri, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = c.ink))
                }
            }
        }
    }
}

@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w873dp-h393dp-land-440dpi")
class LandPhoneTest(name: String, dark: Boolean) : LandBase(name, dark) {
    companion object {
        @JvmStatic @ParameterizedRobolectricTestRunner.Parameters(name = "{0}-{1}")
        fun p() = listOf("now", "comfort", "comfort-mid", "full").flatMap { listOf(arrayOf<Any>(it, false), arrayOf<Any>(it, true)) }
    }
}

@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w1280dp-h800dp-land-xhdpi")
class LandTabletTest(name: String, dark: Boolean) : LandBase(name, dark) {
    companion object {
        @JvmStatic @ParameterizedRobolectricTestRunner.Parameters(name = "{0}-{1}")
        fun p() = listOf(arrayOf<Any>("two", false))
    }
}
