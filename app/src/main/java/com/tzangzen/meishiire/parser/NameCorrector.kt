package com.tzangzen.meishiire.parser

data class CorrectedNameResult(
    val lastName: String,
    val firstName: String,
    val lastNameKana: String,
    val firstNameKana: String,
    val nameConfidence: String,
    val corrections: List<String> = emptyList(),
    val isUncertain: Boolean = false,
    val titleAppends: List<String> = emptyList()
)

object NameCorrector {

    private val CHINESE_COMPOUND_SURNAMES = setOf(
        "欧阳", "司马", "上官", "诸葛", "东方", "皇甫", "尉迟", "公孙", "慕容", "令狐", "夏侯",
        "轩辕", "独孤", "澹台", "闻人", "长孙", "宇文", "司徒", "司空", "端木", "南宫", "西门",
        "百里", "呼延", "拓跋", "鲜于", "万俟", "赫连", "东郭", "南门", "羊舌", "微生", "梁丘",
        "左丘", "第五", "公冶", "宗政", "濮阳", "淳于", "单于", "太叔", "申屠", "公羊", "仲孙",
        "钟离", "乐正", "公良",
        "歐陽", "諸葛", "東方", "尉遲", "公孫", "軒轅", "澹臺", "長孫", "南宮", "西門",
        "鮮于", "萬俟", "赫連", "鍾離"
    )

    private val CHINESE_COMMON_SURNAMES = setOf(
        "王", "李", "张", "刘", "陈", "杨", "黄", "赵", "吴", "周", "徐", "孙", "马", "朱", "胡", "郭", "何", "高", "林", "罗", "郑", "梁", "谢", "宋", "唐", "许", "韩", "冯", "邓", "曹", "彭", "曾", "萧", "田", "董", "潘", "袁", "蔡", "蒋", "余", "于", "杜", "叶", "程", "魏", "苏", "吕", "丁", "任", "卢", "姚", "沈", "钟", "姜", "崔", "谭", "陆", "汪", "范", "金", "石", "廖", "贾", "夏", "韦", "付", "方", "白", "邹", "孟", "熊", "秦", "邱", "江", "尹", "薛", "闫", "段", "雷", "侯", "龙", "史", "陶", "黎", "贺", "顾", "毛", "郝", "龚", "邵", "万", "钱", "严", "覃", "武", "戴", "莫", "孔", "向", "汤",
        "陳", "黃", "張", "劉", "吳", "楊", "許", "鄭", "謝", "洪", "賴", "葉", "蘇", "莊", "呂", "蕭", "羅", "簡", "鍾", "游", "詹", "盧", "趙", "顏", "柯", "翁", "孫", "鄧", "傅", "卓", "阮", "馬", "溫", "龔"
    )

    private val JA_ADDITIONAL_SURNAMES = setOf(
        "越智",
        "髙橋", "渡邉", "渡邊", "齋藤", "斎藤", "齊藤", "﨑山", "崎山", "塚山", "塚山", "一ノ瀬", "茅ヶ崎", "嶋田", "島田"
    )

    private val KOREAN_HANJA_COMPOUND = setOf("南宮", "諸葛", "皇甫", "司空", "鮮于", "獨孤", "西門", "東方")
    private val KOREAN_HANGUL_COMPOUND = setOf("남궁", "제갈", "황보", "사공", "선우", "독고", "서문", "동방")
    private val KOREAN_COMMON_SURNAMES_HANJA = setOf("金", "李", "朴", "崔", "鄭", "姜", "趙", "尹", "張", "林", "韓", "吳", "申", "徐", "權", "黃", "安", "宋", "柳", "洪")
    private val KOREAN_COMMON_SURNAMES_HANGUL = setOf("김", "이", "박", "최", "정", "강", "조", "윤", "장", "임", "한", "오", "신", "서", "권", "황", "안", "송", "류", "홍")

