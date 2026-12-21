package app.wird.data

import app.wird.domain.Fmt
import app.wird.domain.Habit
import app.wird.domain.IsgData
import app.wird.domain.Mushaf
import app.wird.domain.Prayer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/*
 * صيغة النسخة الاحتياطية متوافقة مع نسخة الويب (v: 1)، فيمكن نقل البيانات بينهما.
 * الحقل app خاص بتطبيق أندرويد (المواقيت التلقائية والتنبيهات) وتتجاهله نسخة الويب.
 */

@Serializable
data class BackupLog(
    val w: Int = 0,
    val b: Boolean = false,
    val from: Int = 0,
    val to: Int = -1,
    val at: String = "",
)

@Serializable
data class BackupDay(
    val b: Int = 0,
    val h: Map<String, Boolean> = emptyMap(),
    val log: List<BackupLog> = emptyList(),
)

@Serializable
data class BackupReminder(val on: Boolean = false, val at: String = "")

@Serializable
data class BackupApp(
    val autoTimes: Boolean = true,
    val reminders: Map<String, BackupReminder> = emptyMap(),
    /** الذكر والعهد: اليوم ثم البند ثم العدد. غيابه في نسخة قديمة يعني إبقاء الذكر الحالي. */
    val dhikr: Map<String, Map<String, Int>>? = null,
    /** نظام الاستغفار: الإعدادات والملاحظات واختبارات السرعة. غيابه يعني إبقاء الحالي. */
    val istighfar: IsgData? = null,
)

@Serializable
data class BackupFile(
    val v: Int,
    val last: Int = 0,
    val start: String? = null,
    val times: Map<String, String> = emptyMap(),
    val days: Map<String, BackupDay> = emptyMap(),
    val app: BackupApp? = null,
)

class Restored(
    val settings: SettingsEntity,
    val days: List<DayEntity>,
    val sessions: List<SessionEntity>,
    /** null: النسخة لا تحمل الذكر، فيبقى الذكر الحالي كما هو. */
    val dhikr: List<DhikrEntity>? = null,
    /** null: النسخة لا تحمل نظام الاستغفار، فيبقى الحالي. */
    val isg: IsgData? = null,
)

class BackupException(message: String) : Exception(message)

object Backup {
    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    fun export(
        s: SettingsEntity,
        days: List<DayEntity>,
        sessions: List<SessionEntity>,
        dhikr: List<DhikrEntity> = emptyList(),
        isg: IsgData? = null,
    ): String {
        val byDay = sessions.groupBy { it.day }
        val keys = (days.map { it.key } + byDay.keys).toSortedSet()
        val dayMap = days.associateBy { it.key }
        val out = keys.associateWith { k ->
            val d = dayMap[k]
            BackupDay(
                b = d?.baqara ?: 0,
                h = Habit.entries.filter { d?.has(it) == true }.associate { it.key to true },
                log = byDay[k].orEmpty().map { BackupLog(it.slot, it.baqara, it.fromPage, it.toPage, it.at) },
            )
        }
        val file = BackupFile(
            v = 1,
            last = s.last,
            start = s.startDay,
            times = Prayer.entries.associate { p ->
                p.key to Fmt.time(
                    when (p) {
                        Prayer.FAJR -> s.fajr
                        Prayer.DHUHR -> s.dhuhr
                        Prayer.ASR -> s.asr
                        Prayer.MAGHRIB -> s.maghrib
                        Prayer.ISHA -> s.isha
                    },
                )
            },
            days = out,
            app = BackupApp(
                autoTimes = s.autoTimes,
                reminders = mapOf(
                    "duha" to BackupReminder(s.duhaOn, Fmt.time(s.duhaAt)),
                    "mulk" to BackupReminder(s.mulkOn, Fmt.time(s.mulkAt)),
                    "kahf" to BackupReminder(s.kahfOn, Fmt.time(s.kahfAt)),
                ),
                dhikr = dhikr.filter { it.count > 0 }.groupBy { it.day }
                    .toSortedMap()
                    .mapValues { (_, l) -> l.associate { it.item to it.count } },
                istighfar = isg,
            ),
        )
        return json.encodeToString(BackupFile.serializer(), file)
    }

    fun parse(text: String, current: SettingsEntity): Restored {
        val f = runCatching { json.decodeFromString(BackupFile.serializer(), text) }
            .getOrElse { throw BackupException("الملف ليس نسخة احتياطية صالحة") }
        if (f.v != 1) throw BackupException("إصدار النسخة غير مدعوم")
        if (f.last !in 0..Mushaf.TOTAL) throw BackupException("آخر صفحة في النسخة غير صحيحة")

        var s = current.copy(
            lastPage = f.last,
            startDay = f.start?.takeIf { Fmt.parseKey(it) != null } ?: current.startDay,
        )
        Prayer.entries.forEach { p -> f.times[p.key]?.let(Fmt::parseTime)?.let { s = s.withTime(p, it) } }
        f.app?.let { a ->
            s = s.copy(autoTimes = a.autoTimes)
            a.reminders["duha"]?.let { r -> s = s.copy(duhaOn = r.on, duhaAt = Fmt.parseTime(r.at) ?: s.duhaAt) }
            a.reminders["mulk"]?.let { r -> s = s.copy(mulkOn = r.on, mulkAt = Fmt.parseTime(r.at) ?: s.mulkAt) }
            a.reminders["kahf"]?.let { r -> s = s.copy(kahfOn = r.on, kahfAt = Fmt.parseTime(r.at) ?: s.kahfAt) }
        }

        val days = mutableListOf<DayEntity>()
        val sessions = mutableListOf<SessionEntity>()
        f.days.toSortedMap().forEach { (k, d) ->
            if (Fmt.parseKey(k) == null) return@forEach
            var e = DayEntity(key = k, baqara = d.b.coerceAtLeast(0))
            Habit.entries.forEach { h -> if (d.h[h.key] == true) e = e.with(h, true) }
            days += e
            d.log.forEach { l ->
                sessions += SessionEntity(
                    day = k,
                    slot = l.w.coerceIn(0, 4),
                    baqara = l.b,
                    fromPage = l.from.coerceIn(0, Mushaf.TOTAL + 1),
                    toPage = l.to.coerceIn(-1, Mushaf.TOTAL),
                    at = l.at.take(5),
                )
            }
        }
        val dhikr = f.app?.dhikr?.flatMap { (k, items) ->
            if (Fmt.parseKey(k) == null) {
                emptyList()
            } else {
                items.filter { (item, n) -> item.isNotBlank() && n > 0 }
                    .map { (item, n) -> DhikrEntity(k, item.take(40), n.coerceAtMost(100_000)) }
            }
        }
        return Restored(s, days, sessions, dhikr, f.app?.istighfar?.let(IsgStore::clean))
    }
}
