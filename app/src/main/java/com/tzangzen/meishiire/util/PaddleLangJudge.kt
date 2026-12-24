package com.tzangzen.meishiire.util

import com.tzangzen.meishiire.parser.WB

object PaddleLangJudge {

    private val DROP = "亞壳專带帶廣戶户澤濱爱產电级纸设证话课輛邊鐵麴".toHashSet()

    private fun re(pattern: String, ignoreCase: Boolean = false): Regex =
        Regex(pattern, if (ignoreCase) setOf(RegexOption.IGNORE_CASE) else emptySet())

    private val JB = re("""株式会社|有限会社|(?<![公])会社|丁目|番地|[都道府県].{0,12}[市区町村郡]|代表取締役|携帯""")
    private val JC = re("""〒\s*\d{3}[-‐]?\d{4}|\+81|${WB}0[1-9]0?-\d{3,4}-\d{4}""")
    private val JD = re("""\.(co|or|ne|ac|go|ed|lg)\.jp${WB}|\.jp${WB}""", ignoreCase = true)
    private val ZB = re("""有限公司|有限责任公司|股份有限公司|公司|经理|總經理|总经理|传真|傳真|手机|手機|邮编|郵遞區號|統一編號|行動""")
    private val ZC = re("""\+86|(?<![0-9])1[3-9]\d{9}(?![0-9])|\+886|09\d{2}[-\s]?\d{3}[-\s]?\d{3}""")
    private val ZD = re("""\.com\.cn${WB}|\.cn${WB}|\.com\.tw${WB}|\.tw${WB}|\.com\.hk${WB}|\.hk${WB}""", ignoreCase = true)
    private val TW_HINT = re("""\+886|09\d{2}""")

    fun judge(text: String): String? {
        var kana = 0
        var lat = 0
        var cjk = 0
        var s = 0
        var tr = 0
        for (ch in text) {
            when (ch) {
                in '\u3040'..'\u30FF' -> {
                    kana++
                    cjk++
                }
                in '\u4E00'..'\u9FFF' -> cjk++
                in 'A'..'Z', in 'a'..'z' -> lat++
            }
            if (ch !in DROP) {
                if (ch in CardLanguageDetector.simpSet) s++
                if (ch in CardLanguageDetector.tradSet) tr++
            }
        }
        var ja = 0
        if (kana >= 2) ja++
        if (JB.containsMatchIn(text)) ja++
        if (JC.containsMatchIn(text)) ja++
        if (JD.containsMatchIn(text)) ja++

        var zh = 0
        if (s + tr >= 3) zh++
        if ("会社" !in text && ZB.containsMatchIn(text)) zh++
        if (ZC.containsMatchIn(text)) zh++
        if (ZD.containsMatchIn(text)) zh++

        return when {
            ja >= 2 && zh < 2 -> "ja"
            zh >= 2 && ja < 2 -> if (s >= tr && !TW_HINT.containsMatchIn(text)) "zh-CN" else "zh-TW"
            cjk <= 4 && lat >= 15 -> "en"
            else -> null
        }
    }
}
