package com.tzangzen.meishiire.debug

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Rect
import android.os.Bundle
import android.util.TypedValue
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.tzangzen.meishiire.util.DocOrientation
import com.tzangzen.meishiire.util.EdgeToEdgeHelper
import com.tzangzen.meishiire.util.OcrRecognizerManager
import com.tzangzen.meishiire.util.PpocrEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class DebugOcrCompareActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val pad = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            32f,
            resources.displayMetrics
        ).toInt()
        val textView = TextView(this).apply {
            textSize = 20f
            setPadding(pad, pad, pad, pad)
            setTextIsSelectable(false)
            text = "准备中…"
        }
        val frame = FrameLayout(this).apply {
            addView(textView)
        }
        setContentView(frame)
        EdgeToEdgeHelper.applyEdgeToEdge(this, frame, applyTopPadding = true, applyBottomPadding = true)
        lifecycleScope.launch(Dispatchers.IO) {
            runCompare(textView)
        }
    }

    private suspend fun runCompare(textView: TextView) {
        PpocrEngine.init(applicationContext)
        val inDir = File(filesDir, "ocrcmp")
        val outDir = File(filesDir, "ocrcmp_out").apply { mkdirs() }
        val doneFile = File(outDir, "_DONE.txt")

        val imageFiles = if (inDir.isDirectory) {
            inDir.listFiles()
                ?.filter { it.isFile && it.extension.lowercase(Locale.US) in IMAGE_EXTENSIONS }
                ?.sortedBy { it.name }
                .orEmpty()
        } else {
            emptyList()
        }

        if (imageFiles.isEmpty()) {
            doneFile.writeText("0", Charsets.UTF_8)
            withContext(Dispatchers.Main) {
                textView.text = "ocrcmp 目录为空"
            }
            return
        }

        val jaClient = TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build())
        val zhClient = TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())

        val total = imageFiles.size
        var successCount = 0
        for ((index, file) in imageFiles.withIndex()) {
            var bitmap: Bitmap? = null
            try {
                bitmap = BitmapFactory.decodeFile(file.absolutePath)
                if (bitmap != null) {
                    val image = InputImage.fromBitmap(bitmap, 0)
                    val root = JSONObject().apply {
                        put("image_file", file.name)
                        put("width", bitmap.width)
                        put("height", bitmap.height)
                        val oriStart = System.nanoTime()
                        val (oriCls, oriProb) = DocOrientation.classify(bitmap)
                        put("ori", oriCls)
                        put("ori_p", oriProb.toDouble())
                        put("ori_ms", (System.nanoTime() - oriStart) / 1_000_000L)
                        val jaStart = System.nanoTime()
                        put("ja", recognizeToJson(jaClient, image))
                        put("ja_ms", (System.nanoTime() - jaStart) / 1_000_000L)
                        val zhStart = System.nanoTime()
                        put("zh", recognizeToJson(zhClient, image))
                        put("zh_ms", (System.nanoTime() - zhStart) / 1_000_000L)
                        val ppStart = System.nanoTime()
                        put("pp", recognizePpocrToJson(bitmap))
                        put("pp_ms", (System.nanoTime() - ppStart) / 1_000_000L)
                    }
                    val outFile = File(outDir, "${file.nameWithoutExtension}.json")
                    outFile.writeText(root.toString(2), Charsets.UTF_8)
                    successCount++
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Skip failed file without aborting the batch
            } finally {
                bitmap?.recycle()
            }
            withContext(Dispatchers.Main) {
                textView.text = "进度 ${index + 1} / $total\n成功 $successCount 张\n当前：${file.name}"
            }
        }

        doneFile.writeText(successCount.toString(), Charsets.UTF_8)
        withContext(Dispatchers.Main) {
            textView.text = "完成：成功 $successCount / $total 张"
        }
    }

    private suspend fun recognizeToJson(client: TextRecognizer, image: InputImage): JSONObject =
        try {
            visionTextToJson(awaitVisionText(client, image))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            JSONObject().put("error", e.message ?: e.javaClass.simpleName)
        }

    private suspend fun awaitVisionText(client: TextRecognizer, image: InputImage): Text =
        suspendCancellableCoroutine { cont ->
            client.process(image)
                .addOnSuccessListener { visionText ->
                    if (cont.isActive) cont.resume(visionText)
                }
                .addOnFailureListener { e ->
                    if (cont.isActive) cont.resumeWithException(e)
                }
        }

    private fun visionTextToJson(visionText: Text): JSONObject {
        val linesArray = JSONArray()
        for (block in visionText.textBlocks) {
            for (line in block.lines) {
                val charsArray = JSONArray()
                for (element in line.elements) {
                    for (symbol in element.symbols) {
                        charsArray.put(
                            JSONObject()
                                .put("c", symbol.text)
                                .putBox(symbol.boundingBox)
                        )
                    }
                }
                linesArray.put(
                    JSONObject()
                        .put("text", line.text)
                        .putBox(line.boundingBox)
                        .put("chars", charsArray)
                )
            }
        }
        return JSONObject()
            .put("text", visionText.text)
            .put("lines", linesArray)
    }

    private suspend fun recognizePpocrToJson(bitmap: Bitmap): JSONObject =
        try {
            ppocrOutputToJson(awaitPpocr(bitmap))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            JSONObject().put("error", e.message ?: e.javaClass.simpleName)
        }

    private suspend fun awaitPpocr(bitmap: Bitmap): OcrRecognizerManager.OcrBatchOutput =
        suspendCancellableCoroutine { cont ->
            PpocrEngine.recognize(
                bitmap = bitmap,
                onSuccess = { output ->
                    if (cont.isActive) cont.resume(output)
                },
                onFailure = { e ->
                    if (cont.isActive) cont.resumeWithException(e)
                }
            )
        }

    private fun ppocrOutputToJson(output: OcrRecognizerManager.OcrBatchOutput): JSONObject {
        val linesArray = JSONArray()
        for (line in output.lines) {
            linesArray.put(
                JSONObject()
                    .put("text", line.text)
                    .put("left", line.left)
                    .put("top", line.top)
                    .put("right", line.right)
                    .put("bottom", line.bottom)
            )
        }
        return JSONObject().put("lines", linesArray)
    }

    private fun JSONObject.putBox(box: Rect?): JSONObject = apply {
        put("left", box?.left ?: 0)
        put("top", box?.top ?: 0)
        put("right", box?.right ?: 0)
        put("bottom", box?.bottom ?: 0)
    }

    private companion object {
        val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png")
    }
}
