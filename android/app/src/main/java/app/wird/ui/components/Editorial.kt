package app.wird.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.wird.ui.theme.Wird
import app.wird.ui.theme.WirdType
import app.wird.ui.theme.motion

/** الهامش الجانبي الموحّد لكل الشاشات. */
val Gutter = 20.dp

/**
 * استجابة لمس ناعمة: ينكمش العنصر قليلًا عند الضغط، مع اهتزاز خفيف اختياري.
 * لا تموّج (ripple) حفاظًا على الأسلوب التحريري.
 */
fun Modifier.press(
    enabled: Boolean = true,
    haptic: Boolean = false,
    role: Role = Role.Button,
    label: String? = null,
    onClick: () -> Unit,
): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val reduced = Wird.reducedMotion
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reduced) 0.97f else 1f,
        animationSpec = if (reduced) motion(true) else spring(dampingRatio = 0.6f, stiffness = 900f),
        label = "press",
    )
    val feedback = LocalHapticFeedback.current
    Modifier
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .then(if (label != null) Modifier.semantics { contentDescription = label } else Modifier)
        .clickable(
            interactionSource = source,
            indication = null,
            enabled = enabled,
            role = role,
        ) {
            if (haptic) feedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        }
}

/** خط رفيع أفقي. */
@Composable
fun Hairline(modifier: Modifier = Modifier, thick: Boolean = false, color: Color = Color.Unspecified) {
    val c = Wird.colors
    Box(
        modifier
            .fillMaxWidth()
            .height(if (thick) 1.5.dp else 1.dp)
            .background(if (color != Color.Unspecified) color else if (thick) c.ink else c.line),
    )
}

/** خط عمودي فاصل بين الخانات. */
@Composable
fun VRule(modifier: Modifier = Modifier, color: Color = Color.Unspecified) {
    val c = Wird.colors
    Box(
        modifier
            .fillMaxHeight()
            .width(1.dp)
            .background(if (color != Color.Unspecified) color else c.line),
    )
}

/** سطر صغير فوق الأرقام الكبيرة: وصف على اليمين وقيمة على اليسار. */
@Composable
fun Kicker(start: String, end: String? = null, modifier: Modifier = Modifier) {
    val c = Wird.colors
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = Gutter),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(start, style = WirdType.small, color = c.muted)
        if (end != null) Text(end, style = WirdType.small.copy(fontFamily = app.wird.ui.theme.Alexandria), color = c.muted)
    }
}

/**
 * الأرقام العملاقة حجمها ثابت بصريًا: لا تكبر مع تكبير خط النظام حتى لا تخرج من الشاشة،
 * فهي مقروءة أصلًا. أما النصوص فتكبر كالمعتاد.
 */
@Composable
fun TextStyle.fixedScale(): TextStyle {
    val fs = androidx.compose.ui.platform.LocalDensity.current.fontScale
    return if (fs <= 1f) this else copy(fontSize = fontSize / fs, lineHeight = lineHeight / fs)
}

/** الرقم العملاق، يتبدّل بحركة رأسية ناعمة عند تغيّره. */
@Composable
fun GiantNumber(value: Int, modifier: Modifier = Modifier, style: TextStyle = WirdType.giant, color: Color = Color.Unspecified) {
    val c = Wird.colors
    val reduced = Wird.reducedMotion
    AnimatedContent(
        targetState = value,
        transitionSpec = {
            if (reduced) {
                fadeIn(motion(true)) togetherWith fadeOut(motion(true))
            } else {
                val up = targetState > initialState
                (slideInVertically(motion(false, 420)) { if (up) it / 3 else -it / 3 } + fadeIn(motion(false, 300))) togetherWith
                    (slideOutVertically(motion(false, 300)) { if (up) -it / 3 else it / 3 } + fadeOut(motion(false, 200)))
            }
        },
        modifier = modifier.padding(horizontal = 14.dp),
        label = "giant",
    ) { v ->
        Text(
            text = v.toString(),
            style = style.fixedScale(),
            color = if (color != Color.Unspecified) color else c.ink,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** عنوان قسم بخط سميك تحته. */
@Composable
fun SectionHeader(title: String, trailing: String? = null, modifier: Modifier = Modifier, numeric: Boolean = false) {
    val c = Wird.colors
    Column(modifier.padding(horizontal = Gutter)) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = 32.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(title, style = WirdType.section, color = c.ink)
            if (trailing != null) {
                Text(
                    trailing,
                    style = if (numeric) WirdType.label.copy(fontFamily = app.wird.ui.theme.Alexandria) else WirdType.small,
                    color = c.muted,
                )
            }
        }
        Hairline(thick = true)
    }
}

data class Stat(val value: String, val label: String, val accent: Boolean = false)

/** صف إحصاءات بخطوط فاصلة رفيعة، بلا بطاقات. */
@Composable
fun StatsRow(stats: List<Stat>, modifier: Modifier = Modifier, topRule: Boolean = true) {
    val c = Wird.colors
    Column(modifier.padding(horizontal = Gutter)) {
        if (topRule) Hairline(thick = true)
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            stats.forEachIndexed { i, s ->
                if (i > 0) VRule()
                Column(
                    Modifier
                        .weight(1f)
                        .padding(top = 14.dp, bottom = 12.dp)
                        .padding(start = if (i > 0) 12.dp else 0.dp, end = 6.dp),
                ) {
                    Text(s.value, style = WirdType.stat, color = if (s.accent) c.accent else c.ink, maxLines = 1)
                    Spacer(Modifier.height(6.dp))
                    Text(s.label, style = WirdType.small, color = c.muted)
                }
            }
        }
        Hairline()
    }
}

