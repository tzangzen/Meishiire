package com.tzangzen.meishiire.parser

data class PhoneParseResult(
    val phoneMain: String = "",
    val phoneDirect: String = "",
    val phoneMobile: String = "",
    val fax: String = ""
)

object PhoneExtractor {

    private const val PHONE_SHAPE = """(?:\+\d{1,3}(?:[()\-. ]?\d){8,13}|\(?0\d{1,4}[()\-. ]+\d{1,4}[()\-. ]+\d{3,4}|0\d{9,10}|1[3-9]\d[- .]?\d{4}[- .]?\d{4})(?!\d)"""
    private val ZH = "[传傳侍使博停傅][真員頁页](?=\\s*[:：]?\\s*[(+\\d])"
    private val FAX_RE = Regex("""(?i)${WB}(?:F ?A ?X(?=${WB}|\d)|(?:(?<!\d\s)|(?=\s*[:：.]?\s*[(+]?\d))F${WB})|ファックス|ファクス|传真|傳真|""" + ZH + """|(?<![A-Za-z0-9])F(?=""" + PHONE_SHAPE + """)""")
    // 「TEL & FAX: n」「TEL/FAX n」「電話・FAX n」: single number serves as both main and fax
    private val TEL_FAX_COMBINED_RE = Regex("""(?i)(?:TEL|電話|电话|Phone)\s*[&＆/／・]\s*(?:FAX|ファックス|ファクス|传真|傳真)""")
    private val DASHY = Regex("""\(?0(?:[\s\-().]{0,4}\d){9,10}(?![\s\-]?\d)""")
    private val DASHY_OK = Regex("""\(?0\d{1,4}[-)]{1,2}\(?\d{1,4}[-)]\d{3,4}""")

    private val NUM_AHEAD = """\s*(?=[(+]?\d)"""
    private val CANON_SPACE_LABELS = listOf(
        Regex("""(?i)(?<![A-Za-z0-9])T(?:\s+E\s+L|\s+EL|E\s+L)(?=\s*(?:[:：.]|[(+]?\d|$))""") to "TEL",
        Regex("""(?i)(?<![A-Za-z0-9])F(?:\s+A\s+X|\s+AX|A\s+X)(?=\s*(?:[:：.]|[(+]?\d|$))""") to "FAX",
        Regex("""電 +話""") to "電話",
        Regex("""(?<![A-Za-z0-9])[Tt][Ee][1I]\.(?=\s*(?:[(+]?\d|$))""") to "TEL."
    )
    private val LABEL_SYNONYMS = listOf(
        Regex("""(?i)(?<![A-Za-z0-9])(?:(?:O|P|Ph)\s*[:：.]|(?:Office\s+)?Phone\s*[:：.]?)$NUM_AHEAD""") to "TEL: ",
        Regex("""(?i)(?<![A-Za-z0-9])(?:(?:C|HP|H/P|Mb)\s*[:：.]|(?:(?:Hand|Cell)\s?|Mobile\s)phone\s*[:：.]?)$NUM_AHEAD""") to "Mobile: ",
        Regex("""(?i)(?<![A-Za-z0-9])(?:DDI|Direct\s+Line)\s*[:：.]?$NUM_AHEAD""") to "Direct: ",
        Regex("""(?i)(?<![A-Za-z0-9])Facsimile\s*[:：.]?$NUM_AHEAD""") to "FAX: ",
        Regex("""(?:手提|流動電話|流动电话|移动电话|移動電話|行動電話)\s*[:：.,]?$NUM_AHEAD""") to "手機: ",
        Regex("""(?:直撥|直拨|直線|直綫)\s*[:：.,]?$NUM_AHEAD""") to "直通: "
    )
    // Zero after phone label misread as O (FO552-11-1304); require full 3-group number to avoid touching postal codes where 〒 reads as T
    private val LABEL_O_AS_ZERO_REGEX = Regex("""(?i)(?<![A-Za-z0-9])(TEL|FAX|T|F)\s*[:：.]?\s*O(?=\d{1,3}[-)(]\s?\d{1,4}[-)]\s?\d{3,4}(?!\d))""")
    private fun canonLabels(x: String): String {
        val spaced = CANON_SPACE_LABELS.fold(x) { s, (re, to) -> re.replace(s, to) }
        return LABEL_SYNONYMS.fold(spaced.replace(OCR_PLUS_REGEX, "+").replace(LABEL_O_AS_ZERO_REGEX, "$1 0")) { s, (re, to) -> re.replace(s, to) }
    }

