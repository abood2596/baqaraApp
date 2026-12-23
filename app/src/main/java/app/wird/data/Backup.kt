package app.wird.data

import app.wird.domain.Fmt
import app.wird.domain.Habit
import app.wird.domain.IsgData
import app.wird.domain.Istighfar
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

/** جلسة من دفتر الجلسات. الأسماء قصيرة لأنها تتكرر كثيرًا. */
@Serializable
data class BackupAct(
    val d: String,
    val k: String,
    val s: Long,
    val e: Long,
    val sec: Int = 0,
    val ps: Int = 0,
    val pn: Int = 0,
    val n: Int = 0,
    val from: Int = 0,
    val to: Int = 0,
    val t: String = "",
    val slot: Int = -1,
    val run: Long = 0,
    val end: Boolean = false,
    val at: String = "",
    val m: String = "",
    val st: String = "",
)

@Serializable
data class BackupApp(
    val autoTimes: Boolean = true,
    val reminders: Map<String, BackupReminder> = emptyMap(),
    /** الذكر والعهد: اليوم ثم البند ثم العدد. غيابه في نسخة قديمة يعني إبقاء الذكر الحالي. */
    val dhikr: Map<String, Map<String, Int>>? = null,
    /** نظام الاستغفار: الإعدادات والملاحظات واختبارات السرعة. غيابه يعني إبقاء الحالي. */
    val istighfar: IsgData? = null,
    /** دفتر الجلسات. غيابه في نسخة قديمة يعني إبقاء الدفتر الحالي. */
    val acts: List<BackupAct>? = null,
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
    /** null: النسخة لا تحمل دفتر الجلسات، فيبقى الحالي. */
    val acts: List<ActEntity>? = null,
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
        acts: List<ActEntity> = emptyList(),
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
                acts = acts.map {
                    BackupAct(
                        it.day, it.kind, it.startAt, it.endAt, it.activeSec, it.pausedSec, it.pauses, it.amount,
                        it.fromPage, it.toPage, it.trust, it.slot, it.runId, it.closed, it.at, it.marks, it.stops,
                    )
                },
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
        val acts = f.app?.acts?.filter { Fmt.parseKey(it.d) != null && it.s > 0 && it.e >= it.s }
            ?.distinctBy { it.k to it.s }
            ?.map {
                ActEntity(
                    day = it.d, kind = it.k.take(20), startAt = it.s, endAt = it.e,
                    activeSec = it.sec.coerceIn(0, 86_400), pausedSec = it.ps.coerceAtLeast(0), pauses = it.pn.coerceAtLeast(0),
                    amount = it.n.coerceIn(0, 100_000), fromPage = it.from.coerceIn(0, Mushaf.TOTAL), toPage = it.to.coerceIn(0, Mushaf.TOTAL),
                    trust = it.t.take(20), slot = if (it.slot in Istighfar.SLOTS.indices) it.slot else -1, runId = it.run, closed = it.end, at = it.at.take(5),
                    marks = it.m.take(8_000), stops = it.st.take(8_000),
                )
            }
        return Restored(s, days, sessions, dhikr, f.app?.istighfar?.let(IsgStore::clean), acts)
    }
}
