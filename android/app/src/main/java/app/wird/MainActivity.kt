package app.wird

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import app.wird.ui.WirdRoot
import app.wird.ui.WirdViewModel
import app.wird.ui.theme.WirdTheme

class MainActivity : ComponentActivity() {
    private val vm: WirdViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            WirdTheme {
                WirdRoot(vm)
            }
        }
    }
}
