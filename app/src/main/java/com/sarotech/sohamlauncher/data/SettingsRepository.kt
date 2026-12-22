package com.sarotech.sohamlauncher.data

import android.content.Context
import com.sarotech.sohamlauncher.model.DockStyle
import com.sarotech.sohamlauncher.model.EdgeImmersion
import com.sarotech.sohamlauncher.model.FolderItem
import com.sarotech.sohamlauncher.model.GlobalIconStyle
import com.sarotech.sohamlauncher.model.GlowMode
import com.sarotech.sohamlauncher.model.IconShape
import com.sarotech.sohamlauncher.model.LauncherProfile
import com.sarotech.sohamlauncher.model.LauncherSettings
import com.sarotech.sohamlauncher.model.PerAppOverride
import org.json.JSONArray
import org.json.JSONObject

class SettingsRepository(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Volatile
    private var cachedSettings: LauncherSettings? = null

    @Volatile
    private var cachedOverrides: MutableMap<String, PerAppOverride>? = null

    fun getSettings(): LauncherSettings {
        cachedSettings?.let { return it }
        val raw = prefs.getString(KEY_SETTINGS, null)
        val parsed = try {
            if (raw != null) LauncherSettings.fromJson(JSONObject(raw)) else LauncherSettings()
        } catch (_: Throwable) {
            LauncherSettings()
        }
        cachedSettings = parsed
        return parsed
    }

    fun saveSettings(settings: LauncherSettings) {
        cachedSettings = settings
        prefs.edit().putString(KEY_SETTINGS, settings.toJson().toString()).apply()
    }

    fun updateSettings(transform: (LauncherSettings) -> LauncherSettings): LauncherSettings {
        val next = transform(getSettings())
        saveSettings(next)
        return next
    }

    fun getAllOverrides(): Map<String, PerAppOverride> {
        cachedOverrides?.let { return it }
        val map = mutableMapOf<String, PerAppOverride>()
        val raw = prefs.getString(KEY_OVERRIDES, null)
        if (!raw.isNullOrBlank()) {
            try {
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    val item = PerAppOverride.fromJson(arr.getJSONObject(i))
                    if (item.packageName.isNotBlank()) map[item.packageName] = item
                }
            } catch (_: Throwable) {
            }
        }
        cachedOverrides = map
        return map
    }

    fun getOverride(packageName: String): PerAppOverride? = getAllOverrides()[packageName]

    fun saveOverride(override: PerAppOverride) {
        val map = getAllOverrides().toMutableMap()
        map[override.packageName] = override
        persistOverrides(map)
    }

    fun removeOverride(packageName: String) {
        val map = getAllOverrides().toMutableMap()
        map.remove(packageName)
        persistOverrides(map)
    }

    private fun persistOverrides(map: MutableMap<String, PerAppOverride>) {
        cachedOverrides = map
        val arr = JSONArray()
        map.values.forEach { arr.put(it.toJson()) }
        prefs.edit().putString(KEY_OVERRIDES, arr.toString()).apply()
    }

    fun getPinnedHomePackages(): List<String> {
        val raw = prefs.getString(KEY_HOME_APPS, null) ?: return emptyList()
        return parseStringList(raw)
    }

    fun savePinnedHomePackages(packages: List<String>) {
        prefs.edit().putString(KEY_HOME_APPS, JSONArray(packages.distinct()).toString()).apply()
    }

    fun getDockPackages(): List<String> {
        val raw = prefs.getString(KEY_DOCK_APPS, null) ?: return emptyList()
        return parseStringList(raw)
    }

    fun saveDockPackages(packages: List<String>) {
        prefs.edit().putString(KEY_DOCK_APPS, JSONArray(packages.distinct().take(5)).toString()).apply()
    }

    fun getFolders(): List<FolderItem> {
        val raw = prefs.getString(KEY_FOLDERS, null) ?: return emptyList()
        val list = mutableListOf<FolderItem>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                list.add(FolderItem.fromJson(arr.getJSONObject(i)))
            }
        } catch (_: Throwable) {
        }
        return list
    }

    fun saveFolders(folders: List<FolderItem>) {
        val arr = JSONArray()
        folders.forEach { arr.put(it.toJson()) }
        prefs.edit().putString(KEY_FOLDERS, arr.toString()).apply()
    }

    fun recordLaunch(packageName: String) {
        val counts = getLaunchCounts().toMutableMap()
        counts[packageName] = (counts[packageName] ?: 0) + 1
        val obj = JSONObject()
        counts.forEach { (k, v) -> obj.put(k, v) }
        prefs.edit()
            .putString(KEY_LAUNCH_COUNTS, obj.toString())
            .putLong("last_used_$packageName", System.currentTimeMillis())
            .apply()
    }

    fun getLaunchCounts(): Map<String, Int> {
        val raw = prefs.getString(KEY_LAUNCH_COUNTS, null) ?: return emptyMap()
        val map = mutableMapOf<String, Int>()
        try {
            val obj = JSONObject(raw)
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                map[k] = obj.optInt(k, 0)
            }
        } catch (_: Throwable) {
        }
        return map
    }

    fun getLastUsedMs(packageName: String): Long = prefs.getLong("last_used_$packageName", 0L)

    fun applyLookPreset(presetName: String): LauncherSettings {
        return updateSettings { cur ->
            val style = when (presetName) {
                PRESET_GLAMOUR_AURA -> cur.iconStyle.copy(
                    glowMode = GlowMode.GLAMOUR,
                    glowIntensity = 0.85f,
                    glowRadiusRatio = 0.22f,
                    shape = IconShape.CIRCLE,
                    iconOpacity = 1.0f,
                    backplateOpacity = 0.90f,
                    saturation = 1.0f
                )
                PRESET_PURE_OBSIDIAN -> cur.iconStyle.copy(
                    glowMode = GlowMode.SOFT,
                    glowIntensity = 0.48f,
                    glowRadiusRatio = 0.16f,
                    shape = IconShape.SQUIRCLE,
                    iconOpacity = 0.92f,
                    backplateOpacity = 0.72f,
                    saturation = 0.82f
                )
                PRESET_MUTED_ZEN -> cur.iconStyle.copy(
                    glowMode = GlowMode.SOFT,
                    glowIntensity = 0.38f,
                    glowRadiusRatio = 0.15f,
                    shape = IconShape.CIRCLE,
                    iconOpacity = 0.84f,
                    backplateOpacity = 0.60f,
                    saturation = 0.15f
                )
                PRESET_GLASS_SQUIRCLE -> cur.iconStyle.copy(
                    glowMode = GlowMode.GLAMOUR,
                    glowIntensity = 0.70f,
                    glowRadiusRatio = 0.19f,
                    shape = IconShape.ROUNDED_SQUARE,
                    cornerRadiusRatio = 0.30f,
                    iconOpacity = 0.95f,
                    backplateOpacity = 0.55f,
                    saturation = 0.95f
                )
                else -> GlobalIconStyle()
            }
            cur.copy(iconStyle = style)
        }
    }

    fun applyProfile(profile: LauncherProfile): LauncherSettings {
        return updateSettings { cur ->
            when (profile) {
                LauncherProfile.NORMAL -> cur.copy(
                    activeProfile = profile,
                    ultraLightMode = false,
                    edgeImmersion = EdgeImmersion.PURE_BEZELLESS,
                    dockStyle = DockStyle.TRANSPARENT,
                    iconStyle = cur.iconStyle.copy(
                        glowMode = GlowMode.GLAMOUR,
                        saturation = 1.0f,
                        iconOpacity = 1.0f
                    )
                )
                LauncherProfile.STUDY_FOCUS -> cur.copy(
                    activeProfile = profile,
                    showSuggestedApps = false,
                    edgeImmersion = EdgeImmersion.PURE_BEZELLESS,
                    iconStyle = cur.iconStyle.copy(
                        glowMode = GlowMode.SOFT,
                        saturation = 0.35f,
                        iconOpacity = 0.86f
                    )
                )
                LauncherProfile.NIGHT_ZEN -> cur.copy(
                    activeProfile = profile,
                    edgeImmersion = EdgeImmersion.PURE_BEZELLESS,
                    centerGlowStrength = 0.30f,
                    iconStyle = cur.iconStyle.copy(
                        glowMode = GlowMode.SOFT,
                        glowIntensity = 0.42f,
                        iconOpacity = 0.78f,
                        saturation = 0.65f
                    )
                )
            }
        }
    }

    fun exportFullBackupJson(): String {
        val root = JSONObject()
        root.put("app", "Soham Launcher")
        root.put("brand", "SAROTECH")
        root.put("developer", "Prashant Latta")
        root.put("schemaVersion", 1)
        root.put("settings", getSettings().toJson())

        val ovArr = JSONArray()
        getAllOverrides().values.forEach { ovArr.put(it.toJson()) }
        root.put("overrides", ovArr)

        root.put("homeApps", JSONArray(getPinnedHomePackages()))
        root.put("dockApps", JSONArray(getDockPackages()))

        val folderArr = JSONArray()
        getFolders().forEach { folderArr.put(it.toJson()) }
        root.put("folders", folderArr)

        return root.toString(2)
    }

    fun importFullBackupJson(jsonText: String): Boolean {
        return try {
            val root = JSONObject(jsonText)
            if (root.has("settings")) {
                saveSettings(LauncherSettings.fromJson(root.getJSONObject("settings")))
            }
            if (root.has("overrides")) {
                val arr = root.getJSONArray("overrides")
                val map = mutableMapOf<String, PerAppOverride>()
                for (i in 0 until arr.length()) {
                    val ov = PerAppOverride.fromJson(arr.getJSONObject(i))
                    if (ov.packageName.isNotBlank()) map[ov.packageName] = ov
                }
                persistOverrides(map)
            }
            if (root.has("homeApps")) {
                savePinnedHomePackages(parseJsonArray(root.getJSONArray("homeApps")))
            }
            if (root.has("dockApps")) {
                saveDockPackages(parseJsonArray(root.getJSONArray("dockApps")))
            }
            if (root.has("folders")) {
                val arr = root.getJSONArray("folders")
                val list = mutableListOf<FolderItem>()
                for (i in 0 until arr.length()) {
                    list.add(FolderItem.fromJson(arr.getJSONObject(i)))
                }
                saveFolders(list)
            }
            true
        } catch (_: Throwable) {
            false
        }
    }

    private fun parseStringList(raw: String): List<String> = try {
        parseJsonArray(JSONArray(raw))
    } catch (_: Throwable) {
        emptyList()
    }

    private fun parseJsonArray(arr: JSONArray): List<String> {
        val list = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            val v = arr.optString(i)
            if (v.isNotBlank()) list.add(v)
        }
        return list
    }

    companion object {
        private const val PREFS_NAME = "soham_launcher_prefs"
        private const val KEY_SETTINGS = "settings_json"
        private const val KEY_OVERRIDES = "overrides_json"
        private const val KEY_HOME_APPS = "home_apps_json"
        private const val KEY_DOCK_APPS = "dock_apps_json"
        private const val KEY_FOLDERS = "folders_json"
        private const val KEY_LAUNCH_COUNTS = "launch_counts_json"

        const val PRESET_GLAMOUR_AURA = "Glamour Aura"
        const val PRESET_PURE_OBSIDIAN = "Pure Obsidian"
        const val PRESET_MUTED_ZEN = "Muted Zen"
        const val PRESET_GLASS_SQUIRCLE = "Glass Squircle"
    }
}
