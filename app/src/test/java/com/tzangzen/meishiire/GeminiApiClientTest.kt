package com.tzangzen.meishiire

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

class GeminiApiClientTest {

    @Test
    fun testBuildPayloadJsonStructure() {
        val systemInstruction = "You are a business card parser."
        val userPrompt = "Extract contact information."
        val dummyBase64 = "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg=="

        val payload = GeminiApiClient.buildPayloadJson(
            systemInstruction = systemInstruction,
            userPrompt = userPrompt,
            base64Image = dummyBase64
        )

        // 验证 system_instruction
        val sysObj = payload.getJSONObject("system_instruction")
        val sysParts = sysObj.getJSONArray("parts")
        assertEquals(systemInstruction, sysParts.getJSONObject(0).getString("text"))

        // 验证 contents
        val contents = payload.getJSONArray("contents")
        assertEquals(1, contents.length())
        val parts = contents.getJSONObject(0).getJSONArray("parts")
        assertEquals(2, parts.length())

        val imagePart = parts.getJSONObject(0).getJSONObject("inline_data")
        assertEquals("image/jpeg", imagePart.getString("mime_type"))
        assertEquals(dummyBase64, imagePart.getString("data"))

        val textPart = parts.getJSONObject(1)
        assertEquals(userPrompt, textPart.getString("text"))

        // 验证 generationConfig 强制 application/json
        val genConfig = payload.getJSONObject("generationConfig")
        assertEquals("application/json", genConfig.getString("response_mime_type"))
    }

    @Test
    fun testClassifyHttpErrors() {
        // 401 与 403
        assertEquals(GeminiErrorType.INVALID_API_KEY, GeminiApiClient.classifyHttpError(401, ""))
        assertEquals(GeminiErrorType.INVALID_API_KEY, GeminiApiClient.classifyHttpError(403, "Forbidden"))

        // 400 且包含 API Key 无效标识
        val err400InvalidKey = """{"error": {"code": 400, "message": "API_KEY_INVALID", "status": "INVALID_ARGUMENT"}}"""
        assertEquals(GeminiErrorType.INVALID_API_KEY, GeminiApiClient.classifyHttpError(400, err400InvalidKey))

        val err400KeyNotFound = """{"error": {"code": 400, "message": "API key not valid. Please pass a valid API key."}}"""
        assertEquals(GeminiErrorType.INVALID_API_KEY, GeminiApiClient.classifyHttpError(400, err400KeyNotFound))

        // 400 普通入参错误
        val err400Other = """{"error": {"code": 400, "message": "Invalid model parameter"}}"""
        assertEquals(GeminiErrorType.UNKNOWN, GeminiApiClient.classifyHttpError(400, err400Other))

        // 429 配额或限频
        assertEquals(GeminiErrorType.QUOTA_EXCEEDED, GeminiApiClient.classifyHttpError(429, "Resource exhausted"))

        // 5xx 服务端错误
        assertEquals(GeminiErrorType.SERVER_ERROR, GeminiApiClient.classifyHttpError(500, "Internal error"))
        assertEquals(GeminiErrorType.SERVER_ERROR, GeminiApiClient.classifyHttpError(503, "Service Unavailable"))

        // 其他未知错误码
        assertEquals(GeminiErrorType.UNKNOWN, GeminiApiClient.classifyHttpError(418, "I'm a teapot"))
    }

    @Test
    fun testClassifyExceptions() {
        assertEquals(GeminiErrorType.TIMEOUT, GeminiApiClient.classifyException(SocketTimeoutException("Read timed out")))
        assertEquals(GeminiErrorType.NETWORK_UNAVAILABLE, GeminiApiClient.classifyException(UnknownHostException("generativelanguage.googleapis.com")))
        // 补丁 C 验证：SSLException 严格归入 SECURE_CONNECTION_FAILED，不再误归为 BLOCKED_BY_SAFETY
        assertEquals(GeminiErrorType.SECURE_CONNECTION_FAILED, GeminiApiClient.classifyException(SSLException("SSL handshake aborted")))
        assertEquals(GeminiErrorType.UNKNOWN, GeminiApiClient.classifyException(IllegalStateException("Other error")))
    }

    @Test
    fun testExtractCandidateText_Success() {
        val jsonResponse = """
            {
                "candidates": [
                    {
                        "content": {
                            "parts": [
                                {
                                    "text": "{\"name\": \"Taro Yamada\"}"
                                }
                            ]
                        },
                        "finishReason": "STOP"
                    }
                ]
            }
        """.trimIndent()

        val text = GeminiApiClient.extractCandidateText(jsonResponse)
        assertNotNull(text)
        assertEquals("{\"name\": \"Taro Yamada\"}", text)
    }

    @Test
    fun testExtractCandidateText_EmptyOrMalformed() {
        assertNull(GeminiApiClient.extractCandidateText("{}"))
        assertNull(GeminiApiClient.extractCandidateText("""{"candidates": []}"""))
        assertNull(GeminiApiClient.extractCandidateText("not-json"))
    }

    @Test
    fun testSafetyBlockedDetection() {
        val blockedByFeedback = """
            {
                "promptFeedback": {
                    "blockReason": "SAFETY"
                }
            }
        """.trimIndent()
        assertTrue(GeminiApiClient.isBlockedBySafety(blockedByFeedback))

        val blockedByFinishReason = """
            {
                "candidates": [
                    {
                        "finishReason": "SAFETY",
                        "index": 0
                    }
                ]
            }
        """.trimIndent()
        assertTrue(GeminiApiClient.isBlockedBySafety(blockedByFinishReason))

        val normalResponse = """
            {
                "candidates": [
                    {
                        "content": {
                            "parts": [{"text": "OK"}]
                        },
                        "finishReason": "STOP"
                    }
                ]
            }
        """.trimIndent()
        assertFalse(GeminiApiClient.isBlockedBySafety(normalResponse))
    }
}
