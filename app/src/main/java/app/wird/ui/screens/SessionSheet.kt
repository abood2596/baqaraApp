package app.wird.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.wird.domain.Fmt
import app.wird.domain.Mushaf
import app.wird.domain.ReadWindow
import app.wird.ui.WirdState
import app.wird.ui.components.CheckSquare
import app.wird.ui.components.Gutter
import app.wird.ui.components.fixedScale
import app.wird.ui.components.Hairline
import app.wird.ui.components.glass
import app.wird.ui.components.nightGlass
import app.wird.ui.components.press
import app.wird.ui.theme.Alexandria
import app.wird.ui.theme.Wird
import app.wird.ui.theme.WirdType
import app.wird.ui.theme.motion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * لوحة الجلسة: تُسجَّل قراءة البقرة ثم تُكمل الختمة من الصفحة التالية لآخر صفحة.
 * كل جلسة تبدأ من حيث انتهت السابقة.
 */
@Composable
fun SessionSheet(
    visible: Boolean,
    state: WirdState,
    initialWindow: ReadWindow,
    onDismiss: () -> Unit,
    onSave: (ReadWindow, Boolean, Int) -> Unit,
) {
    val c = Wird.colors
    val reduced = Wird.reducedMotion

    AnimatedVisibility(
        visible = visible,
        enter = if (reduced) EnterTransition.None else fadeIn(motion(false, 240)),
        exit = if (reduced) ExitTransition.None else fadeOut(motion(false, 240)),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (c.isDark) 0.45f else 0.28f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Box(
                Modifier.animateEnterExit(
                    enter = if (reduced) EnterTransition.None else slideInVertically(motion(false, 420)) { it },
                    exit = if (reduced) ExitTransition.None else slideOutVertically(motion(false, 300)) { it },
                ),
            ) {
                SheetBody(state, initialWindow, onDismiss, onSave)
            }
        }
    }
}

@Composable
private fun SheetBody(
    state: WirdState,
    initialWindow: ReadWindow,
    onDismiss: () -> Unit,
    onSave: (ReadWindow, Boolean, Int) -> Unit,
) {
    val c = Wird.colors
    val ink = c.nightInk
    val last = state.last
    var window by rememberSaveable { mutableStateOf(initialWindow) }
    // البقرة مختارة تلقائيًا فقط إن لم تُقرأ اليوم بعد، وفي الوقت الذي اعتاد قراءتها فيه،
    // حتى لا تُحسب مع جلسة للختمة وحدها سهوًا
    val lastBaqaraSlot = state.sessions.lastOrNull { it.baqara }?.slot
    var withBaqara by rememberSaveable {
        mutableStateOf(state.day.baqara == 0 && (lastBaqaraSlot == null || lastBaqaraSlot == initialWindow.ordinal))
    }
    // يمنع حفظ الجلسة مرتين إن ضُغط الزر ثانية أثناء انغلاق اللوحة
    var saving by remember { mutableStateOf(false) }
    // المقدار المقترح = حجم آخر جلسة ختمة، أو 7 صفحات في البداية
    val usual = state.sessions.lastOrNull { it.pages > 0 }?.pages?.coerceIn(1, 40) ?: 7
    var to by rememberSaveable { mutableIntStateOf(minOf(Mushaf.TOTAL, last + usual)) }
    val n = to - last

    Column(
        Modifier
            .fillMaxWidth()
            .widthIn(max = 640.dp)
            // يمنع وصول اللمس إلى الستار خلف اللوحة
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
            .glass(nightGlass(c), c.night)
            .semantics { contentDescription = "جلسة جديدة" },
    ) {
        Hairline(color = Color.White.copy(alpha = 0.14f))
        Column(
            Modifier
                .padding(horizontal = Gutter)
                .padding(top = 18.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // مقبض صغير يوحي بأن اللوحة تنزلق
            Box(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .size(width = 36.dp, height = 3.dp)
                    .background(ink.copy(alpha = 0.3f)),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("جلسة جديدة", style = WirdType.small, color = ink.copy(alpha = 0.7f))
                Text(window.title, style = WirdType.small, color = ink.copy(alpha = 0.7f))
            }

            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ReadWindow.entries.forEach { w ->
                    val on = w == window
                    val bg by animateColorAsState(if (on) ink else Color.Transparent, motion(Wird.reducedMotion, 200), label = "w")
                    Box(
                        Modifier
                            .heightIn(min = 40.dp)
                            .background(bg)
                            .border(1.dp, if (on) ink else c.nightLine)
                            .press(haptic = true) { window = w }
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(w.short, style = WirdType.label, color = if (on) c.night else ink)
                    }
                }
            }

            Column {
                Hairline(color = c.nightLine)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 60.dp)
                        .semantics { stateDescription = if (withBaqara) "مختار" else "غير مختار" }
                        .press(role = Role.Checkbox, haptic = true) { withBaqara = !withBaqara },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("قرأتُ سورة البقرة كاملة", style = WirdType.body.copy(fontWeight = FontWeight.SemiBold, fontSize = 16.sp), color = ink)
                        Text(
                            "تُضاف مرة إلى عدّاد اليوم، ${Mushaf.BAQARA} صفحة" +
                                if (state.day.baqara > 0) " · قرأتها اليوم ${state.day.baqara} ${Fmt.times(state.day.baqara)}" else "",
                            style = WirdType.small,
                            color = ink.copy(alpha = 0.6f),
                        )
                    }
                    CheckSquare(withBaqara, size = 30.dp, onDark = true)
                }
                Hairline(color = c.nightLine)
            }

            Text(
                if (state.finished) "أتممتَ الختمة، الحمد لله. يمكنك تسجيل قراءة البقرة وحدها." else "ثم أكملتُ الختمة من الصفحة ${state.next} حتى",
                style = WirdType.label,
                color = ink.copy(alpha = 0.7f),
            )

            if (!state.finished) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    StepButton("−", "صفحة أقل", filled = false) { to = (to - 1).coerceAtLeast(last) }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        PageCounter(to)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            if (n > 0) Fmt.pages(n) else "بلا صفحات من الختمة",
                            style = WirdType.small,
                            color = ink.copy(alpha = 0.6f),
                        )
                    }
                    StepButton("+", "صفحة أكثر", filled = true) { to = (to + 1).coerceAtMost(Mushaf.TOTAL) }
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(5, 10, 20).forEach { q ->
                        QuickButton("+$q", Modifier.weight(1f)) { to = (to + q).coerceAtMost(Mushaf.TOTAL) }
                    }
                    QuickButton("نهاية الجزء", Modifier.weight(1.6f)) {
                        to = Mushaf.juzEnd(Mushaf.juzOf(maxOf(to, last) + 1)).coerceAtMost(Mushaf.TOTAL)
                    }
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp)
                        .border(1.dp, c.nightLine)
                        .press(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) { Text("إلغاء", style = WirdType.body, color = ink) }
                Box(
                    Modifier
                        .weight(2f)
                        .heightIn(min = 56.dp)
                        .background(c.accent)
                        .press(haptic = true) {
                            if (!saving) {
                                saving = true
                                onSave(window, withBaqara, to)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("حفظ الجلسة", style = WirdType.body.copy(fontWeight = FontWeight.SemiBold, fontSize = 16.sp), color = c.onAccent)
                }
            }
        }
        Spacer(Modifier.windowInsetsPadding(WindowInsets.navigationBars))
    }
}

