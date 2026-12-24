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

    private val JAPAN_ZIP_NO_HYPHEN = Regex("""^〒\s*(\d{3})(\d{4})${WB}""")

    // Convert Japanese 丁目/番/号 notation emitted by AI back to hyphenated form (finest to coarsest)
    private const val KANJI_DIGITS = "一二三四五六七八九"
    private val CHOME_KANJI_REGEX = Regex("""([一二三四五六七八九])丁目""")
    private val KANJI_CHOME_ARABIC_REGEX = Regex("""(?<![十廿])([一二三四五六七八九])丁目(?!\d+-\d+)""")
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

    fun kanjiChomeToArabic(address: String): String {
        if (address.isEmpty()) return address
        return KANJI_CHOME_ARABIC_REGEX.replace(address) { m ->
            "${KANJI_DIGITS.indexOf(m.groupValues[1][0]) + 1}丁目"
        }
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

    private const val WS = """\s\u3000\u00A0"""
    private const val DIGIT = """0-9０-９"""
    private const val PREF =
        "北海道|東京都|京都府|大阪府|神奈川県|和歌山県|鹿児島県|" +
            "青森県|岩手県|宮城県|秋田県|山形県|福島県|茨城県|栃木県|群馬県|埼玉県|千葉県|" +
            "新潟県|富山県|石川県|福井県|山梨県|長野県|岐阜県|静岡県|愛知県|三重県|滋賀県|" +
            "兵庫県|奈良県|鳥取県|島根県|岡山県|広島県|山口県|徳島県|香川県|愛媛県|高知県|" +
            "福岡県|佐賀県|長崎県|熊本県|大分県|宮崎県|沖縄県"
    private const val CITY =
        """(?:札幌|仙台|さいたま|千葉|横浜|川崎|相模原|新潟|静岡|浜松|名古屋|京都|大阪|堺|神戸|岡山|広島|北九州|福岡|熊本)市[^${DIGIT}市区]{1,4}区"""

    private val DIGIT_REGEX = Regex("""[$DIGIT]""")
    private val CUT_HEAD_REGEX = Regex(
        """^[$WS]*(?:[(【][^)】]{0,8}[)】])?[$WS]*(?:〒?[$WS]*[$DIGIT]{3}[-ー]?[$DIGIT]{4})?[$WS]*"""
    )
    private val FIRST_PREFIX_REGEX = Regex("""^(?:$PREF)?(?:$CITY)?""")
    private val CUT_PATS = listOf(
        Regex("""(?:$PREF)(?=[^$DIGIT,]{1,12}?[市区郡町村])"""),
        Regex(CITY),
        Regex("""〒[$WS]*[$DIGIT]{3}"""),
        Regex("""(?<![$DIGIT])([$DIGIT]{3})[-‐－ー―]([$DIGIT]{4})(?![$DIGIT])(?=[$WS]*[^$DIGIT])""")
    )
    private val CUT_OFFICE_TAIL_1 = Regex(
        """[,;、/$WS]*[\[【(]?[^$DIGIT,;、/【\[(\-]{0,8}(?:本社|支社|支店|営業所|事業所|事業部|準備室|オフィス)[\]】)]?[$WS]*$"""
    )
    private val CUT_TAIL_LOOP = Regex(
        """(?:[,;、/$WS【\[]*(?:[(【][^)】$DIGIT]{0,8}[)】]|[^$DIGIT,;、/\[(【\-]{0,8}(?:本社|支社|支店|営業所|事業所|事業部|準備室|オフィス)[\]】)]?|[,;、/][$WS]*〒?[$WS]*[$DIGIT]{3}-?[$DIGIT]{4}))+[$WS]*$"""
    )
    private val CUT_TRAILING_ZIP = Regex(
        """(?<=[^$DIGIT$WS-])[$WS]*〒?[$WS]*(?<![$DIGIT])[$DIGIT]{3}-?[$DIGIT]{4}[$WS]*$"""
    )
    private val CUT_LEAD_PAREN = Regex("""^[$WS]*[(【][^)】$DIGIT]{0,8}[)】][$WS]*""")

    private val HAS_LEADING_ZIP_REGEX = Regex("""^[$WS]*〒?[$WS]*[$DIGIT]{3}[-‐－ー―]?[$DIGIT]{4}""")
    private val JP_ADDR_START_REGEX = Regex("""^[$WS]*(?:$PREF|[^${DIGIT}${WS}A-Za-z]{1,6}?[市区郡])""")
    private val TRAILING_ZIP_1_REGEX = Regex("""[,$WS]*〒?[$WS]*(?<![$DIGIT])([$DIGIT]{3})[-ー]?([$DIGIT]{4})[$WS]*$""")
    private val TRAILING_ZIP_2_REGEX = Regex("""([$DIGIT]{3})[-ー]?([$DIGIT]{4})[$WS]*$""")
    private val OCR_ZIPH_REGEX = Regex("""(?<!\d)(\d{3})[-‐－ー―](\d{4})(?!\d)""")
    private val PREF_START_REGEX = Regex("""^[$WS]*($PREF)""")
    private val PHONE_PREFIX_BEFORE_ZIP_REGEX = Regex(
        """(?:(?:${WB}(?:Tel|Fax)|電話)[:. \t]*(?:\(?\d{1,3}\)?[-‐－ー― \t]*)?|\(\d{1,3}\)[ \t]*)$""",
        RegexOption.IGNORE_CASE
    )

    /** Keep only the first address when a second address is concatenated */
    fun cutSecond(address: String): String {
        if (address.isEmpty()) return address
        val head = CUT_HEAD_REGEX.find(address)?.let { it.range.last + 1 } ?: 0
        val body = address.substring(head)
        val first = FIRST_PREFIX_REGEX.find(body)?.let { it.range.last + 1 } ?: 0
        val minStart = maxOf(first, 8)

        var earliestHit: Int? = null
        for (pat in CUT_PATS) {
            for (m in pat.findAll(body)) {
                val start = m.range.first
                if (start >= minStart && DIGIT_REGEX.containsMatchIn(body.substring(0, start))) {
                    if (earliestHit == null || start < earliestHit) earliestHit = start
                }
            }
        }
        if (earliestHit == null) return address

        var kept = body.substring(0, earliestHit)
        kept = CUT_OFFICE_TAIL_1.replace(kept, "")
        kept = CUT_TAIL_LOOP.replace(kept, "")
        kept = CUT_TRAILING_ZIP.replace(kept, "")
        kept = CUT_TAIL_LOOP.replace(kept, "")
        val lead = CUT_LEAD_PAREN.replace(address.substring(0, head), "")
        return lead + kept.trimEnd(' ', ',', ';', '、', '/', '【', '[', '(')
    }

    /** Move postal code to the front; fill if missing only when OCR uniquely identifies one */
    fun fixZip(address: String, ocrText: String): String {
        if (address.isEmpty()) return address
        if (HAS_LEADING_ZIP_REGEX.containsMatchIn(address)) return address
        if (!JP_ADDR_START_REGEX.containsMatchIn(address)) return address

        val trailing = TRAILING_ZIP_1_REGEX.find(address) ?: TRAILING_ZIP_2_REGEX.find(address)
        if (trailing != null) {
            val z1 = trailing.groupValues[1]
            val z2 = trailing.groupValues[2]
            return "〒$z1-$z2 " + address.substring(0, trailing.range.first)
        }

        val normOcr = Normalizer.normalize(ocrText, Normalizer.Form.NFKC)
        var candidates = OCR_ZIPH_REGEX.findAll(normOcr)
            .map { it.groupValues[1] to it.groupValues[2] }
            .toSet()
        if (candidates.isEmpty()) return address

        // Exclude phone fragments: must not touch '-digit' or follow a phone label / (area code)
        candidates = candidates.filterTo(mutableSetOf()) { (z1, z2) ->
            Regex("""(?<![\d-])$z1[-‐－ー―]$z2(?![\d-])""").findAll(normOcr).any { m ->
                !PHONE_PREFIX_BEFORE_ZIP_REGEX.containsMatchIn(normOcr.substring(0, m.range.first))
            }
        }
        val prefMatch = PREF_START_REGEX.find(address)
        if (prefMatch != null) {
            val pref = prefMatch.groupValues[1]
            candidates = candidates.filterTo(mutableSetOf()) { (z1, _) ->
                PrefectureCompleter.prefectureForPrefix(z1.toInt()) == pref
            }
        }
        if (candidates.size > 1) {
            candidates = candidates.filterTo(mutableSetOf()) { (z1, z2) ->
                Regex("""[〒T]\s*$z1\D?$z2""", RegexOption.IGNORE_CASE).containsMatchIn(normOcr)
            }
        }
        if (candidates.size != 1) return address

        val z = candidates.first()
        return "〒${z.first}-${z.second} $address"
    }

    /** Strip any second address, then reposition or fill the postal code */
    fun repair(address: String, ocrText: String): String {
        if (address.isBlank()) return address
        return fixZip(cutSecond(address), ocrText)
    }
}
