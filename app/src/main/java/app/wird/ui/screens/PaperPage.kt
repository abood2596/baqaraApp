package app.wird.ui.screens

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.wird.data.ActEntity
import app.wird.data.PaperClock
import app.wird.data.PaperStore
import app.wird.domain.ActKind
import app.wird.domain.Fmt
import app.wird.domain.Istighfar
import app.wird.domain.Mushaf
import app.wird.domain.Readings
import app.wird.domain.Trust
import app.wird.ui.WirdActions
import app.wird.ui.WirdState
import app.wird.ui.components.ConfirmDialog
import app.wird.ui.components.Gutter
import app.wird.ui.components.Shamsa
import app.wird.ui.components.fixedScale
import app.wird.ui.theme.WirdType
import kotlinx.coroutines.delay

/** لقطات المراجعة تثبّت الساعة. */
internal var paperStart: PaperClock? = null

/**
 * ساعة المصحف الورقي: تشغّلها وتقرأ من مصحفك، ثم تقول أين وصلت. تعمل ولو أُغلق التطبيق.
 * الوقت مقيس، والصفحات بقول صاحبها.
 */
@Composable
internal fun PaperPage(state: WirdState, vm: WirdActions, onClose: () -> Unit) {
    val ctx = LocalContext.current
    var clock by remember { mutableStateOf(paperStart ?: PaperStore.load(ctx)) }
    var now by remember { mutableLongStateOf(clock?.let { PaperStore.now(it) } ?: 0L) }
    var ending by rememberSaveable { mutableStateOf(false) }
    var asking by remember { mutableStateOf(false) }
    var fixing by remember { mutableStateOf(false) }
    var dropping by remember { mutableStateOf(false) }
    var report by rememberSaveable { mutableStateOf(false) }
    val from = MushafPrefs.baqara(ctx)
    val inSurah = from - Mushaf.BAQARA_FIRST + 1

    fun set(v: PaperClock?) {
        PaperStore.save(ctx, v)
        clock = v
        now = v?.let { PaperStore.now(it) } ?: 0L
    }
    LaunchedEffect(clock) {
        while (clock?.running == true) {
            now = clock?.let { PaperStore.now(it) } ?: 0L
            delay(1_000)
        }
    }
    BackHandler { if (ending) ending = false else onClose() }

    /** الدفعة من صفحتك الحالية حتى [to] من المصحف. */
    fun act(k: PaperClock, to: Int): ActEntity {
        val ms = PaperStore.now(k)
        val end = System.currentTimeMillis()
        return ActEntity(
            day = Fmt.key(state.today), kind = ActKind.BAQARA.key, startAt = k.startAt, endAt = maxOf(end, k.startAt),
            activeSec = (ms / 1000).toInt(), pausedSec = ((end - k.startAt - ms) / 1000).coerceIn(0, 86_400).toInt(), pauses = k.pauses,
            amount = to - from + 1, fromPage = from, toPage = to, trust = Trust.CLOCKED.key,
            runId = Readings.open(state.acts, from)?.id ?: k.startAt,
        )
    }

    val k = clock
    if (report && k != null) {
        val a = act(k, Mushaf.BAQARA_LAST)
        BaqaraDone(
            reading = remember { finished(state.acts, a.runId, a) },
            before = state.readings.filter { it.full && it.id != a.runId },
            onSave = { keep ->
                vm.saveAct(a)
                vm.finishBaqara(state.window, a.runId, keep)
                MushafPrefs.saveBaqara(ctx, Mushaf.BAQARA_FIRST)
                set(null)
                onClose()
            },
            onNo = { report = false },
        )
        return
    }

    DarkPage("مصحفك الورقي", if (k == null) "" else "بدأت ${startClock(k)}", onClose) {
        Column(
            Modifier.weight(1f).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text("سورة البقرة", style = WirdType.quran.copy(fontSize = 28.sp, lineHeight = 46.sp), color = Color(0xFFE8C77A))
            Spacer(Modifier.height(16.dp))
            Shamsa(size = 290.dp, plate = true, plateRadius = 54f, muted = false) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        clockText(now),
                        style = WirdType.stat.copy(fontSize = if (now >= 3_600_000) 32.sp else 42.sp, lineHeight = 48.sp).fixedScale(),
                        color = INK_FIELD, maxLines = 1,
                    )
                    Text(if (k == null) "جاهزة" else if (k.running) "تعمل" else "متوقفة", style = WirdType.small.fixedScale(), color = Color(0xFF5E5B4C))
                }
            }
            Spacer(Modifier.height(18.dp))
            Text(
                when {
                    k == null && inSurah > 1 -> "تكمل قراءتك من الصفحة $inSurah من ${Mushaf.BAQARA}. ابدأ، وضع الهاتف جانبًا، واقرأ من مصحفك."
                    k == null -> "ابدأ، وضع الهاتف جانبًا، واقرأ من مصحفك. الساعة تعمل ولو أغلقتَ التطبيق."
                    ending -> "أين وصلت في السورة؟"
                    k.running -> "اقرأ على مهلك. لا حاجة لإبقاء الشاشة مضاءة."
                    else -> "متوقفة. تكمل من الوقت نفسه."
                },
                style = WirdType.label, color = Color(0xFFCFC6AE), textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 32.dp),
            )
        }
        Column(Modifier.padding(horizontal = Gutter, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            when {
                k == null -> VellumButton("ابدأ القراءة") {
                    set(PaperClock.start(System.currentTimeMillis(), SystemClock.elapsedRealtime()))
                }
                ending -> {
                    VellumButton("أتممتُ السورة") { report = true }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        DarkButton("وصلتُ إلى صفحة", Modifier.weight(1f)) { asking = true }
                        DarkButton("ارجع", Modifier.weight(1f)) { ending = false }
                    }
                }
                else -> {
                    VellumButton("أنهيتُ القراءة") {
                        val w = System.currentTimeMillis()
                        set(k.pause(w, SystemClock.elapsedRealtime()).copy(pauses = k.pauses))
                        // وقت طويل جدًا غالبًا ساعة نُسيت
                        if (now > PaperClock.LONG_MS) fixing = true
                        ending = true
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        DarkButton(if (k.running) "إيقاف مؤقت" else "متابعة", Modifier.weight(1f)) {
                            val w = System.currentTimeMillis()
                            val b = SystemClock.elapsedRealtime()
                            set(if (k.running) k.pause(w, b) else k.resume(w, b))
                        }
                        DarkButton("ألغِها", Modifier.weight(1f)) { dropping = true }
                    }
                }
            }
        }
    }
    if (asking && k != null) {
        NumberDialog(
            title = "آخر صفحة قرأتها",
            initial = (inSurah + 9).coerceAtMost(Mushaf.BAQARA - 1),
            max = Mushaf.BAQARA,
            note = "ترتيبها داخل السورة، من $inSurah إلى ${Mushaf.BAQARA}. في مصحف المدينة: رقم الصفحة ناقص واحد.",
            onDismiss = { asking = false },
        ) { n ->
            asking = false
            when {
                n >= Mushaf.BAQARA -> report = true
                n < inSurah -> vm.toast("بدأتَ من الصفحة $inSurah، فاكتب ما بعدها")
                else -> {
                    val to = Mushaf.BAQARA_FIRST + n - 1
                    vm.saveAct(act(k, to))
                    MushafPrefs.saveBaqara(ctx, to + 1)
                    vm.toast("${Fmt.pages(to - from + 1)} في ${Istighfar.duration((now / 1000).toInt())}. تكمل من الصفحة ${n + 1}")
                    set(null)
                    onClose()
                }
            }
        }
    }
    if (fixing && k != null) {
        NumberDialog(
            title = "كم دقيقة قرأت؟",
            initial = (now / 60_000).toInt(),
            max = 24 * 60,
            note = "مرّت مدة طويلة. إن نسيتَ الساعة تعمل، فاكتب الوقت الأقرب.",
            onDismiss = { fixing = false },
        ) { m ->
            set(k.copy(doneMs = m * 60_000L))
            fixing = false
        }
    }
    if (dropping) {
        ConfirmDialog("إلغاء الساعة", "لن يُحفظ وقت هذه القراءة.", "ألغِها", onDismiss = { dropping = false }) {
            dropping = false
            set(null)
            onClose()
        }
    }
}

private fun clockText(ms: Long): String {
    val s = ms / 1000
    val h = s / 3600
    val mm = Fmt.pad(((s / 60) % 60).toInt())
    val ss = Fmt.pad((s % 60).toInt())
    return if (h > 0) "$h:$mm:$ss" else "$mm:$ss"
}

private fun startClock(k: PaperClock): String {
    val t = java.time.Instant.ofEpochMilli(k.startAt).atZone(java.time.ZoneId.systemDefault())
    return Fmt.clock(t.hour * 60 + t.minute)
}
