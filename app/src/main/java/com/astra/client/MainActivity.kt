package com.astra.client

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
    private val bg = Color.rgb(10, 12, 19)
    private val panel = Color.rgb(19, 23, 34)
    private val accent = Color.rgb(104, 129, 255)
    private val muted = Color.rgb(157, 166, 190)
    private var startAfterPermission = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        render()
    }

    override fun onResume() {
        super.onResume()
        if (startAfterPermission && Settings.canDrawOverlays(this)) {
            startAfterPermission = false
            startOverlay()
        }
    }

    private fun render() {
        val scroll = ScrollView(this).apply {
            setBackgroundColor(bg)
            isFillViewport = true
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(30), dp(22), dp(26))
            setBackgroundColor(bg)
        }
        scroll.addView(root)

        val mark = TextView(this).apply {
            text = "A"
            textSize = 22f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = rounded(accent, dp(17))
        }
        root.addView(mark, LinearLayout.LayoutParams(dp(52), dp(52)))

        root.addView(label("ASTRA CLIENT", 26f, Color.WHITE, true).apply {
            setPadding(0, dp(20), 0, dp(4))
        })
        root.addView(label("A lightweight floating module overlay", 14f, muted, false))

        val status = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(panel, dp(18))
            setPadding(dp(16), dp(15), dp(16), dp(15))
        }
        status.addView(label("READY TO CONNECT", 12f, accent, true))
        status.addView(label("Works above Minecraft Bedrock using Android's overlay permission. It does not modify the game APK.", 13f, Color.WHITE, false).apply {
            setPadding(0, dp(8), 0, 0)
        })
        root.addView(status, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(24) })

        root.addView(label("MODULES", 12f, muted, true).apply {
            setPadding(0, dp(25), 0, dp(9))
        })
        addModuleCard(root, "Dynamic Crosshair", "A centered crosshair drawn above the game.")
        addModuleCard(root, "Session Timer", "A compact timer that tracks this play session.")
        addModuleCard(root, "Screen Refresh HUD", "Shows your display refresh rate in Hz, not game FPS.")

        val start = actionButton("START FLOATING CLIENT", accent)
        start.setOnClickListener {
            if (Settings.canDrawOverlays(this)) {
                startOverlay()
            } else {
                startAfterPermission = true
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
            }
        }
        root.addView(start, LinearLayout.LayoutParams(-1, dp(54)).apply { topMargin = dp(24) })

        val stop = actionButton("STOP OVERLAY", Color.rgb(48, 55, 75))
        stop.setOnClickListener {
            stopService(Intent(this, OverlayService::class.java))
        }
        root.addView(stop, LinearLayout.LayoutParams(-1, dp(50)).apply { topMargin = dp(10) })

        root.addView(label(
            "REPLACING THE OLD BUTTON\nWhen Minecraft is open, drag the Astra bubble over the old floating badge. The new bubble sits above app windows and catches taps in its area. The old code itself remains inside the supplied APK.",
            12f, muted, false
        ).apply { setPadding(0, dp(22), 0, 0) })

        setContentView(scroll)
    }

    private fun addModuleCard(root: LinearLayout, title: String, detail: String) {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(panel, dp(14))
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }
        card.addView(label(title, 15f, Color.WHITE, true))
        card.addView(label(detail, 12f, muted, false).apply { setPadding(0, dp(5), 0, 0) })
        root.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
    }

    private fun startOverlay() {
        val intent = Intent(this, OverlayService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(intent) else startService(intent)
    }

    private fun label(value: String, size: Float, color: Int, bold: Boolean): TextView = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(color)
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    private fun actionButton(value: String, color: Int): Button = Button(this).apply {
        text = value
        textSize = 12f
        setTextColor(Color.WHITE)
        isAllCaps = false
        typeface = Typeface.DEFAULT_BOLD
        background = rounded(color, dp(15))
        stateListAnimator = null
    }

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = radius.toFloat()
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
