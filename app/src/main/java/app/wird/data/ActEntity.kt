package app.wird.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * جلسة عبادة واحدة لها وقت: دفعة من البقرة، أو صفحات من المصحف، أو استغفار.
 * هذا «دفتر الجلسات». المجاميع تبقى في جداولها (day وsession وdhikr)، وهذا الجدول يشرحها ولا يستبدلها.
 *
 * [startAt] يميّز الجلسة: حفظها مرة ثانية يحدّث الصف نفسه، فتُكتب أولًا بأول ولا يضيع وقتها إن أُغلق التطبيق.
 */
@Entity(tableName = "act", indices = [Index("day"), Index(value = ["kind", "startAt"], unique = true)])
data class ActEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val day: String,
    /** انظر ActKind. */
    val kind: String,
    /** بداية الجلسة ونهايتها بساعة الجهاز (مللي ثانية). */
    val startAt: Long,
    val endAt: Long,
    /** الوقت الفعلي بالثواني، بلا التوقفات. صفر: الوقت غير معروف. */
    val activeSec: Int,
    /** وقت التوقف وعدد مراته. */
    val pausedSec: Int = 0,
    val pauses: Int = 0,
    /** صفحات أو استغفار. */
    val amount: Int,
    val fromPage: Int = 0,
    val toPage: Int = 0,
    /** كيف قيست: انظر Trust. */
    val trust: String,
    /** جلسة الاستغفار من السبع، أو -1. */
    val slot: Int = -1,
    /** القراءة التي تتبعها الدفعة: دفعات البقرة الواحدة تحمل الرقم نفسه. صفر: لا تتبع شيئًا. */
    val runId: Long = 0,
    /** الدفعة التي أُتمّت بها القراءة. */
    val closed: Boolean = false,
    /** وقت التسجيل في جدول الجلسات (HH:mm) إن سُجّلت فيه، وبه يُعرف صفّها هناك. */
    val at: String = "",
    /** تفاصيل الوقت: «صفحة:ثوانٍ» مفصولة بفواصل في القراءة، أو ثواني كل مئة في الاستغفار. */
    val marks: String = "",
    /** وقفات طويلة لم تُحسب: «صفحة:ثوانٍ». تفرغ حين يقول صاحبها إنها تدبّر أو استراحة. */
    val stops: String = "",
)
