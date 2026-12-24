package com.tzangzen.meishiire.parser

object CompanyExtractor {
    data class Candidate(
        val item: IndexedLine,
        val isLegal: Boolean,
        val hasCjk: Boolean,
        val isLatinOnly: Boolean
    )

    private val GROUP_DEPT_FUNCTION_WORDS = listOf(
        "部", "課", "室", "設計", "開発", "人事", "総務", "営業", "管理", "品質",
        "保証", "生産", "研究", "企画", "調達", "推進", "支援", "評価", "制御", "システム", "技術"
    )
    private val COMPANY_DEPT_SPLIT_REGEX = Regex("""^(.+?(?:株式会社|有限会社|合同会社))\s*(.+)$""")
    private val PREFIX_LEGAL_DEPT_REGEX = Regex("""^((?:株式会社|有限会社|合同会社|\(株\)|\(有\)|㈱|㈲)\s*\S{2,})\s+(\S.+)$""")
    private val COMPANY_LEGAL_SUFFIX_REGEX = Regex("""(?:株式会社|有限会社|合同会社)$""")
    private val TRAILING_PARENS_REGEX = Regex("""\s*[(（][^()（）]*[)）]$""")
    private val COMPANY_DEPT_TRAILING_SUFFIXES = listOf("製作所", "研究所", "事業所")
    private val FALLBACK_ORG_PRIORITY_SUFFIXES = listOf("協会", "事務所", "大学", "研究所", "市", "町", "県")
    private val GROUP_ROLE_LINE_REGEX = Regex("""(?:グループ|チーム)(?:サブ)?(?:リーダ|マネ|長|専任|主任|統括|担当)""")
    private val KATAKANA_E_BEFORE_GYO_REGEX = Regex("エ(?=業)")
    private val LEGAL_TYPO_MULTI_SHIKI_REGEX = Regex("株式{2,}会社")
    private val LEGAL_TYPO_KABU_CHAR_REGEX = Regex("株[武味弐]+式?会社")
    private val LEGAL_TYPO_FIRST_KANJI_REGEX = Regex("[様稿落林]式会社")
    private val LEGAL_TYPO_KATAKANA_PREFIX_REGEX = Regex("(?<=[ァ-ヶー])式会社")
    private val LEGAL_PREFIX_ONLY_SET = setOf(
        "一般社団法人", "一般財団法人", "公益社団法人", "公益財団法人",
        "社会福祉法人", "医療法人", "学校法人", "特定非営利活動法人",
        "株式会社", "有限会社", "合同会社"
    )
    private val PARTNER_TEL_FAX_REGEX = Regex("""(?i)(?<![A-Za-z])(?:TEL|FAX)(?![A-Za-z])""")
    private val COMPANY_TAIL_URL_REGEX = Regex("""(?i)[\s\u3000]*(?:https?://|www\.)\S+$""")
    private val COMPANY_TAIL_PAREN_REGEX = Regex("""^(.+?)[\s\u3000]*[(（]([^()（）]+)[)）]$""")
    private val COMPANY_TAIL_OFFICE_REGEX = Regex("""^(.+?)[\s\u3000]+([^\s\u3000]+)$""")
    private val COMPANY_TAIL_OFFICE_SUFFIXES = listOf(
        "本社", "支社", "支店", "営業所", "オフィス", "工場"
    )
    private val NUMBERED_UNIT_REGEX = Regex("""^第?[0-9０-９一二三四五六七八九十]+(?:グループ|チーム|課|部|班|係)$""")
    private val ASCII_LOGO_PREFIX_REGEX = Regex("^([A-Za-z][A-Za-z0-9]{1,3})\\s*([\\u4e00-\\u9fff].{3,})$")
    private val ASCII_PREFIX_KEEP = setOf("NTT","JR","KDDI","NEC","IHI","JFE","ANA","JAL","NHK","TDK","SMC","JX","SBI","DMG","UBE","TOA","JVC","NKK","KYB","THK","NTN","NSK","INA","SCSK","NSD","DIC","JT","KDX","NS","SG")

