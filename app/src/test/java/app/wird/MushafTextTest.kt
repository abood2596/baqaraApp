package app.wird

import app.wird.domain.Mushaf
import app.wird.domain.MushafLine
import app.wird.domain.MushafText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MushafTextTest {
    private val text = MushafText(File("src/main/assets/mushaf/v2.txt").readText())

    @Test
    fun allPagesPresent() {
        (1..Mushaf.TOTAL).forEach { p ->
            val lines = text.page(p)
            assertTrue("page $p", lines.size in 1..15)
        }
        assertEquals(15, text.page(250).size)
        assertEquals(114, MushafText.SURAHS.size)
    }

    @Test
    fun surahsAndPages() {
        assertEquals(1, text.startPage(1))
        assertEquals(2, text.startPage(2))
        assertEquals(50, text.startPage(3))
        assertEquals(3, text.surahOf(50))
        assertEquals(2, text.surahOf(49))
        assertEquals("البقرة", MushafText.surahName(2))
        assertEquals(MushafLine.Type.SURAH, text.page(2).first().type)
        assertEquals(MushafLine.Type.BASMALA, text.page(2)[1].type)
    }

    @Test
    fun everyAyahLineHasWords() {
        (1..Mushaf.TOTAL).flatMap { text.page(it) }.filter { it.type == MushafLine.Type.AYAH }.forEach {
            assertTrue(it.words.isNotEmpty() && it.location.isNotEmpty())
        }
    }
}
