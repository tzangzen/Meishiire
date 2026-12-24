package com.tzangzen.meishiire.recognition

import android.content.Context
import com.tzangzen.meishiire.AnthropicClient
import com.tzangzen.meishiire.AppPreferences
import com.tzangzen.meishiire.ExternalParseResult
import com.tzangzen.meishiire.ExternalProviders
import com.tzangzen.meishiire.GeminiErrorType
import com.tzangzen.meishiire.GeminiExternalParser
import com.tzangzen.meishiire.OpenAiCompatClient
import com.tzangzen.meishiire.util.KeystoreManager
import kotlinx.coroutines.CancellationException

class ExternalGeminiRecognizer(
    private val context: Context
) : Recognizer {
    override val method: RecognitionPlanner.Method = RecognitionPlanner.Method.EXTERNAL

    override val logLabel: String?
        get() {
            val provider = AppPreferences.getExternalProvider(context) ?: return null
            return "$provider/${resolveModelId(provider)}"
        }

    private fun resolveModelId(provider: String): String = when (provider) {
        ExternalProviders.ANTHROPIC ->
            AppPreferences.getProviderModel(context, ExternalProviders.ANTHROPIC) ?: AnthropicClient.DEFAULT_MODEL
        ExternalProviders.OPENAI_COMPAT ->
            AppPreferences.getProviderModel(context, ExternalProviders.OPENAI_COMPAT) ?: OpenAiCompatClient.DEFAULT_MODEL
        else ->
            AppPreferences.getGeminiModel(context) ?: AppPreferences.DEFAULT_GEMINI_MODEL
    }

    override suspend fun recognize(input: RecognitionInput): RecognizeOutcome {
        val provider = AppPreferences.getExternalProvider(context)
            ?: return RecognizeOutcome.Failure(
                method = method,
                errorType = RecognitionErrorType.MODEL_UNAVAILABLE,
                message = "No external provider enabled"
            )

        val apiKey = KeystoreManager.getDecryptedApiKey(context, provider)
        if (apiKey.isNullOrBlank()) {
            return RecognizeOutcome.Failure(
                method = method,
                errorType = RecognitionErrorType.API_KEY_INVALID,
                message = "API key missing or empty"
            )
        }

        val bitmap = input.bitmap
        if (bitmap == null) {
            return RecognizeOutcome.Failure(
                method = method,
                errorType = RecognitionErrorType.PARSING_FAILED,
                message = "Bitmap required for external Gemini recognition"
            )
        }

        val modelId = resolveModelId(provider)
        val baseUrl = if (provider == ExternalProviders.OPENAI_COMPAT) {
            if (AppPreferences.getOpenAiCompatPreset(context) == AppPreferences.OPENAI_COMPAT_PRESET_OTHER) {
                AppPreferences.getOpenAiCompatBaseUrl(context)
            } else {
                ExternalProviders.OPENAI_BASE_URL
            }
        } else {
            ""
        }
        val ocrText = if (input.rawText.isNotBlank()) {
            input.rawText
        } else {
            input.ocrLines.joinToString("\n") { it.text }
        }

        return try {
            val parseResult = GeminiExternalParser.parseWithGemini(
                apiKey = apiKey,
                cardBitmap = bitmap,
                ocrText = ocrText,
                useEnglish = false,
                preferredLang = input.preferredLang,
                model = modelId,
                provider = provider,
                baseUrl = baseUrl
            )

            when (parseResult) {
                is ExternalParseResult.Success -> {
                    RecognizeOutcome.Success(
                       method = method,
                       result = parseResult.data.ocrResult,
                       uncertainFields = parseResult.data.uncertainFields
                    )
                }
                is ExternalParseResult.Failure -> {
                    val errorType = when (parseResult.errorType) {
                        GeminiErrorType.TIMEOUT -> RecognitionErrorType.TIMEOUT
                        GeminiErrorType.NETWORK_UNAVAILABLE,
                        GeminiErrorType.SECURE_CONNECTION_FAILED,
                        GeminiErrorType.SERVER_ERROR -> RecognitionErrorType.NETWORK_ERROR
                        GeminiErrorType.INVALID_API_KEY -> RecognitionErrorType.API_KEY_INVALID
                        GeminiErrorType.QUOTA_EXCEEDED -> RecognitionErrorType.QUOTA_EXCEEDED
                        GeminiErrorType.BLOCKED_BY_SAFETY -> RecognitionErrorType.MODEL_UNAVAILABLE
                        GeminiErrorType.RESPONSE_PARSE_FAILED -> RecognitionErrorType.PARSING_FAILED
                        GeminiErrorType.UNKNOWN -> RecognitionErrorType.UNKNOWN
                    }
                    RecognizeOutcome.Failure(
                       method = method,
                        errorType = errorType,
                       message = parseResult.errorType.name
                    )
                }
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
