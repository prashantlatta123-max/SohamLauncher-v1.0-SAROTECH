package com.sarotech.sohamlauncher.ui

import android.app.WallpaperManager
import android.graphics.Color
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import com.sarotech.sohamlauncher.R
import com.sarotech.sohamlauncher.SohamApp
import com.sarotech.sohamlauncher.engine.WallpaperHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class WallpaperPickerActivity : AppCompatActivity() {

    private val uiScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, true)
        setContentView(R.layout.activity_wallpapers)

        findViewById<TextView>(R.id.btnWallpaperBack).setOnClickListener { finish() }
        val cbAutoTint = findViewById<CheckBox>(R.id.cbAutoMatchTint)
        val curSettings = SohamApp.instance.settingsRepo.getSettings()
        cbAutoTint.isChecked = curSettings.iconStyle.wallpaperTintStrength > 0.05f

        val container = findViewById<LinearLayout>(R.id.wallpaperListContainer)
        WallpaperHelper.inbuiltWallpapers.forEach { wp ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundResource(R.drawable.bg_card_settings)
                setPadding(dp(12), dp(12), dp(12), dp(12))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(12) }
            }

            val thumb = ImageView(this).apply {
                setImageResource(wp.drawableRes)
                scaleType = ImageView.ScaleType.CENTER_CROP
                layoutParams = LinearLayout.LayoutParams(dp(78), dp(138))
            }

            val infoCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = dp(14)
                }
            }
            infoCol.addView(TextView(this).apply {
                text = wp.title
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                setTypeface(typeface, android.graphics.Typeface.BOLD)
            })
            infoCol.addView(TextView(this).apply {
                text = wp.subtitle
                setTextColor(0xFFA5AAB8.toInt())
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                setPadding(0, dp(4), 0, dp(12))
            })

            val btnApply = TextView(this).apply {
                text = if (curSettings.activeWallpaperIndex == wp.index) "Active • Re-Apply" else "Apply Wallpaper"
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                setBackgroundResource(R.drawable.bg_chip_active)
                setPadding(dp(14), dp(8), dp(14), dp(8))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
                )
                setOnClickListener {
                    promptApplyTarget(wp.index, wp.accentColor, cbAutoTint.isChecked)
                }
            }
            infoCol.addView(btnApply)

            card.addView(thumb)
            card.addView(infoCol)
            container.addView(card)
        }
    }

    private fun promptApplyTarget(wpIndex: Int, accentColor: Int, autoTint: Boolean) {
        val choices = arrayOf("Home Screen", "Lock Screen", "Both Home & Lock")
        AlertDialog.Builder(this)
            .setTitle("Apply Aesthetic Wallpaper")
            .setItems(choices) { _, which ->
                val flags = when (which) {
                    0 -> WallpaperManager.FLAG_SYSTEM
                    1 -> WallpaperManager.FLAG_LOCK
                    else -> WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
                }
                uiScope.launch {
                    val ok = withContext(Dispatchers.IO) {
                        WallpaperHelper.applyInbuiltWallpaper(this@WallpaperPickerActivity, wpIndex, flags)
                    }
                    SohamApp.instance.settingsRepo.updateSettings { s ->
                        s.copy(
                            activeWallpaperIndex = wpIndex,
                            iconStyle = s.iconStyle.copy(
                                wallpaperTintColor = if (autoTint) accentColor else 0,
                                wallpaperTintStrength = if (autoTint) 0.18f else 0f
                            )
                        )
                    }
                    SohamApp.instance.iconCache.clearAll()
                    Toast.makeText(
                        this@WallpaperPickerActivity,
                        if (ok) "Wallpaper applied!" else "Wallpaper updated for Soham Drawer",
                        Toast.LENGTH_SHORT
                    ).show()
                    finish()
                }
            }
            .show()
    }

    override fun onDestroy() {
        uiScope.cancel()
        super.onDestroy()
    }

    private fun dp(v: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()
}
