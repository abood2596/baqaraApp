package app.wird.pace

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Handler
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeCanvas
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import app.wird.R
import app.wird.domain.Istighfar
import app.wird.domain.Pace
import app.wird.domain.PacePhase
import app.wird.domain.PaceSession
import app.wird.ui.components.drawShamsa
import app.wird.ui.components.interlace
import app.wird.ui.components.shamsaPalette
import app.wird.ui.theme.DarkColors

/**
 * الجلسة المسموعة كما يراها الهاتف: بطاقة على شاشة القفل فيها العدد والشمسة وزر الإيقاف،
 * وزر السماعة يوقفها ويكملها والهاتف في جيبك.
 * أما «بدون صوت» فلا بطاقة لها: قد تكون تسمع شيئًا آخر، ولا نأخذ منه زر سماعتك.
 */
class PaceMedia(context: Context, private val form: String, handler: Handler, onPlay: () -> Unit, onPause: () -> Unit, onFinish: () -> Unit) {
    private val session = MediaSessionCompat(context, "wird.pace").apply {
        setCallback(
            object : MediaSessionCompat.Callback() {
                override fun onPlay() = onPlay()
                override fun onPause() = onPause()
                override fun onStop() = onFinish()
                override fun onCustomAction(action: String?, extras: android.os.Bundle?) {
                    if (action == FINISH) onFinish()
                }
            },
            handler,
        )
        isActive = true
    }
    val token: MediaSessionCompat.Token get() = session.sessionToken

    private val finish = PlaybackStateCompat.CustomAction.Builder(FINISH, "إنهاء", R.drawable.ic_pace_finish).build()

    fun update(s: PaceSession) {
        // بعدد تقف عنده الجلسة أو ترنّ: شريط التقدّم على مدّته
        val goalMs = if (s.goal > 0 && s.count < s.goal && s.perMinute > 0) (s.goal * 60_000 / s.perMinute).toLong() else -1L
        val at = if (s.perMinute > 0) (s.count * 60_000 / s.perMinute).toLong() else 0L
        session.setMetadata(
            MediaMetadataCompat.Builder()
                .putString(MediaMetadataCompat.METADATA_KEY_TITLE, form)
                .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, "${Istighfar.num(s.count)} · ${Pace.ofGoal(s.count, s.goal)}")
                .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, goalMs)
                .putBitmap(MediaMetadataCompat.METADATA_KEY_ALBUM_ART, art)
                .build(),
        )
        val running = s.phase == PacePhase.RUNNING
        session.setPlaybackState(
            PlaybackStateCompat.Builder()
                .setState(if (running) PlaybackStateCompat.STATE_PLAYING else PlaybackStateCompat.STATE_PAUSED, at, if (running) 1f else 0f)
                .setActions(
                    PlaybackStateCompat.ACTION_PLAY or PlaybackStateCompat.ACTION_PAUSE or
                        PlaybackStateCompat.ACTION_PLAY_PAUSE or PlaybackStateCompat.ACTION_STOP,
                )
                .addCustomAction(finish)
                .build(),
        )
    }

    fun release() {
        session.isActive = false
        session.release()
    }

    companion object {
        private const val FINISH = "app.wird.FINISH"
        private const val SIDE = 420

        /** شمسة وِرد على أرضية الحبر، تُرسم مرة واحدة. */
        internal val art: Bitmap by lazy {
            val bmp = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888)
            CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(bmp).asComposeCanvas(), Size(SIDE.toFloat(), SIDE.toFloat())) {
                drawRect(Color(0xFF14211C))
                interlace(Color(0xFFC9A24E).copy(alpha = 0.16f), 56f, 1.4f, fadeDown = false)
                translate(SIDE / 2f, SIDE / 2f) {
                    scale(SIDE / 244f, SIDE / 244f, pivot = Offset.Zero) { drawShamsa(shamsaPalette(DarkColors), ornate = true, plate = false) }
                }
            }
            bmp
        }
    }
}
