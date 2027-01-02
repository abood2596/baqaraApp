package app.wird.ui.screens

import android.content.Context
import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.wird.data.MushafFonts
import app.wird.domain.Mushaf
import app.wird.domain.MushafClose
import app.wird.domain.MushafText
import app.wird.domain.ReadWindow
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalConfiguration
import app.wird.ui.components.HideStatusBar
import app.wird.ui.WirdActions
import app.wird.ui.WirdState
import app.wird.ui.components.Gutter
import app.wird.ui.components.Hairline
import app.wird.ui.components.LineButton
import app.wird.ui.components.Note
import app.wird.ui.components.ShamsaMark
import app.wird.ui.components.press
import android.os.SystemClock
import androidx.lifecycle.compose.LifecycleStartEffect
import app.wird.data.ActEntity
import app.wird.domain.ActKind
import app.wird.domain.Fmt
import app.wird.domain.Istighfar
import app.wird.domain.Marks
import app.wird.domain.ReadMeter
import app.wird.domain.Readings
import app.wird.domain.Trust
import app.wird.ui.theme.Alexandria
import app.wird.ui.theme.Amiri
import app.wird.ui.theme.Wird
import app.wird.ui.theme.WirdType
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** آخر صفحة فتحتها في المصحف، على هذا الجهاز. */
object MushafPrefs {
    private const val FILE = "wird_ui"
    fun last(c: Context): Int = c.getSharedPreferences(FILE, Context.MODE_PRIVATE).getInt("mushaf_page", 0)
    fun save(c: Context, p: Int) = c.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putInt("mushaf_page", p).apply()

    fun style(c: Context): PageStyle = PageStyle.of(c.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString("page_style", null))
    fun saveStyle(c: Context, s: PageStyle) = c.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString("page_style", s.key).apply()

    /** صفحات علّمتها لترجع لها. */
    fun marks(c: Context): Set<Int> =
        c.getSharedPreferences(FILE, Context.MODE_PRIVATE).getStringSet("marks", emptySet())!!.mapNotNull { it.toIntOrNull() }.toSortedSet()
    fun toggleMark(c: Context, p: Int): Set<Int> {
        val now = marks(c).toMutableSet().apply { if (!add(p)) remove(p) }
        c.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putStringSet("marks", now.map { "$it" }.toSet()).apply()
        return now.toSortedSet()
    }

    /** أين وصلت في سورة البقرة من المصحف، لتكمل منه ولو قرأتها على دفعات بين الصلوات. */
    fun baqara(c: Context): Int =
        c.getSharedPreferences(FILE, Context.MODE_PRIVATE).getInt("baqara_page", Mushaf.BAQARA_FIRST).coerceIn(Mushaf.BAQARA_FIRST, Mushaf.BAQARA_LAST)
    fun saveBaqara(c: Context, p: Int) {
        val e = c.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putInt("baqara_page", p.coerceIn(Mushaf.BAQARA_FIRST, Mushaf.BAQARA_LAST))
        if (p <= Mushaf.BAQARA_FIRST) e.remove("baqara_end")
        e.apply()
    }

    /** اليوم الذي قرأت فيه آخر صفحة من البقرة ولم تؤكّد بعد، أو null. */
    fun baqaraEnd(c: Context): String? = c.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString("baqara_end", null)
    fun saveBaqaraEnd(c: Context, day: String) = c.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString("baqara_end", day).apply()
}

/** يظهر الشريطان عند الفتح؟ (اللقطات تطفئهما لترى الصفحة كاملة.) */
internal var readerChromeOnOpen = true

/** نافذة تُفتح مع القارئ (للقطات فقط). */
internal var readerStartSheet: String? = null

/** ثواني البقاء على صفحة حتى تُحسب مقروءة. */
private const val DWELL_MS = 12_000L

/**
 * قارئ مصحف المدينة: صفحة صفحة بخطوط مجمع الملك فهد، تُقلَّب من اليمين لليسار كالمصحف المطبوع.
 * الصفحات التي تبقى عليها تُعرض عند الإغلاق لتُسجَّل جلسة في ختمتك بكبسة واحدة.
 */
