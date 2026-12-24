package com.tzangzen.meishiire

import android.content.Context
import android.graphics.Bitmap
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import javax.net.ssl.SSLException

enum class GeminiErrorType {
    INVALID_API_KEY,
    QUOTA_EXCEEDED,
    NETWORK_UNAVAILABLE,
    TIMEOUT,
    SECURE_CONNECTION_FAILED,
    BLOCKED_BY_SAFETY,
    SERVER_ERROR,
    RESPONSE_PARSE_FAILED,
    UNKNOWN;

    fun getMessage(context: Context): String {
        return when (this) {
            INVALID_API_KEY -> context.getString(R.string.gemini_err_invalid_key)
            QUOTA_EXCEEDED -> context.getString(R.string.gemini_err_quota)
            NETWORK_UNAVAILABLE -> context.getString(R.string.gemini_err_network)
            TIMEOUT -> context.getString(R.string.gemini_err_timeout)
            SECURE_CONNECTION_FAILED -> context.getString(R.string.gemini_err_secure_connection)
            BLOCKED_BY_SAFETY -> context.getString(R.string.gemini_err_safety)
            SERVER_ERROR -> context.getString(R.string.gemini_err_server)
            RESPONSE_PARSE_FAILED -> context.getString(R.string.gemini_err_parse)
            UNKNOWN -> context.getString(R.string.gemini_err_unknown)
        }
    }
}

class GeminiApiException(val errorType: GeminiErrorType, val statusCode: Int = -1) : Exception("Gemini error: $errorType")

object GeminiApiClient {

    private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models"
    private const val TIMEOUT_MS = 25000

    sealed class ApiResult {
        data class Success(val jsonText: String) : ApiResult()
        data class Error(val errorType: GeminiErrorType, val statusCode: Int = -1) : ApiResult()
    }

    fun classifyHttpError(responseCode: Int, responseBody: String): GeminiErrorType {
        return when (responseCode) {
            401, 403 -> GeminiErrorType.INVALID_API_KEY
            400 -> {
                if (responseBody.contains("API_KEY_INVALID", ignoreCase = true) ||
                    responseBody.contains("API key not valid", ignoreCase = true) ||
                    (responseBody.contains("INVALID_ARGUMENT", ignoreCase = true) && responseBody.contains("key", ignoreCase = true))
                ) {
                    GeminiErrorType.INVALID_API_KEY
                } else {
                    GeminiErrorType.UNKNOWN
                }
            }
            429 -> GeminiErrorType.QUOTA_EXCEEDED
            in 500..599 -> GeminiErrorType.SERVER_ERROR
            else -> GeminiErrorType.UNKNOWN
        }
    }

    fun classifyException(e: Throwable): GeminiErrorType {
        return when (e) {
            is SocketTimeoutException -> GeminiErrorType.TIMEOUT
            is UnknownHostException -> GeminiErrorType.NETWORK_UNAVAILABLE
            is SSLException -> GeminiErrorType.SECURE_CONNECTION_FAILED
            else -> GeminiErrorType.UNKNOWN
        }
    }

