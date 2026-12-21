package app.wird.ui.screens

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

// إعدادات نظام الاستغفار.

@Composable
internal fun SettingsPage(state: WirdState, vm: WirdActions, onClose: () -> Unit) {
    val c = Wird.colors
    val s = state.isgSettings
    var edit by remember { mutableStateOf<String?>(null) }
    Page("إعدادات الاستغفار", onClose) {
        SectionHeader("الأهداف")
        ValueRow("الهدف اليومي", Istighfar.num(s.goal)) { edit = "goal" }
        ValueRow("مدة المشروع", "${s.days} يوم") { edit = "days" }
        ValueRow("الهدف التراكمي", Istighfar.num(s.target)) { edit = "target" }
        Note("تغيير الهدف لا يمسّ الأيام السابقة ولا الإجمالي. هدف اليوم يتبع الجديد.")

        SectionHeader("توزيع الجلسات", "${Istighfar.num(s.planTotal)} من ${Istighfar.num(s.goal)}")
        Istighfar.SLOTS.forEachIndexed { i, name -> ValueRow(name, Istighfar.num(s.slots[i])) { edit = "slot$i" } }
        Row(Modifier.padding(horizontal = Gutter, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LineButton("وزّع الهدف على الجلسات", Modifier.weight(1f)) {
                vm.isgSettings(s.copy(plan = Istighfar.scalePlan(s.slots, s.goal)))
            }
        }
        Note("أسماء الجلسات اقتراحات للتنظيم، وليست أوقاتًا مخصوصة. يمكنك ترك الجلسات واستعمال العدّاد الحر.")

        SectionHeader("الصيغة")
        Istighfar.FORMS.forEach { f ->
            Column(Modifier.padding(horizontal = Gutter)) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .press(role = Role.RadioButton, haptic = true, label = f) { vm.isgSettings(s.copy(form = f)) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(f, style = WirdType.quran.copy(fontSize = 20.sp, lineHeight = 34.sp), color = c.ink, modifier = Modifier.weight(1f))
                    CheckSquare(s.form == f, size = 22.dp)
                }
                Hairline()
            }
        }
        Note("العدّاد لصيغة واحدة تختارها. الصيغ الأخرى في تبويب الذكر لها عدّها الخاص ولا تُخلط بهذا العدّاد.")

        SectionHeader("التذكير")
        val ctx = androidx.compose.ui.platform.LocalContext.current
        val askNotify = androidx.activity.compose.rememberLauncherForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
        ) { granted ->
            vm.isgSettings(state.isgSettings.copy(remind = true))
            if (!granted) vm.toast("فعّل الإشعارات للتطبيق من إعدادات الجهاز حتى يصلك التذكير")
        }
        ToggleRow("ذكّرني بكل جلسة لم تكتمل", s.remind) { on ->
            if (on && !app.wird.notify.Reminders.canNotify(ctx) &&
                android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU
            ) {
                askNotify.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            } else {
                vm.isgSettings(s.copy(remind = on))
            }
        }
        Note("بعد بداية وقت الجلسة بعشر دقائق، من مواقيت صلاتك، وفقط إن لم تكملها. تذكير واحد في كل مرة.")

        SectionHeader("اللمس")
        ToggleRow("اهتزاز خفيف مع كل استغفار", s.haptic) { vm.isgSettings(s.copy(haptic = it)) }
        ToggleRow("صوت لمسة خفيف", s.sound) { vm.isgSettings(s.copy(sound = it)) }
        Note("الصوت يتبع إعداد «أصوات اللمس» في هاتفك.")

        SectionHeader("المشروع")
        ValueRow(
            "بداية المشروع",
            state.isgStart?.let { Fmt.date(it) } ?: "مع أول استغفار",
        ) { edit = "start" }
    }

    when (val e = edit) {
        null -> Unit
        "start" -> EditorialDialog(
            "ابدأ المشروع من اليوم",
            onDismiss = { edit = null },
            onConfirm = {
                vm.isgSettings(s.copy(start = state.todayKey))
                edit = null
            },
            confirmText = "ابدأ من اليوم",
        ) {
            Text(
                "يصير اليوم هو اليوم الأول. السجل والإجمالي يبقيان كما هما ولا يُحذف شيء.",
                style = WirdType.bodyRegular,
                color = c.ink,
            )
        }
        else -> {
            val (title, initial, max) = when {
                e == "goal" -> Triple("الهدف اليومي", s.goal, Istighfar.MAX_DAY)
                e == "days" -> Triple("مدة المشروع بالأيام", s.days, 3_650)
                e == "target" -> Triple("الهدف التراكمي", s.target, 100_000_000)
                else -> {
                    val i = e.removePrefix("slot").toIntOrNull() ?: 0
                    Triple(Istighfar.SLOTS.getOrElse(i) { "" }, s.slots.getOrElse(i) { 0 }, Istighfar.MAX_DAY)
                }
            }
            NumberDialog(title, initial, max, if (e.startsWith("slot")) "صفر يعني تخطي هذه الجلسة." else "عدد تختاره أنت، ويمكن تغييره متى شئت.", { edit = null }) { v ->
                val n = if (e.startsWith("slot")) v else v.coerceAtLeast(1)
                vm.isgSettings(
                    when {
                        e == "goal" -> s.copy(goal = n)
                        e == "days" -> s.copy(days = n)
                        e == "target" -> s.copy(target = n)
                        else -> {
                            val i = e.removePrefix("slot").toIntOrNull() ?: 0
                            s.copy(plan = s.slots.toMutableList().also { it[i] = n })
                        }
                    },
                )
                edit = null
            }
        }
    }
}
