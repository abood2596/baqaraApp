package app.wird

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import app.wird.widget.IstighfarWidget
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.wird.ui.WirdRoot
import app.wird.ui.WirdViewModel
import app.wird.ui.theme.WirdTheme

class MainActivity : ComponentActivity() {
    private val vm: WirdViewModel by viewModels()

    /** صفحة من نظام الاستغفار طلبها الويدجت. */
    private val openIsg = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) openIsg.value = intent?.getStringExtra(IstighfarWidget.EXTRA_OPEN)
        setContent {
            val mode by vm.themeMode.collectAsStateWithLifecycle()
            val dark = mode.isDark(isSystemInDarkTheme())
            // أيقونات شريط الحالة والتنقل تتبع مظهر التطبيق لا مظهر الجهاز
            DisposableEffect(dark) {
                val style = if (dark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose {}
            }
            WirdTheme(dark = dark) {
                WirdRoot(vm, open = openIsg.value, onOpened = { openIsg.value = null })
            }
        }
    }

    /** ما تراكم في عدّاد الاستغفار يُحفظ متى غادرت التطبيق. */
    override fun onStop() {
        vm.isgFlush()
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(IstighfarWidget.EXTRA_OPEN)?.let { openIsg.value = it }
    }
}