    fun extract(context: ParsingContext): String {
        val unconsumed = context.getUnconsumedLines()
        val candidates = mutableListOf<Candidate>()
        for (item in unconsumed) {
            val text = item.norm
            val trimmed = text.trim()
            val isLegal = containsLegalEntityKeyword(text) && !trimmed.endsWith("会社内")
            val isGroupDeptLine =
                ((trimmed.endsWith("グループ") || trimmed.endsWith("チーム")) &&
                GROUP_DEPT_FUNCTION_WORDS.any { trimmed.contains(it) }) ||
                (context.preferredLang == "ja" && NUMBERED_UNIT_REGEX.matches(trimmed))
            // Skip group-keyword lines that are whole titles or functional グループ/チーム department lines
            val parsedDt = if (!isLegal && context.preferredLang == "ja") {
                DeptTitleExtractor.parseDepartmentAndTitlesFromLine(text, "ja")
            } else {
                null
            }
            val isGroup = !isLegal &&
                !(context.preferredLang == "ja" && GROUP_ROLE_LINE_REGEX.containsMatchIn(text)) &&
                !(parsedDt != null && parsedDt.second.isNotEmpty()) &&
                !isGroupDeptLine &&
                containsGroupEntityKeyword(text) &&
                !DeptTitleExtractor.isSingleWholeTitle(text, context.preferredLang)
            if (isLegal || isGroup) {
                val hasCjk = text.any { TextNormalizer.isCjkOrKana(it) }
                val isLatin = text.all { it.code < 128 }
                candidates.add(Candidate(item, isLegal, hasCjk, isLatin))
            }
        }

        if (candidates.isEmpty()) return ""

        val pref = context.preferredLang
        val chosen = candidates.sortedWith(
            compareByDescending<Candidate> {
                // Prefer lines matching the preferred language
                when (pref) {
                    "en" -> it.isLatinOnly
                    "ja", "zh-CN", "zh-TW" -> it.hasCjk
                    else -> it.hasCjk
                }
            }
                .thenByDescending { it.isLegal }
                .thenBy { it.item.index }
        ).first()

        context.recordSource("company", chosen.item.index)
        context.markConsumed(chosen.item.index)

        // Drop other candidates; under ja, leave non-legal group lines adjacent to dept/title lines for department extraction
        for (cand in candidates) {
            val keepForDept = pref == "ja" &&
                chosen.isLegal &&
                !cand.isLegal &&
                context.allLines.any { adj ->
                    (adj.index == cand.item.index - 1 || isDirectlyAbove(adj, cand.item)) &&
                        DeptTitleExtractor.parseDepartmentAndTitlesFromLine(adj.norm, "ja") != null
                }
            if (!keepForDept) {
                context.markConsumed(cand.item.index)
            }
        }

        val (baseCompany, officeTail) = cleanCompanyTextWithOfficeTail(chosen.item.norm, pref)
        context.companyOfficeTail = officeTail
        if (pref == "ja" && baseCompany.trim() in LEGAL_PREFIX_ONLY_SET) {
            val partner = findLegalPrefixPartner(chosen.item, context.getUnconsumedLines())
            if (partner != null) {
                context.markConsumed(partner.index)
                context.recordSource("company", partner.index)
                return baseCompany.trim() + partner.norm.trim()
            }
        }

        return baseCompany
    }

    private fun isDirectlyAbove(adj: IndexedLine, c: IndexedLine): Boolean {
        if (adj.index == c.index || c.bottom <= c.top || adj.bottom <= adj.top) return false
        val h = c.bottom - c.top
        return adj.bottom <= c.top + h / 2 &&
            c.top - adj.bottom < h &&
            (maxOf(adj.left, c.left) - minOf(adj.right, c.right) < 0 ||
                kotlin.math.abs(adj.left - c.left) < 2 * h)
    }

    private fun findLegalPrefixPartner(legalLine: IndexedLine, unconsumed: List<IndexedLine>): IndexedLine? {
        if (legalLine.height <= 0 || legalLine.right <= legalLine.left) return null
        return unconsumed
            .filter { c ->
                isLegalPrefixPartnerText(c.norm.trim()) &&
                    isLegalPrefixPartnerGeometry(legalLine, c)
            }
            .minWithOrNull(
                compareBy<IndexedLine> { partnerGapDistanceSq(legalLine, it) }
                    .thenBy { kotlin.math.abs(it.top - legalLine.top) + kotlin.math.abs(it.left - legalLine.left) }
                    .thenBy { it.index }
            )
    }

    private fun isLegalPrefixPartnerText(text: String): Boolean {
        if (text.length !in 2..30) return false
        if (text.any { it.isDigit() }) return false
        if (text.contains('@') || text.contains('＠')) return false
        if (PARTNER_TEL_FAX_REGEX.containsMatchIn(text)) return false
        if (containsLegalEntityKeyword(text)) return false
        if (DeptTitleExtractor.isSingleWholeTitle(text, "ja")) return false

        val isPureLatin = text.all { it.code < 128 }
        if (isPureLatin && text.length <= 5) return false

        val cjkOrKanaCount = text.count { TextNormalizer.isCjkOrKana(it) }
        val hasLatin = text.any { it in 'A'..'Z' || it in 'a'..'z' }
        val hasKatakana = text.any { TextNormalizer.isKatakana(it) }
        return cjkOrKanaCount >= 2 || (text.length >= 3 && hasLatin && hasKatakana)
    }

