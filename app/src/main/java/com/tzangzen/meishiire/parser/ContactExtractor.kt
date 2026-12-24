package com.tzangzen.meishiire.parser

data class ContactParseResult(
    val email: String = "",
    val website: String = ""
)

object ContactExtractor {
    // Allow spaces around @; ASCII-only with explicit boundaries to avoid swallowing CJK or prefixes
    private val EMAIL_REGEX = Regex("""(?i)(?<![a-zA-Z0-9._%+-])[a-zA-Z0-9._%+-]+\s*[@＠]\s*[a-zA-Z0-9.-]+\.[a-zA-Z]{2,}(?![a-zA-Z0-9-])""")
    private val EMAIL_LABEL_REGEX = Regex(
        """(?i)(?:(?<![a-zA-Z0-9._%+@＠-])(?:(?:e\s*-?\s*[mn]\s*a\s*i\s*[l|]|mail)(?:\s*[:：]|\s*\.\s+|\s+)|e(?:\s*[:：]|\s*\.\s+))|^\s*e-?mail(?=[a-zA-Z0-9_-]))"""
    )
    private val EMAIL_STITCH_REGEX = Regex("""(?<=[a-zA-Z0-9])\s*([._-])\s*(?=[a-zA-Z0-9])""")
    private val NOISE_PAREN_AT_REGEX = Regex("""(?<=[a-z0-9])\s*\(\s*@""", RegexOption.IGNORE_CASE)
    private val NOISE_AT_SYMBOL_REGEX = Regex("""(?<=[a-z0-9])\s*[ê©]\s*(?=[a-z0-9])""", RegexOption.IGNORE_CASE)
    private val NOISE_EMAIL_COLON_LABEL_REGEX = Regex("""^\s*e\s*-?\s*[mn]\s*a\s*i\s*[l|]\s*[:：]""", RegexOption.IGNORE_CASE)
    private val NOISE_G_AS_AT_REGEX = Regex("""(?<=[a-z0-9])G(?=[a-z0-9][a-z0-9.-]*\.[a-z]{2,})""")
    private val NOISE_MAIL_PREFIX_DOT_REGEX = Regex("""^\s*(?:e-?)?mail\.(?=[a-z0-9._\-]+\s+@)""", RegexOption.IGNORE_CASE)
    private val NOISE_SLD_JP_DOT_REGEX = Regex("""(?<=[a-z0-9])\s*[ ,.]\s*(co|or|ne|ac|go)\s*[ ,.]\s*jp(?![a-z0-9])""", RegexOption.IGNORE_CASE)
    // Emails cannot contain spaces; treat space as OCR-dropped underscore (keep 4-letter floor to avoid 6 regressions)
    private val NOISE_LOCAL_SPACE_TO_UNDERSCORE_REGEX = Regex(
        """(^\s*|[:：]\s*|${WB}mail\s+)(?!e-?mai|mail${WB})([a-z0-9.]*[a-z]{4,}) (?=(?:[a-z]{4,}[a-z0-9.-]*|0\d)\s?@)""",
        RegexOption.IGNORE_CASE
    )
    private val NOISE_DOMAIN_AFTER_AT_CHARS_REGEX = Regex("""[a-z0-9.\- ]+""", RegexOption.IGNORE_CASE)
    private val NOISE_DOMAIN_EXCLUDED_REGEX = Regex("""www|http|url|tel|fax""", RegexOption.IGNORE_CASE)
    private val NOISE_COMPACT_DOMAIN_REGEX = Regex(
        """[a-z0-9-]+(\.[a-z0-9-]+)*\.(co\.jp|or\.jp|ne\.jp|ac\.jp|go\.jp|jp|com|net|org)""",
        RegexOption.IGNORE_CASE
    )
    private val EMAIL_LABEL_NO_BARE_WEB_REGEX = Regex("""^\s*(?:e\s*-?\s*[mn]\s*a\s*i?\s*[l|]?\s*[:：]|(?:e\s*-?\s*)?mail(?:\s*[:：.]|\s+))""", RegexOption.IGNORE_CASE)
    private val GENERIC_EMAIL_LOCAL_REGEX = Regex(
        """^(?:info|contact|sales|support|office|enquiry|inquiry|soumu|somu|admin|service|webmaster|postmaster|hello|eigyo|recruit|mail)\d*$""",
        RegexOption.IGNORE_CASE
    )
    private fun isGenericEmail(email: String): Boolean = GENERIC_EMAIL_LOCAL_REGEX.matches(email.substringBefore('@'))

