package app.wird.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.wird.domain.Ayah
import app.wird.domain.HadithText
import app.wird.domain.Milestone
import app.wird.ui.theme.Alexandria
import app.wird.ui.theme.Wird
import app.wird.ui.theme.WirdType

/** البسملة بخط المصحف بين خطين ذهبيين، في رأس الصفحة الرئيسية. */
@Composable
fun BismillahBar(modifier: Modifier = Modifier) {
    val c = Wird.colors
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = Gutter),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.weight(1f).height(1.dp).background(Brush.horizontalGradient(listOf(c.gold.copy(alpha = 0.7f), Color.Transparent))))
        Text(
            "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ",
            style = WirdType.quran.copy(fontSize = 21.sp, lineHeight = 34.sp),
            color = c.gold,
        )
        Box(Modifier.weight(1f).height(1.dp).background(Brush.horizontalGradient(listOf(Color.Transparent, c.gold.copy(alpha = 0.7f)))))
    }
}

/** فاصل زخرفي: نجمة ذهبية بين خطين. */
@Composable
fun OrnamentDivider(modifier: Modifier = Modifier) {
    val c = Wird.colors
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = Gutter),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.weight(1f).height(1.dp).background(c.line))
        OctagramMark(c.gold, size = 22.dp)
        Box(Modifier.weight(1f).height(1.dp).background(c.line))
    }
}

/** بطاقة آية اليوم من سورة البقرة. */
@Composable
fun AyahCard(ayah: Ayah, modifier: Modifier = Modifier) {
    val c = Wird.colors
    Column(
        modifier
            .padding(horizontal = Gutter)
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(c.gold.copy(alpha = 0.14f), Color.Transparent)))
            .border(1.dp, c.gold.copy(alpha = 0.55f))
            .padding(horizontal = 20.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("آية اليوم من سورة البقرة", style = WirdType.small.copy(fontWeight = FontWeight.Medium), color = c.gold)
        Spacer(Modifier.height(10.dp))
        Text(
            "﴿${ayah.text}﴾",
            style = WirdType.quran.copy(fontSize = 25.sp, lineHeight = 46.sp),
            color = c.ink,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text("البقرة · الآية ${ayah.number}", style = WirdType.small, color = c.gold)
        Spacer(Modifier.height(8.dp))
        Text(ayah.reflection, style = WirdType.note.copy(fontSize = 13.sp), color = c.muted, textAlign = TextAlign.Center)
    }
}

/** حديث قصير بخط أميري، ومصدره تحته. */
@Composable
fun HadithBlock(hadith: HadithText, modifier: Modifier = Modifier) {
    val c = Wird.colors
    Column(
        modifier
            .padding(horizontal = 24.dp)
            .fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            "«${hadith.text}»",
            style = WirdType.quran.copy(fontSize = 21.sp, lineHeight = 38.sp),
            color = c.ink,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(4.dp))
        Text(hadith.source, style = WirdType.small, color = c.muted)
    }
}

/** شريط الرصيد في الصفحة الرئيسية: مجموع سور البقرة، ويفتح شاشة الحساب. */
@Composable
fun BaqaraBank(total: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = Wird.colors
    Row(
        modifier
            .padding(horizontal = Gutter)
            .fillMaxWidth()
            .background(Brush.horizontalGradient(listOf(c.gold.copy(alpha = 0.14f), Color.Transparent)))
            .border(1.dp, c.gold)
            .press(haptic = true, label = "مجموع سور البقرة: $total", onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        OctagramMark(c.gold, size = 40.dp)
        Column(Modifier.weight(1f)) {
            Text("مجموع سور البقرة", style = WirdType.body.copy(fontWeight = FontWeight.SemiBold), color = c.ink)
            Text("رصيدك منذ بدأت · افتح الحساب", style = WirdType.small, color = c.muted)
        }
        Text(total.toString(), style = WirdType.stat.copy(fontFamily = Alexandria, fontWeight = FontWeight.Black), color = c.gold)
    }
}

/** منزلة في شبكة المنازل: نجمة ثمانية بالرقم، مضيئة إن بُلغت. */
@Composable
fun MilestoneBadge(m: Milestone, reached: Boolean, modifier: Modifier = Modifier) {
    val c = Wird.colors
    val tone = if (reached) c.gold else c.faint
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(62.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(62.dp)) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val r = size.minDimension / 2f - 2.dp.toPx()
                if (reached) octagram(center, r, c.gold.copy(alpha = 0.16f), filled = true)
                octagram(center, r, tone, strokeWidth = if (reached) 1.8.dp.toPx() else 1.2.dp.toPx())
                octagram(center, r * 0.72f, tone.copy(alpha = 0.5f), strokeWidth = 0.8.dp.toPx())
            }
            Text(
                m.count.toString(),
                style = WirdType.label.copy(
                    fontFamily = Alexandria,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = if (m.count >= 1000) 13.sp else if (m.count >= 100) 15.sp else 18.sp,
                ),
                color = if (reached) c.gold else c.muted,
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            m.title,
            style = WirdType.small.copy(fontSize = 11.sp, lineHeight = 15.sp),
            color = if (reached) c.ink else c.muted,
            textAlign = TextAlign.Center,
        )
    }
}
