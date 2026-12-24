package com.tzangzen.meishiire.parser

data class NameParseResult(
    val lastName: String = "",
    val firstName: String = "",
    val lastNameKana: String = "",
    val firstNameKana: String = "",
    val nameConfidence: String = "low"
)

object NameExtractor {

    private val COMPOUND_SURNAMES = listOf(
        "欧阳", "歐陽", "司马", "司馬", "上官", "诸葛", "諸葛", "夏侯",
        "东方", "東方", "皇甫", "尉迟", "尉遲", "慕容", "令狐", "公孙", "公孫",
        "长孙", "長孫", "宇文", "独孤", "獨孤", "司徒", "司空", "端木",
        "南宫", "南宮", "万俟", "萬俟", "闻人", "聞人", "夏候"
    )

    internal val JA_SURNAMES: Set<String> by lazy {
        try {
            val stream = NameExtractor::class.java.classLoader?.getResourceAsStream("surnames_ja.txt")
            if (stream != null) {
                stream.bufferedReader(Charsets.UTF_8).useLines { lines ->
                    lines.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
                }
            } else {
                emptySet()
            }
        } catch (_: Exception) {
            emptySet()
        }
    }

    data class NameSplitOutcome(
        val lastName: String,
        val firstName: String,
        val confidence: String
    )

    fun extract(context: ParsingContext, company: String = ""): NameParseResult {
        val unconsumed = context.getUnconsumedLines().map { context.nameView(it) }
        if (unconsumed.isEmpty()) return NameParseResult()

        val maxHeight = context.allLines.maxOfOrNull { it.height } ?: 0

        val eligible = unconsumed.filter { isEligibleNameCandidate(it.norm, company, context) }
        // Skip logo text that is a substring of company name, unless no candidates would remain
        val candidates = eligible.filter { c ->
            val t = c.norm.replace(" ", "")
            !(company.isNotEmpty() && t.length >= 2 && t.length < company.length && company.replace(" ", "").contains(t))
        }.ifEmpty { eligible }
        if (candidates.isEmpty()) return NameParseResult()

        val nameItem = candidates.maxByOrNull { scoreNameCandidate(it, maxHeight, context) }
            ?: return NameParseResult()

        context.recordSource("name", nameItem.index)
        context.markConsumed(nameItem.index)

        var rawKana = ""
        var nameText = nameItem.norm

        val mergedPieces = mergeSameRowPieces(nameItem, unconsumed, context)
        for (m in mergedPieces) if (m.index != nameItem.index) {
            context.recordSource("name", m.index)
            context.markConsumed(m.index)
        }
        if (mergedPieces.size > 1) nameText = joinPieces(mergedPieces)

        // Extract furigana reading (only when Japanese is preferred)

        if (context.preferredLang == "ja") {
            val inlineParenMatch = Regex("""[(（]([\u3040-\u309F\u30A0-\u30FF\s]+)[)）]""").find(nameText)
            if (inlineParenMatch != null) {
                rawKana = inlineParenMatch.groupValues[1].trim()
                nameText = nameText.replace(inlineParenMatch.value, "").trim()
            }

            if (rawKana.isEmpty()) {
                val readingCandidate = findReadingLine(nameItem, context)
                if (readingCandidate != null) {
                    rawKana = readingCandidate.norm.replace(Regex("""^(?:ふりがな|フリガナ)\s*[:：]?\s*"""), "").trim()
                    context.recordSource("reading", readingCandidate.index)
                    context.markConsumed(readingCandidate.index)
                }
            }
        } else {
            // When Japanese is not preferred, consume kana line to keep it out of notes without populating fields
            val readingCandidate = findReadingLine(nameItem, context)
            if (readingCandidate != null) {
                context.markConsumed(readingCandidate.index)
            }
        }

        // Consume matching romaji/English or alternate CJK name lines so bilingual cards do not leak them into notes
        if (nameItem.norm.any { it.code >= 128 }) {
            val romajiCandidate = findRomajiNameLine(nameItem, context)
            if (romajiCandidate != null) {
                context.markConsumed(romajiCandidate.index)
            }
        }
        if (company.isNotEmpty()) {
            for (c in candidates) {
                if (c.index != nameItem.index && (isRomajiName(c.norm) || isLikelyStandalonePersonName(c.norm, c.height, maxHeight))) {
                    context.markConsumed(c.index)
                }
            }
        }

        val (lastNameKana, firstNameKana) = if (context.preferredLang == "ja") {
            splitReadingKana(rawKana)
        } else {
            Pair("", "")
        }

        nameText = fixHanNameKatakanaLookalikes(nameText)

        val splitOutcome = splitPersonNameWithAllEvidence(
            nameItem = if (mergedPieces.size > 1) nameItem.copy(charBoxes = null) else nameItem,
            text = nameText,
            lastNameKana = lastNameKana,
            firstNameKana = firstNameKana,
            context = context
        )

        return NameParseResult(
            lastName = splitOutcome.lastName,
            firstName = splitOutcome.firstName,
            lastNameKana = lastNameKana,
            firstNameKana = firstNameKana,
            nameConfidence = splitOutcome.confidence
        )
    }