    private fun fixSep(x: String): String {
        var s = x
        s = s.replace(Regex("""(?<![A-Za-z0-9])[Oo](?=\d{1,3}[)\-])"""), "0")
        s = s.replace(Regex("""[{\[【I|](?=0\d{1,3}[)\]}】])"""), "(")
        s = s.replace(Regex("""\((0\d{1,3})[jlI|\]}】](?=\s?\d)"""), "($1)")
        s = s.replace(Regex("""\((0\d{1,2}?)1(?=\d{3,4}-\d{4}(?!\d))"""), "($1)")
        s = s.replace(Regex("""(?<=\d)\s?[一ー]+\s?(?=\d)"""), "-").replace(Regex("""(?<=\d)-{2,}(?=\d)"""), "-")
        s = s.replace(Regex("""(?<=\d{2})[·・:,](?=\d{3,4}(?!\d))"""), "-")
        return s
    }

    private fun joinSpaced(x: String): String = DASHY.replace(x) { m ->
        val c = m.value.replace(Regex("""\s+"""), "")
        if (m.value != c && DASHY_OK.matches(c)) c else m.value
    }

    /** Standalone label line -> nearest unlabeled number line to its right on the same row */
    private fun pairLabels(items: List<IndexedLine>): Pair<Map<Int, LabelCategory>, Set<Int>> {
        val byNum = mutableMapOf<Int, LabelCategory>()
        val used = mutableSetOf<Int>()
        for (l in items) {
            val lab = matchStandalonePhoneLabel(l.norm) ?: continue
            if (l.right <= l.left) continue
            val t = items.filter { n ->
                n.index != l.index && n.index !in byNum && n.right > n.left && n.left >= l.right - l.height / 2 &&
                    minOf(l.bottom, n.bottom) - maxOf(l.top, n.top) >= minOf(l.height, n.height) / 2 &&
                    matchStandalonePhoneLabel(n.norm) == null && !hasExplicitPhoneOrFaxLabelX(n.norm) &&
                    !AddressExtractor.isAddressStartLine(n.norm) &&
                    extractPhoneNumbersFromSegment(n.norm, true).isNotEmpty()
            }.minByOrNull { it.left } ?: continue
            byNum[t.index] = lab
            used.add(l.index)
        }
        return byNum to used
    }

    private fun hasExplicitPhoneOrFaxLabelX(s: String): Boolean =
        detectPhoneSegmentLabel(s).let { it != null && it != LabelCategory.DIRECT }

    private val JP_POSTAL_EXPLICIT = Regex("""〒\s*\d{3}-\d{4}""")
    private val T_INVOICE_REGEX = Regex("""(?i)${WB}T\d{13}${WB}""")
    private val ISO_NUMBER_REGEX = Regex("""(?i)${WB}ISO\s*\d{4,5}(?::?\d{4})?""")
    private val EXT_REGEX = Regex("""(?i)[(（]?\s*(?:内線|内线|Ext\.?|Extension)\s*[:：.]?\s*(\d{1,6})\s*[)）]?""")

    // Match phone number candidates, incl. parenthesized area/exchange codes like 03 (0000) 0006, (03) 0000-0006, +86-21-...
    private val PHONE_TOKEN_REGEX = Regex(
        """(?:\+\d{1,3}[- .]?)?(?:\(?0?\d{1,4}\)?[- .]?)(?:\(?\d{2,4}\)?[- .]?)\d{3,4}"""
    )

    private val ZIP4_REGEX = Regex("""(?<![\d-])[1-9]\d{4}-\d{4}(?![\d-])""")
    private val FIVE_FIVE_REGEX = Regex("""(?<![\d+-])[1-9]\d{4}[ -]\d{5}(?![\d-])""")
    private val NANP_PAREN_REGEX = Regex("""\(([1-9]\d{2})\)\s*(?=\d{3}[-. ]\d{4}(?!\d))""")
    private val OCR_PLUS_REGEX = Regex("""(?<=[:：]\s?)t(?=[1-9]\d[ -]?\d)""")
    private val INTL_SPACED_REGEX = Regex("""\+(?!81|86|886)\d{1,3}(?:[ .-]?(?:\(0\) ?)?\d{1,5}){2,6}(?!\d)""")

