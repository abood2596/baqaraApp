package app.wird.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.graphicsLayer
import app.wird.ui.components.ShamsaMark
import app.wird.ui.components.DockIcon
import app.wird.ui.components.DockGlyph
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.wird.domain.Fmt
import app.wird.domain.ReadWindow
import app.wird.ui.components.Gutter
import app.wird.ui.components.Hairline
import app.wird.ui.components.LocalHaze
import app.wird.ui.components.fixedScale
import app.wird.ui.components.glass
import app.wird.ui.components.nightGlass
import app.wird.ui.components.paperGlass
import app.wird.ui.components.press
import app.wird.ui.screens.KhatmaScreen
import app.wird.ui.screens.MushafPrefs
import app.wird.domain.Ahd
import app.wird.ui.screens.AhdActions
import app.wird.ui.screens.DhikrScreen
import app.wird.ui.screens.Segments
import app.wird.ui.screens.SessionSheet
import app.wird.ui.screens.SettingsScreen
import app.wird.ui.screens.IsgOverlay
import app.wird.ui.screens.DayPage
import app.wird.ui.screens.IsgRoute
import app.wird.ui.screens.isgNextSlot
import app.wird.ui.screens.ShieldScreen
import app.wird.ui.screens.TodayScreen
import app.wird.ui.screens.TraceScreen
import app.wird.ui.screens.MushafReader
import app.wird.ui.screens.PaperPage
import app.wird.ui.screens.Onboarding
import app.wird.ui.screens.OnboardPrefs
import app.wird.ui.screens.shouldOnboard
import app.wird.ui.theme.ThemeMode
import app.wird.ui.theme.Wird
import app.wird.ui.theme.WirdType
import app.wird.ui.theme.motion
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow

enum class Tab(val title: String) {
    TODAY("اليوم"),
    KHATMA("الختمة"),
    DHIKR("الذكر"),
    TRACE("الأثر"),
    SETTINGS("الإعدادات"),
}

internal val TopBarHeight = 56.dp
internal val DockHeight = 70.dp
internal val ShieldBump = 24.dp // ارتفاع الميدالية فوق الشريط
internal val ShieldMedal = 64.dp
internal val DockPad = 6.dp
internal const val ShieldWeight = 1.3f
internal val BottomBarHeight = 90.dp // الشريط العائم + هامشه السفلي

/** المسافات التي يحتاجها محتوى كل شاشة حتى لا يختفي خلف الشريطين الزجاجيين. */
data class ScreenInsets(val top: androidx.compose.ui.unit.Dp, val bottom: androidx.compose.ui.unit.Dp)

@Composable
fun WirdRoot(vm: WirdViewModel, open: String? = null, onOpened: () -> Unit = {}) {
    val state by vm.state.collectAsStateWithLifecycle()
    val themeMode by vm.themeMode.collectAsStateWithLifecycle()
    WirdContent(
        state, vm.messages, vm, themeMode = themeMode, onThemeMode = vm::setThemeMode,
        openIsg = open, onOpenedIsg = onOpened,
    )
}