    /** Restore lookalike katakana (ニ/ロ/ー) inside or trailing a Han name back to 二/口/一. */
    private fun fixHanNameKatakanaLookalikes(nameText: String): String {
        val compact = nameText.filter { !it.isWhitespace() }
        if (compact.length < 2 || compact[0] in "ニロー") return nameText
        if (!compact.any { it in "ニロー" }) return nameText
        if (!compact.all { TextNormalizer.isHan(it) || it in "ニロー" }) return nameText
        return buildString(nameText.length) {
            for (ch in nameText) {
                append(
                    when (ch) {
                        'ニ' -> '二'
                        'ロ' -> '口'
                        'ー' -> '一'
                        else -> ch
                    }
                )
            }
        }
    }

    private val FOREIGN_NAME_REGEX = Regex("""([ァ-ヶー]{2,})\s*[·・･]\s*([ァ-ヶー]{2,})""")

    // Same-row fragment merge thresholds: gap multiplier, height diff ratio, vertical center diff ratio, max chars per piece
    private const val G = 3.5
    private const val HR = 0.32
    private const val VC = 0.32
    private const val P = 3

    private fun isNamePiece(l: IndexedLine): Boolean {
        val t = l.norm.replace(" ", "")
        return t.length in 1..P &&
            t.all { TextNormalizer.isHan(it) || it == '々' || it == 'ヶ' } &&
            !DeptTitleExtractor.isSingleWholeTitle(t) && (l.norm.contains(" ") || t.length < 2 || !DeptTitleExtractor.isDepartmentPhrase(t))
    }

    private fun isKatakanaPiece(l: IndexedLine): Boolean {
        val t = l.norm.replace(" ", "")
        return t.length in 2..6 && t.all { it in 'ァ'..'ヺ' || it == 'ー' }
    }

    private fun mergeSameRowPieces(seed: IndexedLine, pool: List<IndexedLine>, context: ParsingContext): List<IndexedLine> {
        if (context.preferredLang == "en" || seed.height <= 0) return listOf(seed)
        fun sameRow(it: IndexedLine) = it.index != seed.index &&
            Math.abs(it.height - seed.height) <= HR * maxOf(it.height, seed.height) &&
            Math.abs((it.top + it.bottom) - (seed.top + seed.bottom)) / 2.0 <= VC * seed.height
        // 片假名外国人名“名 姓”分两块：只接紧邻左侧的一块
        if (context.preferredLang == "ja" && isKatakanaPiece(seed)) {
            val left = pool.firstOrNull {
                sameRow(it) && isKatakanaPiece(it) && (seed.left - it.right) >= 0 && (seed.left - it.right) <= 1.5 * seed.height
            }
            return listOfNotNull(left, seed)
        }
        if (!isNamePiece(seed)) return listOf(seed)
        // 块首竖线类杂字（」聡）先去掉再判断
        val row = pool.map { it.copy(norm = it.norm.trimStart('」', '「', '|', '｜').trim()) }
            .filter { sameRow(it) && isNamePiece(it) }
        val out = mutableListOf(seed)
        while (out.size < 4) {
            val l = out.first(); val r = out.last()
            val next = row.filter { it !in out }.map { c ->
                c to (if (c.left >= r.left) c.left - r.right else l.left - c.right)
            }.filter { it.second >= -(if (row.size == 1) 0.7 else 0.2) * seed.height && it.second <= G * seed.height }.minByOrNull { it.second }?.first ?: break
            if ((out + next).sumOf { it.norm.replace(" ", "").length } > 6) break
            if (next.left >= r.left) out.add(next) else out.add(0, next)
        }
        if (context.preferredLang == "ja" && out.size == 1 && seed.norm.replace(" ", "") in JA_SURNAMES) {
            pool.firstOrNull {
                val t = it.norm.replace(" ", "")
                sameRow(it) && t.length in 1..4 && t.all { c -> TextNormalizer.isHiragana(c) } &&
                    (it.left - seed.right) >= -0.2 * seed.height && (it.left - seed.right) <= G * seed.height
            }?.let { out.add(it) }
        }
        return out
    }