    private val OFFICE_ADDRESS_LABEL = Regex("""(?i)^(?:(?:[A-Z]+\s+)+Office|(?:[A-Z]+\s+)?(?:H\.?Q\.?|Headquarters|Branch))\s*[:：]""")

    fun extract(context: ParsingContext): PhoneParseResult {
        var phoneMain = ""
        var phoneMainIsRep = false
        var phoneDirect = ""
        var phoneMobile = ""
        var fax = ""
        var pendingPhoneLabel: LabelCategory? = null

        val (paired, pairedLabels) = pairLabels(context.getUnconsumedLines())
        val lone = mutableListOf<Pair<String, Int>>()
        var tollFreeFallback: Pair<String, Int>? = null
        for (item in context.getUnconsumedLines()) {
            val line = canonLabels(item.norm)

            // 0. Conflict guard: lines without explicit phone/fax labels (or with English office address labels) that look like addresses must not be consumed
            if ((!hasExplicitPhoneOrFaxLabel(line) || OFFICE_ADDRESS_LABEL.containsMatchIn(line)) && AddressExtractor.isAddressStartLine(line)) {
                continue
            }

            // 1. Standalone single-label line check
            val standaloneLabel = matchStandalonePhoneLabel(line)
            val nextHasDigit = context.allLines.firstOrNull { it.index > item.index }?.norm?.any { it.isDigit() } == true
            if (standaloneLabel != null && !(line.trim() == "代表" && !nextHasDigit)) {
                if (item.index !in pairedLabels) pendingPhoneLabel = standaloneLabel
                context.markConsumed(item.index)
                continue
            }

            // 2. Split multiple labeled segments on the same line
            val segments = splitMultiLabelSegments(line)
            var lineHadPhone = false
            var unlabeledFixedCountInLine = 0

            for (seg in segments) {
                var workingSeg = seg

                // Strip extension
                val extMatch = EXT_REGEX.find(workingSeg)
                if (extMatch != null) {
                    workingSeg = workingSeg.replace(extMatch.value, " ")
                }

                val segLabel = paired[item.index] ?: detectPhoneSegmentLabel(workingSeg) ?: pendingPhoneLabel
                val numbers = extractPhoneNumbersFromSegment(workingSeg, segLabel != null)

                if (numbers.isNotEmpty()) {
                    lineHadPhone = true
                    var fixedInSeg = 0
                    for (rawNum in numbers) {
                        val normNum = normalizePhoneNumber(rawNum)
                        val morphKind = classifyPhoneByMorphology(normNum, context.preferredLang)
                        val rawDigitsPos = workingSeg.lastIndexOf(rawNum)
                        val after = if (rawDigitsPos >= 0) workingSeg.substring(rawDigitsPos + rawNum.length) else ""
                        val isRep = segLabel != LabelCategory.FAX &&
                            morphKind == LabelCategory.MAIN &&
                            Regex("""^\s*[(（](?:代表|代)[)）]""").containsMatchIn(after)

                        var isParallelInSeg = false
                        if (morphKind == LabelCategory.MAIN && segLabel != LabelCategory.FAX && segLabel != LabelCategory.MOBILE && segLabel != LabelCategory.TOLL_FREE && !normNum.startsWith("050-")) {
                            fixedInSeg++
                            if (fixedInSeg >= 2) {
                                val tail = if (rawDigitsPos >= 0) workingSeg.substring(0, rawDigitsPos).takeLastWhile { !it.isDigit() } else ""
                                isParallelInSeg = Regex("""[/／、,，]""").containsMatchIn(tail)
                                if (fixedInSeg == 2 && !isParallelInSeg && !Regex("(?i)代表|直通|TEL|電話|~|～").containsMatchIn(tail) && !Regex("代表|直通|代\\)").containsMatchIn(after)) {
                                    if (fax.isEmpty()) {
                                        fax = normNum
                                        context.recordSource("fax", item.index)
                                    }
                                    continue
                                }
                            }
                        }

                        // 规则 C：0120/0800 等免费号暂不占固话槽位，记首个非传真免费号作兜底
                        if (segLabel == LabelCategory.TOLL_FREE || morphKind == LabelCategory.TOLL_FREE) {
                            if (tollFreeFallback == null && segLabel != LabelCategory.FAX && !FAX_RE.containsMatchIn(workingSeg)) {
                                tollFreeFallback = normNum to item.index
                            }
                            continue
                        }

                        // Classification priority
                        val finalKind = when {
                            segLabel == LabelCategory.FAX -> LabelCategory.FAX
                            isRep -> LabelCategory.MAIN
                            segLabel == LabelCategory.DIRECT -> LabelCategory.DIRECT
                            segLabel == LabelCategory.MOBILE -> LabelCategory.MOBILE
                            phoneMain.isNotEmpty() && phoneDirect.isEmpty() && morphKind == LabelCategory.MAIN && phoneMain != normNum && workingSeg.contains("ダイヤルイン") -> LabelCategory.DIRECT
                            segLabel == LabelCategory.MAIN -> {
                                if (morphKind == LabelCategory.MOBILE && !isExplicitMainRepresentative(workingSeg)) {
                                    LabelCategory.MOBILE
                                } else {
                                    LabelCategory.MAIN
                                }
                            }
                            morphKind != null -> morphKind
                            else -> {
                                unlabeledFixedCountInLine++
                                if (unlabeledFixedCountInLine == 1) LabelCategory.MAIN else null
                            }
                        }

                        when (finalKind) {
                            LabelCategory.MAIN -> {
                                if (!isRep && !isParallelInSeg && segLabel == null && morphKind == LabelCategory.MAIN && phoneMain.isNotEmpty() && normNum != phoneMain && normNum != phoneDirect && normNum.filter { it.isDigit() }.length == 10) {
                                    lone.add(normNum to item.index)
                                }
                                if (phoneMain.isEmpty()) {
                                    phoneMain = normNum
                                    phoneMainIsRep = isRep
                                    context.recordSource("phoneMain", item.index)
                                } else if (isRep && !phoneMainIsRep && phoneDirect.isEmpty() && phoneMain != normNum) {
                                    // 已有 (代表)/(代) 非 050 座机时，丢弃暂占总机的无标签/(IP代表) 050 号（r0137/r0153）
                                    if (!is050Phone(phoneMain) || is050Phone(normNum)) {
                                        phoneDirect = phoneMain
                                        context.moveSource("phoneMain", "phoneDirect")
                                    }
                                    phoneMain = normNum
                                    phoneMainIsRep = true
                                    context.recordSource("phoneMain", item.index)
                                } else if (isRep && phoneMain == normNum) {
                                    phoneMainIsRep = true
                                }
                            }
                            LabelCategory.DIRECT -> {
                                if (phoneDirect.isEmpty()) {
                                    phoneDirect = normNum
                                    context.recordSource("phoneDirect", item.index)
                                }
                            }
                            LabelCategory.MOBILE -> {
                                if (phoneMobile.isEmpty()) {
                                    phoneMobile = normNum
                                    context.recordSource("phoneMobile", item.index)
                                }
                            }
                            LabelCategory.FAX -> {
                                if (fax.isEmpty()) {
                                    fax = normNum
                                    context.recordSource("fax", item.index)
                                }
                                if (phoneMain.isEmpty() && TEL_FAX_COMBINED_RE.containsMatchIn(workingSeg)) {
                                    phoneMain = normNum
                                    context.recordSource("phoneMain", item.index)
                                }
                            }
                            else -> {}
                        }
                    }
                }
            }

            if (lineHadPhone) {
                context.markConsumed(item.index)
                pendingPhoneLabel = null
            }
        }

        if (fax.isEmpty() && lone.distinctBy { it.first }.size == 1) {
            fax = lone[0].first
            context.recordSource("fax", lone[0].second)
        }
        if (phoneMain.isEmpty() && phoneDirect.isEmpty() && tollFreeFallback != null) {
            phoneMain = tollFreeFallback.first
            context.recordSource("phoneMain", tollFreeFallback.second)
        }
        return PhoneParseResult(phoneMain, phoneDirect, phoneMobile, fax)
    }

