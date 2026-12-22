package com.sarotech.sohamlauncher.ui.dialog

import android.content.Context
import android.graphics.Color
import android.util.TypedValue
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.sarotech.sohamlauncher.R
import com.sarotech.sohamlauncher.data.AppRepository
import com.sarotech.sohamlauncher.data.SettingsRepository
import com.sarotech.sohamlauncher.engine.IconCacheManager
import com.sarotech.sohamlauncher.model.AppInfo
import com.sarotech.sohamlauncher.model.FolderItem
import com.sarotech.sohamlauncher.model.GridDisplayItem
import com.sarotech.sohamlauncher.ui.adapter.AppGridAdapter
import kotlinx.coroutines.CoroutineScope

object FolderDialog {

    fun show(
        context: Context,
        scope: CoroutineScope,
        folder: FolderItem,
        appRepo: AppRepository,
        settingsRepo: SettingsRepository,
        iconCache: IconCacheManager,
        isSafeMode: Boolean,
        onLaunchApp: (AppInfo) -> Unit,
        onFoldersChanged: () -> Unit
    ) {
        fun dp(v: Int): Int = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), context.resources.displayMetrics
        ).toInt()

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(16))
            setBackgroundResource(R.drawable.bg_dialog_dark)
        }

        val etTitle = EditText(context).apply {
            setText(folder.name)
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            background = null
            setPadding(dp(6), dp(4), dp(6), dp(10))
        }
        root.addView(etTitle)

        var dialogRef: AlertDialog? = null

        val rv = RecyclerView(context).apply {
            layoutManager = GridLayoutManager(context, 3)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(260)
            )
        }

        val items = folder.packages.mapNotNull { pkg ->
            appRepo.getAppByPackage(pkg)?.let { GridDisplayItem.AppEntry(it) }
        }

        val adapter = AppGridAdapter(
            scope = scope,
            appRepo = appRepo,
            settingsRepo = settingsRepo,
            iconCache = iconCache,
            onAppClick = { app ->
                dialogRef?.dismiss()
                onLaunchApp(app)
            },
            onAppLongClick = { app ->
                AlertDialog.Builder(context)
                    .setTitle(app.originalLabel)
                    .setItems(arrayOf("Remove from Folder", "Edit App Style")) { _, which ->
                        if (which == 0) {
                            val updated = settingsRepo.getFolders().mapNotNull { f ->
                                if (f.id == folder.id) {
                                    val rem = f.packages.filterNot { it == app.packageName }
                                    if (rem.isEmpty()) null else f.copy(packages = rem)
                                } else f
                            }
                            settingsRepo.saveFolders(updated)
                            dialogRef?.dismiss()
                            onFoldersChanged()
                        } else {
                            AppEditDialog.show(context, app, appRepo, settingsRepo, iconCache) {
                                dialogRef?.dismiss()
                                onFoldersChanged()
                            }
                        }
                    }
                    .show()
            },
            onAppSwipeUp = { _, targetPkg ->
                appRepo.getAppByPackage(targetPkg)?.let {
                    dialogRef?.dismiss()
                    onLaunchApp(it)
                }
            },
            onFolderClick = {},
            onFolderLongClick = {}
        )
        rv.adapter = adapter
        adapter.submitData(items, settingsRepo.getSettings(), isSafeMode)
        root.addView(rv)

        val btnDelete = TextView(context).apply {
            text = "Delete Folder"
            setTextColor(0xFFE06C75.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setPadding(dp(8), dp(10), dp(8), dp(4))
            setOnClickListener {
                settingsRepo.saveFolders(settingsRepo.getFolders().filterNot { it.id == folder.id })
                dialogRef?.dismiss()
                onFoldersChanged()
            }
        }
        root.addView(btnDelete)

        dialogRef = AlertDialog.Builder(context)
            .setView(root)
            .setOnDismissListener {
                val newName = etTitle.text.toString().trim().ifBlank { "Folder" }
                if (newName != folder.name) {
                    val updated = settingsRepo.getFolders().map { f ->
                        if (f.id == folder.id) f.copy(name = newName) else f
                    }
                    settingsRepo.saveFolders(updated)
                    onFoldersChanged()
                }
            }
            .create()
        dialogRef.show()
    }
}
