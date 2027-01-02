package app.wird

import app.wird.data.MushafFonts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MushafFontsTest {
    /** أربع صفحات تنزل معًا وتنتهي في اللحظة نفسها: كلها تُعدّ على الجهاز، ولا تمحو واحدة أخرى. */
    @Test
    fun pagesFinishingTogetherAreAllKept() {
        val ctx = RuntimeEnvironment.getApplication()
        MushafFonts.deleteAll(ctx)
        val pages = 1..300
        pages.forEach { MushafFonts.file(ctx, it).writeBytes(ByteArray(2_048)) }
        runBlocking { pages.map { p -> async(Dispatchers.IO) { MushafFonts.ensure(ctx, p) } }.awaitAll() }
        assertEquals(pages.toSet(), MushafFonts.have.value)
        MushafFonts.deleteAll(ctx)
    }
}