@Composable
fun MushafReader(startPage: Int, state: WirdState, vm: WirdActions, baqara: Boolean = false, onClose: () -> Unit) {
    val c = Wird.colors
    val ctx = LocalContext.current
    val text = remember { MushafFonts.text(ctx) }
    LaunchedEffect(Unit) { MushafFonts.scan(ctx) }
    val pager = rememberPagerState(initialPage = (startPage.coerceIn(1, Mushaf.TOTAL) - 1)) { Mushaf.TOTAL }
    val page = pager.currentPage + 1
    var chrome by rememberSaveable { mutableStateOf(readerChromeOnOpen) }
    var sheet by rememberSaveable { mutableStateOf(readerStartSheet) }
    // تبقى لو أعاد النظام بناء الشاشة، فلا تضيع صفحات ختمتك
    val read = rememberSaveable(
        saver = listSaver<SnapshotStateList<Int>, Int>(save = { it.toList() }, restore = { it.toMutableStateList() }),
    ) { mutableStateListOf<Int>() }
    // الصفحات التي ظهر آخر أسطرها. الصفحة الكاملة على الشاشة منها فور ظهورها، والمسحوبة حين تبلغ آخرها
    val ended = rememberSaveable(
        saver = listSaver<SnapshotStateList<Int>, Int>(save = { it.toList() }, restore = { it.toMutableStateList() }),
    ) { mutableStateListOf<Int>() }
    // السطر الذي وقفت عليه، لتجده بعد تدوير الهاتف: الصفحة ثم سطرها
    var lineAt by rememberSaveable { mutableStateOf(0) }
    // ساعة القراءة: مخفية وأنت تقرأ، وتظهر حين تُتم. تقف حين تغيب الشاشة
    val range = if (baqara) Mushaf.BAQARA_FIRST..Mushaf.BAQARA_LAST else 1..Mushaf.TOTAL
    val startAt = remember { System.currentTimeMillis() }
    val day = remember { state.todayKey }
    val runId = rememberSaveable { if (baqara) Readings.open(state.acts, startPage)?.id ?: startAt else 0L }
    val meter = remember { ReadMeter.of(Readings.pageSeconds(state.acts)).also { it.open(page, SystemClock.elapsedRealtime()) } }
    var sealed by remember { mutableStateOf(false) }

    /** الدفعة كما هي الآن، أو null إن لم تُقرأ فيها صفحة. */
    fun part(): ActEntity? {
        meter.touch(SystemClock.elapsedRealtime())
        val pages = meter.read(range).filterKeys { it in ended }
        if (pages.isEmpty()) return null
        val stops = meter.stopsIn(range).filterKeys { it in pages }
        return ActEntity(
            day = day,
            kind = (if (baqara) ActKind.BAQARA else ActKind.READ).key,
            startAt = startAt,
            endAt = maxOf(startAt, System.currentTimeMillis()),
            activeSec = pages.values.sum(),
            pausedSec = (meter.hiddenMs / 1000).toInt() + stops.values.sum(),
            pauses = meter.hides + stops.size,
            amount = pages.size,
            fromPage = pages.keys.min(),
            toPage = pages.keys.max(),
            trust = Trust.MEASURED.key,
            slot = -1,
            runId = runId,
            marks = Marks.pages(pages),
            stops = Marks.pages(stops),
        )
    }
    fun keep() {
        if (!sealed) part()?.let { vm.saveAct(it) }
    }
    LifecycleStartEffect(Unit) {
        // نافذة الإتمام ليست قراءة
        if (sheet != "baqara") meter.show(SystemClock.elapsedRealtime())
        onStopOrDispose {
            meter.hide(SystemClock.elapsedRealtime())
            keep()
        }
    }
    val scope = rememberCoroutineScope()
    var marks by remember { mutableStateOf(MushafPrefs.marks(ctx)) }
    var style by remember { mutableStateOf(MushafPrefs.style(ctx)) }
    // ملء الشاشة: الشريطان يظهران لحظة الفتح ثم يختفيان، ولمسة تعيدهما
    LaunchedEffect(Unit) {
        delay(2_500)
        if (sheet == null) chrome = false
    }
    // الشاشة تبقى مضيئة ما دام المصحف مفتوحًا، كالمصاحف الورقية لا تنطفئ وأنت تقرأ
    val view = androidx.compose.ui.platform.LocalView.current
    androidx.compose.runtime.DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    var sawBaqaraEnd by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(page) {
        meter.turn(page, SystemClock.elapsedRealtime())
        keep()
        MushafPrefs.save(ctx, page)
        if (baqara && page in Mushaf.BAQARA_FIRST..Mushaf.BAQARA_LAST) MushafPrefs.saveBaqara(ctx, page)
        if (page == Mushaf.BAQARA_LAST) sawBaqaraEnd = true
        // خط هذه الصفحة وجاراتها، حتى يكون التقليب سلسًا
        launch { MushafFonts.ensure(ctx, page) }
        launch { MushafFonts.ensure(ctx, page + 1) }
        launch { MushafFonts.ensure(ctx, page - 1) }
        launch { MushafFonts.ensure(ctx, page + 2) }
        delay(DWELL_MS)
        // الوقت وحده لا يكفي حين تُسحب الصفحة: لا تُحسب حتى ترى آخرها
        snapshotFlow { page in ended }.first { it }
        if (page !in read) read += page
        if (baqara && page == Mushaf.BAQARA_LAST) MushafPrefs.saveBaqaraEnd(ctx, day)
    }

    // آخر البقرة: نسأله حين يبلغها لا عند الإغلاق فقط، ومن أي باب دخل المصحف
    var answered by rememberSaveable { mutableStateOf(false) }
    var askedInPlace by rememberSaveable { mutableStateOf(false) }
    fun finishedBaqara(): Boolean = !answered && if (baqara) {
        sawBaqaraEnd
    } else {
        MushafClose.finishedElsewhere(state.acts, day, read, state.days[day]?.baqara ?: 0)
    }
    val khatmaTo = if (baqara || state.finished) null else MushafClose.khatmaTo(read, state.next)
    fun askBaqara(inPlace: Boolean) {
        askedInPlace = inPlace
        meter.hide(SystemClock.elapsedRealtime())
        sheet = "baqara"
    }
    /** بعد جواب سؤال البقرة: يرجع للقراءة، أو يسأل عن الختمة، أو يُغلق. */
    fun afterBaqara() {
        answered = true
        when {
            askedInPlace -> {
                sheet = null
                meter.show(SystemClock.elapsedRealtime())
            }
            khatmaTo != null -> sheet = "log"
            else -> onClose()
        }
    }
    fun close() {
        when {
            sheet != null -> onClose()
            finishedBaqara() -> askBaqara(inPlace = false)
            baqara -> {
                part()?.let {
                    vm.toast("${Fmt.pages(it.amount)} في ${Istighfar.duration(it.activeSec)}. مكانك محفوظ")
                }
                onClose()
            }
            khatmaTo != null -> sheet = "log"
            else -> onClose()
        }
    }
    BackHandler { if (sheet == "surahs" || sheet == "more") sheet = null else close() }

    val spot = remember(pager) {
        object : PageSpot {
            override fun line(page: Int) = if (lineAt / 100 == page) lineAt % 100 else 0
            override fun opened(page: Int) {
                // ظهرت كاملة بالطول لحظة ثم قُلب الهاتف: لا تُحسب حتى يبلغ آخرها، إلا إن قرأها قبل ذلك
                if (page !in read) ended -= page
            }
            override fun moved(page: Int, line: Int) {
                if (page != pager.currentPage + 1) return
                // من يسحب الصفحة حاضر يقرأ
                meter.touch(SystemClock.elapsedRealtime())
                lineAt = page * 100 + line
            }
            override fun ended(page: Int) {
                if (page !in ended) ended += page
            }
        }
    }
    // بالعرض الارتفاع ثمين: شريط الحالة يختفي وأنت تقرأ، ولمسة تعيده مع الشريطين
    val wide = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    HideStatusBar(hidden = wide && !chrome && sheet == null)

    Box(Modifier.fillMaxSize().background(c.paper)) {
        HorizontalPager(
            state = pager,
            modifier = Modifier.fillMaxSize(),
            beyondViewportPageCount = 1,
            key = { it },
        ) { i ->
            MushafPageView(
                n = i + 1,
                text = text,
                style = style,
                modifier = Modifier.pointerInput(Unit) { detectTapGestures {
                        meter.touch(SystemClock.elapsedRealtime())
                        chrome = !chrome
                    } },
                spot = spot,
            )
        }

        val atEnd = page == Mushaf.BAQARA_LAST || page == Mushaf.BAQARA_LAST + 1
        if (!chrome && sheet == null && atEnd && finishedBaqara()) {
            BaqaraEndBar(Modifier.align(Alignment.BottomCenter).navigationBarsPadding()) { askBaqara(inPlace = true) }
        }

        AnimatedVisibility(chrome, enter = fadeIn(), exit = fadeOut()) {
            Column(Modifier.fillMaxSize()) {
                ReaderTop(
                    page = page,
                    surah = MushafText.surahName(text.surahOf(page)),
                    onClose = { close() },
                    onSurahs = { sheet = "surahs" },
                    onMore = { sheet = "more" },
                    marked = page in marks,
                    onMark = { marks = MushafPrefs.toggleMark(ctx, page) },
                )
                Spacer(Modifier.weight(1f))
                if (sheet == null && atEnd && finishedBaqara()) BaqaraEndBar { askBaqara(inPlace = true) }
                ReaderBottom(
                    page = page,
                    baqara = baqara,
                    state = state,
                    onKhatma = { scope.launch { pager.animateScrollToPage(state.next - 1) } },
                )
            }
        }

        when (sheet) {
            "surahs" -> SurahIndex(
                text,
                marks = marks,
                onPick = { s ->
                    sheet = null
                    scope.launch { pager.scrollToPage(text.startPage(s) - 1) }
                },
                onPage = { p ->
                    sheet = null
                    scope.launch { pager.scrollToPage(p.coerceIn(1, Mushaf.TOTAL) - 1) }
                },
                onClose = { sheet = null },
            )
            "more" -> MushafMore(style = style, onStyle = { style = it; MushafPrefs.saveStyle(ctx, it) }, onClose = { sheet = null })
            "log" -> LogSheet(
                from = state.next,
                to = khatmaTo ?: state.next,
                onLog = {
                    val a = part()
                    sealed = true
                    val to = khatmaTo ?: state.next
                    if (a == null) vm.saveSession(state.window, false, to) else vm.saveKhatma(state.window, to, a)
                    onClose()
                },
                onSkip = onClose,
            )
            "baqara" -> BaqaraDone(
                // من غير باب البقرة لا نعرض وقتًا: قعدة المصحف ليست كلها بقرة
                reading = if (baqara) remember { finished(state.acts, runId, part()) } else null,
                before = state.readings.filter { it.full && it.id != runId },
                onSave = { keepStops ->
                    if (baqara) {
                        part()?.let { vm.saveAct(it) }
                        sealed = true
                        vm.finishBaqara(state.window, runId, keepStops)
                        MushafPrefs.saveBaqara(ctx, Mushaf.BAQARA_FIRST)
                        onClose()
                    } else {
                        // إن كانت له قراءة بدأها اليوم من باب البقرة تُغلق معها
                        val open = state.readings.lastOrNull { !it.closed && it.day == day }
                        if (open != null) vm.finishBaqara(state.window, open.id, false) else vm.saveSession(state.window, true, state.last)
                        afterBaqara()
                    }
                },
                onNo = { afterBaqara() },
            )
        }
    }
}

