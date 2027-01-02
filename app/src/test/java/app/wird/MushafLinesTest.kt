package app.wird

import android.graphics.Bitmap
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.wird.data.MushafFonts
import app.wird.domain.MushafLine
import app.wird.domain.MushafText
import app.wird.domain.PageFit
import app.wird.ui.screens.MushafLines
import app.wird.ui.screens.MushafPageView
import app.wird.ui.screens.PageScale
import app.wird.ui.screens.PageSpot
import app.wird.ui.screens.PageStyle
import app.wird.ui.screens.longestLine
import app.wird.ui.screens.pageFamily
import app.wird.ui.theme.WirdTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.abs

/**
 * فاحص نص المصحف بخطوطه الحقيقية. يأخذ الصفحات التي خطوطها في مجلد MUSHAF_FONTS، ويُتخطّى بلا خطوط.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w900dp-h1400dp-440dpi")
class MushafLinesTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var text: MushafText
    private var pages = emptyList<Int>()
    private var measurer: TextMeasurer? = null

    /** شاشات التجربة: الاسم، وعرضها، وارتفاعها بعد أشرطة النظام. */
    private val screens = listOf(
        Triple("هاتف بالطول", 393, 800), Triple("هاتف بالعرض", 825, 393),
        Triple("قديم بالطول", 411, 660), Triple("قديم بالعرض", 683, 411),
        Triple("صغير بالطول", 360, 568), Triple("صغير بالعرض", 592, 360),
        Triple("نصف الشاشة", 393, 400), Triple("نصفها بالعرض", 410, 393),
        Triple("تابلت بالطول", 800, 1230), Triple("تابلت بالعرض", 1280, 750),
    )

    @Before
    fun fonts() {
        val dir = System.getenv("MUSHAF_FONTS")?.let(::File)
        assumeTrue("بلا خطوط", dir?.isDirectory == true)
        MushafFonts.allowNetwork = false
        pages = dir!!.listFiles()!!.mapNotNull { f ->
            val n = Regex("p(\\d+)\\.ttf").matchEntire(f.name)?.groupValues?.get(1)?.toInt() ?: return@mapNotNull null
            f.copyTo(MushafFonts.file(rule.activity, n), overwrite = true)
            n
        }.sorted()
        MushafFonts.scan(rule.activity)
        text = MushafFonts.text(rule.activity)
        pages.forEach { assertTrue("بصمة الصفحة $it", MushafFonts.verified(rule.activity, it)) }
    }

    private data class Word(val text: String, val x: Float, val y: Float, val layout: TextLayoutResult)

    private fun words(): List<Word> = rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true)
        .fetchSemanticsNodes().map { n ->
            val out = mutableListOf<TextLayoutResult>()
            n.config[SemanticsActions.GetTextLayoutResult].action!!(out)
            Word(out[0].layoutInput.text.text, n.positionInRoot.x, n.positionInRoot.y, out[0])
        }

    private fun shot(): Bitmap {
        val v = (rule.activity.findViewById<ViewGroup>(android.R.id.content)).getChildAt(0)
        return Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888).also { v.draw(android.graphics.Canvas(it)) }
    }

    /** ما يجب أن يظهر: كل كلمة مرسومة في مكانها كاملة بلا أي حدّ. */
    private fun expected(w: Int, h: Int, all: List<Word>): Bitmap {
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        b.eraseColor(Color.White.toArgb())
        val c = Canvas(b.asImageBitmap())
        all.forEach {
            c.save()
            val paragraph = it.layout.multiParagraph
            if (it.layout.layoutInput.style.textAlign == TextAlign.Center) {
                // البسملة في وسط سطرها: نقيسها وحدها حتى لا يفرق نصف بكسل
                c.translate(it.x, it.y)
                measurer!!.measure(it.text, it.layout.layoutInput.style, density = it.layout.layoutInput.density).multiParagraph.paint(c)
            } else {
                // التخطيط المُعاد هنا بعرض السطر كله، والكلام على يمينه
                c.translate(it.x + it.layout.size.width - paragraph.width, it.y)
                paragraph.paint(c)
            }
            c.restore()
        }
        return b
    }

    private fun lost(): Int {
        rule.waitForIdle()
        val a = shot()
        val b = expected(a.width, a.height, words())
        val pa = IntArray(a.width * a.height).also { a.getPixels(it, 0, a.width, 0, 0, a.width, a.height) }
        val pb = IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }
        a.recycle(); b.recycle()
        return pa.indices.count { i -> abs((pa[i] and 0xff) - (pb[i] and 0xff)) > 24 }
    }

    /** أسطر الصفحة وحدها بلا ألواح السور، فاللوح ليس كلامًا يُقاس. */
    private fun plain(n: Int): List<MushafLine> =
        text.page(n).map { if (it.type == MushafLine.Type.SURAH) it.copy(type = MushafLine.Type.AYAH, words = emptyList()) else it }

    /** كل كلمة في كل صفحة تُرسم مع القص وبلا قص، والفرق صفر، على أضيق سطر مسموح وعلى سطر السحب. */
    @Test
    fun nothingIsClipped() {
        var page by mutableStateOf(pages.first())
        var shape by mutableStateOf(0)
        rule.setContent {
            WirdTheme(dark = false) {
                PageScale {
                    Box(Modifier.fillMaxSize().background(Color.White).padding(20.dp)) {
                        key(page, shape) {
                            val d = LocalDensity.current
                            val family = remember { pageFamily(MushafFonts.typeface(rule.activity, page)!!) }
                            val m = rememberTextMeasurer().also { measurer = it }
                            val long = remember { longestLine(text.page(page), family, m, d) }
                            val (col, room) = listOf(345 to PageFit.ROOM, 271 to PageFit.ROOM, 620 to PageFit.EASY)[shape]
                            val w = with(d) { col.dp.toPx() }
                            val size = w * PageFit.fill(page) / long
                            MushafLines(plain(page), family, PageFit(shape == 2, w, size, size * room))
                        }
                    }
                }
            }
        }
        val bad = mutableListOf<String>()
        pages.forEach { p ->
            (if (pages.size > 50) listOf(2) else listOf(0, 1, 2)).forEach { s ->
                rule.runOnIdle { page = p; shape = s }
                val n = lost()
                if (n > 0) bad += "الصفحة $p شكل $s: $n"
            }
        }
        assertTrue("بكسلات ضائعة: $bad", bad.isEmpty())
    }

    /** الفاحص نفسه يرى العطل القديم: سطر ضيق وكلمة على حدود مربعها. */
    @Test
    fun detectorSeesTheOldFault() {
        rule.setContent {
            WirdTheme(dark = false) {
                val p = 185.takeIf { it in pages } ?: pages.first()
                val family = pageFamily(MushafFonts.typeface(rule.activity, p)!!)
                val size = with(LocalDensity.current) { 9.dp.toSp() }
                Column(Modifier.fillMaxSize().background(Color.White).wrapContentSize(Alignment.TopCenter).width(700.dp)) {
                    plain(p).forEach { l ->
                        Row(Modifier.fillMaxWidth().height(13.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            l.words.forEach { Text(it, style = TextStyle(fontFamily = family, fontSize = size, color = Color.Black, platformStyle = PlatformTextStyle(includeFontPadding = false)), maxLines = 1, softWrap = false) }
                        }
                    }
                }
            }
        }
        assertTrue(lost() > 0)
    }

    /** على كل شاشة وكل حجم خط للجهاز: كل كلمات الصفحة موجودة، في أسطرها، داخل عمودها، وللسطر ارتفاعه. */
    @Test
    fun everyWordOnEveryScreen() {
        var page by mutableStateOf(pages.first())
        var screen by mutableStateOf(0)
        var scale by mutableStateOf(1f)
        var frame by mutableStateOf(false)
        rule.setContent {
            WirdTheme(dark = false) {
                val d = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(d.density, scale)) {
                    Box(Modifier.fillMaxSize().wrapContentSize(AbsoluteAlignment.TopLeft, unbounded = true)) {
                        key(page, screen, scale, frame) {
                            Box(Modifier.requiredSize(screens[screen].second.dp, screens[screen].third.dp)) {
                                MushafPageView(page, text, if (frame) PageStyle.FRAMED else PageStyle.OPEN, Modifier)
                            }
                        }
                    }
                }
            }
        }
        val some = if (pages.size > 50) pages.filter { it % 40 == 0 } else pages
        for (p in some) for (i in screens.indices) for (f in listOf(false, true)) {
            val want = text.page(p).filter { it.type == MushafLine.Type.AYAH }
            val codes = want.flatMap { it.words }
            var first: List<String>? = null
            for (s in listOf(1f, 1.3f, 2f)) {
                rule.runOnIdle { page = p; screen = i; scale = s; frame = f }
                rule.waitForIdle()
                val at = "${screens[i].first} صفحة $p خط $s إطار $f"
                val got = words().filter { w -> w.text.isNotEmpty() && w.text.all { it.code in 0xFB00..0xFDFF || it.code >= 0xFE70 } }
                assertEquals(at, codes, got.map { it.text })
                // أسطر: كلمات كل سطر على ارتفاع واحد ولا تزيد على العمود
                var k = 0
                var prev = Float.NaN
                val size = with(got.first().layout.layoutInput) { with(density) { style.fontSize.toPx() } }
                want.forEachIndexed { li, l ->
                    val row = got.subList(k, k + l.words.size)
                    k += l.words.size
                    val right = row.maxOf { it.x + it.layout.size.width }
                    val left = row.minOf { it.x }
                    assertTrue("$at: خارج الشاشة", left >= 0 && right <= with(rule.density) { screens[i].second.dp.toPx() })
                    // العربية من اليمين: كل كلمة عن يسار سابقتها بلا تراكب
                    row.zipWithNext { a, b -> assertTrue("$at: تراكب في السطر ${li + 1}", b.x + b.layout.size.width <= a.x + 1.5f) }
                    val y = row.first().y
                    if (li > 0 && want[li].location.isNotEmpty() && !prev.isNaN()) assertTrue("$at: السطر ${li + 1} ضيق: ${y - prev} من ${size * PageFit.ROOM}", y - prev >= size * PageFit.ROOM - 3f)
                    prev = y
                }
                // حجم خط الجهاز لا يغيّر شيئًا
                val now = got.map { "${it.text}${it.x},${it.y}" }
                if (first == null) first = now else assertEquals(at, first, now)
            }
        }
    }

    /** بالعرض: لا تُعدّ الصفحة مقروءة حتى يظهر آخرها، ويرجع لنفس السطر بعد التدوير. */
    @Test
    fun scrolledPageKeepsItsPlace() {
        val p = 185.takeIf { it in pages } ?: pages.last()
        val ended = mutableSetOf<Int>()
        var line = 0
        val spot = object : PageSpot {
            override fun line(page: Int) = line
            override fun opened(page: Int) { ended -= page }
            override fun moved(page: Int, line: Int) { this@MushafLinesTest.at = line }
            override fun ended(page: Int) { ended += page }
        }
        var wide by mutableStateOf(true)
        rule.setContent {
            WirdTheme(dark = false) {
                Box(Modifier.fillMaxSize().wrapContentSize(AbsoluteAlignment.TopLeft, unbounded = true)) {
                    key(wide) {
                        Box(if (wide) Modifier.requiredSize(825.dp, 393.dp) else Modifier.requiredSize(393.dp, 800.dp)) {
                            MushafPageView(p, text, PageStyle.OPEN, Modifier, spot)
                        }
                    }
                }
            }
        }
        rule.waitForIdle()
        assertTrue("عُدّت قبل آخرها", ended.isEmpty())
        rule.onNode(hasScrollAction()).performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 900f) }
        rule.waitForIdle()
        assertTrue("لم يتحرك: $at", at in 2..8)
        assertTrue(ended.isEmpty())
        line = at
        // بالطول الصفحة كاملة، ثم يعود بالعرض
        rule.runOnIdle { wide = false }
        rule.waitForIdle()
        assertTrue("بالطول كلها ظاهرة", p in ended)
        ended.clear()
        val kept = line
        rule.runOnIdle { wide = true }
        rule.waitForIdle()
        assertEquals(kept, at)
        rule.onNode(hasScrollAction()).performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 100_000f) }
        rule.waitForIdle()
        assertTrue("لم تُعدّ عند آخرها", p in ended)
    }

    private var at = -1
}
