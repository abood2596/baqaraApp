package app.wird.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.wird.ui.components.Gutter
import app.wird.ui.components.LineButton
import app.wird.ui.components.Shamsa
import app.wird.ui.components.StatusBarIcons
import app.wird.ui.components.fixedScale
import app.wird.ui.components.interlace
import app.wird.ui.components.still
import app.wird.ui.components.press
import app.wird.ui.theme.Amiri
import app.wird.ui.theme.LightColors
import app.wird.ui.theme.Wird
import app.wird.ui.theme.WirdType

/**
 * «الملجأ»: شاشة برتقالية كاملة للحظة الضعف. لا نصائح طويلة: لمسٌ وذكرٌ يُحسب من وردك،
 * وباب إلى آية الكرسي. «إغلاق» ثابت في أعلاها لا يتمرّر.
 */
@Composable
fun ShelterScreen(
    form: String,
    onTap: () -> Unit,
    onKursi: () -> Unit,
    onClose: () -> Unit,
    onLighten: () -> Unit,
    onDua: () -> Unit,
) {
    val accent = LightColors.accent
    val ink = LightColors.ink
    var count by rememberSaveable { mutableIntStateOf(0) }
    StatusBarIcons(dark = true)
    Box(
        Modifier
            .fillMaxSize()
            .background(accent)
            // يحجب اللمس عمّا تحته
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
    ) {
        Canvas(Modifier.fillMaxSize().still()) {
            interlace(ink.copy(alpha = 0.12f), 40.dp.toPx(), 0.9.dp.toPx(), fadeDown = false)
        }
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = Gutter, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("الملجأ", style = WirdType.section.copy(fontWeight = FontWeight.ExtraBold), color = ink, modifier = Modifier.weight(1f))
                LineButton("إغلاق", color = ink, onClick = onClose)
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = Gutter)
                    .padding(bottom = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    "قِف.",
                    style = WirdType.stepper.copy(fontSize = 72.sp, lineHeight = 96.sp).fixedScale(),
                    color = ink,
                    modifier = Modifier.semantics { heading() },
                )
                Text("لا تحاور الفكرة. اذكر.", style = WirdType.title.copy(fontWeight = FontWeight.Bold), color = ink)
                Spacer(Modifier.height(12.dp))
                Shamsa(
                    Modifier
                        .clip(CircleShape)
                        .press(haptic = true, label = "عُدّ: $count") {
                            count++
                            onTap()
                        },
                    size = 280.dp,
                    plate = true,
                    plateRadius = 56f,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            count.toString(),
                            style = WirdType.stat.copy(fontSize = 48.sp, lineHeight = 52.sp, fontWeight = FontWeight.Black).fixedScale(),
                            color = ink,
                        )
                        Text("المس وعُدّ", style = WirdType.small.fixedScale(), color = LightColors.muted)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(form, style = WirdType.quran.copy(fontFamily = Amiri, fontWeight = FontWeight.Bold, fontSize = 26.sp), color = ink, textAlign = TextAlign.Center)
                Text("كل لمسة تُحسب من وردك · قم من مكانك وأنت تعدّ", style = WirdType.small.copy(fontWeight = FontWeight.Medium), color = ink, textAlign = TextAlign.Center)
                Spacer(Modifier.height(16.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 64.dp)
                        .background(ink)
                        .press(haptic = true, onClick = onKursi)
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("افتح المصحف على آية الكرسي", style = WirdType.title.copy(fontWeight = FontWeight.Bold), color = LightColors.nightInk)
                        Text("البقرة، الآية 255", style = WirdType.small, color = LightColors.nightInk.copy(alpha = 0.75f))
                    }
                    Text("←", style = WirdType.value, color = accent)
                }
                Spacer(Modifier.height(10.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .border(2.dp, ink)
                        .press(haptic = true, onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("نجوت، الحمد لله", style = WirdType.title.copy(fontWeight = FontWeight.ExtraBold), color = ink)
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    "﴿إِنَّ اللَّهَ يُحِبُّ التَّوَّابِينَ وَيُحِبُّ الْمُتَطَهِّرِينَ﴾",
                    style = WirdType.quran.copy(fontSize = 19.sp, lineHeight = 36.sp),
                    color = ink,
                    textAlign = TextAlign.Center,
                )
                Text("وقعتَ؟ استغفر وتُب الآن لا غدًا، ثم توضّأ وأكمل وردك.", style = WirdType.small, color = ink, textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.weight(1f)) { LineButton("خفّف عن نفسك اليوم", color = ink, onClick = onLighten) }
                    Box(Modifier.weight(1f)) { LineButton("دعاء للضيق", color = ink, onClick = onDua) }
                }
            }
        }
    }
}
