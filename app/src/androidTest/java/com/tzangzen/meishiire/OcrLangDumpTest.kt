package com.tzangzen.meishiire

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicReference

@RunWith(AndroidJUnit4::class)
class OcrLangDumpTest {

    @Test
    fun run() {
        val args = InstrumentationRegistry.getArguments()
        val inDirPath = args.getString("inDir")?.takeIf { it.isNotBlank() } ?: "/data/local/tmp/cards_in"
        val outName = args.getString("out")?.takeIf { it.isNotBlank() } ?: "lang_out"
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

        val jaClient = TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build())
        val zhClient = TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())

        try {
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
                        val (jaText, jaMs) = recognizeWithTimeout(jaClient, image, "ja")
                        val (zhText, zhMs) = recognizeWithTimeout(zhClient, image, "zh")

                        val json = JSONObject().apply {
                            put("k", k)
                            put("w", bitmap.width)
                            put("h", bitmap.height)
                            put("ja", jaText)
                            put("zh", zhText)
                            put("ja_ms", jaMs)
                            put("zh_ms", zhMs)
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
                    Log.i("OcrLangDump", "progress $done/$total")
                }
            }
        } finally {
            runCatching { jaClient.close() }
            runCatching { zhClient.close() }
        }
    }

    private fun recognizeWithTimeout(
        client: TextRecognizer,
        image: InputImage,
        tag: String
    ): Pair<String, Long> {
        val latch = CountDownLatch(1)
        val textRef = AtomicReference<String>("")
        val errorRef = AtomicReference<Throwable?>(null)
        val startNs = System.nanoTime()

        client.process(image)
            .addOnSuccessListener { visionText ->
                textRef.set(visionText.text)
                latch.countDown()
            }
            .addOnFailureListener { e ->
                errorRef.set(e)
                latch.countDown()
            }

        if (!latch.await(30, TimeUnit.SECONDS)) {
            throw TimeoutException("$tag recognizer timeout")
        }
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L
        errorRef.get()?.let { throw it }
        return textRef.get() to elapsedMs
    }
}