    private fun isLegalPrefixPartnerGeometry(l: IndexedLine, c: IndexedLine): Boolean {
        if (c.height <= 0 || c.right <= c.left) return false
        val lh = l.height.toDouble()
        val ch = c.height.toDouble()
        val isBelow = c.top >= l.bottom - 0.3 * lh &&
            c.top <= l.bottom + 1.5 * lh &&
            kotlin.math.abs(c.left - l.left) <= 0.6 * maxOf(lh, ch)
        if (isBelow) return true

        val verticalOverlap = minOf(l.bottom, c.bottom) - maxOf(l.top, c.top)
        return verticalOverlap >= 0.5 * minOf(lh, ch) &&
            c.left >= l.right - 0.5 * lh &&
            c.left - l.right <= 3.0 * lh
    }

    private fun partnerGapDistanceSq(l: IndexedLine, c: IndexedLine): Long {
        val dx = maxOf(0, c.left - l.right, l.left - c.right).toLong()
        val dy = maxOf(0, c.top - l.bottom, l.top - c.bottom).toLong()
        return dx * dx + dy * dy
    }

    /**
     * P6w-5: under zh-CN/zh-TW when company is empty and department is a single CJK segment ending in 队隊站办辦
     * with prefix length >= 3 after stripping suffix, move department to company and clear department;
     * do not backfill short prefixes <= 2 (北京站, 监测站, 综合办) or 团队/團隊 suffixes. Returns (company, department).
     */
    fun backfillFromDepartment(context: ParsingContext, company: String, department: String): Pair<String, String> {
        val keep = Pair(company, department)
        if (company.isNotEmpty() || department.isEmpty()) return keep
        if (context.preferredLang != "zh-CN" && context.preferredLang != "zh-TW") return keep
        if (department.any { it.isWhitespace() }) return backfillSegmentedDepartment(context, department, keep)
        if (!department.all { TextNormalizer.isCjkOrKana(it) }) return keep
        if (department.endsWith("团队") || department.endsWith("團隊")) return keep
        if (department.last() !in "队隊站办辦") return keep
        if (department.length - 1 < 3) return keep
        context.moveSource("department", "company")
        return Pair(department, "")
    }

    // Company text is larger than dept text: backfill the unique tallest qualifying segment from a multi-segment department
    private fun backfillSegmentedDepartment(
        context: ParsingContext,
        department: String,
        keep: Pair<String, String>
    ): Pair<String, String> {
        val segs = department.split(" ").filter { it.isNotBlank() }
        if (segs.size < 2) return keep
        val lines = context.sourceLineItems("department")
        val segLines = segs.mapIndexed { i, seg ->
            val matched = lines.filter { it.norm.contains(seg) }
            if (matched.size != 1) return keep
            val line = matched.first()
            if (segs.indices.any { j -> j != i && line.norm.contains(segs[j]) }) return keep
            seg to line
        }
        val candidates = segLines.withIndex().filter { (_, pair) ->
            val seg = pair.first
            seg.all { TextNormalizer.isCjkOrKana(it) } &&
                !seg.endsWith("团队") && !seg.endsWith("團隊") &&
                seg.last() in "队隊站办辦" &&
                seg.length - 1 >= 3
        }
        if (candidates.isEmpty()) return keep
        val chosen = candidates.maxByOrNull { it.value.second.height } ?: return keep
        val chosenHeight = chosen.value.second.height
        if (chosenHeight <= 0) return keep
        if (segLines.withIndex().any { it.index != chosen.index && it.value.second.height >= chosenHeight }) return keep
        val restDept = segLines.withIndex().filter { it.index != chosen.index }.joinToString(" ") { it.value.first }
        context.moveSourceIndex("department", "company", chosen.value.second.index)
        return Pair(chosen.value.first, restDept)
    }

