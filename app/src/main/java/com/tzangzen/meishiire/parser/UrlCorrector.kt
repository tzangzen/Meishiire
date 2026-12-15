package com.tzangzen.meishiire.parser

data class CorrectedUrlResult(
    val website: String,
    val emailCandidate: String = "",
    val isUncertain: Boolean = false
)

object UrlCorrector {

    private val PREFIX_REGEX = Regex(
        """(?i)^\s*(?:URL:|HP:|Web:|Website:|ホームページ:|网址:|網址:)[\s:：]*"""
    )

    private val SOCIAL_DOMAINS = listOf(
        "twitter.com", "x.com", "facebook.com", "instagram.com",
        "linkedin.com", "line.me", "weibo.com", "weixin", "wechat",
        "youtube.com", "tiktok.com", "pinterest.com"
    )

    private val SLD_JP_REGEX = Regex("""(?i)\.(co|or|ne|ac|ad|ed|go|gr|lg)(jp)$""")
    private val SLD_JP_OCR_REGEX = Regex("""(?i)\.(co|or|ne|ac|go)\.?(ip|j)$""")
    private val BARE_JP_END_REGEX = Regex("""(?i)\.([a-z]{2}|com)$""")
    private val MISSING_DOT_JP_REGEX = Regex("""(?i)(?<=[a-z0-9\-])(?<!\.)(jp)$""")
    private val MISSING_DOT_WWW_REGEX = Regex("""(?i)^(www)(?=[a-z])""")
    private val URL_SPLIT_REGEX = Regex("""(?i)^((?:https?://)?)([^/]*)(.*)$""")
    private val PATH_IP_REGEX = Regex("""(?i)^/ip(?=/|$)""")

    internal fun fixHost(host: String): String {
        var h = host.replace(',', '.')
        h = SLD_JP_REGEX.replace(h, ".$1.$2")
        h = SLD_JP_OCR_REGEX.replace(h, ".$1.jp")
        if (!BARE_JP_END_REGEX.containsMatchIn(h)) {
            h = MISSING_DOT_JP_REGEX.replace(h, ".$1")
        }
        if (!h.startsWith("www.", ignoreCase = true)) {
            h = MISSING_DOT_WWW_REGEX.replace(h, "$1.")
        }
        return h
    }

    fun correct(raw: String): CorrectedUrlResult {
        var s = PhoneCorrector.toHalfWidthAscii(raw).trim()
        if (s.isEmpty()) return CorrectedUrlResult("")
        s = s.replace(PREFIX_REGEX, "").trim()
        s = s.trim { c -> c in "<>()[]:：\'\"" }
        s = s.replace(" ", "").replace("\t", "")
        if (s.isEmpty()) return CorrectedUrlResult("")
        if (!s.contains("@")) {
            val m = URL_SPLIT_REGEX.matchEntire(s)
            if (m != null) {
                val host = fixHost(m.groupValues[2])
                val path = PATH_IP_REGEX.replace(m.groupValues[3], "/jp")
                s = m.groupValues[1] + host + path
            }
        }
        if (s.contains("@") && !s.contains("://")) {
            val emailRes = EmailCorrector.correct(s)
            return if (emailRes.email.isNotEmpty()) {
                CorrectedUrlResult(website = "", emailCandidate = emailRes.email)
            } else {
                CorrectedUrlResult("", isUncertain = true)
            }
        }
        val lower = s.lowercase()
        if (SOCIAL_DOMAINS.any { lower.contains(it) }) {
            return CorrectedUrlResult("", isUncertain = false)
        }
        val hostPart = s.substringAfter("://").substringBefore("/").substringBefore("?").substringBefore(":")
        val parts = hostPart.split('.').filter { it.isNotEmpty() }
        if (parts.size < 2) return CorrectedUrlResult("", isUncertain = true)
        val tld = parts.last()
        val isValidTld = tld.length >= 2 && tld.all { it.isLetter() }
        return if (isValidTld) {
            CorrectedUrlResult(website = s, isUncertain = false)
        } else {
            CorrectedUrlResult("", isUncertain = true)
        }
    }
}
