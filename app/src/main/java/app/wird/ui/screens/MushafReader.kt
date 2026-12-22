package app.wird.ui.screens

import android.content.Context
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
import androidx.compose.runtime.saveable.rememberSaveable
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
import app.wird.domain.MushafText
import app.wird.domain.ReadWindow
import app.wird.ui.WirdActions
import app.wird.ui.WirdState
import app.wird.ui.components.Gutter
import app.wird.ui.components.Hairline
import app.wird.ui.components.LineButton
import app.wird.ui.components.Note
import app.wird.ui.components.ShamsaMark
import app.wird.ui.components.press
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
    fun saveBaqara(c: Context, p: Int) =
        c.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putInt("baqara_page", p.coerceIn(Mushaf.BAQARA_FIRST, Mushaf.BAQARA_LAST)).apply()
}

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
    var chrome by rememberSaveable { mutableStateOf(true) }
    var sheet by rememberSaveable { mutableStateOf<String?>(null) }
    val read = remember { mutableStateListOf<Int>() }
    val scope = rememberCoroutineScope()
    var marks by remember { mutableStateOf(MushafPrefs.marks(ctx)) }
    // الشاشة تبقى مضيئة ما دام المصحف مفتوحًا، كالمصاحف الورقية لا تنطفئ وأنت تقرأ
    val view = androidx.compose.ui.platform.LocalView.current
    androidx.compose.runtime.DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    var sawBaqaraEnd by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(page) {
        MushafPrefs.save(ctx, page)
        if (baqara && page in Mushaf.BAQARA_FIRST..Mushaf.BAQARA_LAST) MushafPrefs.saveBaqara(ctx, page)
        if (page == Mushaf.BAQARA_LAST) sawBaqaraEnd = true
        // خط هذه الصفحة وجاراتها، حتى يكون التقليب سلسًا
        launch { MushafFonts.ensure(ctx, page) }
        launch { MushafFonts.ensure(ctx, page + 1) }
        launch { MushafFonts.ensure(ctx, page - 1) }
        delay(DWELL_MS)
        if (page !in read) read += page
    }

    val maxRead = read.maxOrNull() ?: 0
    fun close() {
        when {
            sheet != null -> onClose()
            baqara && sawBaqaraEnd -> sheet = "baqara"
            !baqara && !state.finished && maxRead >= state.next -> sheet = "log"
            else -> onClose()
        }
    }
    BackHandler { if (sheet == "surahs" || sheet == "more") sheet = null else close() }

    Box(Modifier.fillMaxSize().background(c.paper)) {
        HorizontalPager(
            state = pager,
            modifier = Modifier.fillMaxSize(),
            beyondViewportPageCount = 1,
            key = { it },
        ) { i ->
            MushafPage(
                n = i + 1,
                text = text,
                modifier = Modifier.pointerInput(Unit) { detectTapGestures { chrome = !chrome } },
            )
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
            "more" -> MushafMore(onClose = { sheet = null })
            "log" -> LogSheet(
                from = state.next,
                to = maxRead,
                onLog = {
                    vm.saveSession(state.window, false, maxRead)
                    onClose()
                },
                onSkip = onClose,
            )
            "baqara" -> BaqaraDoneSheet(
                onYes = {
                    vm.saveSession(state.window, true, state.last)
                    MushafPrefs.saveBaqara(ctx, Mushaf.BAQARA_FIRST)
                    onClose()
                },
                onNo = onClose,
            )
        }
    }
}

