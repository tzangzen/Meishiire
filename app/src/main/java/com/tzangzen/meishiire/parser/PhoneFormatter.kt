package com.tzangzen.meishiire.parser

import java.text.Normalizer

data class FormattedPhoneResult(
    val formatted: String,
    val isUncertain: Boolean
)

object PhoneFormatter {

    private val EXTENSION_REGEX = Regex(
        """(?i)[\s,;(]*(\bext(?:ension)?\.?|\bx\b|内線|内线|分机|分機)[\s:：]*(\d+)""",
        RegexOption.IGNORE_CASE
    )

    /**
     * 对 OCR / AI 输出中的形似混淆字符进行纠正
     * 如：03-6367-0S01 -> 03-6367-0801, 0so9 -> 0809
     */
    private fun fixCommonOcrPhoneTypos(input: String): String {
        val chars = input.toCharArray()
        for (i in chars.indices) {
            val c = chars[i]
            val prevIsDigit = (i > 0 && chars[i - 1].isDigit())
            val nextIsDigit = (i < chars.size - 1 && chars[i + 1].isDigit())

            if (prevIsDigit || nextIsDigit) {
                when (c) {
                    'o', 'O' -> chars[i] = '0'
                    's', 'S' -> chars[i] = '8' // 电话号码中 0801/0809 常见被 OCR 误识为 0S01/0so9
                    'l', 'I', '|' -> chars[i] = '1'
                }
            }
        }
        return String(chars)
    }

    fun format(raw: String): FormattedPhoneResult {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return FormattedPhoneResult("", false)

        // 纠正常见 OCR 误识字母
        var s = fixCommonOcrPhoneTypos(trimmed)

        // 剥离分机号
        s = s.replace(EXTENSION_REGEX, "").trim()

        // 统一全角转半角 (NFKC)
        s = Normalizer.normalize(s, Normalizer.Form.NFKC)

        // 规范化国际前缀与带括号区号
        s = s.replace(Regex("""(?<=\+\d{1,4})\s*[-(（][0O][)）]\s*"""), "-")
        s = s.replace(Regex("""^(\+\d{1,3})\s*[-\s]*\(0\)\s*"""), "$1-")
        s = s.replace(Regex("""\s*[(（]\s*(\d+)\s*[)）]\s*"""), "-$1-")

        // 将点号、空格等替换为连字符
        s = s.replace(Regex("""(?<=\d)[\s.·]+(?=\d)"""), "-")
        s = s.replace(Regex("""-+"""), "-")
        s = s.trim('-', ' ', '(', ')', ':', '：', '.')

        // 验证有效性（低于 7 位数字视为异常号码，保持原值并标为 uncertain）
        val digitsOnly = s.filter { it.isDigit() }
        if (digitsOnly.length < 7) {
            return FormattedPhoneResult(trimmed, true)
        }

        return FormattedPhoneResult(s, false)
    }
}
