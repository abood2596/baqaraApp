package app.wird.ui.screens

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.graphics.Color
import app.wird.ui.theme.ThemeMode
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.selected
import app.wird.data.SnapshotInfo
import app.wird.ui.components.CheckSquare
import app.wird.ui.components.EditorialDialog
import app.wird.ui.components.Hairline
import app.wird.ui.components.press
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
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
import app.wird.ui.WirdActions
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
import app.wird.ui.theme.Wird
import app.wird.ui.theme.WirdType

@Composable
fun SettingsScreen(
    state: WirdState,
    insets: ScreenInsets,
    vm: WirdActions,
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    onThemeMode: (ThemeMode) -> Unit = {},
    /** جاء من «الجديد»: ينزل إلى «جاهزية الهاتف» مباشرة. */
    toPhone: Boolean = false,
    onPhoneShown: () -> Unit = {},
) {
    val scroll = rememberScrollState()
    var phoneY by remember { mutableIntStateOf(0) }
    val above = with(LocalDensity.current) { insets.top.roundToPx() }
    LaunchedEffect(toPhone, phoneY > 0) {
        if (toPhone && phoneY > 0) {
            scroll.animateScrollTo((phoneY - above).coerceAtLeast(0))
            onPhoneShown()
        }
    }
    val c = Wird.colors
    val s = state.settings
    var editPage by remember { mutableStateOf(false) }
    var editPrayer by remember { mutableStateOf<Prayer?>(null) }
    var confirmImport by remember { mutableStateOf(false) }
    var pickSnapshot by remember { mutableStateOf(false) }

    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.exportBackup(uri)
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importBackup(uri)
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(top = insets.top, bottom = insets.bottom),
    ) {
        Text(
            "الإعدادات",
            style = WirdType.stat.copy(fontSize = WirdType.stat.fontSize * 1.2f),
            color = c.ink,
            modifier = Modifier.padding(horizontal = Gutter).padding(top = 24.dp),
        )

        SectionHeader("المظهر", "فاتح أو داكن")
        Spacer(Modifier.height(16.dp))
        Row(
            Modifier
                .padding(horizontal = Gutter)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ThemeMode.entries.forEach { m ->
                val on = m == themeMode
                Box(
                    Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .background(if (on) c.ink else Color.Transparent)
                        .border(1.5.dp, c.ink)
                        .semantics { selected = on }
                        .press(role = Role.RadioButton, haptic = true, label = "المظهر ${m.title}") { onThemeMode(m) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        m.title,
                        style = WirdType.label.copy(fontWeight = if (on) FontWeight.Bold else FontWeight.Medium),
                        color = if (on) c.paper else c.ink,
                    )
                }
            }
        }
        Note("التلقائي يتبع مظهر جهازك. اختر الفاتح للقراءة نهارًا، والداكن للقيام وقراءة الليل.")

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
                Text("بطريقة الهيئة المصرية العامة للمساحة", style = WirdType.small, color = c.muted)
            }
            EditorialSwitch(s.autoTimes)
        }
        Prayer.entries.forEach { p ->
            ListRow(onClick = { editPrayer = p }, minHeight = 56.dp) {
                Text(p.title, style = WirdType.body, color = c.ink, modifier = Modifier.weight(1f))
                if (p == Prayer.FAJR && s.autoTimes) {
                    Text("الشروق ${Fmt.clock(state.times.sunrise)}", style = WirdType.small, color = c.muted)
                    Spacer(Modifier.width(14.dp))
                }
                ClockValue(state.times.of(p), highlight = state.nextPrayer.first == p)
            }
        }
        Note(
            if (s.autoTimes) {
                "تُحسب المواقيت كل يوم تلقائيًا. اضغط على أي وقت لتعديله يدويًا. يبدأ يومك في التطبيق عند الفجر، فقيام الليل يُحسب لليوم الذي قبله."
            } else {
                "المواقيت يدوية وثابتة، فعدّلها كلما تغيّرت خلال السنة، أو فعّل الحساب التلقائي. يبدأ يومك في التطبيق عند الفجر."
            },
        )

        RemindersSection(s, vm)
        Column(Modifier.onGloballyPositioned { phoneY = it.positionInParent().y.toInt() }) { PhoneSection() }

        SectionHeader("البيانات", "محفوظة على هذا الجهاز فقط")
        Spacer(Modifier.height(20.dp))
        Column(Modifier.padding(horizontal = Gutter), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            InkButton("تصدير نسخة احتياطية") { exporter.launch("wird-${state.todayKey}.json") }
            LineButton("استيراد من نسخة احتياطية", Modifier.fillMaxWidth(), minHeight = 54.dp) { confirmImport = true }
        }
        Spacer(Modifier.height(10.dp))
        val latest = state.snapshots.firstOrNull()
        ListRow(onClick = if (state.snapshots.isEmpty()) null else ({ pickSnapshot = true })) {
            Column(Modifier.weight(1f)) {
                Text("النسخ التلقائية", style = WirdType.body, color = c.ink)
                Text(
                    if (latest == null) {
                        "تُحفظ نسخة كل يوم على هذا الجهاز بعد أول تسجيل"
                    } else {
                        "آخرها ${Fmt.date(latest.at.toLocalDate())}، ${Fmt.clock(latest.at.hour * 60 + latest.at.minute)} · ${state.snapshots.size} ${if (state.snapshots.size in 3..10) "نسخ" else "نسخة"}"
                    },
                    style = WirdType.small,
                    color = c.muted,
                )
            }
            if (latest != null) LineButton("استعادة") { pickSnapshot = true }
        }
        OutsideBackupRow(vm)
        Note(
            "بياناتك تبقى على جهازك ولا تُرسل لأي مكان، والإنترنت لتنزيل صفحات المصحف فقط. يحفظ نسخة يومية تلقائيًا (آخر سبعة أيام)، ونسخة أمان قبل كل استيراد أو استعادة. " +
                "هذه النسخ تُحذف إن حذفت التطبيق، فاختر مجلدًا للنسخة اليومية الخارجية، أو صدّر نسخة كل فترة. " +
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
    if (pickSnapshot && state.snapshots.isNotEmpty()) {
        SnapshotDialog(
            snapshots = state.snapshots,
            onDismiss = { pickSnapshot = false },
            onRestore = {
                pickSnapshot = false
                vm.restoreSnapshot(it.name)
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

/** وقت بنظام 12 ساعة: الرقم كبيرًا بخط الأرقام، وص/م صغيرة بعده. */
@Composable
fun ClockValue(minutes: Int, highlight: Boolean = false) {
    val c = Wird.colors
    Row(
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = Fmt.clock(minutes) },
    ) {
        Text(Fmt.hm12(minutes), style = WirdType.value, color = if (highlight) c.accent else c.ink, maxLines = 1)
        Spacer(Modifier.width(5.dp))
        Text(
            Fmt.meridiem(minutes),
            style = WirdType.label.copy(fontWeight = FontWeight.SemiBold),
            color = if (highlight) c.accent else c.muted,
            modifier = Modifier.padding(bottom = 1.dp),
        )
    }
}

/** اختيار نسخة تلقائية لاستعادتها. */
@Composable
private fun SnapshotDialog(snapshots: List<SnapshotInfo>, onDismiss: () -> Unit, onRestore: (SnapshotInfo) -> Unit) {
    val c = Wird.colors
    var chosen by remember { mutableStateOf(snapshots.first().name) }
    EditorialDialog(
        title = "استعادة نسخة تلقائية",
        onDismiss = onDismiss,
        onConfirm = { snapshots.firstOrNull { it.name == chosen }?.let(onRestore) },
        confirmText = "استعادة",
    ) {
        Column(
            Modifier
                .heightIn(max = 320.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            snapshots.forEach { snap ->
                val on = snap.name == chosen
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .semantics { selected = on }
                        .press(role = Role.RadioButton, haptic = true) { chosen = snap.name },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "${Fmt.date(snap.at.toLocalDate())} · ${Fmt.clock(snap.at.hour * 60 + snap.at.minute)}",
                            style = WirdType.body,
                            color = c.ink,
                        )
                        Text(snap.kind.title, style = WirdType.small, color = c.muted)
                    }
                    CheckSquare(on)
                }
                Hairline()
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            "ستحلّ النسخة المختارة محلّ بياناتك الحالية، وتُحفظ الحالية نسخةَ أمان أولًا فيمكنك الرجوع إليها.",
            style = WirdType.note,
            color = c.muted,
        )
    }
}
