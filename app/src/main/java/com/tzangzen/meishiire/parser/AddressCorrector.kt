package com.tzangzen.meishiire.parser

import java.text.Normalizer

data class CorrectedAddressResult(
    val address: String,
    val isUncertain: Boolean = false,
    val uncertainFields: Set<String> = emptySet()
)

object AddressCorrector {

    private val TRUNCATE_REGEX = Regex(
        """(?i)(?:TEL|FAX|Tel|Fax|電話|ファックス|E-mail|Email|メール|URL|HP|https?://|www\.|@|〒?\d{2,4}-\d{2,4}-\d{3,4})"""
    )

    private val JAPAN_ZIP_NO_HYPHEN = Regex("""^〒\s*(\d{3})(\d{4})\b""")

    // AI 常将日本地址改写为丁目/番/号形式，按粒度从细到粗转为连字符以对齐原卡习惯
    private const val KANJI_DIGITS = "一二三四五六七八九"
    private val CHOME_KANJI_REGEX = Regex("""([一二三四五六七八九])丁目""")
    private val CHOME_BAN_GO_REGEX = Regex("""(\d+)丁目(\d+)番地?(\d+)号?(?!室)""")
    private val CHOME_BAN_REGEX = Regex("""(\d+)丁目(\d+)番地?(?!\d)""")
    private val CHOME_NUM_REGEX = Regex("""(\d+)丁目(\d+)(?!\d)""")
    private val BAN_GO_REGEX = Regex("""(\d+)番地?(\d+)号(?!室)""")

    fun chomeToHyphen(address: String): String {
        if (address.isEmpty()) return address
        val normalized = Normalizer.normalize(address, Normalizer.Form.NFKC)
        var s = CHOME_KANJI_REGEX.replace(normalized) { m ->
            "${KANJI_DIGITS.indexOf(m.groupValues[1][0]) + 1}丁目"
        }
        s = CHOME_BAN_GO_REGEX.replace(s, "$1-$2-$3")
        s = CHOME_BAN_REGEX.replace(s, "$1-$2")
        s = CHOME_NUM_REGEX.replace(s, "$1-$2")
        s = BAN_GO_REGEX.replace(s, "$1-$2")
        return if (s == normalized) address else s
    }

    fun cleanText(raw: String): String {
        var s = raw.trim { it <= ' ' || it == ' ' || it == '\u00A0' }
        val sb = StringBuilder()
        for (ch in s) {
            when (ch) {
                '\u200B', '\u200D', '\uFEFF', '\u00AD', '\u200E', '\u200F' -> {}
                else -> sb.append(ch)
            }
        }
        s = sb.toString()
        s = s.replace("`", "").replace("**", "")
        s = s.replace(Regex("""^[・•\-\s]+"""), "")
        val placeholders = setOf(
            "null", "NULL", "N/A", "n/a", "-", "--", "なし", "無し", "无", "無",
            "不明", "未知", "unknown", "Unknown", "未記載", "未记载", "(None)", "（无）"
        )
        if (placeholders.contains(s)) return ""
        s = s.replace("\r\n", " ").replace("\n", " ").replace("\r", " ")
        s = s.replace(Regex("""[ \t\u3000\u00A0]+"""), " ")
        return s.trim()
    }

    fun normalizeAddressCharacters(raw: String): String {
        val sb = StringBuilder()
        for (ch in raw) {
            when (ch) {
                in '０'..'９' -> sb.append((ch - '０' + '0'.code).toChar())
                in 'Ａ'..'Ｚ' -> sb.append((ch - 'Ａ' + 'A'.code).toChar())
                in 'ａ'..'ｚ' -> sb.append((ch - 'ａ' + 'a'.code).toChar())
                ' ' -> sb.append(' ')
                else -> sb.append(ch)
            }
        }
        val intermediate = sb.toString()
        val HYPHEN_BETWEEN_DIGITS = Regex("""(?<=\d)[－−‐‑–—―ー](?=\d)""")
        return intermediate.replace(HYPHEN_BETWEEN_DIGITS, "-")
    }

    fun correct(raw: String): CorrectedAddressResult {
        var s = cleanText(raw)
        if (s.isEmpty()) return CorrectedAddressResult("")

        val uncertain = mutableSetOf<String>()
        val match = TRUNCATE_REGEX.find(s)
        if (match != null) {
            s = s.substring(0, match.range.first).trim()
            uncertain.add("address")
        }

        s = normalizeAddressCharacters(s)

        s = s.replace(JAPAN_ZIP_NO_HYPHEN) { m ->
            "〒${m.groupValues[1]}-${m.groupValues[2]} "
        }

        s = s.replace(Regex("""^〒\s*"""), "〒")
        s = s.replace(Regex("""\s+"""), " ").trim()

        if (s.length > 200) uncertain.add("address")

        return CorrectedAddressResult(
            address = s,
            isUncertain = uncertain.isNotEmpty(),
            uncertainFields = uncertain
        )
    }
}
