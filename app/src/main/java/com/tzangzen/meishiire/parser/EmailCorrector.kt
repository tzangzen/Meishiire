package com.tzangzen.meishiire.parser

data class CorrectedEmailResult(
    val email: String,
    val websiteCandidate: String = "",
    val isUncertain: Boolean = false
)

object EmailCorrector {

    private val PREFIX_REGEX = Regex(
        """(?i)^\s*(?:mailto:|e-?mail:|mail:|メール:|邮箱:|郵箱:)[\s:：]*"""
    )

    private val EMAIL_REGEX = Regex(
        """^[A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,}$"""
    )

    fun correct(raw: String): CorrectedEmailResult {
        var s = PhoneCorrector.toHalfWidthAscii(raw).trim()
        if (s.isEmpty()) return CorrectedEmailResult("")
        s = s.replace(PREFIX_REGEX, "").trim()
        s = s.trim { c -> c in "<>()[]:：\'\"" }
        s = s.replace("。", ".").replace("．", ".").replace("｡", ".")
        s = s.replace(Regex("""(?i)\s*\((?:at|アット)\)\s*|\s*\[(?:at|アット)\]\s*"""), "@")
        s = s.replace(Regex("""(?i)\s*\((?:dot|ドット)\)\s*|\s*\[(?:dot|ドット)\]\s*"""), ".")
        if (!s.contains("@") && s.contains(" at ", ignoreCase = true) && s.contains(".")) {
            s = s.replace(Regex("""(?i)\s+at\s+"""), "@")
        }
        s = s.replace(" ", "").replace("\t", "")
        if (s.startsWith("@") && !s.substring(1).contains("@") && !s.substring(1).contains(".")) {
            return CorrectedEmailResult("", isUncertain = false)
        }
        if (!s.contains("@") && (s.startsWith("www.") || s.contains(".co.") || s.contains(".com") || s.contains(".org") || s.contains(".net"))) {
            return CorrectedEmailResult(email = "", websiteCandidate = s, isUncertain = false)
        }
        val atIndex = s.lastIndexOf('@')
        if (atIndex <= 0 || atIndex == s.length - 1) return CorrectedEmailResult("", isUncertain = true)
        val local = s.substring(0, atIndex)
        val domain = s.substring(atIndex + 1).lowercase()
        val full = "$local@$domain"
        return if (EMAIL_REGEX.matches(full)) CorrectedEmailResult(full, isUncertain = false)
        else CorrectedEmailResult("", isUncertain = true)
    }
}