    private val TEL_REST = "代表電話|代表|電話|电话|(?:^|[\\s:：(（])T(?!\\s?\\d{3}-?\\d{4}(?![\\d\\-])|\\d{13}${WB})\\s*[:：.]?\\s*(?=[(+]?\\d)"

    fun hasExplicitPhoneOrFaxLabel(line: String): Boolean = detectPhoneSegmentLabel(line) != null

    fun isPurePhoneLine(line: String): Boolean {
        if (hasExplicitPhoneOrFaxLabel(line)) return true
        return extractPhoneNumbersFromSegment(line).isNotEmpty() && !AddressExtractor.isAddressStartLine(line)
    }

    private fun splitMultiLabelSegments(line: String): List<String> {
        // Split on pipe first, then on explicit labels
        val pipeParts = line.replace(Regex("(?<=[0-9.])\\s+(?=" + ZH + ")"), "|")
            .split(Regex("""[|｜]"""))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        val parts = pipeParts.flatMap { part ->
            val protected = TEL_FAX_COMBINED_RE.findAll(part).map { it.range }.toList()
            if (protected.isEmpty()) {
                part.split(SPLIT2)
            } else {
                val out = mutableListOf<String>()
                var start = 0
                for (m in SPLIT2.findAll(part)) {
                    if (protected.any { r -> m.range.first > r.first && m.range.first <= r.last }) continue
                    out.add(part.substring(start, m.range.first))
                    start = m.range.last + 1
                }
                out.add(part.substring(start))
                out
            }
        }.map { it.trim() }.filter { it.isNotEmpty() }
        return if (parts.isNotEmpty()) parts else listOf(line)
    }