    /** Largest gap between fragments marks the name boundary; if left piece has an internal space and is not a known surname, defer to dictionary split. */
    private fun joinPieces(ps: List<IndexedLine>): String {
        val t = ps.map { it.norm.replace(" ", "") }
        val cut = (1 until ps.size).maxByOrNull { ps[it].left - ps[it - 1].right }!!
        val last = t.take(cut).joinToString(""); val first = t.drop(cut).joinToString("")
        return if (ps.none { it.norm.contains(" ") } || last in JA_SURNAMES) "$last $first" else last + first
    }

    fun isLikelyStandalonePersonName(text: String, height: Int, maxHeight: Int): Boolean {
        val clean = text.trim()
        if (clean.length > 25 || clean.isEmpty()) return false
        if (clean.any { it.isDigit() }) return false
        if (clean.any { it == '/' || it == '／' || it == '|' || it == '｜' }) return false
        if (CompanyExtractor.containsLegalEntityKeyword(clean)) return false
        if (DeptTitleExtractor.isSingleWholeTitle(clean) || DeptTitleExtractor.isDepartmentPhrase(clean)) return false
        if (AddressExtractor.isAddressStartLine(clean)) return false
        if (isPureKana(clean)) return false
        if (maxHeight > 0 && height >= maxHeight * 0.70 && clean.length in 2..20) return true
        return false
    }

    private fun isEligibleNameCandidate(text: String, company: String, context: ParsingContext): Boolean {
        val clean = text.trim()
        if (clean.isEmpty() || clean.length > 35) return false
        if (company.isNotEmpty() && clean == company) return false
        if (clean.any { it.isDigit() }) return false
        if (isPureKana(clean)) return false
        if (clean.startsWith("〒") || clean.startsWith("http") || clean.startsWith("www")) return false
        if (CompanyExtractor.containsLegalEntityKeyword(clean)) return false
        if (DeptTitleExtractor.isSingleWholeTitle(clean)) return false
        return true
    }

    private fun scoreNameCandidate(item: IndexedLine, maxHeight: Int, context: ParsingContext): Double {
        var score = 0.0
        val text = item.norm.trim()
        val isLatin = text.all { it.code < 128 && (it.isLetter() || it == ' ' || it == ',' || it == '.') }

        if (maxHeight > 0) {
            score += (item.height.toDouble() / maxHeight.toDouble()) * 50.0
        }

        val lenWithoutSpaces = text.replace(" ", "").length
        if (lenWithoutSpaces in 2..4) {
            score += 30.0
        } else if (lenWithoutSpaces in 5..12) {
            score += 15.0
        }

        if (context.preferredLang == "en") {
            if (isLatin) score += 45.0
        } else {
            if (!isLatin) score += 45.0
            if (text.all { TextNormalizer.isHan(it) || it == ' ' || it == '々' }) {
                score += 20.0
            }
        }

        val totalLines = context.allLines.size
        if (totalLines > 0) {
            val relPos = item.index.toDouble() / totalLines.toDouble()
            if (relPos in 0.15..0.85) {
                score += 10.0
            }
        }

        return score
    }

