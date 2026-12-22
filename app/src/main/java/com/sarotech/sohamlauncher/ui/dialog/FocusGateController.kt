package com.sarotech.sohamlauncher.ui.dialog

import android.os.CountDownTimer
import android.view.View
import android.widget.TextView
import com.sarotech.sohamlauncher.R
import com.sarotech.sohamlauncher.model.AppInfo

class FocusGateController(private val overlayView: View) {

    private val tvPrompt: TextView = overlayView.findViewById(R.id.tvFocusPrompt)
    private val tvCountdown: TextView = overlayView.findViewById(R.id.tvFocusCountdown)
    private val btnCancel: TextView = overlayView.findViewById(R.id.btnFocusCancel)
    private val btnProceed: TextView = overlayView.findViewById(R.id.btnFocusProceed)

    private var timer: CountDownTimer? = null

    fun show(app: AppInfo, onProceed: () -> Unit) {
        timer?.cancel()
        tvPrompt.text = "एक गहरी श्वास लें — क्या '${app.originalLabel}' अभी ज़रूरी है?"
        btnProceed.isEnabled = false
        btnProceed.alpha = 0.35f
        tvCountdown.text = "3"

        overlayView.visibility = View.VISIBLE
        overlayView.alpha = 0f
        overlayView.animate().alpha(1f).setDuration(220L).start()

        btnCancel.setOnClickListener { dismiss() }
        btnProceed.setOnClickListener {
            dismiss()
            onProceed()
        }

        timer = object : CountDownTimer(3000L, 1000L) {
            override fun onTick(millisUntilFinished: Long) {
                val sec = ((millisUntilFinished + 900L) / 1000L).coerceAtLeast(1L)
                tvCountdown.text = sec.toString()
            }

            override fun onFinish() {
                tvCountdown.text = "✓"
                btnProceed.isEnabled = true
                btnProceed.alpha = 1f
            }
        }.start()
    }

    fun dismiss() {
        timer?.cancel()
        timer = null
        overlayView.visibility = View.GONE
    }

    fun isShowing(): Boolean = overlayView.visibility == View.VISIBLE
}
