package app.wird

import app.wird.data.ActEntity
import app.wird.domain.ActKind
import app.wird.domain.Marks
import app.wird.domain.MushafClose
import app.wird.domain.Trust
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ماذا نسأل بعد القراءة من المصحف: البقرة من أي باب، والختمة من مكانها فقط. */
class MushafCloseTest {
    private val day = "2026-12-24"

    private fun act(pages: IntRange, kind: ActKind = ActKind.READ, on: String = day) = ActEntity(
        day = on, kind = kind.key, startAt = pages.first.toLong(), endAt = pages.first + 1L, activeSec = 60,
        amount = pages.count(), fromPage = pages.first, toPage = pages.last, trust = Trust.MEASURED.key,
        marks = Marks.pages(pages.associateWith { 60 }),
    )

    @Test
    fun khatmaDoesNotJumpToFarPages() {
        // ختمتك عند 50، وقرأت الملك قبل النوم: لا تُسجَّل مئات الصفحات
        assertNull(MushafClose.khatmaTo(listOf(562, 563, 564), 50))
        assertEquals(53, MushafClose.khatmaTo(listOf(50, 51, 52, 53, 562), 50))
    }

    @Test
    fun khatmaForgivesOneQuickPage() {
        assertEquals(55, MushafClose.khatmaTo(listOf(51, 52, 54, 55), 50))
        assertNull(MushafClose.khatmaTo(listOf(52, 53), 50))
        assertEquals(604, MushafClose.khatmaTo(listOf(603, 604), 603))
    }

    @Test
    fun baqaraReadFromTheMushafButtonIsRecognisedOnItsLastPage() {
        assertTrue(MushafClose.finishedElsewhere(emptyList(), day, (2..49).toList(), 0))
        // على دفعتين من بابين في اليوم نفسه
        assertTrue(MushafClose.finishedElsewhere(listOf(act(2..30, ActKind.BAQARA)), day, (31..49).toList(), 0))
    }

    @Test
    fun aFewPagesAreNotAWholeBaqara() {
        // آخر آيتين قبل النوم ليست البقرة كلها
        assertFalse(MushafClose.finishedElsewhere(emptyList(), day, listOf(49), 0))
        // ولا صفحات أمس
        assertFalse(MushafClose.finishedElsewhere(listOf(act(2..30, on = "2026-12-23")), day, (31..49).toList(), 0))
        // ولا قبل بلوغ آخرها، ولا بعد أن حُسبت اليوم
        assertFalse(MushafClose.finishedElsewhere(emptyList(), day, (2..48).toList(), 0))
        assertFalse(MushafClose.finishedElsewhere(emptyList(), day, (2..49).toList(), 1))
    }
}
