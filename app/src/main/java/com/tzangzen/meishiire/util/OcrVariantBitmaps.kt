package com.tzangzen.meishiire.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import kotlin.math.pow
import kotlin.math.roundToInt

object OcrVariantBitmaps {

    data class Prepared(
        val bitmap: Bitmap,
        val scale: Double,
        val padX: Int = 0,
        val padY: Int = 0
    )

    fun prepare(src: Bitmap, variant: String): Prepared? {
        val w = src.width
        val h = src.height
        val longSide = maxOf(w, h)
        if (longSide <= 0) return null

        return when (variant) {
            "up" -> prepareUpscale(src, longSide, 2.0, contrast = false)
            "up12" -> prepareUpscale(src, longSide, 1.5, contrast = false)
            "up24" -> prepareUpscale(src, longSide, 3.0, contrast = false)
            "upcontrast" -> prepareUpscale(src, longSide, 2.0, contrast = true)
            "pad", "crop", "gamma07", "sharpen" -> prepareOnBoundedBase(src, longSide, variant)
            else -> throw IllegalArgumentException("Unknown variant: $variant")
        }
    }

    private fun prepareUpscale(
        src: Bitmap,
        longSide: Int,
        factor: Double,
        contrast: Boolean
    ): Prepared? {
        val targetLongSide = (longSide * factor).roundToInt().coerceAtMost(2400)
        if (targetLongSide <= longSide) return null
        val scale = targetLongSide.toDouble() / longSide
        val up = scaleToLongSide(src, targetLongSide)
        if (!contrast) {
            return Prepared(up, scale, 0, 0)
        }
        val out = stretchContrastGray(up)
        if (up !== src) {
            up.recycle()
        }
        return Prepared(out, scale, 0, 0)
    }

    private fun prepareOnBoundedBase(src: Bitmap, longSide: Int, variant: String): Prepared {
        val baseScale: Double
        val work: Bitmap
        if (longSide > 2000) {
            baseScale = 2000.0 / longSide
            work = scaleToLongSide(src, 2000)
        } else {
            baseScale = 1.0
            work = src
        }

        val ww = work.width
        val wh = work.height
        val result = when (variant) {
            "pad" -> {
                val padX = (ww * 0.08).roundToInt()
                val padY = (wh * 0.08).roundToInt()
                val out = Bitmap.createBitmap(ww + padX * 2, wh + padY * 2, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(out)
                canvas.drawColor(Color.WHITE)
                canvas.drawBitmap(work, padX.toFloat(), padY.toFloat(), null)
                Prepared(out, baseScale, padX = padX, padY = padY)
            }
            "crop" -> {
                val cropX = (ww * 0.03).roundToInt().let { if (ww - it * 2 >= 1) it else 0 }
                val cropY = (wh * 0.03).roundToInt().let { if (wh - it * 2 >= 1) it else 0 }
                val out = Bitmap.createBitmap(work, cropX, cropY, ww - cropX * 2, wh - cropY * 2)
                Prepared(out, baseScale, padX = -cropX, padY = -cropY)
            }
            "gamma07" -> Prepared(applyGamma(work, 0.7), baseScale, 0, 0)
            "sharpen" -> Prepared(sharpen3x3(work), baseScale, 0, 0)
            else -> throw IllegalArgumentException("Unknown variant: $variant")
        }

        if (work !== src && result.bitmap !== work) {
            work.recycle()
        }
        return result
    }

    private fun scaleToLongSide(src: Bitmap, targetLongSide: Int): Bitmap {
        val w = src.width
        val h = src.height
        val longSide = maxOf(w, h)
        val scale = targetLongSide.toDouble() / longSide
        val nw = (w * scale).roundToInt().coerceAtLeast(1)
        val nh = (h * scale).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, nw, nh, true)
    }

    private fun stretchContrastGray(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        val total = w * h
        val pixels = IntArray(total)
        src.getPixels(pixels, 0, w, 0, 0, w, h)

        val gray = IntArray(total)
        val hist = IntArray(256)
        for (i in 0 until total) {
            val p = pixels[i]
            val r = (p ushr 16) and 0xFF
            val g = (p ushr 8) and 0xFF
            val b = p and 0xFF
            val luma = ((299 * r + 587 * g + 114 * b + 500) / 1000).coerceIn(0, 255)
            gray[i] = luma
            hist[luma]++
        }

        val lowThreshold = (total * 0.01).toInt()
        val highThreshold = (total * 0.99).toInt()
        var cum = 0
        var low = 0
        var lowFound = false
        var high = 255
        for (v in 0..255) {
            cum += hist[v]
            if (!lowFound && cum > lowThreshold) {
                low = v
                lowFound = true
            }
            if (cum >= highThreshold) {
                high = v
                break
            }
        }

        val lut = IntArray(256)
        if (high > low) {
            val span = (high - low).toDouble()
            for (v in 0..255) {
                lut[v] = (((v - low) * 255.0) / span).roundToInt().coerceIn(0, 255)
            }
        } else {
            for (v in 0..255) lut[v] = v
        }

        for (i in 0 until total) {
            val v = lut[gray[i]]
            val alpha = pixels[i] and 0xFF000000.toInt()
            pixels[i] = alpha or (v shl 16) or (v shl 8) or v
        }

        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, w, 0, 0, w, h)
        }
    }

    private fun sharpen3x3(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        val total = w * h
        val pixels = IntArray(total)
        src.getPixels(pixels, 0, w, 0, 0, w, h)
        val out = pixels.copyOf()

        for (y in 1 until h - 1) {
            val row = y * w
            for (x in 1 until w - 1) {
                val idx = row + x
                val c = pixels[idx]
                val u = pixels[idx - w]
                val d = pixels[idx + w]
                val l = pixels[idx - 1]
                val r = pixels[idx + 1]

                val nr = (5 * ((c ushr 16) and 0xFF) - ((u ushr 16) and 0xFF) - ((d ushr 16) and 0xFF) - ((l ushr 16) and 0xFF) - ((r ushr 16) and 0xFF)).coerceIn(0, 255)
                val ng = (5 * ((c ushr 8) and 0xFF) - ((u ushr 8) and 0xFF) - ((d ushr 8) and 0xFF) - ((l ushr 8) and 0xFF) - ((r ushr 8) and 0xFF)).coerceIn(0, 255)
                val nb = (5 * (c and 0xFF) - (u and 0xFF) - (d and 0xFF) - (l and 0xFF) - (r and 0xFF)).coerceIn(0, 255)

                out[idx] = (c and 0xFF000000.toInt()) or (nr shl 16) or (ng shl 8) or nb
            }
        }

        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(out, 0, w, 0, 0, w, h)
        }
    }

    private fun applyGamma(src: Bitmap, gamma: Double): Bitmap {
        val lut = IntArray(256) { v ->
            (255.0 * (v / 255.0).pow(gamma)).roundToInt().coerceIn(0, 255)
        }
        val w = src.width
        val h = src.height
        val total = w * h
        val pixels = IntArray(total)
        src.getPixels(pixels, 0, w, 0, 0, w, h)
        for (i in 0 until total) {
            val p = pixels[i]
            val nr = lut[(p ushr 16) and 0xFF]
            val ng = lut[(p ushr 8) and 0xFF]
            val nb = lut[p and 0xFF]
            pixels[i] = (p and 0xFF000000.toInt()) or (nr shl 16) or (ng shl 8) or nb
        }
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, w, 0, 0, w, h)
        }
    }
}
