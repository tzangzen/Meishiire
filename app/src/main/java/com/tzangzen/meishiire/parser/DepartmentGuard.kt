package com.tzangzen.meishiire.parser

import java.text.Normalizer

object DepartmentGuard {

    // Truncate title suffixes accidentally glued to department by local AI (cut at earliest dept+title boundary; omit standalone "兼" to preserve concurrent departments)
    private val TRAILING_TITLE_REGEX = Regex(
        """^(.*?(?:部|課|室|所|センター|グループ|チーム|G|科|係|局|本部|工場|支社|支店|事業部|営業所|研究所|事務所|ラボ))(?:取締役|執行役員|理事|部長|副部長|次長|課長|副課長|係長|主任|主幹|主査|主席|室長|所長|センター長|工場長|支店長|リーダー|マネージャー|マネジャー|統括|代理|担当|兼務).*$"""
    )

    // Precompile regexes for department suffix extension to avoid recompiling per call
    private val LINE_SPLIT_REGEX = Regex("""\r?\n""")
    private val EXTEND_NORM_REGEX = Regex("""[\s,，、/／・·-]+""")
    private val EXTEND_SUFFIX_REGEX = Regex(
        """(?:部|課|室|グループ|チーム|Gr|G|科|係|センター|事業所|営業所)$"""
    )
    private val EXTEND_FORBIDDEN_REGEX = Regex(
        """[0-9０-９A-Za-z@:：〒.．]|株式会社|有限|様"""
    )

    private val KANA_REGEX = Regex("""[ぁ-ゖァ-ヺ]""")
    private val FIX_DOT_REGEX = Regex(
        """(?<=[ぁ-ゖァ-ヺー一-\u9FFFA-Za-z])[·•∙](?=[ぁ-ゖァ-ヺー一-\u9FFFA-Za-z])"""
    )
    private const val UNIT_PATTERN =
        """事業部|事業所|事業室|本部|支店|支社|工場|センター|グループ|チーム|部|課|室|所|科|局|係"""
    private val UNIT_REGEX = Regex(UNIT_PATTERN)
    private val UNIT_END_REGEX = Regex("""(?:$UNIT_PATTERN)$""")
    private val END_REGEX = Regex(
        """(長(代理)?兼?|リーダー?|マネ[ー]?ジャー?|担当|専任|主務|主任|主査|主事)$"""
    )
    private val DUP_TEAM_GROUP_REGEX = Regex("""(グループ|チーム)\1$""")
    private val TAIL_BRACKET_REGEX = Regex("""\s*[\[［][^\]］]*[\]］]$""")
    private val TAIL_DUP_BU_KA_REGEX = Regex("""(部|課)\1+$""")
    private val TAIL_DUP_CHOON_REGEX = Regex("""ー{2,}$""")
    private val TAIL_INQUIRY_REGEX = Regex("""(?:お問い合わせ|お問合せ)[:：].*$""")

    fun cleanTail(department: String): String {
        if (department.isEmpty()) return department
        var s = department
        val bracketMatch = TAIL_BRACKET_REGEX.find(s)
        if (bracketMatch != null) {
            val prefix = s.substring(0, bracketMatch.range.first)
            if (prefix.isNotEmpty() && '[' !in prefix && '［' !in prefix) {
                s = prefix
            }
        }
        s = TAIL_DUP_BU_KA_REGEX.replace(s, "$1")
        s = TAIL_DUP_CHOON_REGEX.replace(s, "ー")
        s = TAIL_INQUIRY_REGEX.replace(s, "")
        if (s.endsWith("本社")) {
            val trimmed = s.removeSuffix("本社").trimEnd()
            if (trimmed.length >= 4) s = trimmed
        }
        if (s.startsWith("本社")) {
            val trimmed = s.removePrefix("本社").trimStart()
            if (trimmed.length >= 4 &&
                !trimmed.startsWith("工場") &&
                !trimmed.startsWith("事業所") &&
                !trimmed.startsWith("ビジネス")
            ) {
                s = trimmed
            }
        }
        return s.ifEmpty { department }
    }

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

    private fun nfkc(s: String): String = Normalizer.normalize(s, Normalizer.Form.NFKC)

    /** Normalize half-width/unusual middle dots to full-width 「・」 on Japanese cards */
    fun fixDot(value: String, ocrText: String): String {
        if (value.isEmpty() || !KANA_REGEX.containsMatchIn(ocrText)) return value
        return FIX_DOT_REGEX.replace(value, "・")
    }

    /** Strip title suffix accidentally glued to department tail; returns (newDept, strippedTail) */
    fun splitDept(department: String, title: String = ""): Pair<String, String> {
        val s = nfkc(department).replace(" ", "")
        val s2 = DUP_TEAM_GROUP_REGEX.replace(s, "$1")
        val m = END_REGEX.find(s2)
        if (m != null) {
            val stem = s2.substring(0, m.range.first)
            val cuts = UNIT_REGEX.findAll(stem)
                .map { it.range.last + 1 }
                .filter { it < stem.length }
                .toList()
            val unitEnd = UNIT_END_REGEX.containsMatchIn(stem)
            val endWord = m.value
            if (unitEnd && (endWord[0] in "専主" || (endWord[0] in "リマ担" && !stem.endsWith("チーム") && !stem.endsWith("グループ")))) {
                return stem to endWord
            }
            if (cuts.isNotEmpty()) {
                val cutAt = cuts.last()
                return s2.substring(0, cutAt) to s2.substring(cutAt)
            }
            if (endWord.startsWith("長")) {
                return "" to s2
            }
        }
        // Match prototype: UNIT.search(prefix + '$') is None is always false when unitEnd is true, so trailing チーム/グループ is not stripped
        return (if (s2 != s) s2 else department) to ""
    }

    /** Backfill or complete the first title line when the stripped tail ends with a title suffix */
    fun backfill(titles: List<String>, cut: String): List<String> {
        if (cut.isEmpty() || !END_REGEX.containsMatchIn(cut)) return titles
        if (titles.isEmpty()) return listOf(cut)
        val firstNorm = nfkc(titles[0]).replace(" ", "")
        if (firstNorm.length < cut.length && cut.endsWith(firstNorm)) {
            return listOf(cut) + titles.drop(1)
        }
        return titles
    }

    /** Strip duplicated title prefix from department tail (after a unit word and ending in チーム/グループ/Gr) */
    private fun dedupeTail(dept: String, titles: List<String>): String {
        if (dept.isEmpty() || titles.isEmpty()) return dept
        val s = nfkc(dept).replace(" ", "")
        if (!s.endsWith("チーム") && !s.endsWith("グループ") && !s.endsWith("Gr")) return dept
        val normTitles = titles.map { nfkc(it).replace(" ", "") }
        for (i in 1 until s.length) {
            val x = s.substring(i)
            if (!x.endsWith("チーム") && !x.endsWith("グループ") && !x.endsWith("Gr")) continue
            if (normTitles.none { it.startsWith(x) }) continue
            val p = s.substring(0, i)
            if (UNIT_END_REGEX.containsMatchIn(p)) return p
        }
        return dept
    }

    /** Process department and titles in order: fixDot -> splitDept -> backfill -> dedupeTail */
    fun repair(department: String, titles: List<String>, ocrText: String): Pair<String, List<String>> {
        val dept = fixDot(department, ocrText)
        var fixedTitles = titles.map { fixDot(it, ocrText) }
        val (newDept, cut) = splitDept(dept, fixedTitles.firstOrNull().orEmpty())
        fixedTitles = backfill(fixedTitles, cut)
        return dedupeTail(newDept, fixedTitles) to fixedTitles
    }
}