    private fun findReadingLine(nameItem: IndexedLine, context: ParsingContext): IndexedLine? {
        val unconsumed = context.getUnconsumedLines()
        val adjacent = unconsumed.filter {
            Math.abs(it.index - nameItem.index) <= 2 && isPureKana(it.norm)
        }
        if (adjacent.isNotEmpty()) {
            return adjacent.minByOrNull { Math.abs(it.index - nameItem.index) }
        }
        return unconsumed.firstOrNull {
            it.norm.startsWith("ふりがな") || it.norm.startsWith("フリガナ")
        }
    }

    private fun findRomajiNameLine(nameItem: IndexedLine, context: ParsingContext): IndexedLine? {
        val unconsumed = context.getUnconsumedLines()
        return unconsumed.firstOrNull {
            Math.abs(it.index - nameItem.index) <= 2 && isRomajiName(it.norm)
        }
    }

    private fun isPureKana(text: String): Boolean {
        val clean = text.replace(Regex("""^(?:ふりがな|フリガナ)\s*[:：]?\s*"""), "").replace(" ", "").trim()
        if (clean.isEmpty()) return false
        return clean.all { TextNormalizer.isHiragana(it) || TextNormalizer.isKatakana(it) }
    }

    private fun isRomajiName(text: String): Boolean {
        val clean = text.trim()
        val tokens = clean.split(" ").filter { it.isNotEmpty() }
        if (tokens.size in 2..4 && clean.all { it.isLetter() || it == ' ' || it == ',' || it == '.' }) {
            return true
        }
        return false
    }

