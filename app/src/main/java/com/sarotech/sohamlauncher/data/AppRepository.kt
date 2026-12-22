package com.sarotech.sohamlauncher.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.drawable.Drawable
import android.os.Build
import com.sarotech.sohamlauncher.model.AppCategory
import com.sarotech.sohamlauncher.model.AppInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser

class AppRepository(
    private val context: Context,
    private val settingsRepo: SettingsRepository
) {
    private val pm: PackageManager = context.packageManager

    @Volatile
    private var cachedApps: List<AppInfo> = emptyList()

    private var loadedIconPackPkg: String = ""
    private var iconPackComponentMap: Map<String, String> = emptyMap()

    suspend fun loadInstalledApps(forceRefresh: Boolean = false): List<AppInfo> =
        withContext(Dispatchers.IO) {
            if (!forceRefresh && cachedApps.isNotEmpty()) return@withContext cachedApps

            val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val resolved: List<ResolveInfo> = queryLauncherActivities(mainIntent)
            val counts = settingsRepo.getLaunchCounts()
            val selfPkg = context.packageName

            val list = resolved.mapNotNull { info ->
                val actInfo = info.activityInfo ?: return@mapNotNull null
                val pkg = actInfo.packageName ?: return@mapNotNull null
                if (pkg == selfPkg) return@mapNotNull null
                val label = info.loadLabel(pm)?.toString()?.trim().orEmpty().ifBlank { pkg }
                AppInfo(
                    packageName = pkg,
                    activityName = actInfo.name,
                    originalLabel = label,
                    category = inferCategory(pkg, label),
                    launchCount = counts[pkg] ?: 0,
                    lastUsedMs = settingsRepo.getLastUsedMs(pkg)
                )
            }
                .distinctBy { it.packageName }
                .sortedBy { it.originalLabel.lowercase() }

            cachedApps = list
            list
        }

    fun getCachedApps(): List<AppInfo> = cachedApps

    fun getAppByPackage(pkg: String): AppInfo? = cachedApps.firstOrNull { it.packageName == pkg }

    fun getDisplayLabel(app: AppInfo): String {
        val ov = settingsRepo.getOverride(app.packageName)
        return if (!ov?.customLabel.isNullOrBlank()) ov!!.customLabel else app.originalLabel
    }

    fun getSuggestedApps(limit: Int = 4): List<AppInfo> {
        val overrides = settingsRepo.getAllOverrides()
        val visible = cachedApps.filter { overrides[it.packageName]?.hiddenInVault != true }
        val ranked = visible.sortedWith(
            compareByDescending<AppInfo> { it.launchCount }
                .thenByDescending { it.lastUsedMs }
                .thenBy { it.originalLabel.lowercase() }
        )
        return ranked.take(limit)
    }

    fun getRawIconDrawable(app: AppInfo, iconPackPackage: String): Drawable? {
        if (iconPackPackage.isNotBlank()) {
            loadIconPackDrawable(iconPackPackage, app.packageName, app.activityName)?.let { return it }
        }
        return try {
            pm.getActivityIcon(app.componentName())
        } catch (_: Throwable) {
            try {
                pm.getApplicationIcon(app.packageName)
            } catch (_: Throwable) {
                null
            }
        }
    }

    fun discoverInstalledIconPacks(): List<Pair<String, String>> {
        val packs = linkedMapOf<String, String>()
        val actions = listOf(
            "org.adw.launcher.THEMES",
            "com.novalauncher.THEME",
            "com.gau.go.launcherex.theme"
        )
        for (action in actions) {
            val resolved = queryLauncherActivities(Intent(action))
            for (r in resolved) {
                val pkg = r.activityInfo?.packageName ?: continue
                if (!packs.containsKey(pkg)) {
                    packs[pkg] = r.loadLabel(pm)?.toString()?.ifBlank { pkg } ?: pkg
                }
            }
        }
        return packs.entries.map { it.key to it.value }
    }

    private fun loadIconPackDrawable(packPkg: String, targetPkg: String, targetAct: String): Drawable? {
        return try {
            val packRes = pm.getResourcesForApplication(packPkg)
            if (loadedIconPackPkg != packPkg) {
                iconPackComponentMap = parseAppFilter(packRes, packPkg)
                loadedIconPackPkg = packPkg
            }
            val keyFull = "ComponentInfo{$targetPkg/$targetAct}"
            val drawableName = iconPackComponentMap[keyFull]
                ?: iconPackComponentMap.entries.firstOrNull { it.key.startsWith("ComponentInfo{$targetPkg/") }?.value
                ?: return null
            val resId = packRes.getIdentifier(drawableName, "drawable", packPkg)
            if (resId != 0) packRes.getDrawable(resId, null) else null
        } catch (_: Throwable) {
            null
        }
    }

    private fun parseAppFilter(res: android.content.res.Resources, packPkg: String): Map<String, String> {
        val map = mutableMapOf<String, String>()
        try {
            val xmlId = res.getIdentifier("appfilter", "xml", packPkg)
            if (xmlId == 0) return map
            val parser = res.getXml(xmlId)
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && parser.name == "item") {
                    val comp = parser.getAttributeValue(null, "component")
                    val draw = parser.getAttributeValue(null, "drawable")
                    if (!comp.isNullOrBlank() && !draw.isNullOrBlank()) {
                        map[comp] = draw
                    }
                }
                event = parser.next()
            }
        } catch (_: Throwable) {
        }
        return map
    }

    @Suppress("DEPRECATION")
    private fun queryLauncherActivities(intent: Intent): List<ResolveInfo> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            pm.queryIntentActivities(intent, 0)
        }
    }

    private fun inferCategory(pkg: String, label: String): AppCategory {
        val s = (pkg + " " + label).lowercase()
        return when {
            s.contains("whatsapp") || s.contains("instagram") || s.contains("telegram") ||
                s.contains("facebook") || s.contains("snapchat") || s.contains("twitter") ||
                s.contains("messaging") || s.contains("dialer") || s.contains("phone") ||
                s.contains("contacts") || s.contains("mail") -> AppCategory.SOCIAL
            s.contains("youtube") || s.contains("litube") || s.contains("music") ||
                s.contains("spotify") || s.contains("gallery") || s.contains("photos") ||
                s.contains("camera") || s.contains("snapseed") || s.contains("video") ||
                s.contains("mxplayer") -> AppCategory.MEDIA
            s.contains("github") || s.contains("termux") || s.contains("gemini") ||
                s.contains("chatgpt") || s.contains("claude") || s.contains("study") ||
                s.contains("notes") || s.contains("pdf") || s.contains("docs") ||
                s.contains("books") || s.contains("compiler") || s.contains("sarotech") ||
                s.contains("fdroid") || s.contains("code") -> AppCategory.STUDY_DEV
            else -> AppCategory.TOOLS
        }
    }
}
