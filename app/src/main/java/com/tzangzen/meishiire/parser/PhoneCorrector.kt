package com.tzangzen.meishiire.parser

data class CorrectedPhoneGroup(
    val phoneMain: String,
    val phoneDirect: String,
    val phoneMobile: String,
    val fax: String,
    val uncertainFields: Set<String>
)

object PhoneCorrector {

    private val LABEL_PREFIX_REGEX = Regex(
        """(?i)^\s*(?:TEL|Tel\.?|Phone|電話|代表|Main|Office|直通|Direct|DID|携帯電話|携帯|Mobile|Cell|手機|手机|${WB}M${WB}|FAX|Fax\.?|ファックス|传真|傳真)[\s:：.-]*"""
    )

    private val EXTENSION_REGEX = Regex(
        """(?i)[\s,;(]*(${WB}ext(?:ension)?\.?|${WB}x${WB}|内線|内线|分机|分機)[\s:：]*\d+.*$"""
    )

    private val DIRECT_LABEL_REGEX = Regex(
        """直通|ダイレクト|直線|直拨|直撥|direct(?!or|ion|ly)|${WB}DID${WB}""",
        RegexOption.IGNORE_CASE
    )

    private val MOB_REGEX = Regex("""^0[789]0\d{8}$""")
    private val DG_EXT_CUT_REGEX = Regex("""(?:内線|内线|ext|EXT|Ext|#|x(?=\d))[\s\S]*$""")
    private val OCR_INTL_ZERO_REGEX = Regex("""(\+\s?81)[\s\-.]*\(0\)""")
    private val OCR_DASH_SPACE_REGEX = Regex("""(?<=\d)\s*[ー‐‑–—―−]\s*(?=\d)""")
    private val OCR_NUM_REGEX = Regex(
        """(?<![\d])(?:\+\s?81[\s\-.]*(?:\(0\))?[\s\-.]*|\(?0)\d(?:[\s\-.()]{0,3}\d){7,10}(?![\s\-.]?\d)"""
    )
    private val OCR_FAX_LABEL_REGEX = Regex(
        """(?i)(?:fax|eax|ファックス|ファクス|传真|傳真|(?<![a-z])F(?![a-z]))[^0-9a-z]*(?:番号)?[^0-9a-z]*$"""
    )
    private val OCR_TEL_LABEL_REGEX = Regex(
        """(?i)(?:tel|phone|電話|电话|代表|直通|(?<![a-z])T(?![a-z]))[^0-9]*$"""
    )

    private data class OcrNumber(val digits: String, val kind: String, val raw: String)

    private fun dg(s: String): String {
        if (s.isEmpty()) return ""
        val cut = DG_EXT_CUT_REGEX.replace(toHalfWidthAscii(s), "")
        val digits = cut.filter { it.isDigit() }
        return if (digits.startsWith("81") && digits.length >= 11) {
            "0" + digits.substring(2)
        } else {
            digits
        }
    }

    private fun isFreeDial(digits: String): Boolean =
        digits.startsWith("0120") || digits.startsWith("0800")

    private fun scanOcrNumbers(ocrText: String): List<OcrNumber> {
        var norm = java.text.Normalizer.normalize(ocrText, java.text.Normalizer.Form.NFKC)
        norm = OCR_INTL_ZERO_REGEX.replace(norm, "$1 ")
        norm = OCR_DASH_SPACE_REGEX.replace(norm, "-")
        val out = mutableListOf<OcrNumber>()
        var prev = ""
        for (line in norm.lines()) {
            var end = 0
            for (m in OCR_NUM_REGEX.findAll(line)) {
                var left = line.substring(end, m.range.first)
                if (left.trim(' ', ':', '.', '(', '/').isEmpty() && end == 0 && !prev.any { it.isDigit() }) {
                    left = prev
                }
                end = m.range.last + 1
                val rawNum = m.value.trim()
                val d = dg(rawNum)
                if ((d.length != 10 && d.length != 11) || !d.startsWith("0") || isFreeDial(d)) continue
                val kind = when {
                    OCR_FAX_LABEL_REGEX.containsMatchIn(left) -> "fax"
                    OCR_TEL_LABEL_REGEX.containsMatchIn(left) -> "tel"
                    else -> ""
                }
                out.add(OcrNumber(d, kind, rawNum))
            }
            prev = line
        }
        return out
    }