    private val HONORIFICS = listOf("様", "さん", "先生", "氏", "殿", "君")
    private val LATIN_HONORIFICS = listOf("Mr.", "Mrs.", "Ms.", "Miss", "Mx.")
    private val TITLES_ACADEMIC = listOf("Dr.", "Prof.", "Ing.", "Dipl.-Ing.", "PhD", "Ph.D.", "MBA", "MD", "CPA", "博士", "教授", "技術士", "弁理士", "税理士", "行政書士", "司法書士", "社会保険労務士", "中小企業診断士")
    private val LEGAL_FORMS = listOf("株式会社", "有限会社", "合同会社", "（株）", "㈱", "有限公司", "股份有限公司", "Inc.", "Ltd.", "LLC", "Co.", "Corporation")
    private val ORG_STANDALONE_WORDS = listOf("大学", "学院", "病院", "医院", "研究所", "事務所", "銀行", "協会", "組合", "市役所", "公司", "集团", "集團", "Corporation", "代表取締役社長", "取締役", "代表取締役", "部長", "課長", "社長", "Manager", "Director", "总经理", "經理")
    private val COMMON_JA_GIVEN_ENDINGS = setOf(
        '郎', '太', '一', '二', '三', '介', '輔', '也', '史', '志', '樹', '彦', '雄', '夫', '男', '司', '明', '健', '誠', '裕', '美', '子', '恵', '香', '奈', '菜', '花', '里', '紀', '絵', '代', '実', '愛', '穂', '理', '咲'
    )
    private val NON_SPLIT_CHARS = setOf('々', 'ヶ', 'ケ', 'ノ', 'ツ')
    private val WESTERN_PREFIXES = setOf("van", "van der", "van den", "de", "de la", "del", "della", "di", "da", "dos", "das", "von", "zu", "le", "la", "du", "des", "bin", "ibn", "al-", "el-")
    private val WESTERN_SUFFIXES = setOf("Jr.", "Sr.", "II", "III", "IV")

    fun cleanGeneralText(text: String): String {
        if (text.isEmpty()) return ""
        var s = text.trim { it <= ' ' || it == '\u3000' || it == '\u00A0' }
        val sb = StringBuilder()
        for (ch in s) {
            when (ch) {
                '\u200B', '\u200D', '\uFEFF', '\u00AD', '\u200E', '\u200F' -> {}
                else -> sb.append(ch)
            }
        }
        s = sb.toString()
        s = s.replace("`", "").replace("**", "")
        if (s.startsWith("- ") || s.startsWith("• ") || s.startsWith("・ ")) {
            s = s.substring(2)
        }
        if ((s.startsWith("\"") && s.endsWith("\"")) || (s.startsWith("“") && s.endsWith("”")) || (s.startsWith("'") && s.endsWith("'"))) {
            if (s.length >= 2) s = s.substring(1, s.length - 1)
        }
        val placeholders = setOf("null", "NULL", "N/A", "n/a", "-", "--", "なし", "無し", "无", "無", "不明", "未知", "unknown", "Unknown", "未記載", "未记载", "(None)", "（无）", "名", "氏名", "名前")
        if (placeholders.contains(s.trim())) return ""
        s = s.replace(Regex("""[ \t\u3000\u00A0]+"""), " ").replace(Regex("""[\r\n]+"""), " ")
        var trimmed = s.trim { it <= ' ' || it == '\u3000' || it == '\u00A0' }
        // Convert trailing OCR-misread dash to "一" only when preceded by a Han char (not katakana prolonged sound)
        val dashMatch = Regex("([^\\s\\u3000\\u00A0])[\\s\\u3000\\u00A0]*[-ー―—]\\s*$").find(trimmed)
        if (dashMatch != null) {
            val prevChar = dashMatch.groupValues[1].last()
            val isKatakana = prevChar.code in 0x30A0..0x30FF
            val isHan = prevChar.code in 0x4E00..0x9FFF
            if (isHan && !isKatakana) {
                val base = trimmed.substring(0, dashMatch.range.first + dashMatch.groupValues[1].length).trimEnd()
                trimmed = base + "一"
            }
        }
        return trimmed
    }

