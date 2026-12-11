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
import app.wird.ui.components.OctagramMark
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
import app.wird.ui.screens.LedgerScreen
import app.wird.ui.screens.SessionSheet
import app.wird.ui.screens.SettingsScreen
import app.wird.ui.screens.ShieldScreen
import app.wird.ui.screens.TodayScreen
import app.wird.ui.screens.TraceScreen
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
    LEDGER("الحساب"),
    TRACE("الأثر"),
    SETTINGS("الإعدادات"),
}

private val TopBarHeight = 56.dp
private val DockHeight = 66.dp
private val BottomBarHeight = 86.dp // الشريط العائم + هامشه السفلي

/** المسافات التي يحتاجها محتوى كل شاشة حتى لا يختفي خلف الشريطين الزجاجيين. */
data class ScreenInsets(val top: androidx.compose.ui.unit.Dp, val bottom: androidx.compose.ui.unit.Dp)

@Composable
fun WirdRoot(vm: WirdViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    WirdContent(state, vm.messages, vm)
}

/** الواجهة كاملة لحالة معينة؛ منفصلة عن ViewModel لتسهيل المعاينة والاختبار. */
@Composable
fun WirdContent(
    state: WirdState,
    messages: Flow<String>,
    vm: WirdActions,
    startTab: Tab = Tab.TODAY,
    startShield: Boolean = false,
    startSheet: Boolean = false,
    glass: Boolean = true,
) {
    val c = Wird.colors
    val reduced = Wird.reducedMotion
    val haze = remember { HazeState() }

    var tab by rememberSaveable { mutableStateOf(startTab) }
    var shield by rememberSaveable { mutableStateOf(startShield) }
    var sheet by rememberSaveable { mutableStateOf(startSheet) }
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
    val insets = ScreenInsets(top = statusTop + TopBarHeight, bottom = navBottom + BottomBarHeight + 24.dp)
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
                            onPastDays = { tab = Tab.TRACE },
                            onOpenLedger = { tab = Tab.LEDGER },
                        )
                        Tab.KHATMA -> KhatmaScreen(state, insets, onOpenSession = { sheet = true }, onNewKhatma = vm::newKhatma)
                        Tab.LEDGER -> LedgerScreen(state, insets)
                        Tab.TRACE -> TraceScreen(state, insets, onToggle = vm::toggleHabitOn, onEditDay = vm::editDay)
                        Tab.SETTINGS -> SettingsScreen(state, insets, vm)
                    }
                }
            }

            TopBar(
                title = "وِرد",
                subtitle = Fmt.date(state.today) + " · " + state.window.short,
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
                ShieldScreen(onClose = { shield = false })
            }

            Toast(
                message = toast,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = navBottom + BottomBarHeight + 14.dp),
            )
        }
    }
}