    internal suspend fun <T> executeCancellableRequest(
        url: URL,
        headers: Map<String, String>,
        payloadJson: JSONObject,
        timeoutMs: Int,
        block: (HttpURLConnection) -> T
    ): T = withContext(Dispatchers.IO) {
        suspendCancellableCoroutine { continuation ->
            var conn: HttpURLConnection? = null
            try {
                val connection = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = timeoutMs
                    readTimeout = timeoutMs
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    headers.forEach { (k, v) -> setRequestProperty(k, v) }
                }
                conn = connection

                continuation.invokeOnCancellation {
                    connection.disconnect()
                }

                OutputStreamWriter(connection.outputStream, "UTF-8").use { os ->
                    os.write(payloadJson.toString())
                    os.flush()
                }

                val result = block(connection)
                if (continuation.isActive) {
                    continuation.resumeWith(Result.success(result))
                }
            } catch (e: Throwable) {
                if (!continuation.isActive) {
                    return@suspendCancellableCoroutine
                }
                continuation.resumeWith(Result.failure(e))
            } finally {
                conn?.disconnect()
            }
        }
    }

    suspend fun testConnection(apiKey: String, model: String = AppPreferences.DEFAULT_GEMINI_MODEL): Result<Boolean> {
        val endpoint = "$BASE_URL/$model:generateContent"
        val url = URL(endpoint)
        val minimalPayload = JSONObject().apply {
            val contents = JSONArray().apply {
                put(JSONObject().apply {
                    val parts = JSONArray().apply {
                        put(JSONObject().put("text", "ping"))
                    }
                    put("parts", parts)
                })
            }
            put("contents", contents)
        }

        return try {
            executeCancellableRequest(url, mapOf("x-goog-api-key" to apiKey), minimalPayload, 12000) { conn ->
                val responseCode = conn.responseCode
                if (responseCode in 200..299) {
                    Result.success(true)
                } else {
                    val errorStream = conn.errorStream ?: conn.inputStream
                    val errorBody = errorStream?.bufferedReader()?.use { it.readText() } ?: ""
                    val errType = classifyHttpError(responseCode, errorBody)
                    Result.failure(GeminiApiException(errType, responseCode))
                }
            }
        } catch (e: Throwable) {
            val errType = classifyException(e)
            Result.failure(GeminiApiException(errType))
        }
    }

    fun buildPayloadJson(
        systemInstruction: String,
        userPrompt: String,
        base64Image: String
    ): JSONObject {
        return JSONObject().apply {
            if (systemInstruction.isNotBlank()) {
                put("system_instruction", JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().put("text", systemInstruction))
                    })
                })
            }

            val contents = JSONArray().apply {
                put(JSONObject().apply {
                    val parts = JSONArray().apply {
                        put(JSONObject().apply {
                            put("inline_data", JSONObject().apply {
                                put("mime_type", "image/jpeg")
                                put("data", base64Image)
                            })
                        })
                        put(JSONObject().put("text", userPrompt))
                    }
                    put("parts", parts)
                })
            }
            put("contents", contents)

            put("generationConfig", JSONObject().apply {
                put("response_mime_type", "application/json")
            })
        }
    }

    suspend fun generateContentWithImage(
        apiKey: String,
        bitmap: Bitmap,
        systemInstruction: String,
        userPrompt: String,
        model: String = AppPreferences.DEFAULT_GEMINI_MODEL
    ): ApiResult {
        val endpoint = "$BASE_URL/$model:generateContent"
        val url = URL(endpoint)
        val base64Image = bitmapToBase64(bitmap)
        val payload = buildPayloadJson(systemInstruction, userPrompt, base64Image)

        return try {
            executeCancellableRequest(url, mapOf("x-goog-api-key" to apiKey), payload, TIMEOUT_MS) { conn ->
                val responseCode = conn.responseCode
                val stream = if (responseCode in 200..299) conn.inputStream else conn.errorStream
                val responseText = stream?.bufferedReader()?.use { it.readText() } ?: ""

                if (responseCode in 200..299) {
                    val extractedText = extractCandidateText(responseText)
                    if (extractedText != null) {
                        ApiResult.Success(extractedText)
                    } else {
                        if (isBlockedBySafety(responseText)) {
                            ApiResult.Error(GeminiErrorType.BLOCKED_BY_SAFETY, responseCode)
                        } else {
                            ApiResult.Error(GeminiErrorType.RESPONSE_PARSE_FAILED, responseCode)
                        }
                    }
                } else {
                    val errType = classifyHttpError(responseCode, responseText)
                    ApiResult.Error(errType, responseCode)
                }
            }
        } catch (e: Throwable) {
            val errType = classifyException(e)
            ApiResult.Error(errType)
        }
    }

    fun isBlockedBySafety(responseJson: String): Boolean {
        return try {
            val root = JSONObject(responseJson)
            val promptFeedback = root.optJSONObject("promptFeedback")
            if (promptFeedback?.optString("blockReason")?.isNotBlank() == true) {
                return true
            }
            val candidates = root.optJSONArray("candidates")
            if (candidates != null && candidates.length() > 0) {
                val candidate = candidates.getJSONObject(0)
                val finishReason = candidate.optString("finishReason")
                if (finishReason.equals("SAFETY", ignoreCase = true) || finishReason.equals("RECITATION", ignoreCase = true)) {
                    return true
                }
            }
            false
        } catch (_: Exception) {
            false
        }
    }

    fun extractCandidateText(responseJson: String): String? {
        return try {
            val root = JSONObject(responseJson)
            val candidates = root.optJSONArray("candidates") ?: return null
            if (candidates.length() == 0) return null
            val candidate = candidates.getJSONObject(0)
            val content = candidate.optJSONObject("content") ?: return null
            val parts = content.optJSONArray("parts") ?: return null
            if (parts.length() == 0) return null
            val text = parts.getJSONObject(0).optString("text")
            if (text.isBlank()) null else text
        } catch (_: Exception) {
            null
        }
    }

    internal fun bitmapToBase64(bitmap: Bitmap): String {
        val stream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 85, stream)
        val byteArray = stream.toByteArray()
        return Base64.encodeToString(byteArray, Base64.NO_WRAP)
    }
}
