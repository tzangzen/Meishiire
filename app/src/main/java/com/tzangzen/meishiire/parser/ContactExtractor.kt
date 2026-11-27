package com.tzangzen.meishiire.parser

data class ContactParseResult(
    val email: String = "",
    val website: String = ""
)

object ContactExtractor {
    // 允许 @ 前后存在空格，纯 ASCII 字符集，显式断言边界避免吞入中文或前缀
    private val EMAIL_REGEX = Regex("""(?i)(?<![a-zA-Z0-9._%+-])[a-zA-Z0-9._%+-]+\s*[@＠]\s*[a-zA-Z0-9.-]+\.[a-zA-Z]{2,}(?![a-zA-Z0-9-])""")
    private val EMAIL_LABEL_REGEX = Regex("""(?i)(?<![a-zA-Z0-9._%+@＠-])(?:e-?mail|mail|e)\s*[.:：]""")
    private val EMAIL_STITCH_REGEX = Regex("""(?<=[a-zA-Z0-9])\s*([._-])\s*(?=[a-zA-Z0-9])""")
    private fun stitchEmailLine(s: String): String {
        if (!s.contains('@') && !s.contains('＠')) return s
        val cut = EMAIL_LABEL_REGEX.find(s)?.range?.last?.plus(1) ?: 0
        return s.substring(0, cut) + s.substring(cut).replace(EMAIL_STITCH_REGEX, "\$1")
    }
    private val SOCIAL_HANDLE_REGEX = Regex("""(?<![a-zA-Z0-9._%+-])@[a-zA-Z0-9_]{2,}""")
    private val WEBSITE_PREFIX_REGEX = Regex("""(?i)\b(?:https?://|www\.)[a-zA-Z0-9.-]+(?:\.[a-zA-Z]{2,})+(?:/[^\s]*)?""")
    // 二级域名公共后缀（如 co.jp），前面必须有实质的主机名/组织名
    private val SECOND_LEVEL_TLDS = "(?:co|or|ne|ac|go|ed|lg|gr|com|net|org|gov|edu)"
    // 匹配类似 foo.co.jp 或 bar.com，严禁将纯 "co.jp" 当作域名
    private val WEBSITE_DOMAIN_REGEX = Regex(
        """(?i)\b(?!""" + SECOND_LEVEL_TLDS + """\.(?:jp|cn|tw|hk|uk)\b)[a-zA-Z0-9][a-zA-Z0-9-]{1,61}[a-zA-Z0-9](?:\.[a-zA-Z0-9-]+)*\.(?:co\.jp|or\.jp|ne\.jp|ac\.jp|go\.jp|ed\.jp|lg\.jp|gr\.jp|com\.cn|net\.cn|org\.cn|gov\.cn|edu\.cn|com\.tw|org\.tw|net\.tw|edu\.tw|gov\.tw|com\.hk|co\.uk|jp|com|net|org|io|ai|biz|info|cn|tw|hk|sg|us|uk|de|fr)(?:/[^\s]*)?"""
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
            if (email.isNotEmpty() && website.isNotEmpty()) break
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
        var matchedSomething = false

        // 丢弃 LINE ID
        if (allowConsume && Regex("""(?i)\bLINE\s*ID\b""").containsMatchIn(working)) {
            context.markConsumed(item.index)
            return Pair(email, website)
        }

        working = stitchEmailLine(working)

        // 1. 邮箱提取
        val emailMatches = EMAIL_REGEX.findAll(working).toList()
        if (emailMatches.isNotEmpty()) {
            for (m in emailMatches) {
                val rawEmail = m.value
                var cleanedEmail = rawEmail.replace(" ", "").replace("＠", "@")
                cleanedEmail = cleanedEmail.trimStart('|', '｜', '/', '／', '(', '（', ':', '：', '*', '#')
                cleanedEmail = cleanedEmail.trimEnd('.', ',', ';', ':', '：', ')', '）', ']')
                cleanedEmail = cleanedEmail.trimStart('|', '｜', '/', '／')
                if (email.isEmpty()) {
                    email = cleanedEmail
                    context.recordSource("email", item.index)
                }
                working = working.replace(rawEmail, " ")
            }
            working = working.replace(Regex("""(?i)^(?:E-mail|Email|Mail|メール|邮箱|郵箱|電子郵件)\s*[:：.]?\s*"""), "").trim()
            matchedSomething = true
        }

        // 独立社交账号丢弃
        if (allowConsume && emailMatches.isEmpty() && SOCIAL_HANDLE_REGEX.containsMatchIn(working)) {
            context.markConsumed(item.index)
            return Pair(email, website)
        }

        // 2. 网址提取（排除已被邮箱消耗的部分）
        // 针对 OCR 容易在点号和横杠周围插入异常空格的情况进行缝合 (如 "www. takami - bridal. co.jp")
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
        } else if (!candidateForWeb.contains("@") && !candidateForWeb.contains("＠")) {
            WEBSITE_DOMAIN_REGEX.findAll(candidateForWeb).toList()
        } else {
            emptyList()
        }

        if (webMatches.isNotEmpty()) {
            for (m in webMatches) {
                val cleanedWeb = m.value.trimEnd('.', ',', ';', ')', ']')
                // 彻底防止类似 co.jp、com.cn 单独作为网址被收录
                val isPureSuffix = Regex("""(?i)^(?:co|or|ne|ac|go|ed|lg|gr|com|net|org|gov|edu)\.(?:jp|cn|tw|hk|uk)$""").matches(cleanedWeb)
                if (isPureSuffix) {
                    continue
                }
                if (website.isEmpty()) {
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
