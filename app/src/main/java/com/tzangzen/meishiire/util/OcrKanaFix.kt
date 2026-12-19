package com.tzangzen.meishiire.util

object OcrKanaFix {

    private fun isKanji(c: Char): Boolean = c in '\u4E00'..'\u9FFF'

    private fun isKatakana(c: Char): Boolean = c in '\u30A0'..'\u30FF'

    private fun isAsciiLetter(c: Char): Boolean = c in 'a'..'z' || c in 'A'..'Z'

    fun fixLine(text: String): String {
        if (text.isEmpty()) return text
        val chars = text.toCharArray()
        val n = chars.size
        // 1. カ：前后都是汉字 → 力
        for (i in 1 until n - 1) {
            if (chars[i] == 'カ' && isKanji(chars[i - 1]) && isKanji(chars[i + 1])) {
                chars[i] = '力'
            }
        }
        // 2. ニ：前后都是汉字 → 二
        for (i in 1 until n - 1) {
            if (chars[i] == 'ニ' && isKanji(chars[i - 1]) && isKanji(chars[i + 1])) {
                chars[i] = '二'
            }
        }
        // 3. 夕：前一字符是片假名（含 ー）→ タ
        for (i in 1 until n) {
            if (chars[i] == '夕' && isKatakana(chars[i - 1])) {
                chars[i] = 'タ'
            }
        }
        // 4. loT（前后不是字母）→ IoT
        var i = 0
        while (i <= n - 3) {
            if (chars[i] == 'l' && chars[i + 1] == 'o' && chars[i + 2] == 'T' &&
                (i == 0 || !isAsciiLetter(chars[i - 1])) &&
                (i + 3 == n || !isAsciiLetter(chars[i + 3]))
            ) {
                chars[i] = 'I'
                i += 3
            } else {
                i++
            }
        }
        return String(chars)
    }
}
