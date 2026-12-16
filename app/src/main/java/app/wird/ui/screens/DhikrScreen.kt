package app.wird.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.wird.data.DhikrSettings
import app.wird.domain.Dhikr
import app.wird.domain.DhikrMode
import app.wird.domain.Fmt
import app.wird.domain.Zikr
import app.wird.ui.ScreenInsets
import app.wird.ui.WirdActions
import app.wird.ui.WirdState
import app.wird.ui.components.CheckSquare
import app.wird.ui.components.GiantNumber
import app.wird.ui.components.Gutter
import app.wird.ui.components.Kicker
import app.wird.ui.components.Note
import app.wird.ui.components.SectionHeader
import app.wird.ui.components.press
import app.wird.ui.theme.Amiri
import app.wird.ui.theme.Wird
import app.wird.ui.theme.WirdType

private val SEGMENTS = listOf("الاستغفار", "التسبيح", "الأدعية", "التدبّر")

/** تبويب الذكر: الاستغفار والتسبيح والأدعية، بلا عدّاد إلا لمن أراده. */
@Composable
fun DhikrScreen(state: WirdState, insets: ScreenInsets, vm: WirdActions, startSegment: Int = 0) {
    var seg by rememberSaveable(startSegment) { mutableIntStateOf(startSegment) }
    val ds = state.dhikrSettings
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(top = insets.top, bottom = insets.bottom),
    ) {
        Spacer(Modifier.height(20.dp))
        Kicker("ذكر اليوم", Fmt.date(state.today))
        Spacer(Modifier.height(10.dp))
        Segments(SEGMENTS, seg, onSelect = { seg = it })
        if (seg < 2) {
            Spacer(Modifier.height(14.dp))
            ModePicker(ds, onChange = vm::setDhikrSettings)
        }
        Spacer(Modifier.height(8.dp))
        when (seg) {
            0 -> IstighfarPage(state, vm)
            1 -> TasbihPage(state, vm)
            2 -> DuaPage()
            else -> ReflectPage(state, vm::setDhikr)
        }
        Spacer(Modifier.height(24.dp))
    }
}

/** شريط تبديل بين أقسام شاشة واحدة، بخط تحت القسم المختار. */
@Composable
fun Segments(items: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = Wird.colors
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = Gutter)
            .border(1.dp, c.line),
    ) {
        items.forEachIndexed { i, title ->
            val on = i == selected
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .background(if (on) c.ink else c.paper.copy(alpha = 0f))
                    .press(role = Role.Tab, haptic = true, label = title) { onSelect(i) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    title,
                    style = WirdType.label.copy(fontWeight = if (on) FontWeight.Bold else FontWeight.Medium),
                    color = if (on) c.paper else c.ink,
                )
            }
        }
    }
}

@Composable
private fun Chip(text: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = Wird.colors
    Box(
        modifier
            .heightIn(min = 36.dp)
            .border(1.dp, if (selected) c.accent else c.line)
            .background(if (selected) c.accent else c.paper.copy(alpha = 0f))
            .press(haptic = true, label = text, onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = WirdType.label, color = if (selected) c.onAccent else c.ink)
    }
}

