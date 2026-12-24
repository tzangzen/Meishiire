package com.tzangzen.meishiire

import android.graphics.Bitmap
import com.tzangzen.meishiire.parser.NameSanitizer
import com.tzangzen.meishiire.parser.PhoneFormatter
import org.json.JSONObject
import java.text.Normalizer
import java.util.regex.Pattern

sealed class ExternalParseResult {
    data class Success(val data: AiDirectImageParser.DirectParsedResult) : ExternalParseResult()
    data class Failure(val errorType: GeminiErrorType) : ExternalParseResult()
}

object GeminiExternalParser {

    private val EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}$")
    private val WEBSITE_PATTERN = Pattern.compile("^(https?://)?[a-zA-Z0-9.\\-]+\\.[a-zA-Z]{2,}(/.*)?$")

    private fun normalizeForCrossCheck(text: String): String {
        val nfkc = Normalizer.normalize(text, Normalizer.Form.NFKC)
        return nfkc.lowercase()
            .replace("-", "")
            .replace("ー", "")
            .replace("―", "")
            .replace(" ", "")
            .replace(" ", "")
            .replace("(", "")
            .replace(")", "")
            .replace("（", "")
            .replace("）", "")
            .trim()
    }

    suspend fun parseWithGemini(
        apiKey: String,
        cardBitmap: Bitmap,
        ocrText: String,
        useEnglish: Boolean,
        preferredLang: String = "ja",
        model: String = AppPreferences.DEFAULT_GEMINI_MODEL,
        provider: String = ExternalProviders.GEMINI,
        baseUrl: String = ""
    ): ExternalParseResult {
        val systemInstruction = if (useEnglish) {
            AiDirectImageParser.SYSTEM_INSTRUCTION_EN
        } else {
            AiDirectImageParser.SYSTEM_INSTRUCTION_ZH
        }

        val userPrompt = AiDirectImageParser.buildUserPrompt(
            ocrText = ocrText,
            useEnglish = useEnglish,
            preferredLang = preferredLang
        )

        val result = when (provider) {
            ExternalProviders.ANTHROPIC -> AnthropicClient.generateContentWithImage(
                apiKey, cardBitmap, systemInstruction, userPrompt, model
            )
            ExternalProviders.OPENAI_COMPAT -> OpenAiCompatClient.generateContentWithImage(
                apiKey, baseUrl, cardBitmap, systemInstruction, userPrompt, model
            )
            else -> GeminiApiClient.generateContentWithImage(
                apiKey = apiKey,
                bitmap = cardBitmap,
                systemInstruction = systemInstruction,
                userPrompt = userPrompt,
                model = model
            )
        }

        return when (result) {
            is GeminiApiClient.ApiResult.Success -> {
                val parsed = parseAndValidateJson(result.jsonText, ocrText, preferredLang)
                if (parsed != null) {
                    ExternalParseResult.Success(parsed)
                } else {
                    ExternalParseResult.Failure(GeminiErrorType.RESPONSE_PARSE_FAILED)
                }
            }
            is GeminiApiClient.ApiResult.Error -> {
                ExternalParseResult.Failure(result.errorType)
            }
        }
    }

    private fun parseAndValidateJson(
        jsonStr: String,
        ocrText: String,
        preferredLang: String = "ja"
    ): AiDirectImageParser.DirectParsedResult? {
        return com.tzangzen.meishiire.parser.AiOutputCorrector.parseAndCorrectJson(jsonStr, ocrText, preferredLang)
    }
}