    private val SPLIT2 = Regex("""\s+(?=(?:TEL|Tel|tel|FAX|Fax|fax|Mobile|Cell|Direct|DID|D\.L\.|DL)${WB}|(?:フリーダイヤル|代表電話|直通電話|携帯電話|電話|电话|直通|直线|携帯|手机|手機|ファックス|ファクス|传真|傳真)(?:${WB}|[:：.\s(（])|[(（]?(?:代表|直通|携帯|FAX|TEL|Main|Direct|Mobile)[)）]?\s*[:：.]?(?![)）\s:：.]*$)|[TDMF]\s*[:：.]?\s*[(+]?\d)|(?<=[0-9)）代他/·・]|[0-9]\.)\s*(?=(?:FAX|传真|傳真|ファックス|ファクス|Mobile|携帯))|(?<=(?:携帯|代表|直通)[)）]|[(（]代[)）])\s*(?=\+?\d)|(?<=[0-9]{4})(?=[FMP]\s*[:：.]?\s*""" + PHONE_SHAPE + """)""", RegexOption.IGNORE_CASE)

    private fun matchStandalonePhoneLabel(line: String): LabelCategory? {
        val clean = line.replace(Regex("""[:：.()\s]+$"""), "").trim()
        if (clean.any { it.isDigit() }) return null
        return when {
            clean.equals("FAX", true) || clean == "ファックス" || clean == "ファクス" || clean == "传真" || clean == "傳真" || clean == "F" -> LabelCategory.FAX
            clean.equals("Direct", true) || clean.equals("DID", true) || clean.equals("D.L.", true) || clean == "直通" || clean == "直通電話" || clean == "直线" || clean == "D" -> LabelCategory.DIRECT
            clean.equals("Mobile", true) || clean.equals("Cell", true) || clean == "携帯" || clean == "携帯電話" || clean == "手机" || clean == "手機" || clean == "携" || clean == "M" -> LabelCategory.MOBILE
            clean.equals("TEL", true) || clean.equals("Main", true) || clean.equals("Office", true) || clean == "電話" || clean == "电话" || clean == "代表" || clean == "代表電話" || clean == "T" -> LabelCategory.MAIN
            clean == "フリーダイヤル" || clean.equals("Toll Free", true) -> LabelCategory.TOLL_FREE
            else -> null
        }
    }

    private fun is050Phone(normNum: String): Boolean {
        val d = normNum.filter { it.isDigit() }
        return (d.startsWith("050") && d.length == 11) ||
            (normNum.startsWith("+81") && d.startsWith("8150") && d.length == 12)
    }

