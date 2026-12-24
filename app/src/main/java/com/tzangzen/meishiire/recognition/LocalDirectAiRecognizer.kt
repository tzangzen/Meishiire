package com.tzangzen.meishiire.recognition

import com.google.mlkit.genai.prompt.GenerativeModel
import com.tzangzen.meishiire.AiDirectImageParser
import kotlinx.coroutines.CancellationException

class LocalDirectAiRecognizer(
    private val generativeModelProvider: () -> GenerativeModel?
) : Recognizer {
    override val method: RecognitionPlanner.Method = RecognitionPlanner.Method.LOCAL_DIRECT

    override suspend fun recognize(input: RecognitionInput): RecognizeOutcome {
        val model = generativeModelProvider()
            ?: return RecognizeOutcome.Failure(
                method = method,
                errorType = RecognitionErrorType.MODEL_UNAVAILABLE,
                message = "AICore model is unavailable"
            )

        if (input.bitmap == null) {
            return RecognizeOutcome.Failure(
                method = method,
                errorType = RecognitionErrorType.UNKNOWN,
                message = "Card bitmap is required for direct image recognition"
            )
        }

        val ocrText = if (input.rawText.isNotBlank()) {
            input.rawText
        } else {
            input.ocrLines.joinToString("\n") { it.text }
        }

        return try {
            val directResult = AiDirectImageParser.parseDirect(
                model = model,
                cardBitmap = input.bitmap,
                ocrText = ocrText,
                useEnglish = false,
                preferredLang = input.preferredLang
            )
            if (directResult != null) {
                RecognizeOutcome.Success(
                    method = method,
                    result = directResult.ocrResult,
                    uncertainFields = directResult.uncertainFields
                )
            } else {
                RecognizeOutcome.Failure(
                    method = method,
                    errorType = RecognitionErrorType.PARSING_FAILED,
                    message = "Direct image parsing returned null"
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            RecognizeOutcome.Failure(
                method = method,
                errorType = RecognitionErrorType.UNKNOWN,
                message = e.message
            )
        }
    }
}
