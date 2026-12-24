package com.tzangzen.meishiire.util

import android.graphics.Bitmap
import com.tzangzen.meishiire.OcrLine

object OcrRecognizerManager {

    data class OcrBatchOutput(
        val rawText: String,
        val lines: List<OcrLine>,
        val rotationDegrees: Float = 0f
    )

    fun isChinesePreferred(preferredLang: String): Boolean {
        return preferredLang == CardLanguageHelper.LANG_ZH_CN ||
            preferredLang == CardLanguageHelper.LANG_ZH_TW
    }

    /**
     * 扫描 / 导入图片入口（PP-OCRv6 单引擎识别）
     */
    fun recognizeForScan(
        bitmap: Bitmap,
        @Suppress("UNUSED_PARAMETER") preferredLang: String,
        onSuccess: (OcrBatchOutput) -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        PpocrEngine.recognize(bitmap, onSuccess, onFailure)
    }

    /**
     * 自动语言扫描入口：
     * 执行一次识别，并使用 CardLanguageDetector 判定名片语言。
     */
    fun recognizeForScanAuto(
        bitmap: Bitmap,
        @Suppress("UNUSED_PARAMETER") fallbackLang: String,
        onSuccess: (OcrBatchOutput, String?) -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        PpocrEngine.recognize(
            bitmap = bitmap,
            onSuccess = { output ->
                val detected = PaddleLangJudge.judge(output.lines.joinToString("\n") { it.text })
                onSuccess(output, detected)
            },
            onFailure = onFailure
        )
    }

    /**
     * “重新识别”入口（PP-OCRv6 单引擎识别）
     */
    fun recognizeForReOcr(
        bitmap: Bitmap,
        @Suppress("UNUSED_PARAMETER") preferredLang: String,
        onSuccess: (OcrBatchOutput) -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        PpocrEngine.recognize(bitmap, onSuccess, onFailure)
    }
}