/** مربع الإنجاز: يمتلئ بالحبر وتظهر علامة برتقالية. */
@Composable
fun CheckSquare(checked: Boolean, modifier: Modifier = Modifier, size: Dp = 26.dp, onDark: Boolean = false) {
    val c = Wird.colors
    val reduced = Wird.reducedMotion
    val frame = if (onDark) c.nightInk else c.ink
    val fill by animateColorAsState(
        if (checked) (if (onDark) c.accent else c.ink) else Color.Transparent,
        motion(reduced, 220), label = "fill",
    )
    val markScale by animateFloatAsState(
        if (checked) 1f else 0f,
        if (reduced) motion(true) else spring(dampingRatio = 0.45f, stiffness = 700f),
        label = "mark",
    )
    Box(
        modifier
            .size(size)
            .background(fill)
            .border(1.5.dp, if (checked && onDark) c.accent else frame),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "✓",
            modifier = Modifier.graphicsLayer { scaleX = markScale; scaleY = markScale; alpha = markScale },
            color = if (onDark) c.onAccent else c.accent,
            style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold),
        )
    }
}

/** زر الحبر الأساسي. */
@Composable
fun InkButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = Wird.colors
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .background(c.ink)
            .press(haptic = true, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = WirdType.body.copy(fontWeight = FontWeight.SemiBold, fontSize = 16.sp), color = c.paper)
    }
}

/** زر بإطار رفيع. */
@Composable
fun LineButton(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    minHeight: Dp = 44.dp,
    onClick: () -> Unit,
) {
    val c = Wird.colors
    val ink = if (color != Color.Unspecified) color else c.ink
    Box(
        modifier
            .heightIn(min = minHeight)
            .border(1.5.dp, ink)
            .press(onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = WirdType.label, color = ink, textAlign = TextAlign.Center)
    }
}

/** زر الدعوة الكبير: نص على اليمين وسهم برتقالي على اليسار. */
@Composable
fun CallToAction(title: String, subtitle: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = Wird.colors
    Row(
        modifier
            .padding(horizontal = Gutter)
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .background(c.ink)
            .press(haptic = true, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = WirdType.body.copy(fontWeight = FontWeight.SemiBold, fontSize = 16.sp), color = c.paper)
            Text(subtitle, style = WirdType.small, color = c.paper.copy(alpha = 0.65f))
        }
        Text("←", style = WirdType.statSmall.copy(fontSize = 28.sp), color = c.accent)
    }
}

/** مفتاح تحريري: مستطيل بإطار ومربع ينزلق، ويمتلئ بالبرتقالي عند التفعيل. */
@Composable
fun EditorialSwitch(checked: Boolean, modifier: Modifier = Modifier) {
    val c = Wird.colors
    val reduced = Wird.reducedMotion
    val knob by animateDpAsState(if (checked) 20.dp else 0.dp, motion(reduced, 260), label = "knob")
    val bg by animateColorAsState(if (checked) c.accent else Color.Transparent, motion(reduced, 220), label = "bg")
    Box(
        modifier
            .size(width = 46.dp, height = 26.dp)
            .background(bg)
            .border(1.5.dp, c.ink)
            .padding(3.dp),
    ) {
        // في الواجهة RTL تبدأ الإزاحة من اليمين، فيتحرك المربع نحو اليسار عند التفعيل
        Box(
            Modifier
                .offset(x = knob)
                .size(20.dp)
                .background(c.ink),
        )
    }
}

/** صف قائمة عام بخط سفلي رفيع. */
@Composable
fun ListRow(
    modifier: Modifier = Modifier,
    minHeight: Dp = 60.dp,
    onClick: (() -> Unit)? = null,
    role: Role = Role.Button,
    content: @Composable RowScope.() -> Unit,
) {
    Column(modifier.padding(horizontal = Gutter)) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = minHeight)
                .then(if (onClick != null) Modifier.press(role = role, haptic = true, onClick = onClick) else Modifier)
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            content = content,
        )
        Hairline()
    }
}

/** نص مع خط برتقالي يشطبه عند الإنجاز. */
@Composable
fun StrikeText(text: String, done: Boolean, style: TextStyle, modifier: Modifier = Modifier) {
    val c = Wird.colors
    val reduced = Wird.reducedMotion
    val progress by animateFloatAsState(if (done) 1f else 0f, motion(reduced, 420), label = "strike")
    val color by animateColorAsState(if (done) c.muted else c.ink, motion(reduced, 260), label = "strikeColor")
    Text(
        text,
        style = style.copy(textDecoration = TextDecoration.None),
        color = color,
        modifier = modifier.drawBehind {
            if (progress > 0f) {
                val y = size.height * 0.56f
                // يبدأ الشطب من اليمين مع اتجاه القراءة
                drawLine(
                    color = c.accent,
                    start = Offset(size.width, y),
                    end = Offset(size.width * (1f - progress), y),
                    strokeWidth = 2.dp.toPx(),
                )
            }
        },
    )
}

/** اقتباس بخط أميري، ومصدره تحته. */
@Composable
fun Quote(text: String, source: String? = null, modifier: Modifier = Modifier, color: Color = Color.Unspecified) {
    val c = Wird.colors
    Column(modifier.padding(horizontal = Gutter)) {
        Text(text, style = WirdType.quran, color = if (color != Color.Unspecified) color else c.ink)
        if (source != null) {
            Spacer(Modifier.height(2.dp))
            Text(source, style = WirdType.small, color = c.muted)
        }
    }
}

/** ملاحظة صغيرة بلون خافت. */
@Composable
fun Note(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = WirdType.note,
        color = Wird.colors.muted,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Gutter, vertical = 10.dp),
    )
}
