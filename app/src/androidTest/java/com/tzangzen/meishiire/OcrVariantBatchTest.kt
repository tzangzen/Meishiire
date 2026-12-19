package com.tzangzen.meishiire

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.mlkit.vision.common.InputImage
import com.tzangzen.meishiire.util.OcrRecognizerManager
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.pow
import kotlin.math.roundToInt

@RunWith(AndroidJUnit4::class)
class OcrVariantBatchTest {

    private data class PreparedBitmap(
        val bitmap: Bitmap,
        val scale: Double,
        val padX: Int = 0,
        val padY: Int = 0
    )

    @Test
    fun run() {
        val args = InstrumentationRegistry.getArguments()
        val variant = args.getString("variant", "none")
        val inDir = File(args.getString("inDir", "/data/local/tmp/cards_in"))
        val targetContext = InstrumentationRegistry.getInstrumentation().targetContext
        val outDir = File(targetContext.filesDir, "ocr_$variant").apply { mkdirs() }
        val limit = args.getString("limit", "0").toIntOrNull() ?: 0

        val allImages = inDir.listFiles()
            ?.filter { it.isFile && it.name.lowercase().endsWith(".jpg") }
            ?.sortedBy { it.name }
            .orEmpty()
        val images = if (limit > 0) allImages.take(limit) else allImages

        val decodeOpts = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }

        var processedCount = 0
        for (file in images) {
            val baseName = file.name.substringBeforeLast(".")
            val outFile = File(outDir, "${baseName}_ocr.json")
            if (outFile.exists()) continue

            val decoded = BitmapFactory.decodeFile(file.absolutePath, decodeOpts) ?: continue
            val srcBmp = if (decoded.config == Bitmap.Config.ARGB_8888) {
                decoded
            } else {
                decoded.copy(Bitmap.Config.ARGB_8888, false).also { decoded.recycle() }
            }

            val prepared = try {
                prepareBitmap(srcBmp, variant)
            } finally {
                // Non-identity variants allocate a new bitmap; keep srcBmp only when returned directly.
            }

            val lines = try {
                recognizeWithTimeout(prepared.bitmap)
            } finally {
                if (prepared.bitmap !== srcBmp) {
                    prepared.bitmap.recycle()
                }
                srcBmp.recycle()
            }

            val jsonArray = JSONArray()
            for (line in lines) {
                val obj = JSONObject()
                obj.put("text", line.text)
                obj.put("left", ((line.left - prepared.padX) / prepared.scale).roundToInt())
                obj.put("top", ((line.top - prepared.padY) / prepared.scale).roundToInt())
                obj.put("right", ((line.right - prepared.padX) / prepared.scale).roundToInt())
                obj.put("bottom", ((line.bottom - prepared.padY) / prepared.scale).roundToInt())
                jsonArray.put(obj)
            }

            val jsonRoot = JSONObject()
            jsonRoot.put("image_file", file.name)
            jsonRoot.put("preferred_lang", "ja")
            jsonRoot.put("recognizer_used", "ja")
            jsonRoot.put("variant", variant)
            jsonRoot.put("lines", jsonArray)

            outFile.writeText(jsonRoot.toString(2), Charsets.UTF_8)
            processedCount++
        }

