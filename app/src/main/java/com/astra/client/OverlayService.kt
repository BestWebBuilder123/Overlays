package com.astra.client

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

class OverlayService : Service() {
    private lateinit var wm: WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private val prefs by lazy { getSharedPreferences("astra_modules", MODE_PRIVATE) }
    private var bubble: TextView? = null
    private var bubbleX = 0
    private var bubbleY = 0
    private var panel: View? = null
    private var crosshair: CrosshairView? = null
    private var timerHud: TextView? = null
    private var refreshHud: TextView? = null
    private var batteryHud: TextView? = null
    private var timerStart = 0L
    private var colorIndex = 0
    private val crosshairColors = intArrayOf(Color.WHITE, Color.CYAN, Color.YELLOW, Color.MAGENTA, Color.GREEN)

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        colorIndex = prefs.getInt("crosshair_color", 0).coerceIn(crosshairColors.indices)
        startForeground(NOTIFICATION_ID, buildNotification())
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        showBubble()
        refreshModules()
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        removeView(panel)
        removeView(bubble)
        removeView(crosshair)
        removeView(timerHud)
        removeView(refreshHud)
        removeView(batteryHud)
        panel = null
        bubble = null
        crosshair = null
        timerHud = null
        refreshHud = null
        super.onDestroy()
    }

    private fun buildNotification(): Notification {
        val channelId = "astra_overlay"
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(channelId, "Astra floating client", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val openIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            Notification.Builder(this, channelId) else Notification.Builder(this)
        return builder
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle("Astra Client is running")
            .setContentText("Tap the floating A button to open modules")
            .setContentIntent(openIntent)
            .setOngoing(true)
            .build()
    }

    private fun showBubble() {
        if (bubble != null) return
        val view = TextView(this).apply {
            text = "A"
            textSize = 19f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            elevation = dp(12).toFloat()
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.rgb(91, 116, 255))
                setStroke(dp(2), Color.rgb(190, 200, 255))
            }
        }
        val p = overlayParams(dp(54), dp(54)).apply {
            gravity = Gravity.TOP or Gravity.LEFT
            x = resources.displayMetrics.widthPixels - dp(70)
            y = dp(125)
        }
        bubbleX = p.x
        bubbleY = p.y
        attach(view, p)
        bubble = view

        var downRawX = 0f
        var downRawY = 0f
        var startX = p.x
        var startY = p.y
        var moved = false
        val touchSlop = dp(7)
        view.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    startX = p.x
                    startY = p.y
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY
                    if (kotlin.math.abs(dx) > touchSlop || kotlin.math.abs(dy) > touchSlop) moved = true
                    if (moved) {
                        p.x = (startX + dx).toInt().coerceIn(0, resources.displayMetrics.widthPixels - dp(54))
                        p.y = (startY + dy).toInt().coerceAtLeast(dp(12))
                        bubbleX = p.x
                        bubbleY = p.y
                        safeUpdate(view, p)
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) togglePanel()
                    true
                }
                else -> true
            }
        }
    }

    private fun togglePanel() {
        if (panel != null) {
            removeView(panel)
            panel = null
        } else {
            showPanel()
        }
    }

    private fun showPanel() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = GradientDrawable().apply {
                setColor(Color.rgb(17, 21, 34))
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), Color.rgb(69, 83, 130))
            }
            elevation = dp(18).toFloat()
        }
        val heading = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        heading.addView(text("ASTRA  /  MODULES", 13f, Color.WHITE, true), LinearLayout.LayoutParams(0, dp(36), 1f))
        val close = text("×", 25f, Color.rgb(175, 188, 230), true).apply {
            gravity = Gravity.CENTER
            setOnClickListener { togglePanel() }
        }
        heading.addView(close, LinearLayout.LayoutParams(dp(34), dp(36)))
        root.addView(heading)
        root.addView(text("VISUAL OVERLAY MODULES", 10f, Color.rgb(120, 145, 255), true).apply {
            setPadding(0, dp(2), 0, dp(9))
        })

        addModuleSwitch(root, "Dynamic Crosshair", "crosshair", "Centered aiming reference")
        addModuleSwitch(root, "Session Timer", "timer", "Time since this session started")
        addModuleSwitch(root, "Screen Refresh HUD", "refresh", "Display refresh rate in Hz")
        addModuleSwitch(root, "Battery HUD", "battery", "Device battery and charging status")

        val colorButton = text("CROSSHAIR COLOR  ·  ${colorName()}", 11f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            background = rounded(Color.rgb(39, 47, 72), dp(10))
            setPadding(dp(8), dp(11), dp(8), dp(11))
            setOnClickListener {
                colorIndex = (colorIndex + 1) % crosshairColors.size
                prefs.edit().putInt("crosshair_color", colorIndex).apply()
                updateCrosshairColor()
                text = "CROSSHAIR COLOR  ·  ${colorName()}"
            }
        }
        root.addView(colorButton, LinearLayout.LayoutParams(-1, dp(42)).apply { topMargin = dp(8) })
        root.addView(text("Game FPS, coordinates, X-ray, freecam and other game-state features are not available in this external overlay.", 10f, Color.rgb(150, 160, 185), false).apply {
            setPadding(dp(2), dp(9), dp(2), 0)
        })
        root.addView(text("Drag the A bubble to move it. Place it over the old badge to cover it.", 10f, Color.rgb(150, 160, 185), false).apply {
            setPadding(dp(2), dp(9), dp(2), 0)
        })

        val scroll = ScrollView(this).apply { isFillViewport = false; addView(root) }
        val p = overlayParams(dp(280), -2).apply {
            gravity = Gravity.TOP or Gravity.LEFT
            x = (bubbleX + dp(58)).coerceAtMost(resources.displayMetrics.widthPixels - dp(292)).coerceAtLeast(dp(8))
            y = (bubbleY + dp(2)).coerceAtLeast(dp(12))
        }
        attach(scroll, p)
        panel = scroll
    }

    private fun addModuleSwitch(root: LinearLayout, title: String, key: String, description: String) {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(8), dp(8), dp(7))
            background = rounded(Color.rgb(27, 33, 51), dp(11))
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val labels = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        labels.addView(text(title, 12f, Color.WHITE, true))
        labels.addView(text(description, 10f, Color.rgb(145, 155, 180), false).apply {
            setPadding(0, dp(2), 0, 0)
        })
        row.addView(labels, LinearLayout.LayoutParams(0, -2, 1f))
        val toggle = Switch(this).apply {
            isChecked = prefs.getBoolean(key, false)
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean(key, checked).apply()
                if (key == "timer" && checked) {
                    prefs.edit().putLong("timer_start", SystemClock.elapsedRealtime()).apply()
                }
                refreshModules()
            }
        }
        row.addView(toggle)
        card.addView(row)
        root.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(7) })
    }

    private fun refreshModules() {
        val crossOn = prefs.getBoolean("crosshair", false)
        if (crossOn && crosshair == null) showCrosshair()
        if (!crossOn && crosshair != null) {
            removeView(crosshair)
            crosshair = null
        }

        val timerOn = prefs.getBoolean("timer", false)
        if (timerOn && timerHud == null) showTimer()
        if (!timerOn && timerHud != null) {
            removeView(timerHud)
            timerHud = null
        }
        if (timerOn) updateTimer()

        val refreshOn = prefs.getBoolean("refresh", false)
        if (refreshOn && refreshHud == null) showRefreshRate()
        if (!refreshOn && refreshHud != null) {
            removeView(refreshHud)
            refreshHud = null
        }
        if (refreshOn) updateRefreshRate()

        val batteryOn = prefs.getBoolean("battery", false)
        if (batteryOn && batteryHud == null) showBattery()
        if (!batteryOn && batteryHud != null) {
            handler.removeCallbacks(batteryTick)
            removeView(batteryHud)
            batteryHud = null
        }
        if (batteryOn && batteryHud != null) {
            handler.removeCallbacks(batteryTick)
            handler.post(batteryTick)
        }
    }

    private fun showCrosshair() {
        val view = CrosshairView(this)
        crosshair = view
        val p = overlayParams(-1, -1).apply {
            gravity = Gravity.TOP or Gravity.LEFT
            flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        }
        attach(view, p)
    }

    private fun updateCrosshairColor() {
        crosshair?.invalidate()
    }

    private inner class CrosshairView(context: Context) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = dp(2).toFloat()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            paint.color = crosshairColors[colorIndex]
            val cx = width / 2f
            val cy = height / 2f
            val gap = dp(5).toFloat()
            val len = dp(8).toFloat()
            canvas.drawLine(cx - gap - len, cy, cx - gap, cy, paint)
            canvas.drawLine(cx + gap, cy, cx + gap + len, cy, paint)
            canvas.drawLine(cx, cy - gap - len, cx, cy - gap, paint)
            canvas.drawLine(cx, cy + gap, cx, cy + gap + len, paint)
            paint.style = Paint.Style.FILL
            canvas.drawCircle(cx, cy, dp(2).toFloat(), paint)
            paint.style = Paint.Style.STROKE
        }
    }

    private fun showTimer() {
        val view = text("SESSION 00:00", 11f, Color.WHITE, true).apply {
            setPadding(dp(10), dp(7), dp(10), dp(7))
            background = rounded(Color.argb(220, 18, 24, 39), dp(9))
        }
        timerHud = view
        attach(view, overlayParams(-2, -2).apply {
            gravity = Gravity.TOP or Gravity.LEFT
            x = dp(12)
            y = dp(34)
        })
        timerStart = prefs.getLong("timer_start", SystemClock.elapsedRealtime())
        updateTimer()
    }

    private val timerTick = object : Runnable {
        override fun run() {
            val view = timerHud ?: return
            val elapsed = ((SystemClock.elapsedRealtime() - timerStart).coerceAtLeast(0L) / 1000L)
            val hours = elapsed / 3600
            val minutes = (elapsed % 3600) / 60
            val seconds = elapsed % 60
            view.text = if (hours > 0) "%02d:%02d:%02d".format(hours, minutes, seconds)
                else "%02d:%02d".format(minutes, seconds)
            handler.postDelayed(this, 1000)
        }
    }

    private fun updateTimer() {
        timerStart = prefs.getLong("timer_start", SystemClock.elapsedRealtime())
        handler.removeCallbacks(timerTick)
        if (timerHud != null) handler.post(timerTick)
    }

    private fun showRefreshRate() {
        val view = text("DISPLAY -- HZ", 11f, Color.WHITE, true).apply {
            setPadding(dp(10), dp(7), dp(10), dp(7))
            background = rounded(Color.argb(220, 18, 24, 39), dp(9))
        }
        refreshHud = view
        attach(view, overlayParams(-2, -2).apply {
            gravity = Gravity.TOP or Gravity.RIGHT
            x = dp(12)
            y = dp(34)
        })
        updateRefreshRate()
    }

    private fun updateRefreshRate() {
        val view = refreshHud ?: return
        val rate = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) display?.refreshRate
            else windowManagerDefaultRefresh()
        view.text = "DISPLAY ${"%.0f".format(rate ?: 0f)} HZ"
        handler.postDelayed({
            if (refreshHud === view) updateRefreshRate()
        }, 2000)
    }

    private fun showBattery() {
        val view = text("BATTERY --%", 11f, Color.WHITE, true).apply {
            setPadding(dp(10), dp(7), dp(10), dp(7))
            background = rounded(Color.argb(220, 18, 24, 39), dp(9))
        }
        batteryHud = view
        attach(view, overlayParams(-2, -2).apply {
            gravity = Gravity.BOTTOM or Gravity.LEFT
            x = dp(12)
            y = dp(42)
        })
    }

    private val batteryTick = object : Runnable {
        override fun run() {
            val view = batteryHud ?: return
            val battery = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            val percent = if (level >= 0 && scale > 0) (level * 100) / scale else -1
            val status = battery?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
            view.text = if (percent >= 0) {
                if (charging) "BATTERY " + percent + "% · CHARGING" else "BATTERY " + percent + "%"
            } else {
                "BATTERY --%"
            }
            handler.postDelayed(this, 15000)
        }
    }

    @Suppress("DEPRECATION")
    private fun windowManagerDefaultRefresh(): Float? = wm.defaultDisplay?.refreshRate

    @Suppress("DEPRECATION")
    private fun overlayWindowType(): Int = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE

    private fun attach(view: View, params: WindowManager.LayoutParams) {
        try {
            wm.addView(view, params)
        } catch (error: Exception) {
            Toast.makeText(
                this,
                "Overlay could not be displayed: " + (error.message ?: "system error"),
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun safeUpdate(view: View, params: WindowManager.LayoutParams) {
        try { wm.updateViewLayout(view, params) } catch (_: Exception) { }
    }

    private fun removeView(view: View?) {
        if (view == null) return
        try { wm.removeView(view) } catch (_: Exception) { }
    }

    private fun overlayParams(width: Int, height: Int) = WindowManager.LayoutParams(
        width,
        height,
        overlayWindowType(),
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT
    )

    private fun text(value: String, size: Float, color: Int, bold: Boolean) = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(color)
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = radius.toFloat()
    }

    private fun colorName(): String = when (crosshairColors[colorIndex]) {
        Color.WHITE -> "WHITE"
        Color.CYAN -> "CYAN"
        Color.YELLOW -> "YELLOW"
        Color.MAGENTA -> "MAGENTA"
        else -> "GREEN"
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    companion object {
        private const val NOTIFICATION_ID = 811
    }
}
