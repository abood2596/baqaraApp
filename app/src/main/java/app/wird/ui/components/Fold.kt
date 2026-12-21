package app.wird.ui.components

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import app.wird.ui.theme.Alexandria
import app.wird.ui.theme.Wird
import app.wird.ui.theme.WirdType
import app.wird.ui.theme.motion

/** يتذكّر أي الأقسام طويتها، على جهازك. */
object FoldPrefs {
    private const val FILE = "wird_ui"
    private fun key(id: String) = "fold_$id"

    fun isOpen(context: Context, id: String, default: Boolean = true): Boolean =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(key(id), default)

    fun save(context: Context, id: String, open: Boolean) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(key(id), open).apply()
    }
}

/** حالة قسم قابل للطي، مفتوح افتراضيًا ومحفوظ بين المرات. */
@Composable
fun rememberFold(id: String, default: Boolean = true): MutableState<Boolean> {
    val ctx = LocalContext.current
    val state = remember(id) { mutableStateOf(FoldPrefs.isOpen(ctx, id, default)) }
    return remember(id) {
        object : MutableState<Boolean> by state {
            override var value: Boolean
                get() = state.value
                set(v) {
                    state.value = v
                    FoldPrefs.save(ctx, id, v)
                }
        }
    }
}

/** عنوان قسم رئيسي يُطوى ويُفتح بلمسة، بسهم صغير بجانب العدد. */
@Composable
fun FoldHeader(
    title: String,
    trailing: String?,
    open: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    numeric: Boolean = true,
) {
    val c = Wird.colors
    val turn by animateFloatAsState(if (open) 0f else 90f, motion(Wird.reducedMotion, 220), label = "fold")
    Column(
        modifier
            .padding(horizontal = Gutter)
            .press(haptic = true, role = Role.Button, label = title) { onToggle() }
            .semantics { stateDescription = if (open) "مفتوح" else "مطوي" },
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = 32.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(title, style = WirdType.section, color = c.ink, modifier = Modifier.weight(1f))
            if (trailing != null) {
                Text(
                    trailing,
                    style = if (numeric) WirdType.label.copy(fontFamily = Alexandria) else WirdType.small,
                    color = c.muted,
                )
            }
            // السهم يشير للأسفل مفتوحًا، ولليسار (اتجاه القراءة) مطويًا
            Canvas(
                Modifier
                    .padding(bottom = 4.dp)
                    .size(18.dp)
                    .rotate(turn),
            ) {
                val w = size.width
                val p = Path().apply {
                    moveTo(w * 0.2f, w * 0.38f)
                    lineTo(w * 0.5f, w * 0.68f)
                    lineTo(w * 0.8f, w * 0.38f)
                }
                drawPath(p, c.accent, style = Stroke(2.dp.toPx(), cap = StrokeCap.Square))
            }
        }
        Hairline(thick = true)
    }
}

/** محتوى القسم القابل للطي، يظهر ويختفي بحركة هادئة. */
@Composable
fun FoldBody(open: Boolean, content: @Composable ColumnScope.() -> Unit) {
    val reduced = Wird.reducedMotion
    AnimatedVisibility(
        visible = open,
        enter = if (reduced) fadeIn(motion(true)) else expandVertically(motion(false, 280)) + fadeIn(motion(false, 220)),
        exit = if (reduced) fadeOut(motion(true)) else shrinkVertically(motion(false, 240)) + fadeOut(motion(false, 160)),
    ) {
        Column(Modifier.fillMaxWidth(), content = content)
    }
}