@Composable
private fun PageCounter(value: Int) {
    val ink = Wird.colors.nightInk
    val reduced = Wird.reducedMotion
    AnimatedContent(
        targetState = value,
        transitionSpec = {
            if (reduced) {
                EnterTransition.None togetherWith ExitTransition.None
            } else {
                val up = targetState > initialState
                (slideInVertically(motion(false, 220)) { if (up) it / 4 else -it / 4 } + fadeIn(motion(false, 180))) togetherWith
                    (slideOutVertically(motion(false, 180)) { if (up) -it / 4 else it / 4 } + fadeOut(motion(false, 120)))
            }
        },
        label = "to",
    ) { v ->
        Text(v.toString(), style = WirdType.stepper.fixedScale(), color = ink, maxLines = 1)
    }
}

/** زر يتكرر ما دام مضغوطًا، فيسرع تحريك الصفحات. */
@Composable
private fun StepButton(symbol: String, label: String, filled: Boolean, onStep: () -> Unit) {
    val c = Wird.colors
    val ink = c.nightInk
    val step by rememberUpdatedState(onStep)
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    var pressed by remember { mutableStateOf(false) }
    val scale = if (pressed && !Wird.reducedMotion) 0.94f else 1f
    Box(
        Modifier
            .size(60.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .background(if (filled) ink else Color.Transparent)
            .border(1.5.dp, ink)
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
                            var interval = 110L
                            while (true) {
                                step()
                                delay(interval)
                                interval = (interval * 0.9).toLong().coerceAtLeast(35L)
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
        Text(symbol, style = WirdType.statSmall.copy(fontSize = 26.sp, fontWeight = FontWeight.Normal), color = if (filled) c.night else ink)
    }
}

@Composable
private fun QuickButton(text: String, modifier: Modifier, onClick: () -> Unit) {
    val c = Wird.colors
    Box(
        modifier
            .heightIn(min = 42.dp)
            .border(1.dp, c.nightLine)
            .press(haptic = true, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = WirdType.label.copy(fontFamily = Alexandria), color = c.nightInk)
    }
}
