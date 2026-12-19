package com.tzangzen.meishiire

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.mlkit.vision.common.InputImage
import com.tzangzen.meishiire.util.OcrRecognizerManager
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicReference

@RunWith(AndroidJUnit4::class)
class OcrLangAutoTest {

    @Test
    fun run() {
        val args = InstrumentationRegistry.getArguments()
        val inDirPath = args.getString("inDir")?.takeIf { it.isNotBlank() } ?: "/data/local/tmp/cards_in"
        val outName = args.getString("out")?.takeIf { it.isNotBlank() } ?: "lang_auto_out"
        val inDir = File(inDirPath)

        val outDir = File(InstrumentationRegistry.getInstrumentation().targetContext.filesDir, outName).apply {
            if (!exists()) mkdirs()
        }

        val images = inDir.listFiles()
            ?.filter { file ->
                if (!file.isFile) return@filter false
                val lower = file.name.lowercase()
                lower.endsWith(".jpg") || lower.endsWith(".png")
            }
            ?.sortedBy { it.name }
            .orEmpty()

        val decodeOpts = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }

        val total = images.size
        images.forEachIndexed { index, file ->
            val k = file.nameWithoutExtension
            val outFile = File(outDir, "$k.json")
            if (!outFile.exists()) {
                var bitmap: Bitmap? = null
                try {
                    val decoded = BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
                        ?: throw IllegalStateException("BitmapFactory.decodeFile returned null")
                    bitmap = if (decoded.config == Bitmap.Config.ARGB_8888) {
                        decoded
                    } else {
                        decoded.copy(Bitmap.Config.ARGB_8888, false).also { decoded.recycle() }
                    }

                    val image = InputImage.fromBitmap(bitmap, 0)
                    val (batchOut, detectedLang, elapsedMs) = recognizeAutoWithTimeout(image)

                    val json = JSONObject().apply {
                        put("k", k)
                        put("lang", detectedLang ?: JSONObject.NULL)
                        put("ms", elapsedMs)
                        put("nlines", batchOut.lines.size)
                    }
                    outFile.writeText(json.toString())
                } catch (t: Throwable) {
                    val errJson = JSONObject().apply {
                        put("k", k)
                        put("error", t.message ?: t::class.java.simpleName)
                    }
                    outFile.writeText(errJson.toString())
                } finally {
                    val bmp = bitmap
                    if (bmp != null && !bmp.isRecycled) {
                        bmp.recycle()
                    }
                }
            }

            val done = index + 1
            if (done % 50 == 0) {
                Log.i("OcrLangAuto", "progress $done/$total")
            }
        }
    }

    private fun recognizeAutoWithTimeout(
        image: InputImage
    ): Triple<OcrRecognizerManager.OcrBatchOutput, String?, Long> {
        val latch = CountDownLatch(1)
        val resultRef = AtomicReference<Pair<OcrRecognizerManager.OcrBatchOutput, String?>?>(null)
        val errorRef = AtomicReference<Throwable?>(null)
        val startNs = System.nanoTime()

        OcrRecognizerManager.recognizeForScanAuto(
            image = image,
            fallbackLang = "ja",
            onSuccess = { batchOut, detectedLang ->
                resultRef.set(batchOut to detectedLang)
                latch.countDown()
            },
            onFailure = { e ->
                errorRef.set(e)
                latch.countDown()
            }
        )

        if (!latch.await(60, TimeUnit.SECONDS)) {
            throw TimeoutException("recognizeForScanAuto timeout")
        }
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L
        errorRef.get()?.let { throw it }
        val (batchOut, detectedLang) = resultRef.get()
            ?: throw IllegalStateException("recognizeForScanAuto returned null result")
        return Triple(batchOut, detectedLang, elapsedMs)
    }
}