    private fun stripExtraneous(
        raw: String,
        existingTitles: List<String>,
        appendedTitles: MutableList<String>,
        corrections: MutableList<String>
    ): Triple<String, Boolean, Boolean> {
        var s = cleanGeneralText(raw)
        if (s.isEmpty()) return Triple("", false, false)

        var hasStripped = false

        for (h in HONORIFICS) {
            if (s.endsWith(h) && s.length > h.length) {
                val cut = s.substring(0, s.length - h.length).trim()
                corrections.add("3.1.1: 移除敬称 '$h'")
                s = cut
                hasStripped = true
            }
        }
        val honorificTokens = s.split(Regex("""\s+""")).filter { it.isNotEmpty() }
        if (honorificTokens.size > 1) {
            val kept = mutableListOf<String>()
            for (t in honorificTokens) {
                if (HONORIFICS.contains(t)) {
                    corrections.add("3.1.1: 移除敬称 '$t'")
                    hasStripped = true
                } else {
                    kept.add(t)
                }
            }
            s = kept.joinToString(" ")
        }

        for (lh in LATIN_HONORIFICS) {
            val prefixWithSpace = "$lh "
            if (s.startsWith(prefixWithSpace, ignoreCase = true) && s.length > prefixWithSpace.length) {
                val cut = s.substring(prefixWithSpace.length).trim()
                corrections.add("3.1.1: 移除敬称 '$lh'")
                s = cut
                hasStripped = true
            }
        }

        val wordsForTitles = s.split(Regex("""\s+""")).filter { it.isNotEmpty() }
        val keptWords = mutableListOf<String>()
        for (w in wordsForTitles) {
            val matchedTitle = TITLES_ACADEMIC.firstOrNull { t ->
                if (t.any { it in 'a'..'z' || it in 'A'..'Z' }) {
                    t.equals(w, ignoreCase = true) || t.equals(w.trimEnd('.'), ignoreCase = true)
                } else {
                    t == w
                }
            }
            if (matchedTitle != null) {
                if (!existingTitles.contains(matchedTitle) && !appendedTitles.contains(matchedTitle)) {
                    appendedTitles.add(matchedTitle)
                }
                corrections.add("3.1.2: 剥离头衔 '$matchedTitle' 移至 titles")
                hasStripped = true
            } else {
                keptWords.add(w)
            }
        }
        s = keptWords.joinToString(" ")

        val hasCJK = s.any { NameSanitizer.isCJKCharacter(it) }
        val hasLatin = s.any { it in 'a'..'z' || it in 'A'..'Z' }
        if (hasCJK && hasLatin) {
            val stripped = NameSanitizer.stripLatinAnnotation(s)
            if (stripped != s) {
                corrections.add("3.1.3: 剥离汉字姓名后的罗马字注音")
                s = stripped
                hasStripped = true
            }
        }

        val tokens = s.split(Regex("""\s+""")).filter { it.isNotEmpty() }
        val remainingTokens = mutableListOf<String>()
        for (token in tokens) {
            val hasLegalForm = LEGAL_FORMS.any { lf ->
                if (lf.any { it in 'a'..'z' || it in 'A'..'Z' }) {
                    token.contains(Regex("""(?i)${WB}${Regex.escape(lf)}${WB}""")) || token.equals(lf, ignoreCase = true)
                } else {
                    token.contains(lf)
                }
            }
            val isSingleCharGov = (token.endsWith("省") || token.endsWith("庁")) && token.length >= 3
            val isOrgStandalone = ORG_STANDALONE_WORDS.any { org ->
                if (org.any { it in 'a'..'z' || it in 'A'..'Z' }) {
                    org.equals(token, ignoreCase = true)
                } else {
                    org == token
                }
            }

            if (hasLegalForm || isSingleCharGov || isOrgStandalone) {
                corrections.add("3.1.4: 剔除机构或头衔词 '$token'")
                hasStripped = true
            } else {
                remainingTokens.add(token)
            }
        }
        s = remainingTokens.joinToString(" ")
        if (s.isEmpty() && hasStripped) {
            return Triple("", true, true)
        }

        if (s.contains("@") || s.contains("://") || s.contains("TEL", ignoreCase = true) || s.contains("FAX", ignoreCase = true) || s.any { it.isDigit() }) {
            corrections.add("3.1.5: 误填联系方式/数字，清空姓名并标记不确定")
            return Triple("", true, false)
        }

        if (s.contains("(") && s.contains(")")) {
            val inside = s.substringAfter("(").substringBefore(")")
            s = s.replace("($inside)", "").trim()
            corrections.add("3.1.6: 移除括号内容")
            hasStripped = true
        }
        if (s.contains("（") && s.contains("）")) {
            val inside = s.substringAfter("（").substringBefore("）")
            s = s.replace("（$inside）", "").trim()
            corrections.add("3.1.6: 移除括号内容")
            hasStripped = true
        }

        return Triple(cleanGeneralText(s), false, hasStripped)
    }


