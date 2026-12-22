package com.sarotech.sohamlauncher.ui.dialog

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import com.sarotech.sohamlauncher.R
import com.sarotech.sohamlauncher.data.AppRepository
import com.sarotech.sohamlauncher.data.SettingsRepository
import com.sarotech.sohamlauncher.engine.IconCacheManager
import com.sarotech.sohamlauncher.model.AppInfo
import com.sarotech.sohamlauncher.model.FolderItem
import com.sarotech.sohamlauncher.model.PerAppOverride

object AppEditDialog {

    private val glowPalette = listOf(
        "Auto" to 0,
        "Gold" to 0xFFD9B67A.toInt(),
        "Indigo" to 0xFF8E9EFF.toInt(),
        "Emerald" to 0xFF69C9A5.toInt(),
        "Rose" to 0xFFE86F8E.toInt(),
        "Cyan" to 0xFF56CCF2.toInt(),
        "White" to 0xFFF2F5FA.toInt()
    )

    fun show(
        context: Context,
        app: AppInfo,
        appRepo: AppRepository,
        settingsRepo: SettingsRepository,
        iconCache: IconCacheManager,
        onChanged: () -> Unit
    ) {
        val currentOv = settingsRepo.getOverride(app.packageName) ?: PerAppOverride(app.packageName)
        var selectedGlowColor = currentOv.customGlowColor
        var selectedSwipePkg = currentOv.swipeUpPackage

        fun dp(v: Int): Int = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), context.resources.displayMetrics
        ).toInt()

        val scroll = ScrollView(context)
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(18), dp(20), dp(18))
            setBackgroundResource(R.drawable.bg_dialog_dark)
        }
        scroll.addView(root)

        root.addView(TextView(context).apply {
            text = "Edit • ${app.originalLabel}"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        })

        root.addView(TextView(context).apply {
            text = app.packageName
            setTextColor(0xFF8C92A4.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setPadding(0, dp(2), 0, dp(12))
        })

        val etName = EditText(context).apply {
            hint = "Custom App Name (blank = default)"
            setText(currentOv.customLabel)
            setTextColor(Color.WHITE)
            setHintTextColor(0xFF6C7280.toInt())
            setPadding(dp(12), dp(10), dp(12), dp(10))
            setBackgroundResource(R.drawable.bg_card_settings)
        }
        root.addView(etName)

        val tvSize = TextView(context).apply {
            text = "App Icon Size: ${(currentOv.sizeMultiplier * 100).toInt()}%"
            setTextColor(0xFFDDE1EC.toInt())
            setPadding(0, dp(14), 0, dp(4))
        }
        root.addView(tvSize)
        val sbSize = SeekBar(context).apply {
            max = 60
            progress = ((currentOv.sizeMultiplier - 0.70f) * 100f).toInt().coerceIn(0, 60)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, f: Boolean) {
                    tvSize.text = "App Icon Size: ${70 + p}%"
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        root.addView(sbSize)

        val tvOpacity = TextView(context).apply {
            text = "App Opacity: ${(currentOv.opacityMultiplier * 100).toInt()}%"
            setTextColor(0xFFDDE1EC.toInt())
            setPadding(0, dp(10), 0, dp(4))
        }
        root.addView(tvOpacity)
        val sbOpacity = SeekBar(context).apply {
            max = 75
            progress = ((currentOv.opacityMultiplier - 0.25f) * 100f).toInt().coerceIn(0, 75)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, f: Boolean) {
                    tvOpacity.text = "App Opacity: ${25 + p}%"
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        root.addView(sbOpacity)

        root.addView(TextView(context).apply {
            text = "Custom Aura Glow Color"
            setTextColor(0xFFDDE1EC.toInt())
            setPadding(0, dp(12), 0, dp(6))
        })

        val swatchRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val swatchViews = mutableListOf<Pair<Int, TextView>>()
        fun refreshSwatchBorders() {
            swatchViews.forEach { (col, tv) ->
                val bg = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(if (col == 0) 0xFF282C36.toInt() else col)
                    val strokeW = if (col == selectedGlowColor) dp(2) else dp(1)
                    val strokeC = if (col == selectedGlowColor) Color.WHITE else 0x44FFFFFF
                    setStroke(strokeW, strokeC)
                }
                tv.background = bg
            }
        }
        glowPalette.forEach { (name, col) ->
            val tv = TextView(context).apply {
                text = if (col == 0) "A" else ""
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                val sz = dp(30)
                layoutParams = LinearLayout.LayoutParams(sz, sz).apply { marginEnd = dp(8) }
                contentDescription = name
                setOnClickListener {
                    selectedGlowColor = col
                    refreshSwatchBorders()
                }
            }
            swatchViews.add(col to tv)
            swatchRow.addView(tv)
        }
        refreshSwatchBorders()
        root.addView(swatchRow)

        val cbHideLabel = CheckBox(context).apply {
            text = "Hide label for this app"
            isChecked = currentOv.hideLabel
            setTextColor(0xFFDDE1EC.toInt())
            setPadding(0, dp(10), 0, 0)
        }
        val cbFocusGate = CheckBox(context).apply {
            text = "3-sec Breath Focus Gate before opening"
            isChecked = currentOv.focusGateEnabled
            setTextColor(0xFFDDE1EC.toInt())
        }
        val cbVault = CheckBox(context).apply {
            text = "Hide inside Biometric Private Vault"
            isChecked = currentOv.hiddenInVault
            setTextColor(0xFFDDE1EC.toInt())
        }
        root.addView(cbHideLabel)
        root.addView(cbFocusGate)
        root.addView(cbVault)

        val btnSwipeApp = TextView(context).apply {
            val curTarget = appRepo.getAppByPackage(selectedSwipePkg)?.originalLabel ?: "None"
            text = "Swipe-Up Secondary App: $curTarget"
            setTextColor(0xFFD9B67A.toInt())
            setBackgroundResource(R.drawable.bg_card_settings)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
            setOnClickListener {
                val allApps = appRepo.getCachedApps()
                val names = (listOf("None") + allApps.map { it.originalLabel }).toTypedArray()
                AlertDialog.Builder(context)
                    .setTitle("Swipe-Up Action on ${app.originalLabel}")
                    .setItems(names) { _, which ->
                        selectedSwipePkg = if (which == 0) "" else allApps[which - 1].packageName
                        text = "Swipe-Up Secondary App: ${names[which]}"
                    }
                    .show()
            }
        }
        root.addView(btnSwipeApp)

        val homePinned = settingsRepo.getPinnedHomePackages().contains(app.packageName)
        val actionsRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }

        fun makeActionChip(label: String, onClick: () -> Unit): TextView = TextView(context).apply {
            text = label
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            setBackgroundResource(R.drawable.bg_chip_dark)
            setPadding(dp(10), dp(7), dp(10), dp(7))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = dp(6) }
            setOnClickListener { onClick() }
        }

        val dialog = AlertDialog.Builder(context)
            .setView(scroll)
            .setPositiveButton("Apply Everywhere") { _, _ ->
                val next = PerAppOverride(
                    packageName = app.packageName,
                    customLabel = etName.text.toString().trim(),
                    hideLabel = cbHideLabel.isChecked,
                    sizeMultiplier = (70 + sbSize.progress) / 100f,
                    opacityMultiplier = (25 + sbOpacity.progress) / 100f,
                    customGlowColor = selectedGlowColor,
                    swipeUpPackage = selectedSwipePkg,
                    hiddenInVault = cbVault.isChecked,
                    focusGateEnabled = cbFocusGate.isChecked
                )
                settingsRepo.saveOverride(next)
                iconCache.invalidatePackage(app.packageName)
                onChanged()
            }
            .setNeutralButton("Reset Default") { _, _ ->
                settingsRepo.removeOverride(app.packageName)
                iconCache.invalidatePackage(app.packageName)
                onChanged()
            }
            .setNegativeButton("Cancel", null)
            .create()

        actionsRow.addView(makeActionChip(if (homePinned) "Unpin Home" else "Pin Home") {
            val list = settingsRepo.getPinnedHomePackages().toMutableList()
            if (homePinned) list.remove(app.packageName) else list.add(app.packageName)
            settingsRepo.savePinnedHomePackages(list)
            dialog.dismiss()
            onChanged()
        })

        actionsRow.addView(makeActionChip("+ Folder") {
            val folders = settingsRepo.getFolders().toMutableList()
            val names = (folders.map { it.name } + "+ New Folder").toTypedArray()
            AlertDialog.Builder(context)
                .setTitle("Add ${app.originalLabel} to Folder")
                .setItems(names) { _, which ->
                    if (which == folders.size) {
                        val newFolder = FolderItem(
                            id = "f_${System.currentTimeMillis()}",
                            name = "Folder",
                            packages = listOf(app.packageName)
                        )
                        folders.add(newFolder)
                    } else {
                        val existing = folders[which]
                        folders[which] = existing.copy(packages = (existing.packages + app.packageName).distinct())
                    }
                    settingsRepo.saveFolders(folders)
                    dialog.dismiss()
                    onChanged()
                }
                .show()
        })

        actionsRow.addView(makeActionChip("Info") {
            dialog.dismiss()
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${app.packageName}"))
            context.startActivity(intent)
        })

        actionsRow.addView(makeActionChip("Uninstall") {
            dialog.dismiss()
            val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.packageName}"))
            context.startActivity(intent)
        })

        root.addView(actionsRow)
        dialog.show()
    }
}