    private fun isExplicitMainRepresentative(text: String): Boolean {
        return text.contains("代表") || text.contains("Main", ignoreCase = true) || text.contains("Office", ignoreCase = true)
    }

    private val NEW_TOLL_FREE_RE = Regex("""(?i)toll[- ]?free|hotline|热线|熱線|免付費|免費|免费|フリーコール|通話無料""")

    private fun isNewTollFreePrefix(text: String): Boolean {
        val firstDigit = text.indexOfFirst { it.isDigit() }
        return NEW_TOLL_FREE_RE.containsMatchIn(if (firstDigit >= 0) text.substring(0, firstDigit) else text)
    }

    private fun detectPhoneSegmentLabel(text: String): LabelCategory? {
        if (isNewTollFreePrefix(text)) return LabelCategory.TOLL_FREE
        if (text.contains("フリーダイヤル") || text.contains("Toll Free", ignoreCase = true)) return LabelCategory.TOLL_FREE
        if (FAX_RE.containsMatchIn(text)) return LabelCategory.FAX
        if (Regex("""(?i)${WB}(?:Direct|DID|D\.L\.|DL)${WB}|直通電話|直通|直线|(?:^|[\s:：(（])D\s*[:：.]?\s*(?=[(+]?\d)""").containsMatchIn(text)) return LabelCategory.DIRECT
        if (Regex("""(?i)${WB}(?:Mobile|Cell)${WB}|携帯電話|携帯|手机|手機|携|(?:^|[\s:：(（])M[pP]?\s*[:：.]?\s*(?=[(+]?\d)""").containsMatchIn(text)) return LabelCategory.MOBILE
        if (Regex("(?i)${WB}(?:TEL(?=${WB}|\\d)|Main${WB}|Office${WB})|" + TEL_REST).containsMatchIn(text)) return LabelCategory.MAIN
        return null
    }

    fun extractPhoneNumbersFromSegment(
        seg: String,
        hasLabel: Boolean = detectPhoneSegmentLabel(seg) != null
    ): List<String> {
        val fixedSeg0 = (if (hasLabel) fixSep(seg) else seg)
            .replace(ZIP4_REGEX, " ")
            .replace(NANP_PAREN_REGEX, "$1-")
        val list = mutableListOf<String>()
        val fixedSeg = if (!hasLabel) fixedSeg0 else INTL_SPACED_REGEX.replace(fixedSeg0) { m ->
            if (m.value.count { it.isDigit() } in 9..14) { list.add(m.value.replace(Regex("""\s*\(0\)\s*"""), " ").trim()); " " } else m.value
        }
        val rest = if (!hasLabel) fixedSeg else FIVE_FIVE_REGEX.replace(fixedSeg) { list.add(it.value); " " }
        val preprocessed = rest.replace(Regex("""(?<=\+\d{1,4})\s*\([0O]\)\s*"""), "-")
        val cleaned0 = preprocessed.replace(T_INVOICE_REGEX, " ")
            .replace(ISO_NUMBER_REGEX, " ")
            .replace(JP_POSTAL_EXPLICIT, " ")
            .replace(Regex("""(?<=\d-)\s+(?=\d)|(?<=\d)\s+(?=-\d)"""), "")
            .replace(Regex("""(?<=\d)\s+(?=\d(?!\d))|(?<=(?<!\d)\d)\s+(?=\d)"""), "")
            .replace(Regex("""(?<=-\d{2})\s+(?=\d{2}(?!\d))"""), "")

        val cleaned = if (hasLabel) joinSpaced(cleaned0) else cleaned0

        for (m in PHONE_TOKEN_REGEX.findAll(cleaned)) {
            val cand = m.value.trim()
            val digitsOnly = cand.filter { it.isDigit() }
            if (!hasLabel && !cand.startsWith("0") && !cand.startsWith("+") && digitsOnly.length <= 8) {
                continue
            }
            if (!hasLabel) {
                val isAllowedPure = (digitsOnly.startsWith("0") && digitsOnly.length in 10..11) ||
                    (digitsOnly.length == 11 && digitsOnly[0] == '1' && digitsOnly[1] in '3'..'9')
                if (cand.length == digitsOnly.length && !isAllowedPure) continue
                // 拒收紧接着 -拉丁字母 的认证编号（如 00000-2000-ABC）
                val next = m.range.last + 1
                if (next + 1 < cleaned.length && cleaned[next] == '-' && (cleaned[next + 1] in 'A'..'Z' || cleaned[next + 1] in 'a'..'z')) continue
            }
            if (cand.contains('.')) {
                if (!cand.startsWith("+") && !cand.startsWith("0") && !(hasLabel && digitsOnly.length == 10)) continue
                if (cand.startsWith("0") && !cand.startsWith("+")) {
                    if (digitsOnly.length != 10 && digitsOnly.length != 11) continue
                }
            }

            // Regardless of labels, 7-digit numbers not starting with 0 or + are Japanese postal codes (e.g. 330-0856, 105-0013); never extract as phone
            if (digitsOnly.length == 7 && !cand.startsWith("0") && !cand.startsWith("+")) {
                continue
            }

            if (digitsOnly.length in 7..15) {
                list.add(cand)
            }
        }
        return list
    }

