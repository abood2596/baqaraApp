package app.wird.ui.screens

import android.app.Activity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import app.wird.ui.components.Gutter
import app.wird.ui.components.fixedScale
import app.wird.ui.components.Hairline
import app.wird.ui.components.LineButton
import app.wird.ui.components.press
import app.wird.ui.theme.Amiri
import app.wird.ui.theme.Wird
import app.wird.ui.theme.WirdType
import app.wird.ui.theme.motion

private enum class ShieldMode(val title: String) { URGE("راودتني فكرة"), FELL("وقعتُ في زلّة") }

private val FLOWS = mapOf(
    ShieldMode.URGE to listOf(
        "انهض من مكانك الآن" to "لا تحاور الفكرة ولا تنتظر. غيّر مكانك، واخرج من الغرفة إن كان الهاتف معك.",
        "توضّأ" to "الماء البارد يكسر هذه الحالة، فتمهّل في وضوئك.",
        "اقرأ صفحة من البقرة" to "افتح المصحف من حيث توقفت، فكل صفحة تُضاف إلى ختمتك.",
    ),
    ShieldMode.FELL to listOf(
        "استغفر الله وتُب إليه" to "الزلّة ليست نهاية الطريق، فعُد إلى ربك الآن لا غدًا.",
        "اغتسل وتوضّأ" to "تطهّر وابدأ صفحة جديدة في الساعة نفسها.",
        "أكمل وردك اليوم" to "لا تترك سورة البقرة، فالشيطان يريد أن تهجر القرآن بحجة أنك لا تستحقه.",
    ),
)

/** الدرع: شاشة برتقالية كاملة للحظات الصعبة. */
@Composable
fun ShieldScreen(onClose: () -> Unit, onLighten: (() -> Unit)? = null, onDua: (() -> Unit)? = null) {
    val c = Wird.colors
    val ink = c.onAccent
    var mode by rememberSaveable { mutableStateOf(ShieldMode.URGE) }
    var step by rememberSaveable { mutableIntStateOf(0) }
    val steps = FLOWS.getValue(mode)
    LightStatusBar()

    Box(
        Modifier
            .fillMaxSize()
            .background(c.accent)
            // يحجب اللمس عمّا تحته
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Gutter)
                .padding(top = 14.dp, bottom = 24.dp)
                .windowInsetsPadding(WindowInsets.navigationBars),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("الدرع", style = WirdType.small.copy(fontWeight = FontWeight.SemiBold), color = ink, modifier = Modifier.weight(1f))
                LineButton("إغلاق", color = ink, onClick = onClose)
            }

            Text("قِف.", style = WirdType.shout.fixedScale(), color = ink, modifier = Modifier.semantics { heading() })

            Breath()

            Column {
                Row(Modifier.fillMaxWidth()) {
                    ShieldMode.entries.forEach { m ->
                        val on = m == mode
                        Column(
                            Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .semantics { selected = on }
                                .press(role = Role.Tab, haptic = true) {
                                    mode = m
                                    step = 0
                                },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom,
                        ) {
                            Text(
                                m.title,
                                style = WirdType.body.copy(fontWeight = if (on) FontWeight.Bold else FontWeight.Medium),
                                color = ink.copy(alpha = if (on) 1f else 0.65f),
                            )
                            Spacer(Modifier.height(10.dp))
                            Spacer(
                                Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .background(if (on) ink else ink.copy(alpha = 0f)),
                            )
                        }
                    }
                }
                Hairline(thick = true, color = ink)
            }

            val reduced = Wird.reducedMotion
            AnimatedContent(
                targetState = mode to step,
                transitionSpec = {
                    if (reduced) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else {
                        (slideInHorizontally(motion(false, 380)) { -it / 5 } + fadeIn(motion(false, 300))) togetherWith
                            (slideOutHorizontally(motion(false, 260)) { it / 8 } + fadeOut(motion(false, 160)))
                    }
                },
                label = "step",
            ) { (m, s) ->
                val (title, body) = FLOWS.getValue(m)[s]
                Row(Modifier.fillMaxWidth().heightIn(min = 120.dp)) {
                    Text(
                        (s + 1).toString(),
                        style = WirdType.stat.copy(fontSize = 60.sp, lineHeight = 60.sp, fontWeight = FontWeight.Black),
                        color = ink,
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(title, style = WirdType.title.copy(fontSize = 21.sp, lineHeight = 30.sp), color = ink)
                        Spacer(Modifier.height(6.dp))
                        Text(body, style = WirdType.bodyRegular.copy(fontSize = 15.sp, lineHeight = 27.sp), color = ink)
                    }
                }
            }

            // مؤشر الخطوات
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                steps.indices.forEach { i ->
                    Box(
                        Modifier
                            .size(width = if (i == step) 22.dp else 8.dp, height = 4.dp)
                            .background(ink.copy(alpha = if (i <= step) 1f else 0.3f)),
                    )
                }
            }

            // في آخر خطوة: تخفيف عهد اليوم إلى الحد الأدنى، أو أدعية الضيق
            if (step == steps.lastIndex && (onLighten != null || onDua != null)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (onLighten != null) {
                        Box(Modifier.weight(1f)) { LineButton("خفّف عن نفسك اليوم", color = ink, onClick = onLighten) }
                    }
                    if (onDua != null) {
                        Box(Modifier.weight(1f)) { LineButton("دعاء للضيق", color = ink, onClick = onDua) }
                    }
                }
            }

            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 58.dp)
                    .background(ink)
                    .press(haptic = true) {
                        if (step < steps.lastIndex) step++ else onClose()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (step < steps.lastIndex) "فعلتُ ذلك، التالي" else "العودة إلى يومي",
                    style = WirdType.body.copy(fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
                    color = c.accent,
                )
            }

            Text(
                "﴿قُلْ يَا عِبَادِيَ الَّذِينَ أَسْرَفُوا عَلَىٰ أَنفُسِهِمْ لَا تَقْنَطُوا مِن رَّحْمَةِ اللَّهِ﴾",
                style = WirdType.quran.copy(fontFamily = Amiri, fontSize = 22.sp, lineHeight = 40.sp),
                color = ink,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            )
        }
    }
}