@Composable
private fun TopBar(
    title: String,
    subtitle: String,
    hijri: String,
    settingsOn: Boolean,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Wird.colors
    Column(
        modifier
            .fillMaxWidth()
            .glass(paperGlass(c), c.paper.copy(alpha = 0.95f)),
    ) {
        Row(
            Modifier
                .windowInsetsPadding(WindowInsets.statusBars)
                .fillMaxWidth()
                .height(TopBarHeight)
                .padding(start = Gutter, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OctagramMark(c.gold, size = 24.dp)
            Spacer(Modifier.width(8.dp))
            Text(title, style = WirdType.logo, color = c.ink)
            Spacer(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End) {
                Text(subtitle, style = WirdType.small.copy(fontWeight = FontWeight.Medium), color = c.ink, maxLines = 1)
                if (hijri.isNotEmpty()) {
                    Text(hijri, style = WirdType.small.copy(fontSize = 11.sp, lineHeight = 15.sp), color = c.gold, maxLines = 1)
                }
            }
            Box(
                Modifier
                    .padding(start = 4.dp)
                    .size(44.dp)
                    .press(label = "الإعدادات", onClick = onSettings),
                contentAlignment = Alignment.Center,
            ) {
                SlidersIcon(active = settingsOn)
            }
        }
        Hairline(thick = true)
    }
}

/** أيقونة الإعدادات: ثلاثة خطوط بمقابض، والمقبض الأوسط برتقالي عند التفعيل. */
@Composable
private fun SlidersIcon(active: Boolean) {
    val c = Wird.colors
    val knob by animateColorAsState(if (active) c.accent else c.ink, label = "knob")
    Canvas(Modifier.size(20.dp)) {
        val w = size.width
        val stroke = 1.5.dp.toPx()
        val r = 2.6.dp.toPx()
        listOf(0.2f to 0.68f, 0.5f to 0.3f, 0.8f to 0.55f).forEachIndexed { i, (y, x) ->
            val yy = size.height * y
            drawLine(c.ink, Offset(0f, yy), Offset(w, yy), stroke, StrokeCap.Butt)
            drawRect(
                if (i == 1) knob else c.ink,
                topLeft = Offset(w * x - r, yy - r),
                size = androidx.compose.ui.geometry.Size(r * 2, r * 2),
            )
        }
    }
}

/**
 * الشريط السفلي: لوح زجاجي عائم بحواف مستديرة، أيقونات خطية، والدرع زر دائري بارز في المنتصف.
 * الصفحة المختارة تُظلَّل بخلفية برتقالية خافتة وتتلوّن أيقونتها.
 */
@Composable
private fun BottomBar(current: Tab, onSelect: (Tab) -> Unit, onShield: () -> Unit, modifier: Modifier = Modifier) {
    val c = Wird.colors
    val items = listOf(Tab.TODAY, Tab.KHATMA, null, Tab.LEDGER, Tab.TRACE)
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(
            Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .height(DockHeight),
        ) {
            Box(
                Modifier
                    .matchParentSize()
                    .clip(shape)
                    .glass(paperGlass(c), c.paper.copy(alpha = 0.96f))
                    .border(1.dp, c.line, shape),
            )
            Row(
                Modifier
                    .matchParentSize()
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEach { t ->
                    if (t == null) {
                        ShieldButton(onShield, Modifier.weight(1.2f).fillMaxHeight())
                    } else {
                        TabButton(t, t == current, onSelect, Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }
        }
    }
}

private fun Tab.glyph(): DockGlyph = when (this) {
    Tab.TODAY -> DockGlyph.SUN
    Tab.KHATMA -> DockGlyph.BOOK
    Tab.LEDGER -> DockGlyph.LAYERS
    Tab.TRACE -> DockGlyph.TREND
    Tab.SETTINGS -> DockGlyph.SUN
}

@Composable
private fun TabButton(tab: Tab, selected: Boolean, onSelect: (Tab) -> Unit, modifier: Modifier) {
    val c = Wird.colors
    val reduced = Wird.reducedMotion
    val pill by animateColorAsState(if (selected) c.accent.copy(alpha = 0.16f) else c.accent.copy(alpha = 0f), motion(reduced, 280), label = "pill")
    val ink by animateColorAsState(if (selected) c.ink else c.muted, motion(reduced, 260), label = "ink")
    val icon by animateColorAsState(if (selected) c.accent else c.muted, motion(reduced, 260), label = "icon")
    Box(
        modifier
            .semantics { this.selected = selected }
            .press(role = Role.Tab, haptic = true, label = tab.title) { onSelect(tab) },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .padding(vertical = 8.dp, horizontal = 3.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(pill),
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            DockIcon(tab.glyph(), icon, size = 23.dp)
            Spacer(Modifier.height(4.dp))
            Text(
                tab.title,
                style = WirdType.label.copy(fontSize = 11.5.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium).fixedScale(),
                color = ink,
                maxLines = 1,
            )
        }
    }
}

/** زر الدرع الدائم في المنتصف: قرص برتقالي متوهج يعلو الشريط قليلًا. */
@Composable
private fun ShieldButton(onClick: () -> Unit, modifier: Modifier) {
    val c = Wird.colors
    Box(
        modifier.press(haptic = true, label = "الدرع: للحظات الصعبة", onClick = onClick),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .offset(y = (-16).dp)
                .size(58.dp)
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(c.accent.copy(alpha = 0.45f), Color.Transparent),
                            center = center,
                            radius = size.minDimension * 0.95f,
                        ),
                        radius = size.minDimension * 0.95f,
                    )
                }
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(Color(0xFFFF9A66), c.accent, Color(0xFFE8430B))))
                .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            DockIcon(DockGlyph.SHIELD, c.onAccent, size = 28.dp, strokeUnits = 1.9f)
        }
        Text(
            "الدرع",
            style = WirdType.label.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold).fixedScale(),
            color = c.ink,
            maxLines = 1,
            modifier = Modifier.padding(bottom = 9.dp),
        )
    }
}

@Composable
private fun Toast(message: String?, modifier: Modifier = Modifier) {
    val c = Wird.colors
    val reduced = Wird.reducedMotion
    var last by remember { mutableStateOf("") }
    if (message != null) last = message
    AnimatedVisibility(
        visible = message != null,
        modifier = modifier,
        enter = if (reduced) fadeIn(motion(true)) else slideInVertically(motion(false, 320)) { it / 2 } + fadeIn(motion(false, 240)),
        exit = if (reduced) fadeOut(motion(true)) else slideOutVertically(motion(false, 240)) { it / 3 } + fadeOut(motion(false, 200)),
    ) {
        Box(
            Modifier
                .padding(horizontal = Gutter)
                .glass(nightGlass(c), c.night)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Text(last, style = WirdType.label.copy(fontSize = 14.sp), color = c.nightInk)
        }
    }
}

/** حشوة المحتوى الموحّدة لكل شاشة. */
fun ScreenInsets.padding(): PaddingValues = PaddingValues(top = top, bottom = bottom)
