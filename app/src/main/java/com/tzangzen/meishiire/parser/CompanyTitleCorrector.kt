package com.tzangzen.meishiire.parser

data class CorrectedCompanyTitleResult(
    val company: String,
    val department: String,
    val titles: List<String>,
    val isUncertain: Boolean = false,
    val uncertainFields: Set<String> = emptySet()
)

object CompanyTitleCorrector {

    // 企业独立认证标识（整项完全匹配），不作为头衔或部门
    private val CERT_FULL_MATCH_REGEX = Regex(
        """^(?:CERTIFIED|P-MARK|プライバシーマーク|TÜV|TUV|ISMS|(?:ISO(?:/IEC)?|JIS\s*Q)\s*\d+(?:[-\s:]\d+)?)$""",
        RegexOption.IGNORE_CASE
    )

    private fun isEnterpriseCertification(item: String): Boolean {
        val trimmed = item.trim()
        return CERT_FULL_MATCH_REGEX.matches(trimmed)
    }

    private val LEGAL_FORMS = listOf(
        "株式会社", "（株）", "㈱", "(株)", "有限会社", "（有）", "合同会社", "合資会社",
        "一般社団法人", "公益社団法人", "一般財団法人", "公益財団法人", "学校法人",
        "医療法人", "社会福祉法人", "特定非営利活動法人", "国立大学法人", "銀行", "信託銀行", "信用金庫", "信用組合", "農協", "独立行政法人",
        "有限公司", "股份有限公司", "有限责任公司",
        "Inc.", "Corp.", "Corporation", "Co., Ltd.", "Co.,Ltd.", "Ltd.", "LLC", "LLP",
        "GmbH", "AG", "S.A.", "S.L.", "B.V.", "Pty Ltd"
    )

    private val DEPT_SUFFIX_REGEX = Regex(
        """.*?(?:部|課|室|事業部|本部|センター|Division|Department|Dept\.|Team|Group)$""",
        RegexOption.IGNORE_CASE
    )

    private val PURE_TITLES = listOf(
        "代表取締役社長", "代表取締役", "取締役", "社長", "会長", "専務", "常務",
        "部長", "次長", "課長", "係長", "主任", "室長", "支店長",
        "Manager", "General Manager", "Director", "Managing Director", "Executive Director",
        "CEO", "COO", "CFO", "CTO", "CIO", "CMO", "VP", "President",
        "总经理", "副总经理", "經理", "協理", "總監", "總裁", "執行長"
    )

    private val PURE_DEPTS = listOf(
        "営業部", "総務部", "人事部", "経理部", "開発部", "技術部", "企画部", "製造部",
        "Sales Department", "Marketing Department", "Engineering Department",
        "Human Resources", "Finance Department"
    )

