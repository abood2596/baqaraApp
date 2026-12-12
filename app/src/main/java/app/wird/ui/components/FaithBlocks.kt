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
import androidx.compose.foundation.layout.heightIn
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
import app.wird.domain.Faith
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

/**
 * بطاقة الرصيد في الصفحة الرئيسية: مجموع سور البقرة، وتقدّمك نحو المنزلة القادمة،
 * وزر يسجّل بقرة جديدة بلمسة واحدة. لمس رأس البطاقة يفتح شاشة الحساب.
 */
@Composable
fun BaqaraBank(total: Int, today: Int, onClick: () -> Unit, onQuickAdd: () -> Unit, modifier: Modifier = Modifier) {
    val c = Wird.colors
    val next = Faith.nextMilestone(total)
    val f = Faith.progressToNext(total)
    Column(
        modifier
            .padding(horizontal = Gutter)
            .fillMaxWidth()
            .background(Brush.horizontalGradient(listOf(c.gold.copy(alpha = 0.16f), Color.Transparent)))
            .border(1.dp, c.gold),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .press(haptic = true, label = "مجموع سور البقرة: $total", onClick = onClick)
                .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            OctagramMark(c.gold, size = 40.dp)
            Column(Modifier.weight(1f)) {
                Text("مجموع سور البقرة", style = WirdType.body.copy(fontWeight = FontWeight.SemiBold), color = c.ink)
                Text(
                    if (today > 0) "اليوم $today · افتح الحساب" else "رصيدك منذ بدأت · افتح الحساب",
                    style = WirdType.small,
                    color = c.muted,
                )
            }
            Text(total.toString(), style = WirdType.stat.copy(fontFamily = Alexandria, fontWeight = FontWeight.Black), color = c.gold)
        }
        Box(
            Modifier
                .padding(horizontal = 16.dp)
                .fillMaxWidth()
                .height(3.dp)
                .background(c.gold.copy(alpha = 0.22f)),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(f)
                    .height(3.dp)
                    .background(c.gold),
            )
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 10.dp, top = 8.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                if (next != null) "بقي ${next.count - total} لمنزلة «${next.title}»" else "أتممتَ كل المنازل",
                style = WirdType.small,
                color = c.muted,
                modifier = Modifier.weight(1f),
            )
            Box(
                Modifier
                    .heightIn(min = 44.dp)
                    .background(c.gold)
                    .press(haptic = true, label = "سجّل قراءة بقرة الآن", onClick = onQuickAdd)
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("+ قرأتُها الآن", style = WirdType.label.copy(fontWeight = FontWeight.Bold), color = c.paper)
            }
        }
    }
}

/** جملة تشجيع قصيرة بنجمة ذهبية، تتبدّل بحسب حال يومك. */
@Composable
fun NudgeLine(text: String, modifier: Modifier = Modifier) {
    val c = Wird.colors
    Row(
        modifier
            .padding(horizontal = Gutter)
            .fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        OctagramMark(c.gold, size = 18.dp)
        Text(text, style = WirdType.note.copy(fontSize = 13.sp), color = c.ink, modifier = Modifier.weight(1f))
    }
}

/** دعاء بعد القراءة في إطار ذهبي هادئ، يظهر بعد تسجيل بقرة اليوم. */
@Composable
fun DuaBlock(dua: HadithText, modifier: Modifier = Modifier) {
    val c = Wird.colors
    Column(
        modifier
            .padding(horizontal = Gutter)
            .fillMaxWidth()
            .background(c.gold.copy(alpha = 0.08f))
            .border(1.dp, c.gold.copy(alpha = 0.5f))
            .padding(horizontal = 20.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("دعاء بعد القراءة", style = WirdType.small.copy(fontWeight = FontWeight.Medium), color = c.gold)
        Spacer(Modifier.height(8.dp))
        Text(
            "«${dua.text}»",
            style = WirdType.quran.copy(fontSize = 21.sp, lineHeight = 38.sp),
            color = c.ink,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(4.dp))
        Text(dua.source, style = WirdType.small, color = c.muted)
    }
}

/** نمط هندسي من نجوم ثمانية متراصّة يخفت نحو الأسفل: خلفية خافتة لرأس الصفحة الرئيسية. */
@Composable
fun IslamicPattern(modifier: Modifier = Modifier) {
    val c = Wird.colors
    val base = if (c.isDark) 0.11f else 0.15f
    Canvas(modifier) {
        val step = 46.dp.toPx()
        val yStep = step * 0.8f
        val radius = 15.dp.toPx()
        val stroke = 0.8.dp.toPx()
        val rows = (size.height / yStep).toInt() + 1
        val cols = (size.width / step).toInt() + 2
        for (row in 0..rows) {
            val fade = 1f - row.toFloat() / (rows + 1)
            val color = c.gold.copy(alpha = base * fade * fade)
            val shift = if (row % 2 == 0) 0f else step / 2f
            for (col in 0..cols) {
                octagram(Offset(col * step + shift, row * yStep), radius, color, strokeWidth = stroke)
            }
        }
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
