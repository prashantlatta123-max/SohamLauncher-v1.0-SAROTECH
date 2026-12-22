package com.sarotech.sohamlauncher.ui

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.util.TypedValue
import android.view.GestureDetector
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.sarotech.sohamlauncher.R
import com.sarotech.sohamlauncher.SohamApp
import com.sarotech.sohamlauncher.engine.InstantSearchResult
import com.sarotech.sohamlauncher.engine.ScreenTimeHelper
import com.sarotech.sohamlauncher.engine.UniversalSearchEngine
import com.sarotech.sohamlauncher.engine.WallpaperHelper
import com.sarotech.sohamlauncher.model.AppCategory
import com.sarotech.sohamlauncher.model.AppInfo
import com.sarotech.sohamlauncher.model.DockStyle
import com.sarotech.sohamlauncher.model.FolderItem
import com.sarotech.sohamlauncher.model.GridDisplayItem
import com.sarotech.sohamlauncher.model.LauncherProfile
import com.sarotech.sohamlauncher.model.LauncherSettings
import com.sarotech.sohamlauncher.model.WidgetType
import com.sarotech.sohamlauncher.service.SohamAccessibilityService
import com.sarotech.sohamlauncher.service.SohamNotificationService
import com.sarotech.sohamlauncher.ui.adapter.AppGridAdapter
import com.sarotech.sohamlauncher.ui.dialog.AppEditDialog
import com.sarotech.sohamlauncher.ui.dialog.FocusGateController
import com.sarotech.sohamlauncher.ui.dialog.FolderDialog
import com.sarotech.sohamlauncher.ui.view.BezelLessBackdropView
import com.sarotech.sohamlauncher.ui.view.SohamWidgetCardView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

class LauncherActivity : AppCompatActivity() {

    private val uiScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private lateinit var appInstance: SohamApp
    private lateinit var homeLayer: LinearLayout
    private lateinit var safeModeBanner: View
    private lateinit var homeSearchBar: View
    private lateinit var homeWidgetContainer: LinearLayout
    private lateinit var rvHomeGrid: RecyclerView
    private lateinit var dockContainer: LinearLayout

    private lateinit var drawerOverlay: View
    private lateinit var bezelLessBackdrop: BezelLessBackdropView
    private lateinit var drawerContent: LinearLayout
    private lateinit var etDrawerSearch: EditText
    private lateinit var searchInstantCard: View
    private lateinit var tvInstantType: TextView
    private lateinit var tvInstantResult: TextView
    private lateinit var categoryChipsScroll: View
    private lateinit var categoryChipsRow: LinearLayout
    private lateinit var rvSuggestedApps: RecyclerView
    private lateinit var rvDrawerApps: RecyclerView
    private lateinit var drawerBottomFade: View

    private lateinit var focusGate: FocusGateController
    private lateinit var homeAdapter: AppGridAdapter
    private lateinit var suggestedAdapter: AppGridAdapter
    private lateinit var drawerAdapter: AppGridAdapter
    private lateinit var homeGestureDetector: GestureDetector

    private var isDrawerOpen = false
    private var selectedCategory: AppCategory = AppCategory.ALL
    private var currentInstantResult: InstantSearchResult? = null
    private var centerGlowBitmap: Bitmap? = null
    private var loadedGlowWpIndex: Int = -1
    private var isShowingVaultApps = false

    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val pkg = intent?.data?.schemeSpecificPart
            if (!pkg.isNullOrBlank()) {
                appInstance.iconCache.invalidatePackage(pkg)
            }
            reloadAppsAndRender(forceRefresh = true)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(R.layout.activity_launcher)

        appInstance = SohamApp.instance
        bindViews()
        setupEdgeToEdgeInsets()
        setupAdapters()
        setupGesturesAndListeners()
        setupBackNavigation()
        registerPackageListener()

        SohamNotificationService.onPulseChanged = {
            runOnUiThread {
                if (!isFinishing && !isDestroyed) {
                    refreshGridDataOnly()
                }
            }
        }

