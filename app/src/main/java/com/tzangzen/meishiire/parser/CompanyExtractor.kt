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

    fun extract(context: ParsingContext): String {
        val unconsumed = context.getUnconsumedLines()
        val candidates = mutableListOf<Candidate>()
        for (item in unconsumed) {
            val text = item.norm
            val trimmed = text.trim()
            val isLegal = containsLegalEntityKeyword(text) && !trimmed.endsWith("会社内")
            val isGroupDeptLine =
                (trimmed.endsWith("グループ") || trimmed.endsWith("チーム")) &&
                GROUP_DEPT_FUNCTION_WORDS.any { trimmed.contains(it) }
            // 集团词行若是整段职位或职能グループ/チーム部门行，不当公司候选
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
                // 优先语言契合度判定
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

        // 丢弃其他同类候选（如另一种语言的公司名或集团名行），避免被后续姓名/部门误识
        for (cand in candidates) {
            context.markConsumed(cand.item.index)
        }

        return cleanCompanyText(chosen.item.norm)
    }

    /**
     * P6w-5：zh-CN/zh-TW 下公司栏为空、部门为单段 CJK 且以 队隊站办辦 结尾、去掉词尾后前缀 ≥3 字时，
     * 部门回填为公司、部门清空；前缀 ≤2 字（北京站、监测站、综合办）和 团队／團隊 结尾不回填。返回 (公司, 部门)。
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

    // 公司行字号大于部门行：多段 department 中取唯一最高且符合单段规则的段回填为公司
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
     * 当无法通过法人后缀或集团词提取公司名时，在所有其他字段提取完成后兜底选择公司名行。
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
        return cleanCompanyText(chosen.norm)
    }

    private fun isEligibleFallbackCandidate(text: String, preferredLang: String): Boolean {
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

    private fun cleanCompanyText(s: String): String =
        fixLegalTypos(s)
            .replace("エ工業", "工業")
            .replace(KATAKANA_E_BEFORE_GYO_REGEX, "工")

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
                if (Regex("""(?i)\b${Regex.escape(kw)}\b""").containsMatchIn(line)) return true
            } else {
                if (line.contains(kw)) return true
            }
        }
        return false
    }
}
