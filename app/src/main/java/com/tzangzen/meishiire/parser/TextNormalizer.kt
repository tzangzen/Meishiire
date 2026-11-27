package com.tzangzen.meishiire.parser

object TextNormalizer {

    fun normalize(input: String): String {
        if (input.isEmpty()) return ""
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when {
                ch == '\u200B' || ch == '\u200C' || ch == '\u200D' || ch == '\uFEFF' -> continue
                ch == '\u3000' || ch == '\u00A0' -> sb.append(' ')
                ch in '０'..'９' -> sb.append((ch.code - 0xFEE0).toChar())
                ch in 'Ａ'..'Ｚ' -> sb.append((ch.code - 0xFEE0).toChar())
                ch in 'ａ'..'ｚ' -> sb.append((ch.code - 0xFEE0).toChar())
                ch == '＋' -> sb.append('+')
                ch == '（' -> sb.append('(')
                ch == '）' -> sb.append(')')
                ch == '＠' -> sb.append('@')
                ch == '．' -> sb.append('.')
                ch == '：' -> sb.append(':')
                ch == '，' -> sb.append(',')
                ch == '－' || ch == '‐' || ch == '‑' || ch == '–' || ch == '—' || ch == '−' || ch == '―' || ch == 'ｰ' -> sb.append('-')
                else -> sb.append(ch)
            }
        }
        var res = sb.toString()
        res = res.replace(Regex("""(?<=\d)ー(?=\d)"""), "-")
        res = fixOcrDigitConfusions(res)
        res = res.replace(Regex("""\s+"""), " ").trim()
        return res
    }

    private fun fixOcrDigitConfusions(text: String): String {
        val chars = text.toCharArray()
        for (i in chars.indices) {
            val c = chars[i]
            if (c == 'O' || c == 'o' || c == 'l' || c == 'I') {
                val prevIsDigitOrHyphen = i > 0 && (chars[i - 1].isDigit() || (chars[i - 1] == '-' && i > 1 && chars[i - 2].isDigit()))
                val nextIsDigitOrHyphen = i + 1 < chars.size && (chars[i + 1].isDigit() || (chars[i + 1] == '-' && i + 2 < chars.size && chars[i + 2].isDigit()))
                if (prevIsDigitOrHyphen && nextIsDigitOrHyphen) {
                    chars[i] = if (c == 'O' || c == 'o') '0' else '1'
                }
            }
        }
        return String(chars)
    }

    fun isNoiseLine(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return true
        if (trimmed.length <= 2 && trimmed.none { it.isLetterOrDigit() || isCjkOrKana(it) }) {
            return true
        }
        return false
    }

    fun isHan(c: Char): Boolean = Character.UnicodeScript.of(c.code) == Character.UnicodeScript.HAN
    fun isHiragana(c: Char): Boolean = Character.UnicodeScript.of(c.code) == Character.UnicodeScript.HIRAGANA
    fun isKatakana(c: Char): Boolean = Character.UnicodeScript.of(c.code) == Character.UnicodeScript.KATAKANA
    fun isCjkOrKana(c: Char): Boolean = isHan(c) || isHiragana(c) || isKatakana(c)
}