@Composable
private fun ModePicker(ds: DhikrSettings, onChange: (DhikrSettings) -> Unit) {
    val c = Wird.colors
    Column(Modifier.padding(horizontal = Gutter)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("طريقة الذكر", style = WirdType.small, color = c.muted, modifier = Modifier.padding(end = 4.dp))
            DhikrMode.entries.forEach { m ->
                Chip(m.title, m == ds.mode) { onChange(ds.copy(mode = m)) }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(ds.mode.hint, style = WirdType.small, color = c.muted)
    }
}

@Composable
private fun IstighfarPage(state: WirdState, vm: WirdActions) {
    val c = Wird.colors
    val ds = state.dhikrSettings
    val count = state.istighfarToday
    var form by rememberSaveable { mutableIntStateOf(0) }
    val z = Dhikr.ISTIGHFAR_FORMS[form % Dhikr.ISTIGHFAR_FORMS.size]

    Spacer(Modifier.height(10.dp))
    SayyidCard(done = (state.dhikrToday[Dhikr.SAYYID.id] ?: 0) > 0) { on -> vm.setDhikr(Dhikr.SAYYID.id, if (on) 1 else 0) }

    SectionHeader("الاستغفار اليوم", "هدفك ${ds.goal}", numeric = true)
    Column(
        Modifier
            .fillMaxWidth()
            .then(
                if (ds.mode == DhikrMode.COUNTER) {
                    Modifier.press(haptic = true, label = "استغفار، المس للعدّ") { vm.addDhikr(Dhikr.ISTIGHFAR, 1) }
                } else {
                    Modifier
                },
            )
            .padding(horizontal = Gutter),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            z.text,
            style = WirdType.quran.copy(fontSize = 22.sp, lineHeight = 38.sp),
            color = c.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .press(label = "بدّل الصيغة") { form = (form + 1) % Dhikr.ISTIGHFAR_FORMS.size },
        )
        Text("${z.source} · المس الصيغة لتبديلها", style = WirdType.small, color = c.muted, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        GiantNumber(count, color = if (count >= ds.goal) c.emerald else c.gold)
        Text("من ${ds.goal}", style = WirdType.small, color = c.muted)
        Spacer(Modifier.height(10.dp))
        Progress(count.toFloat() / ds.goal)
    }
    Spacer(Modifier.height(14.dp))
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = Gutter),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        when (ds.mode) {
            DhikrMode.TAP -> ActionBox(if (count >= ds.goal) "تمّ ✓" else "تمّ: ${ds.goal}", primary = count < ds.goal, Modifier.weight(1f)) {
                vm.setDhikr(Dhikr.ISTIGHFAR, if (count >= ds.goal) 0 else ds.goal)
            }
            DhikrMode.ROUNDS -> ActionBox("+10", primary = true, Modifier.weight(1f)) { vm.addDhikr(Dhikr.ISTIGHFAR, 10) }
            DhikrMode.COUNTER -> ActionBox("+1", primary = true, Modifier.weight(1f)) { vm.addDhikr(Dhikr.ISTIGHFAR, 1) }
        }
        if (count > 0 && ds.mode != DhikrMode.TAP) {
            val step = if (ds.mode == DhikrMode.ROUNDS) 10 else 1
            ActionBox("−$step", primary = false, Modifier.width(72.dp)) { vm.addDhikr(Dhikr.ISTIGHFAR, -step) }
        }
    }
    Spacer(Modifier.height(14.dp))
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = Gutter)
            .horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("هدفك اليوم", style = WirdType.small, color = c.muted, modifier = Modifier.padding(end = 4.dp))
        Dhikr.GOALS.forEach { g -> Chip("$g", g == ds.goal) { vm.setDhikrSettings(ds.copy(goal = g)) } }
    }
    Spacer(Modifier.height(6.dp))
    Note("مجموع الاستغفار في آخر 30 يومًا: ${state.istighfarMonth}. الأعداد تنظيمية تختارها أنت، وليست سنة محددة.")

    Spacer(Modifier.height(16.dp))
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = Gutter),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(Dhikr.ISTIGHFAR_NOTE, style = WirdType.note, color = c.muted, textAlign = TextAlign.Center)
        Text(
            "﴿${Dhikr.ISTIGHFAR_AYAH}﴾",
            style = WirdType.quran.copy(fontSize = 20.sp, lineHeight = 36.sp),
            color = c.gold,
            textAlign = TextAlign.Center,
        )
        Text("نوح 10–11", style = WirdType.small, color = c.muted)
    }

    SectionHeader("صيغ أخرى للاستغفار")
    Dhikr.ISTIGHFAR_MORE.forEach { z2 -> ZikrCard(z2, state.dhikrToday[z2.id] ?: 0, ds.mode, vm) }
}

