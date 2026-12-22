package com.sarotech.sohamlauncher.model

import android.content.ComponentName
import org.json.JSONArray
import org.json.JSONObject

enum class IconShape(val label: String) {
    CIRCLE("Circle"),
    SQUIRCLE("Squircle"),
    ROUNDED_SQUARE("Rounded Square"),
    TEARDROP("Teardrop / Leaf"),
    PEBBLE("Pebble"),
    HEXAGON("Hexagon"),
    ORIGINAL("Original")
}

enum class GlowMode(val label: String) {
    OFF("Off"),
    SOFT("Soft Aura"),
    GLAMOUR("Glamour Glow")
}

enum class EdgeImmersion(val label: String) {
    OFF("Off"),
    SOFT_VIGNETTE("Soft Vignette"),
    PURE_BEZELLESS("Pure Bezel-less")
}

enum class LabelCase(val label: String) {
    NORMAL("Normal"),
    LOWERCASE("lowercase"),
    UPPERCASE("UPPERCASE")
}

enum class DockStyle(val label: String) {
    TRANSPARENT("Transparent"),
    FROSTED_GLASS("Frosted Glass"),
    DARK_VIGNETTE("Dark Vignette")
}

enum class LauncherProfile(val label: String) {
    NORMAL("Normal"),
    STUDY_FOCUS("Study / Focus"),
    NIGHT_ZEN("Night Zen")
}

enum class WidgetType(val label: String) {
    SCREEN_TIME("Screen Time"),
    SANKALPA("Sankalpa Focus"),
    MINIMAL_CLOCK("Minimal Clock"),
    BATTERY_PULSE("Battery Pulse")
}

enum class AppCategory(val label: String) {
    ALL("All"),
    TOOLS("Tools"),
    SOCIAL("Social"),
    MEDIA("Media"),
    STUDY_DEV("Study / Dev")
}

