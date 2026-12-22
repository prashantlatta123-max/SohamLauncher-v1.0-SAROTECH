package com.sarotech.sohamlauncher.ui

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.sarotech.sohamlauncher.R
import com.sarotech.sohamlauncher.SohamApp
import com.sarotech.sohamlauncher.data.SettingsRepository
import com.sarotech.sohamlauncher.engine.IconStyleEngine
import com.sarotech.sohamlauncher.model.DockStyle
import com.sarotech.sohamlauncher.model.EdgeImmersion
import com.sarotech.sohamlauncher.model.GlobalIconStyle
import com.sarotech.sohamlauncher.model.GlowMode
import com.sarotech.sohamlauncher.model.IconShape
import com.sarotech.sohamlauncher.model.LabelCase
import com.sarotech.sohamlauncher.model.LauncherProfile
import com.sarotech.sohamlauncher.model.LauncherSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SettingsActivity : AppCompatActivity() {

    private val uiScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var previewDebounceJob: Job? = null

    private lateinit var appInstance: SohamApp
    private lateinit var livePreviewIconsRow: LinearLayout
    private lateinit var contentContainer: LinearLayout

    private val exportBackupLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            try {
                contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(appInstance.settingsRepo.exportFullBackupJson().toByteArray(Charsets.UTF_8))
                }
                Toast.makeText(this, "Soham backup saved!", Toast.LENGTH_SHORT).show()
            } catch (_: Throwable) {
                Toast.makeText(this, "Backup export failed", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private val importBackupLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val text = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                val ok = appInstance.settingsRepo.importFullBackupJson(text)
                if (ok) {
                    appInstance.iconCache.clearAll()
                    rebuildSettingsUi()
                    refreshLivePreview(immediate = true)
                    Toast.makeText(this, "Backup restored!", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "Invalid backup file", Toast.LENGTH_SHORT).show()
                }
            } catch (_: Throwable) {
                Toast.makeText(this, "Could not read backup", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(R.layout.activity_settings)

        appInstance = SohamApp.instance
        livePreviewIconsRow = findViewById(R.id.livePreviewIconsRow)
        contentContainer = findViewById(R.id.settingsContentContainer)

        val topBar = findViewById<LinearLayout>(R.id.settingsTopBar)
        ViewCompat.setOnApplyWindowInsetsListener(topBar) { v, insets ->
            val top = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top
            v.setPadding(dp(18), top + dp(12), dp(18), dp(12))
            insets
        }

        findViewById<TextView>(R.id.btnSettingsBack).setOnClickListener { finish() }
        findViewById<TextView>(R.id.btnSetDefaultHome).setOnClickListener {
            try {
                startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
            } catch (_: Throwable) {
                Toast.makeText(this, "Open Android Default Apps -> Home App", Toast.LENGTH_SHORT).show()
            }
        }

        rebuildSettingsUi()
        refreshLivePreview(immediate = true)
    }

    override fun onDestroy() {
        uiScope.cancel()
        super.onDestroy()
    }

    private fun rebuildSettingsUi() {
        contentContainer.removeAllViews()
        val s = appInstance.settingsRepo.getSettings()
        val style = s.iconStyle

        addSectionTitle("Quick Studio & Look Presets")
        addActionRow("4 Aesthetic Wallpapers", "Golden Aura Silk, Cosmic Indigo, Moonlight Glass, Emerald Shadow") {
            startActivity(Intent(this, WallpaperPickerActivity::class.java))
        }
        addActionRow("Personal Widget Studio", "Customize Screen Time, Sankalpa, Clock & Battery cards") {
            startActivity(Intent(this, WidgetStudioActivity::class.java))
        }
        addChipSelector(
            title = "One-Tap Look Presets",
            options = listOf(
                SettingsRepository.PRESET_GLAMOUR_AURA,
                SettingsRepository.PRESET_PURE_OBSIDIAN,
                SettingsRepository.PRESET_MUTED_ZEN,
                SettingsRepository.PRESET_GLASS_SQUIRCLE
            ),
            selected = ""
        ) { preset ->
            appInstance.settingsRepo.applyLookPreset(preset)
            appInstance.iconCache.clearAll()
            rebuildSettingsUi()
            refreshLivePreview(immediate = true)
            Toast.makeText(this, "Applied $preset", Toast.LENGTH_SHORT).show()
        }
        addChipSelector(
            title = "Layout Profile",
            options = LauncherProfile.values().map { it.label },
            selected = s.activeProfile.label
        ) { chosen ->
            val p = LauncherProfile.values().first { it.label == chosen }
            appInstance.settingsRepo.applyProfile(p)
            appInstance.iconCache.clearAll()
            rebuildSettingsUi()
            refreshLivePreview(immediate = true)
        }

        addSectionTitle("Unified Aura Icon Engine (Home + Drawer)")
        addSwitchRow(
            title = "Apply Everywhere (Sync Home & Drawer)",
            subtitle = "Keep icon shape, size, transparency & aura consistent everywhere",
            checked = style.syncHomeAndDrawer
        ) { on ->
            updateStyle { it.copy(syncHomeAndDrawer = on) }
        }
        addChipSelector(
            title = "Aura Glow Style",
            options = GlowMode.values().map { it.label },
            selected = style.glowMode.label
        ) { chosen ->
            val gm = GlowMode.values().first { it.label == chosen }
            updateStyle { it.copy(glowMode = gm) }
            rebuildSettingsUi()
        }
        addSliderRow("Aura Glow Intensity", (style.glowIntensity * 100).toInt(), 0, 100, "%") { v ->
            updateStyle { it.copy(glowIntensity = v / 100f) }
        }
        addSliderRow("Aura Glow Spread Radius", (style.glowRadiusRatio * 100).toInt(), 8, 30, "%") { v ->
            updateStyle { it.copy(glowRadiusRatio = v / 100f) }
        }
        addChipSelector(
            title = "Icon Shape (All Apps & Folders)",
            options = IconShape.values().map { it.label },
            selected = style.shape.label
        ) { chosen ->
            val sh = IconShape.values().first { it.label == chosen }
            updateStyle { it.copy(shape = sh) }
            rebuildSettingsUi()
        }
        if (style.shape == IconShape.ROUNDED_SQUARE) {
            addSliderRow("Rounded Corner Radius", (style.cornerRadiusRatio * 100).toInt(), 10, 45, "%") { v ->
                updateStyle { it.copy(cornerRadiusRatio = v / 100f) }
            }
        }
        addSliderRow("Global Icon Size", (style.iconSizeScale * 100).toInt(), 70, 130, "%") { v ->
            updateStyle { it.copy(iconSizeScale = v / 100f) }
        }
        addSliderRow("Inner Logo Scale", (style.innerLogoScale * 100).toInt(), 60, 100, "%") { v ->
            updateStyle { it.copy(innerLogoScale = v / 100f) }
        }
        addSliderRow("Icon Transparency (Opacity)", (style.iconOpacity * 100).toInt(), 20, 100, "%") { v ->
            updateStyle { it.copy(iconOpacity = v / 100f) }
        }
        addSliderRow("Backplate Glass Opacity", (style.backplateOpacity * 100).toInt(), 0, 100, "%") { v ->
            updateStyle { it.copy(backplateOpacity = v / 100f) }
        }
        addSliderRow("Color Saturation (0% = Monochrome)", (style.saturation * 100).toInt(), 0, 100, "%") { v ->
            updateStyle { it.copy(saturation = v / 100f) }
        }
        addSwitchRow(
            title = "Adaptive Icon Normalizer",
            subtitle = "Give legacy non-adaptive icons a uniform dark glass plate",
            checked = style.adaptiveNormalizer
        ) { on ->
            updateStyle { it.copy(adaptiveNormalizer = on) }
        }
        addActionRow(
            title = "External Icon Pack",
            subtitle = if (style.externalIconPackPackage.isBlank()) "Built-in Soham Aura Icons (Tap to choose pack)" else style.externalIconPackPackage
        ) {
            showIconPackPicker()
        }

        addSectionTitle("Labels & Auto-Fit Typography")
        addSwitchRow("Show App Labels", "Display names below icons", style.showLabels) { on ->
            updateStyle { it.copy(showLabels = on) }
        }
        addSwitchRow("Auto-Fit 2-Line Labels", "Prevent long app names from cutting off at edges", style.autoFitTwoLines) { on ->
            updateStyle { it.copy(autoFitTwoLines = on) }
        }
        addSliderRow("Label Font Size", (style.labelSizeSp * 10).toInt(), 95, 145, " (x0.1sp)") { v ->
            updateStyle { it.copy(labelSizeSp = v / 10f) }
        }
        addSliderRow("Label Opacity", (style.labelOpacity * 100).toInt(), 30, 100, "%") { v ->
            updateStyle { it.copy(labelOpacity = v / 100f) }
        }
        addChipSelector(
            title = "Label Case",
            options = LabelCase.values().map { it.label },
            selected = style.labelCase.label
        ) { chosen ->
            val lc = LabelCase.values().first { it.label == chosen }
            updateStyle { it.copy(labelCase = lc) }
            rebuildSettingsUi()
        }

        addSectionTitle("Bezel-less Immersive Drawer & Home")
        addChipSelector(
            title = "Drawer Edge Immersion",
            options = EdgeImmersion.values().map { it.label },
            selected = s.edgeImmersion.label
        ) { chosen ->
            val ei = EdgeImmersion.values().first { it.label == chosen }
            updateSettings { it.copy(edgeImmersion = ei) }
            rebuildSettingsUi()
        }
        addSliderRow("Drawer Center Ambient Glow", (s.centerGlowStrength * 100).toInt(), 0, 100, "%") { v ->
            updateSettings { it.copy(centerGlowStrength = v / 100f) }
        }
        addChipSelector(
            title = "Home Grid Columns",
            options = listOf("4", "5", "6"),
            selected = s.homeColumns.toString()
        ) { chosen ->
            updateSettings { it.copy(homeColumns = chosen.toInt()) }
            rebuildSettingsUi()
        }
        addChipSelector(
            title = "Drawer Grid Columns",
            options = listOf("3", "4", "5"),
            selected = s.drawerColumns.toString()
        ) { chosen ->
            updateSettings { it.copy(drawerColumns = chosen.toInt()) }
            rebuildSettingsUi()
        }
        addChipSelector(
            title = "Dock Style",
            options = DockStyle.values().map { it.label },
            selected = s.dockStyle.label
        ) { chosen ->
            val ds = DockStyle.values().first { it.label == chosen }
            updateSettings { it.copy(dockStyle = ds) }
            rebuildSettingsUi()
        }
        addSwitchRow("Show Top 4 Suggested Apps", "Quick access row in drawer", s.showSuggestedApps) { on ->
            updateSettings { it.copy(showSuggestedApps = on) }
        }
        addSwitchRow("Show Offline Category Chips", "All / Tools / Social / Media / Study", s.showCategoryChips) { on ->
            updateSettings { it.copy(showCategoryChips = on) }
        }
        addSwitchRow("Show Home Search Bar", "Top search bar on home screen", s.showHomeSearchBar) { on ->
            updateSettings { it.copy(showHomeSearchBar = on) }
        }
        addSwitchRow("Auto-Open Keyboard in Drawer", "Start typing instantly on swipe up", s.autoOpenKeyboardInDrawer) { on ->
            updateSettings { it.copy(autoOpenKeyboardInDrawer = on) }
        }
        addSwitchRow("Auto-Launch Single Match", "Open app automatically when search narrows to 1", s.autoLaunchSingleSearchMatch) { on ->
            updateSettings { it.copy(autoLaunchSingleSearchMatch = on) }
        }

        addSectionTitle("Gestures, Smoothness & Privacy")
        addSliderRow("Transition Speed (0.5x – 1.5x)", (s.animationSpeed * 100).toInt(), 50, 150, "%") { v ->
            updateSettings { it.copy(animationSpeed = v / 100f) }
        }
        addSwitchRow("Ultra-Light Mode", "Static minimal rendering for lowest RAM & battery", s.ultraLightMode) { on ->
            updateSettings { it.copy(ultraLightMode = on) }
            appInstance.iconCache.clearAll()
            refreshLivePreview(immediate = true)
        }
        addSwitchRow("Haptic Tap Feedback", "Subtle tactile feel on icon bloom", s.hapticFeedback) { on ->
            updateSettings { it.copy(hapticFeedback = on) }
        }
        addSwitchRow("Aura Pulse Notification Dot", "Calm unread dot instead of harsh red numbers", s.auraPulseBadges) { on ->
            updateSettings { it.copy(auraPulseBadges = on) }
        }
        addSwitchRow("Double-Tap Home to Lock", "Requires Soham Gestures accessibility toggle", s.doubleTapToLock) { on ->
            updateSettings { it.copy(doubleTapToLock = on) }
        }
        addSwitchRow("Swipe Down Opens Search", "Turn off to expand notification shade instead", s.swipeDownForSearch) { on ->
            updateSettings { it.copy(swipeDownForSearch = on) }
        }
        addSwitchRow("One-Handed Reachability", "Shifts home grid lower for easy thumb access", s.oneHandedMode) { on ->
            updateSettings { it.copy(oneHandedMode = on) }
        }
        addSwitchRow("Lock Home Layout", "Prevents accidental removals or edits", s.layoutLocked) { on ->
            updateSettings { it.copy(layoutLocked = on) }
        }
        addActionRow("Enable Accessibility (Double-Tap Lock)", "Open Android Accessibility Settings") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        addActionRow("Enable Notification Access (Aura Pulse)", "Allow calm unread dot without tracking") {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }

        addSectionTitle("Backup, Restore & Performance Diagnostics")
        addActionRow("Export Full JSON Backup", "Save settings, icon styles, per-app overrides, folders & widgets") {
            exportBackupLauncher.launch("SohamLauncher-Backup.json")
        }
        addActionRow("Import JSON Backup", "Restore saved Soham Launcher setup") {
            importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
        }

        val rt = Runtime.getRuntime()
        val usedMb = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024)
        val maxMb = rt.maxMemory() / (1024 * 1024)
        val cachedItems = appInstance.iconCache.cachedItemCount()
        val cachedKb = appInstance.iconCache.cachedKb()
        val totalApps = appInstance.appRepo.getCachedApps().size
        addInfoCard(
            title = "Live Diagnostics",
            body = "Heap Memory: ${usedMb} MB / ${maxMb} MB\n" +
                "Cached Aura Icons: $cachedItems icons (${cachedKb} KB)\n" +
                "Indexed Apps: $totalApps • Safe Mode: ${if (appInstance.isSafeMode) "ON" else "OFF"}\n" +
                "Last Crash Guard Entry: ${appInstance.getLastCrashSummary()}"
        )
        addActionRow("Clear Icon Cache", "Force fresh re-render of all Aura Glow icons") {
            appInstance.iconCache.clearAll()
            refreshLivePreview(immediate = true)
            rebuildSettingsUi()
            Toast.makeText(this, "Aura icon cache cleared", Toast.LENGTH_SHORT).show()
        }

        addSectionTitle("About Soham Launcher")
        addAboutSarotechCard()
    }

    private fun addAboutSarotechCard() {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_card_settings)
            setPadding(dp(18), dp(18), dp(18), dp(18))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }

        val brandBadge = TextView(this).apply {
            text = "SAROTECH"
            setTextColor(0xFFD9B67A.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            letterSpacing = 0.18f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }
        val appTitle = TextView(this).apply {
            text = "Soham Launcher  v1.0.0"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(0, dp(4), 0, dp(4))
        }
        val philosophy = TextView(this).apply {
            text = "सोऽहम् — \"मैं ही वह हूँ\"\nशांत, अल्ट्रा-लाइट, बेज़ेल-लेस और ऑरा ग्लो Android लॉन्चर।"
            setTextColor(0xFFC8CDD9.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setPadding(0, dp(2), 0, dp(12))
        }
        val credits = TextView(this).apply {
            text = "Company / Brand: SAROTECH\n" +
                "Developer: Prashant Latta (प्रशांत लट्टा)\n" +
                "Architecture: Offline-First • Zero Ads • Zero Trackers • R8 Shrunk"
            setTextColor(0xFFA5AAB8.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setLineSpacing(dp(3).toFloat(), 1f)
        }

        card.addView(brandBadge)
        card.addView(appTitle)
        card.addView(philosophy)
        card.addView(credits)
        contentContainer.addView(card)
    }

    private fun refreshLivePreview(immediate: Boolean = false) {
        previewDebounceJob?.cancel()
        previewDebounceJob = uiScope.launch {
            if (!immediate) delay(120L)
            val s = appInstance.settingsRepo.getSettings()
            val apps = appInstance.appRepo.getCachedApps().ifEmpty {
                appInstance.appRepo.loadInstalledApps(false)
            }.take(4)

            val bitmaps = withContext(Dispatchers.Default) {
                apps.map { app ->
                    val raw = appInstance.appRepo.getRawIconDrawable(app, s.iconStyle.externalIconPackPackage)
                    val bmp = IconStyleEngine.renderStyledIcon(
                        rawDrawable = raw,
                        globalStyle = s.iconStyle,
                        override = null,
                        outputSizePx = 160,
                        ultraLight = s.ultraLightMode
                    )
                    app.originalLabel to bmp
                }
            }

            livePreviewIconsRow.removeAllViews()
            bitmaps.forEach { (label, bmp) ->
                val cell = LinearLayout(this@SettingsActivity).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                }
                val iv = ImageView(this@SettingsActivity).apply {
                    val sz = dp((56f * s.iconStyle.iconSizeScale.coerceIn(0.75f, 1.25f)).toInt())
                    layoutParams = LinearLayout.LayoutParams(sz, sz)
                    setImageBitmap(bmp)
                }
                val tv = TextView(this@SettingsActivity).apply {
                    text = when (s.iconStyle.labelCase) {
                        LabelCase.NORMAL -> label
                        LabelCase.LOWERCASE -> label.lowercase()
                        LabelCase.UPPERCASE -> label.uppercase()
                    }
                    visibility = if (s.iconStyle.showLabels) TextView.VISIBLE else TextView.GONE
                    setTextColor(Color.WHITE)
                    alpha = s.iconStyle.labelOpacity
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, s.iconStyle.labelSizeSp)
                    maxLines = if (s.iconStyle.autoFitTwoLines) 2 else 1
                    gravity = Gravity.CENTER
                }
                cell.addView(iv)
                cell.addView(tv)
                livePreviewIconsRow.addView(cell)
            }
        }
    }

    private fun showIconPackPicker() {
        val packs = appInstance.appRepo.discoverInstalledIconPacks()
        val names = (listOf("Built-in Soham Aura Icons (Default)") + packs.map { it.second }).toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Select Icon Pack")
            .setItems(names) { _, which ->
                val chosenPkg = if (which == 0) "" else packs[which - 1].first
                updateStyle { it.copy(externalIconPackPackage = chosenPkg) }
                appInstance.iconCache.clearAll()
                rebuildSettingsUi()
                refreshLivePreview(immediate = true)
            }
            .show()
    }

    private fun updateSettings(transform: (LauncherSettings) -> LauncherSettings) {
        appInstance.settingsRepo.updateSettings(transform)
    }

    private fun updateStyle(transform: (GlobalIconStyle) -> GlobalIconStyle) {
        appInstance.settingsRepo.updateSettings { it.copy(iconStyle = transform(it.iconStyle)) }
        refreshLivePreview(immediate = false)
    }

    private fun addSectionTitle(text: String) {
        val tv = TextView(this).apply {
            this.text = text.uppercase()
            setTextColor(0xFFD9B67A.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            letterSpacing = 0.08f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(dp(4), dp(16), dp(4), dp(8))
        }
        contentContainer.addView(tv)
    }

    private fun addSwitchRow(title: String, subtitle: String, checked: Boolean, onToggle: (Boolean) -> Unit) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundResource(R.drawable.bg_card_settings)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
        }
        val textCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        textCol.addView(TextView(this).apply {
            text = title
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        })
        textCol.addView(TextView(this).apply {
            text = subtitle
            setTextColor(0xFF9197A8.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
        })
        val sw = SwitchCompat(this).apply {
            isChecked = checked
            setOnCheckedChangeListener { _, isChecked -> onToggle(isChecked) }
        }
        row.addView(textCol)
        row.addView(sw)
        row.setOnClickListener { sw.toggle() }
        contentContainer.addView(row)
    }

    private fun addSliderRow(title: String, initial: Int, min: Int, max: Int, unit: String, onChanged: (Int) -> Unit) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_card_settings)
            setPadding(dp(14), dp(10), dp(14), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
        }
        val tv = TextView(this).apply {
            text = "$title: $initial$unit"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
        }
        val sb = SeekBar(this).apply {
            this.max = max - min
            progress = (initial - min).coerceIn(0, max - min)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                    val value = min + p
                    tv.text = "$title: $value$unit"
                    if (fromUser) onChanged(value)
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        box.addView(tv)
        box.addView(sb)
        contentContainer.addView(box)
    }

    private fun addChipSelector(title: String, options: List<String>, selected: String, onSelect: (String) -> Unit) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_card_settings)
            setPadding(dp(14), dp(10), dp(14), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
        }
        box.addView(TextView(this).apply {
            text = title
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            setPadding(0, 0, 0, dp(8))
        })

        options.chunked(3).forEach { chunk ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(6) }
            }
            chunk.forEach { opt ->
                val active = opt == selected
                val chip = TextView(this).apply {
                    text = opt
                    gravity = Gravity.CENTER
                    setTextColor(if (active) Color.WHITE else 0xFFB0B6C4.toInt())
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                    setBackgroundResource(if (active) R.drawable.bg_chip_active else R.drawable.bg_chip_dark)
                    setPadding(dp(8), dp(7), dp(8), dp(7))
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginEnd = dp(6)
                    }
                    setOnClickListener { onSelect(opt) }
                }
                row.addView(chip)
            }
            box.addView(row)
        }
        contentContainer.addView(box)
    }

    private fun addActionRow(title: String, subtitle: String, onClick: () -> Unit) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_card_settings)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
            setOnClickListener { onClick() }
        }
        box.addView(TextView(this).apply {
            text = title
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        })
        box.addView(TextView(this).apply {
            text = subtitle
            setTextColor(0xFF9197A8.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
        })
        contentContainer.addView(box)
    }

    private fun addInfoCard(title: String, body: String) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_card_settings)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
        }
        box.addView(TextView(this).apply {
            text = title
            setTextColor(0xFFD9B67A.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        })
        box.addView(TextView(this).apply {
            text = body
            setTextColor(0xFFB5BAC8.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(0, dp(4), 0, 0)
        })
        contentContainer.addView(box)
    }

    private fun dp(v: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()
}
