package app.wird

import app.wird.data.SettingsEntity
import app.wird.data.timesFor
import app.wird.notify.BaqaraNudge
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime

class BaqaraNudgeTest {
    private val s = SettingsEntity()

    @Test fun beforeAsrIsToday() {
        val now = LocalDateTime.of(2026, 12, 22, 9, 0)
        val asr = s.timesFor(now.toLocalDate()).asr
        assertEquals(now.toLocalDate().atStartOfDay().plusMinutes(asr + 30L), BaqaraNudge.next(s, now))
    }

    @Test fun afterIsTomorrow() {
        val now = LocalDateTime.of(2026, 12, 22, 22, 0)
        assertEquals(now.toLocalDate().plusDays(1), BaqaraNudge.next(s, now).toLocalDate())
    }
}
