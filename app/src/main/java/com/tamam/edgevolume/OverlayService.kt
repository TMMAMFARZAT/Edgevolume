package com.tamam.edgevolume

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Foreground service that draws two floating volume buttons (+ / −) on the screen edge.
 */
class OverlayService : Service() {

    private lateinit var wm: WindowManager
    private lateinit var audio: AudioManager
    private lateinit var prefs: Prefs
    private val handler = Handler(Looper.getMainLooper())

    private var root: View? = null
    private var params: WindowManager.LayoutParams? = null
    private var grip: TextView? = null
    private var repeatTask: Runnable? = null
    private val resetGrip = Runnable { grip?.text = GRIP_TEXT }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        audio = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        prefs = Prefs(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            prefs.enabled = false
            stopSelf()
            return START_NOT_STICKY
        }
        startInForeground()
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        // (Re)build the overlay with the current settings.
        removeOverlay()
        buildOverlay()
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        removeOverlay()
        super.onDestroy()
    }

    // ---------------------------------------------------------------- notification

    private fun startInForeground() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, getString(R.string.channel_name), NotificationManager.IMPORTANCE_MIN)
        )
        val openApp = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, OverlayService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification: Notification = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_volume)
            .setContentTitle(getString(R.string.notif_title))
            .setContentText(getString(R.string.notif_text))
            .setContentIntent(openApp)
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, getString(R.string.stop), stop).build())
            .build()

        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    // ---------------------------------------------------------------- overlay

    private fun dp(v: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()

    @SuppressLint("ClickableViewAccessibility")
    private fun addOverlay() {
        val size = dp(prefs.sizeDp)          // button length
        val width = dp(prefs.widthDp)        // button width
        val textBase = minOf(size, width)
        val gripH = dp(22).coerceAtMost(size)
        val alpha = (prefs.opacity * 255 / 100).coerceIn(30, 255)
        val baseColor = Prefs.COLORS.getOrElse(prefs.colorIndex) { Prefs.COLORS[0] }
        val color = Color.argb(alpha, Color.red(baseColor), Color.green(baseColor), Color.blue(baseColor))
        val right = prefs.rightSide
        val r = minOf(width, size) / 2f

        // Rounded only on the side facing the screen centre.
        fun bg(top: Boolean, bottom: Boolean) = GradientDrawable().apply {
            setColor(color)
            val radii = if (right) {
                floatArrayOf(
                    if (top) r else 0f, if (top) r else 0f,   // top-left
                    0f, 0f,                                   // top-right
                    0f, 0f,                                   // bottom-right
                    if (bottom) r else 0f, if (bottom) r else 0f // bottom-left
                )
            } else {
                floatArrayOf(
                    0f, 0f,
                    if (top) r else 0f, if (top) r else 0f,
                    if (bottom) r else 0f, if (bottom) r else 0f,
                    0f, 0f
                )
            }
            cornerRadii = radii
        }

        fun button(label: String, top: Boolean, bottom: Boolean) = TextView(this).apply {
            text = label
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_PX, textBase * 0.6f)
            gravity = Gravity.CENTER
            background = bg(top, bottom)
            layoutParams = LinearLayout.LayoutParams(width, size)
            contentDescription = label
        }

        val up = button("+", top = true, bottom = false)
        val down = button("−", top = false, bottom = true)
        val gripView = TextView(this).apply {
            text = GRIP_TEXT
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_PX, textBase * 0.32f)
            gravity = Gravity.CENTER
            background = bg(top = false, bottom = false)
            layoutParams = LinearLayout.LayoutParams(width, gripH)
        }
        grip = gripView

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(up)
            addView(gripView)
            addView(down)
        }

        val screenH = resources.displayMetrics.heightPixels
        val totalH = size * 2 + gripH
        val startY = if (prefs.posY < 0) screenH / 3 else prefs.posY

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or (if (right) Gravity.RIGHT else Gravity.LEFT)
            x = 0
            y = startY.coerceIn(0, (screenH - totalH).coerceAtLeast(0))
        }

        up.setOnTouchListener(repeatListener(AudioManager.ADJUST_RAISE))
        down.setOnTouchListener(repeatListener(AudioManager.ADJUST_LOWER))
        gripView.setOnTouchListener(dragListener(lp, totalH))

        wm.addView(layout, lp)
        root = layout
        params = lp
    }

    /** +/− buttons drawn in one of the modern styles, floating a little away from the edge. */
    @SuppressLint("ClickableViewAccessibility")
    private fun addStyledButtons(style: String) {
        val len = dp(prefs.sizeDp)
        val wid = dp(prefs.widthDp)
        val gripH = dp(22)
        val accent = prefs.accent()
        val right = prefs.rightSide
        val d = resources.displayMetrics.density

        val up = ButtonFaceView(this, style, true, accent).apply {
            layoutParams = LinearLayout.LayoutParams(wid, len); contentDescription = "+"
        }
        val down = ButtonFaceView(this, style, false, accent).apply {
            layoutParams = LinearLayout.LayoutParams(wid, len); contentDescription = "−"
        }
        val gripView = TextView(this).apply {
            text = GRIP_TEXT
            setTextColor(if (style == "capsule") Color.rgb(120, 120, 128) else accent)
            setShadowLayer(3 * d, 0f, 0f, if (style == "capsule") Color.TRANSPARENT else Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(wid, gripH)
        }
        grip = gripView

        val layout = object : LinearLayout(this) {
            override fun onDraw(canvas: android.graphics.Canvas) {
                if (style == "capsule") {
                    ButtonPainter.drawCapsuleBody(canvas, android.graphics.RectF(0f, 0f, width.toFloat(), height.toFloat()), accent, d)
                }
                super.onDraw(canvas)
            }
        }.apply {
            orientation = LinearLayout.VERTICAL
            setWillNotDraw(false)
            setLayerType(View.LAYER_TYPE_SOFTWARE, null)
            addView(up); addView(gripView); addView(down)
            alpha = (prefs.opacity / 100f).coerceIn(0.15f, 1f)
        }

        val screenH = resources.displayMetrics.heightPixels
        val totalH = len * 2 + gripH
        val startY = if (prefs.posY < 0) screenH / 3 else prefs.posY
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or (if (right) Gravity.RIGHT else Gravity.LEFT)
            x = dp(6)
            y = startY.coerceIn(0, (screenH - totalH).coerceAtLeast(0))
        }

        up.setOnTouchListener(repeatListener(AudioManager.ADJUST_RAISE))
        down.setOnTouchListener(repeatListener(AudioManager.ADJUST_LOWER))
        gripView.setOnTouchListener(dragListener(lp, totalH))

        wm.addView(layout, lp)
        root = layout
        params = lp
    }

    private fun vibrate() {
        runCatching {
            val vib = if (Build.VERSION.SDK_INT >= 31)
                (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as android.os.VibratorManager).defaultVibrator
            else @Suppress("DEPRECATION") (getSystemService(Context.VIBRATOR_SERVICE) as android.os.Vibrator)
            vib.vibrate(android.os.VibrationEffect.createOneShot(45, android.os.VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    private fun buildOverlay() {
        val style = prefs.buttonStyle
        when {
            style in Styles.TOUCH_STYLES -> addTouchStrip(style)
            style == "classic" -> addOverlay()
            else -> addStyledButtons(style)
        }
    }

    /** While moving: follow the finger sideways too. */
    private fun followX(lp: WindowManager.LayoutParams, rawX: Float) {
        val sw = resources.displayMetrics.widthPixels
        val vw = root?.width ?: 0
        lp.x = (if (prefs.rightSide) sw - rawX - vw / 2f else rawX - vw / 2f).toInt().coerceIn(0, (sw - vw).coerceAtLeast(0))
    }

    /** On release: snap to the nearest edge (switching sides if the finger crossed the middle). */
    private fun finishMove(lp: WindowManager.LayoutParams, rawX: Float, baseX: Int) {
        prefs.posY = lp.y
        val toRight = rawX > resources.displayMetrics.widthPixels / 2f
        if (toRight != prefs.rightSide) {
            prefs.rightSide = toRight
            handler.post { removeOverlay(); buildOverlay() }
        } else {
            lp.x = baseX
            root?.let { runCatching { wm.updateViewLayout(it, lp) } }
        }
    }

    private fun removeOverlay() {
        handler.removeCallbacks(hideCircle)
        removeCircle()
        root?.let { runCatching { wm.removeView(it) } }
        root = null
        params = null
        grip = null
    }

    /** Tap = one step, hold = keep changing (like the physical keys). */
    private fun repeatListener(direction: Int) = View.OnTouchListener { v, e ->
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                v.alpha = 0.6f
                adjust(direction, v)
                val task = object : Runnable {
                    override fun run() {
                        adjust(direction, v)
                        handler.postDelayed(this, 120)
                    }
                }
                repeatTask = task
                handler.postDelayed(task, 450)
                true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                v.alpha = 1f
                repeatTask?.let { handler.removeCallbacks(it) }
                repeatTask = null
                if (e.actionMasked == MotionEvent.ACTION_UP) v.performClick()
                true
            }
            else -> true
        }
    }

    /** The stream the last key press actually changed (media by default, like Samsung's volume keys). */
    private var lastStream = AudioManager.STREAM_MUSIC
    private val watchedStreams = intArrayOf(
        AudioManager.STREAM_MUSIC, AudioManager.STREAM_RING, AudioManager.STREAM_VOICE_CALL,
        AudioManager.STREAM_NOTIFICATION, AudioManager.STREAM_ALARM, AudioManager.STREAM_SYSTEM
    )

    private fun snapshot(): IntArray = IntArray(watchedStreams.size) { audio.getStreamVolume(watchedStreams[it]) }

    private fun adjust(direction: Int, v: View) {
        val flags = if (prefs.showSystemPanel) AudioManager.FLAG_SHOW_UI else 0
        val before = snapshot()
        // Same behaviour as the hardware keys (the system picks the stream).
        audio.adjustSuggestedStreamVolume(direction, AudioManager.USE_DEFAULT_STREAM_TYPE, flags)
        if (prefs.haptic) v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        detectStream(before)
        showLevel()
        // The volume change can land a moment later on some phones: check again shortly.
        handler.postDelayed({ detectStream(before); showLevel() }, 120)
    }

    /** Find which stream changed; if none changed (already at max/min) keep the previous one. */
    private fun detectStream(before: IntArray) {
        val after = snapshot()
        for (i in watchedStreams.indices) {
            if (after[i] != before[i]) { lastStream = watchedStreams[i]; return }
        }
        if (audio.isMusicActive) lastStream = AudioManager.STREAM_MUSIC
    }

    private fun currentPercent(): Int {
        val max = audio.getStreamMaxVolume(lastStream).coerceAtLeast(1)
        return audio.getStreamVolume(lastStream) * 100 / max
    }

    /** Show the level: circle in the screen centre, or % on the middle strip. */
    private fun showLevel() {
        val pct = currentPercent()
        if (prefs.showCircle) {
            showCircle(pct)
        } else if (!prefs.showSystemPanel && grip != null) {
            grip?.text = "$pct%"
            handler.removeCallbacks(resetGrip)
            handler.postDelayed(resetGrip, 1200)
        }
    }

    // ---------------------------------------------------------------- centre circle

    private var circle: IndicatorView? = null
    private val hideCircle = Runnable {
        circle?.animate()?.alpha(0f)?.setDuration(250)?.withEndAction { removeCircle() }?.start()
    }

    private fun showCircle(pct: Int) {
        val view = circle ?: run {
            val style = prefs.indicatorStyle
            val (wDp, hDp) = Styles.indicatorSizeDp(style)
            val v = IndicatorView(this, style, prefs.accent())
            val lp = WindowManager.LayoutParams(
                dp(wDp), dp(hDp),
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                PixelFormat.TRANSLUCENT
            ).apply { gravity = Gravity.CENTER }
            runCatching { wm.addView(v, lp) }
            circle = v
            v
        }
        view.animate().cancel()
        view.alpha = 1f
        view.percent = pct
        handler.removeCallbacks(hideCircle)
        handler.postDelayed(hideCircle, 1300)
    }

    private fun removeCircle() {
        circle?.let { runCatching { wm.removeView(it) } }
        circle = null
    }

    /** Drag the middle strip to move the buttons up/down along the edge. */
    private fun dragListener(lp: WindowManager.LayoutParams, totalH: Int): View.OnTouchListener {
        var startRawY = 0f
        var startY = 0
        val baseX = lp.x
        return View.OnTouchListener { v, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startRawY = e.rawY
                    startY = lp.y
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val maxY = (resources.displayMetrics.heightPixels - totalH).coerceAtLeast(0)
                    lp.y = (startY + (e.rawY - startRawY).toInt()).coerceIn(0, maxY)
                    followX(lp, e.rawX)
                    root?.let { runCatching { wm.updateViewLayout(it, lp) } }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    finishMove(lp, e.rawX, baseX)
                    v.performClick()
                    true
                }
                else -> true
            }
        }
    }

    // ---------------------------------------------------------------- touch (swipe) mode

    /**
     * A thin strip on the screen edge: swipe up = louder, swipe down = quieter.
     * Long-press (without moving) then drag = move the strip up/down.
     */
    @SuppressLint("ClickableViewAccessibility")
    private fun addTouchStrip(style: String) {
        val width = dp((prefs.widthDp * 2 / 5).coerceAtLeast(6))
        val height = dp(prefs.sizeDp * 4)
        val alpha = (prefs.opacity * 255 / 100).coerceIn(10, 255)
        val baseColor = Prefs.COLORS.getOrElse(prefs.colorIndex) { Prefs.COLORS[0] }
        val color = Color.argb(alpha, Color.red(baseColor), Color.green(baseColor), Color.blue(baseColor))
        val right = prefs.rightSide

        val strip = StripView(this, style, color).apply {
            layoutParams = android.view.ViewGroup.LayoutParams(width, height)
        }

        val screenH = resources.displayMetrics.heightPixels
        val startY = if (prefs.posY < 0) screenH / 3 else prefs.posY
        val lp = WindowManager.LayoutParams(
            width, height,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or (if (right) Gravity.RIGHT else Gravity.LEFT)
            x = 0
            y = startY.coerceIn(0, (screenH - height).coerceAtLeast(0))
        }

        // Finger travel for one volume step: sensitivity 1 → 40dp … 10 → 8dp
        val step = dp(44 - prefs.sensitivity.coerceIn(1, 10) * 36 / 10)
        val slop = dp(18)          // finger may wobble a bit while holding
        var downRawY = 0f
        var lastStepY = 0f
        var startY0 = 0
        var moved = false
        var moveMode = false
        val longPress = Runnable {
            moveMode = true
            // Clear "you can move it now" feedback: vibrate + make the strip wider and solid.
            strip.alpha = 1f
            strip.scaleX = 1.8f
            vibrate()
            strip.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        }

        strip.setOnTouchListener { v, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawY = e.rawY; lastStepY = e.rawY; startY0 = lp.y
                    moved = false; moveMode = false
                    handler.postDelayed(longPress, 450)
                }
                MotionEvent.ACTION_MOVE -> {
                    if (moveMode) {
                        val maxY = (resources.displayMetrics.heightPixels - height).coerceAtLeast(0)
                        lp.y = (startY0 + (e.rawY - downRawY).toInt()).coerceIn(0, maxY)
                        followX(lp, e.rawX)
                        root?.let { runCatching { wm.updateViewLayout(it, lp) } }
                    } else {
                        if (!moved && kotlin.math.abs(e.rawY - downRawY) > slop) {
                            moved = true
                            handler.removeCallbacks(longPress)
                        }
                        val dy = e.rawY - lastStepY
                        if (dy <= -step) {
                            adjust(AudioManager.ADJUST_RAISE, v); lastStepY = e.rawY
                        } else if (dy >= step) {
                            adjust(AudioManager.ADJUST_LOWER, v); lastStepY = e.rawY
                        }
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    handler.removeCallbacks(longPress)
                    if (moveMode) finishMove(lp, e.rawX, 0)
                    moveMode = false
                    strip.scaleX = 1f
                    if (e.actionMasked == MotionEvent.ACTION_UP) v.performClick()
                }
            }
            true
        }

        wm.addView(strip, lp)
        root = strip
        params = lp
    }

    companion object {
        private const val CHANNEL_ID = "overlay"
        private const val NOTIF_ID = 7
        private const val GRIP_TEXT = "⋮⋮"
        const val ACTION_STOP = "com.tamam.edgevolume.STOP"

        fun start(context: Context) {
            context.startForegroundService(Intent(context, OverlayService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, OverlayService::class.java))
        }
    }
}
