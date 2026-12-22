package com.sarotech.sohamlauncher.ui

import android.graphics.Color
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.core.view.WindowCompat
import com.sarotech.sohamlauncher.R
import com.sarotech.sohamlauncher.SohamApp
import com.sarotech.sohamlauncher.model.WidgetConfig
import com.sarotech.sohamlauncher.model.WidgetType
import com.sarotech.sohamlauncher.ui.view.SohamWidgetCardView

class WidgetStudioActivity : AppCompatActivity() {

    private var activeSlot: Int = 0
    private var editingConfig: WidgetConfig = WidgetConfig()

    private lateinit var previewHost: FrameLayout
    private lateinit var controlsContainer: LinearLayout
    private lateinit var previewCard: SohamWidgetCardView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, true)
        setContentView(R.layout.activity_widget_studio)

        activeSlot = intent.getIntExtra(EXTRA_SLOT, 0).coerceIn(0, 1)
        previewHost = findViewById(R.id.widgetPreviewHost)
        controlsContainer = findViewById(R.id.widgetControlsContainer)

        previewCard = SohamWidgetCardView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER
            )
        }
        previewHost.addView(previewCard)

        findViewById<TextView>(R.id.btnWidgetBack).setOnClickListener { finish() }
        findViewById<TextView>(R.id.btnSaveWidget).setOnClickListener {
            SohamApp.instance.settingsRepo.updateSettings { s ->
                if (activeSlot == 0) s.copy(primaryWidget = editingConfig)
                else s.copy(secondaryWidget = editingConfig)
            }
            Toast.makeText(this, "Personal widget saved!", Toast.LENGTH_SHORT).show()
            finish()
        }

        loadSlotConfig()
        buildControls()
    }

    private fun loadSlotConfig() {
        val s = SohamApp.instance.settingsRepo.getSettings()
        editingConfig = if (activeSlot == 0) s.primaryWidget else s.secondaryWidget
        previewCard.bind(editingConfig)
    }

    private fun buildControls() {
        controlsContainer.removeAllViews()

        addChipRow(
            "Widget Slot",
            listOf("Left / Primary", "Right / Secondary"),
            if (activeSlot == 0) "Left / Primary" else "Right / Secondary"
        ) { chosen ->
            activeSlot = if (chosen == "Left / Primary") 0 else 1
            loadSlotConfig()
            buildControls()
        }

        addSwitch("Show this widget on Home Screen", editingConfig.enabled) { on ->
            editingConfig = editingConfig.copy(enabled = on)
            previewCard.bind(editingConfig)
        }

        addChipRow("Widget Type", WidgetType.values().map { it.label }, editingConfig.type.label) { chosen ->
            val wt = WidgetType.values().first { it.label == chosen }
            editingConfig = editingConfig.copy(type = wt)
            previewCard.bind(editingConfig)
            buildControls()
        }

        if (editingConfig.type == WidgetType.SANKALPA) {
            val et = EditText(this).apply {
                setText(editingConfig.sankalpaText)
                hint = "Write your daily Sankalpa / study focus…"
                setTextColor(Color.WHITE)
                setHintTextColor(0xFF6C7280.toInt())
                setBackgroundResource(R.drawable.bg_card_settings)
                setPadding(dp(14), dp(12), dp(14), dp(12))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(10) }
                addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
                    override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {
                        editingConfig = editingConfig.copy(sankalpaText = s?.toString().orEmpty())
                        previewCard.bind(editingConfig)
                    }
                    override fun afterTextChanged(s: Editable?) {}
                })
            }
            controlsContainer.addView(et)
        }

        addSlider("Corner Radius", editingConfig.cornerRadiusDp.toInt(), 6, 34, "dp") { v ->
            editingConfig = editingConfig.copy(cornerRadiusDp = v.toFloat())
            previewCard.bind(editingConfig)
        }
        addSlider("Background Opacity", (editingConfig.bgOpacity * 100).toInt(), 10, 100, "%") { v ->
            editingConfig = editingConfig.copy(bgOpacity = v / 100f)
            previewCard.bind(editingConfig)
        }
        addSwitch("Soft Aura Border Glow", editingConfig.auraBorderEnabled) { on ->
            editingConfig = editingConfig.copy(auraBorderEnabled = on)
            previewCard.bind(editingConfig)
        }
        addChipRow(
            "Aura Border Color",
            listOf("Gold", "Indigo", "Emerald", "Silver"),
            when (editingConfig.auraBorderColor) {
                0x558E9EFF -> "Indigo"
                0x5569C9A5 -> "Emerald"
                0x44FFFFFF -> "Silver"
                else -> "Gold"
            }
        ) { chosen ->
            val col = when (chosen) {
                "Indigo" -> 0x558E9EFF
                "Emerald" -> 0x5569C9A5
                "Silver" -> 0x44FFFFFF
                else -> 0x55D9B67A
            }
            editingConfig = editingConfig.copy(auraBorderColor = col)
            previewCard.bind(editingConfig)
            buildControls()
        }
    }

    private fun addSwitch(title: String, checked: Boolean, onToggle: (Boolean) -> Unit) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundResource(R.drawable.bg_card_settings)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
        }
        row.addView(TextView(this).apply {
            text = title
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        val sw = SwitchCompat(this).apply {
            isChecked = checked
            setOnCheckedChangeListener { _, isChecked -> onToggle(isChecked) }
        }
        row.addView(sw)
        row.setOnClickListener { sw.toggle() }
        controlsContainer.addView(row)
    }

    private fun addSlider(title: String, initial: Int, min: Int, max: Int, unit: String, onChanged: (Int) -> Unit) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_card_settings)
            setPadding(dp(14), dp(10), dp(14), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
        }
        val tv = TextView(this).apply {
            text = "$title: $initial$unit"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
        }
        val sb = SeekBar(this).apply {
            this.max = max - min
            progress = (initial - min).coerceIn(0, max - min)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                    val value = min + p
                    tv.text = "$title: $value$unit"
                    if (fromUser) onChanged(value)
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        box.addView(tv)
        box.addView(sb)
        controlsContainer.addView(box)
    }

    private fun addChipRow(title: String, options: List<String>, selected: String, onSelect: (String) -> Unit) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_card_settings)
            setPadding(dp(14), dp(10), dp(14), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
        }
        box.addView(TextView(this).apply {
            text = title
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            setPadding(0, 0, 0, dp(8))
        })
        options.chunked(2).forEach { chunk ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(6) }
            }
            chunk.forEach { opt ->
                val active = opt == selected
                row.addView(TextView(this).apply {
                    text = opt
                    gravity = Gravity.CENTER
                    setTextColor(if (active) Color.WHITE else 0xFFB0B6C4.toInt())
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                    setBackgroundResource(if (active) R.drawable.bg_chip_active else R.drawable.bg_chip_dark)
                    setPadding(dp(8), dp(8), dp(8), dp(8))
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginEnd = dp(6)
                    }
                    setOnClickListener { onSelect(opt) }
                })
            }
            box.addView(row)
        }
        controlsContainer.addView(box)
    }

    private fun dp(v: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()

    companion object {
        const val EXTRA_SLOT = "widget_slot"
    }
}
