package com.tzangzen.meishiire

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.mlkit.vision.common.InputImage
import com.tzangzen.meishiire.parser.OcrVoteMerge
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
class OcrVoteFullTest {

    @Test
    fun run() {
        val args = InstrumentationRegistry.getArguments()
        val from = (args.getString("from", "0").toIntOrNull() ?: 0).coerceAtLeast(0)
        val n = (args.getString("n", "100000").toIntOrNull() ?: 100000).coerceAtLeast(0)
        val inDir = File("/data/local/tmp/cards_in")

        val outDir = File(InstrumentationRegistry.getInstrumentation().targetContext.filesDir, "vote_out").apply {
            if (!exists()) mkdirs()
        }

        val images = inDir.listFiles()
            ?.filter { it.isFile && it.name.lowercase().endsWith(".jpg") }
            ?.sortedBy { it.name }
            ?.drop(from)
            ?.take(n)
            .orEmpty()

        val decodeOpts = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }

        val total = images.size
        images.forEachIndexed { index, file ->
            val key = file.nameWithoutExtension
            val outFile = File(outDir, "$key.json")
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

                    val tNoneStart = System.nanoTime()
                    val baseLines = recognizeSingleWithTimeout(image)
                    val noneMs = (System.nanoTime() - tNoneStart) / 1_000_000L
                    val base = OcrParser.parse(baseLines, "ja")

                    val tVarStart = System.nanoTime()
                    val variantLines = recognizeVariantsWithTimeout(bitmap)
                    val variantsMs = (System.nanoTime() - tVarStart) / 1_000_000L

                    val tVoteStart = System.nanoTime()
                    val nonEmptyVariants = variantLines.filter { it.isNotEmpty() }
                    val voted = if (nonEmptyVariants.isNotEmpty()) {
                        val variantResults = nonEmptyVariants.map { OcrParser.parse(it, "ja") }
                        OcrVoteMerge.vote(listOf(base) + variantResults)
                    } else {
                        base
                    }
                    val voteMs = (System.nanoTime() - tVoteStart) / 1_000_000L

                    val json = JSONObject().apply {
                        put("k", key)
                        put("none_ms", noneMs)
                        put("variants_ms", variantsMs)
                        put("vote_ms", voteMs)
                        put("base", base.toJson())
                        put("voted", voted.toJson())
                    }
                    outFile.writeText(json.toString())
                } catch (t: Throwable) {
                    val errJson = JSONObject().apply {
                        put("k", key)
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
            if (done % 25 == 0) {
                Log.i("OcrVoteFull", "progress $done/$total")
            }
        }
    }

    private fun recognizeSingleWithTimeout(image: InputImage): List<OcrLine> {
        val latch = CountDownLatch(1)
        val resultRef = AtomicReference<List<OcrLine>>(emptyList())
        val errorRef = AtomicReference<Throwable?>(null)
        OcrRecognizerManager.recognizeForScan(
            image = image,
            preferredLang = "ja",
            onSuccess = { batchOut ->
                resultRef.set(batchOut.lines)
                latch.countDown()
            },
            onFailure = { e ->
                errorRef.set(e)
                latch.countDown()
            }
        )
        if (!latch.await(30, TimeUnit.SECONDS)) {
            throw TimeoutException("recognizeForScan timeout")
        }
        errorRef.get()?.let { throw it }
        return resultRef.get()
    }

    private fun recognizeVariantsWithTimeout(bitmap: Bitmap): List<List<OcrLine>> {
        val latch = CountDownLatch(1)
        val resultRef = AtomicReference<List<List<OcrLine>>>(emptyList())
        OcrRecognizerManager.recognizeVariants(bitmap) { lines ->
            resultRef.set(lines)
            latch.countDown()
        }
        if (!latch.await(120, TimeUnit.SECONDS)) {
            throw TimeoutException("recognizeVariants timeout")
        }
        return resultRef.get()
    }

    private fun OcrResult.toJson(): JSONObject = JSONObject().apply {
        put("lastName", lastName)
        put("firstName", firstName)
        put("lastNameKana", lastNameKana)
        put("firstNameKana", firstNameKana)
        put("company", company)
        put("department", department)
        put("title", title)
        put("phoneMain", phoneMain)
        put("phoneDirect", phoneDirect)
        put("phoneMobile", phoneMobile)
        put("fax", fax)
        put("email", email)
        put("website", website)
        put("address", address)
    }
}
