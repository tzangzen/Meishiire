package com.tzangzen.meishiire.parser

data class SanitizedNameResult(
    val lastName: String,
    val firstName: String,
    val lastNameKana: String,
    val firstNameKana: String,
    val nameConfidence: String,
    val isContaminated: Boolean
)

object NameSanitizer {

    val INSTITUTION_KEYWORDS = setOf(
        "病院", "医院", "クリニック", "診療所", "clinic", "hospital",
        "大学", "学院", "学校", "高校", "中学校", "小学校", "研究所", "研究室", "学園",
        "university", "college", "institute", "laboratory",
        "市役所", "役所", "区役所", "町役場", "村役場", "省", "庁", "裁判所", "警察署", "消防署",
        "事務所", "オフィス", "協会", "組合", "連合", "財団", "社団", "法人", "学会", "機構",
        "center", "centre", "association", "foundation",
        "銀行", "金庫", "信託", "証券", "bank"
    )

    private val CHINESE_COMMON_SURNAMES = setOf(
        "李", "王", "张", "張", "刘", "劉", "陈", "陳", "杨", "楊", "赵", "趙", "黄", "黃", "周", "吴", "吳",
        "徐", "孙", "孫", "胡", "朱", "高", "林", "何", "郭", "马", "馬", "罗", "羅",
        "梁", "宋", "郑", "鄭", "谢", "謝", "韩", "韓", "唐", "冯", "馮", "于", "董", "萧", "蕭",
        "程", "曹", "袁", "邓", "鄧", "许", "許", "傅", "沈", "曾", "彭", "吕", "呂",
        "苏", "蘇", "卢", "盧", "蒋", "蔣", "蔡", "贾", "賈", "丁", "魏", "薛", "叶", "葉", "阎", "閻",
        "余", "潘", "杜", "戴", "夏", "钟", "鍾", "汪", "田", "任", "姜",
        "范", "方", "石", "姚", "谭", "譚", "廖", "邹", "鄒", "熊", "金", "陆", "陸",
        "郝", "孔", "白", "崔", "康", "毛", "邱", "秦", "江", "史",
        "顾", "顧", "侯", "邵", "孟", "龙", "龍", "万", "萬", "段", "漕", "钱", "錢", "汤", "湯",
        "尹", "黎", "易", "常", "武", "乔", "喬", "贺", "賀", "赖", "賴", "龚", "龔", "文", "南"
    )

    private val CHINESE_COMPOUND_SURNAMES = setOf(
        "欧阳", "歐陽", "司马", "司馬", "上官", "诸葛", "諸葛", "东方", "東方", "皇甫", "尉迟", "尉遲", "公孙", "公孫", "令狐", "端木"
    )

    fun isCJKCharacter(c: Char): Boolean {
        val ub = java.lang.Character.UnicodeBlock.of(c)
        return ub === java.lang.Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS ||
                ub === java.lang.Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS_EXTENSION_A ||
                ub === java.lang.Character.UnicodeBlock.CJK_COMPATIBILITY_IDEOGRAPHS ||
                ub === java.lang.Character.UnicodeBlock.HIRAGANA ||
                ub === java.lang.Character.UnicodeBlock.KATAKANA
    }

    fun stripLatinAnnotation(rawName: String): String {
        val trimmed = rawName.trim()
        if (trimmed.isEmpty()) return ""

        val hasCJK = trimmed.any { isCJKCharacter(it) }
        val hasLatin = trimmed.any { it in 'a'..'z' || it in 'A'..'Z' }

        if (hasCJK && hasLatin) {
            val withoutLatin = trimmed.replace(Regex("""[A-Za-z.,'-]+"""), "").trim()
            return withoutLatin.replace(Regex("""\s+"""), " ")
        }

        return trimmed
    }

    fun splitChineseNameIfApplicable(lastName: String, firstName: String): Pair<String, String> {
        val cleanLast = lastName.trim()
        val cleanFirst = firstName.trim()

        if (cleanFirst.isNotEmpty() || cleanLast.length < 2 || cleanLast.length > 4) {
            return Pair(cleanLast, cleanFirst)
        }

        if (!cleanLast.all { isCJKCharacter(it) }) {
            return Pair(cleanLast, cleanFirst)
        }

        if (cleanLast.length >= 3) {
            val prefix2 = cleanLast.substring(0, 2)
            if (CHINESE_COMPOUND_SURNAMES.contains(prefix2)) {
                return Pair(prefix2, cleanLast.substring(2))
            }
        }

        val prefix1 = cleanLast.substring(0, 1)
        if (CHINESE_COMMON_SURNAMES.contains(prefix1)) {
            return Pair(prefix1, cleanLast.substring(1))
        }

        return Pair(cleanLast, cleanFirst)
    }