    private fun isKatakanaForeign(name: String): Boolean {
        return name.contains('・') || name.contains('･')
    }

    private fun isPureLatin(name: String): Boolean {
        return name.isNotEmpty() && name.all {
            val ub = java.lang.Character.UnicodeBlock.of(it)
            ub === java.lang.Character.UnicodeBlock.BASIC_LATIN ||
            ub === java.lang.Character.UnicodeBlock.LATIN_1_SUPPLEMENT ||
            ub === java.lang.Character.UnicodeBlock.LATIN_EXTENDED_A ||
            ub === java.lang.Character.UnicodeBlock.LATIN_EXTENDED_B ||
            it.isWhitespace() || it in ".,'-"
        }
    }

    private fun isHangul(c: Char): Boolean {
        val ub = java.lang.Character.UnicodeBlock.of(c)
        return ub === java.lang.Character.UnicodeBlock.HANGUL_SYLLABLES ||
                ub === java.lang.Character.UnicodeBlock.HANGUL_JAMO ||
                ub === java.lang.Character.UnicodeBlock.HANGUL_COMPATIBILITY_JAMO
    }

    private val eucJpEncoder by lazy {
        try {
            java.nio.charset.Charset.forName("EUC-JP").newEncoder()
        } catch (e: Exception) {
            null
        }
    }

    private val gbkEncoder by lazy {
        try {
            java.nio.charset.Charset.forName("GBK").newEncoder()
        } catch (e: Exception) {
            null
        }
    }

    private val JA_KANJI_VARIANTS = setOf('髙', '﨑', '邉', '邊', '齋', '斎', '齊', '嶋', '櫻', '塚', '濵')

    private fun isPureSimplifiedHan(c: Char): Boolean {
        // Exclude Japanese compatibility kanji and name variants
        if (c.code in 0xF900..0xFAFF || JA_KANJI_VARIANTS.contains(c)) {
            return false
        }
        val euc = eucJpEncoder ?: return false
        val gbk = gbkEncoder ?: return false
        val s = c.toString()
        return gbk.canEncode(s) && !euc.canEncode(s)
    }

    private fun detectLanguageKind(name: String, kana: String, preferredLang: String): String {
        val full = name + kana
        if (full.any { isHangul(it) }) {
            return "ko"
        }
        if (full.any { it.code in 0x3040..0x309F || it.code in 0x30A0..0x30FF }) {
            return "ja"
        }
        val hanChars = name.filter { NameSanitizer.isCJKCharacter(it) }
        if (hanChars.isNotEmpty() && hanChars.any { isPureSimplifiedHan(it) }) {
            return "zh"
        }
        return if (preferredLang == "ko") "ko" else if (preferredLang.startsWith("zh")) "zh" else "ja"
    }

    private fun isJaSurname(cand: String): Boolean {
        return NameExtractor.JA_SURNAMES.contains(cand) || JA_ADDITIONAL_SURNAMES.contains(cand)
    }