data class GlobalIconStyle(
    val syncHomeAndDrawer: Boolean = true,
    val glowMode: GlowMode = GlowMode.GLAMOUR,
    val glowIntensity: Float = 0.78f,
    val glowRadiusRatio: Float = 0.20f,
    val iconSizeScale: Float = 1.0f,
    val innerLogoScale: Float = 0.82f,
    val iconOpacity: Float = 1.0f,
    val backplateOpacity: Float = 0.88f,
    val shape: IconShape = IconShape.CIRCLE,
    val cornerRadiusRatio: Float = 0.26f,
    val adaptiveNormalizer: Boolean = true,
    val saturation: Float = 1.0f,
    val wallpaperTintColor: Int = 0,
    val wallpaperTintStrength: Float = 0.0f,
    val showLabels: Boolean = true,
    val autoFitTwoLines: Boolean = true,
    val labelSizeSp: Float = 11.5f,
    val labelCase: LabelCase = LabelCase.NORMAL,
    val labelOpacity: Float = 0.94f,
    val externalIconPackPackage: String = ""
) {
    fun cacheSignature(): String = buildString {
        append(glowMode.ordinal).append('_')
        append((glowIntensity * 100).toInt()).append('_')
        append((glowRadiusRatio * 100).toInt()).append('_')
        append((iconSizeScale * 100).toInt()).append('_')
        append((innerLogoScale * 100).toInt()).append('_')
        append((iconOpacity * 100).toInt()).append('_')
        append((backplateOpacity * 100).toInt()).append('_')
        append(shape.ordinal).append('_')
        append((cornerRadiusRatio * 100).toInt()).append('_')
        append(if (adaptiveNormalizer) 1 else 0).append('_')
        append((saturation * 100).toInt()).append('_')
        append(wallpaperTintColor).append('_')
        append((wallpaperTintStrength * 100).toInt()).append('_')
        append(externalIconPackPackage.hashCode())
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("syncHomeAndDrawer", syncHomeAndDrawer)
        put("glowMode", glowMode.name)
        put("glowIntensity", glowIntensity.toDouble())
        put("glowRadiusRatio", glowRadiusRatio.toDouble())
        put("iconSizeScale", iconSizeScale.toDouble())
        put("innerLogoScale", innerLogoScale.toDouble())
        put("iconOpacity", iconOpacity.toDouble())
        put("backplateOpacity", backplateOpacity.toDouble())
        put("shape", shape.name)
        put("cornerRadiusRatio", cornerRadiusRatio.toDouble())
        put("adaptiveNormalizer", adaptiveNormalizer)
        put("saturation", saturation.toDouble())
        put("wallpaperTintColor", wallpaperTintColor)
        put("wallpaperTintStrength", wallpaperTintStrength.toDouble())
        put("showLabels", showLabels)
        put("autoFitTwoLines", autoFitTwoLines)
        put("labelSizeSp", labelSizeSp.toDouble())
        put("labelCase", labelCase.name)
        put("labelOpacity", labelOpacity.toDouble())
        put("externalIconPackPackage", externalIconPackPackage)
    }

    companion object {
        fun fromJson(o: JSONObject?): GlobalIconStyle {
            if (o == null) return GlobalIconStyle()
            return GlobalIconStyle(
                syncHomeAndDrawer = o.optBoolean("syncHomeAndDrawer", true),
                glowMode = enumValueOrDefault(o.optString("glowMode"), GlowMode.GLAMOUR),
                glowIntensity = o.optDouble("glowIntensity", 0.78).toFloat().coerceIn(0f, 1f),
                glowRadiusRatio = o.optDouble("glowRadiusRatio", 0.20).toFloat().coerceIn(0.08f, 0.30f),
                iconSizeScale = o.optDouble("iconSizeScale", 1.0).toFloat().coerceIn(0.70f, 1.30f),
                innerLogoScale = o.optDouble("innerLogoScale", 0.82).toFloat().coerceIn(0.60f, 1.0f),
                iconOpacity = o.optDouble("iconOpacity", 1.0).toFloat().coerceIn(0.20f, 1.0f),
                backplateOpacity = o.optDouble("backplateOpacity", 0.88).toFloat().coerceIn(0f, 1.0f),
                shape = enumValueOrDefault(o.optString("shape"), IconShape.CIRCLE),
                cornerRadiusRatio = o.optDouble("cornerRadiusRatio", 0.26).toFloat().coerceIn(0.10f, 0.45f),
                adaptiveNormalizer = o.optBoolean("adaptiveNormalizer", true),
                saturation = o.optDouble("saturation", 1.0).toFloat().coerceIn(0f, 1.0f),
                wallpaperTintColor = o.optInt("wallpaperTintColor", 0),
                wallpaperTintStrength = o.optDouble("wallpaperTintStrength", 0.0).toFloat().coerceIn(0f, 0.50f),
                showLabels = o.optBoolean("showLabels", true),
                autoFitTwoLines = o.optBoolean("autoFitTwoLines", true),
                labelSizeSp = o.optDouble("labelSizeSp", 11.5).toFloat().coerceIn(9.5f, 14.5f),
                labelCase = enumValueOrDefault(o.optString("labelCase"), LabelCase.NORMAL),
                labelOpacity = o.optDouble("labelOpacity", 0.94).toFloat().coerceIn(0.30f, 1.0f),
                externalIconPackPackage = o.optString("externalIconPackPackage", "")
            )
        }
    }
}

data class PerAppOverride(
    val packageName: String,
    val customLabel: String = "",
    val hideLabel: Boolean = false,
    val sizeMultiplier: Float = 1.0f,
    val opacityMultiplier: Float = 1.0f,
    val customGlowColor: Int = 0,
    val swipeUpPackage: String = "",
    val hiddenInVault: Boolean = false,
    val focusGateEnabled: Boolean = false
) {
    fun cacheSignature(): String =
        "${(sizeMultiplier * 100).toInt()}_${(opacityMultiplier * 100).toInt()}_$customGlowColor"

    fun toJson(): JSONObject = JSONObject().apply {
        put("packageName", packageName)
        put("customLabel", customLabel)
        put("hideLabel", hideLabel)
        put("sizeMultiplier", sizeMultiplier.toDouble())
        put("opacityMultiplier", opacityMultiplier.toDouble())
        put("customGlowColor", customGlowColor)
        put("swipeUpPackage", swipeUpPackage)
        put("hiddenInVault", hiddenInVault)
        put("focusGateEnabled", focusGateEnabled)
    }

    companion object {
        fun fromJson(o: JSONObject): PerAppOverride = PerAppOverride(
            packageName = o.optString("packageName", ""),
            customLabel = o.optString("customLabel", ""),
            hideLabel = o.optBoolean("hideLabel", false),
            sizeMultiplier = o.optDouble("sizeMultiplier", 1.0).toFloat().coerceIn(0.70f, 1.30f),
            opacityMultiplier = o.optDouble("opacityMultiplier", 1.0).toFloat().coerceIn(0.25f, 1.0f),
            customGlowColor = o.optInt("customGlowColor", 0),
            swipeUpPackage = o.optString("swipeUpPackage", ""),
            hiddenInVault = o.optBoolean("hiddenInVault", false),
            focusGateEnabled = o.optBoolean("focusGateEnabled", false)
        )
    }
}

