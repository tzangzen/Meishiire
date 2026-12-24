package com.tzangzen.meishiire.recognition

import com.tzangzen.meishiire.OcrParser
import com.tzangzen.meishiire.parser.KatakanaMisreadFix
import com.tzangzen.meishiire.parser.OcrVoteMerge

class RulesRecognizer : Recognizer {
    override val method: RecognitionPlanner.Method = RecognitionPlanner.Method.RULES

    override suspend fun recognize(input: RecognitionInput): RecognizeOutcome {
        return try {
            val ocrResult = if (input.ocrLines.isNotEmpty()) {
                val base = OcrParser.parse(input.ocrLines, input.preferredLang)
                val nonEmptyVariants = input.variantOcrLines.filter { it.isNotEmpty() }
                if (nonEmptyVariants.isNotEmpty()) {
                    val variantResults = nonEmptyVariants.map { OcrParser.parse(it, input.preferredLang) }
                    OcrVoteMerge.vote(listOf(base) + variantResults)
                } else {
                    base
                }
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
