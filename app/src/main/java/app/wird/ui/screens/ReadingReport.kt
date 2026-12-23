package app.wird.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.wird.data.ActEntity
import app.wird.domain.Fmt
import app.wird.domain.Istighfar
import app.wird.domain.Mushaf
import app.wird.domain.Pace
import app.wird.domain.Reading
import app.wird.domain.Readings
import app.wird.domain.Usual
import app.wird.ui.WirdState
import app.wird.ui.components.CallToAction
import app.wird.ui.components.Gutter
import app.wird.ui.components.Hairline
import app.wird.ui.components.LineButton
import app.wird.ui.components.Note
import app.wird.ui.components.SectionHeader
import app.wird.ui.components.fixedScale
import app.wird.ui.components.press
import app.wird.ui.theme.Alexandria
import app.wird.ui.theme.Wird
import app.wird.ui.theme.WirdType
import kotlin.math.roundToInt

/** القراءة كما تكتمل بالدفعة الأخيرة، قبل أن تُحفظ. */
internal fun finished(acts: List<ActEntity>, runId: Long, part: ActEntity?): Reading {
    val saved = acts.filter { it.runId == runId && it.startAt != part?.startAt }
    return Reading(runId, (saved + listOfNotNull(part)).sortedBy { it.startAt })
}

/** ختام البقرة: كم أخذت، وأين هي من عادتك، ونَفَسها صفحة صفحة، وسؤال واحد عن الوقفة الطويلة. */
@Composable
internal fun BaqaraDone(reading: Reading?, before: List<Reading>, onSave: (Boolean) -> Unit, onNo: () -> Unit) {
    val c = Wird.colors
    // null: لم يجب، فتبقى الوقفة خارج الوقت
    var kept by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var saving by remember { mutableStateOf(false) }
    BackHandler(onBack = onNo)
    Column(
        Modifier
            .fillMaxSize()
            .background(c.paper)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        PageBar("بقرة اليوم", onNo) {
            Text(Fmt.pages(Mushaf.BAQARA), style = WirdType.small, color = c.muted)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Spacer(Modifier.height(18.dp))
            if (reading == null || reading.seconds < 60) {
                Text("أتممتَ سورة البقرة؟", style = WirdType.section.copy(fontSize = 26.sp, lineHeight = 36.sp), color = c.ink, modifier = Modifier.padding(horizontal = Gutter))
                Note("تُسجَّل بقرة اليوم، والمرة القادمة تبدأ من أولها.")
            } else {
                ReadingBody(reading, before, kept) { kept = it }
            }
            Spacer(Modifier.height(20.dp))
        }
        Hairline()
        Column(Modifier.navigationBarsPadding().padding(vertical = 12.dp)) {
            CallToAction("نعم، أتممتها. احفظ القراءة", "تُضاف إلى عدّاد البقرة") {
                if (!saving) {
                    saving = true
                    onSave(kept == true)
                }
            }
            Spacer(Modifier.height(8.dp))
            LineButton("ليس بعد", Modifier.padding(horizontal = Gutter).fillMaxWidth(), minHeight = 48.dp, onClick = onNo)
        }
    }
}