/** الواجهة كاملة لحالة معينة؛ منفصلة عن ViewModel لتسهيل المعاينة والاختبار. */
@Composable
fun WirdContent(
    state: WirdState,
    messages: Flow<String>,
    vm: WirdActions,
    startTab: Tab = Tab.TODAY,
    startLedger: Boolean = false,
    startShield: Boolean = false,
    startSheet: Boolean = false,
    startIsg: String? = null,
    startMushaf: Int? = null,
    startBaqara: Boolean = false,
    startPaper: Boolean = false,
    startDay: java.time.LocalDate? = null,
    /** صفحة من نظام الاستغفار طُلب فتحها من خارج التطبيق (الويدجت). */
    openIsg: String? = null,
    onOpenedIsg: () -> Unit = {},
    glass: Boolean = true,
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    onThemeMode: (ThemeMode) -> Unit = {},
) {
    val c = Wird.colors
    val reduced = Wird.reducedMotion
    val haze = remember { HazeState() }

    var tab by rememberSaveable { mutableStateOf(startTab) }
    var dhikrStart by rememberSaveable { mutableIntStateOf(0) }
    var traceSeg by rememberSaveable { mutableIntStateOf(if (startLedger) 1 else 0) }
    var shield by rememberSaveable { mutableStateOf(startShield) }
    var sheet by rememberSaveable { mutableStateOf(startSheet) }
    var isg by rememberSaveable { mutableStateOf(startIsg) }
    // قارئ المصحف: الصفحة التي يُفتح عليها، أو null
    var mushaf by rememberSaveable { mutableStateOf(startMushaf) }
    var mushafBaqara by rememberSaveable { mutableStateOf(startBaqara) }
    var paper by rememberSaveable { mutableStateOf(startPaper) }
    // صفحة يوم واحد، بمفتاحه
    var dayPage by rememberSaveable { mutableStateOf(startDay?.let(Fmt::key)) }
    val ctxRoot = androidx.compose.ui.platform.LocalContext.current
    var lastIsg by remember { mutableStateOf(startIsg ?: IsgRoute.counter(null)) }
    LaunchedEffect(openIsg, state.ready) {
        if (openIsg != null && state.ready && (openIsg == "baqara" || openIsg.startsWith("mushaf:"))) {
            // من الإشعارات: البقرة من حيث وصلت، أو سورة بعينها في المصحف
            tab = Tab.TODAY
            if (openIsg == "baqara") {
                mushafBaqara = true
                mushaf = MushafPrefs.baqara(ctxRoot)
            } else {
                mushafBaqara = false
                mushaf = openIsg.substringAfter(':').toIntOrNull() ?: 1
            }
            onOpenedIsg()
        } else if (openIsg != null && state.ready) {
            tab = Tab.DHIKR
            dhikrStart = 0
            isg = if (openIsg == "next") IsgRoute.counter(isgNextSlot(state)) else openIsg
            onOpenedIsg()
        }
    }
    if (isg != null) lastIsg = isg!!
    var selectedWindow by rememberSaveable { mutableStateOf<Int?>(null) }
    var toast by remember { mutableStateOf<String?>(null) }
    var toastId by remember { mutableStateOf(0) }

    LaunchedEffect(Unit) {
        messages.collect {
            toast = it
            toastId++
        }
    }
    LaunchedEffect(toastId) {
        if (toast != null) {
            delay(2400)
            toast = null
        }
    }

    BackHandler(enabled = sheet || shield || tab != Tab.TODAY) {
        when {
            sheet -> sheet = false
            shield -> shield = false
            else -> tab = Tab.TODAY
        }
    }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val insets = ScreenInsets(top = statusTop + TopBarHeight, bottom = navBottom + BottomBarHeight + 48.dp)
    val activeWindow = ReadWindow.at(selectedWindow ?: state.window.ordinal)

    CompositionLocalProvider(LocalHaze provides if (glass) haze else null) {
        Box(
            Modifier
                .fillMaxSize()
                .background(c.paper),
        ) {
            // المحتوى: مصدر الزجاج المضبب
            Box(
                Modifier
                    .fillMaxSize()
                    .then(if (glass) Modifier.haze(haze) else Modifier)
                    .background(c.paper),
            ) {
                AnimatedContent(
                    targetState = tab,
                    transitionSpec = {
                        if (reduced) {
                            EnterTransition.None togetherWith ExitTransition.None
                        } else {
                            // في RTL تكون الشاشة التالية على اليسار
                            val forward = targetState.ordinal > initialState.ordinal
                            val dir = if (forward) -1 else 1
                            (slideInHorizontally(motion(false, 420)) { dir * it / 6 } + fadeIn(motion(false, 320))) togetherWith
                                (slideOutHorizontally(motion(false, 300)) { -dir * it / 10 } + fadeOut(motion(false, 180)))
                        }
                    },
                    label = "tabs",
                ) { t ->
                    when (t) {
                        Tab.TODAY -> TodayScreen(
                            state = state,
                            insets = insets,
                            selectedWindow = activeWindow,
                            onSelectWindow = { selectedWindow = it.ordinal },
                            onOpenSession = { sheet = true },
                            onToggle = vm::toggleHabit,
                            onUndo = vm::undoLast,
                            onSetup = { tab = Tab.SETTINGS },
                            onPastDays = { traceSeg = 2; tab = Tab.TRACE },
                            onOpenLedger = { traceSeg = 0; tab = Tab.TRACE },
                            onQuickBaqara = { vm.saveSession(activeWindow, true, state.last) },
                            onOpenMushaf = { mushafBaqara = false; mushaf = it },
                            onOpenBaqara = { mushafBaqara = true; mushaf = MushafPrefs.baqara(ctxRoot) },
                            onOpenPaper = { paper = true },
                            onOpenPace = { isg = IsgRoute.pace(isgNextSlot(state)) },
                            onOpenDay = { dayPage = state.todayKey },
                            onIstighfar = {
                                tab = Tab.DHIKR
                                dhikrStart = 0
                                isg = IsgRoute.counter(isgNextSlot(state))
                            },
                            ahd = AhdActions(
                                setDhikr = vm::setDhikr,
                                toggleHabit = vm::toggleHabit,
                                openDhikr = { tab = Tab.DHIKR },
                                openSession = { sheet = true },
                                hasHabit = { state.day.has(it) },
                            ),
                        )
                        Tab.KHATMA -> KhatmaScreen(
                            state,
                            insets,
                            onOpenSession = { sheet = true },
                            onNewKhatma = vm::newKhatma,
                            onOpenMushaf = { mushafBaqara = false; mushaf = it },
                        )
                        Tab.DHIKR -> DhikrScreen(state, insets, vm, startSegment = dhikrStart, onIsg = { isg = it })
                        Tab.TRACE -> TraceScreen(
                            state,
                            insets,
                            onToggle = vm::toggleHabitOn,
                            onDay = { dayPage = Fmt.key(it) },
                            onIstighfar = { isg = IsgRoute.REPORTS },
                            pastDays = traceSeg == 2,
                        )
                        Tab.SETTINGS -> SettingsScreen(state, insets, vm, themeMode, onThemeMode)
                    }
                }
            }

            TopBar(
                title = "وِرد",
                subtitle = Fmt.date(state.today) + " · " + state.part.title,
                hijri = state.hijri,
                settingsOn = tab == Tab.SETTINGS,
                onSettings = { tab = if (tab == Tab.SETTINGS) Tab.TODAY else Tab.SETTINGS },
                modifier = Modifier.align(Alignment.TopCenter),
            )

            BottomBar(
                current = tab,
                onSelect = { tab = it },
                onShield = { shield = true },
                modifier = Modifier.align(Alignment.BottomCenter),
            )

            // لوحة الجلسة تنزلق من الأسفل فوق ستار مضبب
            SessionSheet(
                visible = sheet,
                state = state,
                initialWindow = activeWindow,
                onDismiss = { sheet = false },
                onSave = { w, withB, to ->
                    selectedWindow = w.ordinal
                    vm.saveSession(w, withB, to)
                    sheet = false
                },
            )

            AnimatedVisibility(
                visible = shield,
                enter = if (reduced) EnterTransition.None else fadeIn(motion(false, 260)) + scaleIn(motion(false, 420), initialScale = 1.04f),
                exit = if (reduced) ExitTransition.None else fadeOut(motion(false, 220)) + scaleOut(motion(false, 260), targetScale = 1.02f),
            ) {
                ShieldScreen(
                    onClose = { shield = false },
                    onLighten = {
                        vm.setDhikr(Ahd.MIN_FLAG, 1)
                        vm.toast("خفّفنا عهد اليوم إلى الحد الأدنى")
                        shield = false
                        tab = Tab.TODAY
                    },
                    onDua = {
                        dhikrStart = 2
                        shield = false
                        tab = Tab.DHIKR
                    },
                )
            }

            AnimatedVisibility(
                visible = isg != null,
                enter = if (reduced) EnterTransition.None else fadeIn(motion(false, 260)) + slideInVertically(motion(false, 320)) { it / 12 },
                exit = if (reduced) ExitTransition.None else fadeOut(motion(false, 200)),
            ) {
                IsgOverlay(lastIsg, state, vm, onClose = { vm.isgFlush(); isg = null }, onOpen = { isg = it })
            }

            mushaf?.let { p -> MushafReader(p, state, vm, baqara = mushafBaqara) { mushaf = null } }

            if (paper) PaperPage(state, vm) { paper = false }

            dayPage?.let(Fmt::parseKey)?.let { d -> DayPage(d, state, vm, onDay = { dayPage = Fmt.key(it) }) { dayPage = null } }

            // الترحيب: يُقرَّر مرة واحدة حين تجهز البيانات، ويبقى حتى ينتهي
            val ctx = androidx.compose.ui.platform.LocalContext.current
            var onboarding by remember { mutableStateOf<Boolean?>(null) }
            LaunchedEffect(state.ready) {
                if (state.ready && onboarding == null) onboarding = shouldOnboard(state, OnboardPrefs.done(ctx))
            }
            if (onboarding == true) Onboarding(state, vm) { onboarding = false }

            Toast(
                message = toast,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = navBottom + BottomBarHeight + 14.dp),
            )
        }
    }
}

/** حشوة المحتوى الموحّدة لكل شاشة. */
fun ScreenInsets.padding(): PaddingValues = PaddingValues(top = top, bottom = bottom)
