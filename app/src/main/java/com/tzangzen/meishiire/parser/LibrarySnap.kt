package com.tzangzen.meishiire.parser

import com.tzangzen.meishiire.Meishi
import com.tzangzen.meishiire.OcrResult
import java.text.Normalizer

object LibrarySnap {
    private const val CLUE_COMPANY_THRESHOLD = 0.85
    private const val SNAP_THRESHOLD = 0.87

    private val BASE_STRIP = Regex("""[・·•･()\[\]【】「」/、,;兼\s]""")
    private val CORP_TYPE = Regex("""株式会社|有限会社|合同会社|㈱|\(株\)""")
    private val DASH = Regex("""[‐‑–—―−]""")
    private val DIGIT_PROLONGED = Regex("""(?<=\d)ー(?=\d)""")
    private val POSTAL_FIRST = Regex("""〒?\d{3}-?\d{4}""")
    private val DIGIT_SPACE = Regex("""(?<=\d)\s+(?=\d)""")
    private val GO = Regex("""(\d)(号室|号)""")
    private val CHOME_BAN = Regex("""(\d)(丁目|番地の?|番)""")
    private val FLOOR = Regex("""(\d)階""")
    private val MULTI_DASH = Regex("""-+""")
    private val NON_DIGIT_DASH = Regex("""-(?!\d)""")
    private val PREF_PREFIX = Regex("""^(?:東京都|北海道|京都府|大阪府|神奈川県|和歌山県|鹿児島県|.{2}県)""")
    private val ADDR_KEY = Regex("""^(.*?\d+(?:-\d+)*)""")
    private val ZIP = Regex("""〒?(?<![\d-])(\d{3})-?(\d{4})(?![\d-])""")
    private val FREE_DOMAINS = Regex("""(?:^|\.)(?:(?:gmail|yahoo|hotmail|outlook|icloud|docomo|ezweb|softbank|nifty|biglobe|live|me)\.|au\.com$)""")

    private data class Candidate(val card: Meishi, val hasCompany: Boolean, val hasAddress: Boolean)

    fun snap(r: OcrResult, library: List<Meishi>): OcrResult {
        if (library.isEmpty()) return r
        val xName = base(r.lastName + r.firstName)
        val xCn = cn(r.company)
        val xZip = zip(r.address)
        val xKey = addrKey(r.address)
        val xPhones = phoneSet(r.phoneMain, r.fax)
        val xDom = emailDomain(r.email)

        val matched = library.mapNotNull { y ->
            if (xName.isNotEmpty() && base(y.lastName + y.firstName) == xName) return@mapNotNull null
            val yCn = cn(y.company)
            val hasCo = xCn.length >= 3 && yCn.length >= 3 && (xCn == yCn || ratio(xCn, yCn) >= CLUE_COMPANY_THRESHOLD)
            val hasAddr = (xZip != null && xZip == zip(y.address)) || (xKey.length >= 6 && xKey == addrKey(y.address))
            val hasPhone = xPhones.isNotEmpty() && xPhones.any { it in phoneSet(y.phoneMain, y.fax) }
            val hasEmail = xDom != null && xDom == emailDomain(y.email)
            val clues = (if (hasCo) 1 else 0) + (if (hasAddr) 1 else 0) + (if (hasPhone) 1 else 0) + (if (hasEmail) 1 else 0)
            if (clues >= 2) Candidate(y, hasCo, hasAddr) else null
        }
        if (matched.isEmpty()) return r

        val newCompany = snapField(r.company, matched.filter { it.hasAddress && it.card.company.isNotBlank() }.map { it.card.company }, ::cnKeep)
        val newAddress = snapField(r.address, matched.filter { (it.hasAddress || it.hasCompany) && it.card.address.isNotBlank() }.map { it.card.address }, ::addr)
        return if (newCompany == r.company && newAddress == r.address) r else r.copy(company = newCompany, address = newAddress)
    }

