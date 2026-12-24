package com.tzangzen.meishiire.parser

import kotlin.math.abs

object EmailDomainRepair {
    private val TLD_TWO_LEVEL = setOf("co", "or", "ne", "ac", "go")
    private val TLD_ONE_LEVEL = setOf("jp", "com", "net", "org")
    private val WEBSITE_TLD_LABELS = setOf("co", "com", "jp", "net", "org", "or", "ne", "ac", "go")
    private val TOKEN_REGEX = Regex("""[A-Za-z0-9][A-Za-z0-9\-]{4,}""")
    private val URL_LINE_REGEX = Regex(
        """[A-Za-z0-9\-]+\.(co\.jp|or\.jp|ne\.jp|ac\.jp|go\.jp|com|net|org|jp)${WB}""",
        RegexOption.IGNORE_CASE
    )

    /** email: finalized email (may be empty); website: finalized URL (may be empty); lines: norm text of all card lines. Returns repaired email. */
    fun repair(email: String, website: String, lines: List<String>): String {
        if (email.isEmpty() || email.count { it == '@' } != 1) return email
        val atIdx = email.indexOf('@')
        if (atIdx <= 0 || atIdx >= email.length - 1) return email

        val local = email.substring(0, atIdx)
        val domain = email.substring(atIdx + 1).lowercase()
        val labels = domain.split('.')
        if (labels.isEmpty() || labels.any { it.isEmpty() }) return email

        val (brandIdx, hasTld) = findBrandLabel(labels)
        if (brandIdx < 0) return email
        val brandLabel = labels[brandIdx]
        if (brandLabel.length < 5) return email

        val websiteLabels = extractWebsiteLabels(website)
        val tokens = buildTokens(websiteLabels, lines)

        val brandNoHyphen = brandLabel.replace("-", "")
        if (brandLabel in tokens || (brandNoHyphen.isNotEmpty() && brandNoHyphen in tokens)) {
            return email
        }

        if (hasTld) {
            val candidates = tokens.filter { it.length >= 5 && isEditDistanceOne(brandLabel, it) }
            if (candidates.size != 1) return email
            val candidate = candidates[0]
            if (countSources(candidate, websiteLabels, lines) < 2) return email
            val updatedLabels = labels.toMutableList()
            updatedLabels[brandIdx] = candidate
            return "$local@${updatedLabels.joinToString(".")}"
        } else {
            val matchIdx = websiteLabels.indexOfFirst {
                it.startsWith(brandLabel) && it.length > brandLabel.length
            }
            if (matchIdx < 0) return email
            val updatedLabels = labels.subList(0, brandIdx) + websiteLabels.subList(matchIdx, websiteLabels.size)
            return "$local@${updatedLabels.joinToString(".")}"
        }
    }

    private fun findBrandLabel(labels: List<String>): Pair<Int, Boolean> {
        val n = labels.size
        if (n >= 3 && labels[n - 1] == "jp" && labels[n - 2] in TLD_TWO_LEVEL) {
            return (n - 3) to true
        }
        if (n >= 2 && labels[n - 1] in TLD_ONE_LEVEL) {
            return (n - 2) to true
        }
        return (n - 1) to false
    }

    private fun extractWebsiteLabels(website: String): List<String> {
        if (website.isBlank()) return emptyList()
        var host = website.trim().lowercase()
        host = host.removePrefix("https://").removePrefix("http://")
        host = host.substringBefore('/').substringBefore('?').substringBefore('#').substringBefore(':').trim()
        host = host.removePrefix("www.")
        if (host.isEmpty()) return emptyList()
        return host.split('.').filter { it.isNotEmpty() }
    }

    private fun buildTokens(websiteLabels: List<String>, lines: List<String>): Set<String> {
        val tokens = HashSet<String>()
        for (lbl in websiteLabels) {
            if (lbl !in WEBSITE_TLD_LABELS) {
                tokens.add(lbl)
                val noHyphen = lbl.replace("-", "")
                if (noHyphen.length >= 5 && noHyphen !in WEBSITE_TLD_LABELS) {
                    tokens.add(noHyphen)
                }
            }
        }
        for (line in lines) {
            if (line.contains('@') || line.contains('＠') || isUrlLine(line)) continue
            for (m in TOKEN_REGEX.findAll(line)) {
                val word = m.value.lowercase()
                if (word.length >= 5) {
                    tokens.add(word)
                    val noHyphen = word.replace("-", "")
                    if (noHyphen.length >= 5) {
                        tokens.add(noHyphen)
                    }
                }
            }
        }
        return tokens
    }

    private fun countSources(candidate: String, websiteLabels: List<String>, lines: List<String>): Int {
        val needle = candidate.lowercase().replace("-", "")
        if (needle.isEmpty()) return 0
        var count = if (websiteLabels.any {
                it !in WEBSITE_TLD_LABELS && it.replace("-", "").contains(needle)
            }
        ) 1 else 0
        for (line in lines) {
            if (line.contains('@') || line.contains('＠') || isUrlLine(line)) continue
            if (line.lowercase().replace("-", "").contains(needle)) {
                count++
            }
        }
        return count
    }

    private fun isUrlLine(line: String): Boolean {
        return line.contains("http", ignoreCase = true) ||
            line.contains("www.", ignoreCase = true) ||
            URL_LINE_REGEX.containsMatchIn(line)
    }

    private fun isEditDistanceOne(a: String, b: String): Boolean {
        val diff = abs(a.length - b.length)
        if (diff > 1) return false
        if (a.length == b.length) {
            var mismatches = 0
            for (i in a.indices) {
                if (a[i] != b[i]) {
                    mismatches++
                    if (mismatches > 1) return false
                }
            }
            return mismatches == 1
        }
        val shorter = if (a.length < b.length) a else b
        val longer = if (a.length < b.length) b else a
        var i = 0
        var j = 0
        var skipped = false
        while (i < shorter.length && j < longer.length) {
            if (shorter[i] == longer[j]) {
                i++
                j++
            } else {
                if (skipped) return false
                skipped = true
                j++
            }
        }
        return true
    }
}