        reloadAppsAndRender(forceRefresh = true)
    }

    override fun onResume() {
        super.onResume()
        applySettingsToUi()
        refreshWidgets()
        refreshGridDataOnly()
    }

    override fun onDestroy() {
        SohamNotificationService.onPulseChanged = null
        try {
            unregisterReceiver(packageReceiver)
        } catch (_: Throwable) {
        }
        centerGlowBitmap?.recycle()
        centerGlowBitmap = null
        uiScope.cancel()
        super.onDestroy()
    }

    private fun bindViews() {
        homeLayer = findViewById(R.id.homeLayer)
        safeModeBanner = findViewById(R.id.safeModeBanner)
        homeSearchBar = findViewById(R.id.homeSearchBar)
        homeWidgetContainer = findViewById(R.id.homeWidgetContainer)
        rvHomeGrid = findViewById(R.id.rvHomeGrid)
        dockContainer = findViewById(R.id.dockContainer)

        drawerOverlay = findViewById(R.id.drawerOverlay)
        bezelLessBackdrop = findViewById(R.id.bezelLessBackdrop)
        drawerContent = findViewById(R.id.drawerContent)
        etDrawerSearch = findViewById(R.id.etDrawerSearch)
        searchInstantCard = findViewById(R.id.searchInstantCard)
        tvInstantType = findViewById(R.id.tvInstantType)
        tvInstantResult = findViewById(R.id.tvInstantResult)
        categoryChipsScroll = findViewById(R.id.categoryChipsScroll)
        categoryChipsRow = findViewById(R.id.categoryChipsRow)
        rvSuggestedApps = findViewById(R.id.rvSuggestedApps)
        rvDrawerApps = findViewById(R.id.rvDrawerApps)
        drawerBottomFade = findViewById(R.id.drawerBottomFade)

        focusGate = FocusGateController(findViewById(R.id.focusGateOverlay))

        drawerBottomFade.background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.TRANSPARENT, 0xCC000000.toInt(), Color.BLACK)
        )
    }

    private fun setupEdgeToEdgeInsets() {
        val root = findViewById<View>(R.id.rootContainer)
        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val sideHome = dp(14)
            val sideDrawer = dp(16)
            val oneHandExtra = if (appInstance.settingsRepo.getSettings().oneHandedMode) dp(88) else 0
            homeLayer.setPadding(sideHome, bars.top + dp(6) + oneHandExtra, sideHome, bars.bottom + dp(6))
            drawerContent.setPadding(sideDrawer, bars.top + dp(6), sideDrawer, bars.bottom + dp(4))
            insets
        }
    }

    private fun setupAdapters() {
        fun buildAdapter(): AppGridAdapter = AppGridAdapter(
            scope = uiScope,
            appRepo = appInstance.appRepo,
            settingsRepo = appInstance.settingsRepo,
            iconCache = appInstance.iconCache,
            onAppClick = { app -> handleAppLaunchRequest(app) },
            onAppLongClick = { app ->
                AppEditDialog.show(
                    context = this,
                    app = app,
                    appRepo = appInstance.appRepo,
                    settingsRepo = appInstance.settingsRepo,
                    iconCache = appInstance.iconCache
                ) {
                    refreshGridDataOnly()
                }
            },
            onAppSwipeUp = { _, targetPkg ->
                appInstance.appRepo.getAppByPackage(targetPkg)?.let { handleAppLaunchRequest(it) }
            },
            onFolderClick = { folder ->
                FolderDialog.show(
                    context = this,
                    scope = uiScope,
                    folder = folder,
                    appRepo = appInstance.appRepo,
                    settingsRepo = appInstance.settingsRepo,
                    iconCache = appInstance.iconCache,
                    isSafeMode = appInstance.isSafeMode,
                    onLaunchApp = { app -> handleAppLaunchRequest(app) },
                    onFoldersChanged = { refreshGridDataOnly() }
                )
            },
            onFolderLongClick = { folder -> showFolderOptions(folder) }
        )

        homeAdapter = buildAdapter()
        suggestedAdapter = buildAdapter()
        drawerAdapter = buildAdapter()

        val settings = appInstance.settingsRepo.getSettings()
        rvHomeGrid.layoutManager = GridLayoutManager(this, settings.homeColumns)
        rvHomeGrid.adapter = homeAdapter

        rvSuggestedApps.layoutManager = GridLayoutManager(this, 4)
        rvSuggestedApps.adapter = suggestedAdapter

        rvDrawerApps.layoutManager = GridLayoutManager(this, settings.drawerColumns)
        rvDrawerApps.adapter = drawerAdapter
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupGesturesAndListeners() {
        findViewById<View>(R.id.btnExitSafeMode).setOnClickListener {
            appInstance.clearSafeMode()
            safeModeBanner.visibility = View.GONE
            applySettingsToUi()
            refreshGridDataOnly()
            Toast.makeText(this, "Normal styling restored", Toast.LENGTH_SHORT).show()
        }

        homeSearchBar.setOnClickListener { openDrawer(focusSearch = true) }
        findViewById<View>(R.id.btnHomeSparkle).setOnClickListener { showHomeQuickMenu() }
        findViewById<View>(R.id.btnDrawerSettings).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        findViewById<View>(R.id.btnDrawerVault).setOnClickListener {
            if (isShowingVaultApps) {
                isShowingVaultApps = false
                refreshDrawerList()
                Toast.makeText(this, "Private Vault locked", Toast.LENGTH_SHORT).show()
            } else {
                unlockPrivateVault()
            }
        }

        searchInstantCard.setOnClickListener {
            val res = currentInstantResult ?: return@setOnClickListener
            when {
                res.openVault -> unlockPrivateVault()
                res.actionIntent != null -> {
                    try {
                        startActivity(res.actionIntent)
                    } catch (_: Throwable) {
                        Toast.makeText(this, "Could not open action", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

        etDrawerSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                refreshDrawerList()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        rvDrawerApps.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                if (newState == RecyclerView.SCROLL_STATE_DRAGGING) {
                    hideKeyboard()
                }
            }
        })

        var lastTouchOnEmptyHomeSpace = true

        homeGestureDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: MotionEvent): Boolean {
                if (!lastTouchOnEmptyHomeSpace) return false
                val settings = appInstance.settingsRepo.getSettings()
                if (settings.doubleTapToLock) {
                    val locked = SohamAccessibilityService.instance?.lockScreenNow() == true
                    if (!locked) {
                        Toast.makeText(
                            this@LauncherActivity,
                            "Enable 'Soham Gestures' in Accessibility for Double-Tap Lock",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
                return true
            }

            override fun onLongPress(e: MotionEvent) {
                if (!lastTouchOnEmptyHomeSpace) return
                if (appInstance.settingsRepo.getSettings().hapticFeedback) {
                    homeLayer.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                }
                showHomeQuickMenu()
            }

            override fun onFling(
                e1: MotionEvent?,
                e2: MotionEvent,
                velocityX: Float,
                velocityY: Float
            ): Boolean {
                if (e1 == null) return false
                val dy = e2.y - e1.y
                val dx = e2.x - e1.x
                if (abs(dy) > abs(dx) && abs(dy) > 90f) {
                    if (dy < 0) {
                        openDrawer(focusSearch = appInstance.settingsRepo.getSettings().autoOpenKeyboardInDrawer)
                        return true
                    } else {
                        val settings = appInstance.settingsRepo.getSettings()
                        if (settings.swipeDownForSearch) {
                            openDrawer(focusSearch = true)
                        } else {
                            val opened = SohamAccessibilityService.instance?.expandNotificationShade() == true
                            if (!opened) openDrawer(focusSearch = true)
                        }
                        return true
                    }
                }
                return false
            }
        })

        homeLayer.setOnTouchListener { _, event ->
            if (event.actionMasked == MotionEvent.ACTION_DOWN) lastTouchOnEmptyHomeSpace = true
            homeGestureDetector.onTouchEvent(event)
            false
        }
        rvHomeGrid.setOnTouchListener { _, event ->
            if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                lastTouchOnEmptyHomeSpace = rvHomeGrid.findChildViewUnder(event.x, event.y) == null
            }
            homeGestureDetector.onTouchEvent(event)
            false
        }

        val drawerCloseDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onFling(
                e1: MotionEvent?,
                e2: MotionEvent,
                velocityX: Float,
                velocityY: Float
            ): Boolean {
                if (e1 == null || !isDrawerOpen) return false
                val dy = e2.y - e1.y
                val dx = e2.x - e1.x
                if (dy > 130f && abs(dy) > abs(dx) && !rvDrawerApps.canScrollVertically(-1)) {
                    closeDrawer()
                    return true
                }
                return false
            }
        })
        rvDrawerApps.setOnTouchListener { _, event ->
            drawerCloseDetector.onTouchEvent(event)
            false
        }
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    focusGate.isShowing() -> focusGate.dismiss()
                    isDrawerOpen -> closeDrawer()
                    else -> { }
                }
            }
        })
    }

    private fun registerPackageListener() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(packageReceiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            registerReceiver(packageReceiver, filter)
        }
    }

    private fun reloadAppsAndRender(forceRefresh: Boolean) {
        uiScope.launch {
            val apps = appInstance.appRepo.loadInstalledApps(forceRefresh)
            seedInitialHomeAndDockIfEmpty(apps)
            applySettingsToUi()
            refreshWidgets()
            refreshGridDataOnly()
        }
    }

    private fun seedInitialHomeAndDockIfEmpty(apps: List<AppInfo>) {
        if (apps.isEmpty()) return
        val repo = appInstance.settingsRepo
        if (repo.getDockPackages().isEmpty()) {
            val preferred = listOf("dialer", "phone", "chrome", "browser", "whatsapp", "camera", "messages")
            val picks = mutableListOf<String>()
            for (kw in preferred) {
                val match = apps.firstOrNull {
                    (it.packageName.lowercase().contains(kw) || it.originalLabel.lowercase().contains(kw)) &&
                        !picks.contains(it.packageName)
                }
                if (match != null) picks.add(match.packageName)
                if (picks.size == 4) break
            }
            for (app in apps) {
                if (picks.size >= 4) break
                if (!picks.contains(app.packageName)) picks.add(app.packageName)
            }
            repo.saveDockPackages(picks)
        }
        if (repo.getPinnedHomePackages().isEmpty() && repo.getFolders().isEmpty()) {
            val dock = repo.getDockPackages().toSet()
            val homePicks = apps.filterNot { it.packageName in dock }.take(15).map { it.packageName }
            repo.savePinnedHomePackages(homePicks)
        }
    }

    private fun isBatterySaverActive(): Boolean {
        return try {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            pm.isPowerSaveMode
        } catch (_: Throwable) {
            false
        }
    }

    private fun applySettingsToUi() {
        val settings = appInstance.settingsRepo.getSettings()
        val effectiveUltraLight = settings.ultraLightMode || appInstance.isSafeMode || isBatterySaverActive()

        safeModeBanner.visibility = if (appInstance.isSafeMode) View.VISIBLE else View.GONE
        homeSearchBar.visibility = if (settings.showHomeSearchBar) View.VISIBLE else View.GONE
        categoryChipsScroll.visibility = if (settings.showCategoryChips) View.VISIBLE else View.GONE

        (rvHomeGrid.layoutManager as? GridLayoutManager)?.spanCount = settings.homeColumns
        (rvDrawerApps.layoutManager as? GridLayoutManager)?.spanCount = settings.drawerColumns

        when (settings.dockStyle) {
            DockStyle.TRANSPARENT -> dockContainer.background = null
            DockStyle.FROSTED_GLASS -> dockContainer.setBackgroundResource(R.drawable.bg_dock_glass)
            DockStyle.DARK_VIGNETTE -> {
                dockContainer.background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(Color.TRANSPARENT, 0xCC000000.toInt())
                )
            }
        }

        if (loadedGlowWpIndex != settings.activeWallpaperIndex || centerGlowBitmap == null) {
            centerGlowBitmap?.recycle()
            centerGlowBitmap = WallpaperHelper.loadCenterGlowBitmap(this, settings.activeWallpaperIndex)
            loadedGlowWpIndex = settings.activeWallpaperIndex
        }
        val wpAccent = WallpaperHelper.inbuiltWallpapers
            .getOrElse(settings.activeWallpaperIndex) { WallpaperHelper.inbuiltWallpapers.first() }
            .accentColor

        bezelLessBackdrop.configure(
            bitmap = centerGlowBitmap,
            immersionMode = settings.edgeImmersion,
            glowStrength = settings.centerGlowStrength,
            accent = wpAccent,
            isUltraLight = effectiveUltraLight
        )

        ViewCompat.requestApplyInsets(findViewById(R.id.rootContainer))
        buildCategoryChips()
    }

    private fun buildCategoryChips() {
        categoryChipsRow.removeAllViews()
        AppCategory.values().forEach { cat ->
            val active = cat == selectedCategory && !isShowingVaultApps
            val chip = TextView(this).apply {
                text = cat.label
                setTextColor(if (active) Color.WHITE else 0xFFA5AAB8.toInt())
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                setBackgroundResource(if (active) R.drawable.bg_chip_active else R.drawable.bg_chip_dark)
                setPadding(dp(12), dp(6), dp(12), dp(6))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(8) }
                setOnClickListener {
                    isShowingVaultApps = false
                    selectedCategory = cat
                    buildCategoryChips()
                    refreshDrawerList()
                }
            }
            categoryChipsRow.addView(chip)
        }
    }

    private fun refreshWidgets() {
        val settings = appInstance.settingsRepo.getSettings()
        homeWidgetContainer.removeAllViews()
        val widgets = listOf(settings.primaryWidget, settings.secondaryWidget).filter { it.enabled }
        if (widgets.isEmpty()) {
            homeWidgetContainer.visibility = View.GONE
            return
        }
        homeWidgetContainer.visibility = View.VISIBLE
        widgets.forEachIndexed { idx, wConfig ->
            val card = SohamWidgetCardView(this).apply {
                bind(wConfig)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (idx > 0) marginStart = dp(10)
                }
                onWidgetClicked = { cfg ->
                    if (cfg.type == WidgetType.SCREEN_TIME && !ScreenTimeHelper.hasUsageAccess(this@LauncherActivity)) {
                        startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                    }
                }
                onWidgetLongClicked = { cfg ->
                    val intent = Intent(this@LauncherActivity, WidgetStudioActivity::class.java)
                    intent.putExtra(WidgetStudioActivity.EXTRA_SLOT, if (cfg.id == settings.secondaryWidget.id) 1 else 0)
                    startActivity(intent)
                }
            }
            homeWidgetContainer.addView(card)
        }
    }

    private fun refreshGridDataOnly() {
        val settings = appInstance.settingsRepo.getSettings()
        val safeOrLight = appInstance.isSafeMode || isBatterySaverActive()
        val overrides = appInstance.settingsRepo.getAllOverrides()

        val homeItems = mutableListOf<GridDisplayItem>()
        appInstance.settingsRepo.getFolders().forEach { homeItems.add(GridDisplayItem.FolderEntry(it)) }
        appInstance.settingsRepo.getPinnedHomePackages().forEach { pkg ->
            if (overrides[pkg]?.hiddenInVault != true) {
                appInstance.appRepo.getAppByPackage(pkg)?.let { homeItems.add(GridDisplayItem.AppEntry(it)) }
            }
        }
        homeAdapter.submitData(homeItems, settings, safeOrLight)

        renderDock(settings, safeOrLight)
        refreshDrawerList()
    }

    private fun renderDock(settings: LauncherSettings, safeOrLight: Boolean) {
        dockContainer.removeAllViews()
        val style = settings.iconStyle
        val ultraLight = settings.ultraLightMode || safeOrLight
        val dockPkgs = appInstance.settingsRepo.getDockPackages()

        dockPkgs.forEach { pkg ->
            val app = appInstance.appRepo.getAppByPackage(pkg) ?: return@forEach
            val ov = appInstance.settingsRepo.getOverride(pkg)
            val iv = ImageView(this).apply {
                val sz = dp((56f * style.iconSizeScale.coerceIn(0.82f, 1.18f)).toInt())
                layoutParams = LinearLayout.LayoutParams(0, sz, 1f)
                scaleType = ImageView.ScaleType.FIT_CENTER
                setOnClickListener {
                    if (settings.hapticFeedback) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    handleAppLaunchRequest(app)
                }
                setOnLongClickListener {
                    AppEditDialog.show(
                        this@LauncherActivity, app, appInstance.appRepo,
                        appInstance.settingsRepo, appInstance.iconCache
                    ) { refreshGridDataOnly() }
                    true
                }
            }
            val cached = appInstance.iconCache.getCachedImmediate(pkg, style, ov, ultraLight)
            if (cached != null) {
                iv.setImageBitmap(cached)
            } else {
                uiScope.launch {
                    val bmp = appInstance.iconCache.getOrRenderIcon(app, appInstance.appRepo, style, ov, ultraLight)
                    withContext(Dispatchers.Main) { iv.setImageBitmap(bmp) }
                }
            }
            dockContainer.addView(iv)
        }
    }

    private fun refreshDrawerList() {
        val settings = appInstance.settingsRepo.getSettings()
        val safeOrLight = appInstance.isSafeMode || isBatterySaverActive()
        val overrides = appInstance.settingsRepo.getAllOverrides()
        val query = etDrawerSearch.text?.toString().orEmpty()

        currentInstantResult = UniversalSearchEngine.evaluateInstant(query)
        val instant = currentInstantResult
        if (instant != null) {
            searchInstantCard.visibility = View.VISIBLE
            tvInstantType.text = instant.typeLabel
            tvInstantResult.text = instant.primaryText
        } else {
            searchInstantCard.visibility = View.GONE
        }

        val showSuggested = settings.showSuggestedApps && query.isBlank() && !isShowingVaultApps
        rvSuggestedApps.visibility = if (showSuggested) View.VISIBLE else View.GONE
        if (showSuggested) {
            val suggested = appInstance.appRepo.getSuggestedApps(4).map { GridDisplayItem.AppEntry(it) }
            suggestedAdapter.submitData(suggested, settings, safeOrLight)
        }

        val allApps = appInstance.appRepo.getCachedApps()
        val baseList = if (isShowingVaultApps) {
            allApps.filter { overrides[it.packageName]?.hiddenInVault == true }
        } else {
            allApps.filter { app ->
                overrides[app.packageName]?.hiddenInVault != true &&
                    (selectedCategory == AppCategory.ALL || app.category == selectedCategory)
            }
        }

        val filtered = UniversalSearchEngine.filterApps(baseList, query) { app ->
            appInstance.appRepo.getDisplayLabel(app)
        }
        drawerAdapter.submitData(filtered.map { GridDisplayItem.AppEntry(it) }, settings, safeOrLight)

        if (settings.autoLaunchSingleSearchMatch && query.length >= 2 && filtered.size == 1 && instant == null) {
            handleAppLaunchRequest(filtered.first())
        }
    }

    private fun openDrawer(focusSearch: Boolean) {
        if (isDrawerOpen) {
            if (focusSearch) showKeyboardForSearch()
            return
        }
        isDrawerOpen = true
        isShowingVaultApps = false
        etDrawerSearch.setText("")
        refreshDrawerList()

        val settings = appInstance.settingsRepo.getSettings()
        val duration = if (settings.ultraLightMode || isBatterySaverActive()) {
            90L
        } else {
            (220f / settings.animationSpeed.coerceIn(0.5f, 1.5f)).toLong()
        }

        drawerOverlay.visibility = View.VISIBLE
        drawerOverlay.alpha = 0f
        drawerContent.scaleX = 0.96f
        drawerContent.scaleY = 0.96f
        drawerContent.translationY = dp(22).toFloat()

        drawerOverlay.animate()
            .alpha(1f)
            .setDuration(duration)
            .setInterpolator(DecelerateInterpolator())
            .start()
        drawerContent.animate()
            .scaleX(1f)
            .scaleY(1f)
            .translationY(0f)
            .setDuration(duration)
            .setInterpolator(DecelerateInterpolator())
            .start()

        if (focusSearch) showKeyboardForSearch()
    }

    private fun closeDrawer() {
        if (!isDrawerOpen) return
        isDrawerOpen = false
        isShowingVaultApps = false
        hideKeyboard()

        val settings = appInstance.settingsRepo.getSettings()
        val duration = if (settings.ultraLightMode || isBatterySaverActive()) {
            80L
        } else {
            (180f / settings.animationSpeed.coerceIn(0.5f, 1.5f)).toLong()
        }

        drawerOverlay.animate()
            .alpha(0f)
            .setDuration(duration)
            .withEndAction {
                drawerOverlay.visibility = View.GONE
                etDrawerSearch.setText("")
            }
            .start()
        drawerContent.animate()
            .scaleX(0.97f)
            .scaleY(0.97f)
            .translationY(dp(16).toFloat())
            .setDuration(duration)
            .start()
    }

    private fun handleAppLaunchRequest(app: AppInfo) {
        val ov = appInstance.settingsRepo.getOverride(app.packageName)
        if (ov?.focusGateEnabled == true) {
            focusGate.show(app) { launchAppDirectly(app) }
        } else {
            launchAppDirectly(app)
        }
    }

    private fun launchAppDirectly(app: AppInfo) {
        try {
            val intent = packageManager.getLaunchIntentForPackage(app.packageName)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(intent)
                appInstance.settingsRepo.recordLaunch(app.packageName)
                if (isDrawerOpen) closeDrawer()
            } else {
                Toast.makeText(this, "Cannot launch ${app.originalLabel}", Toast.LENGTH_SHORT).show()
            }
        } catch (_: Throwable) {
            Toast.makeText(this, "App unavailable", Toast.LENGTH_SHORT).show()
        }
    }

    private fun unlockPrivateVault() {
        val bm = BiometricManager.from(this)
        val canAuth = bm.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        )
        if (canAuth != BiometricManager.BIOMETRIC_SUCCESS) {
            isShowingVaultApps = true
            etDrawerSearch.setText("")
            refreshDrawerList()
            Toast.makeText(this, "Private Vault opened (No device lock set)", Toast.LENGTH_SHORT).show()
            return
        }

        val prompt = BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    isShowingVaultApps = true
                    etDrawerSearch.setText("")
                    refreshDrawerList()
                    Toast.makeText(this@LauncherActivity, "Private Vault Unlocked", Toast.LENGTH_SHORT).show()
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Soham Private Vault")
            .setSubtitle("Verify to reveal hidden apps")
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
            .build()
        prompt.authenticate(info)
    }

    private fun showHomeQuickMenu() {
        val settings = appInstance.settingsRepo.getSettings()
        val items = arrayOf(
            "Soham Settings & Aura Studio",
            "4 Aesthetic Wallpapers",
            "Personal Widget Studio",
            "Switch Profile (Current: ${settings.activeProfile.label})",
            if (settings.oneHandedMode) "Disable One-Handed Reach" else "Enable One-Handed Reach",
            if (settings.layoutLocked) "Unlock Home Layout" else "Lock Home Layout"
        )
        AlertDialog.Builder(this)
            .setTitle("Soham Launcher • SAROTECH")
            .setItems(items) { _, which ->
                when (which) {
                    0 -> startActivity(Intent(this, SettingsActivity::class.java))
                    1 -> startActivity(Intent(this, WallpaperPickerActivity::class.java))
                    2 -> startActivity(Intent(this, WidgetStudioActivity::class.java))
                    3 -> showProfilePicker()
                    4 -> {
                        appInstance.settingsRepo.updateSettings { it.copy(oneHandedMode = !it.oneHandedMode) }
                        applySettingsToUi()
                    }
                    5 -> {
                        val next = appInstance.settingsRepo.updateSettings { it.copy(layoutLocked = !it.layoutLocked) }
                        Toast.makeText(this, if (next.layoutLocked) "Layout Locked" else "Layout Unlocked", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .show()
    }

    private fun showProfilePicker() {
        val profiles = LauncherProfile.values()
        AlertDialog.Builder(this)
            .setTitle("Switch Layout Profile")
            .setItems(profiles.map { it.label }.toTypedArray()) { _, which ->
                appInstance.settingsRepo.applyProfile(profiles[which])
                applySettingsToUi()
                refreshGridDataOnly()
                Toast.makeText(this, "${profiles[which].label} activated", Toast.LENGTH_SHORT).show()
            }
            .show()
    }

    private fun showFolderOptions(folder: FolderItem) {
        if (appInstance.settingsRepo.getSettings().layoutLocked) {
            Toast.makeText(this, "Layout is locked", Toast.LENGTH_SHORT).show()
            return
        }
        AlertDialog.Builder(this)
            .setTitle(folder.name)
            .setItems(arrayOf("Open Folder", "Delete Folder")) { _, which ->
                if (which == 0) {
                    FolderDialog.show(
                        this, uiScope, folder, appInstance.appRepo,
                        appInstance.settingsRepo, appInstance.iconCache,
                        appInstance.isSafeMode, { handleAppLaunchRequest(it) }, { refreshGridDataOnly() }
                    )
                } else {
                    appInstance.settingsRepo.saveFolders(appInstance.settingsRepo.getFolders().filterNot { it.id == folder.id })
                    refreshGridDataOnly()
                }
            }
            .show()
    }

    private fun showKeyboardForSearch() {
        etDrawerSearch.requestFocus()
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.showSoftInput(etDrawerSearch, InputMethodManager.SHOW_IMPLICIT)
    }

    private fun hideKeyboard() {
        etDrawerSearch.clearFocus()
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(etDrawerSearch.windowToken, 0)
    }

    private fun dp(v: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()
}
