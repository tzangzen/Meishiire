package com.tzangzen.meishiire.debug

import android.graphics.Bitmap
import com.google.mlkit.genai.prompt.GenerativeModel
import com.google.mlkit.genai.prompt.ImagePart
import com.google.mlkit.genai.prompt.SystemInstruction
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import com.tzangzen.meishiire.AiDirectImageParser
import com.tzangzen.meishiire.OcrResult
import com.tzangzen.meishiire.parser.AiOutputCorrector
import kotlinx.coroutines.CancellationException

object DebugDirectParser {

    data class Outcome(val result: OcrResult?, val raw: String?, val ocrText: String)

    suspend fun parse(model: GenerativeModel, bitmap: Bitmap, ocrText: String, systemText: String, preferredLang: String): Outcome {
        val userPrompt = AiDirectImageParser.buildUserPrompt(ocrText, false, preferredLang)
        var raw: String? = null
        try {
            val req = generateContentRequest(SystemInstruction(systemText), ImagePart(bitmap), TextPart(userPrompt)) {}
            raw = model.generateContent(req).candidates.firstOrNull()?.text
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            try {
                val fallbackReq = generateContentRequest(ImagePart(bitmap), TextPart("$systemText\n\n$userPrompt")) {}
                raw = model.generateContent(fallbackReq).candidates.firstOrNull()?.text
            } catch (e2: CancellationException) {
                throw e2
            } catch (_: Exception) {
                // Text-only fallback (lower quality than image); used only for cards that would otherwise fail
                if (ocrText.isBlank()) return Outcome(null, null, ocrText)
                try {
                    val textOnlyReq = generateContentRequest(TextPart("$systemText\n\n$userPrompt")) {}
                    raw = model.generateContent(textOnlyReq).candidates.firstOrNull()?.text
                } catch (e3: CancellationException) {
                    throw e3
                } catch (_: Exception) {
                    return Outcome(null, null, ocrText)
                }
            }
        }
        if (raw.isNullOrBlank()) return Outcome(null, raw, ocrText)
        val json = stripJson(raw) ?: return Outcome(null, raw, ocrText)
        val result = AiOutputCorrector.parseAndCorrectJson(json, ocrText, preferredLang)?.ocrResult
        return Outcome(result, raw, ocrText)
    }

    fun stripJson(input: String): String? {
        var text = input.trim()
        text = text.replace(Regex("(?i)```json"), "")
        text = text.replace("```", "").trim()
        val startIdx = text.indexOf('{')
        val endIdx = text.lastIndexOf('}')
        if (startIdx == -1 || endIdx == -1 || endIdx <= startIdx) return null
        return text.substring(startIdx, endIdx + 1)
    }

    fun oneLine(s: String?): String =
        s?.replace("\r", "")?.replace("\n", "⏎")?.replace("\t", " ").orEmpty()

    fun resolveSystemText(variant: String, assetLoader: () -> String): String? = when (variant) {
        "default" -> AiDirectImageParser.SYSTEM_INSTRUCTION_ZH
        "local_zh", "dept_b", "dept_c", "dept_d", "local_v2", "dept_e" -> assetLoader()
        else -> null
    }
}
