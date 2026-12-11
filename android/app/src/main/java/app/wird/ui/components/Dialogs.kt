package app.wird.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import app.wird.domain.Fmt
import app.wird.ui.theme.Wird
import app.wird.ui.theme.WirdType
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** إطار الحوار: ورق، خط سميك في الأعلى، وزرّا إلغاء وحفظ. */
@Composable
fun EditorialDialog(
    title: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    confirmText: String = "حفظ",
    content: @Composable () -> Unit,
) {
    val c = Wird.colors
    Dialog(onDismissRequest = onDismiss) {
        // الحوار نافذة مستقلة، فنعيد ضبط الاتجاه فيها
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Column(
                Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .background(c.paper)
                    .padding(horizontal = 20.dp, vertical = 20.dp),
            ) {
                Text(title, style = WirdType.section, color = c.ink)
                Spacer(Modifier.height(8.dp))
                Hairline(thick = true)
                Spacer(Modifier.height(18.dp))
                content()
                Spacer(Modifier.height(22.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LineButton("إلغاء", Modifier.weight(1f), minHeight = 52.dp, onClick = onDismiss)
                    Box(
                        Modifier
                            .weight(2f)
                            .heightIn(min = 52.dp)
                            .background(c.ink)
                            .press(haptic = true, onClick = onConfirm),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(confirmText, style = WirdType.body.copy(fontWeight = FontWeight.SemiBold), color = c.paper)
                    }
                }
            }
        }
    }
}

/** حوار تأكيد بسيط. */
@Composable
fun ConfirmDialog(title: String, message: String, confirmText: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    EditorialDialog(title, onDismiss, onConfirm, confirmText) {
        Text(message, style = WirdType.bodyRegular, color = Wird.colors.ink)
    }
}

/** زر يتكرر ما دام مضغوطًا. */
@Composable
fun RepeatButton(symbol: String, label: String, modifier: Modifier = Modifier, onStep: () -> Unit) {
    val c = Wird.colors
    val step by rememberUpdatedState(onStep)
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    var pressed by remember { mutableStateOf(false) }
    val scale = if (pressed && !Wird.reducedMotion) 0.94f else 1f
    Box(
        modifier
            .size(52.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .border(1.5.dp, c.ink)
            .semantics {
                contentDescription = label
                role = Role.Button
                onClick { step(); true }
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        step()
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val job = scope.launch {
                            delay(420)
                            var interval = 120L
                            while (true) {
                                step()
                                delay(interval)
                                interval = (interval * 0.9).toLong().coerceAtLeast(40L)
                            }
                        }
                        tryAwaitRelease()
                        job.cancel()
                        pressed = false
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(symbol, style = WirdType.statSmall.copy(fontWeight = FontWeight.Normal), color = c.ink)
    }
}

/** محرّر وقت بأرقام غربية: ساعات ودقائق، كل منها بزرّين. */
@Composable
fun TimeDialog(title: String, initial: Int, note: String? = null, onDismiss: () -> Unit, onSave: (Int) -> Unit) {
    val c = Wird.colors
    var h by remember { mutableIntStateOf(initial / 60) }
    var m by remember { mutableIntStateOf(initial % 60) }
    EditorialDialog(title, onDismiss, { onSave(h * 60 + m) }) {
        Text(
            Fmt.pad(h) + ":" + Fmt.pad(m),
            style = WirdType.stepper,
            color = c.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = "الوقت ${Fmt.pad(h)}:${Fmt.pad(m)}" },
        )
        Spacer(Modifier.height(18.dp))
        // الساعة والدقيقة بترتيبها الطبيعي من اليسار إلى اليمين
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                StepperColumn("الساعة", onMinus = { h = (h + 23) % 24 }, onPlus = { h = (h + 1) % 24 })
                StepperColumn("الدقيقة", onMinus = { m = (m + 59) % 60 }, onPlus = { m = (m + 1) % 60 })
            }
        }
        if (note != null) {
            Spacer(Modifier.height(14.dp))
            Text(note, style = WirdType.note, color = c.muted)
        }
    }
}

@Composable
private fun StepperColumn(label: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    val c = Wird.colors
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RepeatButton("−", "$label أقل", onStep = onMinus)
            RepeatButton("+", "$label أكثر", onStep = onPlus)
        }
        Spacer(Modifier.height(6.dp))
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Text(label, style = WirdType.small, color = c.muted)
        }
    }
}

/** يحوّل الأرقام العربية الهندية والفارسية إلى غربية. */
fun String.westernDigits(): String = map { ch ->
    when (ch) {
        in '٠'..'٩' -> '0' + (ch - '٠')
        in '۰'..'۹' -> '0' + (ch - '۰')
        else -> ch
    }
}.joinToString("")

/** محرّر رقم صفحة: حقل كبير بالأرقام الغربية مع زرّين للتعديل. */
@Composable
fun PageDialog(title: String, initial: Int, max: Int, note: String, onDismiss: () -> Unit, onSave: (Int) -> Unit) {
    val c = Wird.colors
    var text by remember { mutableStateOf(TextFieldValue(initial.toString(), TextRange(initial.toString().length))) }
    val value = text.text.westernDigits().filter { it.isDigit() }.take(3).toIntOrNull()
    val valid = value != null && value in 0..max
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    fun set(v: Int) {
        val s = v.coerceIn(0, max).toString()
        text = TextFieldValue(s, TextRange(s.length))
    }
    EditorialDialog(title, onDismiss, { if (valid) onSave(value!!) }) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                RepeatButton("−", "صفحة أقل") { set((value ?: 0) - 1) }
                BasicTextField(
                    value = text,
                    onValueChange = { v ->
                        val clean = v.text.westernDigits().filter { it.isDigit() }.take(3)
                        text = TextFieldValue(clean, TextRange(clean.length))
                    },
                    singleLine = true,
                    textStyle = WirdType.stepper.copy(color = if (valid) c.ink else c.accent, textAlign = TextAlign.Center),
                    cursorBrush = SolidColor(c.accent),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (valid) onSave(value!!) }),
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focus)
                        .semantics { contentDescription = title },
                )
                RepeatButton("+", "صفحة أكثر") { set((value ?: 0) + 1) }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            if (valid) note else "اكتب رقمًا من 0 إلى $max",
            style = WirdType.note.copy(fontSize = 13.sp),
            color = if (valid) c.muted else c.accent,
        )
    }
}
