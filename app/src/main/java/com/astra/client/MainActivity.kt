package com.astra.client

import android.app.Activity
import android.content.ActivityNotFoundException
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
import android.widget.Toast

class MainActivity : Activity() {
    private val bg = Color.rgb(10, 12, 19)
    private val panel = Color.rgb(19, 23, 34)
    private val accent = Color.rgb(104, 129, 255)
    private val muted = Color.rgb(157, 166, 190)
    private var startAfterPermission = false
    private var launchAfterPermission = false
    private var minecraftStatusView: TextView? = null
    private var openMinecraftButton: Button? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        render()
    }

    override fun onResume() {
        super.onResume()
        if (startAfterPermission) {
            startAfterPermission = false
            if (Settings.canDrawOverlays(this)) startOverlay()
        }
        if (launchAfterPermission) {
            launchAfterPermission = false
            if (Settings.canDrawOverlays(this)) startOverlay()
            launchMinecraft()
        }
        refreshMinecraftStatus()
    }

    @Deprecated("Deprecated in Android API")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_EXPORT_SURVIVAL || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        try {
            contentResolver.openOutputStream(uri)?.use { output ->
                SurvivalPack.writeTo(output)
            } ?: throw IllegalStateException("Could not open the selected destination")
            Toast.makeText(this, "Astra Survival pack exported. Opening Minecraft import…", Toast.LENGTH_LONG).show()
            val openPack = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/octet-stream")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            try {
                startActivity(openPack)
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(this, "Pack saved. Open AstraSurvival.mcpack from Files and choose Minecraft.", Toast.LENGTH_LONG).show()
            }
        } catch (error: Exception) {
            Toast.makeText(this, "Export failed: ${error.message ?: "unknown error"}", Toast.LENGTH_LONG).show()
        }
    }

    private fun render() {
        val scroll = ScrollView(this).apply {
            setBackgroundColor(bg)
            isFillViewport = true
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(30), dp(22), dp(28))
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
            setPadding(0, dp(18), 0, dp(4))
        })
        root.addView(label("Bedrock companion overlay", 14f, muted, false))

        val gameCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(panel, dp(18))
            setPadding(dp(16), dp(15), dp(16), dp(15))
        }
        gameCard.addView(label("MINECRAFT BEDROCK", 12f, accent, true))
        minecraftStatusView = label("Checking for Minecraft…", 13f, Color.WHITE, false).apply {
            setPadding(0, dp(8), 0, 0)
        }
        gameCard.addView(minecraftStatusView)
        openMinecraftButton = actionButton("OPEN MINECRAFT", accent).apply {
            setOnClickListener { handleOpenMinecraft() }
        }
        gameCard.addView(openMinecraftButton, LinearLayout.LayoutParams(-1, dp(50)).apply {
            topMargin = dp(14)
        })
        root.addView(gameCard, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(24) })

        val survivalCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(panel, dp(18))
            setPadding(dp(16), dp(15), dp(16), dp(15))
        }
        survivalCard.addView(label("SURVIVAL  /  WORLD HUD", 12f, accent, true))
        survivalCard.addView(label(
            "Coordinates · Chunk coordinates · Nearby entity count · Biome · Dimension · Time of day · Light level",
            13f, Color.WHITE, true
        ).apply { setPadding(0, dp(8), 0, dp(5)) })
        survivalCard.addView(label(
            "Exports an optional Bedrock behavior pack. Import it into Minecraft, then enable it in the world’s Behavior Packs settings. The HUD runs in-game through the official Script API.",
            12f, muted, false
        ))
        val exportSurvival = actionButton("EXPORT SURVIVAL ADD-ON  ·  .MCPACK", accent)
        exportSurvival.setOnClickListener {
            val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "application/octet-stream"
                putExtra(Intent.EXTRA_TITLE, "AstraSurvival.mcpack")
            }
            startActivityForResult(intent, REQUEST_EXPORT_SURVIVAL)
        }
        survivalCard.addView(exportSurvival, LinearLayout.LayoutParams(-1, dp(48)).apply {
            topMargin = dp(13)
        })
        survivalCard.addView(label(
            "CHUNK BORDER LINES  ·  Not available through the stable Bedrock Script API. Chunk coordinates are included instead.",
            11f, Color.rgb(235, 173, 120), false
        ).apply { setPadding(0, dp(10), 0, 0) })
        root.addView(survivalCard, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(22) })

        root.addView(label("AVAILABLE OVERLAY MODULES  ·  4", 12f, muted, true).apply {
            setPadding(0, dp(25), 0, dp(9))
        })
        addModuleCard(root, "Dynamic Crosshair", "A screen-centre visual marker. It is not connected to Minecraft aim data.", true)
        addModuleCard(root, "Session Timer", "Tracks elapsed time from when the module is enabled.", true)
        addModuleCard(root, "Display Refresh HUD", "Shows the Android display refresh rate in Hz, not Minecraft FPS.", true)
        addModuleCard(root, "Battery HUD", "Shows device battery percentage and charging status.", true)

        root.addView(label("NOT AVAILABLE IN THIS BUILD", 12f, muted, true).apply {
            setPadding(0, dp(22), 0, dp(9))
        })
        val unavailable = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(panel, dp(14))
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }
        unavailable.addView(label("Game FPS · Coordinates · X-Ray / ESP · Freecam · Reach · Auto-click", 13f, Color.WHITE, true))
        unavailable.addView(label(
            "These require integration with Minecraft itself. They are intentionally shown as unavailable, not as pretend switches.",
            12f, muted, false
        ).apply { setPadding(0, dp(7), 0, 0) })
        root.addView(unavailable, LinearLayout.LayoutParams(-1, -2))

        val start = actionButton("START FLOATING OVERLAY", Color.rgb(48, 55, 75))
        start.setOnClickListener {
            if (Settings.canDrawOverlays(this)) {
                startOverlay()
                Toast.makeText(this, "Astra overlay started", Toast.LENGTH_SHORT).show()
            } else {
                startAfterPermission = true
                requestOverlayPermission()
            }
        }
        root.addView(start, LinearLayout.LayoutParams(-1, dp(52)).apply { topMargin = dp(20) })

        val stop = actionButton("STOP OVERLAY", Color.rgb(48, 55, 75))
        stop.setOnClickListener {
            stopService(Intent(this, OverlayService::class.java))
            Toast.makeText(this, "Astra overlay stopped", Toast.LENGTH_SHORT).show()
        }
        root.addView(stop, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(9) })

        root.addView(label(
            "Astra runs as a separate Android overlay. It does not inject code into Minecraft or change the supplied game APK. Grant “Display over other apps” permission for the HUD modules to appear.",
            12f, muted, false
        ).apply { setPadding(0, dp(18), 0, 0) })

        refreshMinecraftStatus()
        setContentView(scroll)
    }

    private fun handleOpenMinecraft() {
        if (!isMinecraftInstalled()) {
            refreshMinecraftStatus()
            Toast.makeText(this, "Minecraft Bedrock was not detected on this device.", Toast.LENGTH_LONG).show()
            return
        }
        if (!Settings.canDrawOverlays(this)) {
            launchAfterPermission = true
            requestOverlayPermission()
            return
        }
        startOverlay()
        launchMinecraft()
    }

    private fun launchMinecraft() {
        val intent = findMinecraftLaunchIntent()
        if (intent == null) {
            refreshMinecraftStatus()
            Toast.makeText(this, "Minecraft is installed but has no launchable activity.", Toast.LENGTH_LONG).show()
            return
        }
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "Could not open Minecraft.", Toast.LENGTH_LONG).show()
        }
    }

    private fun isMinecraftInstalled(): Boolean =
        findMinecraftLaunchIntent() != null

    private fun refreshMinecraftStatus() {
        val installed = isMinecraftInstalled()
        minecraftStatusView?.text = if (installed) {
            "Detected · Minecraft Bedrock is installed."
        } else {
            "Not detected · Install Minecraft Bedrock first."
        }
        openMinecraftButton?.isEnabled = installed
        openMinecraftButton?.alpha = if (installed) 1f else 0.45f
    }

    private fun requestOverlayPermission() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName")
        )
        startActivity(intent)
    }

    private fun addModuleCard(root: LinearLayout, title: String, detail: String, available: Boolean) {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(panel, dp(14))
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(label(title, 15f, Color.WHITE, true), LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(label(
            if (available) "AVAILABLE" else "UNAVAILABLE",
            9f,
            if (available) Color.rgb(132, 220, 170) else Color.rgb(235, 173, 120),
            true
        ))
        card.addView(header)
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

    private fun findMinecraftLaunchIntent(): Intent? =
        MINECRAFT_PACKAGES.firstNotNullOfOrNull { packageName ->
            packageManager.getLaunchIntentForPackage(packageName)
        }

    companion object {
        private const val REQUEST_EXPORT_SURVIVAL = 410
        private val MINECRAFT_PACKAGES = arrayOf("sdevtech.original", "com.mojang.minecraftpe")
    }
}
