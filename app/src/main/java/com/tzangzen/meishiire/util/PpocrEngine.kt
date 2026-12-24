package com.tzangzen.meishiire.util

import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.ppocr.mnn.OcrLine as PpocrLine
import com.ppocr.mnn.PaddleOcrRecognizer
import com.tzangzen.meishiire.OcrLine
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

object PpocrEngine {

    private const val ASSET_DIR = "ppocr"
    private const val FILE_DET = "PP-OCRv6_small_det.mnn"
    private const val FILE_REC = "PP-OCRv6_small_rec.mnn"
    private const val FILE_DICT = "ppocr_keys_v6_small.txt"

    @Volatile
    private var appContext: Context? = null

    private var recognizer: PaddleOcrRecognizer? = null

    private val executor: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "ppocr-engine").apply { isDaemon = true }
    }

    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }

    fun init(context: Context) {
        if (appContext == null) {
            appContext = context.applicationContext ?: context
        }
    }

    fun recognize(
        bitmap: Bitmap,
        onSuccess: (OcrRecognizerManager.OcrBatchOutput) -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        val ctx = appContext
        if (ctx == null) {
            mainHandler.post {
                onFailure(IllegalStateException("PpocrEngine not initialized"))
            }
            return
        }

        executor.execute {
            var copiedBitmap: Bitmap? = null
            var rotatedBitmap: Bitmap? = null
            try {
                DocOrientation.init(ctx)
                var workBitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                    bitmap.config == Bitmap.Config.HARDWARE
                ) {
                    bitmap.copy(Bitmap.Config.ARGB_8888, false).also { copiedBitmap = it }
                } else {
                    bitmap
                }
                val (uprightBitmap, rotationDegrees) = DocOrientation.uprightWithDegrees(workBitmap)
                if (uprightBitmap !== workBitmap) rotatedBitmap = uprightBitmap
                workBitmap = uprightBitmap

                val engine = getOrCreateRecognizer(ctx)
                val output = engine.recognize(workBitmap)
                val lines = PaddleLineOrder.fix(
                    PaddleTextFix.fix(
                        output.lines
                            .filter { it.text.isNotBlank() }
                            .map { it.toAppOcrLine() }
                    )
                )
                if (lines.isEmpty()) throw IllegalStateException("PP-OCR returned 0 lines")
                val rawText = lines.joinToString("\n") { it.text }
                val batchOutput = OcrRecognizerManager.OcrBatchOutput(
                    rawText = rawText,
                    lines = lines,
                    rotationDegrees = rotationDegrees
                )
                mainHandler.post { onSuccess(batchOutput) }
            } catch (e: Exception) {
                mainHandler.post { onFailure(e) }
            } catch (t: Throwable) {
                mainHandler.post { onFailure(RuntimeException(t)) }
            } finally {
                rotatedBitmap?.recycle()
                copiedBitmap?.recycle()
            }
        }
    }

    private fun PpocrLine.toAppOcrLine(): OcrLine {
        return OcrLine(
            text = text,
            left = box.left,
            top = box.top,
            right = box.right,
            bottom = box.bottom,
            charBoxes = null
        )
    }

    private fun getOrCreateRecognizer(context: Context): PaddleOcrRecognizer {
        recognizer?.let { return it }

        val targetDir = File(context.filesDir, ASSET_DIR)
        if (!targetDir.exists()) {
            targetDir.mkdirs()
        }

        val detFile = ensureAssetCopied(context, targetDir, FILE_DET)
        val recFile = ensureAssetCopied(context, targetDir, FILE_REC)
        val dictFile = ensureAssetCopied(context, targetDir, FILE_DICT)

        return PaddleOcrRecognizer(
            detFile.absolutePath,
            recFile.absolutePath,
            dictFile.absolutePath
        ).also { recognizer = it }
    }

    internal fun ensureAssetCopied(context: Context, targetDir: File, fileName: String): File {
        val assetPath = "$ASSET_DIR/$fileName"
        val destFile = File(targetDir, fileName)
        val assetSize = resolveAssetSize(context, assetPath)

        if (destFile.exists() && assetSize >= 0L && destFile.length() == assetSize) {
            return destFile
        }

        val tempFile = File(targetDir, "$fileName.tmp")
        context.assets.open(assetPath).use { input ->
            FileOutputStream(tempFile).use { output ->
                input.copyTo(output)
            }
        }
        if (destFile.exists()) {
            destFile.delete()
        }
        if (!tempFile.renameTo(destFile)) {
            tempFile.delete()
            throw IllegalStateException("Failed to move $fileName into ${targetDir.absolutePath}")
        }
        return destFile
    }

    private fun resolveAssetSize(context: Context, assetPath: String): Long {
        return try {
            context.assets.openFd(assetPath).use { it.length }
        } catch (_: Exception) {
            context.assets.open(assetPath).use { input ->
                val buffer = ByteArray(8192)
                var total = 0L
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    total += read
                }
                total
            }
        }
    }
}
