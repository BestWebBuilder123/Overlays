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

    private var panelCategory = "ALL"

    private fun showPanel() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(13), dp(14), dp(12))
            background = GradientDrawable().apply {
                setColor(Color.rgb(11, 15, 24))
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), Color.rgb(57, 72, 94))
            }
            elevation = dp(22).toFloat()
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val brandMark = text("A", 18f, Color.rgb(11, 15, 24), true).apply {
            gravity = Gravity.CENTER
            background = rounded(Color.rgb(169, 239, 103), dp(10))
        }
        header.addView(brandMark, LinearLayout.LayoutParams(dp(38), dp(38)))
        val brand = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), 0, 0, 0)
        }
        brand.addView(text("ASTRA CLIENT", 15f, Color.WHITE, true))
        brand.addView(text("MODULE CONTROL  /  1.4", 8f, Color.rgb(137, 151, 168), true).apply {
            letterSpacing = 0.12f
            setPadding(0, dp(2), 0, 0)
        })
        header.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        val close = text("×", 27f, Color.rgb(185, 198, 218), true).apply {
            gravity = Gravity.CENTER
            setOnClickListener { togglePanel() }
        }
        header.addView(close, LinearLayout.LayoutParams(dp(38), dp(42)))
        root.addView(header)

        val summary = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = rounded(Color.rgb(20, 29, 41), dp(10))
            setPadding(dp(11), dp(9), dp(11), dp(9))
        }
        summary.addView(text("12 MODULES", 9f, Color.rgb(169, 239, 103), true), LinearLayout.LayoutParams(0, -2, 1f))
        summary.addView(text("4 ANDROID  ·  8 IN-GAME PACK", 8f, Color.rgb(157, 171, 190), true))
        root.addView(summary, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })

        val tabs = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(12), 0, dp(10))
        }
        val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        lateinit var drawModuleList: () -> Unit
        fun drawTabBar() {
            tabs.removeAllViews()
            listOf("ALL", "HUD", "SURVIVAL").forEach { category ->
                val selected = panelCategory == category
                val tab = text(category, 9f, if (selected) Color.rgb(11, 15, 24) else Color.rgb(151, 164, 184), true).apply {
                    gravity = Gravity.CENTER
                    background = rounded(if (selected) Color.rgb(169, 239, 103) else Color.rgb(24, 32, 46), dp(8))
                    setPadding(dp(13), dp(10), dp(13), dp(10))
                    setOnClickListener {
                        panelCategory = category
                        drawTabBar()
                        drawModuleList()
                    }
                }
                tabs.addView(tab, LinearLayout.LayoutParams(0, dp(37), 1f).apply {
                    marginEnd = dp(6)
                })
            }
        }
        drawModuleList = {
            body.removeAllViews()
            val entries = listOf(
                Triple("Dynamic Crosshair", "crosshair", "Screen-centre reference  ·  ANDROID"),
                Triple("Session Timer", "timer", "Elapsed session time  ·  ANDROID"),
                Triple("Display Refresh", "refresh", "Phone display refresh rate  ·  ANDROID"),
                Triple("Battery HUD", "battery", "Battery and charging status  ·  ANDROID"),
                Triple("Coordinates", "surv_xyz", "Live X / Y / Z position  ·  IN-GAME PACK"),
                Triple("Chunk Coordinates", "surv_chunk", "Current chunk X / Z  ·  IN-GAME PACK"),
                Triple("Chunk Borders", "surv_chunk_borders", "Particle outline around your chunk  ·  IN-GAME PACK"),
                Triple("Entity Counter", "surv_entities", "Nearby entity count  ·  IN-GAME PACK"),
                Triple("Biome Display", "surv_biome", "Current biome name  ·  IN-GAME PACK"),
                Triple("Dimension Display", "surv_dimension", "Overworld / Nether / End  ·  IN-GAME PACK"),
                Triple("World Clock", "surv_time", "In-game time  ·  IN-GAME PACK"),
                Triple("Light Level", "surv_light", "Current block light level  ·  IN-GAME PACK")
            )
            val visible = entries.filter { (_, key, _) ->
                when (panelCategory) {
                    "HUD" -> key in setOf("crosshair", "timer", "refresh", "battery")
                    "SURVIVAL" -> key.startsWith("surv_")
                    else -> true
                }
            }
            body.addView(text(
                if (panelCategory == "SURVIVAL") "BEDROCK BEHAVIOR PACK MODULES"
                else if (panelCategory == "HUD") "ANDROID OVERLAY MODULES"
                else "MODULE LIBRARY",
                9f, Color.rgb(169, 239, 103), true
            ).apply { setPadding(dp(2), 0, 0, dp(8)) })
            visible.forEach { (title, key, description) ->
                val survival = key.startsWith("surv_")
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(11), dp(10), dp(8), dp(10))
                    background = rounded(Color.rgb(20, 28, 41), dp(11))
                }
                val labels = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                labels.addView(text(title, 12f, Color.WHITE, true))
                labels.addView(text(description, 9f, Color.rgb(145, 159, 179), false).apply {
                    setPadding(0, dp(3), 0, 0)
                })
                card.addView(labels, LinearLayout.LayoutParams(0, -2, 1f))
                val enabled = if (survival) prefs.getBoolean(key, key != "surv_chunk_borders")
                    else prefs.getBoolean(key, false)
                val toggle = Switch(this).apply {
                    isChecked = enabled
                    setOnCheckedChangeListener { _, checked ->
                        prefs.edit().putBoolean(key, checked).apply()
                        if (key == "timer" && checked) {
                            prefs.edit().putLong("timer_start", SystemClock.elapsedRealtime()).apply()
                        }
                        if (!survival) refreshModules()
                    }
                }
                card.addView(toggle)
                body.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(7) })
            }

            if (panelCategory == "HUD") {
                val colorButton = text("CROSSHAIR COLOR  ·  ${colorName()}", 10f, Color.WHITE, true).apply {
                    gravity = Gravity.CENTER
                    background = rounded(Color.rgb(35, 46, 65), dp(10))
                    setPadding(dp(8), dp(12), dp(8), dp(12))
                    setOnClickListener {
                        colorIndex = (colorIndex + 1) % crosshairColors.size
                        prefs.edit().putInt("crosshair_color", colorIndex).apply()
                        updateCrosshairColor()
                        text = "CROSSHAIR COLOR  ·  ${colorName()}"
                    }
                }
                body.addView(colorButton, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4) })
            }
            if (panelCategory == "SURVIVAL") {
                body.addView(text(
                    "These switches choose what goes into your next .mcpack export. They do not inject code into Minecraft.",
                    9f, Color.rgb(137, 151, 168), false
                ).apply { setPadding(dp(2), dp(8), dp(2), dp(4)) })
                val builder = text("OPEN SURVIVAL PACK BUILDER  ↗", 10f, Color.rgb(11, 15, 24), true).apply {
                    gravity = Gravity.CENTER
                    background = rounded(Color.rgb(169, 239, 103), dp(10))
                    setPadding(dp(8), dp(13), dp(8), dp(13))
                    setOnClickListener {
                        startActivity(Intent(this@OverlayService, MainActivity::class.java).apply {
                            putExtra("open_page", "survival")
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        })
                        togglePanel()
                    }
                }
                body.addView(builder, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
            }
        }
        root.addView(tabs)
        drawTabBar()
        drawModuleList()

        val scroll = ScrollView(this).apply {
            isFillViewport = false
            overScrollMode = View.OVER_SCROLL_NEVER
            addView(body)
        }
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val p = overlayParams(dp(390), (resources.displayMetrics.heightPixels * 0.82f).toInt()).apply {
            gravity = Gravity.CENTER
            flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        }
        attach(root, p)
        panel = root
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