    private fun splitJapanese(
        rawName: String,
        rawKana: String
    ): Triple<Pair<String, String>, Pair<String, String>, Boolean> {
        val name = rawName.trim()
        val kana = rawKana.trim().replace(' ', ' ')

        if (name.contains(" ") || name.contains(" ")) {
            val parts = name.split(Regex("""[ \u3000]+""")).filter { it.isNotEmpty() }
            if (parts.size == 2) {
                var kPair = Pair("", "")
                if (kana.contains(" ")) {
                    val kParts = kana.split(Regex("""\s+""")).filter { it.isNotEmpty() }
                    if (kParts.size == 2) kPair = Pair(kParts[0], kParts[1])
                }
                return Triple(Pair(parts[0], parts[1]), kPair, false)
            } else if (parts.size > 2) {
                return Triple(Pair(name, ""), Pair(kana, ""), true)
            }
        }

        var kanaPair: Pair<String, String>? = null
        if (kana.contains(" ")) {
            val kParts = kana.split(Regex("""\s+""")).filter { it.isNotEmpty() }
            if (kParts.size == 2) {
                kanaPair = Pair(kParts[0], kParts[1])
            }
        }

        val len = name.length
        if (len < 2) {
            return Triple(Pair(name, ""), Pair(kana, ""), true)
        }

        var bestSplit = -1
        var bestScore = -999
        var secondScore = -999

        for (k in 1 until len) {
            val lastCand = name.substring(0, k)
            val firstCand = name.substring(k)
            var score = 0

            val inDict = isJaSurname(lastCand)
            if (inDict) {
                score += 3
                if (k == 3) score += 2
                else if (k == 2) score += 1
            }

            if (COMMON_JA_GIVEN_ENDINGS.contains(firstCand.last())) {
                score += 1
            }

            if (k > 0 && NON_SPLIT_CHARS.contains(name[k - 1])) {
                score -= 5
            }

            val pattern = "${lastCand.length}+${firstCand.length}"
            if (pattern in listOf("2+2", "2+1", "2+3", "1+2", "3+2", "3+1")) {
                score += 1
            }

            if (kanaPair != null) {
                val ratio = lastCand.length.toDouble() / len.toDouble()
                val kRatio = kanaPair.first.length.toDouble() / (kanaPair.first.length + kanaPair.second.length).toDouble()
                if (kotlin.math.abs(ratio - kRatio) <= 0.25) {
                    score += 3
                }
            }

            if (score > bestScore) {
                secondScore = bestScore
                bestScore = score
                bestSplit = k
            } else if (score > secondScore) {
                secondScore = score
            }
        }

        if (bestSplit != -1 && bestScore >= 3 && (bestScore - secondScore >= 1 || kanaPair != null)) {
            val last = name.substring(0, bestSplit)
            val first = name.substring(bestSplit)
            var kOut = kanaPair ?: Pair("", "")
            if (kana.isNotEmpty() && !kana.contains(" ")) {
                val ratio = last.length.toDouble() / len.toDouble()
                val expectedKanaLen = (kana.length * ratio).toInt().coerceIn(1, kana.length - 1)
                kOut = Pair(kana.substring(0, expectedKanaLen), kana.substring(expectedKanaLen))
            }
            val markUncertain = kanaPair == null && (last.length == 3 || !isJaSurname(last))
            return Triple(Pair(last, first), kOut, markUncertain)
        }

        for (k in listOf(3, 2, 1)) {
            if (k < len) {
                val prefix = name.substring(0, k)
                if (isJaSurname(prefix)) {
                    return Triple(Pair(prefix, name.substring(k)), kanaPair ?: Pair("", ""), true)
                }
            }
        }

        return Triple(Pair(name, ""), Pair(kana, ""), true)
    }

