package com.tzangzen.meishiire.parser

import java.text.Normalizer

data class FormattedPhoneResult(
    val formatted: String,
    val isUncertain: Boolean
)

object PhoneFormatter {

    private val EXTENSION_REGEX = Regex(
        """(?i)[\s,;(]*(${WB}ext(?:ension)?\.?|${WB}x${WB}|内線|内线|分机|分機)[\s:：]*(\d+)""",
        RegexOption.IGNORE_CASE
    )

    /**
     * Fix lookalike OCR/AI typos in phone numbers
     * e.g. 03-0000-0S01 -> 03-0000-0801, 0so9 -> 0809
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
                    's', 'S' -> chars[i] = '8' // 0801/0809 in phone numbers is often misread by OCR as 0S01/0so9
                    'l', 'I', '|' -> chars[i] = '1'
                }
            }
        }
        return String(chars)
    }

    fun format(raw: String): FormattedPhoneResult {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return FormattedPhoneResult("", false)

        // Fix common OCR-misread letters
        var s = fixCommonOcrPhoneTypos(trimmed)

        // Strip extension number
        s = s.replace(EXTENSION_REGEX, "").trim()

        // Normalize full-width to half-width (NFKC)
        s = Normalizer.normalize(s, Normalizer.Form.NFKC)

        // Normalize international prefix and parenthesized area code
        s = s.replace(Regex("""(?<=\+\d{1,4})\s*[-(（][0O][)）]\s*"""), "-")
        s = s.replace(Regex("""^(\+\d{1,3})\s*[-\s]*\(0\)\s*"""), "$1-")
        s = s.replace(Regex("""\s*[(（]\s*(\d+)\s*[)）]\s*"""), "-$1-")

        // Replace dots, spaces, etc. with hyphens
        s = s.replace(Regex("""(?<=\d)[\s.·]+(?=\d)"""), "-")
        s = s.replace(Regex("""-+"""), "-")
        s = s.trim('-', ' ', '(', ')', ':', '：', '.')

        // Validate (fewer than 7 digits kept as-is and marked uncertain)
        val digitsOnly = s.filter { it.isDigit() }
        if (digitsOnly.length < 7) {
            return FormattedPhoneResult(trimmed, true)
        }

        return FormattedPhoneResult(s, false)
    }
}
