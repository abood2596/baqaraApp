package app.wird.pace

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.media.AudioAttributes
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import app.wird.MainActivity
import app.wird.R
import app.wird.data.IsgStore
import app.wird.domain.Istighfar
import app.wird.domain.Pace
import app.wird.domain.PacePhase
import app.wird.domain.PaceSession
import app.wird.domain.PaceStop
import app.wird.notify.Reminders
import app.wird.widget.IstighfarWidget

/**
 * جلسة «بلا لمس»: خدمة أمامية تعدّ بصوتها والشاشة مطفأة، ومعها إشعار للإيقاف والإنهاء.
 * تتوقف وحدها عند الاتصال، وعند بلوغ عدد الجلسة، وعند انفصال السماعة.
 */
class PaceService : Service() {
    private val main = Handler(Looper.getMainLooper())
    private var player: PacePlayer? = null
    private var mixer: PaceMixer? = null
    private var wake: PowerManager.WakeLock? = null
    private var noisy: BroadcastReceiver? = null
    private var focus: AudioFocusRequest? = null
    private val audio by lazy { getSystemService(AudioManager::class.java) }
    private val idle = Runnable { finish(PaceStop.IDLE) }

    /** متى أخذ غيرنا الصوت مؤقتًا. تعود الجلسة وحدها إن رجع الصوت قريبًا. */
    private var lostAt = 0L
    private val late = Runnable { tell(this, PaceStore.session.value) }

    private val renew = Runnable { if (player != null) refresh() }

    /** ثواني الجلسة قبل هذا التشغيل، ومعها ما أُكمل من الساعة أثناءه. يكتبها خيط الصوت أيضًا. */
    @Volatile private var base = 0

