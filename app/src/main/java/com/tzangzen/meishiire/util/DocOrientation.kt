package com.tzangzen.meishiire.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.Build
import android.util.Log
import java.io.File
import java.util.Locale

object DocOrientation {
    private const val TAG = "DocOri"
    private const val MODEL_FILE = "PP-LCNet_x1_0_doc_ori_int8.mnn"
    private const val SHORT = 256
    private const val CROP = 224
    private const val THRESHOLD = 0.8f

    @Volatile private var handle = 0L
    @Volatile private var initAttempted = false

    @Synchronized
    fun init(context: Context) {
        if (initAttempted) return
        initAttempted = true
        try {
            val appCtx = context.applicationContext ?: context
            val dir = File(appCtx.filesDir, "ppocr").apply { if (!exists()) mkdirs() }
            val model = PpocrEngine.ensureAssetCopied(appCtx, dir, MODEL_FILE)
            System.loadLibrary("MNN")
            System.loadLibrary("ori_jni")
            handle = nativeLoad(model.absolutePath)
            if (handle == 0L) Log.w(TAG, "nativeLoad returned 0")
        } catch (t: Throwable) {
            handle = 0L
            Log.w(TAG, "init failed: ${t.javaClass.simpleName}")
        }
    }

    fun chooseClass(probs: FloatArray, threshold: Float = THRESHOLD): Int {
        if (probs.isEmpty()) return 0
        var best = 0
        for (i in 1 until probs.size) if (probs[i] > probs[best]) best = i
        val p = probs[best]
        return if (p.isNaN() || p < threshold) 0 else best
    }

    fun restoreDegrees(cls: Int): Float = (((360 - 90 * cls) % 360 + 360) % 360).toFloat()

    fun classify(bitmap: Bitmap): Pair<Int, Float> {
        val h = handle
        if (h == 0L || bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) return 0 to 0f
        var hwCopy: Bitmap? = null
        var cur = bitmap
        var scaled: Bitmap? = null
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && bitmap.config == Bitmap.Config.HARDWARE) {
                hwCopy = bitmap.copy(Bitmap.Config.ARGB_8888, false) ?: return 0 to 0f
                cur = hwCopy
            }
            while (minOf(cur.width, cur.height) / 2 >= SHORT) {
                val next = Bitmap.createScaledBitmap(cur, (cur.width / 2).coerceAtLeast(1), (cur.height / 2).coerceAtLeast(1), true)
                if (cur !== bitmap && cur !== hwCopy) cur.recycle()
                cur = next
            }
            val cw = cur.width; val ch = cur.height
            val dstW = if (cw <= ch) SHORT else (cw * SHORT.toFloat() / ch + 0.5f).toInt().coerceAtLeast(SHORT)
            val dstH = if (ch < cw) SHORT else (ch * SHORT.toFloat() / cw + 0.5f).toInt().coerceAtLeast(SHORT)
            scaled = if (cw == dstW && ch == dstH) cur else Bitmap.createScaledBitmap(cur, dstW, dstH, true)
            if (scaled !== cur && cur !== bitmap && cur !== hwCopy) cur.recycle()

            val hw = CROP * CROP
            val pixels = IntArray(hw)
            scaled.getPixels(pixels, 0, CROP, (scaled.width - CROP) / 2, (scaled.height - CROP) / 2, CROP, CROP)
            val input = FloatArray(3 * hw)
            for (i in 0 until hw) {
                val px = pixels[i]
                input[i] = (((px ushr 16) and 0xFF) / 255f - 0.485f) / 0.229f
                input[hw + i] = (((px ushr 8) and 0xFF) / 255f - 0.456f) / 0.224f
                input[2 * hw + i] = ((px and 0xFF) / 255f - 0.406f) / 0.225f
            }
            val probs = nativeRun(h, input)
            if (probs.size != 4) return 0 to 0f
            val best = chooseClass(probs, Float.NEGATIVE_INFINITY)
            val p = probs[best]
            return if (p.isNaN()) 0 to 0f else best to p
        } finally {
            if (scaled != null && scaled !== bitmap && scaled !== hwCopy) scaled.recycle()
            if (cur !== scaled && cur !== bitmap && cur !== hwCopy) cur.recycle()
            hwCopy?.recycle()
        }
    }

    fun uprightWithDegrees(bitmap: Bitmap): Pair<Bitmap, Float> {
        if (handle == 0L) return bitmap to 0f
        return try {
            val t0 = System.nanoTime()
            val (cls, p) = classify(bitmap)
            val ms = (System.nanoTime() - t0) / 1_000_000L
            Log.d(TAG, "cls=$cls p=${"%.3f".format(Locale.US, p)} ms=$ms")
            val deg = restoreDegrees(if (p >= THRESHOLD) cls else 0)
            if (deg == 0f) {
                bitmap to 0f
            } else {
                Bitmap.createBitmap(
                    bitmap, 0, 0, bitmap.width, bitmap.height,
                    Matrix().apply { postRotate(deg) }, true
                ) to deg
            }
        } catch (_: Throwable) {
            bitmap to 0f
        }
    }

    fun upright(bitmap: Bitmap): Bitmap = uprightWithDegrees(bitmap).first

    @JvmStatic private external fun nativeLoad(path: String): Long
    @JvmStatic private external fun nativeRun(handle: Long, input: FloatArray): FloatArray
    @JvmStatic private external fun nativeRelease(handle: Long)
}