    private fun splitPersonNameWithAllEvidence(
        nameItem: IndexedLine,
        text: String,
        lastNameKana: String,
        firstNameKana: String,
        context: ParsingContext
    ): NameSplitOutcome {
        val clean = text.trim()
        val isEnglishOnly = clean.all { it.code < 128 && (it.isLetter() || it == ' ' || it == ',' || it == '.') }

        // 1. English preferred language or ASCII-only text
        if (isEnglishOnly || context.preferredLang == "en") {
            val (last, first) = splitEnglishName(clean)
            val conf = if (first.isNotEmpty()) "high" else "low"
            return NameSplitOutcome(last, first, conf)
        }

        // 2. Chinese context
        if (context.isChineseContext) {
            val (last, first) = splitChineseName(clean)
            val conf = if (first.isNotEmpty()) "high" else "low"
            return NameSplitOutcome(last, first, conf)
        }

        // 3. Japanese: character physical gap check (highest priority)
        val charBoxes = nameItem.charBoxes?.filter { !it.char.isWhitespace() }
        var spacingSplitIndex: Int? = null

        if (charBoxes != null && charBoxes.size >= 2) {
            val charWidths = charBoxes.map { (it.right - it.left).coerceAtLeast(1) }.sorted()
            val medianWidth = charWidths[charWidths.size / 2].toDouble()

            val gaps = mutableListOf<Pair<Int, Double>>()
            for (i in 0 until charBoxes.size - 1) {
                val gap = (charBoxes[i + 1].left - charBoxes[i].right).coerceAtLeast(0).toDouble()
                gaps.add(Pair(i, gap))
            }

            val maxGapEntry = gaps.maxByOrNull { it.second }
            if (maxGapEntry != null) {
                val otherGaps = gaps.filter { it.first != maxGapEntry.first }.map { it.second }
                val medianOtherGap = if (otherGaps.isNotEmpty()) {
                    val sorted = otherGaps.sorted()
                    sorted[sorted.size / 2]
                } else {
                    0.0
                }

                val meetsWidthThreshold = maxGapEntry.second >= (0.6 * medianWidth)
                val meetsRatioThreshold = if (medianOtherGap > 0.0) {
                    maxGapEntry.second >= (2.0 * medianOtherGap)
                } else {
                    maxGapEntry.second >= (0.6 * medianWidth)
                }

                if (meetsWidthThreshold && meetsRatioThreshold) {
                    spacingSplitIndex = maxGapEntry.first
                }
            }
        }

        // Foreign katakana name in "given・family" order
        FOREIGN_NAME_REGEX.matchEntire(clean)?.let { return NameSplitOutcome(it.groupValues[2], it.groupValues[1], "low") }

        val charsWithoutSpace = clean.replace(" ", "")

        if (spacingSplitIndex != null) {
            val splitIdx = spacingSplitIndex + 1
            if (splitIdx in 1 until charsWithoutSpace.length) {
                val lastNameFromSpacing = charsWithoutSpace.substring(0, splitIdx)
                val firstNameFromSpacing = charsWithoutSpace.substring(splitIdx)
                return NameSplitOutcome(lastNameFromSpacing, firstNameFromSpacing, "high")
            }
        }

        // 4. If text contains spaces, split directly on space (family first, given last)
        if (clean.contains(" ")) {
            val parts = clean.split(" ").filter { it.isNotEmpty() }
            if (parts.size >= 2) {
                return NameSplitOutcome(parts[0], parts.subList(1, parts.size).joinToString(" "), "high")
            }
        }

        // 5. Japanese without spaces or coordinates: use candidate splits, dictionary, and reading
        val nameClean = charsWithoutSpace
        val len = nameClean.length
        if (len <= 1) {
            return NameSplitOutcome(nameClean, "", "low")
        }

        data class CandidateSplit(
            val splitIdx: Int,
            val inDictionary: Boolean,
            val isScriptBoundary: Boolean,
            val isRepeatBoundary: Boolean
        )

        val candidateMap = mutableMapOf<Int, CandidateSplit>()

        for (i in 1 until len) {
            val prefix = nameClean.substring(0, i)
            if (JA_SURNAMES.contains(prefix)) {
                candidateMap[i] = CandidateSplit(i, inDictionary = true, isScriptBoundary = false, isRepeatBoundary = false)
            }
        }

        for (i in 1 until len) {
            val prevIsHan = TextNormalizer.isHan(nameClean[i - 1])
            val currIsKana = TextNormalizer.isHiragana(nameClean[i]) || TextNormalizer.isKatakana(nameClean[i])
            if (prevIsHan && currIsKana) {
                val existing = candidateMap[i]
                candidateMap[i] = CandidateSplit(
                    splitIdx = i,
                    inDictionary = existing?.inDictionary ?: false,
                    isScriptBoundary = true,
                    isRepeatBoundary = existing?.isRepeatBoundary ?: false
                )
            }
        }

        val repeatIdx = nameClean.indexOf('々')
        if (repeatIdx != -1 && repeatIdx + 2 <= len) {
            val afterRepeat = repeatIdx + 2
            if (afterRepeat < len) {
                val existing = candidateMap[afterRepeat]
                candidateMap[afterRepeat] = CandidateSplit(
                    splitIdx = afterRepeat,
                    inDictionary = existing?.inDictionary ?: false,
                    isScriptBoundary = existing?.isScriptBoundary ?: false,
                    isRepeatBoundary = true
                )
            }
        }

        val hasReadingSplit = lastNameKana.isNotEmpty() && firstNameKana.isNotEmpty()
        if (hasReadingSplit) {
            val lkLen = lastNameKana.length.toDouble()
            val fkLen = firstNameKana.length.toDouble()

            val scoredCandidates = candidateMap.values.mapNotNull { cand ->
                val lastKanjiCount = cand.splitIdx.toDouble()
                val firstKanjiCount = (len - cand.splitIdx).toDouble()

                val lastRatio = lkLen / lastKanjiCount
                val firstRatio = fkLen / firstKanjiCount

                if (lastRatio in 1.0..3.5 && firstRatio in 1.0..3.5) {
                    val diff = Math.abs(lastRatio - firstRatio)
                    val score = diff - (if (cand.inDictionary) 1.0 else 0.0) - (if (cand.isRepeatBoundary) 0.5 else 0.0)
                    Pair(cand, score)
                } else null
            }

            if (scoredCandidates.isNotEmpty()) {
                val best = scoredCandidates.minByOrNull { it.second }!!.first
                val last = nameClean.substring(0, best.splitIdx)
                val first = nameClean.substring(best.splitIdx)
                return NameSplitOutcome(last, first, "high")
            }
        }

        if (candidateMap.isNotEmpty()) {
            val candidates = candidateMap.values.toList()
            if (candidates.size == 1) {
                val best = candidates.first()
                val last = nameClean.substring(0, best.splitIdx)
                val first = nameClean.substring(best.splitIdx)
                return NameSplitOutcome(last, first, "high")
            }

            val dictCandidates = candidates.filter { it.inDictionary }
            if (dictCandidates.isNotEmpty()) {
                val best = if (len == 4 && dictCandidates.any { it.splitIdx == 2 }) {
                    dictCandidates.first { it.splitIdx == 2 }
                } else {
                    dictCandidates.maxByOrNull { it.splitIdx }!!
                }
                val last = nameClean.substring(0, best.splitIdx)
                val first = nameClean.substring(best.splitIdx)
                return NameSplitOutcome(last, first, "high")
            }

            val best = candidates.first()
            val last = nameClean.substring(0, best.splitIdx)
            val first = nameClean.substring(best.splitIdx)
            return NameSplitOutcome(last, first, "high")
        }

        if (nameClean.all { TextNormalizer.isHan(it) }) {
            when (len) {
                2 -> return NameSplitOutcome(nameClean.substring(0, 1), nameClean.substring(1, 2), "low")
                3 -> return NameSplitOutcome(nameClean.substring(0, 1), nameClean.substring(1, 3), "low")
                4 -> return NameSplitOutcome(nameClean.substring(0, 2), nameClean.substring(2, 4), "low")
            }
        }

        return NameSplitOutcome(nameClean, "", "low")
    }

