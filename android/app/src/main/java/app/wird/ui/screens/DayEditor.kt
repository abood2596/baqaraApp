package app.wird.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.wird.data.DayEntity
import app.wird.data.MAX_BAQARA_PER_DAY
import app.wird.domain.DayClock
import app.wird.domain.Fmt
import app.wird.domain.Habit
import app.wird.domain.Mushaf
import app.wird.ui.components.CheckSquare
import app.wird.ui.components.EditorialDialog
import app.wird.ui.components.Hairline
import app.wird.ui.components.RepeatButton
import app.wird.ui.components.fixedScale
import app.wird.ui.components.press
import app.wird.ui.theme.Wird
import app.wird.ui.theme.WirdType
import java.time.LocalDate

/**
 * تعديل يوم كامل: عدد مرات قراءة البقرة والعبادات. يتيح تسجيل أيام سابقة
 * (مثل أسبوع كان مكتوبًا في دفتر) دون المرور بلوحة الجلسة.
 */
@Composable
fun DayEditor(
    date: LocalDate,
    isToday: Boolean,
    day: DayEntity?,
    onDismiss: () -> Unit,
    onSave: (baqara: Int, habits: Set<Habit>) -> Unit,
) {
    val c = Wird.colors
    val friday = DayClock.isFriday(date)
    var baqara by remember { mutableIntStateOf(day?.baqara ?: 0) }
    var habits by remember { mutableStateOf(Habit.entries.filter { day?.has(it) == true }.toSet()) }

    EditorialDialog(
        title = (if (isToday) "اليوم · " else "") + Fmt.date(date),
        onDismiss = onDismiss,
        onConfirm = { onSave(baqara, habits) },
    ) {
        Column(
            Modifier
                .heightIn(max = 470.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Text("كم مرة قرأت سورة البقرة كاملة؟", style = WirdType.body, color = c.ink)
            Spacer(Modifier.height(12.dp))
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    RepeatButton("−", "مرة أقل") { baqara = (baqara - 1).coerceAtLeast(0) }
                    Text(
                        baqara.toString(),
                        style = WirdType.stepper.fixedScale(),
                        color = if (baqara > 0) c.ink else c.muted,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier
                            .weight(1f)
                            .semantics { contentDescription = "قراءات البقرة: $baqara" },
                    )
                    RepeatButton("+", "مرة أكثر") { baqara = (baqara + 1).coerceAtMost(MAX_BAQARA_PER_DAY) }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                if (baqara == 0) "لم تُقرأ في هذا اليوم" else "${baqara * Mushaf.BAQARA} صفحة",
                style = WirdType.small,
                color = c.muted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(18.dp))
            Hairline(thick = true)
            Habit.entries.filter { it != Habit.KAHF || friday }.forEach { h ->
                val on = h in habits
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .semantics { stateDescription = if (on) "تمّ" else "لم يتم" }
                        .press(role = Role.Checkbox, haptic = true) { habits = if (on) habits - h else habits + h },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(h.title, style = WirdType.body, color = c.ink, modifier = Modifier.weight(1f))
                    CheckSquare(on)
                }
                Hairline()
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "صفحات الختمة تُسجَّل من «سجّل جلسة قراءة» لأنها تكمل من آخر صفحة.",
                style = WirdType.note,
                color = c.muted,
            )
        }
    }
}
