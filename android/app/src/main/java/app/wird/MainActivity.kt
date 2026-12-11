package app.wird

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.wird.ui.theme.Wird
import app.wird.ui.theme.WirdTheme
import app.wird.ui.theme.WirdType

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            WirdTheme {
                Box(Modifier.fillMaxSize().background(Wird.colors.paper), contentAlignment = Alignment.Center) {
                    Text("وِرد", style = WirdType.giant, color = Wird.colors.ink)
                }
            }
        }
    }
}