/** دائرة التنفّس: أربع ثوانٍ شهيق وأربع زفير. */
@Composable
private fun Breath() {
    val c = Wird.colors
    val ink = c.onAccent
    val reduced = Wird.reducedMotion
    val scale: Float
    val inhaling: Boolean
    if (reduced) {
        scale = 0.8f
        inhaling = true
    } else {
        val t = rememberInfiniteTransition(label = "breath")
        // دورة من ثماني ثوانٍ: النصف الأول شهيق، والثاني زفير
        val p by t.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(8000, easing = LinearEasing), RepeatMode.Restart),
            label = "phase",
        )
        inhaling = p < 0.5f
        val half = if (inhaling) p * 2f else (p - 0.5f) * 2f
        val eased = FastOutSlowInEasing.transform(half)
        scale = if (inhaling) 0.55f + 0.45f * eased else 1f - 0.45f * eased
    }
    Box(
        Modifier
            .fillMaxWidth()
            .height(180.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(170.dp)) {
            val r = size.minDimension / 2f
            drawCircle(ink.copy(alpha = 0.18f), radius = r * scale)
            drawCircle(ink, radius = r * scale, style = Stroke(2.dp.toPx()))
            drawCircle(ink.copy(alpha = 0.35f), radius = r, style = Stroke(1.dp.toPx()))
        }
        Text(
            if (reduced) "تنفّس ببطء" else if (inhaling) "شهيق" else "زفير",
            style = WirdType.label.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
            color = ink,
        )
    }
}

/** أيقونات شريط الحالة داكنة فوق البرتقالي في الوضعين، وتعود كما كانت عند الإغلاق. */
@Composable
private fun LightStatusBar() {
    val view = LocalView.current
    if (view.isInEditMode) return
    DisposableEffect(view) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val before = controller?.isAppearanceLightStatusBars
        controller?.isAppearanceLightStatusBars = true
        onDispose { if (before != null) controller.isAppearanceLightStatusBars = before }
    }
}
