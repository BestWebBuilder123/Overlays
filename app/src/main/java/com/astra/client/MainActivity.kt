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
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private val bg = Color.rgb(8, 11, 16)
    private val surface = Color.rgb(16, 22, 31)
    private val raised = Color.rgb(22, 30, 41)
    private val border = Color.rgb(42, 54, 69)
    private val accent = Color.rgb(169, 239, 103)
    private val textMain = Color.rgb(239, 244, 249)
    private val textMuted = Color.rgb(137, 151, 168)
    private val prefs by lazy { getSharedPreferences("astra_modules", MODE_PRIVATE) }

    private lateinit var pageHost: LinearLayout
    private lateinit var navHost: LinearLayout
    private var currentPage = "home"
    private var pendingOverlayStart = false
    private var moduleQuery = ""
    private var moduleFilter = "ALL"
    private var exportSelection: Set<String> = emptySet()

    private data class ModuleInfo(
        val title: String,
        val description: String,
        val category: String,
        val key: String,
        val kind: String
    )

    private val modules = listOf(
        ModuleInfo("Dynamic Crosshair", "Minimal screen-centre reference. Independent of Minecraft aim data.", "OVERLAY", "crosshair", "overlay"),
        ModuleInfo("Session Timer", "Elapsed time since the timer was switched on.", "OVERLAY", "timer", "overlay"),
        ModuleInfo("Display Refresh", "Shows the phone display refresh rate in Hz, not game FPS.", "OVERLAY", "refresh", "overlay"),
        ModuleInfo("Battery HUD", "Battery percentage and charging state over the game.", "OVERLAY", "battery", "overlay"),
        ModuleInfo("Coordinates", "Live X, Y and Z position in the world.", "SURVIVAL", "surv_xyz", "survival"),
        ModuleInfo("Chunk Coordinates", "Current chunk X and Z coordinates.", "SURVIVAL", "surv_chunk", "survival"),
        ModuleInfo("Chunk Borders", "Particle outline around the current chunk, drawn in-game.", "SURVIVAL", "surv_chunk_borders", "survival"),
        ModuleInfo("Entity Counter", "Nearby entity count within 64 blocks.", "SURVIVAL", "surv_entities", "survival"),
        ModuleInfo("Biome Display", "Shows the biome at your current position.", "SURVIVAL", "surv_biome", "survival"),
        ModuleInfo("Dimension Display", "Shows Overworld, Nether or End.", "SURVIVAL", "surv_dimension", "survival"),
        ModuleInfo("World Clock", "In-game time displayed as a clock.", "SURVIVAL", "surv_time", "survival"),
        ModuleInfo("Light Level", "Current block brightness level.", "SURVIVAL", "surv_light", "survival")
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildShell()
        showPage(intent.getStringExtra("open_page") ?: "home")
    }

    override fun onResume() {
        super.onResume()
        if (pendingOverlayStart) {
            pendingOverlayStart = false
            if (Settings.canDrawOverlays(this)) startOverlay()
        }
        if (::pageHost.isInitialized) showPage(currentPage)
    }

    private fun buildShell() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
        }
        root.addView(buildTopBar(), LinearLayout.LayoutParams(-1, dp(76)))
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            setPadding(0, 0, 0, dp(12))
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        pageHost = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(12), dp(18), dp(18))
        }
        scroll.addView(pageHost)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        navHost = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(8), dp(8), dp(10))
            background = rounded(surface, 0, topCorners = true)
        }
        root.addView(navHost, LinearLayout.LayoutParams(-1, dp(68)))
        setContentView(root)
        renderNavigation()
    }

    private fun buildTopBar(): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(10), dp(18), dp(8))
            setBackgroundColor(bg)
        }
        val mark = TextView(this).apply {
            text = "A"
            textSize = 22f
            typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
            gravity = Gravity.CENTER
            setTextColor(bg)
            background = rounded(accent, dp(13))
        }
        row.addView(mark, LinearLayout.LayoutParams(dp(43), dp(43)))
        val brand = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(11), 0, 0, 0)
        }
        brand.addView(label("ASTRA", 17f, textMain, true))
        brand.addView(label("BEDROCK CLIENT", 9f, textMuted, true).apply {
            letterSpacing = 0.12f
            setPadding(0, dp(2), 0, 0)
        })
        row.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(label("1.4.0", 10f, textMuted, true).apply {
            background = rounded(raised, dp(8))
            setPadding(dp(9), dp(6), dp(9), dp(6))
        })
        return row
    }

    private fun renderNavigation() {
        navHost.removeAllViews()
        val items = listOf("home" to "HOME", "modules" to "MODULES", "survival" to "SURVIVAL", "settings" to "SETTINGS")
        items.forEach { (id, title) ->
            val selected = currentPage == id
            val item = TextView(this).apply {
                text = title
                textSize = 9f
                gravity = Gravity.CENTER
                typeface = Typeface.DEFAULT_BOLD
                letterSpacing = 0.06f
                setTextColor(if (selected) accent else textMuted)
                background = if (selected) rounded(Color.rgb(31, 43, 35), dp(11)) else null
                setOnClickListener { showPage(id) }
            }
            navHost.addView(item, LinearLayout.LayoutParams(0, dp(46), 1f).apply {
                marginStart = dp(3)
                marginEnd = dp(3)
            })
        }
    }

    private fun showPage(page: String) {
        currentPage = page
        pageHost.removeAllViews()
        when (page) {
            "home" -> renderHome()
            "modules" -> renderModules()
            "survival" -> renderSurvival()
            "settings" -> renderSettings()
        }
        renderNavigation()
    }

    private fun renderHome() {
        pageHost.addView(label("CONTROL CENTRE", 10f, accent, true).apply { letterSpacing = 0.16f })
        pageHost.addView(label("Your world. Your setup.", 26f, textMain, true).apply {
            setPadding(0, dp(8), 0, dp(4))
        })
        pageHost.addView(label("A clean control panel for your Bedrock toolkit.", 13f, textMuted, false))
        val hero = card()
        hero.addView(label("MINECRAFT BEDROCK", 10f, accent, true))
        val installed = isMinecraftInstalled()
        hero.addView(label(if (installed) "GAME DETECTED" else "GAME NOT DETECTED", 19f, textMain, true).apply {
            setPadding(0, dp(9), 0, dp(3))
        })
        hero.addView(label(
            if (installed) "Minecraft has a launchable app on this device."
            else "Install or restore Minecraft to use the launch shortcut.",
            12f, textMuted, false
        ))
        val launch = primaryButton(if (installed) "LAUNCH MINECRAFT  ↗" else "CHECK MINECRAFT")
        hero.addView(launch, LinearLayout.LayoutParams(-1, dp(47)).apply { topMargin = dp(15) })
        launch.setOnClickListener { launchMinecraft() }
        pageHost.addView(hero, spacedTop(20))

        val activeOverlay = modules.count { it.kind == "overlay" && prefs.getBoolean(it.key, false) }
        val selectedSurvival = survivalSelection().size
        val stats = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        stats.addView(statCard(activeOverlay.toString().padStart(2, '0'), "OVERLAY ON"), LinearLayout.LayoutParams(0, -2, 1f))
        stats.addView(statCard(selectedSurvival.toString().padStart(2, '0'), "SURVIVAL SELECTED"), LinearLayout.LayoutParams(0, -2, 1f).apply {
            marginStart = dp(9)
        })
        pageHost.addView(stats, spacedTop(11))

        pageHost.addView(sectionHeading("YOUR TOOLKIT", "12 modules in the library"), spacedTop(23))
        pageHost.addView(actionRow("Browse module library", "Search, filter and configure modules", "OPEN") {
            showPage("modules")
        }, spacedTop(10))
        pageHost.addView(actionRow("Survival HUD pack", "Choose in-game information and export a .mcpack", "OPEN") {
            showPage("survival")
        }, spacedTop(8))
        pageHost.addView(actionRow("Overlay controls", "Floating HUD tools that run outside Minecraft", "SETUP") {
            moduleFilter = "OVERLAY"
            showPage("modules")
        }, spacedTop(8))

        pageHost.addView(label("BUILT TO BE HONEST", 10f, textMuted, true).apply {
            letterSpacing = 0.13f
        }, spacedTop(25))
        pageHost.addView(label(
            "Astra separates Android overlays from actual in-world add-on features. In-game modules are exported as a Bedrock behavior pack and must be enabled in the world settings.",
            12f, textMuted, false
        ).apply { setPadding(0, dp(7), 0, 0) })
    }

    private fun renderModules() {
        pageHost.addView(pageTitle("Module library", "Search the toolkit. Toggle what you want to use."))
        val search = EditText(this).apply {
            hint = "Search modules"
            setHintTextColor(textMuted)
            setTextColor(textMain)
            textSize = 14f
            setSingleLine(true)
            background = rounded(raised, dp(12))
            setPadding(dp(14), 0, dp(14), 0)
        }
        pageHost.addView(search, spacedTop(14).apply { height = dp(48) })

        val chips = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val chipRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("ALL", "OVERLAY", "SURVIVAL", "FAVORITES").forEach { key ->
            val chip = TextView(this).apply {
                text = key
                textSize = 10f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setTextColor(if (moduleFilter == key) bg else textMuted)
                background = rounded(if (moduleFilter == key) accent else raised, dp(9))
                setPadding(dp(13), dp(10), dp(13), dp(10))
                setOnClickListener {
                    moduleFilter = key
                    renderModules()
                }
            }
            chipRow.addView(chip, LinearLayout.LayoutParams(-2, dp(38)).apply { marginEnd = dp(7) })
        }
        chips.addView(chipRow)
        pageHost.addView(chips, spacedTop(12))
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        pageHost.addView(list, spacedTop(12))
        fun populate(query: String) {
            list.removeAllViews()
            val filtered = modules.filter { module ->
                val filterMatch = when (moduleFilter) {
                    "OVERLAY" -> module.kind == "overlay"
                    "SURVIVAL" -> module.kind == "survival"
                    "FAVORITES" -> favorites().contains(module.key)
                    else -> true
                }
                filterMatch && (module.title.contains(query, true) || module.description.contains(query, true))
            }
            if (filtered.isEmpty()) list.addView(emptyState("No modules found", "Try another search or category."))
            else filtered.forEach { module -> list.addView(moduleCard(module), spacedTop(8)) }
        }
        populate(moduleQuery)
        search.setText(moduleQuery)
        search.setSelection(search.text.length)
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                moduleQuery = s?.toString() ?: ""
                populate(moduleQuery)
            }
            override fun afterTextChanged(s: Editable?) = Unit
        })
    }

    private fun renderSurvival() {
        pageHost.addView(pageTitle("Survival", "Build the HUD that appears inside your world."))
        val intro = card()
        intro.addView(label("IN-GAME BEHAVIOR PACK", 10f, accent, true))
        intro.addView(label("Your survival info, on screen.", 20f, textMain, true).apply {
            setPadding(0, dp(8), 0, dp(5))
        })
        intro.addView(label(
            "Select the modules below, export the pack, open it with Minecraft, then activate Astra Survival HUD in the world's Behavior Packs menu.",
            12f, textMuted, false
        ))
        pageHost.addView(intro, spacedTop(15))
        pageHost.addView(sectionHeading("WORLD INFORMATION", "Included in next export"), spacedTop(20))
        modules.filter { it.kind == "survival" }.forEach { module ->
            pageHost.addView(moduleCard(module), spacedTop(8))
        }
        val export = primaryButton("EXPORT SELECTED MODULES  ·  .MCPACK")
        pageHost.addView(export, spacedTop(16).apply { height = dp(52) })
        export.setOnClickListener { exportSurvivalPack() }
        pageHost.addView(label(
            "Chunk Borders draws a lightweight particle outline around your current chunk. Particle visibility can vary by device and game settings.",
            11f, textMuted, false
        ).apply { setPadding(dp(2), dp(10), dp(2), 0) })
        pageHost.addView(label(
            "This is an add-on, not native injection. It works only in worlds where the pack is enabled and where scripting add-ons are allowed.",
            11f, textMuted, false
        ).apply { setPadding(dp(2), dp(8), dp(2), 0) })
    }

    private fun renderSettings() {
        pageHost.addView(pageTitle("Settings", "Permissions, overlay and client information."))
        pageHost.addView(settingCard(
            "Display over other apps",
            "Required only for the floating Android overlay tools.",
            if (Settings.canDrawOverlays(this)) "GRANTED" else "OPEN SETTINGS"
        ) {
            if (!Settings.canDrawOverlays(this)) requestOverlayPermission()
            else Toast.makeText(this, "Overlay permission is already enabled.", Toast.LENGTH_SHORT).show()
        }, spacedTop(15))
        pageHost.addView(settingCard(
            "Start floating overlay",
            "Launches the movable Astra button and overlay HUD.",
            "START"
        ) { startOverlayWithPermission() }, spacedTop(8))
        pageHost.addView(settingCard(
            "Stop floating overlay",
            "Stops the Android overlay service.",
            "STOP"
        ) {
            stopService(Intent(this, OverlayService::class.java))
            Toast.makeText(this, "Overlay stopped.", Toast.LENGTH_SHORT).show()
        }, spacedTop(8))
        pageHost.addView(settingCard(
            "Reset module selections",
            "Turns off overlay tools and restores default Survival selections.",
            "RESET"
        ) {
            modules.filter { it.kind == "overlay" }.forEach { prefs.edit().putBoolean(it.key, false).apply() }
            modules.filter { it.kind == "survival" }.forEach { prefs.edit().remove(it.key).apply() }
            Toast.makeText(this, "Module selections reset.", Toast.LENGTH_SHORT).show()
            showPage("settings")
        }, spacedTop(8))
        pageHost.addView(label(
            "ASTRA CLIENT 1.4.0\nAndroid companion + optional Bedrock behavior pack.",
            11f, textMuted, false
        ).apply { setPadding(dp(2), dp(22), dp(2), 0) })
    }

    private fun moduleCard(module: ModuleInfo): View {
        val outer = card()
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val labels = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        labels.addView(label(module.title, 14f, textMain, true))
        labels.addView(label(module.description, 11f, textMuted, false).apply {
            setPadding(0, dp(4), 0, 0)
        })
        header.addView(labels, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(label(if (module.kind == "overlay") "ANDROID" else "IN-GAME", 8f, accent, true).apply {
            background = rounded(Color.rgb(30, 43, 34), dp(6))
            setPadding(dp(7), dp(5), dp(7), dp(5))
        })
        outer.addView(header)
        val footer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(10), 0, 0)
        }
        footer.addView(label(
            if (module.kind == "overlay") "Floating overlay module" else "Selected for next Survival pack export",
            10f, textMuted, false
        ), LinearLayout.LayoutParams(0, -2, 1f))
        val isFavorite = favorites().contains(module.key)
        footer.addView(TextView(this).apply {
            text = if (isFavorite) "★" else "☆"
            textSize = 20f
            gravity = Gravity.CENTER
            setTextColor(if (isFavorite) accent else textMuted)
            setPadding(dp(8), 0, dp(8), 0)
            contentDescription = "Toggle favorite"
            setOnClickListener {
                val set = favorites().toMutableSet()
                if (!set.add(module.key)) set.remove(module.key)
                prefs.edit().putStringSet("favorites", set).apply()
                showPage(currentPage)
            }
        })
        footer.addView(Switch(this).apply {
            isChecked = isEnabled(module)
            setOnCheckedChangeListener { _, checked -> changeModule(module, checked) }
        })
        outer.addView(footer)
        return outer
    }

    private fun changeModule(module: ModuleInfo, checked: Boolean) {
        if (module.kind == "survival") {
            prefs.edit().putBoolean(module.key, checked).apply()
            return
        }
        if (checked && !Settings.canDrawOverlays(this)) {
            prefs.edit().putBoolean(module.key, false).apply()
            pendingOverlayStart = true
            requestOverlayPermission()
            Toast.makeText(this, "Allow Astra to display over other apps, then enable the module again.", Toast.LENGTH_LONG).show()
            return
        }
        prefs.edit().putBoolean(module.key, checked).apply()
        if (Settings.canDrawOverlays(this)) startOverlay()
    }

    private fun isEnabled(module: ModuleInfo): Boolean {
        return if (module.kind == "overlay") prefs.getBoolean(module.key, false)
        else prefs.getBoolean(module.key, module.key != "surv_chunk_borders")
    }

    private fun survivalSelection(): Set<String> =
        modules.filter { it.kind == "survival" && isEnabled(it) }.map { it.key.removePrefix("surv_") }.toSet()

    private fun favorites(): Set<String> =
        prefs.getStringSet("favorites", emptySet())?.toSet() ?: emptySet()

    private fun exportSurvivalPack() {
        val selected = survivalSelection()
        if (selected.isEmpty()) {
            Toast.makeText(this, "Select at least one Survival module first.", Toast.LENGTH_SHORT).show()
            return
        }
        exportSelection = selected
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/octet-stream"
            putExtra(Intent.EXTRA_TITLE, "AstraSurvival.mcpack")
        }
        startActivityForResult(intent, REQUEST_EXPORT_SURVIVAL)
    }

    @Deprecated("Deprecated in Android API")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_EXPORT_SURVIVAL || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        try {
            contentResolver.openOutputStream(uri)?.use { output ->
                SurvivalPack.writeTo(output, exportSelection)
            } ?: throw IllegalStateException("Could not open the selected destination")
            Toast.makeText(this, "Astra Survival pack exported. Opening Minecraft…", Toast.LENGTH_LONG).show()
            try {
                startActivity(Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/octet-stream")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                })
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(this, "Pack saved. Open AstraSurvival.mcpack from Files and choose Minecraft.", Toast.LENGTH_LONG).show()
            }
        } catch (error: Exception) {
            Toast.makeText(this, "Export failed: " + (error.message ?: "unknown error"), Toast.LENGTH_LONG).show()
        }
    }

    private fun launchMinecraft() {
        val intent = findMinecraftLaunchIntent()
        if (intent == null) {
            Toast.makeText(this, "Minecraft Bedrock was not detected.", Toast.LENGTH_LONG).show()
            return
        }
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "Could not open Minecraft.", Toast.LENGTH_LONG).show()
        }
    }

    private fun startOverlayWithPermission() {
        if (Settings.canDrawOverlays(this)) startOverlay()
        else {
            pendingOverlayStart = true
            requestOverlayPermission()
        }
    }

    private fun startOverlay() {
        if (!Settings.canDrawOverlays(this)) return
        val intent = Intent(this, OverlayService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(intent) else startService(intent)
    }

    private fun requestOverlayPermission() {
        startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + packageName)))
    }

    private fun isMinecraftInstalled(): Boolean = findMinecraftLaunchIntent() != null

    private fun findMinecraftLaunchIntent(): Intent? =
        arrayOf("sdevtech.original", "com.mojang.minecraftpe").firstNotNullOfOrNull { packageId ->
            packageManager.getLaunchIntentForPackage(packageId)
        }

    private fun pageTitle(title: String, subtitle: String): View {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        box.addView(label(title, 25f, textMain, true))
        box.addView(label(subtitle, 12f, textMuted, false).apply { setPadding(0, dp(5), 0, 0) })
        return box
    }

    private fun sectionHeading(title: String, subtitle: String): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        row.addView(label(title, 12f, textMain, true), LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(label(subtitle, 9f, textMuted, false))
        return row
    }

    private fun actionRow(title: String, detail: String, action: String, click: () -> Unit): View {
        val box = card().apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setOnClickListener { click() }
        }
        val labels = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        labels.addView(label(title, 13f, textMain, true))
        labels.addView(label(detail, 10f, textMuted, false).apply { setPadding(0, dp(4), 0, 0) })
        box.addView(labels, LinearLayout.LayoutParams(0, -2, 1f))
        box.addView(label(action, 9f, accent, true))
        return box
    }

    private fun settingCard(title: String, detail: String, action: String, click: () -> Unit): View =
        actionRow(title, detail, action, click).apply { background = rounded(surface, dp(13), border) }

    private fun statCard(value: String, caption: String): View {
        val box = card()
        box.addView(label(value, 26f, accent, true))
        box.addView(label(caption, 9f, textMuted, true).apply {
            setPadding(0, dp(3), 0, 0)
            letterSpacing = 0.06f
        })
        return box
    }

    private fun emptyState(title: String, description: String): View {
        val box = card()
        box.addView(label(title, 14f, textMain, true))
        box.addView(label(description, 11f, textMuted, false).apply { setPadding(0, dp(5), 0, 0) })
        return box
    }

    private fun card() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(surface, dp(15), border)
        setPadding(dp(14), dp(13), dp(14), dp(13))
    }

    private fun primaryButton(value: String) = TextView(this).apply {
        text = value
        textSize = 11f
        gravity = Gravity.CENTER
        typeface = Typeface.DEFAULT_BOLD
        letterSpacing = 0.04f
        setTextColor(bg)
        background = rounded(accent, dp(11))
        isClickable = true
        isFocusable = true
    }

    private fun label(value: String, size: Float, color: Int, bold: Boolean) = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(color)
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    private fun rounded(color: Int, radius: Int, stroke: Int? = null, topCorners: Boolean = false) =
        GradientDrawable().apply {
            setColor(color)
            if (topCorners) cornerRadii = floatArrayOf(
                dp(18).toFloat(), dp(18).toFloat(), dp(18).toFloat(), dp(18).toFloat(),
                0f, 0f, 0f, 0f
            ) else cornerRadius = radius.toFloat()
            if (stroke != null) setStroke(dp(1), stroke)
        }

    private fun spacedTop(margin: Int) = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(margin) }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    companion object {
        private const val REQUEST_EXPORT_SURVIVAL = 410
    }
}
