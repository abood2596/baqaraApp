package app.wird

import app.wird.data.OutsideBackup
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class OutsideBackupTest {
    /** سبعة أسماء تدور: لا يكبر المجلد، ولا تُكتب نسخة فوق نسخة الأمس. */
    @Test
    fun sevenFilesRotate() {
        val start = LocalDate.of(2027, 1, 1)
        val names = (0L until 14).map { OutsideBackup.fileName(start.plusDays(it)) }
        assertEquals(7, names.toSet().size)
        assertEquals(names[0], names[7])
    }
}
