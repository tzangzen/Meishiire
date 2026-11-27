package com.tzangzen.meishiire.debug

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.lifecycleScope
import com.google.mlkit.vision.common.InputImage
import com.tzangzen.meishiire.R
import com.tzangzen.meishiire.util.EdgeToEdgeHelper
import com.tzangzen.meishiire.util.OcrRecognizerManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

class DebugBatchOcrActivity : AppCompatActivity() {

    private var inputTreeUri: Uri? = null
    private var outputTreeUri: Uri? = null

    private lateinit var tvInputDir: TextView
    private lateinit var tvOutputDir: TextView
    private lateinit var tvLog: TextView
    private lateinit var btnStart: Button
    private lateinit var progressBar: ProgressBar

    private val selectInLauncher = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let {
            contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            inputTreeUri = it
            tvInputDir.text = it.lastPathSegment ?: it.toString()
            checkReady()
        }
    }

    private val selectOutLauncher = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let {
            contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            outputTreeUri = it
            tvOutputDir.text = it.lastPathSegment ?: it.toString()
            checkReady()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_debug_batch_ocr)

        val rootLayout = findViewById<View>(R.id.rootLayoutDebugBatchOcr)
        EdgeToEdgeHelper.applyEdgeToEdge(this, rootLayout, applyTopPadding = true, applyBottomPadding = true)

        tvInputDir = findViewById(R.id.tvInputDir)
        tvOutputDir = findViewById(R.id.tvOutputDir)
        tvLog = findViewById(R.id.tvLog)
        btnStart = findViewById(R.id.btnStartBatch)
        progressBar = findViewById(R.id.progressBar)

        findViewById<Button>(R.id.btnSelectInputDir).setOnClickListener { selectInLauncher.launch(null) }
        findViewById<Button>(R.id.btnSelectOutputDir).setOnClickListener { selectOutLauncher.launch(null) }
        btnStart.setOnClickListener { startBatchProcessing() }
    }

    private fun checkReady() {
        btnStart.isEnabled = (inputTreeUri != null && outputTreeUri != null)
    }

    private fun log(msg: String) {
        tvLog.append("$msg\n")
    }

    private fun startBatchProcessing() {
        val inUri = inputTreeUri ?: return
        val outUri = outputTreeUri ?: return
        btnStart.isEnabled = false
        progressBar.visibility = View.VISIBLE
        progressBar.progress = 0
        tvLog.text = ""

        lifecycleScope.launch(Dispatchers.IO) {
            val inDir = DocumentFile.fromTreeUri(this@DebugBatchOcrActivity, inUri)
            val outDir = DocumentFile.fromTreeUri(this@DebugBatchOcrActivity, outUri)
            if (inDir == null || outDir == null) {
                withContext(Dispatchers.Main) { log(getString(R.string.batch_ocr_log_dir_resolve_failed)) }
                return@launch
            }

            val manifestMap = mutableMapOf<String, String>()
            val manifestFile = inDir.findFile("manifest.json")
            if (manifestFile != null) {
                try {
                    contentResolver.openInputStream(manifestFile.uri)?.use { stream ->
                        val jsonStr = stream.bufferedReader().use { it.readText() }
                        val arr = JSONArray(jsonStr)
                        for (i in 0 until arr.length()) {
                            val obj = arr.optJSONObject(i) ?: continue
                            val id = obj.optString("id", "").trim().lowercase()
                            val lang = obj.optString("lang", "").trim()
                            if (id.isNotEmpty() && lang.isNotEmpty()) {
                                manifestMap[id] = lang
                                manifestMap["$id.jpg"] = lang
                                manifestMap["$id.jpeg"] = lang
                                manifestMap["$id.png"] = lang
                            }
                        }
                    }
                    withContext(Dispatchers.Main) {
                        log(getString(R.string.batch_ocr_log_manifest_loaded, manifestMap.size / 4))
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        log(getString(R.string.batch_ocr_log_manifest_parse_failed, e.message ?: ""))
                    }
                }
            }

            val imageFiles = inDir.listFiles().filter {
                val name = it.name?.lowercase() ?: ""
                name.endsWith(".jpg") || name.endsWith(".jpeg") || name.endsWith(".png")
            }.sortedBy { it.name ?: "" }

            withContext(Dispatchers.Main) {
                progressBar.max = imageFiles.size
                log(getString(R.string.batch_ocr_log_images_found, imageFiles.size))
            }

            var successCount = 0
            for ((index, file) in imageFiles.withIndex()) {
                val fileName = file.name ?: "unknown"
                val baseName = fileName.substringBeforeLast(".")
                try {
                    val bitmap = decodeSampledBitmap(file.uri, 1600)
                    if (bitmap == null) {
                        withContext(Dispatchers.Main) { log(getString(R.string.batch_ocr_log_decode_failed, index, fileName)) }
                        continue
                    }

                    val targetLang = resolveTargetLang(fileName, manifestMap)
                    val lines = recognizeLines(bitmap, targetLang)
                    val jsonArray = JSONArray()
                    for (line in lines) {
                        val obj = JSONObject()
                        obj.put("text", line.text)
                        obj.put("left", line.left)
                        obj.put("top", line.top)
                        obj.put("right", line.right)
                        obj.put("bottom", line.bottom)
                        jsonArray.put(obj)
                    }

                    val jsonRoot = JSONObject()
                    jsonRoot.put("image_file", fileName)
                    jsonRoot.put("preferred_lang", targetLang)
                    val recognizerTag = if (OcrRecognizerManager.isChinesePreferred(targetLang)) "Dual(zh+ja)" else "ja"
                    jsonRoot.put("recognizer_used", recognizerTag)
                    jsonRoot.put("lines", jsonArray)

                    val outFile = outDir.createFile("application/json", "${baseName}_ocr.json")
                    if (outFile != null) {
                        contentResolver.openOutputStream(outFile.uri)?.use { os ->
                            OutputStreamWriter(os, Charsets.UTF_8).use { writer ->
                                writer.write(jsonRoot.toString(2))
                            }
                        }
                        successCount++
                    }
                    withContext(Dispatchers.Main) {
                        progressBar.progress = index + 1
                        log(getString(R.string.batch_ocr_log_item_success, index, imageFiles.size, baseName, lines.size))
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        log(getString(R.string.batch_ocr_log_item_error, index, fileName, e.message ?: ""))
                    }
                }
            }

            withContext(Dispatchers.Main) {
                btnStart.isEnabled = true
                progressBar.visibility = View.GONE
                log(getString(R.string.batch_ocr_log_done, successCount, imageFiles.size))
            }
        }
    }

    private fun resolveTargetLang(fileName: String, manifestMap: Map<String, String> = emptyMap()): String {
        val nameWithoutExt = fileName.substringBeforeLast(".")
        val lower = nameWithoutExt.lowercase()
        val fromManifest = manifestMap[lower] ?: manifestMap[fileName.lowercase()]
        if (!fromManifest.isNullOrEmpty()) {
            return fromManifest
        }
        return when {
            lower.startsWith("d08") -> "zh-CN"
            lower.startsWith("d09") -> "zh-TW"
            lower.startsWith("d06") || lower.startsWith("v06") -> "en"
            lower.contains("zh_cn") || lower.contains("zh-cn") -> "zh-CN"
            lower.contains("zh_tw") || lower.contains("zh-tw") -> "zh-TW"
            lower.contains("en") -> "en"
            lower.startsWith("case_") -> {
                val num = lower.removePrefix("case_").take(3).toIntOrNull() ?: 0
                when (num) {
                    in 1..20 -> "ja"
                    in 21..25 -> "zh-TW"
                    in 26..30 -> "en"
                    in 31..35 -> "ja"
                    in 36..40 -> "ja"
                    in 41..45 -> "ja"
                    in 46..50 -> "zh-CN"
                    in 51..55 -> "zh-TW"
                    in 56..60 -> "ja"
                    in 61..80 -> "ja"
                    in 81..100 -> "zh-CN"
                    in 101..120 -> "zh-TW"
                    in 121..140 -> "en"
                    in 141..155 -> "ja"
                    in 156..170 -> "zh-CN"
                    in 171..185 -> "zh-TW"
                    in 186..200 -> "en"
                    in 201..203 -> "ja"
                    else -> com.tzangzen.meishiire.util.CardLanguageHelper.getPreferredLanguage(this)
                }
            }
            else -> com.tzangzen.meishiire.util.CardLanguageHelper.getPreferredLanguage(this)
        }
    }

    private suspend fun recognizeLines(bitmap: Bitmap, preferredLang: String): List<com.tzangzen.meishiire.OcrLine> =
        suspendCancellableCoroutine { cont ->
            val inputImage = InputImage.fromBitmap(bitmap, 0)
            OcrRecognizerManager.recognizeForScan(
                image = inputImage,
                preferredLang = preferredLang,
                onSuccess = { batchOut -> cont.resume(batchOut.lines) },
                onFailure = { cont.resume(emptyList()) }
            )
        }

    private fun decodeSampledBitmap(uri: Uri, maxDimension: Int): Bitmap? {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        }
        val origW = options.outWidth
        val origH = options.outHeight
        if (origW <= 0 || origH <= 0) return null

        var sampleSize = 1
        val maxLen = maxOf(origW, origH)
        while ((maxLen / sampleSize) > maxDimension * 1.4) {
            sampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val sampled = contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOptions)
        } ?: return null

        val curMax = maxOf(sampled.width, sampled.height)
        if (curMax <= maxDimension) return sampled

        val scale = maxDimension.toFloat() / curMax
        val dstW = (sampled.width * scale).toInt()
        val dstH = (sampled.height * scale).toInt()
        return Bitmap.createScaledBitmap(sampled, dstW, dstH, true)
    }
}
