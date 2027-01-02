package app.wird

import app.wird.domain.PageFit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.security.MessageDigest

class PageFitTest {
    private val longest = 15.7f

    /** هاتف بالطول: الصفحة كاملة على عرضها كما كانت. */
    @Test
    fun portraitStaysWhole() {
        val f = PageFit.of(185, 345f, 700f, 345f, longest)
        assertFalse(f.scroll)
        assertEquals(345f, f.column, 0f)
        assertEquals(345f * 0.96f / longest, f.size, 0.01f)
        assertEquals(700f / 15, f.slot, 0.01f)
    }

    /** ارتفاع أقل بقليل: يصغر العمود والخط معًا، فلا تتباعد الكلمات. */
    @Test
    fun slightlyShortShrinksTogether() {
        val f = PageFit.of(185, 363f, 540f, 363f, longest)
        assertFalse(f.scroll)
        assertTrue(f.column < 363f)
        assertEquals(0.96f / longest, f.size / f.column, 0.0001f)
        assertEquals(PageFit.ROOM, f.slot / f.size, 0.001f)
    }

    /** بالعرض: عمود واسع، وخط أكبر من الطول، وسطر بضعفه. */
    @Test
    fun landscapeScrolls() {
        val f = PageFit.of(185, 825f, 250f, 620f, longest)
        assertTrue(f.scroll)
        assertEquals(620f, f.column, 0f)
        assertEquals(2f, f.slot / f.size, 0.001f)
        assertTrue(f.size > 1.7f * 345f * 0.96f / longest)
    }

    /** لا تُسحب الصفحة إلا ليكبر خطها عمّا كان كاملًا. */
    @Test
    fun scrollingAlwaysGains() {
        for (w in 300..1400 step 11) for (h in 200..1400 step 13) {
            val f = PageFit.of(185, w.toFloat(), h.toFloat(), minOf(620f, w.toFloat()), longest)
            if (f.scroll) assertTrue("$w×$h", f.size > h / 15f / PageFit.ROOM)
        }
    }

    /** على أي مقاس: السطر يتّسع لعلاماته، ونسبة الخط إلى العمود واحدة. */
    @Test
    fun everySizeHasRoom() {
        for (w in 200..1400 step 7) for (h in 100..1400 step 9) for (p in listOf(1, 185)) {
            val f = PageFit.of(p, w.toFloat(), h.toFloat(), minOf(620f, w.toFloat()), longest)
            assertTrue("$w×$h", f.slot / f.size >= PageFit.ROOM - 0.001f)
            assertEquals(PageFit.fill(p) / longest, f.size / f.column, 0.0001f)
            assertTrue(f.column <= w + 0.01f)
            if (!f.scroll) assertTrue(f.slot * 15 <= h + 0.1f)
        }
    }

    /** نص المصحف كما بُني من الملف الرسمي، وبصمة لكل صفحة من صفحاته. */
    @Test
    fun mushafTextIsUntouched() {
        val dir = listOf(File("src/main/assets/mushaf"), File("app/src/main/assets/mushaf")).first { it.exists() }
        val sha = MessageDigest.getInstance("SHA-256").digest(File(dir, "v2.txt").readBytes()).joinToString("") { "%02x".format(it) }
        assertEquals("51b1262de8bc96d99c881a165b055a7babf07d634c7f96c55b24cdb2efdda2d8", sha)
        val prints = File(dir, "v2.sha256").readLines().filter { it.isNotBlank() }
        assertEquals(604, prints.size)
        assertEquals(604, prints.toSet().size)
        assertTrue(prints.all { it.matches(Regex("[0-9a-f]{64}")) })
    }
}