    private fun snapField(xRaw: String, candidates: List<String>, norm: (String) -> String): String {
        if (xRaw.isBlank() || candidates.isEmpty()) return xRaw
        val candNorm = norm(candidates.first())
        if (candidates.drop(1).any { norm(it) != candNorm }) return xRaw
        val xNorm = norm(xRaw)
        return if (xNorm != candNorm && ratio(xNorm, candNorm) >= SNAP_THRESHOLD) candidates.first() else xRaw
    }

    private fun nfkc(s: String): String = Normalizer.normalize(s, Normalizer.Form.NFKC)
    private fun base(s: String): String = BASE_STRIP.replace(nfkc(s), "")
    private fun cn(s: String): String = base(CORP_TYPE.replace(nfkc(s), "")).lowercase()
    private fun cnKeep(s: String): String = base(nfkc(s).replace("(株)", "株式会社").replace("(有)", "有限会社"))

    private fun addr(s: String): String {
        var t = DIGIT_PROLONGED.replace(DASH.replace(nfkc(s), "-"), "-")
        t = DIGIT_SPACE.replace(POSTAL_FIRST.replaceFirst(t, "").replace("〒", ""), "-")
        t = FLOOR.replace(CHOME_BAN.replace(GO.replace(base(t), "$1-"), "$1-"), "$1F")
        return NON_DIGIT_DASH.replace(MULTI_DASH.replace(t, "-"), "").trim('-').lowercase()
    }

    private fun addrKey(s: String): String {
        val a = PREF_PREFIX.replaceFirst(addr(s), "")
        return ADDR_KEY.find(a)?.groupValues?.get(1) ?: a
    }

    private fun zip(s: String): String? {
        val m = ZIP.find(DASH.replace(nfkc(s), "-")) ?: return null
        return m.groupValues[1] + m.groupValues[2]
    }

    private fun digits(s: String): String = nfkc(s).filter { it in '0'..'9' }
    private fun phoneSet(main: String, fax: String): Set<String> = listOf(digits(main), digits(fax)).filter { it.length >= 9 }.toSet()

    private fun emailDomain(s: String): String? {
        val at = s.indexOf('@')
        if (at < 0) return null
        val dom = nfkc(s.substring(at + 1)).trim().lowercase()
        return if (dom.isEmpty() || '.' !in dom || FREE_DOMAINS.containsMatchIn(dom)) null else dom
    }

    /** Ratcliff-Obershelp similarity matching Python difflib.SequenceMatcher(None, a, b).ratio() */
    internal fun ratio(a: String, b: String): Double {
        if (a.isEmpty() && b.isEmpty()) return 1.0
        if (a.isEmpty() || b.isEmpty()) return 0.0
        if (a == b) return 1.0
        var matches = 0
        val stack = ArrayDeque<IntArray>().apply { addLast(intArrayOf(0, a.length, 0, b.length)) }
        while (stack.isNotEmpty()) {
            val (alo, ahi, blo, bhi) = stack.removeLast()
            val n = bhi - blo
            var prev = IntArray(n); var curr = IntArray(n)
            var bestI = alo; var bestJ = blo; var bestSize = 0
            for (i in alo until ahi) {
                val ca = a[i]
                for (k in 0 until n) {
                    val len = if (ca == b[blo + k]) (if (k == 0) 1 else prev[k - 1] + 1) else 0
                    curr[k] = len
                    if (len > bestSize) { bestSize = len; bestI = i - len + 1; bestJ = blo + k - len + 1 }
                }
                val tmp = prev; prev = curr; curr = tmp
            }
            if (bestSize > 0) {
                matches += bestSize
                if (alo < bestI && blo < bestJ) stack.addLast(intArrayOf(alo, bestI, blo, bestJ))
                if (bestI + bestSize < ahi && bestJ + bestSize < bhi) stack.addLast(intArrayOf(bestI + bestSize, ahi, bestJ + bestSize, bhi))
            }
        }
        return 2.0 * matches / (a.length + b.length)
    }
}