    private fun repairContactNoise(s: String): String {
        var out = NOISE_PAREN_AT_REGEX.replace(s, "@")
        if (!out.contains('@') && !out.contains('＠')) {
            out = NOISE_AT_SYMBOL_REGEX.replace(out, "@")
            if (!out.contains('@') && NOISE_EMAIL_COLON_LABEL_REGEX.containsMatchIn(out)) {
                out = NOISE_G_AS_AT_REGEX.replaceFirst(out, "@")
            }
        }
        out = NOISE_MAIL_PREFIX_DOT_REGEX.replace(out, "")
        if (out.contains('@') || out.contains('＠') ||
            out.contains("www", ignoreCase = true) ||
            out.contains("http", ignoreCase = true)
        ) {
            out = NOISE_SLD_JP_DOT_REGEX.replace(out, ".\$1.jp")
        }
        out = NOISE_LOCAL_SPACE_TO_UNDERSCORE_REGEX.replace(out, "\$1\$2_")
        return out
    }

    private fun fixOcrHost(host: String): String {
        val fixed = UrlCorrector.fixHost(host)
        return fixed.split('.').joinToString(".") { seg ->
            val hasLetter = seg.any { it.isLetter() }
            val digits = seg.filter { it.isDigit() }
            if (hasLetter && digits.length == 1 && digits[0] == '0') {
                seg.replace('0', 'o')
            } else {
                seg
            }
        }
    }
    private fun stitchEmailLine(s: String): String {
        val atIdx = s.indexOfAny(charArrayOf('@', '＠'))
        if (atIdx < 0) return s
        val labelMatch = EMAIL_LABEL_REGEX.find(s.substring(0, atIdx)) ?: return s.replace(EMAIL_STITCH_REGEX, "\$1")
        val prefix = s.substring(0, labelMatch.range.first)
        val afterLabel = s.substring(labelMatch.range.last + 1)
        val newAtIdx = afterLabel.indexOfAny(charArrayOf('@', '＠'))
        val rawLocal = afterLabel.substring(0, newAtIdx)
        val strippedLocal = if (labelMatch.value.last().isLetter()) {
            rawLocal.replaceFirst(Regex("""^[a-zA-Z]\s+(?=\S)"""), "")
        } else {
            rawLocal
        }
        val localPart = strippedLocal.replace(Regex("""\s+"""), "").trimStart('.')
        val domainPart = afterLabel.substring(newAtIdx).replace(EMAIL_STITCH_REGEX, "\$1")
        val sep = if (prefix.isNotEmpty() && !prefix.last().isWhitespace()) " " else ""
        return prefix + sep + localPart + domainPart
    }
    private val SOCIAL_HANDLE_REGEX = Regex("""(?<![a-zA-Z0-9._%+-])@[a-zA-Z0-9_]{2,}""")
    private val WEBSITE_PREFIX_REGEX = Regex("""(?i)${AWB}(?:https?://|www\.)[a-zA-Z0-9.-]+(?:\.[a-zA-Z]{2,})+(?:/[^\s]*)?""")
    // Public second-level suffixes (e.g. co.jp) must follow a real host/org label
    private val SECOND_LEVEL_TLDS = "(?:co|or|ne|ac|go|ed|lg|gr|com|net|org|gov|edu)"
    // Match domains like foo.co.jp or bar.com; reject bare "co.jp"
    private val WEBSITE_DOMAIN_REGEX = Regex(
        """(?i)${AWB}(?!""" + SECOND_LEVEL_TLDS + """\.(?:jp|cn|tw|hk|uk)${AWB})[a-zA-Z0-9][a-zA-Z0-9-]{1,61}[a-zA-Z0-9](?:\.[a-zA-Z0-9-]+)*\.(?:co\.jp|or\.jp|ne\.jp|ac\.jp|go\.jp|ed\.jp|lg\.jp|gr\.jp|com\.cn|net\.cn|org\.cn|gov\.cn|edu\.cn|com\.tw|org\.tw|net\.tw|edu\.tw|gov\.tw|com\.hk|co\.uk|jp|com|net|org|io|ai|biz|info|cn|tw|hk|sg|us|uk|de|fr)(?:/[^\s]*)?"""
    )

