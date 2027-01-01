package app.wird

import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import app.wird.pace.PaceMedia
import app.wird.widget.IstighfarWidget

/** ضغطة طويلة على أيقونة وِرد: جلسة بلا لمس، أو البقرة من حيث وقفت. */
object Shortcuts {
    fun publish(context: Context) {
        fun item(id: String, label: String, route: String, icon: IconCompat) = ShortcutInfoCompat.Builder(context, id)
            .setShortLabel(label)
            .setIcon(icon)
            .setIntent(
                Intent(context, MainActivity::class.java).setAction(Intent.ACTION_VIEW)
                    .putExtra(IstighfarWidget.EXTRA_OPEN, route)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            )
            .build()
        ShortcutManagerCompat.setDynamicShortcuts(
            context,
            listOf(
                item("pace", "استغفار بلا لمس", "pace:-1", IconCompat.createWithAdaptiveBitmap(PaceMedia.art)),
                item("baqara", "أكمل البقرة", "baqara", IconCompat.createWithResource(context, R.mipmap.ic_launcher)),
            ),
        )
    }
}