    /** شاشة القفل وزر السماعة، للجلسة المسموعة. */
    private var media: PaceMedia? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // أعاد النظام الخدمة بعد أن أغلق التطبيق وسط الجلسة: نخبر صاحبها بدل أن تسكت بلا سبب
        if (intent == null) {
            PaceStore.restore(this)
            // الجلسة لم يُنهِها صاحبها، فنكملها من حيث وصلت الساعة. وإن منعنا النظام أخبرناه بعددها
            if (PaceStore.revivable(this) && front()) {
                revive()
                return if (player != null) START_STICKY else START_NOT_STICKY
            }
            PaceStore.session.value.takeIf { it.phase == PacePhase.DONE && it.stop == PaceStop.KILLED }?.let { tell(this, it) }
            stopSelf()
            return START_NOT_STICKY
        }
        val s = PaceStore.session.value
        // النظام يشترط الإشعار فور بدء الخدمة، قبل أي عمل آخر
        if (!front()) {
            if (s.active) PaceStore.set(this, if (s.count > 0) s.copy(phase = PacePhase.DONE, stop = PaceStop.FAILED) else PaceSession())
            stopSelf()
            return START_NOT_STICKY
        }
        when (intent.action) {
            ACTION_REVIVE -> if (PaceStore.revivable(this)) revive() else if (!s.active) close()
            ACTION_PLAY -> if (s.active && player == null) play(cue = true) else if (!s.active) close()
            ACTION_PAUSE -> if (s.phase == PacePhase.RUNNING) pause(PaceStop.USER) else if (!s.active) close()
            ACTION_FINISH -> finish(PaceStop.USER)
            ACTION_MORE -> more()
            ACTION_TUNE -> tune()
            ACTION_TAKE -> settle(take = true)
            ACTION_LEAVE -> settle(take = false)
            else -> close()
        }
        return if (player != null) START_STICKY else START_NOT_STICKY
    }

    private fun front(): Boolean = runCatching {
        ServiceCompat.startForeground(this, NOTE, note(PaceStore.session.value), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
    }.isSuccess

    /** أغلق الهاتف التطبيق والجلسة قائمة: تعود وحدها. «بدون صوت» يُضاف ما فات، وبصوت يبقى سؤالًا. */
    private fun revive() {
        val s = PaceStore.session.value
        PhoneCare.noteFroze(this, s.missedSec)
        val n = s.copy(phase = PacePhase.PAUSED, stop = null)
        PaceStore.set(this, if (s.muted) n.settled(take = true) else n)
        if (PaceStore.session.value.reached) finish(PaceStop.GOAL) else play(cue = true)
    }

    /** الساعة سبقت الصوت: الهاتف جمّدنا والشاشة مطفأة. يجري على خيط الصوت. */
    private fun gap(m: PaceMixer, p: PacePlayer, ms: Long, started: Int): Long {
        val s = PaceStore.session.value
        val left = if (s.stopAtGoal && s.goal > 0) s.goal - m.scheduled else null
        val g = Pace.gap(ms, s.perMinute, left, Pace.AWAY_SEC - (s.seconds - started))
        PhoneCare.noteFroze(this, (ms / 1000).toInt())
        if (!m.muted) {
            // انقطع الصوت عنك: لا ندري أكملتَ أم وقفت
            if (ms >= Pace.ASK_SEC * 1_000L && g.count > 0) PaceStore.miss(this, g)
            return ms
        }
        if (g.count <= 0) return 0
        val before = s.count
        m.jump(g.count)
        base += g.seconds
        PaceStore.fill(this, g)
        val now = PaceStore.session.value.count
        if (s.goal in (before + 1)..now && !s.stopAtGoal) buzz(twice = true) else if (now / 100 > before / 100) buzz(twice = false)
        main.post {
            if (player === p) if (s.stopAtGoal && s.goal > 0 && m.scheduled >= s.goal) finish(PaceStop.GOAL) else refresh()
        }
        return (g.count * 60_000 / s.perMinute).toLong()
    }

    /** ما فات وقبله صاحبه أو تركه. */
    private fun settle(take: Boolean) {
        val g = PaceStore.settle(this, take)
        if (take) {
            base += g.seconds
            player?.jump(g.count)
        }
        val s = PaceStore.session.value
        if (s.reached && s.active) finish(PaceStop.GOAL) else if (s.active) refresh() else close()
    }

    private fun play(cue: Boolean) {
        main.removeCallbacks(idle)
        main.removeCallbacks(late)
        PaceAudio.silence()
        // ضغط «متابعة» والصوت ما زال عند غيرنا: نطلبه من جديد بدل أن نعدّ فوق مكالمة
        if (lostAt > 0) {
            focus?.let { audio.abandonAudioFocusRequest(it) }
            focus = null
        }
        lostAt = 0
        NotificationManagerCompat.from(this).cancel(NOTE_DONE)
        val cfg = IsgStore.load(this).pace
        // بلا صوت لا نحجز الصوت من أحد: يبقى ما تسمعه يعمل. الاتصال وحده يوقف الجلسة
        if (cfg.muted) {
            focus?.let { audio.abandonAudioFocusRequest(it) }
            focus = null
        }
        if (cfg.muted && audio.mode != AudioManager.MODE_NORMAL || !cfg.muted && focus == null && !takeFocus()) {
            pause(PaceStop.CALL)
            return
        }
        val s = PaceStore.session.value
        val m = runCatching {
            PaceMixer(PaceAudio.bank(this, cfg), s.perMinute, cfg.volume / 100f, s.goal, s.count, cue, stopAtGoal = s.stopAtGoal, muted = cfg.muted)
        }.getOrElse {
            finish(PaceStop.FAILED)
            return
        }
        mixer = m
        val started = s.seconds
        base = started
        lateinit var p: PacePlayer
        p = PacePlayer(
            m,
            onBeat = { n, sec ->
                val total = base + sec
                PaceStore.beat(this, n, total)
                if (n % NOTE_EVERY == 0) {
                    // تحديث واحد ينتظر يكفي: لا تتراكم التحديثات إن انشغل الخيط الرئيسي
                    main.removeCallbacks(renew)
                    main.postDelayed(renew, 200)
                }
                // بلا صوت: هزّة خفيفة كل مئة، وهزّتان عند العدد إن كانت الجلسة تكمل بعده
                if (m.muted) {
                    if (n == s.goal && !s.stopAtGoal) buzz(twice = true) else if (n % 100 == 0) buzz(twice = false)
                }
                // بلا حجز للصوت لا يصلنا خبر الاتصال، فنسأل عنه مع كل عدّة
                if (m.muted && audio.mode != AudioManager.MODE_NORMAL) main.post { if (player === p) pause(PaceStop.CALL) }
                // جلسة بلا حدّ لا تعدّ ساعات وصاحبها نائم
                if (total - started >= Pace.AWAY_SEC && (s.goal <= 0 || !s.stopAtGoal)) main.post { if (player === p) pause(PaceStop.LONG) }
            },
            onEnd = { main.post { if (player === p) finish(PaceStop.GOAL) } },
            onError = { main.post { if (player === p) finish(PaceStop.FAILED) } },
            onGap = { ms -> gap(m, p, ms, started) },
        )
        player = p
        hold(headset = !cfg.muted)
        PaceStore.seen = false
        PaceStore.set(this, s.copy(phase = PacePhase.RUNNING, stop = null, muted = cfg.muted))
        PaceTick.arm(this, PaceStore.session.value)
        if (cfg.muted) {
            media?.release()
            media = null
        } else if (media == null) {
            media = runCatching {
                PaceMedia(
                    this, IsgStore.load(this).settings.form, main,
                    onPlay = { if (PaceStore.session.value.phase == PacePhase.PAUSED && player == null) play(cue = true) },
                    onPause = { if (PaceStore.session.value.phase == PacePhase.RUNNING) pause(PaceStop.USER) },
                    onFinish = { finish(PaceStop.USER) },
                )
            }.getOrNull()
        }
        refresh()
        p.start()
    }

    /** يوقف الصوت ويترك الجلسة قابلة للمتابعة من العدد نفسه. */
    private fun pause(why: PaceStop, keepFocus: Boolean = false) {
        halt(keepFocus)
        val s = PaceStore.session.value
        if (!s.active) return
        PaceStore.set(this, s.copy(phase = PacePhase.PAUSED, stop = why))
        when {
            why == PaceStop.USER -> cue()
            // انقطاع قد ينتهي بعد لحظة: نخبرك إن لم تعد وحدها
            keepFocus -> {
                getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "wird:pace-stop").acquire(LATE_MS * 2)
                main.postDelayed(late, LATE_MS)
            }
            else -> tell(this, PaceStore.session.value)
        }
        refresh()
        main.removeCallbacks(idle)
        main.postDelayed(idle, IDLE_MS)
    }

    private fun finish(why: PaceStop) {
        halt()
        val s = PaceStore.session.value
        if (s.active) {
            if (s.count > 0) {
                // بلغته الساعة وفي الطريق عدّة أو اثنتان لم تُعلنا بعد
                val n = if (why == PaceStop.GOAL && s.stopAtGoal && s.goal > 0) maxOf(s.count, s.goal) else s.count
                PaceStore.set(this, s.copy(phase = PacePhase.DONE, stop = why, count = n))
                if (why == PaceStop.USER) cue()
                tell(this, PaceStore.session.value)
            } else {
                PaceStore.clear(this)
            }
        }
        close()
    }

    /** يكمل جلسة انتهت من عددها نفسه، بلا حدّ هذه المرة. */
    private fun more() {
        val s = PaceStore.session.value
        if (s.phase == PacePhase.DONE) PaceStore.set(this, s.copy(phase = PacePhase.PAUSED, stop = null, stopAtGoal = false))
        if (PaceStore.session.value.active && player == null) play(cue = true) else if (!PaceStore.session.value.active) close()
    }

    private fun tune() {
        val cfg = IsgStore.load(this).pace
        val m = mixer
        if (m != null && m.muted != cfg.muted) {
            // تبديل الصوت وسط الجلسة: نبدأ المشغّل من العدد نفسه
            halt()
            play(cue = false)
            return
        }
        m?.let {
            it.perMinute = PaceStore.session.value.perMinute
            it.pulseGain = cfg.volume / 100f
        }
        if (player != null) PaceTick.arm(this, PaceStore.session.value)
        if (PaceStore.session.value.active) refresh() else close()
    }

    private fun halt(keepFocus: Boolean = false) {
        player?.stop()
        player = null
        mixer = null
        PaceTick.cancel(this)
        if (!keepFocus) {
            focus?.let { audio.abandonAudioFocusRequest(it) }
            focus = null
        }
        noisy?.let { runCatching { unregisterReceiver(it) } }
        noisy = null
        wake?.let { if (it.isHeld) it.release() }
        wake = null
    }

    private fun close() {
        main.removeCallbacks(idle)
        main.removeCallbacks(late)
        media?.release()
        media = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        val s = PaceStore.session.value
        halt()
        media?.release()
        media = null
        main.removeCallbacksAndMessages(null)
        // إن أنهى النظام الخدمة أثناء العدّ يبقى العدد محفوظًا
        if (s.active) PaceStore.set(this, PaceStore.session.value.recovered())
        super.onDestroy()
    }

    private fun buzz(twice: Boolean) {
        runCatching {
            val v = getSystemService(Vibrator::class.java) ?: return
            val effect = if (twice) {
                VibrationEffect.createWaveform(longArrayOf(0, 180, 140, 180), -1)
            } else {
                VibrationEffect.createOneShot(180, VibrationEffect.DEFAULT_AMPLITUDE)
            }
            // بصفة تنبيه، وإلا أهملها النظام والشاشة مطفأة
            @Suppress("DEPRECATION")
            v.vibrate(effect, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).build())
        }
    }

    private fun cue() = runCatching {
        val cfg = IsgStore.load(this).pace
        if (!cfg.muted) PaceAudio.play(PaceAudio.clips(this, cfg.pulseSet).pause, PaceMixer.CUE_GAIN)
    }

    /** يحجز الصوت لنا، ويوقف الجلسة إن أخذه اتصال أو تطبيق آخر. رنّة رسالة قصيرة لا توقفها. */
    private fun takeFocus(): Boolean {
        if (audio.mode != AudioManager.MODE_NORMAL) return false
        val r = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(PaceAudio.attributes)
            .setOnAudioFocusChangeListener({ change ->
                when (change) {
                    AudioManager.AUDIOFOCUS_LOSS -> if (player != null) pause(PaceStop.CALL)
                    // انقطاع مؤقت (رنّة، رسالة صوتية): نبقي طلب الصوت لنعرف متى يعود
                    AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> if (player != null) {
                        pause(PaceStop.CALL, keepFocus = true)
                        lostAt = SystemClock.elapsedRealtime()
                    }
                    AudioManager.AUDIOFOCUS_GAIN -> {
                        val s = PaceStore.session.value
                        val back = lostAt > 0 && SystemClock.elapsedRealtime() - lostAt <= BACK_MS
                        lostAt = 0
                        if (back && player == null && s.phase == PacePhase.PAUSED && s.stop == PaceStop.CALL) play(cue = true)
                    }
                }
            }, main)
            .build()
        if (audio.requestAudioFocus(r) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return false
        focus = r
        return true
    }

    /** يبقي المعالج مستيقظًا والشاشة مطفأة، ويراقب انفصال السماعة. */
    private fun hold(headset: Boolean) {
        wake = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "wird:pace")
            .apply { setReferenceCounted(false); acquire(MAX_MS) }
        if (!headset) return
        val r = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (player != null) pause(PaceStop.HEADSET)
            }
        }
        ContextCompat.registerReceiver(
            this, r, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY), ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        noisy = r
    }

    private fun refresh() {
        runCatching { media?.update(PaceStore.session.value) }
        if (!Reminders.canNotify(this)) return
        try {
            NotificationManagerCompat.from(this).notify(NOTE, note(PaceStore.session.value))
        } catch (_: SecurityException) {
        }
    }

    private fun note(s: PaceSession): Notification {
        channel(this)
        val running = s.phase == PacePhase.RUNNING
        val b = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notify)
            .setColor(ORANGE)
            .setContentTitle(if (running) "جلسة بلا لمس" else "الجلسة متوقفة")
            .setContentText("${Istighfar.num(s.count)} · ${Pace.ofGoal(s.count, s.goal)} · ${Pace.label(s.perMinute)} في الدقيقة")
            .setContentIntent(open(this))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        if (s.goal > 0) b.setProgress(s.goal, s.count.coerceAtMost(s.goal), false)
        if (running) b.addAction(R.drawable.ic_pace_pause, "إيقاف", action(ACTION_PAUSE, 1)) else b.addAction(R.drawable.ic_pace_play, "متابعة", action(ACTION_PLAY, 2))
        b.addAction(R.drawable.ic_pace_finish, "إنهاء", action(ACTION_FINISH, 3))
        media?.let { b.setStyle(androidx.media.app.NotificationCompat.MediaStyle().setMediaSession(it.token).setShowActionsInCompactView(0, 1)) }
        return b.build()
    }

    private fun action(name: String, code: Int): PendingIntent = PendingIntent.getService(
        this, code, Intent(this, PaceService::class.java).setAction(name),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    companion object {
        private const val CHANNEL = "pace"
        private const val CHANNEL_STOP = "pace_stop"
        private const val NOTE = 230
        private const val NOTE_DONE = 231
        private const val NOTE_EVERY = 10
        private const val IDLE_MS = 15 * 60_000L
        private const val LATE_MS = 5_000L
        private const val BACK_MS = 3 * 60_000L
        private const val MAX_MS = 6 * 60 * 60_000L
        private const val ORANGE = 0xFFFF5A1F.toInt()
        internal const val ACTION_PLAY = "app.wird.PACE_PLAY"
        internal const val ACTION_PAUSE = "app.wird.PACE_PAUSE"
        internal const val ACTION_FINISH = "app.wird.PACE_FINISH"
        internal const val ACTION_MORE = "app.wird.PACE_MORE"
        private const val ACTION_TUNE = "app.wird.PACE_TUNE"
        internal const val ACTION_REVIVE = "app.wird.PACE_REVIVE"
        internal const val ACTION_TAKE = "app.wird.PACE_TAKE"
        internal const val ACTION_LEAVE = "app.wird.PACE_LEAVE"

        private fun channel(context: Context) {
            context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(
                NotificationChannel(CHANNEL, "جلسة بلا لمس", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "عدد الجلسة وأزرار إيقافها أثناء العدّ والشاشة مطفأة"
                    setShowBadge(false)
                },
            )
            context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(
                NotificationChannel(CHANNEL_STOP, "توقف جلسة بلا لمس", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "يخبرك فورًا إن توقفت الجلسة من غير يدك، ولماذا"
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0, 180, 120, 180)
                    setSound(null, null)
                    setShowBadge(false)
                },
            )
        }

        private fun open(context: Context): PendingIntent = PendingIntent.getActivity(
            context, NOTE,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(IstighfarWidget.EXTRA_OPEN, "pace:-1"),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        /**
         * توقفت من غير يدك: إشعار يظهر فوق الشاشة ويهزّ الهاتف، وفيه السبب والعدد وزر المتابعة.
         * وإن أنهيتَها أنت فإشعار هادئ يذكّرك بالحفظ.
         */
        private fun tell(context: Context, s: PaceSession) {
            if (!Reminders.canNotify(context)) return
            val loud = s.stop != PaceStop.USER && s.stop != PaceStop.IDLE
            channel(context)
            val why = s.stop?.text ?: "انتهت الجلسة"
            val n = NotificationCompat.Builder(context, if (loud) CHANNEL_STOP else CHANNEL)
                .setSmallIcon(R.drawable.ic_notify)
                .setColor(ORANGE)
                .setContentTitle(if (s.phase == PacePhase.DONE) "انتهت الجلسة عند ${Istighfar.num(s.count)}" else "توقفت الجلسة عند ${Istighfar.num(s.count)}")
                .setContentText("$why. العدد محفوظ.")
                .setStyle(NotificationCompat.BigTextStyle().bigText("$why. العدد محفوظ، ويمكنك أن تكمل من مكانه."))
                .setContentIntent(open(context))
                .setAutoCancel(true)
                .setPriority(if (loud) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_LOW)
                .setSilent(!loud)
                .addAction(0, "أكمل", again(context))
                .build()
            try {
                NotificationManagerCompat.from(context).notify(NOTE_DONE, n)
            } catch (_: SecurityException) {
            }
        }

        /** «أكمل» من الإشعار: الخدمة قد تكون أُغلقت، فتبدأ من جديد في الواجهة الأمامية. */
        private fun again(context: Context): PendingIntent = PendingIntent.getForegroundService(
            context, 4, Intent(context, PaceService::class.java).setAction(ACTION_MORE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        /** يبدأ جلسة جديدة. لا يبدأ فوق جلسة قائمة أو جلسة لم تُحفظ. */
        fun begin(context: Context, s: PaceSession) {
            if (PaceStore.session.value.phase != PacePhase.IDLE) return
            NotificationManagerCompat.from(context).cancel(NOTE_DONE)
            PaceStore.set(context, s.copy(phase = PacePhase.PAUSED, count = 0, seconds = 0, stop = null, startAt = System.currentTimeMillis(), endAt = 0, filled = 0, missed = 0, missedSec = 0, mark = 0))
            send(context, ACTION_PLAY)
        }

        fun resume(context: Context) = send(context, ACTION_PLAY)
        fun pause(context: Context) = send(context, ACTION_PAUSE)
        fun finish(context: Context) = send(context, ACTION_FINISH)

        /** يكمل جلسة انتهت قبل أن تُحفظ. */
        fun more(context: Context) = send(context, ACTION_MORE)

        /** ما فات والهاتف يجمّد التطبيق: يُضاف أو يُترك. */
        fun settle(context: Context, take: Boolean) {
            if (PaceStore.session.value.active) send(context, if (take) ACTION_TAKE else ACTION_LEAVE) else PaceStore.settle(context, take)
        }

        /** يعيد جلسة أغلقها الهاتف. إن منعه النظام بقيت محفوظة وأخبرنا صاحبها. */
        internal fun revive(context: Context) {
            val ok = runCatching {
                ContextCompat.startForegroundService(context, Intent(context, PaceService::class.java).setAction(ACTION_REVIVE))
            }.isSuccess
            if (!ok) tell(context, PaceStore.session.value)
        }

        /** كتم أو إرجاع الصوت أثناء الجلسة، بعد حفظه في الإعدادات. */
        fun sound(context: Context) {
            if (PaceStore.session.value.phase == PacePhase.RUNNING) send(context, ACTION_TUNE)
        }

        /** سرعة أو علوّ جديد أثناء الجلسة. */
        fun tune(context: Context, perMinute: Double) {
            PaceStore.pace(context, perMinute)
            if (PaceStore.session.value.phase == PacePhase.RUNNING) send(context, ACTION_TUNE)
        }

        /** بعد حفظ الجلسة أو تركها: تعود الصفحة إلى البداية. */
        fun clear(context: Context) {
            NotificationManagerCompat.from(context).cancel(NOTE_DONE)
            PaceStore.clear(context)
        }

        private fun send(context: Context, action: String) {
            val i = Intent(context, PaceService::class.java).setAction(action)
            val ok = runCatching { ContextCompat.startForegroundService(context, i) }.isSuccess
            if (!ok) {
                val s = PaceStore.session.value
                if (s.active) PaceStore.set(context, if (s.count > 0) s.copy(phase = PacePhase.DONE, stop = PaceStop.FAILED) else PaceSession())
            }
        }
    }
}