/** صفحة واحدة: إطار مذهّب، وعنوان السورة والجزء، والأسطر الخمسة عشر، ورقم الصفحة. */
@Composable
private fun MushafPage(n: Int, text: MushafText, modifier: Modifier) {
    val c = Wird.colors
    val ctx = LocalContext.current
    val have by MushafFonts.have.collectAsState()
    var failed by remember(n) { mutableStateOf(false) }
    Box(
        modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .drawBehind { cornerJewels(c.gold) }
                .border(1.5.dp, c.gold.copy(alpha = 0.75f), RoundedCornerShape(6.dp))
                .padding(3.dp)
                .border(0.75.dp, c.gold.copy(alpha = 0.45f), RoundedCornerShape(4.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "سورة ${MushafText.surahName(text.surahOf(n))}",
                    style = WirdType.small.copy(fontFamily = Amiri),
                    color = c.ink.copy(alpha = 0.7f),
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "الجزء ${Mushaf.juzOf(n)} · الحزب ${Mushaf.hizbOf(n)}",
                    style = WirdType.small.copy(fontFamily = Amiri),
                    color = c.ink.copy(alpha = 0.7f),
                )
            }
            OrnateRule(Modifier.padding(vertical = 4.dp))
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                when {
                    n in have -> {
                        val tf = remember(n) { MushafFonts.typeface(ctx, n) }
                        if (tf != null) MushafLines(n, text.page(n), tf) else LaunchedEffect(n) { failed = true }
                    }
                    failed -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            "ما قدرت أنزّل الصفحة $n. تأكد من النت وجرّب كمان مرة.",
                            style = WirdType.body,
                            color = c.muted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 20.dp),
                        )
                        Spacer(Modifier.height(14.dp))
                        LineButton("جرّب مرة تانية") { failed = false }
                    }
                    else -> {
                        LaunchedEffect(n, failed) {
                            // قد تكون الصفحة قيد التنزيل من مكان آخر، فننتظر ظهورها قليلًا قبل إعلان الفشل
                            launch { MushafFonts.ensure(ctx, n) }
                            val got = withTimeoutOrNull(45_000) { MushafFonts.have.first { n in it } }
                            if (got == null) failed = true
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            ShamsaMark(size = 44.dp)
                            Spacer(Modifier.height(12.dp))
                            Text("بنزّل خط الصفحة $n…", style = WirdType.small, color = c.muted)
                        }
                    }
                }
            }
            OrnateRule(Modifier.padding(top = 4.dp, bottom = 2.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                PageMedallion(n)
            }
        }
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
            .statusBarsPadding()
            .heightIn(min = 52.dp)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(48.dp).press(label = "إغلاق المصحف", onClick = onClose), contentAlignment = Alignment.Center) {
            Text("×", style = WirdType.value, color = c.ink)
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
            Text("⋯", style = WirdType.value, color = c.ink)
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
            Note("ما في علامات بعد. اكبس على الشريطة فوق الصفحة عشان تعلّمها وترجع لها من هون.")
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
private fun MushafMore(onClose: () -> Unit) {
    val c = Wird.colors
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val have by MushafFonts.have.collectAsState()
    val bulk by MushafFonts.bulk.collectAsState()
    var result by remember { mutableStateOf<String?>(null) }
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
            Text("خطوط المصحف", style = WirdType.section, color = c.ink, modifier = Modifier.padding(horizontal = Gutter))
            Spacer(Modifier.height(6.dp))
            Text(
                "${have.size} من ${Mushaf.TOTAL} صفحة على جهازك",
                style = WirdType.body,
                color = c.muted,
                modifier = Modifier.padding(horizontal = Gutter),
            )
            Spacer(Modifier.height(16.dp))
            val b = bulk
            if (b != null) {
                Box(Modifier.padding(horizontal = Gutter).fillMaxWidth().height(4.dp).background(c.line)) {
                    Box(Modifier.fillMaxWidth(b / Mushaf.TOTAL.toFloat()).height(4.dp).background(c.accent))
                }
                Note("بنزّل… $b من ${Mushaf.TOTAL}. خلّي الشاشة مفتوحة، ولو انقطع النت بكمل من مكانه.")
            } else if (have.size < Mushaf.TOTAL) {
                LineButton(
                    "نزّل المصحف كاملًا للقراءة بلا نت",
                    Modifier.padding(horizontal = Gutter).fillMaxWidth(),
                    minHeight = 52.dp,
                ) {
                    scope.launch {
                        val ok = MushafFonts.downloadAll(ctx)
                        result = if (ok) "صار المصحف كاملًا على جهازك." else "وقف التنزيل قبل ما يخلص. اكبس مرة تانية وبكمل من مكانه."
                    }
                }
                Note("حوالي ${MushafFonts.TOTAL_MB} ميغا على الجهاز. الأفضل على نت سريع.")
            } else {
                LineButton("احذف خطوط المصحف من جهازي", Modifier.padding(horizontal = Gutter).fillMaxWidth(), minHeight = 52.dp) {
                    MushafFonts.deleteAll(ctx)
                }
            }
            result?.let { Note(it) }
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
                "بسجّلها جلسة في ختمتك من الصفحة $from إلى $to.",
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
