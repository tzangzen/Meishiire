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
        """(?i)^\s*(?:TEL|Tel\.?|Phone|電話|代表|Main|Office|直通|Direct|DID|携帯電話|携帯|Mobile|Cell|手機|手机|\bM\b|FAX|Fax\.?|ファックス|传真|傳真)[\s:：.-]*"""
    )

    private val EXTENSION_REGEX = Regex(
        """(?i)[\s,;(]*(\bext(?:ension)?\.?|\bx\b|内線|内线|分机|分機)[\s:：]*\d+.*$"""
    )

    private val DIRECT_LABEL_REGEX = Regex(
        """直通|ダイレクト|直線|直拨|直撥|direct(?!or|ion|ly)|\bDID\b""",
        RegexOption.IGNORE_CASE
    )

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

        // 5.5: 国际格式紧随指定国码后的国内长途冠码 (0) 或 0 删除，并标记不确定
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

        // 5.1.7: 少于 6 位的纯数字碎片（如分机号 "123"）直接丢弃清空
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

        // 本地 AI 常把总机号填入直通栏；OCR 非空白且无直通类字样佐证时清空
        if (ocrText.isNotBlank() && direct.isNotEmpty() &&
            !DIRECT_LABEL_REGEX.containsMatchIn(toHalfWidthAscii(ocrText))
        ) {
            direct = ""
        }

        return CorrectedPhoneGroup(main, direct, mobile, fax, uncertain)
    }
}
