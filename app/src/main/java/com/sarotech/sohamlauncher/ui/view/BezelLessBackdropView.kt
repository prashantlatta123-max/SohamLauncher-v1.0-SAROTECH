package com.sarotech.sohamlauncher.ui.view

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import com.sarotech.sohamlauncher.model.EdgeImmersion
import kotlin.math.min

class BezelLessBackdropView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var glowBitmap: Bitmap? = null
    private var immersion: EdgeImmersion = EdgeImmersion.PURE_BEZELLESS
    private var centerGlowStrength: Float = 0.55f
    private var accentColor: Int = 0xFFD9B67A.toInt()
    private var ultraLight: Boolean = false

    private val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val vignettePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val accentOrbPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val dstRect = RectF()

    fun configure(
        bitmap: Bitmap?,
        immersionMode: EdgeImmersion,
        glowStrength: Float,
        accent: Int,
        isUltraLight: Boolean
    ) {
        glowBitmap = bitmap
        immersion = immersionMode
        centerGlowStrength = glowStrength.coerceIn(0f, 1f)
        accentColor = accent
        ultraLight = isUltraLight
        rebuildShaders(width, height)
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        dstRect.set(0f, 0f, w.toFloat(), h.toFloat())
        rebuildShaders(w, h)
    }

    private fun rebuildShaders(w: Int, h: Int) {
        if (w <= 0 || h <= 0) return
        val cx = w * 0.5f
        val cy = h * 0.50f
        val minDim = min(w, h).toFloat()

        val orbRadius = minDim * 0.62f
        val orbAlpha = (92 * centerGlowStrength).toInt().coerceIn(0, 110)
        accentOrbPaint.shader = RadialGradient(
            cx, cy, orbRadius,
            intArrayOf(
                Color.argb(orbAlpha, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)),
                Color.argb(orbAlpha / 3, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP
        )

        val vignetteRadius = when (immersion) {
            EdgeImmersion.PURE_BEZELLESS -> minDim * 0.54f
            EdgeImmersion.SOFT_VIGNETTE -> minDim * 0.78f
            EdgeImmersion.OFF -> minDim * 1.15f
        }
        val centerDimAlpha = when (immersion) {
            EdgeImmersion.PURE_BEZELLESS -> (110 * (1f - centerGlowStrength * 0.6f)).toInt().coerceIn(20, 150)
            EdgeImmersion.SOFT_VIGNETTE -> 115
            EdgeImmersion.OFF -> 165
        }
        vignettePaint.shader = RadialGradient(
            cx, cy, vignetteRadius,
            intArrayOf(
                Color.argb(centerDimAlpha, 0, 0, 0),
                Color.argb(215, 0, 0, 0),
                Color.BLACK
            ),
            floatArrayOf(0f, 0.64f, 1f),
            Shader.TileMode.CLAMP
        )
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(Color.BLACK)
        if (width <= 0 || height <= 0) return

        if (ultraLight) {
            if (centerGlowStrength > 0.05f) {
                canvas.drawRect(dstRect, accentOrbPaint)
            }
            return
        }

        val bmp = glowBitmap
        if (bmp != null && !bmp.isRecycled && centerGlowStrength > 0.02f) {
            bmpPaint.alpha = (255 * centerGlowStrength).toInt().coerceIn(0, 235)
            canvas.drawBitmap(bmp, null, dstRect, bmpPaint)
        } else if (centerGlowStrength > 0.02f) {
            canvas.drawRect(dstRect, accentOrbPaint)
        }

        canvas.drawRect(dstRect, vignettePaint)
    }
}
