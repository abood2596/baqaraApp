package app.wird.ui.screens

import android.content.Context
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.wird.ui.WirdState
import app.wird.ui.components.Shamsa
import app.wird.ui.components.press
import app.wird.ui.theme.WirdType

/** «الجديد»: يظهر مرة واحدة بعد التحديث لمن له بيانات قبله، ولا يظهر لمن يفتح وِرد أول مرة. */
object News {
    private const val KEY = "news_seen"
    private const val LATEST = 40

    val LINES = listOf(
        "بلا لمس في جيبك" to "العدد من ساعة الهاتف لا من الشاشة. لو جمّد الهاتف التطبيق لحق بما فات.",
        "الجلسة معك" to "شريطها فوق القائمة في كل شاشة، وعلى شاشة القفل وزر السماعة إن كانت بصوت.",
        "تقارير أوضح" to "يومك في شمسة كبيرة، والأسبوع بشمساته، والمس أي عمود لترى عدده.",
        "نسخة خارج التطبيق" to "اختر مجلدًا من الإعدادات، فتُكتب فيه نسخة من بياناتك كل يوم.",
    )

    private fun prefs(c: Context) = c.getSharedPreferences("wird_ui", Context.MODE_PRIVATE)
    fun due(c: Context, s: WirdState): Boolean = prefs(c).getInt(KEY, 0) < LATEST && !(s.isBlank && s.isgTotal == 0L)
    fun seen(c: Context) = prefs(c).edit().putInt(KEY, LATEST).apply()
}

@Composable
internal fun WhatsNew(onPhone: () -> Unit, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .press(label = "إغلاق", onClick = onClose)
            .statusBarsPadding(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        val shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        Column(
            Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .clip(shape)
                .background(INK_FIELD)
                .border(1.dp, Color(0xFFC9992F), shape)
                .press(label = null) {}
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(22.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Shamsa(size = 64.dp, progress = 1f)
                Column {
                    Text("وِرد 4.0", style = WirdType.section.copy(fontSize = 28.sp, lineHeight = 36.sp), color = VELLUM)
                    Text("بياناتك كلها كما هي", style = WirdType.label, color = Color(0xFFE8C77A))
                }
            }
            Spacer(Modifier.height(16.dp))
            News.LINES.forEach { (title, text) ->
                Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.padding(top = 9.dp).size(7.dp).background(Color(0xFFFF6A2B)))
                    Column {
                        Text(title, style = WirdType.title.copy(fontWeight = FontWeight.Bold), color = VELLUM)
                        Text(text, style = WirdType.label.copy(lineHeight = 22.sp), color = Color(0xFFCFC6AE))
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            VellumButton("جهّز هاتفي للجيب", onPhone)
            Spacer(Modifier.height(10.dp))
            DarkButton("لاحقًا", Modifier.fillMaxWidth(), onClick = onClose)
        }
    }
}
