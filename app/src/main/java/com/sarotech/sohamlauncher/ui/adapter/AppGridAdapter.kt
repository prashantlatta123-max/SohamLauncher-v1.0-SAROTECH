package com.sarotech.sohamlauncher.ui.adapter

import android.annotation.SuppressLint
import android.util.TypedValue
import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.sarotech.sohamlauncher.R
import com.sarotech.sohamlauncher.data.AppRepository
import com.sarotech.sohamlauncher.data.SettingsRepository
import com.sarotech.sohamlauncher.engine.IconCacheManager
import com.sarotech.sohamlauncher.engine.IconStyleEngine
import com.sarotech.sohamlauncher.model.AppInfo
import com.sarotech.sohamlauncher.model.FolderItem
import com.sarotech.sohamlauncher.model.GridDisplayItem
import com.sarotech.sohamlauncher.model.LabelCase
import com.sarotech.sohamlauncher.model.LauncherSettings
import com.sarotech.sohamlauncher.service.SohamNotificationService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AppGridAdapter(
    private val scope: CoroutineScope,
    private val appRepo: AppRepository,
    private val settingsRepo: SettingsRepository,
    private val iconCache: IconCacheManager,
    private val onAppClick: (AppInfo) -> Unit,
    private val onAppLongClick: (AppInfo) -> Unit,
    private val onAppSwipeUp: (AppInfo, String) -> Unit,
    private val onFolderClick: (FolderItem) -> Unit,
    private val onFolderLongClick: (FolderItem) -> Unit
) : RecyclerView.Adapter<AppGridAdapter.CellViewHolder>() {

    private var items: List<GridDisplayItem> = emptyList()
    private var settings: LauncherSettings = settingsRepo.getSettings()
    private var safeMode: Boolean = false

    fun submitData(newItems: List<GridDisplayItem>, newSettings: LauncherSettings, isSafeMode: Boolean) {
        items = newItems
        settings = newSettings
        safeMode = isSafeMode
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CellViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_app_icon, parent, false)
        return CellViewHolder(view)
    }

    override fun getItemCount(): Int = items.size

    @SuppressLint("ClickableViewAccessibility")
    override fun onBindViewHolder(holder: CellViewHolder, position: Int) {
        val item = items[position]
        holder.loadJob?.cancel()

        val style = settings.iconStyle
        val ultraLight = settings.ultraLightMode || safeMode

        val baseDp = (64f * style.iconSizeScale.coerceIn(0.80f, 1.20f))
        val px = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, baseDp, holder.itemView.resources.displayMetrics).toInt()
        val lp = holder.iconFrame.layoutParams
        if (lp.width != px || lp.height != px) {
            lp.width = px
            lp.height = px
            holder.iconFrame.layoutParams = lp
        }

        when (item) {
            is GridDisplayItem.AppEntry -> bindApp(holder, item.app, ultraLight)
            is GridDisplayItem.FolderEntry -> bindFolder(holder, item.folder, ultraLight)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun bindApp(holder: CellViewHolder, app: AppInfo, ultraLight: Boolean) {
        val style = settings.iconStyle
        val ov = settingsRepo.getOverride(app.packageName)

        val rawLabel = if (!ov?.customLabel.isNullOrBlank()) ov!!.customLabel else app.originalLabel
        val formattedLabel = when (style.labelCase) {
            LabelCase.NORMAL -> rawLabel
            LabelCase.LOWERCASE -> rawLabel.lowercase()
            LabelCase.UPPERCASE -> rawLabel.uppercase()
        }
        val showLabel = style.showLabels && (ov?.hideLabel != true)
        holder.tvLabel.visibility = if (showLabel) View.VISIBLE else View.GONE
        holder.tvLabel.text = formattedLabel
        holder.tvLabel.maxLines = if (style.autoFitTwoLines) 2 else 1
        holder.tvLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, style.labelSizeSp)
        holder.tvLabel.alpha = style.labelOpacity

        val hasNotif = settings.auraPulseBadges && SohamNotificationService.hasActiveNotification(app.packageName)
        holder.pulseDot.visibility = if (hasNotif) View.VISIBLE else View.GONE

        holder.ivIcon.tag = app.packageName
        val cached = iconCache.getCachedImmediate(app.packageName, style, ov, ultraLight)
        if (cached != null) {
            holder.ivIcon.setImageBitmap(cached)
        } else {
            holder.ivIcon.setImageDrawable(null)
            holder.loadJob = scope.launch {
                val bmp = iconCache.getOrRenderIcon(app, appRepo, style, ov, ultraLight)
                withContext(Dispatchers.Main) {
                    if (holder.ivIcon.tag == app.packageName) {
                        holder.ivIcon.setImageBitmap(bmp)
                    }
                }
            }
        }

        var downY = 0f
        var swipedUp = false
        holder.itemView.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downY = event.rawY
                    swipedUp = false
                    if (!ultraLight) {
                        v.animate().scaleX(0.92f).scaleY(0.92f).setDuration(90L).start()
                    }
                }
                MotionEvent.ACTION_MOVE -> {
                    val targetPkg = ov?.swipeUpPackage.orEmpty()
                    if (targetPkg.isNotBlank() && !swipedUp && (downY - event.rawY) > 65f) {
                        swipedUp = true
                        v.animate().scaleX(1f).scaleY(1f).setDuration(110L).start()
                        if (settings.hapticFeedback) {
                            v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        }
                        onAppSwipeUp(app, targetPkg)
                        return@setOnTouchListener true
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (!ultraLight) {
                        v.animate().scaleX(1f).scaleY(1f).setDuration(130L).start()
                    }
                }
            }
            false
        }

        holder.itemView.setOnClickListener { v ->
            if (!swipedUp) {
                if (settings.hapticFeedback) {
                    v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                }
                onAppClick(app)
            }
        }
        holder.itemView.setOnLongClickListener { v ->
            if (settings.hapticFeedback) {
                v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            }
            onAppLongClick(app)
            true
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun bindFolder(holder: CellViewHolder, folder: FolderItem, ultraLight: Boolean) {
        val style = settings.iconStyle
        holder.pulseDot.visibility = View.GONE
        holder.tvLabel.visibility = if (style.showLabels) View.VISIBLE else View.GONE
        holder.tvLabel.text = when (style.labelCase) {
            LabelCase.NORMAL -> folder.name
            LabelCase.LOWERCASE -> folder.name.lowercase()
            LabelCase.UPPERCASE -> folder.name.uppercase()
        }
        holder.tvLabel.maxLines = if (style.autoFitTwoLines) 2 else 1
        holder.tvLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, style.labelSizeSp)
        holder.tvLabel.alpha = style.labelOpacity

        val folderTag = "folder_${folder.id}"
        holder.ivIcon.tag = folderTag
        holder.ivIcon.setImageDrawable(null)
        holder.loadJob = scope.launch(Dispatchers.Default) {
            val childBmps = folder.packages.take(4).mapNotNull { pkg ->
                val app = appRepo.getAppByPackage(pkg) ?: return@mapNotNull null
                iconCache.getOrRenderIcon(app, appRepo, style, settingsRepo.getOverride(pkg), ultraLight)
            }
            val folderBmp = IconStyleEngine.renderFolderIcon(childBmps, style, 192, ultraLight)
            withContext(Dispatchers.Main) {
                if (holder.ivIcon.tag == folderTag) {
                    holder.ivIcon.setImageBitmap(folderBmp)
                }
            }
        }

        holder.itemView.setOnTouchListener(null)
        holder.itemView.setOnClickListener { v ->
            if (settings.hapticFeedback) v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            onFolderClick(folder)
        }
        holder.itemView.setOnLongClickListener { v ->
            if (settings.hapticFeedback) v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            onFolderLongClick(folder)
            true
        }
    }

    class CellViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val iconFrame: View = view.findViewById(R.id.iconFrame)
        val ivIcon: ImageView = view.findViewById(R.id.ivAppIcon)
        val tvLabel: TextView = view.findViewById(R.id.tvAppLabel)
        val pulseDot: View = view.findViewById(R.id.viewAuraPulseDot)
        var loadJob: Job? = null
    }
}
