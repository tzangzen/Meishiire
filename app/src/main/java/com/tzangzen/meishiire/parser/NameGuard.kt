package com.tzangzen.meishiire.parser

/**
 * Deterministic post-processing guard for AI-extracted personal names and company names.
 */
object NameGuard {

    var enabled: Boolean = true

    private val ADJACENT_DUP_REGEX = Regex("""(.)\1""")
    private val COMPANY_SUFFIX_FORMS = listOf("株式会社", "有限会社", "合同会社", "股份有限公司", "有限公司")
    private val COMPANY_SUFFIX_TRUNCATE_REGEX = Regex(
        """^(.+?(?:株式会社|有限会社|合同会社|股份有限公司|有限公司))(.+)$"""
    )
    private val COMPANY_PREFIX_FORMS = listOf("株式会社", "有限会社", "合同会社")
    private val CHINESE_COMPANY_SUFFIXES = listOf("股份有限公司", "有限公司")
    private val TAIL_STRIP_COMPANY_SUFFIXES = COMPANY_SUFFIX_FORMS + "公司"
    private val ASCII_TAIL_REGEX = Regex("""^(.*?)([ \u3000\u00A0]*[A-Z0-9][A-Z0-9 .,\-]*)$""")
    private val BRANCH_KEEP_SUFFIXES = listOf("製作所", "工場", "事業所", "事務所", "営業所", "支店", "支社")

    private fun stripWhitespace(s: String): String =
        s.filterNot { it.isWhitespace() || it == '\u3000' || it == '\u00A0' }

    private fun isCjkChar(c: Char): Boolean =
        c in '\u3400'..'\u4DBF' ||
            c in '\u4E00'..'\u9FFF' ||
            c in '\uF900'..'\uFAFF' ||
            c == '々' || c == '〆' || c == 'ヶ'

    private fun isAllCjk(s: String): Boolean = s.isNotEmpty() && s.all(::isCjkChar)

    private fun isJapaneseKanjiOrKana(c: Char): Boolean =
        isCjkChar(c) || c in '\u3040'..'\u309F' || c in '\u30A0'..'\u30FF'

    private fun isSubsequence(sub: String, target: String): Boolean {
        var i = 0
        for (ch in target) {
            if (i < sub.length && ch == sub[i]) i++
        }
        return i == sub.length
    }

    private fun buildOcrCandidates(ocr: String): Set<String> {
        if (ocr.isEmpty()) return emptySet()
        val lines = ocr.lines().map(::stripWhitespace)
        val raw = HashSet<String>(lines.size * 2)
        raw.addAll(lines)
        for (i in lines.indices) {
            val sb = StringBuilder()
            val end = minOf(i + 5, lines.size)
            for (j in i until end) {
                if (lines[j].length > 2) break
                sb.append(lines[j])
                raw.add(sb.toString())
            }
        }
        return raw.filterTo(HashSet()) { isAllCjk(it) && it.length in 2..6 }
    }

    fun guardName(last: String, first: String, ocr: String): Pair<String, String> {
        if (!enabled) return Pair(last, first)
        var la = stripWhitespace(last)
        var fa = stripWhitespace(first)
        var changed = false

        // 1. Strip duplicated given name at tail of surname, or clear identical first name.
        if (la.isNotEmpty() && fa.isNotEmpty()) {
            if (la == fa) {
                fa = ""
                changed = true
            } else if (la.endsWith(fa) && la.length > fa.length) {
                la = la.dropLast(fa.length)
                changed = true
            }
        }

        // 2. Drop non-CJK given name (romaji only; kana given names are legit) when surname is already pure CJK.
        if (isAllCjk(la) && fa.isNotEmpty() && fa.all { it in 'A'..'Z' || it in 'a'..'z' }) {
            fa = ""
            changed = true
        }

        val full = la + fa
        if (isAllCjk(full)) {
            val candidates = buildOcrCandidates(ocr)
            // 4. Full name already grounded in OCR candidates.
            if (full in candidates) {
                return if (changed) Pair(la, fa) else Pair(last, first)
            }
            // 5. Recover dropped kanji from unique matching OCR candidate.
            val matches = candidates.filter { t ->
                t.length > full.length &&
                    (la.isEmpty() || t.startsWith(la)) &&
                    (fa.isEmpty() || t.endsWith(fa)) &&
                    isSubsequence(full, t) &&
                    !ADJACENT_DUP_REGEX.containsMatchIn(t)
            }
            if (matches.size == 1) {
                val t = matches[0]
                return if (fa.isNotEmpty()) {
                    Pair(t.dropLast(fa.length), fa)
                } else {
                    Pair(t, "")
                }
            }
            // 6. Given name cut to one char: candidate = last + first + 1..2 extra chars.
            if (la.isNotEmpty() && fa.length == 1) {
                val cut = candidates.filter { t ->
                    t.startsWith(la + fa) && t.length - full.length in 1..2 &&
                        !ADJACENT_DUP_REGEX.containsMatchIn(t)
                }
                if (cut.size == 1) return Pair(la, cut[0].substring(la.length))
            }
        }

        return if (changed) Pair(la, fa) else Pair(last, first)
    }

    fun guardCompany(company: String): String {
        if (!enabled || company.isEmpty()) return company
        val unified = company.replace('·', '・').replace('･', '・')
        val compact = stripWhitespace(unified)
        val match = COMPANY_SUFFIX_TRUNCATE_REGEX.matchEntire(compact)
        if (match != null) {
            val group1 = match.groupValues[1]
            val group2 = match.groupValues[2]
            if (group1.length >= 6 && COMPANY_PREFIX_FORMS.none { group1.startsWith(it) }) {
                val matchedSuffix = COMPANY_SUFFIX_FORMS.first { group1.endsWith(it) }
                val beforeSuffix = if (matchedSuffix in unified) {
                    unified.substringBefore(matchedSuffix)
                } else {
                    group1.removeSuffix(matchedSuffix)
                }
                val hasAsciiLatin = beforeSuffix.any { it in 'A'..'Z' || it in 'a'..'z' }
                val keepBranchSuffix = matchedSuffix in CHINESE_COMPANY_SUFFIXES &&
                    BRANCH_KEEP_SUFFIXES.any { group2.endsWith(it) }
                if (!hasAsciiLatin && !keepBranchSuffix) {
                    return if (group1 == stripWhitespace(company)) company else group1
                }
            }
        }
        val tailMatch = ASCII_TAIL_REGEX.matchEntire(unified)
        if (tailMatch != null) {
            val head = tailMatch.groupValues[1].trimEnd()
            val tail = tailMatch.groupValues[2].trim()
            if (stripWhitespace(tail).length >= 6 &&
                tail.any { it in 'A'..'Z' } &&
                head.none { it in 'A'..'Z' || it in 'a'..'z' }
            ) {
                val matchedSuffix = TAIL_STRIP_COMPANY_SUFFIXES.firstOrNull { head.endsWith(it) }
                val prefixForm = COMPANY_PREFIX_FORMS.firstOrNull { head.startsWith(it) }
                val stripForSuffix = matchedSuffix != null && head.removeSuffix(matchedSuffix).isNotEmpty()
                val stripForPrefix = prefixForm != null &&
                    stripWhitespace(head.removePrefix(prefixForm)).any(::isJapaneseKanjiOrKana)
                val stripForBank = head.endsWith("銀行") &&
                    head.length > 2 &&
                    stripWhitespace(head).all(::isJapaneseKanjiOrKana)
                if (stripForSuffix || stripForPrefix || stripForBank) {
                    return head
                }
            }
        }
        return unified
    }
}
