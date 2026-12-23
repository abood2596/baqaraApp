package app.wird.ui.screens

import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import android.view.SoundEffectConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.wird.domain.Fmt
import app.wird.domain.IsgDay
import app.wird.domain.IsgSettings
import app.wird.domain.Istighfar
import app.wird.domain.SpeedTest
import app.wird.ui.WirdActions
import app.wird.ui.WirdState
import app.wird.ui.components.CheckSquare
import app.wird.ui.components.EditorialDialog
import app.wird.ui.components.FoldBody
import app.wird.ui.components.FoldHeader
import app.wird.ui.components.Gutter
import app.wird.ui.components.rememberFold
import app.wird.ui.components.Hairline
import app.wird.ui.components.InkButton
import app.wird.ui.components.LineButton
import app.wird.ui.components.Note
import app.wird.ui.components.SectionHeader
import app.wird.ui.components.Shamsa
import app.wird.ui.components.ShamsaMark
import app.wird.ui.components.Stat
import app.wird.ui.components.StatsRow
import app.wird.ui.components.fixedScale
import app.wird.ui.components.interlace
import app.wird.ui.components.press
import app.wird.ui.components.westernDigits
import app.wird.ui.theme.Alexandria
import app.wird.ui.theme.Amiri
import app.wird.ui.theme.Wird
import app.wird.ui.theme.WirdType
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalDateTime

// أجزاء مشتركة بين صفحات نظام الاستغفار.

/** شريط تقدّم بالحُمرة على خط رفيع. */
@Composable
internal fun Bar(value: Float, height: androidx.compose.ui.unit.Dp = 4.dp, onDark: Boolean = false) {
    val c = Wird.colors
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(height),
    ) {
        drawRect(if (onDark) Color.White.copy(alpha = 0.2f) else c.line)
        val w = size.width * value.coerceIn(0f, 1f)
        // من اليمين في الواجهة العربية
        drawRect(c.accent, topLeft = Offset(size.width - w, 0f), size = Size(w, size.height))
    }
}

/* ───────────────────────── إطار الصفحات الكاملة ───────────────────────── */

/** يعرض صفحة النظام المطلوبة فوق التطبيق كله. */
@Composable
fun IsgOverlay(route: String, state: WirdState, vm: WirdActions, onClose: () -> Unit, onOpen: (String) -> Unit) {
    BackHandler(onBack = onClose)
    when {
        route.startsWith("counter") -> CounterPage(IsgRoute.slotOf(route), state, vm, onClose) { onOpen(IsgRoute.pace(IsgRoute.slotOf(route))) }
        route.startsWith("pace") -> PacePage(IsgRoute.paceSlotOf(route), state, vm, onClose)
        route == IsgRoute.SPEED -> SpeedPage(state, vm, onClose)
        route == IsgRoute.LOG -> LogPage(state, vm, onClose)
        route == IsgRoute.REPORTS -> ReportsPage(state, onClose)
        route == IsgRoute.SETTINGS -> SettingsPage(state, vm, onClose)
        else -> onClose()
    }
}

@Composable
internal fun Page(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val c = Wird.colors
    Column(
        Modifier
            .fillMaxSize()
            .background(c.paper)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        PageBar(title, onBack)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(bottom = 32.dp),
            content = content,
        )
    }
}

@Composable
internal fun PageBar(title: String, onBack: () -> Unit, onDark: Boolean = false, trailing: @Composable () -> Unit = {}) {
    val c = Wird.colors
    val ink = if (onDark) VELLUM else c.ink
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .height(60.dp)
                .padding(start = 6.dp, end = Gutter),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(48.dp)
                    .press(label = "رجوع", onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Text("→", style = WirdType.value, color = ink)
            }
            ShamsaMark(size = 22.dp)
            Spacer(Modifier.width(8.dp))
            Text(title, style = WirdType.section, color = ink, modifier = Modifier.weight(1f), maxLines = 1)
            trailing()
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(if (onDark) Color(0xFFB8862B).copy(alpha = 0.6f) else c.ink),
        )
    }
}

/* ───────────────────────── المسبحة ───────────────────────── */

@Composable
internal fun DarkButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier
            .heightIn(min = 52.dp)
            .border(1.5.dp, Color(0xFFE8C77A).copy(alpha = if (enabled) 0.7f else 0.25f))
            .press(enabled = enabled, haptic = true, label = text, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = WirdType.label.copy(fontWeight = FontWeight.SemiBold), color = VELLUM.copy(alpha = if (enabled) 1f else 0.4f))
    }
}

