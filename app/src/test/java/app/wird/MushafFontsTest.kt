package app.wird

import app.wird.data.MushafFonts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import java.security.MessageDigest
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
        val blank = ByteArray(2_048)
        MushafFonts.prints = List(604) { sha(blank) }
        val pages = 1..300
        pages.forEach { MushafFonts.file(ctx, it).writeBytes(blank) }
        runBlocking { pages.map { p -> async(Dispatchers.IO) { MushafFonts.ensure(ctx, p) } }.awaitAll() }
        assertEquals(pages.toSet(), MushafFonts.have.value)
        MushafFonts.deleteAll(ctx)
    }

    private fun sha(b: ByteArray) = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }

    @After
    fun back() {
        MushafFonts.prints = null
        MushafFonts.allowNetwork = true
        MushafFonts.deleteAll(RuntimeEnvironment.getApplication())
    }

    /** ملف تالف بأي شكل لا يُفتح ولا يُقال إنه سليم: يُحذف لينزل من جديد. */
    @Test
    fun damagedFilesAreNeverOpened() {
        val ctx = RuntimeEnvironment.getApplication()
        MushafFonts.deleteAll(ctx)
        MushafFonts.allowNetwork = false
        val good = ByteArray(40_000) { (it * 31 % 251).toByte() }
        MushafFonts.prints = List(604) { sha(good) }
        val damaged = mapOf(
            "عشوائي" to ByteArray(200_000) { (it * 7 % 255).toByte() },
            "نصف ملف" to good.copyOf(good.size / 2),
            "صفحة ويب" to "<html>login</html>".repeat(200).toByteArray(),
            "بايت مبدّل" to good.copyOf().also { it[20_000] = (it[20_000] + 1).toByte() },
        )
        damaged.forEach { (name, bytes) ->
            MushafFonts.file(ctx, 187).writeBytes(bytes)
            MushafFonts.scan(ctx)
            assertTrue(name, 187 in MushafFonts.have.value)
            assertFalse(name, MushafFonts.verified(ctx, 187))
            assertNull(name, MushafFonts.typeface(ctx, 187))
            assertFalse(name, MushafFonts.file(ctx, 187).exists())
            assertFalse(name, 187 in MushafFonts.have.value)

            MushafFonts.file(ctx, 187).writeBytes(bytes)
            assertEquals(name, 1, runBlocking { MushafFonts.repair(ctx) })
            assertEquals(name, 0, runBlocking { MushafFonts.repair(ctx) })
        }
        MushafFonts.file(ctx, 187).writeBytes(good)
        assertTrue(MushafFonts.verified(ctx, 187))
        // تلف بعد أن فُحص وهو سليم
        MushafFonts.file(ctx, 187).writeBytes(good.copyOf(good.size - 1))
        assertFalse(MushafFonts.verified(ctx, 187))
    }
}