        Log.i("OcrVariant", "done $variant n=$processedCount")
    }

    private fun recognizeWithTimeout(bitmap: Bitmap): List<OcrLine> {
        val latch = CountDownLatch(1)
        val resultRef = AtomicReference<List<OcrLine>>(emptyList())
        val image = InputImage.fromBitmap(bitmap, 0)
        OcrRecognizerManager.recognizeForScan(
            image = image,
            preferredLang = "ja",
            onSuccess = { batchOut ->
                resultRef.set(batchOut.lines)
                latch.countDown()
            },
            onFailure = {
                resultRef.set(emptyList())
                latch.countDown()
            }
        )
        latch.await(30, TimeUnit.SECONDS)
        return resultRef.get()
    }

    private fun prepareBitmap(src: Bitmap, variant: String): PreparedBitmap {
        val w = src.width
        val h = src.height
        val longSide = maxOf(w, h)
        return when (variant) {
            "none" -> PreparedBitmap(src, 1.0)
            "up" -> {
                val scale = 1600.0 / longSide
                PreparedBitmap(scaleToLongSide(src, 1600), scale)
            }
            "up24" -> {
                val scale = 2400.0 / longSide
                PreparedBitmap(scaleToLongSide(src, 2400), scale)
            }
            "contrast" -> PreparedBitmap(stretchContrastGray(src), 1.0)
            "upcontrast" -> {
                val scale = 1600.0 / longSide
                val up = scaleToLongSide(src, 1600)
                val out = stretchContrastGray(up)
                if (up !== src) up.recycle()
                PreparedBitmap(out, scale)
            }
            "pad" -> {
                val padX = (w * 0.08).roundToInt()
                val padY = (h * 0.08).roundToInt()
                val out = Bitmap.createBitmap(w + padX * 2, h + padY * 2, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(out)
                canvas.drawColor(Color.WHITE)
                canvas.drawBitmap(src, padX.toFloat(), padY.toFloat(), null)
                PreparedBitmap(out, 1.0, padX = padX, padY = padY)
            }
            "sharpen" -> PreparedBitmap(sharpen3x3(src), 1.0)
            "down" -> {
                val scale = 600.0 / longSide
                PreparedBitmap(scaleToLongSide(src, 600), scale)
            }
            "up12" -> {
                val scale = 1200.0 / longSide
                PreparedBitmap(scaleToLongSide(src, 1200), scale)
            }
            "gamma07" -> PreparedBitmap(applyGamma(src, 0.7), 1.0)
            "gamma14" -> PreparedBitmap(applyGamma(src, 1.4), 1.0)
            "blur" -> PreparedBitmap(blur3x3(src), 1.0)
            "otsu" -> PreparedBitmap(otsuBinarize(src), 1.0)
            "crop" -> {
                val cropX = (w * 0.03).roundToInt().let { if (w - it * 2 >= 1) it else 0 }
                val cropY = (h * 0.03).roundToInt().let { if (h - it * 2 >= 1) it else 0 }
                val out = Bitmap.createBitmap(src, cropX, cropY, w - cropX * 2, h - cropY * 2)
                PreparedBitmap(out, 1.0, padX = -cropX, padY = -cropY)
            }
            "jpeg60" -> PreparedBitmap(recompressJpeg(src, 60), 1.0)
            else -> throw IllegalArgumentException("Unknown variant: $variant")
        }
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

    private fun blur3x3(src: Bitmap): Bitmap {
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
                var sumR = 0
                var sumG = 0
                var sumB = 0
                for (dy in -1..1) {
                    val nRow = (y + dy) * w
                    for (dx in -1..1) {
                        val np = pixels[nRow + x + dx]
                        sumR += (np ushr 16) and 0xFF
                        sumG += (np ushr 8) and 0xFF
                        sumB += np and 0xFF
                    }
                }
                out[idx] = (pixels[idx] and 0xFF000000.toInt()) or
                    ((sumR / 9) shl 16) or
                    ((sumG / 9) shl 8) or
                    (sumB / 9)
            }
        }

        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(out, 0, w, 0, 0, w, h)
        }
    }

    private fun otsuBinarize(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        val total = w * h
        val pixels = IntArray(total)
        src.getPixels(pixels, 0, w, 0, 0, w, h)

        val gray = IntArray(total)
        val hist = IntArray(256)
        var sumAll = 0L
        for (i in 0 until total) {
            val p = pixels[i]
            val r = (p ushr 16) and 0xFF
            val g = (p ushr 8) and 0xFF
            val b = p and 0xFF
            val luma = ((299 * r + 587 * g + 114 * b + 500) / 1000).coerceIn(0, 255)
            gray[i] = luma
            hist[luma]++
            sumAll += luma
        }

        var sumB = 0L
        var wB = 0L
        var maxVar = -1.0
        var threshold = 0
        for (t in 0..255) {
            wB += hist[t]
            if (wB == 0L) continue
            val wF = total - wB
            if (wF == 0L) break
            sumB += t.toLong() * hist[t]
            val mB = sumB.toDouble() / wB
            val mF = (sumAll - sumB).toDouble() / wF
            val betweenVar = wB.toDouble() * wF.toDouble() * (mB - mF) * (mB - mF)
            if (betweenVar > maxVar) {
                maxVar = betweenVar
                threshold = t
            }
        }

        for (i in 0 until total) {
            val v = if (gray[i] > threshold) 255 else 0
            val alpha = pixels[i] and 0xFF000000.toInt()
            pixels[i] = alpha or (v shl 16) or (v shl 8) or v
        }

        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, w, 0, 0, w, h)
        }
    }

    private fun recompressJpeg(src: Bitmap, quality: Int): Bitmap {
        val baos = ByteArrayOutputStream()
        src.compress(Bitmap.CompressFormat.JPEG, quality, baos)
        val bytes = baos.toByteArray()
        val opts = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }
}
