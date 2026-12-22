package com.sarotech.sohamlauncher.ui.view

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.BatteryManager
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.sarotech.sohamlauncher.R
import com.sarotech.sohamlauncher.engine.ScreenTimeHelper
import com.sarotech.sohamlauncher.model.WidgetConfig
import com.sarotech.sohamlauncher.model.WidgetType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class SohamWidgetCardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {

    private val titleView: TextView
    private val valueView: TextView
    private val subView: TextView
    private val refreshBtn: ImageView

    private var config: WidgetConfig = WidgetConfig()

    var onWidgetClicked: ((WidgetConfig) -> Unit)? = null
    var onWidgetLongClicked: ((WidgetConfig) -> Unit)? = null

    init {
        orientation = VERTICAL
        val padH = dp(14)
        val padV = dp(12)
        setPadding(padH, padV, padH, padV)

        val topRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        titleView = TextView(context).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setTextColor(0xFFB4B9C7.toInt())
            layoutParams = LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f)
        }

        refreshBtn = ImageView(context).apply {
            setImageResource(R.drawable.ic_refresh)
            val s = dp(16)
            layoutParams = LayoutParams(s, s)
            alpha = 0.72f
        }

        topRow.addView(titleView)
        topRow.addView(refreshBtn)
        addView(topRow)

        valueView = TextView(context).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setTextColor(Color.WHITE)
            setPadding(0, dp(6), 0, 0)
            maxLines = 2
        }
        addView(valueView)

        subView = TextView(context).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setTextColor(0xFF9AA0B0.toInt())
            setPadding(0, dp(3), 0, 0)
            maxLines = 2
            visibility = GONE
        }
        addView(subView)

        setOnClickListener {
            refreshData()
            onWidgetClicked?.invoke(config)
        }
        setOnLongClickListener {
            onWidgetLongClicked?.invoke(config)
            true
        }
    }

    fun bind(widgetConfig: WidgetConfig) {
        config = widgetConfig
        applyCardStyle()
        refreshData()
    }

    fun refreshData() {
        valueView.setTextColor(config.textColor)
        when (config.type) {
            WidgetType.SCREEN_TIME -> {
                titleView.text = "Screen"
                refreshBtn.visibility = VISIBLE
                valueView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 23f)
                valueView.text = ScreenTimeHelper.getTodayScreenTimeFormatted(context)
                subView.visibility = GONE
            }
            WidgetType.SANKALPA -> {
                titleView.text = "संकल्प"
                refreshBtn.visibility = GONE
                valueView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                valueView.text = config.sankalpaText
                subView.visibility = VISIBLE
                subView.text = "Long press to edit"
            }
            WidgetType.MINIMAL_CLOCK -> {
                titleView.text = SimpleDateFormat("EEE, dd MMM", Locale.getDefault()).format(Date())
                refreshBtn.visibility = GONE
                valueView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
                valueView.text = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
                subView.visibility = GONE
            }
            WidgetType.BATTERY_PULSE -> {
                titleView.text = "Battery"
                refreshBtn.visibility = VISIBLE
                val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
                val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
                val pct = if (level >= 0 && scale > 0) (level * 100 / scale) else 0
                val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
                val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
                valueView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 23f)
                valueView.text = "$pct%"
                subView.visibility = VISIBLE
                subView.text = if (charging) "Charging • Calm mode" else "Running light"
            }
        }
    }

    private fun applyCardStyle() {
        val alphaInt = (255 * config.bgOpacity).toInt().coerceIn(20, 245)
        val bg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dpFloat(config.cornerRadiusDp)
            setColor(Color.argb(alphaInt, 16, 18, 24))
            if (config.auraBorderEnabled) {
                setStroke(dp(1), config.auraBorderColor)
            }
        }
        background = bg
    }

    private fun dp(v: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()

    private fun dpFloat(v: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics)
}
