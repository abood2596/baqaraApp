package app.wird.ui.screens

import android.Manifest
import android.content.Context
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.wird.domain.Istighfar
import app.wird.domain.Mushaf
import app.wird.notify.Reminder
import app.wird.notify.Reminders
import app.wird.ui.WirdActions
import app.wird.ui.WirdState
import app.wird.ui.components.CallToAction
import app.wird.ui.components.CheckSquare
import app.wird.ui.components.Gutter
import app.wird.ui.components.LineButton
import app.wird.ui.components.Shamsa
import app.wird.ui.components.press
import app.wird.ui.theme.Wird
import app.wird.ui.theme.WirdType

/** أُنهي الترحيب على هذا الجهاز؟ */
object OnboardPrefs {
    private const val FILE = "wird_ui"
    private const val KEY = "onboarded"
    fun done(context: Context): Boolean =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(KEY, false)

    fun finish(context: Context) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(KEY, true).apply()
    }
}

/** يظهر الترحيب مرة واحدة، لمن يفتح وِرد أول مرة بلا أي بيانات. */
fun shouldOnboard(state: WirdState, done: Boolean): Boolean =
    !done && state.ready && state.isBlank && state.isgTotal == 0L && state.days.values.none { !it.isEmpty }

/** ترحيب بثلاث خطوات: أين وصلت في ختمتك، وردك من الاستغفار، والتذكير. */
@Composable
fun Onboarding(state: WirdState, vm: WirdActions, onDone: () -> Unit) {
    val c = Wird.colors
    val ctx = LocalContext.current
    var step by rememberSaveable { mutableIntStateOf(0) }
    var askPage by rememberSaveable { mutableStateOf(false) }
    fun finish() {
        OnboardPrefs.finish(ctx)
        onDone()
    }
    BackHandler { if (step > 0) step-- else finish() }

    val askNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        turnOnAll(state, vm)
        if (!granted) vm.toast("فعّل الإشعارات للتطبيق من إعدادات الجهاز حتى يصلك التذكير")
        finish()
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(c.paper)
            // يمنع اللمس من الوصول إلى ما تحت الترحيب
            .pointerInput(Unit) { detectTapGestures { } },
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState()),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Gutter, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                    repeat(3) { i ->
                        Box(
                            Modifier
                                .size(width = if (i == step) 22.dp else 8.dp, height = 4.dp)
                                .background(if (i <= step) c.accent else c.line),
                        )
                    }
                }
                Box(
                    Modifier
                        .heightIn(min = 44.dp)
                        .press(label = "تخطّي") { finish() }
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("تخطّي", style = WirdType.label, color = c.muted)
                }
            }

            Spacer(Modifier.height(28.dp))
            when (step) {
                0 -> {
                    Title("أهلًا بك في وِرد")
                    Body("وِرد يرافقك في ثلاث: سورة البقرة كل يوم بين الصلوات، وختمتك صفحة بصفحة، ووردك من الاستغفار. كل شيء على جهازك، بلا حساب ولا إعلانات.")
                    Spacer(Modifier.height(28.dp))
                    Question("أين وصلت في ختمتك؟")
                    Spacer(Modifier.height(12.dp))
                    CallToAction("أبدأ من أول المصحف", "أول جلسة من الصفحة 1") {
                        vm.setLastPage(0)
                        step = 1
                    }
                    Spacer(Modifier.height(10.dp))
                    LineButton(
                        "عندي ختمة جارية",
                        Modifier
                            .padding(horizontal = Gutter)
                            .fillMaxWidth(),
                        minHeight = 54.dp,
                    ) { askPage = true }
                }
                1 -> {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Shamsa(size = 120.dp, progress = 0f)
                    }
                    Spacer(Modifier.height(18.dp))
                    Title("وردك من الاستغفار")
                    Body("كم مرة تستغفر في اليوم؟ يتوزع العدد على سبع جلسات مع أوقات صلاتك، ويمكنك تغييره متى شئت من إعدادات الاستغفار.")
                    Spacer(Modifier.height(18.dp))
                    val goal = state.isgSettings.goal
                    listOf(1_000, 3_000, 5_000, 10_000).forEach { g ->
                        GoalRow(g, goal == g) {
                            val s = state.isgSettings
                            vm.isgSettings(s.copy(goal = g, plan = Istighfar.scalePlan(s.plan, g)))
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    CallToAction("التالي", "${Istighfar.num(goal)} استغفار في اليوم") { step = 2 }
                }
                else -> {
                    Title("نذكّرك في وقتها")
                    Body("تذكير بجلسة الاستغفار عند بداية وقتها إن لم تكملها، وبالضحى كل يوم، والملك قبل النوم، والكهف يوم الجمعة. تختار ما يبقى منها لاحقًا من الإعدادات.")
                    Spacer(Modifier.height(24.dp))
                    CallToAction("فعّل التذكير", "على هذا الجهاز فقط") {
                        if (!Reminders.canNotify(ctx) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            askNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            turnOnAll(state, vm)
                            finish()
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    LineButton(
                        "ليس الآن",
                        Modifier
                            .padding(horizontal = Gutter)
                            .fillMaxWidth(),
                        minHeight = 54.dp,
                    ) { finish() }
                }
            }
            Spacer(Modifier.height(32.dp))
        }
    }

    if (askPage) {
        NumberDialog(
            "آخر صفحة قرأتها",
            0,
            Mushaf.TOTAL - 1,
            "رقم آخر صفحة قرأتها في مصحف المدينة، وتبدأ جلستك التالية بعدها.",
            { askPage = false },
        ) { v ->
            vm.setLastPage(v)
            askPage = false
            step = 1
        }
    }
}

private fun turnOnAll(state: WirdState, vm: WirdActions) {
    vm.isgSettings(state.isgSettings.copy(remind = true))
    Reminder.entries.forEach { r -> vm.setReminder(r, true, r.at(state.settings)) }
}

@Composable
private fun Title(text: String) {
    Text(
        text,
        style = WirdType.section,
        color = Wird.colors.ink,
        modifier = Modifier.padding(horizontal = Gutter),
    )
}

@Composable
private fun Body(text: String) {
    Spacer(Modifier.height(10.dp))
    Text(
        text,
        style = WirdType.body,
        color = Wird.colors.muted,
        modifier = Modifier.padding(horizontal = Gutter),
    )
}

@Composable
private fun Question(text: String) {
    Text(
        text,
        style = WirdType.body.copy(fontWeight = FontWeight.SemiBold),
        color = Wird.colors.ink,
        modifier = Modifier.padding(horizontal = Gutter),
    )
}

@Composable
private fun GoalRow(goal: Int, selected: Boolean, onClick: () -> Unit) {
    val c = Wird.colors
    Row(
        Modifier
            .padding(horizontal = Gutter, vertical = 4.dp)
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .border(if (selected) 1.5.dp else 1.dp, if (selected) c.accent else c.line)
            .press(haptic = true, role = Role.RadioButton, label = Istighfar.num(goal), onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(Istighfar.num(goal), style = WirdType.value, color = c.ink, modifier = Modifier.weight(1f))
        Text(
            when (goal) {
                1_000 -> "بداية لطيفة"
                3_000 -> "متوسط"
                5_000 -> "الافتراضي"
                else -> "همّة عالية"
            },
            style = WirdType.small,
            color = c.muted,
        )
        Spacer(Modifier.size(12.dp))
        CheckSquare(selected)
    }
}
