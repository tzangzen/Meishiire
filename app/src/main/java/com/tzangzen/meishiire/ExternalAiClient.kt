package com.tzangzen.meishiire

import android.graphics.Bitmap
import com.tzangzen.meishiire.GeminiApiClient.ApiResult
import org.json.JSONArray
import org.json.JSONObject
import java.net.URL

private const val TIMEOUT_MS = 25000
private const val TEST_TIMEOUT_MS = 12000

private fun JSONObject.nonNullString(key: String): String? = if (isNull(key)) null else optString(key)

private fun pingPayload(model: String) = JSONObject().apply {
    put("model", model)
    put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", "ping")))
}

private suspend fun post(
    endpoint: String, headers: Map<String, String>, payload: JSONObject, timeoutMs: Int, parse: (String) -> ApiResult
): ApiResult = try {
    GeminiApiClient.executeCancellableRequest(URL(endpoint), headers, payload, timeoutMs) { conn ->
        val code = conn.responseCode
        if (code in 200..299) parse(conn.inputStream?.bufferedReader()?.use { it.readText() } ?: "")
        else ApiResult.Error(GeminiApiClient.classifyHttpError(code, conn.errorStream?.bufferedReader()?.use { it.readText() } ?: ""), code)
    }
} catch (e: Throwable) {
    ApiResult.Error(GeminiApiClient.classifyException(e))
}

private suspend fun postForTest(endpoint: String, headers: Map<String, String>, payload: JSONObject): Result<Boolean> =
    when (val res = post(endpoint, headers, payload, TEST_TIMEOUT_MS) { ApiResult.Success("") }) {
        is ApiResult.Success -> Result.success(true)
        is ApiResult.Error -> Result.failure(GeminiApiException(res.errorType, res.statusCode))
    }

object AnthropicClient {
    const val ENDPOINT = "https://api.anthropic.com/v1/messages"
    const val API_VERSION = "2026-10-21"
    const val DEFAULT_MODEL = "claude-haiku-5-5"
    const val MAX_TOKENS = 8192

    fun headers(apiKey: String): Map<String, String> = mapOf("x-api-key" to apiKey, "anthropic-version" to API_VERSION)

    fun buildPayloadJson(model: String, systemInstruction: String, userPrompt: String, base64Image: String): JSONObject =
        JSONObject().apply {
            put("model", model)
            put("max_tokens", MAX_TOKENS)
            put("system", systemInstruction)
            val source = JSONObject().put("type", "base64").put("media_type", "image/jpeg").put("data", base64Image)
            val content = JSONArray()
                .put(JSONObject().put("type", "image").put("source", source))
                .put(JSONObject().put("type", "text").put("text", userPrompt))
            put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", content)))
            if (model == DEFAULT_MODEL) put("thinking", JSONObject().put("type", "disabled"))
        }

    fun parseResponse(body: String): ApiResult = try {
        val root = JSONObject(body)
        val stopReason = root.nonNullString("stop_reason")
        val stopDetailsType = root.optJSONObject("stop_details")?.nonNullString("type")
        val content = root.optJSONArray("content")
        when {
            stopReason == "refusal" || stopDetailsType == "refusal" -> ApiResult.Error(GeminiErrorType.BLOCKED_BY_SAFETY)
            stopReason == "max_tokens" || content == null -> ApiResult.Error(GeminiErrorType.RESPONSE_PARSE_FAILED)
            else -> {
                val sb = StringBuilder()
                for (i in 0 until content.length()) {
                    val block = content.optJSONObject(i) ?: continue
                    if (block.nonNullString("type") == "text") block.nonNullString("text")?.let(sb::append)
                }
                val text = sb.toString()
                if (text.isBlank()) ApiResult.Error(GeminiErrorType.RESPONSE_PARSE_FAILED) else ApiResult.Success(text)
            }
        }
    } catch (_: Exception) {
        ApiResult.Error(GeminiErrorType.RESPONSE_PARSE_FAILED)
    }