/** يظهر على آخر صفحة من البقرة: لمسة تحسبها. */
@Composable
private fun BaqaraEndBar(modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = Wird.colors
    Row(
        modifier
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .background(c.ink, RoundedCornerShape(12.dp))
            .border(1.dp, c.gold.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
            .press(haptic = true, label = "أتممتَ البقرة، احسبها", onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("وصلتَ آخر البقرة", style = WirdType.body.copy(fontWeight = FontWeight.SemiBold), color = c.paper, modifier = Modifier.weight(1f))
        Text("احسبها ←", style = WirdType.label.copy(fontWeight = FontWeight.Bold), color = c.accent)
    }
}

@Composable
private fun ReaderTop(
    page: Int,
    surah: String,
    onClose: () -> Unit,
    onSurahs: () -> Unit,
    onMore: () -> Unit,
    marked: Boolean,
    onMark: () -> Unit,
) {
    val c = Wird.colors
    Row(
        Modifier
            .fillMaxWidth()
            .background(c.paper)
            .windowInsetsPadding(pageInsets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top))
            .heightIn(min = 52.dp)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(48.dp).press(label = "إغلاق المصحف", onClick = onClose), contentAlignment = Alignment.Center) {
            CloseGlyph()
        }
        Column(
            Modifier.weight(1f).press(label = "فهرس السور", onClick = onSurahs).padding(vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("سورة $surah ▾", style = WirdType.label.copy(fontFamily = Amiri), color = c.ink)
            Text(
                "الصفحة $page · الجزء ${Mushaf.juzOf(page)} · الحزب ${Mushaf.hizbOf(page)}",
                style = WirdType.small,
                color = c.muted,
            )
        }
        Box(
            Modifier.size(44.dp).press(label = if (marked) "إزالة العلامة" else "علّم هذه الصفحة", onClick = onMark),
            contentAlignment = Alignment.Center,
        ) {
            BookmarkGlyph(marked)
        }
        Box(Modifier.size(44.dp).press(label = "خطوط المصحف", onClick = onMore), contentAlignment = Alignment.Center) {
            MoreGlyph()
        }
    }
    Hairline(color = c.gold.copy(alpha = 0.4f))
}

/** الفهرس: السور، وعلاماتك، والانتقال لأي صفحة برقمها. */
@Composable
private fun SurahIndex(text: MushafText, marks: Set<Int>, onPick: (Int) -> Unit, onPage: (Int) -> Unit, onClose: () -> Unit) {
    val c = Wird.colors
    var tab by rememberSaveable { mutableStateOf(0) }
    var typed by rememberSaveable { mutableStateOf("") }
    Column(Modifier.fillMaxSize().background(c.paper).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = Gutter, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("الفهرس", style = WirdType.section, color = c.ink, modifier = Modifier.weight(1f))
            Box(Modifier.size(44.dp).press(label = "إغلاق", onClick = onClose), contentAlignment = Alignment.Center) {
                Text("×", style = WirdType.value, color = c.ink)
            }
        }
        Segments(listOf("السور", "علاماتي (${marks.size})"), tab, { tab = it }, Modifier.padding(horizontal = Gutter))
        Spacer(Modifier.height(10.dp))
        // انتقال سريع برقم الصفحة
        Row(Modifier.padding(horizontal = Gutter).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.foundation.text.BasicTextField(
                value = typed,
                onValueChange = { v -> typed = v.filter { it.isDigit() }.take(3) },
                singleLine = true,
                textStyle = WirdType.body.copy(color = c.ink, fontFamily = Alexandria),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(c.accent),
                modifier = Modifier
                    .weight(1f)
                    .border(1.dp, c.line)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                decorationBox = { inner ->
                    Box {
                        if (typed.isEmpty()) Text("رقم الصفحة (1–${Mushaf.TOTAL})", style = WirdType.body, color = c.muted)
                        inner()
                    }
                },
            )
            Spacer(Modifier.width(8.dp))
            val n = typed.toIntOrNull()
            LineButton("اذهب", minHeight = 48.dp) { if (n != null && n in 1..Mushaf.TOTAL) onPage(n) }
        }
        Spacer(Modifier.height(6.dp))
        if (tab == 0) {
            val starts = remember { (1..114).associateWith { text.startPage(it) } }
            LazyColumn(Modifier.fillMaxSize()) {
                items((1..114).toList()) { s ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .press(label = MushafText.surahName(s)) { onPick(s) }
                            .padding(horizontal = Gutter),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("$s", style = WirdType.small.copy(fontFamily = Alexandria), color = c.muted, modifier = Modifier.width(34.dp))
                        Text(MushafText.surahName(s), style = WirdType.body.copy(fontFamily = Amiri), color = c.ink, modifier = Modifier.weight(1f))
                        Text("${starts[s]}", style = WirdType.small.copy(fontFamily = Alexandria), color = c.muted)
                    }
                    Hairline(Modifier.padding(horizontal = Gutter))
                }
            }
        } else if (marks.isEmpty()) {
            Note("لا علامات بعد. المس الشريطة فوق الصفحة لتعلّمها وترجع إليها من هنا.")
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                items(marks.toList()) { p ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .press(label = "الصفحة $p") { onPage(p) }
                            .padding(horizontal = Gutter),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BookmarkGlyph(true)
                        Spacer(Modifier.width(12.dp))
                        Text("سورة ${MushafText.surahName(text.surahOf(p))}", style = WirdType.body.copy(fontFamily = Amiri), color = c.ink, modifier = Modifier.weight(1f))
                        Text("الصفحة $p", style = WirdType.small.copy(fontFamily = Alexandria), color = c.muted)
                    }
                    Hairline(Modifier.padding(horizontal = Gutter))
                }
            }
        }
    }
}