data class WidgetConfig(
    val id: String = "w_default",
    val type: WidgetType = WidgetType.SCREEN_TIME,
    val enabled: Boolean = true,
    val cornerRadiusDp: Float = 20f,
    val bgOpacity: Float = 0.68f,
    val auraBorderEnabled: Boolean = true,
    val auraBorderColor: Int = 0x55D9B67A,
    val textColor: Int = 0xFFF5F6FA.toInt(),
    val sankalpaText: String = "सोऽहम् — आज का लक्ष्य: शांत और एकाग्र अभ्यास"
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("type", type.name)
        put("enabled", enabled)
        put("cornerRadiusDp", cornerRadiusDp.toDouble())
        put("bgOpacity", bgOpacity.toDouble())
        put("auraBorderEnabled", auraBorderEnabled)
        put("auraBorderColor", auraBorderColor)
        put("textColor", textColor)
        put("sankalpaText", sankalpaText)
    }

    companion object {
        fun fromJson(o: JSONObject?): WidgetConfig {
            if (o == null) return WidgetConfig()
            return WidgetConfig(
                id = o.optString("id", "w_default"),
                type = enumValueOrDefault(o.optString("type"), WidgetType.SCREEN_TIME),
                enabled = o.optBoolean("enabled", true),
                cornerRadiusDp = o.optDouble("cornerRadiusDp", 20.0).toFloat().coerceIn(6f, 34f),
                bgOpacity = o.optDouble("bgOpacity", 0.68).toFloat().coerceIn(0.10f, 1.0f),
                auraBorderEnabled = o.optBoolean("auraBorderEnabled", true),
                auraBorderColor = o.optInt("auraBorderColor", 0x55D9B67A),
                textColor = o.optInt("textColor", 0xFFF5F6FA.toInt()),
                sankalpaText = o.optString("sankalpaText", "सोऽहम् — आज का लक्ष्य: शांत और एकाग्र अभ्यास")
            )
        }
    }
}

data class FolderItem(
    val id: String,
    val name: String,
    val packages: List<String>
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("packages", JSONArray(packages))
    }

    companion object {
        fun fromJson(o: JSONObject): FolderItem {
            val arr = o.optJSONArray("packages") ?: JSONArray()
            val list = mutableListOf<String>()
            for (i in 0 until arr.length()) {
                val p = arr.optString(i)
                if (p.isNotBlank()) list.add(p)
            }
            return FolderItem(
                id = o.optString("id", "f_${System.currentTimeMillis()}"),
                name = o.optString("name", "Folder"),
                packages = list
            )
        }
    }
}