    private fun splitChinese(full: String): Pair<String, String> {
        val s = full.trim()
        val len = s.length
        if (len == 2) {
            return Pair(s.substring(0, 1), s.substring(1))
        }
        if (len == 3) {
            val p2 = s.substring(0, 2)
            return if (CHINESE_COMPOUND_SURNAMES.contains(p2)) Pair(p2, s.substring(2)) else Pair(s.substring(0, 1), s.substring(1))
        }
        if (len == 4) {
            val p2 = s.substring(0, 2)
            if (CHINESE_COMPOUND_SURNAMES.contains(p2)) return Pair(p2, s.substring(2))
        }
        return Pair(s, "")
    }

    private fun splitKorean(full: String): Pair<String, String> {
        val s = full.trim()
        val len = s.length
        if (len == 2) {
            return Pair(s.substring(0, 1), s.substring(1))
        }
        if (len == 3) {
            val p2 = s.substring(0, 2)
            if (KOREAN_HANJA_COMPOUND.contains(p2) || KOREAN_HANGUL_COMPOUND.contains(p2)) {
                return Pair(p2, s.substring(2))
            }
            return Pair(s.substring(0, 1), s.substring(1))
        }
        if (len == 4) {
            val p2 = s.substring(0, 2)
            if (KOREAN_HANJA_COMPOUND.contains(p2) || KOREAN_HANGUL_COMPOUND.contains(p2)) {
                return Pair(p2, s.substring(2))
            }
        }
        return Pair(s, "")
    }

    private fun splitWestern(raw: String): Triple<String, String, Boolean> {
        val s = raw.trim()
        if (s.isEmpty()) return Triple("", "", false)

        if (s.contains(",")) {
            val parts = s.split(",").map { it.trim() }
            if (parts.size >= 2) return Triple(parts[0], parts[1], false)
        }

        val words = s.split(Regex("""\s+""")).filter { it.isNotEmpty() }
        if (words.size == 1) return Triple(words[0], "", true)

        val upperWords = words.filter { w -> w.all { it.isUpperCase() || it == '-' } && w.length >= 2 }
        if (upperWords.isNotEmpty() && upperWords.size < words.size) {
            val lastPart = upperWords.joinToString(" ")
            val firstPart = words.filter { !upperWords.contains(it) }.joinToString(" ")
            return Triple(lastPart, firstPart, false)
        }

        val lastWord = words.last()
        if (WESTERN_SUFFIXES.contains(lastWord) && words.size >= 3) {
            val lastName = "${words[words.size - 2]} $lastWord"
            val firstName = words.take(words.size - 2).joinToString(" ")
            return Triple(lastName, firstName, false)
        }

        for (i in 0 until words.size - 1) {
            val w = words[i].lowercase()
            if (WESTERN_PREFIXES.contains(w) || (i + 1 < words.size && WESTERN_PREFIXES.contains("$w ${words[i+1].lowercase()}"))) {
                val firstName = words.take(i).joinToString(" ")
                val lastName = words.drop(i).joinToString(" ")
                return Triple(lastName, firstName, false)
            }
        }

        if (words.size == 3) {
            val firstName = words[0]
            val lastName = "${words[1]} ${words[2]}"
            return Triple(lastName, firstName, false)
        }

        val lastName = words.last()
        val firstName = words.dropLast(1).joinToString(" ")
        return Triple(lastName, firstName, false)
    }

