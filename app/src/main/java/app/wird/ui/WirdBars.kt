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
import app.wird.domain.Ahd
import app.wird.ui.screens.AhdActions
import app.wird.ui.screens.DhikrScreen
import app.wird.ui.screens.Segments
import app.wird.ui.screens.SessionSheet
import app.wird.ui.screens.SettingsScreen
import app.wird.ui.screens.IsgOverlay
import app.wird.ui.screens.IsgRoute
import app.wird.ui.screens.isgNextSlot
import app.wird.ui.screens.TodayScreen
import app.wird.ui.screens.TraceScreen
import app.wird.ui.theme.ThemeMode
import app.wird.ui.theme.Wird
import app.wird.ui.theme.WirdType
import app.wird.ui.theme.motion
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow

// الشريط العلوي والشريط العائم السفلي والتنبيه.

@Composable
internal fun TopBar(
    title: String,
    subtitle: String,
    hijri: String,
    settingsOn: Boolean,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
    /** لون أعلى السماء في «اليوم»؛ وإلا ورق الشاشة بخط تحته. */
    sky: Color = Color.Unspecified,
) {
    val c = Wird.colors
    Column(
        modifier
            .fillMaxWidth()
            // مصمت لا زجاجي: الضباب كان يترك خيالات للعنوان فوق ما تحته
            .background(if (sky != Color.Unspecified) sky else c.paper),
    ) {
        Row(
            Modifier
                .windowInsetsPadding(WindowInsets.statusBars)
                .fillMaxWidth()
                .height(TopBarHeight)
                .padding(start = Gutter, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ShamsaMark(size = 26.dp)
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
        if (sky == Color.Unspecified) Hairline(thick = true)
    }
}

/** أيقونة الإعدادات: ثلاثة خطوط بمقابض، والمقبض الأوسط برتقالي عند التفعيل. */
@Composable
internal fun SlidersIcon(active: Boolean) {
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
 * الشريط السفلي: لوح مصمت عائم بحافة ذهبية خفيفة. مؤشر برتقالي ناعم ينزلق خلف التبويب المختار،
 * والمصحف ميدالية دائمة في المنتصف، مرسية في الشريط وقابلة للّمس بكاملها.
 */
@Composable
internal fun BottomBar(current: Tab, onSelect: (Tab) -> Unit, onMushaf: () -> Unit, modifier: Modifier = Modifier) {
    val c = Wird.colors
    val reduced = Wird.reducedMotion
    // null = موضع المصحف في المنتصف
    val items = listOf(Tab.TODAY, Tab.KHATMA, null, Tab.DHIKR, Tab.TRACE)
    val weights = items.map { if (it == null) ShieldWeight else 1f }
    val total = weights.sum()
    val shape = RoundedCornerShape(30.dp)
    val rim = Brush.verticalGradient(listOf(c.gold.copy(alpha = if (c.isDark) 0.6f else 0.75f), c.line))
    Box(
        modifier
            .fillMaxWidth()
            // ورق يتلاشى خلف الشريط وأزرار النظام، فلا يظهر المحتوى من تحتها
            .background(Brush.verticalGradient(0f to Color.Transparent, 0.45f to c.paper.copy(alpha = 0.85f), 1f to c.paper))
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(start = 14.dp, end = 14.dp, bottom = 10.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        BoxWithConstraints(
            Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .height(DockHeight + ShieldBump),
        ) {
            val inner = maxWidth - DockPad * 2
            val index = items.indexOf(current)
            val before = if (index > 0) weights.take(index).sum() else 0f
            val pillWidth = if (index >= 0) inner * (weights[index] / total) else 0.dp
            val pillStart = DockPad + inner * (before / total)
            val x by animateDpAsState(
                pillStart,
                if (reduced) snap() else spring(dampingRatio = 0.78f, stiffness = 380f),
                label = "pillX",
            )
            val w by animateDpAsState(
                pillWidth,
                if (reduced) snap() else spring(dampingRatio = 0.85f, stiffness = 420f),
                label = "pillW",
            )
            val pillAlpha by animateFloatAsState(if (index >= 0) 1f else 0f, motion(reduced, 220), label = "pillAlpha")

            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(DockHeight),
            ) {
                Box(
                    Modifier
                        .matchParentSize()
                        .clip(shape)
                        // مصمت: الزجاج المضبب كان يصير رماديًا متسخًا فوق الألواح الداكنة
                        .background(if (c.isDark) Color(0xFF182A22) else Color(0xFFF2E8CF))
                        .border(1.dp, rim, shape),
                )
                // المؤشر المنزلق خلف التبويب المختار
                Box(
                    Modifier
                        .offset(x = x)
                        .width(w)
                        .fillMaxHeight()
                        .padding(vertical = 8.dp, horizontal = 3.dp)
                        .graphicsLayer { alpha = pillAlpha }
                        .clip(RoundedCornerShape(22.dp))
                        .background(Brush.verticalGradient(listOf(c.accent.copy(alpha = 0.22f), c.accent.copy(alpha = 0.08f))))
                        .border(1.dp, c.accent.copy(alpha = 0.35f), RoundedCornerShape(22.dp)),
                )
                Row(
                    Modifier
                        .matchParentSize()
                        .padding(horizontal = DockPad),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    items.forEachIndexed { i, t ->
                        if (t == null) {
                            Spacer(Modifier.weight(weights[i]))
                        } else {
                            TabButton(t, t == current, onSelect, Modifier.weight(weights[i]).fillMaxHeight())
                        }
                    }
                }
            }
            MushafButton(
                onMushaf,
                Modifier
                    .align(Alignment.TopCenter)
                    .width(inner * (ShieldWeight / total))
                    .fillMaxHeight(),
            )
        }
    }
}

internal fun Tab.glyph(): DockGlyph = when (this) {
    Tab.TODAY -> DockGlyph.SUN
    Tab.KHATMA -> DockGlyph.BOOK
    Tab.DHIKR -> DockGlyph.BEADS
    Tab.TRACE -> DockGlyph.TREND
    Tab.SETTINGS -> DockGlyph.SUN
}

@Composable
internal fun TabButton(tab: Tab, selected: Boolean, onSelect: (Tab) -> Unit, modifier: Modifier) {
    val c = Wird.colors
    val reduced = Wird.reducedMotion
    val ink by animateColorAsState(if (selected) c.ink else c.muted, motion(reduced, 260), label = "ink")
    val icon by animateColorAsState(if (selected) c.accent else c.muted, motion(reduced, 260), label = "icon")
    val lift by animateFloatAsState(if (selected) 1f else 0f, motion(reduced, 300), label = "lift")
    Box(
        modifier
            .semantics { this.selected = selected }
            .press(role = Role.Tab, haptic = true, label = tab.title) { onSelect(tab) },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.graphicsLayer { translationY = -2.dp.toPx() * lift },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            DockIcon(tab.glyph(), icon, size = 24.dp, strokeUnits = if (selected) 1.9f else 1.6f)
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

/**
 * زر المصحف الدائم في المنتصف: ميدالية بلون الورق بحافة ذهبية، فيها قرص برتقالي متوهج،
 * ويعلو الشريط قليلًا. الزر كله داخل حدود الشريط فيستجيب للمس في كل مساحته.
 */
@Composable
internal fun MushafButton(onClick: () -> Unit, modifier: Modifier) {
    val c = Wird.colors
    val rim = Brush.verticalGradient(listOf(c.gold.copy(alpha = 0.85f), c.line))
    Box(
        modifier.press(haptic = true, label = "المصحف: من حيث وقفت", onClick = onClick),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(
            Modifier
                .size(ShieldMedal)
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(c.accent.copy(alpha = 0.32f), Color.Transparent),
                            center = center,
                            radius = size.minDimension * 0.85f,
                        ),
                        radius = size.minDimension * 0.85f,
                    )
                }
                .clip(CircleShape)
                .background(c.paper)
                .border(1.dp, rim, CircleShape)
                .padding(5.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(Color(0xFFFF9A66), c.accent, Color(0xFFE0420A))))
                .border(1.dp, Color.White.copy(alpha = 0.3f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            DockIcon(DockGlyph.BOOK, c.onAccent, size = 28.dp, strokeUnits = 1.9f)
        }
        Text(
            "المصحف",
            style = WirdType.label.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold).fixedScale(),
            color = c.ink,
            maxLines = 1,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 13.dp),
        )
    }
}

@Composable
internal fun Toast(message: String?, modifier: Modifier = Modifier) {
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