    fun toHalfWidthAscii(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '０'..'９' -> sb.append((ch - '０' + '0'.code).toChar())
                in 'Ａ'..'Ｚ' -> sb.append((ch - 'Ａ' + 'A'.code).toChar())
                in 'ａ'..'ｚ' -> sb.append((ch - 'ａ' + 'a'.code).toChar())
                '＠' -> sb.append('@')
                '．' -> sb.append('.')
                '－', '−', 'ー', '‐', '‑', '–', '—', '―' -> sb.append('-')
                '＋' -> sb.append('+')
                '（' -> sb.append('(')
                '）' -> sb.append(')')
                '：' -> sb.append(':')
                '／' -> sb.append('/')
                ' ' -> sb.append(' ')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun cleanNumber(raw: String): Pair<String, Boolean> {
        var s = toHalfWidthAscii(raw).trim()
        if (s.isEmpty()) return Pair("", false)

        s = s.replace(LABEL_PREFIX_REGEX, "").trim()
        s = s.replace(EXTENSION_REGEX, "").trim()

        // 5.5: strip domestic trunk prefix (0) or 0 right after listed country codes and mark uncertain
        var strippedIntlZero = false
        val intlBracketZero = Regex("""^(\+(?:81|82|86|886|44|49|33))([\s-]*)\(0\)[\s-]*""").find(s)
        if (intlBracketZero != null) {
            val prefix = intlBracketZero.groupValues[1]
            val sep = if (intlBracketZero.groupValues[2].contains("-")) "-" else " "
            s = prefix + sep + s.substring(intlBracketZero.range.last + 1).trimStart('-', ' ')
            strippedIntlZero = true
        } else {
            val intlPlainZero = Regex("""^(\+(?:81|82|86|886|44|49|33))([\s-]+)0([1-9]\d*)""").find(s)
            if (intlPlainZero != null) {
                val prefix = intlPlainZero.groupValues[1]
                val sep = if (intlPlainZero.groupValues[2].contains("-")) "-" else " "
                val rest = intlPlainZero.groupValues[3] + s.substring(intlPlainZero.range.last + 1)
                s = prefix + sep + rest
                strippedIntlZero = true
            }
        }

        s = s.replace(Regex("""^\((\d+)\)\s*"""), "$1-")
        s = s.replace(Regex("""\s*\((\d+)\)\s*"""), "-$1-")
        if (s.startsWith("(") && s.endsWith(")")) {
            s = s.substring(1, s.length - 1).trim()
        }

        val filtered = StringBuilder()
        for (i in s.indices) {
            val c = s[i]
            if (c.isDigit() || c == '-' || c == ' ' || (c == '+' && filtered.isEmpty())) {
                filtered.append(c)
            }
        }
        s = filtered.toString()

        s = s.replace(Regex("""\s*-\s*"""), "-")
        s = s.replace(Regex("""-+"""), "-")
        s = s.replace(Regex("""\s+"""), " ")
        s = s.trim('-', ' ')

        val digitsOnly = s.filter { it.isDigit() }
        if (digitsOnly.isEmpty()) return Pair("", false)

        if (digitsOnly.startsWith("0120") || digitsOnly.startsWith("0800")) {
            return Pair("", false)
        }

        // 5.1.7: discard digit fragments shorter than 6 digits (e.g. extension "123")
        if (digitsOnly.length < 6) {
            return Pair("", false)
        }

        var isUncertain = strippedIntlZero
        if (digitsOnly.length < 9 || digitsOnly.length > 15) {
            isUncertain = true
        }

        return Pair(s, isUncertain)
    }

    fun correctGroup(
        rawMain: String,
        rawDirect: String,
        rawMobile: String,
        rawFax: String,
        ocrText: String
    ): CorrectedPhoneGroup {
        val (cMain, uMain) = cleanNumber(rawMain)
        val (cDirect, uDirect) = cleanNumber(rawDirect)
        val (cMobile, uMobile) = cleanNumber(rawMobile)
        val (cFax, uFax) = cleanNumber(rawFax)

        var main = cMain
        var direct = cDirect
        var mobile = cMobile
        var fax = cFax

        val uncertain = mutableSetOf<String>()
        if (uMain && main.isNotEmpty()) uncertain.add("phoneMain")
        if (uDirect && direct.isNotEmpty()) uncertain.add("phoneDirect")
        if (uMobile && mobile.isNotEmpty()) uncertain.add("phoneMobile")
        if (uFax && fax.isNotEmpty()) uncertain.add("fax")

        fun findLineInOcr(num: String): String? {
            if (num.isEmpty() || ocrText.isEmpty()) return null
            val digits = num.filter { it.isDigit() }
            if (digits.length < 6) return null
            val halfOcr = toHalfWidthAscii(ocrText)
            for (line in halfOcr.lines()) {
                val lineDigits = line.filter { it.isDigit() }
                if (lineDigits.contains(digits)) return line
            }
            return null
        }

        fun hasEvidence(line: String?, keywords: List<String>): Boolean {
            if (line == null) return false
            return keywords.any { line.contains(it, ignoreCase = true) }
        }

        val faxKeywords = listOf("FAX", "Fax", "ファックス", "传真", "傳真")
        val telKeywords = listOf("TEL", "Tel", "電話", "代表", "Main")
        val mobileKeywords = listOf("携帯", "Mobile", "Cell", "手機", "手机", "M")

        if (main.isNotEmpty() && fax.isEmpty()) {
            val line = findLineInOcr(main)
            if (hasEvidence(line, faxKeywords)) {
                fax = main
                main = ""
            }
        }
        if (fax.isNotEmpty() && main.isEmpty()) {
            val line = findLineInOcr(fax)
            if (hasEvidence(line, telKeywords)) {
                main = fax
                fax = ""
            }
        }

        val isMobilePattern = { num: String ->
            val d = num.filter { it.isDigit() }
            (d.length == 11 && (d.startsWith("070") || d.startsWith("080") || d.startsWith("090") || d.startsWith("1"))) ||
            (d.length == 10 && d.startsWith("09"))
        }

        if (main.isNotEmpty() && mobile.isEmpty() && isMobilePattern(main)) {
            val line = findLineInOcr(main)
            if (hasEvidence(line, mobileKeywords)) {
                mobile = main
                main = ""
            }
        }
        if (mobile.isNotEmpty() && main.isEmpty()) {
            val d = mobile.filter { it.isDigit() }
            if (d.startsWith("03") || d.startsWith("06")) {
                main = mobile
                mobile = ""
                uncertain.add("phoneMain")
            }
        }
        if (fax.isNotEmpty() && (fax.filter { it.isDigit() } == main.filter { it.isDigit() } ||
                                 (direct.isNotEmpty() && fax.filter { it.isDigit() } == direct.filter { it.isDigit() }))) {
            val line = findLineInOcr(fax)
            if (hasEvidence(line, faxKeywords)) {
                if (main.filter { it.isDigit() } == fax.filter { it.isDigit() }) main = ""
                if (direct.filter { it.isDigit() } == fax.filter { it.isDigit() }) direct = ""
                uncertain.add("fax")
            } else {
                fax = ""
            }
        }
        if (main.isNotEmpty() && direct.isNotEmpty() &&
            main.filter { it.isDigit() } == direct.filter { it.isDigit() }) {
            direct = ""
        }

        // Local AI often puts main number in direct; clear when OCR is non-blank with no direct-line label
        if (ocrText.isNotBlank() && direct.isNotEmpty() &&
            !DIRECT_LABEL_REGEX.containsMatchIn(toHalfWidthAscii(ocrText))
        ) {
            direct = ""
        }

        // R1: move 070/080/090 numbers from main/direct to mobile (leave main alone if direct has a landline)
        val mainDigitsR1 = dg(main)
        val directDigitsR1 = dg(direct)
        val guardBlocked = directDigitsR1.isNotEmpty() && !MOB_REGEX.matches(directDigitsR1)
        if (!guardBlocked && MOB_REGEX.matches(mainDigitsR1)) {
            if (mobile.isEmpty()) {
                mobile = main
                main = ""
                if (uncertain.remove("phoneMain")) uncertain.add("phoneMobile")
            } else if (dg(mobile) == mainDigitsR1) {
                main = ""
                uncertain.remove("phoneMain")
            }
        }
        if (MOB_REGEX.matches(directDigitsR1)) {
            if (mobile.isEmpty()) {
                mobile = direct
                direct = ""
                if (uncertain.remove("phoneDirect")) uncertain.add("phoneMobile")
            } else if (dg(mobile) == directDigitsR1) {
                direct = ""
                uncertain.remove("phoneDirect")
            }
        }

        // R2: backfill empty slots from raw OCR text (skipped when ocrText is blank)
        if (ocrText.isNotBlank()) {
            val nums = scanOcrNumbers(ocrText)
            fun pickBackfill(cands: List<OcrNumber>, allowFirst: Boolean): Pair<String, Boolean>? {
                val used = listOf(main, direct, mobile, fax)
                    .filter { it.isNotEmpty() }
                    .map { dg(it) }
                    .toSet()
                val dedup = linkedMapOf<String, String>()
                for (c in cands) {
                    if (c.digits !in used) {
                        dedup[c.digits] = c.raw
                    }
                }
                if (dedup.isEmpty() || (!allowFirst && dedup.size != 1)) return null
                val (cleaned, isUncertain) = cleanNumber(dedup.values.first())
                return if (cleaned.isNotEmpty()) Pair(cleaned, isUncertain) else null
            }

            if (fax.isEmpty()) {
                val picked = pickBackfill(
                    nums.filter { it.kind == "fax" && !MOB_REGEX.matches(it.digits) },
                    allowFirst = true
                )
                if (picked != null) {
                    fax = picked.first
                    if (picked.second) uncertain.add("fax")
                }
            }
            if (mobile.isEmpty()) {
                val picked = pickBackfill(
                    nums.filter { MOB_REGEX.matches(it.digits) && it.kind != "fax" },
                    allowFirst = false
                )
                if (picked != null) {
                    mobile = picked.first
                    if (picked.second) uncertain.add("phoneMobile")
                }
            }
            if (main.isEmpty()) {
                val picked = pickBackfill(
                    nums.filter { it.kind == "tel" && !MOB_REGEX.matches(it.digits) },
                    allowFirst = true
                )
                if (picked != null) {
                    main = picked.first
                    if (picked.second) uncertain.add("phoneMain")
                }
            }
        }

        return CorrectedPhoneGroup(main, direct, mobile, fax, uncertain)
    }
}
