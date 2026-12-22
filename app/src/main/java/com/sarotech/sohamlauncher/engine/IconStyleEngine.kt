package com.sarotech.sohamlauncher.engine

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import com.sarotech.sohamlauncher.model.GlobalIconStyle
import com.sarotech.sohamlauncher.model.GlowMode
import com.sarotech.sohamlauncher.model.IconShape
import com.sarotech.sohamlauncher.model.PerAppOverride
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

object IconStyleEngine {

    fun renderStyledIcon(
        rawDrawable: Drawable?,
        globalStyle: GlobalIconStyle,
        override: PerAppOverride?,
        outputSizePx: Int = 192,
        ultraLight: Boolean = false
    ): Bitmap {
        val out = Bitmap.createBitmap(outputSizePx, outputSizePx, Bitmap.Config.ARGB_8888)
        if (rawDrawable == null) return out

        val canvas = Canvas(out)
        val combinedSizeScale = (globalStyle.iconSizeScale * (override?.sizeMultiplier ?: 1.0f))
            .coerceIn(0.65f, 1.25f)
        val finalOpacity = (globalStyle.iconOpacity * (override?.opacityMultiplier ?: 1.0f))
            .coerceIn(0.20f, 1.0f)

        val glowEnabled = !ultraLight && globalStyle.glowMode != GlowMode.OFF && globalStyle.glowIntensity > 0.02f
        val glowMargin = if (glowEnabled) (outputSizePx * globalStyle.glowRadiusRatio * 0.9f) else (outputSizePx * 0.08f)
        val maxBodySize = (outputSizePx - glowMargin * 2f).coerceAtLeast(outputSizePx * 0.45f)
        val bodySize = (maxBodySize * (0.72f + 0.28f * ((combinedSizeScale - 0.65f) / 0.60f)))
            .coerceIn(outputSizePx * 0.36f, outputSizePx - 8f)
        val bodyLeft = (outputSizePx - bodySize) / 2f
        val bodyTop = (outputSizePx - bodySize) / 2f
        val bodyRect = RectF(bodyLeft, bodyTop, bodyLeft + bodySize, bodyTop + bodySize)

        val rawPx = max(64, bodySize.toInt())
        val rawBmp = drawableToBitmap(rawDrawable, rawPx)

        val glowColor = when {
            override != null && override.customGlowColor != 0 -> override.customGlowColor
            globalStyle.wallpaperTintColor != 0 && globalStyle.wallpaperTintStrength > 0.25f ->
                blendColors(extractDominantAuraColor(rawBmp), globalStyle.wallpaperTintColor, globalStyle.wallpaperTintStrength)
            else -> extractDominantAuraColor(rawBmp)
        }

        val clipPath = buildShapePath(bodyRect, globalStyle.shape, globalStyle.cornerRadiusRatio)

        // 1. Soft / Glamour Aura Outer Halo
        if (glowEnabled) {
            val radius = (outputSizePx * globalStyle.glowRadiusRatio *
                if (globalStyle.glowMode == GlowMode.GLAMOUR) 1.05f else 0.70f)
                .coerceIn(4f, outputSizePx * 0.28f)
            val baseAlpha = (255f * globalStyle.glowIntensity * finalOpacity *
                if (globalStyle.glowMode == GlowMode.GLAMOUR) 0.78f else 0.45f).toInt().coerceIn(0, 230)

            val auraPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = setColorAlpha(glowColor, baseAlpha)
                maskFilter = BlurMaskFilter(radius, BlurMaskFilter.Blur.NORMAL)
            }
            if (globalStyle.shape == IconShape.ORIGINAL) {
                canvas.drawCircle(bodyRect.centerX(), bodyRect.centerY(), bodySize * 0.44f, auraPaint)
            } else {
                canvas.drawPath(clipPath, auraPaint)
            }

            if (globalStyle.glowMode == GlowMode.GLAMOUR) {
                val tightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = max(2f, outputSizePx * 0.018f)
                    color = setColorAlpha(lightenColor(glowColor, 0.35f), (baseAlpha * 0.85f).toInt().coerceIn(0, 240))
                    maskFilter = BlurMaskFilter(max(2f, radius * 0.35f), BlurMaskFilter.Blur.NORMAL)
                }
                if (globalStyle.shape != IconShape.ORIGINAL) {
                    canvas.drawPath(clipPath, tightPaint)
                }
            }
        }

        // 2. Color Filter (Saturation + Opacity)
        val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            alpha = (255 * finalOpacity).toInt().coerceIn(40, 255)
            if (globalStyle.saturation < 0.99f) {
                val cm = ColorMatrix()
                cm.setSaturation(globalStyle.saturation)
                colorFilter = ColorMatrixColorFilter(cm)
            }
        }

        // 3. Backplate + Masked Icon Body
        val saveId = canvas.save()
        if (globalStyle.shape != IconShape.ORIGINAL) {
            canvas.clipPath(clipPath)

            val needsPlate = globalStyle.adaptiveNormalizer || rawDrawable !is AdaptiveIconDrawable
            if (needsPlate && globalStyle.backplateOpacity > 0.01f) {
                val plateAlpha = (255 * globalStyle.backplateOpacity * finalOpacity).toInt().coerceIn(0, 255)
                val platePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(plateAlpha, 18, 20, 26)
                }
                canvas.drawRect(bodyRect, platePaint)
            }
        }

        val insetRatio = if (globalStyle.shape == IconShape.ORIGINAL) 1.0f else globalStyle.innerLogoScale
        val innerSize = bodySize * insetRatio
        val innerLeft = bodyRect.centerX() - innerSize / 2f
        val innerTop = bodyRect.centerY() - innerSize / 2f
        val dstRect = RectF(innerLeft, innerTop, innerLeft + innerSize, innerTop + innerSize)
        canvas.drawBitmap(rawBmp, null, dstRect, iconPaint)

        if (globalStyle.wallpaperTintColor != 0 && globalStyle.wallpaperTintStrength > 0.02f) {
            val tintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = setColorAlpha(
                    globalStyle.wallpaperTintColor,
                    (255 * globalStyle.wallpaperTintStrength * finalOpacity).toInt().coerceIn(0, 140)
                )
                xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
            }
            canvas.drawRect(bodyRect, tintPaint)
        }

        // 4. Delicate Glass Sheen
        if (!ultraLight && globalStyle.shape != IconShape.ORIGINAL && globalStyle.glowMode != GlowMode.OFF) {
            val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    bodyRect.left, bodyRect.top,
                    bodyRect.left, bodyRect.bottom,
                    intArrayOf(
                        Color.argb((42 * finalOpacity).toInt(), 255, 255, 255),
                        Color.TRANSPARENT,
                        Color.argb((26 * finalOpacity).toInt(), 0, 0, 0)
                    ),
                    floatArrayOf(0f, 0.48f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(bodyRect, sheenPaint)
        }
        canvas.restoreToCount(saveId)

        if (!ultraLight && globalStyle.shape != IconShape.ORIGINAL) {
            val rimAlpha = ((if (globalStyle.glowMode == GlowMode.GLAMOUR) 110 else 65) * finalOpacity)
                .toInt().coerceIn(0, 180)
            val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = max(1.5f, outputSizePx * 0.011f)
                color = setColorAlpha(lightenColor(glowColor, 0.55f), rimAlpha)
            }
            canvas.drawPath(clipPath, rimPaint)
        }

        rawBmp.recycle()
        return out
    }

    fun renderFolderIcon(
        childBitmaps: List<Bitmap>,
        globalStyle: GlobalIconStyle,
        outputSizePx: Int = 192,
        ultraLight: Boolean = false
    ): Bitmap {
        val out = Bitmap.createBitmap(outputSizePx, outputSizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val glowEnabled = !ultraLight && globalStyle.glowMode != GlowMode.OFF && globalStyle.glowIntensity > 0.02f
        val margin = if (glowEnabled) outputSizePx * globalStyle.glowRadiusRatio * 0.85f else outputSizePx * 0.10f
        val bodySize = (outputSizePx - margin * 2f).coerceAtLeast(outputSizePx * 0.55f)
        val left = (outputSizePx - bodySize) / 2f
        val top = (outputSizePx - bodySize) / 2f
        val rect = RectF(left, top, left + bodySize, top + bodySize)
        val shape = if (globalStyle.shape == IconShape.ORIGINAL) IconShape.CIRCLE else globalStyle.shape
        val path = buildShapePath(rect, shape, globalStyle.cornerRadiusRatio)

        val folderAccent = if (globalStyle.wallpaperTintColor != 0) globalStyle.wallpaperTintColor else 0xFFD9B67A.toInt()
        val opacity = globalStyle.iconOpacity.coerceIn(0.25f, 1.0f)

        if (glowEnabled) {
            val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = setColorAlpha(folderAccent, (140 * globalStyle.glowIntensity * opacity).toInt().coerceIn(0, 180))
                maskFilter = BlurMaskFilter(max(4f, outputSizePx * 0.14f), BlurMaskFilter.Blur.NORMAL)
            }
            canvas.drawPath(path, glowPaint)
        }

        val saveId = canvas.save()
        canvas.clipPath(path)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((215 * globalStyle.backplateOpacity * opacity).toInt().coerceIn(30, 230), 22, 24, 32)
        }
        canvas.drawRect(rect, bgPaint)

        val cellPad = bodySize * 0.14f
        val cellGap = bodySize * 0.06f
        val cellSize = (bodySize - cellPad * 2f - cellGap) / 2f
        val miniPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            alpha = (255 * opacity).toInt().coerceIn(40, 255)
        }
        for (i in 0 until min(4, childBitmaps.size)) {
            val col = i % 2
            val row = i / 2
            val cx = rect.left + cellPad + col * (cellSize + cellGap)
            val cy = rect.top + cellPad + row * (cellSize + cellGap)
            canvas.drawBitmap(childBitmaps[i], null, RectF(cx, cy, cx + cellSize, cy + cellSize), miniPaint)
        }
        canvas.restoreToCount(saveId)

        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(1.5f, outputSizePx * 0.012f)
            color = Color.argb((95 * opacity).toInt().coerceIn(0, 160), 255, 255, 255)
        }
        canvas.drawPath(path, rimPaint)
        return out
    }

    private fun drawableToBitmap(drawable: Drawable, sizePx: Int): Bitmap {
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val oldBounds = Rect(drawable.bounds)
        drawable.setBounds(0, 0, sizePx, sizePx)
        drawable.draw(c)
        drawable.bounds = oldBounds
        return bmp
    }

    fun extractDominantAuraColor(bmp: Bitmap): Int {
        val small = Bitmap.createScaledBitmap(bmp, 16, 16, true)
        var bestColor = 0xFFD9B67A.toInt()
        var bestScore = -1f
        val hsv = FloatArray(3)
        var rSum = 0L
        var gSum = 0L
        var bSum = 0L
        var count = 0L

        for (y in 2 until 14) {
            for (x in 2 until 14) {
                val px = small.getPixel(x, y)
                val a = Color.alpha(px)
                if (a < 140) continue
                rSum += Color.red(px)
                gSum += Color.green(px)
                bSum += Color.blue(px)
                count++

                Color.colorToHSV(px, hsv)
                val sat = hsv[1]
                val value = hsv[2]
                val score = sat * 1.4f + (if (value in 0.25f..0.95f) value * 0.8f else 0.1f)
                if (score > bestScore && sat > 0.22f && value > 0.20f) {
                    bestScore = score
                    bestColor = Color.rgb(Color.red(px), Color.green(px), Color.blue(px))
                }
            }
        }
        small.recycle()

        if (bestScore < 0f && count > 0L) {
            val r = (rSum / count).toInt().coerceIn(120, 245)
            val g = (gSum / count).toInt().coerceIn(120, 245)
            val b = (bSum / count).toInt().coerceIn(120, 245)
            return Color.rgb(r, g, b)
        }
        return bestColor
    }

    fun buildShapePath(rect: RectF, shape: IconShape, cornerRatio: Float): Path {
        val p = Path()
        val cx = rect.centerX()
        val cy = rect.centerY()
        val r = min(rect.width(), rect.height()) / 2f

        when (shape) {
            IconShape.CIRCLE, IconShape.ORIGINAL -> {
                p.addCircle(cx, cy, r, Path.Direction.CW)
            }
            IconShape.ROUNDED_SQUARE -> {
                val cr = rect.width() * cornerRatio.coerceIn(0.10f, 0.45f)
                p.addRoundRect(rect, cr, cr, Path.Direction.CW)
            }
            IconShape.SQUIRCLE -> {
                val k = r * 0.14f
                p.moveTo(cx, rect.top)
                p.cubicTo(rect.right - k, rect.top, rect.right, rect.top + k, rect.right, cy)
                p.cubicTo(rect.right, rect.bottom - k, rect.right - k, rect.bottom, cx, rect.bottom)
                p.cubicTo(rect.left + k, rect.bottom, rect.left, rect.bottom - k, rect.left, cy)
                p.cubicTo(rect.left, rect.top + k, rect.left + k, rect.top, cx, rect.top)
                p.close()
            }
            IconShape.TEARDROP -> {
                val cr = r
                val sharp = r * 0.24f
                p.addRoundRect(
                    rect,
                    floatArrayOf(cr, cr, cr, cr, sharp, sharp, cr, cr),
                    Path.Direction.CW
                )
            }
            IconShape.PEBBLE -> {
                val big = r * 0.92f
                val med = r * 0.52f
                p.addRoundRect(
                    rect,
                    floatArrayOf(big, big, med, med, big, big, med, med),
                    Path.Direction.CW
                )
            }
            IconShape.HEXAGON -> {
                for (i in 0 until 6) {
                    val angle = (PI / 3.0) * i - (PI / 2.0)
                    val px = cx + (r * cos(angle)).toFloat()
                    val py = cy + (r * sin(angle)).toFloat()
                    if (i == 0) p.moveTo(px, py) else p.lineTo(px, py)
                }
                p.close()
            }
        }
        return p
    }

    private fun setColorAlpha(color: Int, alpha: Int): Int {
        return Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))
    }

    private fun lightenColor(color: Int, factor: Float): Int {
        val r = (Color.red(color) + (255 - Color.red(color)) * factor).toInt().coerceIn(0, 255)
        val g = (Color.green(color) + (255 - Color.green(color)) * factor).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) + (255 - Color.blue(color)) * factor).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }

    private fun blendColors(c1: Int, c2: Int, ratio: Float): Int {
        val inv = 1f - ratio
        val r = (Color.red(c1) * inv + Color.red(c2) * ratio).toInt().coerceIn(0, 255)
        val g = (Color.green(c1) * inv + Color.green(c2) * ratio).toInt().coerceIn(0, 255)
        val b = (Color.blue(c1) * inv + Color.blue(c2) * ratio).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }
}