    fun extract(context: ParsingContext): ContactParseResult {
        var email = ""
        var website = ""

        val unconsumed = context.getUnconsumedLines()
        val consumedCandidates = context.allLines.filter {
            context.isConsumed(it.index) && hasConsumedContactTrigger(it.norm)
        }

        for (item in unconsumed) {
            val (nextEmail, nextWebsite) = extractFromLine(item, context, email, website, allowConsume = true)
            email = nextEmail
            website = nextWebsite
        }

        for (item in consumedCandidates) {
            if (email.isNotEmpty() && !isGenericEmail(email) && website.isNotEmpty()) break
            val (nextEmail, nextWebsite) = extractFromLine(item, context, email, website, allowConsume = false)
            email = nextEmail
            website = nextWebsite
        }

        return ContactParseResult(email, website)
    }

    private fun hasConsumedContactTrigger(text: String): Boolean {
        return text.contains('@') || text.contains('＠') ||
            text.contains("www", ignoreCase = true) ||
            text.contains("http", ignoreCase = true)
    }

    private fun extractFromLine(
        item: IndexedLine,
        context: ParsingContext,
        currentEmail: String,
        currentWebsite: String,
        allowConsume: Boolean
    ): Pair<String, String> {
        var email = currentEmail
        var website = currentWebsite
        var working = item.norm
        if (working.contains('®')) {
            working = working.replace('®', '@')
        }
        var matchedSomething = false

        // Discard LINE ID
        if (allowConsume && Regex("""(?i)${WB}LINE\s*ID${WB}""").containsMatchIn(working)) {
            context.markConsumed(item.index)
            return Pair(email, website)
        }

        working = repairContactNoise(working)
        working = stitchEmailLine(working)
        if (working.count { it == '@' || it == '＠' } == 1 &&
            !NOISE_DOMAIN_EXCLUDED_REGEX.containsMatchIn(working)
        ) {
            val atIdx = working.indexOfAny(charArrayOf('@', '＠'))
            val afterAt = working.substring(atIdx + 1)
            if (NOISE_DOMAIN_AFTER_AT_CHARS_REGEX.matches(afterAt) && afterAt.trim().contains(' ')) {
                val d = afterAt.replace(" ", "")
                if (NOISE_COMPACT_DOMAIN_REGEX.matches(d)) {
                    working = working.substring(0, atIdx + 1) + d
                }
            }
        }

        // 1. Email extraction
        val emailMatches = EMAIL_REGEX.findAll(working).toList()
        if (emailMatches.isNotEmpty()) {
            for (m in emailMatches) {
                val rawEmail = m.value
                var cleanedEmail = rawEmail.replace(" ", "").replace("＠", "@")
                cleanedEmail = cleanedEmail.trimStart('|', '｜', '/', '／', '(', '（', ':', '：', '*', '#')
                cleanedEmail = cleanedEmail.trimEnd('.', ',', ';', ':', '：', ')', '）', ']')
                cleanedEmail = cleanedEmail.trimStart('|', '｜', '/', '／')
                val atIdx = cleanedEmail.lastIndexOf('@')
                if (atIdx >= 0) {
                    val fixedDomain = fixOcrHost(cleanedEmail.substring(atIdx + 1))
                    cleanedEmail = cleanedEmail.substring(0, atIdx + 1) +
                        EmailCorrector.IP_SUBDOMAIN_REGEX.replace(fixedDomain, "jp.")
                }
                if (email.isEmpty() || (isGenericEmail(email) && !isGenericEmail(cleanedEmail))) {
                    email = cleanedEmail
                    context.recordSource("email", item.index)
                }
                working = working.replace(rawEmail, " ")
            }
            working = working.replace(Regex("""(?i)^(?:E-mail|Email|Mail|メール|邮箱|郵箱|電子郵件)\s*[:：.]?\s*"""), "").trim()
            matchedSomething = true
        }

        // Discard standalone social handle
        if (allowConsume && emailMatches.isEmpty() && SOCIAL_HANDLE_REGEX.containsMatchIn(working)) {
            context.markConsumed(item.index)
            return Pair(email, website)
        }

        // 2. Website extraction (excluding text already consumed by email)
        // Rejoin OCR-inserted spaces around dots/hyphens (e.g. "www. takami - bridal. co.jp")
        var candidateForWeb = working
        if (candidateForWeb.contains("www", ignoreCase = true) ||
            candidateForWeb.contains(".co", ignoreCase = true) ||
            candidateForWeb.contains(".com", ignoreCase = true) ||
            candidateForWeb.contains(".jp", ignoreCase = true) ||
            candidateForWeb.contains("http", ignoreCase = true)) {
            candidateForWeb = candidateForWeb.replace(Regex("\\s*\\.\\s*"), ".")
            candidateForWeb = candidateForWeb.replace(Regex("(?<=[a-zA-Z0-9])\\s*-\\s*(?=[a-zA-Z0-9])"), "-")
        }

        val webPrefixMatches = WEBSITE_PREFIX_REGEX.findAll(candidateForWeb).toList()
        val webMatches = if (webPrefixMatches.isNotEmpty()) {
            webPrefixMatches
        } else if (!candidateForWeb.contains("@") &&
            !candidateForWeb.contains("＠") &&
            !EMAIL_LABEL_NO_BARE_WEB_REGEX.containsMatchIn(item.norm)
        ) {
            WEBSITE_DOMAIN_REGEX.findAll(candidateForWeb).toList()
        } else {
            emptyList()
        }

        if (webMatches.isNotEmpty()) {
            for (m in webMatches) {
                val rawWeb = m.value.trimEnd('.', ',', ';', ')', ']')
                val schemeEnd = rawWeb.indexOf("://").let { if (it >= 0) it + 3 else 0 }
                val pathStart = rawWeb.indexOfAny(charArrayOf('/', '?', '#'), schemeEnd).let { if (it >= 0) it else rawWeb.length }
                val cleanedWeb = rawWeb.substring(0, schemeEnd) +
                    fixOcrHost(rawWeb.substring(schemeEnd, pathStart)) +
                    rawWeb.substring(pathStart)
                // Reject bare public suffixes like co.jp or com.cn
                val isPureSuffix = Regex("""(?i)^(?:co|or|ne|ac|go|ed|lg|gr|com|net|org|gov|edu)\.(?:jp|cn|tw|hk|uk)$""").matches(cleanedWeb)
                if (isPureSuffix) {
                    continue
                }
                if (website.isEmpty() || webPrefixMatches.isNotEmpty() && !WEBSITE_PREFIX_REGEX.containsMatchIn(website)) {
                    website = cleanedWeb
                    context.recordSource("website", item.index)
                }
                working = working.replace(m.value, " ")
            }
            working = working.replace(Regex("""(?i)^(?:URL|Web|HP|ホームページ|网址|網址|官網)\s*[:：.]?\s*"""), "").trim()
            matchedSomething = true
        }

        if (allowConsume && matchedSomething) {
            val leftover = working.replace(Regex("""^[:：\-\s]+"""), "").trim()
            if (leftover.isEmpty()) {
                context.markConsumed(item.index)
            }
        }

        return Pair(email, website)
    }

    fun hasEmailOrWebsite(line: String): Boolean {
        return EMAIL_REGEX.containsMatchIn(line) || WEBSITE_PREFIX_REGEX.containsMatchIn(line)
    }
}