    private fun normalizePhoneNumber(raw: String): String {
        var s = raw.trim()
        s = s.replace(Regex("""(?<=\+\d{1,4})\s*[-(（][0O][)）]\s*"""), "-")
        s = s.replace(Regex("""^(\+\d{1,3})\s*[-\s]*\(0\)\s*"""), "$1-")
        s = s.replace(Regex("""\s*[(（]\s*(\d+)\s*[)）]\s*"""), "-$1-")
        s = s.replace(Regex("""(?<=\d)[)）]\s*(?=\d)"""), "-")
        s = s.replace(Regex("""(?<=\d)\s+(?=\d)"""), "-")
        s = s.replace(Regex("""(?<=\d)\.(?=\d)"""), "-")
        s = s.replace(Regex("""-+"""), "-")
        s = s.trim('-', ' ', '(', ')', '（', '）', ':', '：', '.')
        if (s.startsWith("+") && s.contains(" ")) {
            s = s.replace(" ", "-")
        }
        return s
    }

    private fun classifyPhoneByMorphology(normNum: String, lang: String): LabelCategory? {
        val digitsOnly = normNum.filter { it.isDigit() }
        return when {
            normNum.startsWith("0120-") || normNum.startsWith("0800-") ||
                normNum.startsWith("+81-120-") || normNum.startsWith("+81-800-") -> LabelCategory.TOLL_FREE
            normNum.startsWith("070-") || normNum.startsWith("080-") || normNum.startsWith("090-") ||
                normNum.startsWith("+81-70-") || normNum.startsWith("+81-80-") || normNum.startsWith("+81-90-") ||
                (!normNum.startsWith("+") && digitsOnly.length == 11 && (digitsOnly.startsWith("070") || digitsOnly.startsWith("080") || digitsOnly.startsWith("090"))) -> LabelCategory.MOBILE
            normNum.startsWith("050-") || normNum.startsWith("+81-50-") -> LabelCategory.MAIN
            normNum.startsWith("+86-1") && digitsOnly.length == 13 -> LabelCategory.MOBILE
            !normNum.startsWith("+") && digitsOnly.length == 11 && digitsOnly.startsWith("1") && digitsOnly[1] in '3'..'9' -> LabelCategory.MOBILE
            normNum.startsWith("+886-9") -> LabelCategory.MOBILE
            !normNum.startsWith("+") && digitsOnly.length == 10 && digitsOnly.startsWith("09") &&
                (lang != "ja" || Regex("""09\d{2}-?\d{3}-?\d{3}""").matches(normNum)) -> LabelCategory.MOBILE
            // Major Japanese landline prefixes (03 Tokyo, 06 Osaka, 052 Nagoya, 092 Fukuoka, 011 Sapporo, etc.)
            digitsOnly.startsWith("0") && (digitsOnly.length == 10 || digitsOnly.length == 11) -> LabelCategory.MAIN
            // International or Chinese landlines (010, 021, 0755, etc.)
            digitsOnly.length in 10..12 && (digitsOnly.startsWith("01") || digitsOnly.startsWith("02") || digitsOnly.startsWith("07") || digitsOnly.startsWith("08")) -> LabelCategory.MAIN
            else -> null
        }
    }
}
