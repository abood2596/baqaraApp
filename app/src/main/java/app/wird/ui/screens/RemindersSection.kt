package app.wird.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.wird.data.SettingsEntity
import app.wird.domain.Fmt
import app.wird.notify.Reminder
import app.wird.notify.Reminders
import app.wird.ui.WirdActions
import app.wird.ui.components.EditorialSwitch
import app.wird.ui.components.LineButton
import app.wird.ui.components.ListRow
import app.wird.ui.components.Note
import app.wird.ui.components.SectionHeader
import app.wird.ui.components.TimeDialog
import app.wird.ui.theme.Wird
import app.wird.ui.theme.WirdType

/** إعدادات التنبيهات: الضحى، والملك قبل النوم، والكهف يوم الجمعة. */
@Composable
fun RemindersSection(s: SettingsEntity, vm: WirdActions) {
    val c = Wird.colors
    val context = LocalContext.current
    // يُعاد فحص الأذونات كلما عاد المستخدم إلى التطبيق
    var resumes by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { resumes++ }
    val canNotify = remember(resumes) { Reminders.canNotify(context) }
    val canExact = remember(resumes) { Reminders.canExact(context) }

    var editing by remember { mutableStateOf<Reminder?>(null) }
    var pendingOn by remember { mutableStateOf<Reminder?>(null) }
    val askNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        resumes++
        pendingOn?.let { vm.setReminder(it, true, it.at(s)) }
        pendingOn = null
        if (!granted) vm.toast("فعّل الإشعارات للتطبيق من إعدادات الجهاز حتى تصلك التنبيهات")
    }

    fun turnOn(r: Reminder) {
        if (!canNotify && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pendingOn = r
            askNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            vm.setReminder(r, true, r.at(s))
        }
    }

    SectionHeader("التنبيهات", "على هذا الجهاز")
    Reminder.entries.forEach { r ->
        val on = r.isOn(s)
        ListRow(
            modifier = Modifier.semantics { stateDescription = if (on) "مفعّل" else "متوقف" },
            role = Role.Switch,
            onClick = { if (on) vm.setReminder(r, false, r.at(s)) else turnOn(r) },
        ) {
            Column(Modifier.weight(1f)) {
                Text(r.title, style = WirdType.body, color = c.ink)
                Text(
                    when (r) {
                        Reminder.DUHA -> "كل يوم"
                        Reminder.MULK -> "كل ليلة قبل النوم"
                        Reminder.KAHF -> "كل جمعة"
                    },
                    style = WirdType.small,
                    color = c.muted,
                )
            }
            LineButton(Fmt.clock(r.at(s)), minHeight = 40.dp) { editing = r }
            Spacer(Modifier.width(2.dp))
            EditorialSwitch(on)
        }
    }
    // البقرة: بعد العصر بنصف ساعة، إن لم تُسجَّل بقرة اليوم بعد
    var baqaraOn by remember { mutableStateOf(app.wird.notify.BaqaraNudge.isOn(context)) }
    ListRow(
        modifier = Modifier.semantics { stateDescription = if (baqaraOn) "مفعّل" else "متوقف" },
        role = Role.Switch,
        onClick = {
            baqaraOn = !baqaraOn
            app.wird.notify.BaqaraNudge.setOn(context, baqaraOn)
            app.wird.notify.BaqaraNudge.schedule(context, s)
        },
    ) {
        Column(Modifier.weight(1f)) {
            Text("سورة البقرة", style = WirdType.body, color = c.ink)
            Text("بعد العصر بنصف ساعة، إن لم تقرأها بعد", style = WirdType.small, color = c.muted)
        }
        EditorialSwitch(baqaraOn)
    }

    val anyOn = Reminder.entries.any { it.isOn(s) }
    if (anyOn && !canNotify) {
        ListRow {
            Column(Modifier.weight(1f)) {
                Text("الإشعارات متوقفة", style = WirdType.body, color = c.accent)
                Text("لن تظهر التنبيهات حتى تسمح بها", style = WirdType.small, color = c.muted)
            }
            LineButton("السماح") {
                context.startActivity(
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                )
            }
        }
    }
    if (anyOn && !canExact && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        ListRow {
            Column(Modifier.weight(1f)) {
                Text("التنبيه في الوقت بالضبط", style = WirdType.body, color = c.ink)
                Text("دون هذا الإذن قد يتأخر التنبيه دقائق", style = WirdType.small, color = c.muted)
            }
            LineButton("السماح") {
                context.startActivity(
                    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + context.packageName)),
                )
            }
        }
    }
    Note("لا يصلك التنبيه إن كنت قد سجّلت العبادة قبل موعده. ويمكنك تسجيلها من الإشعار نفسه.")

    editing?.let { r ->
        TimeDialog(
            title = "موعد تنبيه ${r.title}",
            initial = r.at(s),
            note = when (r) {
                Reminder.DUHA -> "يبدأ وقت الضحى بعد الشروق بربع ساعة تقريبًا، وينتهي قبيل الظهر."
                Reminder.MULK -> "اختر وقتًا قبل نومك المعتاد."
                Reminder.KAHF -> "يصلك التنبيه يوم الجمعة في هذا الوقت."
            },
            onDismiss = { editing = null },
            onSave = {
                vm.setReminder(r, r.isOn(s), it)
                editing = null
            },
        )
    }
}
