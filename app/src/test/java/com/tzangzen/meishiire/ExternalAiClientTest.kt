package com.tzangzen.meishiire

import com.tzangzen.meishiire.GeminiApiClient.ApiResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExternalAiClientTest {

    @Test
    fun testAnthropicPayloadAndHeaders() {
        val headers = AnthropicClient.headers("sk-ant-test")
        assertEquals("sk-ant-test", headers["x-api-key"])
        assertEquals("2026-10-21", headers["anthropic-version"])

        val haiku = AnthropicClient.buildPayloadJson(AnthropicClient.DEFAULT_MODEL, "sys", "usr", "imgB64")
        assertEquals("claude-haiku-5-5", haiku.getString("model"))
        assertEquals(8192, haiku.getInt("max_tokens"))
        assertEquals("sys", haiku.getString("system"))
        assertEquals("disabled", haiku.getJSONObject("thinking").getString("type"))
        val content = haiku.getJSONArray("messages").getJSONObject(0).getJSONArray("content")
        assertEquals("image", content.getJSONObject(0).getString("type"))
        val src = content.getJSONObject(0).getJSONObject("source")
        assertEquals("base64", src.getString("type"))
        assertEquals("image/jpeg", src.getString("media_type"))
        assertEquals("imgB64", src.getString("data"))
        assertEquals("text", content.getJSONObject(1).getString("type"))
        assertEquals("usr", content.getJSONObject(1).getString("text"))
        listOf("temperature", "top_p", "top_k").forEach { assertFalse(haiku.has(it)) }

        val custom = AnthropicClient.buildPayloadJson("claude-sonnet-5-5", "", "usr", "imgB64")
        assertTrue(custom.has("system"))
        assertFalse(custom.has("thinking"))
    }

    @Test
    fun testAnthropicParseResponse() {
        val ok = """{"stop_reason":"end_turn","content":[{"type":"thinking","thinking":"..."},{"type":"text","text":"{\"a\":"},{"type":"text","text":"1}"}]}"""
        assertEquals(ApiResult.Success("""{"a":1}"""), AnthropicClient.parseResponse(ok))

        val maxTok = """{"stop_reason":"max_tokens","content":[{"type":"text","text":"{}"}]}"""
        assertEquals(ApiResult.Error(GeminiErrorType.RESPONSE_PARSE_FAILED), AnthropicClient.parseResponse(maxTok))

        val refusal = """{"stop_reason":"refusal","content":[]}"""
        assertEquals(ApiResult.Error(GeminiErrorType.BLOCKED_BY_SAFETY), AnthropicClient.parseResponse(refusal))

        val refusalDetails = """{"stop_reason":null,"stop_details":{"type":"refusal"},"content":[]}"""
        assertEquals(ApiResult.Error(GeminiErrorType.BLOCKED_BY_SAFETY), AnthropicClient.parseResponse(refusalDetails))

        val onlyThinking = """{"stop_reason":"end_turn","content":[{"type":"thinking","thinking":"hmm"},{"type":"text","text":null}]}"""
        assertEquals(ApiResult.Error(GeminiErrorType.RESPONSE_PARSE_FAILED), AnthropicClient.parseResponse(onlyThinking))

        assertEquals(ApiResult.Error(GeminiErrorType.RESPONSE_PARSE_FAILED), AnthropicClient.parseResponse("not-json"))
    }

    @Test
    fun testOpenAiPayloadAndHeaders() {
        assertEquals("Bearer sk-openai", OpenAiCompatClient.headers("sk-openai")["Authorization"])

        val luna = OpenAiCompatClient.buildPayloadJson(OpenAiCompatClient.DEFAULT_MODEL, "sys", "usr", "imgB64")
        assertEquals("gpt-6-luna", luna.getString("model"))
        assertEquals("none", luna.getString("reasoning_effort"))
        val msgs = luna.getJSONArray("messages")
        assertEquals("system", msgs.getJSONObject(0).getString("role"))
        assertEquals("sys", msgs.getJSONObject(0).getString("content"))
        val userContent = msgs.getJSONObject(1).getJSONArray("content")
        assertEquals("text", userContent.getJSONObject(0).getString("type"))
        assertEquals("usr", userContent.getJSONObject(0).getString("text"))
        val imgUrl = userContent.getJSONObject(1).getJSONObject("image_url").getString("url")
        assertTrue(imgUrl.startsWith("data:image/jpeg;base64,"))
        listOf("response_format", "max_completion_tokens", "max_tokens", "temperature").forEach { assertFalse(luna.has(it)) }

        val mini = OpenAiCompatClient.buildPayloadJson("gpt-5.4-mini", "", "usr", "imgB64")
        assertEquals("", mini.getJSONArray("messages").getJSONObject(0).getString("content"))
        assertFalse(mini.has("reasoning_effort"))
    }

    @Test
    fun testOpenAiParseResponse() {
        val ok = """{"choices":[{"finish_reason":"stop","message":{"content":"{\"name\":\"Taro\"}"}}]}"""
        assertEquals(ApiResult.Success("""{"name":"Taro"}"""), OpenAiCompatClient.parseResponse(ok))

        val nullContent = """{"choices":[{"finish_reason":"stop","message":{"content":null}}]}"""
        assertEquals(ApiResult.Error(GeminiErrorType.RESPONSE_PARSE_FAILED), OpenAiCompatClient.parseResponse(nullContent))

        val length = """{"choices":[{"finish_reason":"length","message":{"content":"{}"}}]}"""
        assertEquals(ApiResult.Error(GeminiErrorType.RESPONSE_PARSE_FAILED), OpenAiCompatClient.parseResponse(length))

        val filtered = """{"choices":[{"finish_reason":"content_filter","message":{"content":""}}]}"""
        assertEquals(ApiResult.Error(GeminiErrorType.BLOCKED_BY_SAFETY), OpenAiCompatClient.parseResponse(filtered))
    }

    @Test
    fun testOpenAiEndpoint() {
        assertEquals("https://api.openai.com/v1/chat/completions", OpenAiCompatClient.endpoint("https://api.openai.com/v1/"))
        assertNull(OpenAiCompatClient.endpoint("http://api.openai.com/v1"))
        assertNull(OpenAiCompatClient.endpoint(""))
    }
}