/** قراءة محفوظة للبقرة، حين تلمسها في صفحة يومها. */
@Composable
internal fun ReadingPage(r: Reading, before: List<Reading>, onClose: () -> Unit) {
    val c = Wird.colors
    BackHandler(onBack = onClose)
    Column(Modifier.fillMaxSize().background(c.paper).windowInsetsPadding(WindowInsets.statusBars)) {
        PageBar(if (r.closed) "قراءة البقرة" else "بقرة لم تتمّ بعد", onClose) {
            Text(Fmt.parseKey(r.day)?.let(Fmt::date) ?: "", style = WirdType.small, color = c.muted)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding()) {
            Spacer(Modifier.height(18.dp))
            ReadingBody(r, before, kept = null, past = true) {}
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun ReadingBody(r: Reading, before: List<Reading>, kept: Boolean?, past: Boolean = false, onKeep: (Boolean) -> Unit) {
    val c = Wird.colors
    val stop = r.stops.values.sum()
    val seconds = r.seconds + if (kept == true) stop else 0
    val minutes = (seconds / 60.0).roundToInt()
    val whole = r.covered >= Readings.FULL_PAGES
    Row(
        Modifier.padding(horizontal = Gutter).semantics(mergeDescendants = true) { contentDescription = "$minutes دقيقة" },
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("$minutes", style = WirdType.shout.fixedScale(), color = c.ink, maxLines = 1, softWrap = false)
        Text(minuteWord(minutes), style = WirdType.section, color = c.ink, modifier = Modifier.padding(bottom = 14.dp))
    }
    Spacer(Modifier.height(10.dp))
    Text(
        if (whole) (if (past) before.lastOrNull()?.let { "والقراءة التي قبلها ${Istighfar.durationMinutes(it.minutes)}." } ?: "أول قراءة قيس وقتها." else Readings.compare(r, before)) else "قِيست ${Fmt.pages(r.covered)} من ${Mushaf.BAQARA}، فلا نقارنها بقراءة كاملة.",
        style = WirdType.title,
        color = c.ink,
        modifier = Modifier.padding(horizontal = Gutter),
    )
    if (r.acts.size > 1) {
        Text(
            "على ${if (r.acts.size == 2) "دفعتين" else "${r.acts.size} دفعات"}: " + r.acts.joinToString(" و") { "${(it.activeSec / 60.0).roundToInt()}" } + " دقيقة",
            style = WirdType.label, color = c.muted, modifier = Modifier.padding(horizontal = Gutter, vertical = 4.dp),
        )
    }
    if (whole && before.isNotEmpty()) {
        Spacer(Modifier.height(18.dp))
        val last = before.takeLast(6)
        TimeBars(
            values = last.map { it.minutes } + minutes,
            labels = last.map { dayLabel(it.day) } + if (past) dayLabel(r.day) else "الآن",
            usual = Readings.usual(before.map { it.seconds }),
        )
    }
    if (r.pages.size >= 10) {
        SectionHeader("نَفَس القراءة", "كل خيط صفحة، وطوله وقتها")
        Spacer(Modifier.height(12.dp))
        PageThreads(r.pages, r.stops.keys)
    }
    if (stop >= 60) {
        SectionHeader("وقفة طويلة")
        val m = (stop / 60.0).roundToInt()
        val first = r.stops.keys.first()
        Text(
            "بقيتَ ${Istighfar.durationMinutes(m)} " + (if (r.stops.size == 1) "عند الصفحة ${first - Mushaf.BAQARA_FIRST + 1} من السورة" else "في ${Fmt.pages(r.stops.size)}") + " بلا تقليب. " + if (past) "بقيت خارج الوقت." else "ماذا كانت؟",
            style = WirdType.body, color = c.ink, modifier = Modifier.padding(horizontal = Gutter, vertical = 10.dp),
        )
        if (!past) Row(Modifier.padding(horizontal = Gutter), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Choice("تدبّر، احسبها", kept == true, Modifier.weight(1f)) { onKeep(true) }
            Choice("استراحة", kept == false, Modifier.weight(1f)) { onKeep(false) }
        }
        if (!past) Note("إن لم تختر، تبقى خارج الوقت.")
    }
}

@Composable
private fun Choice(text: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = Wird.colors
    Box(
        modifier
            .heightIn(min = 50.dp)
            .background(if (on) c.ink else Color.Transparent)
            .border(1.5.dp, c.ink)
            .press(role = Role.RadioButton, haptic = true, label = text, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = WirdType.label.copy(fontWeight = FontWeight.SemiBold), color = if (on) c.paper else c.ink)
    }
}

internal fun minuteWord(n: Int): String = if (n in 3..10) "دقائق" else "دقيقة"

private fun dayLabel(key: String): String = Fmt.parseKey(key)?.let { Fmt.shortDay(it) } ?: ""

/** أعمدة الأوقات بالدقائق، الأقدم يمينًا، وخلفها شريط ذهبي هو عادتك. */
@Composable
internal fun TimeBars(values: List<Int>, labels: List<String>, usual: Usual?) {
    val c = Wird.colors
    val top = maxOf(values.max().toFloat(), ((usual?.high ?: 0.0) / 60).toFloat()) * 1.04f
    Column(
        Modifier.padding(horizontal = Gutter).semantics(mergeDescendants = true) {
            contentDescription = "أوقات القراءات بالدقائق، من الأقدم: ${values.joinToString("، ")}"
        },
    ) {
        Box(Modifier.fillMaxWidth().height(128.dp).clearAndSetSemantics {}) {
            if (usual != null) {
                Canvas(Modifier.fillMaxSize()) {
                    val hi = size.height * (1 - (usual.high / 60 / top).toFloat())
                    val lo = size.height * (1 - (usual.low / 60 / top).toFloat())
                    drawRect(c.gold.copy(alpha = 0.32f), Offset(0f, hi), Size(size.width, (lo - hi).coerceAtLeast(3.dp.toPx())))
                }
            }
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                values.forEachIndexed { i, v ->
                    val now = i == values.lastIndex
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight((v / top).coerceIn(0.16f, 1f))
                            .background(if (now) c.accent else c.ink, RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        Text(
                            "$v",
                            style = WirdType.label.copy(fontFamily = Alexandria, fontWeight = FontWeight.ExtraBold).fixedScale(),
                            color = if (now) c.onAccent else c.paper,
                            maxLines = 1, softWrap = false,
                            modifier = Modifier.padding(top = 5.dp),
                        )
                    }
                }
            }
        }
        Hairline(thick = true)
        Row(Modifier.fillMaxWidth().padding(top = 5.dp).clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            labels.forEachIndexed { i, l ->
                Text(
                    l, style = WirdType.small.copy(fontSize = 11.sp).fixedScale(), color = if (i == labels.lastIndex) c.ink else c.muted,
                    textAlign = TextAlign.Center, maxLines = 1, softWrap = false, modifier = Modifier.weight(1f),
                )
            }
        }
        if (usual != null) {
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(18.dp).height(8.dp).background(c.gold.copy(alpha = 0.32f)))
                Spacer(Modifier.width(8.dp))
                Text(
                    (usual.low / 60).roundToInt().let { a ->
                        val b = (usual.high / 60).roundToInt()
                        if (a == b) "عادتك نحو ${Istighfar.durationMinutes(a)}" else "عادتك من $a إلى $b ${minuteWord(b)}"
                    },
                    style = WirdType.small, color = c.muted,
                )
            }
        }
    }
}

