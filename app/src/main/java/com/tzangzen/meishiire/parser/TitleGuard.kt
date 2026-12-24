package com.tzangzen.meishiire.parser

// Filter noisy items where local AI put a department fragment into title
object TitleGuard {

    private val NORM_REGEX = Regex("""[\s,，、/／・·-]+""")
    private val TITLE_WORD_REGEX = Regex(
        """長|役|主任|主幹|リーダ|マネ[ー]?ジャ|代理|担当|顧問|取締|理事|補佐|係長|員|Manager|Director|President|CEO|Engineer|Officer|Head|Chief|Lead|代表|社長|技師|主査|主事|参事|フェロー|アシスタント|スペシャリスト|エンジニア""",
        RegexOption.IGNORE_CASE
    )
    private val DEPT_SUFFIX_REGEX = Regex(
        """(?:部|課|室|所|グループ|チーム|センター|本部|Gr|係|科|支店|支社|営業)$"""
    )
    private val QUALIFICATION_REGEX = Regex(
        """士|技術者|管理者|資格|検定|認定|免許|アドバイザー|プランナー|アナリスト|診断士|マイスター"""
    )
    private val FALLBACK_DIGIT_REGEX = Regex("""[0-9０-９]""")
    private val FALLBACK_CORP_REGEX = Regex("""株式会社|有限会社|合同会社""")
    private val FALLBACK_TITLE_SUFFIX_REGEX = Regex(
        """(?:取締役|部長|次長|課長|所長|室長|店長|係長|班長|主任|主査|主幹|代表|社長|会長|理事|顧問|担当部長|担当課長|マネージャー?|マネジャー|リーダー?)$"""
    )
    private val QUAL_REGEX = Regex(
        """監理技術者|監期技術者|労曲安全コンサルタント|第[一二三]種電気主任技術者|技術士|労働安全コンサルタント|コンクリート診断士|宅地建物取引士|管理業務主任者|一級建築士|二級建築士|一級土木|二級土木|一級|二級|1級|2級|JSTQB|認定|測量士|主任技士|フェロー|AFP|RCCM|施工管理技士|技能士|電気工事士|組立士"""
    )
    private val JAPANESE_CHAR_REGEX = Regex("[\u3040-\u30ff\u4e00-\u9fff]")
    private val MULTI_WORD_EN_REGEX = Regex(
        """^(?=.{10,}$)[A-Za-z][A-Za-z.,&'/()\-]*(?: [A-Za-z.,&'/()\-]+)+$"""
    )

    fun stripQualTail(title: String): String {
        if (title.isEmpty()) return ""
        val truncated = title.split('\n').map { line ->
            val m = QUAL_REGEX.find(line)
            if (m != null && m.range.first >= 2) line.substring(0, m.range.first).trimEnd('兼') else line
        }
        val kept = truncated.filter { QUAL_REGEX.find(it)?.range?.first != 0 }
        val lines = if (kept.isNotEmpty()) kept else truncated
        if (lines.none { JAPANESE_CHAR_REGEX.containsMatchIn(it) }) {
            return lines.joinToString("\n")
        }
        val nonEn = lines.filterNot { MULTI_WORD_EN_REGEX.matches(it.trim()) }
        return (if (nonEn.isNotEmpty()) nonEn else lines).joinToString("\n")
    }

    private fun norm(s: String): String = NORM_REGEX.replace(s, "")

    fun guard(titles: List<String>, department: String, ocrText: String = ""): List<String> {
        if (titles.isEmpty()) return emptyList()
        val normDept = norm(department)
        val filtered = titles.filter { t ->
            val nt = norm(t)
            when {
                nt.isEmpty() -> true
                TITLE_WORD_REGEX.containsMatchIn(nt) -> true
                department.isNotEmpty() && normDept.contains(nt) -> false
                DEPT_SUFFIX_REGEX.containsMatchIn(nt) -> false
                else -> true
            }
        }
        if (
            filtered.isNotEmpty() &&
            ocrText.isNotBlank() &&
            filtered.none { TITLE_WORD_REGEX.containsMatchIn(norm(it)) } &&
            filtered.all { QUALIFICATION_REGEX.containsMatchIn(norm(it)) }
        ) {
            val candidates = ocrText.lineSequence()
                .map { it.trim() }
                .filter { line ->
                    line.isNotEmpty() &&
                        line.length <= 14 &&
                        !FALLBACK_DIGIT_REGEX.containsMatchIn(line) &&
                        !FALLBACK_CORP_REGEX.containsMatchIn(line) &&
                        !QUALIFICATION_REGEX.containsMatchIn(line) &&
                        FALLBACK_TITLE_SUFFIX_REGEX.containsMatchIn(line)
                }
                .distinct()
                .toList()
            if (candidates.size == 1) return candidates
        }
        return filtered
    }
}
