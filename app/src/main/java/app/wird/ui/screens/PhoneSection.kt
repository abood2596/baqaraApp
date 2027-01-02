package app.wird.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.wird.data.OutsideBackup
import app.wird.domain.Fmt
import app.wird.notify.Reminders
import app.wird.pace.PhoneCare
import app.wird.ui.WirdActions
import app.wird.ui.components.CheckSquare
import app.wird.ui.components.ConfirmDialog
import app.wird.ui.components.LineButton
import app.wird.ui.components.ListRow
import app.wird.ui.components.SectionHeader
import app.wird.ui.theme.Wird
import app.wird.ui.theme.WirdType

/** جاهزية الهاتف: ما يلزم حتى يعمل وِرد والشاشة مطفأة، وما تمّ منه. */
@Composable
internal fun PhoneSection() {
    val ctx = LocalContext.current
    var resumes by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { resumes++ }
    val notify = remember(resumes) { Reminders.canNotify(ctx) }
    val exact = remember(resumes) { Reminders.canExact(ctx) }
    val battery = remember(resumes) { PhoneCare.batteryFree(ctx) || PhoneCare.isDone(ctx) }

    SectionHeader("جاهزية الهاتف", "للعمل والشاشة مطفأة")
    Ready("الإشعارات", if (notify) "مسموحة" else "لن تصلك التذكيرات من دونها", notify) { go(ctx, Settings.ACTION_APP_NOTIFICATION_SETTINGS, pkg = false) }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Ready("المنبّه الدقيق", if (exact) "التذكير في دقيقته" else "من دونه قد يتأخر التذكير وهزّة المئة", exact) {
            go(ctx, Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, pkg = true)
        }
    }
    Ready("البطارية: بلا قيود", if (battery) "وِرد مستثنى من التوفير" else "حتى لا يجمّده الهاتف في جيبك", battery) { PhoneCare.openBattery(ctx) }
    if (PhoneCare.xiaomi) Ready("التشغيل التلقائي", "لهواتف شاومي وريدمي وبوكو", PhoneCare.isDone(ctx)) { PhoneCare.openAutostart(ctx) }
}

@Composable
private fun Ready(title: String, hint: String, on: Boolean, onOpen: () -> Unit) {
    val c = Wird.colors
    ListRow(onClick = onOpen) {
        Column(Modifier.weight(1f)) {
            Text(title, style = WirdType.body, color = c.ink)
            Text(hint, style = WirdType.small, color = if (on) c.muted else c.accent)
        }
        if (on) CheckSquare(true) else LineButton("اضبط", minHeight = 40.dp, onClick = onOpen)
    }
}


private fun go(c: Context, action: String, pkg: Boolean) {
    val i = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (pkg) i.data = Uri.parse("package:" + c.packageName) else i.putExtra(Settings.EXTRA_APP_PACKAGE, c.packageName)
    runCatching { c.startActivity(i) }
}

/** نسخة يومية خارج التطبيق، في مجلد يختاره صاحبها. */
@Composable
internal fun OutsideBackupRow(vm: WirdActions) {
    val c = Wird.colors
    val ctx = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    var stopping by remember { mutableStateOf(false) }
    val name = remember(tick) { OutsideBackup.name(ctx) }
    val last = remember(tick) { OutsideBackup.last(ctx) }
    val bad = remember(tick) { OutsideBackup.failed(ctx) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            val ok = runCatching { OutsideBackup.choose(ctx, uri) }.isSuccess
            if (ok) vm.backupOutside { tick++ } else vm.toast("لم نستطع استعمال هذا المجلد. جرّب مجلدًا آخر")
            tick++
        }
    }
    fun choose() {
        if (runCatching {
            // نبدأ من «المستندات»: أندرويد لا يسمح باختيار مجلد التنزيلات نفسه
            pick.launch(DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:Documents"))
        }.isFailure) vm.toast("لا يوجد في هاتفك مدير ملفات يختار مجلدًا")
    }
    ListRow(onClick = { if (name == null || bad) choose() else stopping = true }) {
        Column(Modifier.weight(1f)) {
            Text("نسخة كل يوم خارج التطبيق", style = WirdType.body, color = c.ink)
            Text(
                when {
                    name == null -> "اختر «المستندات» أو مجلدًا فيها، فتبقى بياناتك ولو حُذف التطبيق"
                    bad -> "تعذّرت الكتابة في «$name». اختر المجلد من جديد"
                    last != null -> "في «$name»، آخرها ${Fmt.date(last)}"
                    else -> "في «$name»"
                },
                style = WirdType.small, color = if (bad) c.accent else c.muted,
            )
        }
        if (name != null && !bad) CheckSquare(true) else LineButton("اختر", minHeight = 40.dp) { choose() }
    }
    if (stopping) {
        ConfirmDialog(
            "النسخة الخارجية", "تتوقف الكتابة في «$name»، وتبقى النسخ التي فيه كما هي.", "أوقفها", onDismiss = { stopping = false },
        ) {
            OutsideBackup.stop(ctx)
            stopping = false
            tick++
        }
    }
}