/** خيط لكل صفحة من البقرة، من اليمين، طوله وقتها. البرتقالي وقفة طويلة. */
@Composable
private fun PageThreads(pages: Map<Int, Int>, stops: Set<Int>) {
    val c = Wird.colors
    val mid = Pace.median(pages.values.map { it.toDouble() }).coerceAtLeast(1.0)
    val top = minOf(pages.values.max().toDouble(), mid * 2.2)
    Canvas(
        Modifier
            .padding(horizontal = Gutter)
            .fillMaxWidth()
            .height(72.dp)
            .semantics { contentDescription = "وقت كل صفحة. الوسط ${mid.roundToInt()} ثانية" },
    ) {
        val step = size.width / Mushaf.BAQARA
        val w = step * 0.56f
        for (i in 0 until Mushaf.BAQARA) {
            val p = Mushaf.BAQARA_FIRST + i
            val s = pages[p]
            val h = if (s == null) 3.dp.toPx() else (size.height * (s / top).coerceIn(0.06, 1.0)).toFloat()
            val x = size.width - (i + 1) * step + (step - w) / 2
            drawRoundRect(
                if (s == null) c.line else if (p in stops) c.accent else c.gold,
                Offset(x, size.height - h), Size(w, h), CornerRadius(w / 2),
            )
        }
    }
    Row(Modifier.padding(horizontal = Gutter).fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("أول السورة", style = WirdType.small, color = c.muted)
        Text("الصفحة عادةً ${mid.roundToInt()} ثانية", style = WirdType.small, color = c.ink)
        Text("آخرها", style = WirdType.small, color = c.muted)
    }
}

/** «وقت البقرة» في الأثر: آخر القراءات المقيسة وعادتك. */
@Composable
internal fun BaqaraTimes(state: WirdState) {
    val full = state.readings.filter { it.full }
    val usual = Readings.usual(full.map { it.seconds })
    SectionHeader("وقت البقرة", if (full.isEmpty()) null else "بالدقائق")
    if (full.isEmpty()) {
        val open = state.readings.lastOrNull()?.takeIf { !it.closed && it.minutes > 0 }
        Note(
            if (open != null) {
                "قراءتك الحالية وصلت ${Istighfar.durationMinutes(open.minutes)} حتى الآن. يظهر وقتها كاملًا حين تُتمها."
            } else {
                "اقرأ البقرة من المصحف هنا، أو شغّل ساعة مصحفك الورقي، فيظهر كم تأخذ من وقتك. القراءات السابقة لم يُحفظ وقتها."
            },
        )
        return
    }
    val last = full.takeLast(7)
    Spacer(Modifier.height(14.dp))
    TimeBars(last.map { it.minutes }, last.map { dayLabel(it.day) }, usual)
    if (usual == null) Note("بعد ${Readings.USUAL_MIN} قراءات كاملة تظهر عادتك هنا.")
}
