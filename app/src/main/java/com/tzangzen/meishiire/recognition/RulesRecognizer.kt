package com.tzangzen.meishiire.recognition

import com.tzangzen.meishiire.OcrParser
import com.tzangzen.meishiire.parser.KatakanaMisreadFix

class RulesRecognizer : Recognizer {
    override val method: RecognitionPlanner.Method = RecognitionPlanner.Method.RULES

    override suspend fun recognize(input: RecognitionInput): RecognizeOutcome {
        return try {
            val ocrResult = if (input.ocrLines.isNotEmpty()) {
                OcrParser.parse(input.ocrLines, input.preferredLang)
            } else {
                OcrParser.parse(input.rawText, input.preferredLang)
            }
            RecognizeOutcome.Success(
                method = method,
                result = KatakanaMisreadFix.fix(ocrResult),
                uncertainFields = emptySet()
            )
        } catch (e: Exception) {
            RecognizeOutcome.Failure(
                method = method,
                errorType = RecognitionErrorType.PARSING_FAILED,
                message = e.message
            )
        }
    }
}