    fun splitDepartmentFromCompany(
        company: String,
        department: String,
        preferredLang: String
    ): Pair<String, String> {
        val keep = Pair(company, department)
        if (company.isEmpty()) return keep
        val match = COMPANY_DEPT_SPLIT_REGEX.matchEntire(company.trim())
            ?: (if (preferredLang == "ja" && department.isEmpty()) PREFIX_LEGAL_DEPT_REGEX.matchEntire(company.trim()) else null) ?: return keep
        val companyPart = match.groupValues[1].trim()
        val prefixBeforeLegal = companyPart.replace(COMPANY_LEGAL_SUFFIX_REGEX, "").trim()
        val letterCount = prefixBeforeLegal.count {
            TextNormalizer.isCjkOrKana(it) || it in 'A'..'Z' || it in 'a'..'z'
        }
        if (letterCount < 2 || prefixBeforeLegal.all { it.isDigit() }) return keep
        val deptPart = match.groupValues[2].trim()
        val strippedDept = deptPart.replace(TRAILING_PARENS_REGEX, "").trim()
        val isDept = DeptTitleExtractor.isDepartmentPhrase(deptPart, preferredLang) ||
            COMPANY_DEPT_TRAILING_SUFFIXES.any { strippedDept.endsWith(it) }
        if (!isDept) return keep
        val mergedDept = when {
            department.isEmpty() -> deptPart
            department.contains(deptPart) -> department
            else -> "$deptPart $department"
        }
        return Pair(companyPart, mergedDept)
    }

    /**
     * Fallback company selection after all other fields when no legal-entity suffix or group keyword matched.
     */
    fun fallback(context: ParsingContext): String {
        val candidates = context.getUnconsumedLines().filter { item ->
            isEligibleFallbackCandidate(item.norm.trim(), context.preferredLang)
        }
        if (candidates.isEmpty()) return ""

        val chosen = candidates.sortedWith(
            compareByDescending<IndexedLine> { line ->
                val t = line.norm.trim()
                FALLBACK_ORG_PRIORITY_SUFFIXES.any { t.endsWith(it) }
            }
                .thenByDescending { it.height }
                .thenBy { if (it.height > 0) it.top else Int.MAX_VALUE }
                .thenBy { it.index }
        ).first()

        context.recordSource("company", chosen.index)
        context.markConsumed(chosen.index)
        return cleanCompanyText(chosen.norm, context.preferredLang)
    }

    internal fun isEligibleFallbackCandidate(text: String, preferredLang: String): Boolean {
        if (text.length < 2) return false
        if (text.none { it.isLetterOrDigit() || TextNormalizer.isCjkOrKana(it) }) return false
        if (text.any { it.isDigit() }) return false
        if (text.contains('@') || text.contains("www", ignoreCase = true) || text.contains("http", ignoreCase = true)) {
            return false
        }
        if (PhoneExtractor.hasExplicitPhoneOrFaxLabel(text)) return false
        val lastChar = text.lastOrNull()
        if (lastChar == '.' || lastChar == ',' || lastChar == ':' || lastChar == ';' ||
            lastChar == '。' || lastChar == '，' || lastChar == '：' || lastChar == '、'
        ) {
            return false
        }
        if (text.contains(',') || text.contains(':') || text.contains('，') || text.contains('：')) return false
        if (text.all { it.code < 128 } && text.split(Regex("""\s+""")).count { it.isNotEmpty() } > 5) {
            return false
        }
        val hasPriorityOrgSuffix = FALLBACK_ORG_PRIORITY_SUFFIXES.any {
            text.endsWith(it) && text.length > it.length
        }
        if (DeptTitleExtractor.isSingleWholeTitle(text, preferredLang) ||
            DeptTitleExtractor.isSingleWholeTitle(text, "en") ||
            (!hasPriorityOrgSuffix && DeptTitleExtractor.isDepartmentPhrase(text, "en"))
        ) {
            return false
        }
        if (preferredLang == "ja" && NUMBERED_UNIT_REGEX.matches(text)) return false
        if (AddressExtractor.isAddressStartLine(text)) return false
        return true
    }

    private fun fixLegalTypos(s: String): String {
        var res = LEGAL_TYPO_MULTI_SHIKI_REGEX.replace(s, "株式会社")
        res = LEGAL_TYPO_KABU_CHAR_REGEX.replace(res, "株式会社")
        res = LEGAL_TYPO_FIRST_KANJI_REGEX.replace(res, "株式会社")
        res = LEGAL_TYPO_KATAKANA_PREFIX_REGEX.replace(res, "株式会社")
        return res
    }

    internal fun cleanCompanyText(s: String, preferredLang: String = "ja"): String =
        cleanCompanyTextWithOfficeTail(s, preferredLang).first

    private fun cleanCompanyTextWithOfficeTail(s: String, preferredLang: String): Pair<String, String> {
        val cleaned = fixLegalTypos(s)
            .replace("エ工業", "工業")
            .replace(KATAKANA_E_BEFORE_GYO_REGEX, "工")
        if (preferredLang != "ja") return cleaned to ""
        val (trimmed, officeTail) = trimJaCompanyTail(cleaned)
        return stripExtraCompanyTail(stripAsciiLogoPrefix(trimmed)) to officeTail
    }