    fun correct(
        lastName: String,
        firstName: String,
        lastNameKana: String,
        firstNameKana: String,
        nameConfidence: String,
        preferredLang: String = "ja",
        ocrText: String = "",
        titles: List<String> = emptyList()
    ): CorrectedNameResult {
        val corrections = mutableListOf<String>()
        val appendedTitles = mutableListOf<String>()

        val (cLast, u1, strp1) = stripExtraneous(lastName, titles, appendedTitles, corrections)
        val (cFirst, u2, strp2) = stripExtraneous(firstName, titles, appendedTitles, corrections)

        var resLast = cLast
        var resFirst = cFirst
        var resLastKana = cleanGeneralText(lastNameKana).replace(' ', ' ')
        var resFirstKana = cleanGeneralText(firstNameKana).replace(' ', ' ')
        var isUncertain = u1 || u2 || strp1 || strp2
        var resConfidence = nameConfidence

        if (cFirst.isNotEmpty()) {
            if (cLast.length > 1 && cFirst.length == 1) {
                val full = cLast + cFirst
                if (full.all { NameSanitizer.isCJKCharacter(it) }) {
                    if (CHINESE_COMMON_SURNAMES.contains(cLast.substring(0, 1))) {
                        resLast = cLast.substring(0, 1)
                        resFirst = cLast.substring(1) + cFirst
                        corrections.add("3.5.4: 重新按中文单姓拆分")
                    }
                }
            }
        } else if (resLast.isNotEmpty()) {
            if (isKatakanaForeign(resLast)) {
                val parts = resLast.split(Regex("""[・･]+""")).filter { it.isNotEmpty() }
                if (parts.size >= 2) {
                    resFirst = parts[0]
                    resLast = parts.drop(1).joinToString("・")
                }
                isUncertain = true
                corrections.add("3.4.7: 片假名外国人姓名西方顺序拆分")
            } else if (isPureLatin(resLast)) {
                val (wLast, wFirst, wUnc) = splitWestern(resLast)
                resLast = wLast
                resFirst = wFirst
                if (wUnc) isUncertain = true
                corrections.add("3.8: 西方姓名拆分")
            } else if (resLast.contains("·") || resLast.contains("•") || resLast.contains("‧")) {
                isUncertain = true
            } else {
                val effectiveLang = detectLanguageKind(resLast, resLastKana, preferredLang)
                when (effectiveLang) {
                    "ko" -> {
                        val koSplit = splitKorean(resLast)
                        if (koSplit.second.isNotEmpty()) {
                            resLast = koSplit.first
                            resFirst = koSplit.second
                            corrections.add("3.7: 韩国姓名拆分")
                        } else {
                            isUncertain = true
                        }
                    }
                    "zh" -> {
                        val zhSplit = splitChinese(resLast)
                        if (zhSplit.second.isNotEmpty()) {
                            resLast = zhSplit.first
                            resFirst = zhSplit.second
                            corrections.add("3.5: 中文姓名拆分")
                        } else {
                            if (resLast.length == 4) isUncertain = true
                        }
                    }
                    else -> {
                        val jaSplit = splitJapanese(resLast, resLastKana)
                        resLast = jaSplit.first.first
                        resFirst = jaSplit.first.second
                        if (jaSplit.second.first.isNotEmpty() || jaSplit.second.second.isNotEmpty()) {
                            resLastKana = jaSplit.second.first
                            resFirstKana = jaSplit.second.second
                        }
                        if (jaSplit.third) isUncertain = true
                        corrections.add("3.4: 日本姓名拆分")
                    }
                }
            }
        }

        if (preferredLang != "ja") {
            if (resLastKana.isNotEmpty() || resFirstKana.isNotEmpty()) {
                resLastKana = ""
                resFirstKana = ""
                corrections.add("3.10: 非日文语言清空读音")
            }
        } else {
            val kanaRegex = Regex("""^[\u3040-\u309F\u30A0-\u30FF\u30FC\u30FB\s]*$""")
            if (!kanaRegex.matches(resLastKana) || !kanaRegex.matches(resFirstKana)) {
                resLastKana = ""
                resFirstKana = ""
                isUncertain = true
                corrections.add("3.10: 读音含有非法字符，清空并标记不确定")
            }
        }

        if (isUncertain || resFirst.isEmpty()) {
            resConfidence = "low"
        }

        return CorrectedNameResult(
            lastName = resLast,
            firstName = resFirst,
            lastNameKana = resLastKana,
            firstNameKana = resFirstKana,
            nameConfidence = resConfidence,
            corrections = corrections,
            isUncertain = isUncertain,
            titleAppends = appendedTitles
        )
    }
}
