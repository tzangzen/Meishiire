package com.tzangzen.meishiire.parser

// 过滤本地AI把部门片段当职位填入的噪声项
object TitleGuard {

    private val NORM_REGEX = Regex("""[\s,，、/／・·-]+""")
    private val TITLE_WORD_REGEX = Regex(
        """長|役|主任|主幹|リーダ|マネ[ー]?ジャ|代理|担当|顧問|取締|理事|補佐|係長|員|Manager|Director|President|CEO|Engineer|Officer|Head|Chief|Lead|代表|社長|技師|主査|主事|参事|フェロー|アシスタント|スペシャリスト|エンジニア""",
        RegexOption.IGNORE_CASE
    )
    private val DEPT_SUFFIX_REGEX = Regex(
        """(?:部|課|室|所|グループ|チーム|センター|本部|Gr|係|科|支店|支社|営業)$"""
    )

    private fun norm(s: String): String = NORM_REGEX.replace(s, "")

    fun guard(titles: List<String>, department: String): List<String> {
        if (titles.isEmpty()) return emptyList()
        val normDept = norm(department)
        return titles.filter { t ->
            val nt = norm(t)
            when {
                nt.isEmpty() -> true
                TITLE_WORD_REGEX.containsMatchIn(nt) -> true
                department.isNotEmpty() && normDept.contains(nt) -> false
                DEPT_SUFFIX_REGEX.containsMatchIn(nt) -> false
                else -> true
            }
        }
    }
}