    fun isContaminated(fullName: String, company: String = ""): Boolean {
        val cleanName = fullName.replace(Regex("""\s+"""), "")
        if (cleanName.isEmpty()) return false

        if (cleanName.any { it.isDigit() } || cleanName.contains("@")) {
            return true
        }

        val lowerName = cleanName.lowercase()
        for (kw in OrgDictionaries.LEGAL_ENTITY_KEYWORDS) {
            val normKw = kw.trim().lowercase()
            if (normKw.isNotEmpty() && lowerName.contains(normKw)) return true
        }

        for (inst in INSTITUTION_KEYWORDS) {
            val normInst = inst.trim().lowercase()
            if (normInst.isNotEmpty() && lowerName.contains(normInst)) return true
        }

        val cleanComp = company.replace(Regex("""\s+"""), "")
        if (cleanComp.isNotEmpty() && cleanName.length >= 2 && cleanComp.length >= 2) {
            val compLower = cleanComp.lowercase()
            if (compLower.contains(lowerName) || lowerName.contains(compLower)) return true
        }

        return false
    }

    fun sanitizeAndFallback(
        aiLastName: String,
        aiFirstName: String,
        aiLastNameKana: String,
        aiFirstNameKana: String,
        aiConfidence: String,
        company: String,
        ruleLastName: String,
        ruleFirstName: String,
        ruleLastNameKana: String,
        ruleFirstNameKana: String,
        ruleConfidence: String,
        preferredLang: String = "ja"
    ): SanitizedNameResult {
        var cAiLast = stripLatinAnnotation(aiLastName)
        var cAiFirst = stripLatinAnnotation(aiFirstName)
        val splitAi = splitChineseNameIfApplicable(cAiLast, cAiFirst)
        cAiLast = splitAi.first
        cAiFirst = splitAi.second

        var cRuleLast = stripLatinAnnotation(ruleLastName)
        var cRuleFirst = stripLatinAnnotation(ruleFirstName)
        val splitRule = splitChineseNameIfApplicable(cRuleLast, cRuleFirst)
        cRuleLast = splitRule.first
        cRuleFirst = splitRule.second

        val ruleHasCJK = (cRuleLast + cRuleFirst).any { isCJKCharacter(it) }
        val aiIsPureLatin = (cAiLast + cAiFirst).isNotEmpty() && (cAiLast + cAiFirst).all { it in 'a'..'z' || it in 'A'..'Z' || it.isWhitespace() || it in ".,'-" }

        // Guard 1: when English is not preferred, fall back to rule Han name if AI returned Latin-only
        if (preferredLang != "en" && ruleHasCJK && aiIsPureLatin) {
            return SanitizedNameResult(
                lastName = cRuleLast,
                firstName = cRuleFirst,
                lastNameKana = ruleLastNameKana,
                firstNameKana = ruleFirstNameKana,
                nameConfidence = ruleConfidence,
                isContaminated = true
            )
        }

        // Guard 2: fall back to complete rule name if AI dropped the surname (empty last, non-empty first)
        if (cAiLast.isEmpty() && cAiFirst.isNotEmpty() && cRuleLast.isNotEmpty()) {
            return SanitizedNameResult(
                lastName = cRuleLast,
                firstName = cRuleFirst,
                lastNameKana = ruleLastNameKana,
                firstNameKana = ruleFirstNameKana,
                nameConfidence = ruleConfidence,
                isContaminated = true
            )
        }

        val aiFullName = (cAiLast + cAiFirst).trim()
        if (aiFullName.isNotEmpty() && !isContaminated(aiFullName, company)) {
            return SanitizedNameResult(
                lastName = cAiLast,
                firstName = cAiFirst,
                lastNameKana = if (preferredLang == "ja") aiLastNameKana else "",
                firstNameKana = if (preferredLang == "ja") aiFirstNameKana else "",
                nameConfidence = aiConfidence,
                isContaminated = false
            )
        }

        val ruleFullName = (cRuleLast + cRuleFirst).trim()
        if (ruleFullName.isNotEmpty() && !isContaminated(ruleFullName, company)) {
            return SanitizedNameResult(
                lastName = cRuleLast,
                firstName = cRuleFirst,
                lastNameKana = if (preferredLang == "ja") ruleLastNameKana else "",
                firstNameKana = if (preferredLang == "ja") ruleFirstNameKana else "",
                nameConfidence = ruleConfidence,
                isContaminated = true
            )
        }

        return SanitizedNameResult(
            lastName = "",
            firstName = "",
            lastNameKana = "",
            firstNameKana = "",
            nameConfidence = "low",
            isContaminated = true
        )
    }
}
