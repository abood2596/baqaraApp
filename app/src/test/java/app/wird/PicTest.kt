package app.wird

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import app.wird.data.MushafFonts
import app.wird.ui.screens.MushafPageView
import app.wird.ui.screens.PageStyle
import app.wird.ui.theme.WirdTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** مؤقت للمراجعة: صور الصفحات بالطول، لمقارنتها مع 4.0.0. لا يُدمج. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h825dp-440dpi")
class PicTest(private val page: Int, private val dark: Boolean, private val frame: Boolean) {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun run() {
        val ctx = rule.activity
        MushafFonts.allowNetwork = false
        File(System.getenv("MUSHAF_FONTS")!!, "p$page.ttf").copyTo(MushafFonts.file(ctx, page), overwrite = true)
        MushafFonts.scan(ctx)
        val text = MushafFonts.text(ctx)
        rule.setContent { WirdTheme(dark = dark) { MushafPageView(page, text, if (frame) PageStyle.FRAMED else PageStyle.OPEN, Modifier) } }
        rule.waitForIdle()
        val v = ctx.window.decorView
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(b))
        File("build/pics").apply { mkdirs() }.resolve("p$page-${if (dark) "dark" else "light"}-${if (frame) "frame" else "open"}.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    companion object {
        @JvmStatic @ParameterizedRobolectricTestRunner.Parameters(name = "{0}-{1}-{2}")
        fun p() = listOf(1, 2, 3, 50, 76, 185, 187, 255, 604).flatMap { listOf(arrayOf<Any>(it, false, false), arrayOf<Any>(it, true, false), arrayOf<Any>(it, false, true)) }
    }
}
