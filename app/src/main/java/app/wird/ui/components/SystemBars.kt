package app.wird.ui.components

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/**
 * أيقونات شريط الحالة فوق شاشة لا تشبه مظهر التطبيق (سماء ليلية، مسبحة داكنة، ملجأ برتقالي)،
 * وتعود كما كانت عند مغادرتها. [dark] = أيقونات داكنة لخلفية فاتحة.
 */
@Composable
fun StatusBarIcons(dark: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return
    DisposableEffect(view, dark) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val before = controller?.isAppearanceLightStatusBars
        controller?.isAppearanceLightStatusBars = dark
        onDispose { if (before != null) controller.isAppearanceLightStatusBars = before }
    }
}