    private val LICENSE_TAIL_REGEX = Regex("^(\\S*?(?:株式会社|有限会社|合同会社)\\S*?)\\s*(?:\\S{2}[府県都]|北海道)?(?:知事|大臣)免許.*$")
    private val SHA_UNIT_TAIL_REGEX = Regex("^(\\S{2,}株式会社)[\\s\\u3000]+\\S{2,8}社$")
    private val BANK_DEPT_TAIL_REGEX = Regex("^(\\S{2,}銀行)\\S{2,10}(?:第\\S部|支店|営業部)$")

    internal fun stripExtraCompanyTail(s: String): String {
        val t = s.trim()
        LICENSE_TAIL_REGEX.matchEntire(t)?.let { if (it.groupValues[1].length >= 5) return it.groupValues[1] }
        SHA_UNIT_TAIL_REGEX.matchEntire(t)?.let { return it.groupValues[1] }
        BANK_DEPT_TAIL_REGEX.matchEntire(t)?.let { return it.groupValues[1] }
        return s
    }

    private fun stripAsciiLogoPrefix(s: String): String {
        val m = ASCII_LOGO_PREFIX_REGEX.matchEntire(s.trim()) ?: return s
        val prefix = m.groupValues[1]
        val rest = m.groupValues[2]
        if (prefix.uppercase() in ASCII_PREFIX_KEEP) return s
        if (Regex("^(?:株式会社|有限会社|合同会社|合資会社|研究|開発|技術|情報|総合)").containsMatchIn(rest)) return s
        if (!containsLegalEntityKeyword(rest) || rest.length < 6) return s
        return rest
    }

    private fun isValidTrimmedCompanyHead(head: String): Boolean =
        head.length >= 4 &&
            head !in OrgDictionaries.LEGAL_ENTITY_KEYWORDS &&
            containsLegalEntityKeyword(head)

    private fun trimJaCompanyTail(s: String): Pair<String, String> {
        val trimmed = s.trim()
        if (!containsLegalEntityKeyword(trimmed)) return s to ""

        val urlMatch = COMPANY_TAIL_URL_REGEX.find(trimmed)
        if (urlMatch != null) {
            val head = trimmed.substring(0, urlMatch.range.first).trimEnd { it.isWhitespace() || it == '\u3000' }
            if (!head.endsWith('(') && !head.endsWith('（') && isValidTrimmedCompanyHead(head)) {
                return head to ""
            }
        }

        val parenMatch = COMPANY_TAIL_PAREN_REGEX.matchEntire(trimmed)
        if (parenMatch != null) {
            val head = parenMatch.groupValues[1].trimEnd { it.isWhitespace() || it == '\u3000' }
            val content = parenMatch.groupValues[2].trim()
            if (content.length >= 6 && isValidTrimmedCompanyHead(head)) {
                return head to ""
            }
        }

        val officeMatch = COMPANY_TAIL_OFFICE_REGEX.matchEntire(trimmed)
        if (officeMatch != null) {
            val head = officeMatch.groupValues[1].trimEnd { it.isWhitespace() || it == '\u3000' }
            val tail = officeMatch.groupValues[2]
            if (tail.length in 2..12 &&
                tail.none { it.isDigit() } &&
                COMPANY_TAIL_OFFICE_SUFFIXES.any { tail.endsWith(it) } &&
                isValidTrimmedCompanyHead(head)
            ) {
                return head to tail
            }
        }

        return s to ""
    }

    fun containsLegalEntityKeyword(line: String): Boolean {
        val normalized = fixLegalTypos(line)
        for (kw in OrgDictionaries.LEGAL_ENTITY_KEYWORDS) {
            if (kw.all { it.code < 128 }) {
                if (Regex("""(?i)(?:^|[\s,(&])${Regex.escape(kw)}(?:$|[\s,.)])""").containsMatchIn(normalized)) return true
            } else {
                if (normalized.contains(kw)) return true
            }
        }
        return false
    }

    private fun containsGroupEntityKeyword(line: String): Boolean {
        for (kw in OrgDictionaries.GROUP_ENTITY_KEYWORDS) {
            if (kw.all { it.code < 128 }) {
                if (Regex("""(?i)${WB}${Regex.escape(kw)}${WB}""").containsMatchIn(line)) return true
            } else {
                if (line.contains(kw)) return true
            }
        }
        return false
    }
}
