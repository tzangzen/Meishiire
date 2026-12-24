package com.tzangzen.meishiire.recognition

import android.graphics.Bitmap
import com.tzangzen.meishiire.OcrLine
import com.tzangzen.meishiire.OcrResult

data class RecognitionInput(
    val bitmap: Bitmap? = null,
    val ocrLines: List<OcrLine> = emptyList(),
    val rawText: String = "",
    val preferredLang: String = "ja",
    val variantOcrLines: List<List<OcrLine>> = emptyList()
)

enum class RecognitionErrorType {
    TIMEOUT,
    NETWORK_ERROR,
    API_KEY_INVALID,
    QUOTA_EXCEEDED,
    MODEL_UNAVAILABLE,
    PARSING_FAILED,
    CANCELLED,
    UNKNOWN
}

sealed class RecognizeOutcome {
    data class Success(
        val method: RecognitionPlanner.Method,
        val result: OcrResult,
        val uncertainFields: Set<String> = emptySet()
    ) : RecognizeOutcome()

    data class Failure(
        val method: RecognitionPlanner.Method,
        val errorType: RecognitionErrorType,
        val message: String? = null
    ) : RecognizeOutcome()
}

interface Recognizer {
    val method: RecognitionPlanner.Method
    val logLabel: String? get() = null
    suspend fun recognize(input: RecognitionInput): RecognizeOutcome
}
