package com.tzangzen.meishiire.util

object OcrKanaFix {

    private fun isKanji(c: Char): Boolean = c in '\u4E00'..'\u9FFF'

    private fun isKatakana(c: Char): Boolean = c in '\u30A0'..'\u30FF'

    private fun isKatakanaNoDot(c: Char): Boolean = isKatakana(c) && c != '・'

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
        // 5–8. 口/卜/八/力：前后都是片假名（不含 ・，可含 ー）→ ロ/ト/ハ/カ
        for (idx in 1 until n - 1) {
            if (isKatakanaNoDot(chars[idx - 1]) && isKatakanaNoDot(chars[idx + 1])) {
                chars[idx] = when (chars[idx]) {
                    '口' -> 'ロ'
                    '卜' -> 'ト'
                    '八' -> 'ハ'
                    '力' -> 'カ'
                    else -> chars[idx]
                }
            }
        }
        // 9. 一：前一字符是片假名（ァ..ヶ），且后一字符不是数字/番/丁 → ー
        for (idx in 1 until n - 1) {
            if (chars[idx] == '一' &&
                chars[idx - 1] in 'ァ'..'ヶ' &&
                !chars[idx + 1].isDigit() &&
                chars[idx + 1] != '番' &&
                chars[idx + 1] != '丁'
            ) {
                chars[idx] = 'ー'
            }
        }
        // 10. エ：前后都是汉字 → 工
        for (idx in 1 until n - 1) {
            if (chars[idx] == 'エ' && isKanji(chars[idx - 1]) && isKanji(chars[idx + 1])) {
                chars[idx] = '工'
            }
        }
        return String(chars)
    }
}