/* ───────────────────────── اختبار السرعة ───────────────────────── */

@Composable
internal fun StatusTag(d: IsgDay) {
    val c = Wird.colors
    val on = d.met
    Box(
        Modifier
            .background(if (on) c.ink else Color.Transparent)
            .border(1.dp, if (on) c.ink else c.line)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(d.status, style = WirdType.small.copy(fontWeight = FontWeight.SemiBold), color = if (on) c.paper else c.muted)
    }
}

/** صف أرقام مختصر يتسع لأعداد طويلة دون قصّ. */
@Composable
internal fun IsgStats(items: List<Pair<String, String>>) {
    val c = Wird.colors
    Row(
        Modifier
            .padding(horizontal = Gutter)
            .fillMaxWidth()
            .height(androidx.compose.foundation.layout.IntrinsicSize.Min),
    ) {
        items.forEachIndexed { i, (v, l) ->
            if (i > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(c.line))
            Column(
                Modifier
                    .weight(1f)
                    .padding(top = 14.dp, bottom = 12.dp)
                    .padding(start = if (i > 0) 12.dp else 0.dp, end = 6.dp),
            ) {
                Text(v, style = WirdType.statSmall.copy(fontSize = 24.sp, lineHeight = 28.sp).fixedScale(), color = c.ink, maxLines = 1)
                Spacer(Modifier.height(4.dp))
                Text(l, style = WirdType.small, color = c.muted)
            }
        }
    }
    Hairline(Modifier.padding(horizontal = Gutter))
}

/* ───────────────────────── الإعدادات ───────────────────────── */

@Composable
internal fun ValueRow(label: String, value: String, onClick: () -> Unit) {
    val c = Wird.colors
    Column(Modifier.padding(horizontal = Gutter)) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .press(haptic = true, label = "$label: $value", onClick = onClick),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = WirdType.body, color = c.ink, modifier = Modifier.weight(1f))
            Text(value, style = WirdType.value.copy(fontSize = 17.sp), color = c.ink)
            Spacer(Modifier.width(8.dp))
            Text("←", style = WirdType.label, color = c.accent)
        }
        Hairline()
    }
}

@Composable
internal fun ToggleRow(label: String, on: Boolean, onChange: (Boolean) -> Unit) {
    val c = Wird.colors
    Column(Modifier.padding(horizontal = Gutter)) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .press(role = Role.Switch, haptic = true, label = label) { onChange(!on) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = WirdType.body, color = c.ink, modifier = Modifier.weight(1f))
            CheckSquare(on, size = 22.dp)
        }
        Hairline()
    }
}

/** محرّر عدد كبير بالأرقام الغربية. */
@Composable
internal fun NumberDialog(title: String, initial: Int, max: Int, note: String, onDismiss: () -> Unit, onSave: (Int) -> Unit) {
    val c = Wird.colors
    // الرقم يفتح محدّدًا كله، فتكتب فوقه مباشرة (كان المؤشر قبل الصفر فيصير 175 → 1750)
    var field by remember { mutableStateOf(TextFieldValue(initial.toString(), TextRange(0, initial.toString().length))) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val text = field.text
    val value = text.westernDigits().filter { it.isDigit() }.take(9).toIntOrNull()
    val valid = value != null && value in 0..max
    EditorialDialog(title, onDismiss, { if (valid) onSave(value!!) }) {
        BasicTextField(
            value = field,
            onValueChange = { v ->
                val clean = v.text.westernDigits().filter { it.isDigit() }.take(9)
                field = if (clean == v.text) v else TextFieldValue(clean, TextRange(clean.length))
            },
            singleLine = true,
            textStyle = WirdType.stat.copy(color = if (valid) c.ink else c.accent, textAlign = TextAlign.Center),
            cursorBrush = SolidColor(c.accent),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, c.line)
                .padding(vertical = 14.dp)
                .focusRequester(focus)
                .semantics { contentDescription = title },
        )
        Spacer(Modifier.height(10.dp))
        Text(if (valid) note else "اكتب رقمًا من 0 إلى ${Istighfar.num(max)}", style = WirdType.note, color = if (valid) c.muted else c.accent)
    }
}