    private fun splitEnglishName(text: String): Pair<String, String> {
        if (text.contains(",")) {
            val parts = text.split(",").map { capitalizeWord(it.trim()) }.filter { it.isNotEmpty() }
            return if (parts.size >= 2) {
                Pair(parts[0], parts.subList(1, parts.size).joinToString(" "))
            } else {
                Pair(parts[0], "")
            }
        }

        val rawTokens = text.split(" ").map { it.trim() }.filter { it.isNotEmpty() }
        if (rawTokens.size >= 2) {
            // Recognize all-caps surname on business cards (e.g. YAMADA Taro -> last=Yamada, first=Taro)
            val upperIndices = rawTokens.indices.filter { rawTokens[it].all { c -> c.isUpperCase() || c == '.' } }
            if (upperIndices.size == 1 && upperIndices.first() == 0 && rawTokens.size == 2) {
                val last = capitalizeWord(rawTokens[0])
                val first = capitalizeWord(rawTokens[1])
                return Pair(last, first)
            }
            // Standard English name: given first, family last
            val first = rawTokens.subList(0, rawTokens.size - 1).joinToString(" ") { capitalizeWord(it) }
            val last = capitalizeWord(rawTokens.last())
            return Pair(last, first)
        } else {
            return Pair(capitalizeWord(rawTokens.firstOrNull() ?: ""), "")
        }
    }

    private fun capitalizeWord(word: String): String {
        val tokens = word.split(" ").filter { it.isNotEmpty() }
        return tokens.joinToString(" ") { t ->
            if (t.all { it.isUpperCase() }) {
                t.lowercase().replaceFirstChar { it.uppercase() }
            } else {
                t
            }
        }
    }

    private fun splitChineseName(text: String): Pair<String, String> {
        val clean = text.replace(" ", "").trim()
        val len = clean.length

        when {
            len <= 1 -> return Pair(clean, "")
            len == 2 -> return Pair(clean.substring(0, 1), clean.substring(1, 2))
            len == 3 -> return Pair(clean.substring(0, 1), clean.substring(1, 3))
            len == 4 -> {
                val matchedCompound = COMPOUND_SURNAMES.firstOrNull { clean.startsWith(it) }
                return if (matchedCompound != null) {
                    Pair(clean.substring(0, 2), clean.substring(2, 4))
                } else {
                    // 4-char Chinese names are typically compound/double surnames; fallback to 2+2
                    Pair(clean.substring(0, 2), clean.substring(2, 4))
                }
            }
            else -> return Pair(clean, "")
        }
    }

    private fun splitReadingKana(rawKana: String): Pair<String, String> {
        val clean = rawKana.trim()
        if (clean.isEmpty()) return Pair("", "")
        val parts = clean.split(" ").filter { it.isNotEmpty() }
        return if (parts.size >= 2) {
            Pair(parts[0], parts.subList(1, parts.size).joinToString(" "))
        } else {
            Pair(clean, "")
        }
    }
}
