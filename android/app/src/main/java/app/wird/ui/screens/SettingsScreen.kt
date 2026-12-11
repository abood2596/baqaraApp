package app.wird.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import app.wird.BuildConfig
import app.wird.domain.Fmt
import app.wird.domain.Mushaf
import app.wird.domain.Prayer
import app.wird.domain.PrayerCalc
import app.wird.ui.ScreenInsets
import app.wird.ui.WirdState
import app.wird.ui.WirdViewModel
import app.wird.ui.components.ConfirmDialog
import app.wird.ui.components.EditorialSwitch
import app.wird.ui.components.Gutter
import app.wird.ui.components.InkButton
import app.wird.ui.components.LineButton
import app.wird.ui.components.ListRow
import app.wird.ui.components.Note
import app.wird.ui.components.PageDialog
import app.wird.ui.components.SectionHeader
import app.wird.ui.components.TimeDialog
import app.wird.ui.theme.Alexandria
import app.wird.ui.theme.Wird
import app.wird.ui.theme.WirdType

@Composable
fun SettingsScreen(
    state: WirdState,
    insets: ScreenInsets,
    vm: WirdViewModel,
    reminders: @Composable (ScreenInsets) -> Unit,
) {
    val c = Wird.colors
    val s = state.settings
    var editPage by remember { mutableStateOf(false) }
    var editPrayer by remember { mutableStateOf<Prayer?>(null) }
    var confirmImport by remember { mutableStateOf(false) }

    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.export(uri)
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.import(uri)
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(top = insets.top, bottom = insets.bottom),
    ) {
        Text(
            "الإعدادات",
            style = WirdType.stat.copy(fontSize = WirdType.stat.fontSize * 1.2f),
            color = c.ink,
            modifier = Modifier.padding(horizontal = Gutter).padding(top = 24.dp),
        )

        SectionHeader("الختمة", "نقطة البداية")
        ListRow(onClick = { editPage = true }) {
            Column(Modifier.weight(1f)) {
                Text("آخر صفحة قرأتها", style = WirdType.body, color = c.ink)
                Text(
                    if (s.last == 0) "لم تبدأ بعد، ستبدأ من الصفحة الأولى" else "الجلسة التالية تبدأ من الصفحة ${state.next}",
                    style = WirdType.small,
                    color = c.muted,
                )
            }
            Text(s.last.toString(), style = WirdType.value, color = c.ink)
        }

        SectionHeader("مواقيت الصلاة", "تحدد وقت كل جلسة")
        ListRow(
            modifier = Modifier.semantics { stateDescription = if (s.autoTimes) "مفعّل" else "متوقف" },
            role = Role.Switch,
            onClick = { vm.setAutoTimes(!s.autoTimes) },
        ) {
            Column(Modifier.weight(1f)) {
                Text("حساب تلقائي", style = WirdType.body, color = c.ink)
                Text("${PrayerCalc.CITY_NAME} · الهيئة المصرية العامة للمساحة", style = WirdType.small, color = c.muted)
            }
            EditorialSwitch(s.autoTimes)
        }
        Prayer.entries.forEach { p ->
            ListRow(onClick = { editPrayer = p }, minHeight = 56.dp) {
                Text(p.title, style = WirdType.body, color = c.ink, modifier = Modifier.weight(1f))
                if (p == Prayer.FAJR && s.autoTimes) {
                    Text("الشروق ${Fmt.time(state.times.sunrise)}", style = WirdType.small.copy(fontFamily = Alexandria), color = c.muted)
                }
                Text(Fmt.time(state.times.of(p)), style = WirdType.value, color = c.ink)
            }
        }
        Note(
            if (s.autoTimes) {
                "تُحسب المواقيت كل يوم تلقائيًا. اضغط على أي وقت لتعديله يدويًا. يبدأ يومك في التطبيق عند الفجر، فقيام الليل يُحسب لليوم الذي قبله."
            } else {
                "المواقيت يدوية وثابتة، فعدّلها كلما تغيّرت خلال السنة، أو فعّل الحساب التلقائي. يبدأ يومك في التطبيق عند الفجر."
            },
        )

        reminders(insets)

        SectionHeader("البيانات", "محفوظة على هذا الجهاز فقط")
        Spacer(Modifier.height(20.dp))
        Column(Modifier.padding(horizontal = Gutter), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            InkButton("تصدير نسخة احتياطية") { exporter.launch("wird-${state.todayKey}.json") }
            LineButton("استيراد من نسخة احتياطية", Modifier.fillMaxWidth(), minHeight = 54.dp) { confirmImport = true }
        }
        Note(
            "التطبيق لا يتصل بالإنترنت ولا يرسل بياناتك إلى أي مكان. صدّر نسخة احتياطية كل فترة واحفظها حيث تشاء. " +
                "الملف متوافق مع نسخة الويب من التطبيق.",
        )

        SectionHeader("عن التطبيق")
        Note(
            "وِرد ${BuildConfig.VERSION_NAME}. أرقام الصفحات حسب مصحف المدينة (604 صفحات). " +
                "الخطوط: Alexandria وIBM Plex Sans Arabic وAmiri، مرخّصة برخصة SIL Open Font License.",
        )
        Spacer(Modifier.height(12.dp))
    }

    if (editPage) {
        PageDialog(
            title = "آخر صفحة قرأتها",
            initial = s.last,
            max = Mushaf.TOTAL,
            note = "اكتب 0 إن كنت ستبدأ من أول المصحف.",
            onDismiss = { editPage = false },
            onSave = {
                vm.setLastPage(it)
                editPage = false
            },
        )
    }
    editPrayer?.let { p ->
        TimeDialog(
            title = "وقت ${p.title}",
            initial = state.times.of(p),
            note = if (s.autoTimes) "سيتحول الحساب إلى يدوي بمواقيت اليوم." else null,
            onDismiss = { editPrayer = null },
            onSave = {
                vm.setPrayerTime(p, it)
                editPrayer = null
            },
        )
    }
    if (confirmImport) {
        ConfirmDialog(
            title = "استيراد نسخة احتياطية",
            message = "ستحلّ بيانات الملف محلّ كل بياناتك الحالية على هذا الجهاز. هل تريد المتابعة؟",
            confirmText = "اختيار الملف",
            onDismiss = { confirmImport = false },
            onConfirm = {
                confirmImport = false
                importer.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
            },
        )
    }
}