/** تنزيل المصحف كاملًا للقراءة بلا نت، وحذفه، وذكر المصدر. */
@Composable
private fun MushafMore(style: PageStyle, onStyle: (PageStyle) -> Unit, onClose: () -> Unit) {
    val c = Wird.colors
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val have by MushafFonts.have.collectAsState()
    val bulk by MushafFonts.bulk.collectAsState()
    var result by remember { mutableStateOf<String?>(null) }
    val bulkDone by MushafFonts.bulkDone.collectAsState()
    Box(Modifier.fillMaxSize().background(c.ink.copy(alpha = 0.35f)).press(label = "إغلاق", onClick = onClose)) {
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(c.paper, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                .press(label = null) {}
                .navigationBarsPadding()
                .padding(vertical = 18.dp),
        ) {
            Text("شكل الصفحة", style = WirdType.section, color = c.ink, modifier = Modifier.padding(horizontal = Gutter))
            Spacer(Modifier.height(8.dp))
            Segments(PageStyle.entries.map { it.title }, style.ordinal, { onStyle(PageStyle.entries[it]) }, Modifier.padding(horizontal = Gutter))
            Spacer(Modifier.height(18.dp))
            Text("مكتبة المصحف", style = WirdType.section, color = c.ink, modifier = Modifier.padding(horizontal = Gutter))
            Spacer(Modifier.height(10.dp))
            // بطاقة الحالة: كم صفحة على الجهاز، وكم تأخذ، وكم بقي
            val onPhone = have.size
            val left = Mushaf.TOTAL - onPhone
            Row(
                Modifier
                    .padding(horizontal = Gutter)
                    .fillMaxWidth()
                    .border(0.8.dp, c.gold.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("${arabicDigits(onPhone)} من ${arabicDigits(Mushaf.TOTAL)}", style = WirdType.section.copy(fontFamily = Amiri), color = c.ink)
                    Text(
                        if (left == 0) "المصحف كامل على جهازك، يُقرأ بلا إنترنت" else "صفحة على جهازك، والباقي نحو ${(left * MushafFonts.PAGE_MB).toInt()} ميغا",
                        style = WirdType.small,
                        color = c.muted,
                    )
                }
                ShamsaMark(size = 34.dp)
            }
            Spacer(Modifier.height(10.dp))
            GoldProgress((bulk ?: onPhone) / Mushaf.TOTAL.toFloat(), Modifier.padding(horizontal = Gutter))
            Spacer(Modifier.height(14.dp))
            val b = bulk
            if (b != null) {
                Note("نزلت ${arabicDigits(b)} من ${arabicDigits(Mushaf.TOTAL)}. يكمل وأنت تقرأ ما دام وِرد مفتوحًا، وإن انقطع الإنترنت أكمل لاحقًا من مكانه.")
                LineButton("إيقاف مؤقت", Modifier.padding(horizontal = Gutter).fillMaxWidth(), minHeight = 50.dp) {
                    MushafFonts.stopAll()
                    result = "توقّف التنزيل. المس «أكمل التنزيل» فيكمل من مكانه."
                }
            } else if (left > 0) {
                LineButton(
                    if (onPhone > 3) "أكمل التنزيل" else "نزّل المصحف كاملًا للقراءة بلا إنترنت",
                    Modifier.padding(horizontal = Gutter).fillMaxWidth(),
                    minHeight = 52.dp,
                ) {
                    result = null
                    MushafFonts.startAll(ctx)
                }
                Note("الأفضل على شبكة سريعة.")
            }
            if (b == null && onPhone > 0) {
                Spacer(Modifier.height(8.dp))
                Row(Modifier.padding(horizontal = Gutter).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LineButton("افحص وأصلح", Modifier.weight(1f), minHeight = 46.dp) {
                        scope.launch {
                            val n = MushafFonts.repair(ctx)
                            result = if (n == 0) "كل الصفحات سليمة." else "حُذف خط ${arabicDigits(n)} صفحة تالفة، وينزل من جديد حين تفتحها."
                        }
                    }
                    LineButton("احذف من جهازي", Modifier.weight(1f), minHeight = 46.dp) {
                        MushafFonts.deleteAll(ctx)
                        result = "حُذفت خطوط المصحف من جهازك."
                    }
                }
            }
            val note = result ?: when (bulkDone) {
                true -> "صار المصحف كاملًا على جهازك."
                false -> "توقّف التنزيل قبل آخره. المس «أكمل التنزيل» فيكمل من مكانه."
                null -> null
            }
            note?.let { Note(it) }
            Spacer(Modifier.height(10.dp))
            Note(MushafText.CREDIT)
        }
    }
}