    suspend fun generateContentWithImage(
        apiKey: String, bitmap: Bitmap, systemInstruction: String, userPrompt: String, model: String = DEFAULT_MODEL
    ): ApiResult = post(
        ENDPOINT, headers(apiKey),
        buildPayloadJson(model, systemInstruction, userPrompt, GeminiApiClient.bitmapToBase64(bitmap)),
        TIMEOUT_MS, ::parseResponse
    )

    suspend fun testConnection(apiKey: String, model: String = DEFAULT_MODEL): Result<Boolean> {
        val payload = pingPayload(model).put("max_tokens", 16)
        if (model == DEFAULT_MODEL) payload.put("thinking", JSONObject().put("type", "disabled"))
        return postForTest(ENDPOINT, headers(apiKey), payload)
    }
}

object OpenAiCompatClient {
    const val DEFAULT_MODEL = "gpt-6-luna"

    fun endpoint(baseUrl: String): String? =
        ExternalProviders.normalizeHttpsBaseUrl(baseUrl)?.let { "$it/chat/completions" }

    fun headers(apiKey: String): Map<String, String> = mapOf("Authorization" to "Bearer $apiKey")

    fun buildPayloadJson(model: String, systemInstruction: String, userPrompt: String, base64Image: String): JSONObject =
        JSONObject().apply {
            put("model", model)
            val imageUrl = JSONObject().put("url", "data:image/jpeg;base64,$base64Image")
            val userContent = JSONArray()
                .put(JSONObject().put("type", "text").put("text", userPrompt))
                .put(JSONObject().put("type", "image_url").put("image_url", imageUrl))
            val messages = JSONArray()
                .put(JSONObject().put("role", "system").put("content", systemInstruction))
                .put(JSONObject().put("role", "user").put("content", userContent))
            put("messages", messages)
            if (model == DEFAULT_MODEL) put("reasoning_effort", "none")
        }

    fun parseResponse(body: String): ApiResult = try {
        val choice = JSONObject(body).optJSONArray("choices")?.optJSONObject(0)
        val finishReason = choice?.nonNullString("finish_reason")
        when {
            choice == null || finishReason == "length" -> ApiResult.Error(GeminiErrorType.RESPONSE_PARSE_FAILED)
            finishReason == "content_filter" -> ApiResult.Error(GeminiErrorType.BLOCKED_BY_SAFETY)
            else -> {
                val content = choice.optJSONObject("message")?.nonNullString("content")
                if (content.isNullOrBlank()) ApiResult.Error(GeminiErrorType.RESPONSE_PARSE_FAILED)
                else ApiResult.Success(content)
            }
        }
    } catch (_: Exception) {
        ApiResult.Error(GeminiErrorType.RESPONSE_PARSE_FAILED)
    }

    suspend fun generateContentWithImage(
        apiKey: String, baseUrl: String, bitmap: Bitmap, systemInstruction: String,
        userPrompt: String, model: String = DEFAULT_MODEL
    ): ApiResult = endpoint(baseUrl)?.let { url ->
        val payload = buildPayloadJson(model, systemInstruction, userPrompt, GeminiApiClient.bitmapToBase64(bitmap))
        post(url, headers(apiKey), payload, TIMEOUT_MS, ::parseResponse)
    } ?: ApiResult.Error(GeminiErrorType.UNKNOWN)

    suspend fun testConnection(apiKey: String, baseUrl: String, model: String = DEFAULT_MODEL): Result<Boolean> {
        val url = endpoint(baseUrl) ?: return Result.failure(GeminiApiException(GeminiErrorType.UNKNOWN))
        val payload = pingPayload(model)
        if (model == DEFAULT_MODEL) payload.put("reasoning_effort", "none")
        return postForTest(url, headers(apiKey), payload)
    }
}
