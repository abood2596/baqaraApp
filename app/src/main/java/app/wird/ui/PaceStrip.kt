package app.wird.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.wird.domain.Istighfar
import app.wird.domain.PacePhase
import app.wird.domain.PaceStop
import app.wird.pace.PaceService
import app.wird.pace.PaceStore
import app.wird.ui.components.Shamsa
import app.wird.ui.components.fixedScale
import app.wird.ui.components.press
import app.wird.ui.screens.INK_FIELD
import app.wird.ui.screens.VELLUM
import app.wird.ui.theme.Wird
import app.wird.ui.theme.WirdType

internal val StripHeight = 58.dp

/**
 * الجلسة القائمة ترافقك في التطبيق كله: عددها حيّ فوق الشريط، وزرّها معها، ولمسها يفتحها.
 * ومن انتهت جلسته ولم يحفظها يراها هنا فلا ينساها.
 */
@Composable
internal fun PaceStrip(onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val s by PaceStore.session.collectAsStateWithLifecycle()
    if (s.phase == PacePhase.IDLE) return
    val ctx = LocalContext.current
    val running = s.phase == PacePhase.RUNNING
    val turn by animateFloatAsState(
        if (Wird.reducedMotion) 0f else (s.count % 240) * 22.5f, spring(dampingRatio = 0.8f, stiffness = 200f), label = "strip",
    )
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier
            .padding(horizontal = 14.dp)
            .widthIn(max = 460.dp)
            .fillMaxWidth()
            .heightIn(min = StripHeight)
            .clip(shape)
            .background(INK_FIELD)
            .border(1.dp, Color(0xFFC9992F), shape)
            .press(haptic = true, label = "جلسة بلا لمس، ${s.count}. افتحها", onClick = onOpen)
            .padding(start = 12.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Shamsa(size = 36.dp, rotation = { turn })
        Column(Modifier.weight(1f)) {
            Text(
                if (s.goal > 0 && s.count <= s.goal) "${Istighfar.num(s.count)} من ${Istighfar.num(s.goal)}" else Istighfar.num(s.count),
                style = WirdType.value.copy(fontSize = 17.sp, fontWeight = FontWeight.ExtraBold).fixedScale(), color = VELLUM, maxLines = 1,
            )
            Text(
                (if (s.goal > 0 && s.count >= s.goal && s.active) "أتممتَ ${Istighfar.num(s.goal)} · " else "") + when {
                    running -> if (s.muted) "تعدّ بصمت" else "تعدّ معك"
                    s.phase == PacePhase.DONE -> if (s.stop == PaceStop.KILLED) "أغلقها الهاتف، راجعها" else "انتهت ولم تُحفظ بعد"
                    else -> "متوقفة"
                },
                style = WirdType.small, color = Color(0xFFCFC6AE), maxLines = 1,
            )
        }
        Box(
            Modifier
                .heightIn(min = 44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (running) Color(0xFF2B433A) else VELLUM)
                .press(haptic = true, label = if (running) "إيقاف" else if (s.active) "متابعة" else "راجعها") {
                    if (running) PaceService.pause(ctx) else if (s.active) PaceService.resume(ctx) else onOpen()
                }
                .padding(horizontal = 18.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                if (running) "إيقاف" else if (s.active) "متابعة" else "راجعها",
                style = WirdType.label.copy(fontWeight = FontWeight.Bold), color = if (running) VELLUM else INK_FIELD,
            )
        }
    }
}