/** عند الإغلاق: تسجيل ما قرأته من المصحف جلسةً في ختمتك. */
@Composable
private fun LogSheet(from: Int, to: Int, onLog: () -> Unit, onSkip: () -> Unit) {
    val c = Wird.colors
    Box(Modifier.fillMaxSize().background(c.ink.copy(alpha = 0.35f)), contentAlignment = Alignment.BottomCenter) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(c.paper, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                .navigationBarsPadding()
                .padding(vertical = 20.dp),
        ) {
            Text("قرأت حتى الصفحة $to؟", style = WirdType.section, color = c.ink, modifier = Modifier.padding(horizontal = Gutter))
            Spacer(Modifier.height(6.dp))
            Text(
                "تُسجَّل جلسة في ختمتك من الصفحة $from إلى $to.",
                style = WirdType.body,
                color = c.muted,
                modifier = Modifier.padding(horizontal = Gutter),
            )
            Spacer(Modifier.height(16.dp))
            app.wird.ui.components.CallToAction("سجّل الجلسة", "${to - from + 1} صفحة") { onLog() }
            Spacer(Modifier.height(8.dp))
            LineButton("ما بدي أسجّل", Modifier.padding(horizontal = Gutter).fillMaxWidth(), minHeight = 50.dp, onClick = onSkip)
        }
    }
}
