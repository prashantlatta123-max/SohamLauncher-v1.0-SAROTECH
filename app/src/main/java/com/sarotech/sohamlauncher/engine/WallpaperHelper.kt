package com.sarotech.sohamlauncher.engine

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.sarotech.sohamlauncher.R

data class InbuiltWallpaper(
    val index: Int,
    val title: String,
    val subtitle: String,
    val drawableRes: Int,
    val accentColor: Int
)

object WallpaperHelper {

    val inbuiltWallpapers = listOf(
        InbuiltWallpaper(
            index = 0,
            title = "Golden Aura Silk",
            subtitle = "Obsidian & champagne bronze wave",
            drawableRes = R.drawable.wall_golden_aura_silk,
            accentColor = 0xFFD9B67A.toInt()
        ),
        InbuiltWallpaper(
            index = 1,
            title = "Cosmic Indigo Breath",
            subtitle = "Midnight navy & twilight violet glow",
            drawableRes = R.drawable.wall_cosmic_indigo_breath,
            accentColor = 0xFF8E9EFF.toInt()
        ),
        InbuiltWallpaper(
            index = 2,
            title = "Moonlight Glass Mist",
            subtitle = "Smoked graphite & frosted silver ribbons",
            drawableRes = R.drawable.wall_moonlight_glass_mist,
            accentColor = 0xFFD5DCE6.toInt()
        ),
        InbuiltWallpaper(
            index = 3,
            title = "Emerald Shadow Aura",
            subtitle = "Deep forest obsidian & misty teal",
            drawableRes = R.drawable.wall_emerald_shadow_aura,
            accentColor = 0xFF69C9A5.toInt()
        )
    )

    fun applyInbuiltWallpaper(context: Context, index: Int, flags: Int): Boolean {
        val wp = inbuiltWallpapers.getOrElse(index) { inbuiltWallpapers.first() }
        return try {
            val wm = WallpaperManager.getInstance(context)
            val bmp = BitmapFactory.decodeResource(context.resources, wp.drawableRes)
            wm.setBitmap(bmp, null, true, flags)
            bmp.recycle()
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun loadCenterGlowBitmap(context: Context, activeWallpaperIndex: Int): Bitmap? {
        val wp = inbuiltWallpapers.getOrElse(activeWallpaperIndex) { inbuiltWallpapers.first() }
        return try {
            val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
            val decoded = BitmapFactory.decodeResource(context.resources, wp.drawableRes, opts)
                ?: return null
            val tiny = Bitmap.createScaledBitmap(decoded, 48, 86, true)
            decoded.recycle()
            val softened = Bitmap.createScaledBitmap(tiny, 180, 320, true)
            tiny.recycle()
            softened
        } catch (_: Throwable) {
            null
        }
    }
}