data class LauncherSettings(
    val homeColumns: Int = 5,
    val drawerColumns: Int = 4,
    val showSuggestedApps: Boolean = true,
    val showCategoryChips: Boolean = true,
    val showHomeSearchBar: Boolean = true,
    val autoOpenKeyboardInDrawer: Boolean = false,
    val autoLaunchSingleSearchMatch: Boolean = false,
    val edgeImmersion: EdgeImmersion = EdgeImmersion.PURE_BEZELLESS,
    val centerGlowStrength: Float = 0.55f,
    val activeWallpaperIndex: Int = 0,
    val animationSpeed: Float = 1.0f,
    val hapticFeedback: Boolean = true,
    val auraPulseBadges: Boolean = true,
    val doubleTapToLock: Boolean = true,
    val swipeDownForSearch: Boolean = true,
    val layoutLocked: Boolean = false,
    val oneHandedMode: Boolean = false,
    val ultraLightMode: Boolean = false,
    val dockStyle: DockStyle = DockStyle.TRANSPARENT,
    val activeProfile: LauncherProfile = LauncherProfile.NORMAL,
    val iconStyle: GlobalIconStyle = GlobalIconStyle(),
    val primaryWidget: WidgetConfig = WidgetConfig(id = "w_primary", type = WidgetType.SCREEN_TIME),
    val secondaryWidget: WidgetConfig = WidgetConfig(id = "w_secondary", type = WidgetType.SANKALPA, enabled = true)
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("homeColumns", homeColumns)
        put("drawerColumns", drawerColumns)
        put("showSuggestedApps", showSuggestedApps)
        put("showCategoryChips", showCategoryChips)
        put("showHomeSearchBar", showHomeSearchBar)
        put("autoOpenKeyboardInDrawer", autoOpenKeyboardInDrawer)
        put("autoLaunchSingleSearchMatch", autoLaunchSingleSearchMatch)
        put("edgeImmersion", edgeImmersion.name)
        put("centerGlowStrength", centerGlowStrength.toDouble())
        put("activeWallpaperIndex", activeWallpaperIndex)
        put("animationSpeed", animationSpeed.toDouble())
        put("hapticFeedback", hapticFeedback)
        put("auraPulseBadges", auraPulseBadges)
        put("doubleTapToLock", doubleTapToLock)
        put("swipeDownForSearch", swipeDownForSearch)
        put("layoutLocked", layoutLocked)
        put("oneHandedMode", oneHandedMode)
        put("ultraLightMode", ultraLightMode)
        put("dockStyle", dockStyle.name)
        put("activeProfile", activeProfile.name)
        put("iconStyle", iconStyle.toJson())
        put("primaryWidget", primaryWidget.toJson())
        put("secondaryWidget", secondaryWidget.toJson())
    }

    companion object {
        fun fromJson(o: JSONObject?): LauncherSettings {
            if (o == null) return LauncherSettings()
            return LauncherSettings(
                homeColumns = o.optInt("homeColumns", 5).coerceIn(4, 6),
                drawerColumns = o.optInt("drawerColumns", 4).coerceIn(3, 5),
                showSuggestedApps = o.optBoolean("showSuggestedApps", true),
                showCategoryChips = o.optBoolean("showCategoryChips", true),
                showHomeSearchBar = o.optBoolean("showHomeSearchBar", true),
                autoOpenKeyboardInDrawer = o.optBoolean("autoOpenKeyboardInDrawer", false),
                autoLaunchSingleSearchMatch = o.optBoolean("autoLaunchSingleSearchMatch", false),
                edgeImmersion = enumValueOrDefault(o.optString("edgeImmersion"), EdgeImmersion.PURE_BEZELLESS),
                centerGlowStrength = o.optDouble("centerGlowStrength", 0.55).toFloat().coerceIn(0f, 1f),
                activeWallpaperIndex = o.optInt("activeWallpaperIndex", 0).coerceIn(0, 3),
                animationSpeed = o.optDouble("animationSpeed", 1.0).toFloat().coerceIn(0.5f, 1.5f),
                hapticFeedback = o.optBoolean("hapticFeedback", true),
                auraPulseBadges = o.optBoolean("auraPulseBadges", true),
                doubleTapToLock = o.optBoolean("doubleTapToLock", true),
                swipeDownForSearch = o.optBoolean("swipeDownForSearch", true),
                layoutLocked = o.optBoolean("layoutLocked", false),
                oneHandedMode = o.optBoolean("oneHandedMode", false),
                ultraLightMode = o.optBoolean("ultraLightMode", false),
                dockStyle = enumValueOrDefault(o.optString("dockStyle"), DockStyle.TRANSPARENT),
                activeProfile = enumValueOrDefault(o.optString("activeProfile"), LauncherProfile.NORMAL),
                iconStyle = GlobalIconStyle.fromJson(o.optJSONObject("iconStyle")),
                primaryWidget = WidgetConfig.fromJson(o.optJSONObject("primaryWidget")),
                secondaryWidget = WidgetConfig.fromJson(o.optJSONObject("secondaryWidget")).let {
                    if (o.has("secondaryWidget")) it
                    else WidgetConfig(id = "w_secondary", type = WidgetType.SANKALPA, enabled = true)
                }
            )
        }
    }
}

data class AppInfo(
    val packageName: String,
    val activityName: String,
    val originalLabel: String,
    val category: AppCategory,
    val launchCount: Int = 0,
    val lastUsedMs: Long = 0L
) {
    fun componentName(): ComponentName = ComponentName(packageName, activityName)
}

sealed class GridDisplayItem {
    data class AppEntry(val app: AppInfo) : GridDisplayItem()
    data class FolderEntry(val folder: FolderItem) : GridDisplayItem()
}

inline fun <reified T : Enum<T>> enumValueOrDefault(name: String?, default: T): T {
    if (name.isNullOrBlank()) return default
    return try {
        enumValueOf<T>(name)
    } catch (_: IllegalArgumentException) {
        default
    }
}
