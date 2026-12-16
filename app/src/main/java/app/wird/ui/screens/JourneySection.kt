package app.wird.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.wird.domain.Journey
import app.wird.domain.Station
import app.wird.ui.WirdState
import app.wird.ui.components.CheckSquare
import app.wird.ui.components.Gutter
import app.wird.ui.components.LineButton
import app.wird.ui.components.SectionHeader
import app.wird.ui.components.press
import app.wird.ui.theme.Wird
import app.wird.ui.theme.WirdType

/** إطار ذهبي خفيف للبطاقات التأملية. */
@Composable
private fun GoldFrame(content: @Composable () -> Unit) {
    val c = Wird.colors
    Column(
        Modifier
            .padding(horizontal = Gutter)
            .fillMaxWidth()
            .background(c.gold.copy(alpha = 0.07f))
            .border(1.dp, c.gold.copy(alpha = 0.45f))
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) { content() }
}

@Composable
private fun Ayah(text: String, source: String) {
    val c = Wird.colors
    Text("﴿$text﴾", style = WirdType.quran.copy(fontSize = 20.sp, lineHeight = 36.sp), color = c.gold)
    Text(source, style = WirdType.small, color = c.muted)
}

/** «محور اليوم»: يتغير بيوم الأسبوع. */
@Composable
fun AxisCard(state: WirdState) {
    val c = Wird.colors
    val a = Journey.axis(state.today)
    GoldFrame {
        Text("محور اليوم", style = WirdType.small, color = c.muted)
        Text(a.title, style = WirdType.title.copy(fontSize = 18.sp), color = c.ink)
        Spacer(Modifier.height(6.dp))
        Ayah(a.text, a.source)
        if (a.note != null) {
            Spacer(Modifier.height(6.dp))
            Text(a.note, style = WirdType.note, color = c.ink)
        }
        Spacer(Modifier.height(8.dp))
        Text("سؤال لك: ${Journey.question(state.today)}", style = WirdType.body.copy(fontWeight = FontWeight.Medium), color = c.ink)
    }
}

/** بطاقة محطة من الرحلة، مع زر «تأمّلتُها». */
@Composable
fun StationCard(s: Station, done: Boolean, onToggle: (Boolean) -> Unit) {
    val c = Wird.colors
    GoldFrame {
        Text("رحلة البقرة · المحطة ${s.n} من ${Journey.STATIONS.size}", style = WirdType.small, color = c.muted)
        Text(s.title, style = WirdType.title.copy(fontSize = 18.sp), color = c.ink)
        Spacer(Modifier.height(6.dp))
        Ayah(s.ayah, "البقرة ${s.ayahs} · صفحة ${s.page}")
        Spacer(Modifier.height(8.dp))
        Text("وقفة: ${s.pause}", style = WirdType.note, color = c.ink)
        Spacer(Modifier.height(4.dp))
        Text("سؤال لك: ${s.question}", style = WirdType.body.copy(fontWeight = FontWeight.Medium), color = c.ink)
        Spacer(Modifier.height(10.dp))
        LineButton(if (done) "تأمّلتُها ✓" else "تأمّلتُها", color = if (done) c.emerald else c.accent) { onToggle(!done) }
    }
}

/** تبويب التدبّر: محور اليوم ثم محطات الرحلة كلها. */
@Composable
fun ReflectPage(state: WirdState, setDhikr: (String, Int) -> Unit) {
    val c = Wird.colors
    val page = Journey.reachedPage(state.days, state.settings.lastPage)
    Spacer(Modifier.height(14.dp))
    AxisCard(state)
    SectionHeader("رحلة البقرة", "${Journey.contemplatedCount(state.dhikr)} من ${Journey.STATIONS.size}", numeric = true)
    GoldFrame {
        Text(Journey.START_TITLE, style = WirdType.small, color = c.muted)
        Text(Journey.START_TEXT, style = WirdType.note, color = c.ink)
        Text(Journey.START_SOURCE, style = WirdType.small, color = c.muted)
    }
    Journey.STATIONS.forEach { s ->
        StationRow(s, Journey.reached(s, page), Journey.contemplated(s, state.dhikr)) { on ->
            setDhikr(s.id, if (on) 1 else 0)
        }
    }
}

@Composable
private fun StationRow(s: Station, reached: Boolean, done: Boolean, onToggle: (Boolean) -> Unit) {
    val c = Wird.colors
    var open by rememberSaveable(s.id) { mutableStateOf(false) }
    Spacer(Modifier.height(6.dp))
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .alpha(if (reached) 1f else 0.5f)
            .press(label = s.title) { open = !open }
            .padding(horizontal = Gutter),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("${s.n}", style = WirdType.value, color = c.gold)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(s.title, style = WirdType.body, color = c.ink)
            Text(
                if (reached) "البقرة ${s.ayahs}" else "تصلها عند صفحة ${s.page}",
                style = WirdType.small,
                color = c.muted,
            )
        }
        CheckSquare(done)
    }
    if (open) StationCard(s, done, onToggle)
}