@Composable
private fun SayyidCard(done: Boolean, onDone: (Boolean) -> Unit) {
    val c = Wird.colors
    var open by rememberSaveable { mutableStateOf(false) }
    Column(
        Modifier
            .padding(horizontal = Gutter)
            .fillMaxWidth()
            .background(c.gold.copy(alpha = 0.08f))
            .border(1.dp, c.gold.copy(alpha = 0.5f))
            .press(label = "سيد الاستغفار") { open = !open }
            .padding(horizontal = 18.dp, vertical = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("سيد الاستغفار", style = WirdType.title, color = c.gold, modifier = Modifier.weight(1f))
            Box(Modifier.press(haptic = true, role = Role.Checkbox, label = "قرأتُه") { onDone(!done) }) {
                CheckSquare(done)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "«${Dhikr.SAYYID.text}»",
            style = WirdType.quran.copy(fontSize = 19.sp, lineHeight = 34.sp),
            color = c.ink,
            maxLines = if (open) Int.MAX_VALUE else 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            if (open) "${Dhikr.SAYYID.source} · ${Dhikr.SAYYID.hint}" else "المس لقراءته كاملًا",
            style = WirdType.small,
            color = c.muted,
        )
    }
}

@Composable
private fun TasbihPage(state: WirdState, vm: WirdActions) {
    val c = Wird.colors
    val minute = state.now.hour * 60 + state.now.minute
    val t = state.times
    val timely = when {
        minute in t.fajr until t.sunrise -> "سبّح قبل الشروق"
        minute in t.asr until t.maghrib -> "سبّح قبل الغروب"
        else -> null
    }
    if (timely != null) {
        Spacer(Modifier.height(10.dp))
        Column(
            Modifier
                .padding(horizontal = Gutter)
                .fillMaxWidth()
                .background(c.emerald.copy(alpha = 0.08f))
                .border(1.dp, c.emerald.copy(alpha = 0.5f))
                .padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(timely, style = WirdType.title, color = c.emerald)
            Text(
                "﴿${Dhikr.TASBIH_TIMES_AYAH}﴾",
                style = WirdType.quran.copy(fontSize = 19.sp, lineHeight = 34.sp),
                color = c.ink,
                textAlign = TextAlign.Center,
            )
            Text(Dhikr.TASBIH_TIMES_SOURCE, style = WirdType.small, color = c.muted)
        }
    }
    SectionHeader("صيغ التسبيح", "${Dhikr.TASBIH.count { Dhikr.done(it, state.dhikrToday[it.id] ?: 0) }} من ${Dhikr.TASBIH.size}", numeric = true)
    Dhikr.TASBIH.forEach { z -> ZikrCard(z, state.dhikrToday[z.id] ?: 0, state.dhikrSettings.mode, vm) }
    Note("لا لوم إن نقص العدد، والبند يُحسب بمجرد «تمّ».")
}

/** بطاقة ذكر: نصه ومصدره، و«تمّ» أو العدّ بحسب طريقة الذكر المختارة. */
@Composable
private fun ZikrCard(z: Zikr, count: Int, mode: DhikrMode, vm: WirdActions) {
    val c = Wird.colors
    val done = Dhikr.done(z, count)
    val counting = mode != DhikrMode.TAP && z.target > 1 && !done
    Column(
        Modifier
            .padding(horizontal = Gutter, vertical = 6.dp)
            .fillMaxWidth()
            .border(1.dp, if (done) c.emerald.copy(alpha = 0.6f) else c.line)
            .then(
                if (mode == DhikrMode.COUNTER && counting) {
                    Modifier.press(haptic = true, label = "${z.text}، المس للعدّ") { vm.addDhikr(z.id, 1) }
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text(
            if (z.quran) "﴿${z.text}﴾" else z.text,
            style = WirdType.quran.copy(fontSize = 20.sp, lineHeight = 36.sp),
            color = c.ink,
        )
        if (z.hint != null) Text(z.hint, style = WirdType.note, color = c.ink)
        Text(z.source, style = WirdType.small, color = c.muted)
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                when {
                    z.target <= 1 -> if (done) "تمّ اليوم" else ""
                    else -> "${count.coerceAtMost(z.target)} من ${z.target}"
                },
                style = WirdType.label,
                color = if (done) c.emerald else c.muted,
                modifier = Modifier.weight(1f),
            )
            if (counting && mode == DhikrMode.ROUNDS) {
                val step = Dhikr.roundStep(z.target)
                ActionBox("+$step", primary = false, Modifier.padding(end = 8.dp)) { vm.addDhikr(z.id, step) }
            }
            ActionBox(if (done) "تمّ ✓" else "تمّ", primary = !done) {
                vm.setDhikr(z.id, if (done) 0 else z.target)
            }
        }
    }
}

@Composable
private fun DuaPage() {
    val c = Wird.colors
    var group by rememberSaveable { mutableIntStateOf(0) }
    val clipboard = LocalClipboardManager.current
    Spacer(Modifier.height(14.dp))
    Text("كيف حالك الآن؟", style = WirdType.small, color = c.muted, modifier = Modifier.padding(horizontal = Gutter))
    Spacer(Modifier.height(6.dp))
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = Gutter),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Dhikr.DUAS.forEachIndexed { i, g -> Chip(g.title, i == group) { group = i } }
    }
    Spacer(Modifier.height(8.dp))
    Dhikr.DUAS[group].duas.forEach { z ->
        val personal = z.id == Dhikr.PERSONAL_ID
        Column(
            Modifier
                .padding(horizontal = Gutter, vertical = 6.dp)
                .fillMaxWidth()
                .background(if (personal) c.muted.copy(alpha = 0.06f) else c.paper.copy(alpha = 0f))
                .border(1.dp, if (personal) c.muted.copy(alpha = 0.5f) else c.gold.copy(alpha = 0.45f))
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            if (z.hint != null) Text(z.hint, style = WirdType.label, color = c.gold)
            Text(
                if (z.quran) "﴿${z.text}﴾" else "«${z.text}»",
                style = WirdType.quran.copy(fontSize = 20.sp, lineHeight = 36.sp, fontFamily = Amiri),
                color = c.ink,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (personal) Dhikr.PERSONAL_NOTE else z.source, style = WirdType.small, color = c.muted, modifier = Modifier.weight(1f))
                ActionBox("نسخ", primary = false) { clipboard.setText(AnnotatedString(z.text)) }
            }
        }
    }
}

@Composable
private fun Progress(fraction: Float) {
    val c = Wird.colors
    Box(
        Modifier
            .fillMaxWidth()
            .height(6.dp)
            .background(c.line),
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .fillMaxHeight()
                .background(if (fraction >= 1f) c.emerald else c.gold),
        )
    }
}

@Composable
private fun ActionBox(text: String, primary: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = Wird.colors
    Box(
        modifier
            .heightIn(min = 44.dp)
            .background(if (primary) c.ink else c.paper.copy(alpha = 0f))
            .border(1.dp, if (primary) c.ink else c.line)
            .press(haptic = true, label = text, onClick = onClick)
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = WirdType.label.copy(fontWeight = FontWeight.SemiBold), color = if (primary) c.paper else c.ink)
    }
}