    fun correct(rawCompany: String, rawDepartment: String, rawTitles: List<String>): CorrectedCompanyTitleResult {
        var comp = rawCompany.trim()
        var dept = rawDepartment.trim()
        val titlesList = rawTitles.filter { !isEnterpriseCertification(it) }.toMutableList()
        if (isEnterpriseCertification(dept)) {
            dept = ""
        }
        val uncertain = mutableSetOf<String>()

        // 4.1.3: 公司名夹部门拆分
        if (dept.isEmpty() && comp.isNotEmpty()) {
            // 优先检查是否有显式空格分隔
            val parts = comp.split(Regex("""\s+"""))
            if (parts.size >= 2) {
                // 查找属于部门的起始分段，支持多级复合部门（如“土木国際支店 営業部”）
                val deptStartIndex = parts.indexOfFirst { p ->
                    DEPT_SUFFIX_REGEX.containsMatchIn(p) || p.contains("支店") || p.contains("営業所") || p.contains("部") || p.contains("課") || p.contains("室")
                }
                if (deptStartIndex > 0) {
                    dept = parts.subList(deptStartIndex, parts.size).joinToString(" ")
                    comp = parts.subList(0, deptStartIndex).joinToString(" ")
                } else {
                    val last = parts.last()
                    if (DEPT_SUFFIX_REGEX.containsMatchIn(last) || last.contains("支店") || last.contains("営業所") || last.contains("部") || last.contains("課") || last.contains("室")) {
                        dept = last
                        comp = parts.dropLast(1).joinToString(" ")
                    }
                }
            } else {
                // 无空格时，检查后置法人或紧贴部门的情况
                val legalHit = LEGAL_FORMS.firstOrNull { comp.contains(it) }
                if (legalHit != null) {
                    val hitIdx = comp.indexOf(legalHit)
                    val afterLegal = comp.substring(hitIdx + legalHit.length).trim()
                    // 仅当法人形式不在开头（即后置法人，如“某某株式会社 営業部/営業所”）时，法人后面的文本才能安全作为部门
                    if (hitIdx > 0 && afterLegal.isNotEmpty() && (DEPT_SUFFIX_REGEX.containsMatchIn(afterLegal) || afterLegal.contains("支店") || afterLegal.contains("営業所") || afterLegal.contains("部") || afterLegal.contains("課") || afterLegal.contains("室"))) {
                        dept = afterLegal
                        comp = comp.substring(0, hitIdx + legalHit.length).trim()
                    }
                }
            }
        }

        // 同步截断：若 comp 尾部包含 dept（无论 dept 是原始传入还是拆分得出），截除尾部避免残留（#53）
        if (dept.isNotEmpty() && comp.isNotEmpty() && comp != dept) {
            if (comp.endsWith(" $dept")) {
                comp = comp.substring(0, comp.length - dept.length - 1).trim()
            } else if (comp.endsWith(dept)) {
                comp = comp.substring(0, comp.length - dept.length).trim()
            }
        }

        // 4.1.4: 公司名含电话、邮箱、网址、地址片段截断
        val cutRegex = Regex("""(?i)(?:TEL|FAX|Tel|Fax|電話|ファックス|E-mail|Email|メール|URL|HP|http|www|@|〒)""")
        val cutMatch = cutRegex.find(comp)
        if (cutMatch != null) {
            comp = comp.substring(0, cutMatch.range.first).trim()
            uncertain.add("company")
        }

        if (comp.length > 80) uncertain.add("company")

        // 4.2.3: 多个头衔的分隔拆分
        val expandedTitles = mutableListOf<String>()
        for (t in titlesList) {
            val cleaned = t.trim()
            if (cleaned.isEmpty()) continue
            if (cleaned == "代表取締役社長") {
                expandedTitles.add(cleaned)
                continue
            }
            val splits = cleaned.split(Regex("""(?:\s*[／/|、\n]\s*|\s+兼\s+)"""))
            for (part in splits) {
                val p = part.trim()
                if (p.isNotEmpty() && !isEnterpriseCertification(p) && !expandedTitles.contains(p)) {
                    expandedTitles.add(p)
                }
            }
        }

        // 部门内残留头衔去重（#55）：若部门尾部或整段与已识别头衔重合，将该头衔从部门中剔除
        for (t in expandedTitles) {
            if (dept == t) {
                dept = ""
            } else if (dept.endsWith(" $t")) {
                dept = dept.substring(0, dept.length - t.length - 1).trim()
            } else if (dept.endsWith(t) && dept.length > t.length) {
                val prefix = dept.substring(0, dept.length - t.length)
                // 仅当前缀是以部门词尾结束时安全截断（例如 "営業部部長" -> "営業部"）
                if (prefix.endsWith("部") || prefix.endsWith("課") || prefix.endsWith("室") || prefix.endsWith("Team") || prefix.endsWith("Group")) {
                    dept = prefix.trim()
                }
            }
        }

        // 4.2.4: 部门与头衔混淆纠正
        val isExactPureTitle = PURE_TITLES.contains(dept)
        val endsWithTitle = PURE_TITLES.any { pt -> dept.endsWith(" $pt") }
        val hasOrgPrefix = dept.contains("部") || dept.contains("課") || dept.contains("室") ||
            dept.contains("Team", ignoreCase = true) || dept.contains("Department", ignoreCase = true)

        if (dept.isNotEmpty() && (isExactPureTitle || (endsWithTitle && !hasOrgPrefix))) {
            if (!expandedTitles.contains(dept)) {
                expandedTitles.add(dept)
            }
            dept = ""
        }

        if (dept.isEmpty()) {
            val deptCandidate = expandedTitles.firstOrNull { title ->
                PURE_DEPTS.contains(title) ||
                    (DEPT_SUFFIX_REGEX.matches(title) && !PURE_TITLES.contains(title))
            }
            if (deptCandidate != null) {
                dept = deptCandidate
                expandedTitles.remove(deptCandidate)
            }
        }

        for (t in expandedTitles) {
            if (t.length > 40) uncertain.add("titles")
        }

        return CorrectedCompanyTitleResult(
            company = comp,
            department = dept,
            titles = expandedTitles,
            isUncertain = uncertain.isNotEmpty(),
            uncertainFields = uncertain
        )
    }
}
