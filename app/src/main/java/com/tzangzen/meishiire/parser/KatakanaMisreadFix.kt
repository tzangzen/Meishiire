package com.tzangzen.meishiire.parser

import com.tzangzen.meishiire.OcrResult

/**
 * Literal fixes for katakana handakuten misread as dakuten (company / department / title / address).
 * Change 「グルーブ」 to 「グループ」 only when immediately preceded by text other than 「会社」.
 */
object KatakanaMisreadFix {

    private val LITERAL_FIXES = listOf(
        "カンバニー" to "カンパニー",
        "バートナー" to "パートナー",
        "バークタワー" to "パークタワー",
        "バークスタワー" to "パークスタワー"
    )
    private val GROOVE_REGEX = Regex("グルーブ")

    fun fix(result: OcrResult): OcrResult = result.copy(
        company = fixText(result.company),
        department = fixText(result.department),
        title = fixText(result.title),
        address = fixText(result.address)
    )

    internal fun fixGroove(s: String): String {
        if ("グルーブ" !in s) return s
        return GROOVE_REGEX.replace(s) { m ->
            val i = m.range.first
            val afterText = i > 0 && s[i - 1].isLetterOrDigit()
            val afterKaisha = i >= 2 && s[i - 2] == '会' && s[i - 1] == '社'
            if (afterText && !afterKaisha) "グループ" else m.value
        }
    }

    private fun fixText(s: String): String {
        if (s.isEmpty()) return s
        var out = s
        for ((from, to) in LITERAL_FIXES) {
            if (from in out) out = out.replace(from, to)
        }
        return fixGroove(out)
    }
}
