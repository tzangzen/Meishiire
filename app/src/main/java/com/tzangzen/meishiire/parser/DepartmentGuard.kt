package com.tzangzen.meishiire.parser

object DepartmentGuard {

    // 截断本地AI误拼在部门尾部的职位串（取最靠前的“部门词＋职位词”切点，不含“兼”单字分支以免误伤兼任部门）
    private val TRAILING_TITLE_REGEX = Regex(
        """^(.*?(?:部|課|室|所|センター|グループ|チーム|G|科|係|局|本部|工場|支社|支店|事業部|営業所|研究所|事務所|ラボ))(?:取締役|執行役員|理事|部長|副部長|次長|課長|副課長|係長|主任|主幹|主査|主席|室長|所長|センター長|工場長|支店長|リーダー|マネージャー|マネジャー|統括|代理|担当|兼務).*$"""
    )

    // 预编译部门后缀扩展所用正则，避免每次调用重复编译
    private val LINE_SPLIT_REGEX = Regex("""\r?\n""")
    private val EXTEND_NORM_REGEX = Regex("""[\s,，、/／・·-]+""")
    private val EXTEND_SUFFIX_REGEX = Regex(
        """(?:部|課|室|グループ|チーム|Gr|G|科|係|センター|事業所|営業所)$"""
    )
    private val EXTEND_FORBIDDEN_REGEX = Regex(
        """[0-9０-９A-Za-z@:：〒.．]|株式会社|有限|様"""
    )

    fun guard(department: String): String {
        if (department.isEmpty()) return department
        val match = TRAILING_TITLE_REGEX.matchEntire(department) ?: return department
        val head = match.groupValues[1]
        return head.ifEmpty { department }
    }

    private fun norm(s: String): String = EXTEND_NORM_REGEX.replace(s, "")

    private fun canAppend(rawLine: String, normLine: String): Boolean {
        if (normLine.length !in 2..22) return false
        if (!EXTEND_SUFFIX_REGEX.containsMatchIn(normLine)) return false
        if (EXTEND_FORBIDDEN_REGEX.containsMatchIn(rawLine)) return false
        if (normLine.endsWith("長") || normLine.endsWith("員")) return false
        if (normLine.contains("主任") || normLine.contains("担当")) return false
        return true
    }

    fun extend(department: String, ocrText: String): String {
        if (department.isBlank() || ocrText.isBlank()) return department
        val normDept = norm(department)
        if (normDept.isEmpty()) return department

        val lines = ocrText.split(LINE_SPLIT_REGEX).map { it.trim() }
        val startIdx = lines.indexOfFirst { line ->
            val n = norm(line)
            n.endsWith(normDept) && n.length <= normDept.length + 10
        }
        if (startIdx < 0) return department

        val sb = StringBuilder(department)
        val endIdx = minOf(startIdx + 2, lines.lastIndex)
        for (i in (startIdx + 1)..endIdx) {
            val rawLine = lines[i]
            val normLine = norm(rawLine)
            if (!canAppend(rawLine, normLine)) break
            sb.append(normLine)
        }
        return sb.toString()
    }
}
