package com.tzangzen.meishiire.parser

object CompanyExtractor {
    data class Candidate(
        val item: IndexedLine,
        val isLegal: Boolean,
        val hasCjk: Boolean,
        val isLatinOnly: Boolean
    )

    fun extract(context: ParsingContext): String {
        val candidates = mutableListOf<Candidate>()
        for (item in context.getUnconsumedLines()) {
            val text = item.norm
            val isLegal = containsLegalEntityKeyword(text)
            // 集团词行若是整段职位，不当公司候选
            val isGroup = !isLegal &&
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

        return chosen.item.norm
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

    /**
     * 当无法通过法人后缀或集团词提取公司名时，在所有其他字段提取完成后兜底选择公司名行。
     */
    fun fallback(context: ParsingContext): String {
        val candidates = context.getUnconsumedLines().filter { item ->
            isEligibleFallbackCandidate(item.norm.trim(), context.preferredLang)
        }
        if (candidates.isEmpty()) return ""

        val chosen = candidates.sortedWith(
            compareByDescending<IndexedLine> { it.height }
                .thenBy { if (it.height > 0) it.top else Int.MAX_VALUE }
                .thenBy { it.index }
        ).first()

        context.recordSource("company", chosen.index)
        context.markConsumed(chosen.index)
        return chosen.norm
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
        if (DeptTitleExtractor.isSingleWholeTitle(text, preferredLang) ||
            DeptTitleExtractor.isSingleWholeTitle(text, "en") ||
            DeptTitleExtractor.isDepartmentPhrase(text, "en")
        ) {
            return false
        }
        if (AddressExtractor.isAddressStartLine(text)) return false
        return true
    }

    fun containsLegalEntityKeyword(line: String): Boolean {
        for (kw in OrgDictionaries.LEGAL_ENTITY_KEYWORDS) {
            if (kw.all { it.code < 128 }) {
                if (Regex("""(?i)(?:^|[\s,(&])${Regex.escape(kw)}(?:$|[\s,.)])""").containsMatchIn(line)) return true
            } else {
                if (line.contains(kw)) return true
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
