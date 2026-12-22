package com.sarotech.sohamlauncher.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.util.LruCache
import com.sarotech.sohamlauncher.data.AppRepository
import com.sarotech.sohamlauncher.model.AppInfo
import com.sarotech.sohamlauncher.model.GlobalIconStyle
import com.sarotech.sohamlauncher.model.PerAppOverride
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class IconCacheManager(context: Context) {

    private val diskDir = File(context.cacheDir, "soham_aura_icons").apply { mkdirs() }

    private val memoryCache: LruCache<String, Bitmap> = object : LruCache<String, Bitmap>(
        ((Runtime.getRuntime().maxMemory() / 1024L) / 10L).toInt().coerceIn(4096, 20480)
    ) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    private fun makeKey(
        pkg: String,
        globalStyle: GlobalIconStyle,
        override: PerAppOverride?,
        ultraLight: Boolean
    ): String {
        val ovSig = override?.cacheSignature() ?: "def"
        val raw = "${pkg}_${globalStyle.cacheSignature()}_${ovSig}_${if (ultraLight) 1 else 0}"
        return "${pkg.replace('.', '_')}_${raw.hashCode()}"
    }

    fun getCachedImmediate(
        pkg: String,
        globalStyle: GlobalIconStyle,
        override: PerAppOverride?,
        ultraLight: Boolean
    ): Bitmap? = memoryCache.get(makeKey(pkg, globalStyle, override, ultraLight))

    suspend fun getOrRenderIcon(
        app: AppInfo,
        appRepo: AppRepository,
        globalStyle: GlobalIconStyle,
        override: PerAppOverride?,
        ultraLight: Boolean
    ): Bitmap = withContext(Dispatchers.Default) {
        val key = makeKey(app.packageName, globalStyle, override, ultraLight)
        memoryCache.get(key)?.let { return@withContext it }

        val diskFile = File(diskDir, "$key.webp")
        if (diskFile.exists()) {
            val decoded = BitmapFactory.decodeFile(diskFile.absolutePath)
            if (decoded != null) {
                memoryCache.put(key, decoded)
                return@withContext decoded
            }
        }

        val rawDrawable = appRepo.getRawIconDrawable(app, globalStyle.externalIconPackPackage)
        val rendered = IconStyleEngine.renderStyledIcon(
            rawDrawable = rawDrawable,
            globalStyle = globalStyle,
            override = override,
            outputSizePx = 192,
            ultraLight = ultraLight
        )
        memoryCache.put(key, rendered)
        saveToDisk(diskFile, rendered)
        rendered
    }

    fun invalidatePackage(packageName: String) {
        val prefix = packageName.replace('.', '_') + "_"
        memoryCache.snapshot().keys.filter { it.startsWith(prefix) }.forEach { memoryCache.remove(it) }
        diskDir.listFiles()?.filter { it.name.startsWith(prefix) }?.forEach { it.delete() }
    }

    fun clearAll() {
        memoryCache.evictAll()
        diskDir.listFiles()?.forEach { it.delete() }
    }

    fun cachedKb(): Int = memoryCache.size()

    fun cachedItemCount(): Int = memoryCache.snapshot().size

    private fun saveToDisk(file: File, bitmap: Bitmap) {
        try {
            val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSY
            } else {
                @Suppress("DEPRECATION")
                Bitmap.CompressFormat.WEBP
            }
            FileOutputStream(file).use { out ->
                bitmap.compress(format, 88, out)
            }
        } catch (_: Throwable) {
        }
    }
}
