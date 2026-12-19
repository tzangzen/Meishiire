package com.tzangzen.meishiire

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.mlkit.vision.common.InputImage
import com.tzangzen.meishiire.parser.OcrVoteMerge
import com.tzangzen.meishiire.util.OcrRecognizerManager
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

@RunWith(AndroidJUnit4::class)
class OcrVoteLatencyTest {

    @Test
    fun run() {
        val args = InstrumentationRegistry.getArguments()
        val n = (args.getString("n", "20").toIntOrNull() ?: 20).coerceAtLeast(0)
        val inDir = File("/data/local/tmp/cards_in")

        val images = inDir.listFiles()
            ?.filter { it.isFile && it.name.lowercase().endsWith(".jpg") }
            ?.sortedBy { it.name }
            ?.take(n)
            .orEmpty()

        val decodeOpts = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }

        var count = 0
        var sumNoneMs = 0L
        var maxNoneMs = 0L
        var sumVariantsMs = 0L
        var maxVariantsMs = 0L
        var sumVoteMs = 0L
        var maxVoteMs = 0L

        for (file in images) {
            val decoded = BitmapFactory.decodeFile(file.absolutePath, decodeOpts) ?: continue
            val bitmap = if (decoded.config == Bitmap.Config.ARGB_8888) {
                decoded
            } else {
                decoded.copy(Bitmap.Config.ARGB_8888, false).also { decoded.recycle() }
            }

            try {
                val image = InputImage.fromBitmap(bitmap, 0)

                val tNoneStart = System.nanoTime()
                val baseLines = recognizeSingleWithTimeout(image)
                val noneMs = (System.nanoTime() - tNoneStart) / 1_000_000L

                val tVarStart = System.nanoTime()
                val variantLines = recognizeVariantsWithTimeout(bitmap)
                val variantsMs = (System.nanoTime() - tVarStart) / 1_000_000L

                val tVoteStart = System.nanoTime()
                val baseResult = OcrParser.parse(baseLines, "ja")
                val nonEmptyVariants = variantLines.filter { it.isNotEmpty() }
                val votedResult = if (nonEmptyVariants.isNotEmpty()) {
                    val variantResults = nonEmptyVariants.map { OcrParser.parse(it, "ja") }
                    OcrVoteMerge.vote(listOf(baseResult) + variantResults)
                } else {
                    baseResult
                }
                val voteMs = (System.nanoTime() - tVoteStart) / 1_000_000L

                val changed = listOf(
                    votedResult.company != baseResult.company,
                    votedResult.department != baseResult.department,
                    votedResult.title != baseResult.title,
                    votedResult.address != baseResult.address,
                    votedResult.email != baseResult.email,
                    votedResult.website != baseResult.website,
                    votedResult.lastName != baseResult.lastName || votedResult.firstName != baseResult.firstName
                ).count { it }

                Log.i(
                    "OcrVote",
                    "file=${file.name} none_ms=$noneMs variants_ms=$variantsMs vote_ms=$voteMs changed=$changed"
                )

                count++
                sumNoneMs += noneMs
                if (noneMs > maxNoneMs) maxNoneMs = noneMs
                sumVariantsMs += variantsMs
                if (variantsMs > maxVariantsMs) maxVariantsMs = variantsMs
                sumVoteMs += voteMs
                if (voteMs > maxVoteMs) maxVoteMs = voteMs
            } finally {
                if (!bitmap.isRecycled) {
                    bitmap.recycle()
                }
            }
        }

        if (count > 0) {
            Log.i(
                "OcrVote",
                "summary n=$count none_avg_ms=${sumNoneMs / count} none_max_ms=$maxNoneMs " +
                    "variants_avg_ms=${sumVariantsMs / count} variants_max_ms=$maxVariantsMs " +
                    "vote_avg_ms=${sumVoteMs / count} vote_max_ms=$maxVoteMs"
            )
        } else {
            Log.i("OcrVote", "summary n=0")
        }
    }

    private fun recognizeSingleWithTimeout(image: InputImage): List<OcrLine> {
        val latch = CountDownLatch(1)
        val resultRef = AtomicReference<List<OcrLine>>(emptyList())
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

    private fun recognizeVariantsWithTimeout(bitmap: Bitmap): List<List<OcrLine>> {
        val latch = CountDownLatch(1)
        val resultRef = AtomicReference<List<List<OcrLine>>>(emptyList())
        OcrRecognizerManager.recognizeVariants(bitmap) { lines ->
            resultRef.set(lines)
            latch.countDown()
        }
        latch.await(120, TimeUnit.SECONDS)
        return resultRef.get()
    }
}
