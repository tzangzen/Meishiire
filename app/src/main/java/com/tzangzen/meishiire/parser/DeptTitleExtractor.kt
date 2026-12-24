package com.tzangzen.meishiire.parser

data class DeptTitleParseResult(
    val department: String = "",
    val titles: List<String> = emptyList()
)

object DeptTitleExtractor {

    private val OFFICE_LABEL = Regex("""^[^0-9〒]{0,12}?(?:本社|本店|支社|支店|営業所|事業所|工場|出張所|分室|センター|本部)(?:\s*\([^)]*\))?(?:[·・、\s/].*(?:本社|本店|支社|支店|工場|営業所)(?:\s*\([^)]*\))?)?$""")
    private val HEAD_OFFICE = Regex("""(?:本社|分室)(?:[·・]工場)?$""")
    private val HEAD_OFFICE_EXACT = Regex("""^本社(?:[·・]工場)?$""")
    private val ADDR_HINT = Regex("""〒|^[TI]?\s?\d{3}-\d{4}|[都道府県市区].*\d""")
    private val KEN_PREFIX = Regex("""^(?:[(（]兼[)）]|兼)\s*""")
    private val KEN_SUFFIX = Regex("""\s*兼務?$""")
    // 「兼 …」 continuation line: no digits, not address-like
    private val KEN_CONT_LINE = Regex("""^兼\s*[(（]?[^\d０-９]{1,24}$""")
    private val KEN_CONT_ADDR = Regex("""[都道府県市区町村郡]|丁目|番地""")
    private val DEGREE = Regex("""^(?:博士\s*[(（]\s*[^()（）]{1,6}[)）]|[^\s()（）]{1,3}学博士)""")
    private val DEG_TAIL = Regex("""^(.*[^\s・·･])[\s・·･]*(博士\s*[(（][^()（）]{1,6}[)）]|[エ工理医農薬]学博士)$""")
    private val EXEC = Regex("""取締役|役員|監査役|理事|会長|社長""")
    private val GROUP_LEADER_TAIL_REGEX = Regex("""^(?:サブ)?(?:リーダ|マネ)""")
    private val GROUP_LEADER_TITLE_REGEX = Regex("""(?:グループ|チーム)(?:サブ)?(?:リーダー?|マネージャー?|マネジャー)$""")
    private val NON_TITLE_DEPT_CHAR_REGEX = Regex("""[部課室](?!長)""")
    private val JA_COMPOUND_NUM_DEPT_REGEX = Regex("""[0-9](?:課|部|室|係)(?!長)""")
    private val JA_COMPOUND_DEPT_DIGIT_REGEX = Regex("""(?:部|課|室|係)[0-9]""")
    private val JA_COMPOUND_TITLE_SUFFIXES: List<String> by lazy {
        OrgDictionaries.JA_BASE_TITLE_SUFFIXES + listOf("常務", "専務", "理事")
    }
    private val JA_EXEC_DEPT_PREFIXES = listOf("常務執行役員", "専務取締役", "常務取締役", "執行役員", "取締役")
    private val JA_GLUED_SPLIT_TITLE_TAILS = listOf(
        "担当課長", "課長代理", "部長代理", "担当部長",
        "副課長", "課長", "次長", "係長", "専任", "主任", "主査", "部長"
    )
    private val JA_GLUED_SPLIT_TITLES: List<String> by lazy {
        (OrgDictionaries.TITLE_KEYWORDS.filter { kw ->
            kw.any { it.code >= 128 } && JA_GLUED_SPLIT_TITLE_TAILS.any { kw.endsWith(it) }
        } + "副課長")
            .distinct()
            .sortedByDescending { it.length }
    }

    private fun degNorm(t: String) = t.replace("エ学", "工学").replace(Regex("""\s+"""), "")
    private fun isDeg(t: String) = DEGREE.containsMatchIn(t)

    private fun isOfficeAddressLabel(item: IndexedLine, ctx: ParsingContext): Boolean {
        if (!OFFICE_LABEL.matches(item.norm)) return false
        val h = item.bottom - item.top
        if (h <= 0) return false
        val below = ctx.allLines.filter { it.index != item.index && it.top >= item.top + h * 0.5 && it.left < item.right && it.right > item.left }
            .minByOrNull { it.top } ?: return false
        return below.top - item.bottom < h * 1.5 && (ADDR_HINT.containsMatchIn(below.norm) || AddressExtractor.isAddressStartLine(below.norm))
    }

    private val EN_HEAD_NOUN_SET: Set<String> by lazy {
        OrgDictionaries.EN_TITLE_HEAD_NOUNS.map { it.lowercase() }.toSet()
    }

    private val EN_MODIFIER_SET: Set<String> by lazy {
        OrgDictionaries.EN_TITLE_MODIFIERS.map { it.lowercase() }.toSet()
    }

    private val EN_FUNCTION_WORD_SET: Set<String> by lazy {
        OrgDictionaries.EN_TITLE_FUNCTION_WORDS.map { it.lowercase() }.toSet()
    }

    private val EN_HIGH_RANK_HEAD_NOUNS = setOf(
        "director", "officer", "president", "chief", "head", "vp", "evp", "svp", "gm",
        "chairman", "chairwoman", "chairperson", "partner", "founder", "co-founder",
        "owner", "principal", "controller", "treasurer", "superintendent",
        "ceo", "coo", "cfo", "cto", "cio", "cmo", "cso", "cpo", "cro", "clo",
        "chro", "ciso", "cdo", "cco", "cao"
    )

    // Rank/seniority-only modifiers that cannot start an English department name (excludes regional / general / technical / group / national / area / strategic / enterprise / corporate)
    private val EN_RANK_ONLY_MODIFIER_SET = setOf(
        "senior", "principal", "lead", "chief", "associate", "assistant",
        "managing", "executive", "deputy", "vice", "junior", "staff",
        "interim", "acting", "founding", "honorary", "visiting", "distinguished",
        "sr.", "jr.", "sr", "jr"
    )

    private val EN_C_SUITE_ABBRS = setOf(
        "CPO", "CRO", "CLO", "CHRO", "CISO", "CDO", "CCO", "CAO"
    )

    private val EN_OF_FOR_PREFIXES = listOf(
        listOf("vice", "president"),
        listOf("general", "manager"),
        listOf("head"),
        listOf("director"),
        listOf("vp"),
        listOf("manager"),
        listOf("chief")
    )

    private val CJK_DEPT_KEYWORDS: List<String> by lazy {
        (OrgDictionaries.DEPARTMENT_KEYWORDS.filter { kw -> kw.any { it.code >= 128 } } +
            OrgDictionaries.ZH_DEPT_KEYWORDS)
            .distinct()
            .sortedByDescending { it.length }
    }

    private fun isEnglishLang(preferredLang: String): Boolean = preferredLang == "en"

    private fun isChineseLang(preferredLang: String): Boolean =
        preferredLang == "zh-CN" || preferredLang == "zh-TW"

    data class ExtractedDeptTitleItem(
        val item: IndexedLine,
        val deptPart: String,
        val titleList: List<String>,
        val isLatinOnly: Boolean
    )

    private val SPACED_SINGLE_CHAR_LINE_REGEX = Regex("""^\S(?:\s+\S)+$""")
    private val TRAILING_PARENS_REGEX = Regex("""\s*[(（][^()（）]*[)）]$""")
    private val EN_TITLE_AND_JOIN_REGEX = Regex("""(?i)\s+(?:&|and)\s+""")
    private val DEPT_LONG_DIGITS_REGEX = Regex("""\d{4,}""")
    private val STRONG_DEPT_TAIL = Regex("(?:本部|部|課|室|事業所|営業所|センター|センタ|支社|支店|製作所|工場|本社|事務所|研究所|局|班|係)$")
    // 部门为空时，整条职位是「X支店長／X支社長」则部门＝X支店；副・代理・役员头衔粘连的不算
    private val BRANCH_HEAD_TITLE = Regex("""^([^副役締支兼長代理\s]{2,6}(?:支店|支社))長$""")
    // 部门为空、且职位里只有一个「…長」时，「X事業部長／X事業本部長／X推進室長／プロジェクト本部本部長」派生部门
    private val DIVISION_HEAD_TITLE = Regex(
        """^(?:(?:常務|専務|上席)?(?:執行役員|取締役)[ 　]*)*([^\s副兼締役長代理]{2,12}(?:事業部|事業本部|推進室)|プロジェクト本部)(?:本部)?長$"""
    )
    private val HEAD_POST = Regex("[部室課所店]長")
    private val DEPT_KANA_TAIL_REGEX = Regex("^([\\u4e00-\\u9fff]{1,6}(?:本部|部|課|室))([\\u30a1-\\u30f6ー]{3,8})$")
    // 整行兜底：只认以 ラボ／セールス 结尾的纯部门行；不进关键词表，避免拆开「セールスマネージャー」
    // ラボ 前缀须 ≥6 字：短的「量子ラボ」多是无后缀公司名
    private val SUFFIX_ONLY_DEPT_LINE = Regex("""^(?![^\n]*(?:株式会社|有限会社|合同会社))(?:[^\d０-９@:：。、]{2,20}セールス|[^\d０-９@:：。、]{6,20}ラボ)$""")

    private fun normalizeSpacedTitleLine(line: String): String {
        val trimmed = line.trim()
        if (!SPACED_SINGLE_CHAR_LINE_REGEX.matches(trimmed)) return line
        val collapsed = trimmed.replace(Regex("""\s+"""), "")
        return if (isExactKeywordTitle(collapsed)) collapsed else line
    }

    fun extract(context: ParsingContext): DeptTitleParseResult {
        val maxHeight = context.allLines.maxOfOrNull { it.height } ?: 0
        val extractedList = mutableListOf<ExtractedDeptTitleItem>()

        val unconsumed = context.getUnconsumedLines()
        // OCR split a 2-char title into two blocks (e.g. "課" + "長<surname>", "主" + "任"): same line, 1-char left block combining into a title keyword
        val splitTitle = mutableMapOf<Int, Pair<String, String>>()
        val splitSkip = mutableSetOf<Int>()
        if (context.preferredLang == "ja") {
            for (x in unconsumed) {
                val xt = x.norm.trim()
                if (xt.isEmpty() || x.index in splitSkip || x.index in splitTitle) continue
                val p = unconsumed.firstOrNull { p ->
                    val pt = p.norm.trim()
                    p.index != x.index && p.index !in splitSkip && pt.length == 1 && TextNormalizer.isHan(pt[0]) &&
                        p.right <= x.left && (x.left - p.right).toDouble() <= (if (xt.length == 1) 6.0 else 1.6) * maxOf(x.height, 1) &&
                        minOf(p.bottom, x.bottom) - maxOf(p.top, x.top) > (p.bottom - p.top) / 2 &&
                        isExactKeywordTitle(pt + xt[0]) &&
                        (xt.length == 1 || xt.drop(1).replace(" ", "").let { r -> r.length in 1..5 && r.all { c -> TextNormalizer.isHan(c) } })
                } ?: continue
                splitSkip.add(p.index)
                splitTitle[x.index] = (p.norm.trim() + xt[0]) to xt.drop(1).trim()
            }
        }
        for (item in unconsumed) {
            if (item.index in splitSkip) { context.markConsumed(item.index); continue }
            splitTitle[item.index]?.let { (t, rest) ->
                if (rest.isNotEmpty()) context.nameRemainder[item.index] = rest
                extractedList.add(ExtractedDeptTitleItem(item, "", listOf(t), false))
                return@let
            }
            if (item.index in splitTitle) continue
            val text = normalizeSpacedTitleLine(item.norm).replace(Regex("グル[ーｰ]?ブ(?!グループ)"), "グループ")
            // 日文模式下的中文名片：整行简体职位直接作职位
            if (context.preferredLang == "ja" && isSimplifiedZhTitleLine(text)) {
                extractedList.add(ExtractedDeptTitleItem(item, "", listOf(text.trim()), false))
                continue
            }
            val lead = splitLeadingTitleFromName(text, context.preferredLang)?.let { Triple(it.first, it.second, false) }
                ?: if (item.height >= maxHeight * 0.7) (splitTitleAndNameWithPos(text, context.preferredLang) ?: splitGluedTitleNameNameSized(text, context.preferredLang)) else null
            if (lead != null) {
                context.nameRemainder[item.index] = lead.second
                if (lead.third) context.nameRemainderAtStart.add(item.index)
                extractedList.add(ExtractedDeptTitleItem(item, "", listOf(lead.first), text.all { it.code < 128 }))
                continue
            }
            if (!(context.preferredLang == "en" && isSingleWholeTitle(text, "en")) &&
                NameExtractor.isLikelyStandalonePersonName(text, item.height, maxHeight) &&
                matchLeadingExactTitleBeforeName(text, context.preferredLang) == null &&
                DEGREE.find(text)?.let { text.length - it.value.length <= 2 } != true
            ) {
                continue
            }

            val parsed = parseDepartmentAndTitlesFromLine(text, context.preferredLang)
            if (parsed != null) {
                if (isAddressInterferenceLine(text, context.preferredLang)) {
                    context.markConsumed(item.index)
                    continue
                }
                val (deptPart, titleList) = parsed
                val isLatinOnly = text.all { it.code < 128 }
                extractedList.add(ExtractedDeptTitleItem(item, deptPart, titleList, isLatinOnly))
            } else if (context.preferredLang == "ja" && extractedList.isNotEmpty() &&
                KEN_CONT_LINE.matches(text.trim()) && !KEN_CONT_ADDR.containsMatchIn(text) &&
                !isAddressInterferenceLine(text, context.preferredLang)
            ) {
                extractedList.add(ExtractedDeptTitleItem(item, "", listOf(text.trim()), false))
            }
        }

        if (extractedList.isEmpty()) return DeptTitleParseResult("", emptyList())

        if (context.preferredLang == "ja") {
            for (i in extractedList.indices) {
                extractedList[i] = splitGluedDeptFromTitles(extractedList[i])
            }
        }

        // Separate CJK and Latin (English) groups
        val cjkItems = extractedList.filter { !it.isLatinOnly }
        val latinItems = extractedList.filter { it.isLatinOnly }

        // Bilingual choice: when both CJK and English dept/titles exist, pick by preferred language; otherwise keep the only group
        val targetItems = when {
            context.preferredLang == "en" && latinItems.isNotEmpty() -> latinItems
            context.preferredLang != "en" && cjkItems.isNotEmpty() -> cjkItems
            cjkItems.isNotEmpty() -> cjkItems
            else -> latinItems
        }

        // When the selected language group has no titles, fill in title-only lines from the other group (e.g. Japanese dept + standalone CTO/Manager)
        val titleFallback = if (targetItems.any { it.titleList.isNotEmpty() }) emptyList() else
            extractedList.filter { it !in targetItems && it.deptPart.isEmpty() && it.titleList.isNotEmpty() && it.item.norm.trim().length >= 2 }

        var department = ""
        val titles = mutableListOf<String>()
        var finalItems: List<ExtractedDeptTitleItem> = targetItems + titleFallback
        val labels = finalItems.filter { it.titleList.isEmpty() && isOfficeAddressLabel(it.item, context) }
        val hasOther = finalItems.any { it.deptPart.isNotEmpty() && it !in labels }
        if (labels.isNotEmpty()) {
            finalItems = if (hasOther) {
                val front = labels.filter { !HEAD_OFFICE.containsMatchIn(it.item.norm) }
                front + finalItems.filter { it !in labels }
            } else if (labels.size >= 2 && labels.all { a -> labels.all { b ->
                    a === b || minOf(a.item.bottom, b.item.bottom) - maxOf(a.item.top, b.item.top) > (a.item.bottom - a.item.top) * 0.5 } }) {
                finalItems   // All labels sit side-by-side on one row: treat as department rather than separate address labels
            } else if (labels.size >= 2 || HEAD_OFFICE_EXACT.matches(labels[0].item.norm)) {
                finalItems.filter { it !in labels }
            } else {
                finalItems
            }
        }
        // After a department has been seen, lines starting with 「兼」 or 「(兼)」 are concurrent roles and belong to title
        var seen = false
        finalItems = finalItems.map { x ->
            if (seen && x.deptPart.isNotEmpty() && Regex("""^[(（]?兼""").containsMatchIn(x.item.norm)) {
                x.copy(deptPart = "", titleList = listOf(x.item.norm))
            } else {
                if (x.deptPart.isNotEmpty()) seen = true
                x
            }
        }

        // Do not append dept lines with 4+ consecutive digits (only when other clean dept lines exist); keep titles on the same line
        if (finalItems.any { it.deptPart.isNotEmpty() && !DEPT_LONG_DIGITS_REGEX.containsMatchIn(it.deptPart) }) {
            finalItems = finalItems.map { item ->
                if (item.deptPart.isNotEmpty() && DEPT_LONG_DIGITS_REGEX.containsMatchIn(item.deptPart)) {
                    item.copy(deptPart = "")
                } else {
                    item
                }
            }
        }

        if (context.preferredLang == "ja") {
            // 「技術士（…部門）」是资格，不是部门
            finalItems = finalItems.map { if (it.deptPart.startsWith("技術士")) it.copy(deptPart = "") else it }
            finalItems = keepLargestDeptCluster(finalItems)
        }

        val lastT = finalItems.indexOfLast { it.titleList.any { t -> !isDeg(t) } }
        for ((k, tItem) in finalItems.withIndex()) {
            if (context.preferredLang == "ja" &&
                tItem.deptPart.isNotEmpty() &&
                k <= lastT &&
                titles.any { !isDeg(it) } &&
                (titles.any { EXEC.containsMatchIn(it) } || KEN_PREFIX.containsMatchIn(tItem.deptPart))
            ) {
                titles.add(tItem.deptPart)
                context.recordSource("title", tItem.item.index)
            } else if (tItem.deptPart.isNotEmpty()) {
                if (department.isEmpty()) {
                    department = tItem.deptPart
                    context.recordSource("department", tItem.item.index)
                } else if (!department.contains(tItem.deptPart)) {
                    department = "$department ${tItem.deptPart}"
                    context.recordSource("department", tItem.item.index)
                }
            }
            for (t in tItem.titleList) {
                if (t.isNotEmpty() && (!titles.contains(t) || titles.lastOrNull() == tItem.deptPart)) {
                    titles.add(t)
                    context.recordSource("title", tItem.item.index)
                }
            }
        }

        // Mark all matched department/title lines as consumed
        for (e in extractedList) {
            if (e.item.index in context.nameRemainder) continue
            context.markConsumed(e.item.index)
        }

        // A3(ii): in English mode with a standalone title line and no dept, try the adjacent line above or below
        if (isEnglishLang(context.preferredLang) && department.isEmpty() && titles.isNotEmpty()) {
            val adjacentDept = findAdjacentEnglishDepartment(context, targetItems, maxHeight)
            if (adjacentDept != null) {
                department = adjacentDept.norm.trim()
                context.recordSource("department", adjacentDept.index)
                context.markConsumed(adjacentDept.index)
            }
        }

        if (context.preferredLang == "ja" && department.isEmpty()) {
            department = titles.firstNotNullOfOrNull { BRANCH_HEAD_TITLE.find(it.trim())?.groupValues?.get(1) }
                ?: titles.filter { HEAD_POST.containsMatchIn(it) }.singleOrNull()
                    ?.let { DIVISION_HEAD_TITLE.find(it.trim())?.groupValues?.get(1) }
                ?: ""
        }

        return DeptTitleParseResult(DepartmentGuard.cleanTail(department), titles)
    }

    private fun keepLargestDeptCluster(items: List<ExtractedDeptTitleItem>): List<ExtractedDeptTitleItem> {
        val deptItems = items.filter { it.deptPart.isNotEmpty() }
        if (deptItems.size < 3) return items

        val visited = BooleanArray(deptItems.size)
        val clusters = mutableListOf<List<Int>>()
        for (i in deptItems.indices) {
            if (visited[i]) continue
            val cluster = mutableListOf<Int>()
            val queue = ArrayDeque<Int>()
            visited[i] = true
            queue.add(i)
            while (queue.isNotEmpty()) {
                val cur = queue.removeFirst()
                cluster.add(cur)
                val a = deptItems[cur].item
                for (j in deptItems.indices) {
                    if (visited[j]) continue
                    val b = deptItems[j].item
                    val mh = maxOf(a.height, b.height)
                    val vg = maxOf(a.top, b.top) - minOf(a.bottom, b.bottom)
                    val hg = maxOf(a.left, b.left) - minOf(a.right, b.right)
                    if (vg <= 1.2 * mh && hg <= 3 * mh) {
                        visited[j] = true
                        queue.add(j)
                    }
                }
            }
            clusters.add(cluster)
        }

        if (clusters.size <= 1) return items
        val maxSize = clusters.maxOf { it.size }
        val maxClusters = clusters.filter { it.size == maxSize }
        if (maxClusters.size != 1) return items

        val keepIndices = maxClusters[0].mapTo(mutableSetOf()) { deptItems[it].item.index }
        return items.map {
            if (it.deptPart.isNotEmpty() && it.item.index !in keepIndices && !STRONG_DEPT_TAIL.containsMatchIn(it.deptPart.trim())) it.copy(deptPart = "") else it
        }
    }

    private fun splitGluedDeptFromTitles(entry: ExtractedDeptTitleItem): ExtractedDeptTitleItem {
        if (entry.titleList.isEmpty()) return entry
        var newDept = entry.deptPart
        var changed = false
        val newTitles = entry.titleList.map { rawTitle ->
            val s = rawTitle.trim()
            if (isExactKeywordTitle(s) ||
                s in OrgDictionaries.JA_STANDALONE_TITLES ||
                KEN_PREFIX.containsMatchIn(s) ||
                s.startsWith("取締役") ||
                s.startsWith("執行役員") ||
                s.startsWith("常務") ||
                s.startsWith("専務") ||
                s.startsWith("社長") ||
                s.startsWith("副社長") ||
                s.startsWith("会長") ||
                s.startsWith("役員")
            ) {
                rawTitle
            } else {
                val matchedT = JA_GLUED_SPLIT_TITLES.firstOrNull { t ->
                    if (!s.endsWith(t) || s.length <= t.length) return@firstOrNull false
                    val x = s.substring(0, s.length - t.length)
                    x.length in 2..14 &&
                        (x.endsWith("部") || x.endsWith("課") || x.endsWith("室")) &&
                        isDepartmentPhrase(x, "ja")
                }
                if (matchedT != null) {
                    val x = s.substring(0, s.length - matchedT.length)
                    if (!newDept.contains(x)) {
                        newDept = (newDept + " " + x).trim()
                    }
                    changed = true
                    matchedT
                } else {
                    rawTitle
                }
            }
        }
        return if (changed) entry.copy(deptPart = newDept, titleList = newTitles) else entry
    }

    private fun findAdjacentEnglishDepartment(
        context: ParsingContext,
        targetItems: List<ExtractedDeptTitleItem>,
        maxHeight: Int
    ): IndexedLine? {
        val titleOnlyItem = targetItems.firstOrNull { it.deptPart.isEmpty() && it.titleList.isNotEmpty() }?.item
            ?: return null
        if (titleOnlyItem.height <= 0) return null

        val sortedByTop = context.allLines.sortedWith(compareBy<IndexedLine> { it.top }.thenBy { it.left })
        val pos = sortedByTop.indexOfFirst { it.index == titleOnlyItem.index }
        if (pos < 0) return null

        val candidates = listOfNotNull(
            if (pos > 0) sortedByTop[pos - 1] else null,
            if (pos + 1 < sortedByTop.size) sortedByTop[pos + 1] else null
        )

        for (cand in candidates) {
            if (context.isConsumed(cand.index)) continue
            if (cand.height <= 0 || cand.height > titleOnlyItem.height * 1.3) continue
            val verticalGap = if (cand.top <= titleOnlyItem.top) {
                (titleOnlyItem.top - cand.bottom).coerceAtLeast(0)
            } else {
                (cand.top - titleOnlyItem.bottom).coerceAtLeast(0)
            }
            if (verticalGap >= titleOnlyItem.height * 1.5) continue
            if (!isEnglishDepartmentCandidate(cand.norm)) continue
            if (isSingleWholeTitle(cand.norm, "en")) continue
            if (NameExtractor.isLikelyStandalonePersonName(cand.norm, cand.height, maxHeight)) continue
            return cand
        }
        return null
    }

    private val ADDRESS_UNIT_REGEX = Regex("""(?i)#\d+-\d+""")
    private val ADDRESS_ROOM_REGEX = Regex("""\d{3,}室""")
    private val ADDRESS_FLOOR_REGEX = Regex("""\d{1,3}[楼樓]""")

    private fun isAddressInterferenceLine(line: String, preferredLang: String = "ja"): Boolean {
        val clean = line.trim()
        val hasAddressFeature = ADDRESS_UNIT_REGEX.containsMatchIn(clean) ||
                ADDRESS_ROOM_REGEX.containsMatchIn(clean) ||
                ADDRESS_FLOOR_REGEX.containsMatchIn(clean)
        if (!hasAddressFeature) return false

        val tokens = clean.split(Regex("""[\s|｜/／,、]+""")).filter { it.isNotEmpty() }
        val hasTitle = tokens.any { isTitleToken(it, preferredLang) }
        return !hasTitle
    }

    private fun trimSegmentDelimiters(s: String): String =
        s.trim()
            .trimStart('、', ',', '|', '｜', '丨', '/', '／', ':', '：')
            .trimEnd('、', ',', '|', '｜', '丨', '/', '／', ':', '：')
            .trim()

    internal fun parseDepartmentAndTitlesFromLine(
        rawLine: String,
        preferredLang: String = "ja"
    ): Pair<String, List<String>>? {
        val line = rawLine.trim()
            .trimStart('|', '｜', '丨')
            .trim()
            .trimEnd('、', ',', '|', '｜', '丨', '/', '／', ':', '：')
            .trim()
        if (line.isEmpty()) return null
        if (preferredLang == "ja") {
            val m = KEN_PREFIX.find(line)
            if (m != null) {
                val rest = line.substring(m.range.last + 1)
                val q = if (rest.isEmpty()) null else parseDepartmentAndTitlesFromLine(rest, preferredLang)
                if (q != null && q.second.isNotEmpty()) return Pair("", listOf(line))
            }
            val k = KEN_SUFFIX.find(line)
            if (k != null && k.range.first > 0) {
                val q = parseDepartmentAndTitlesFromLine(line.substring(0, k.range.first), preferredLang)
                if (q != null && q.second.isNotEmpty()) {
                    return Pair(q.first, q.second.dropLast(1) + (q.second.last() + " " + k.value.trim()))
                }
            }
            val d = DEGREE.find(line)
            if (d != null && line.length - d.value.length <= 2) return Pair("", listOf(degNorm(d.value)))
            val t = DEG_TAIL.find(line)
            if (t != null) {
                val q = parseDepartmentAndTitlesFromLine(t.groupValues[1], preferredLang)
                if (q != null && q.second.isNotEmpty()) return Pair(q.first, q.second + degNorm(t.groupValues[2]))
            }
        }

        // Support mixed splitting of dept and title on pipes, slashes, ideographic commas, and commas
        if (Regex("""[|｜／/、,]""").containsMatchIn(line)) {
            val parts = line.split(Regex("""[|｜／/、,]"""))
                .map { trimSegmentDelimiters(it) }
                .filter { it.isNotEmpty() }
            if (parts.size >= 2) {
                val foundTitles = mutableListOf<String>()
                val foundDepts = mutableListOf<String>()
                val remainingParts = mutableListOf<String>()
                val partOutcomes = mutableListOf<Triple<String, Boolean, Boolean>>()
                for (part in parts) {
                    val subParsed = parseSegmentWithoutPipeSlash(part, preferredLang)
                    if (subParsed != null) {
                        val (subDept, subTitles) = subParsed
                        if (subDept.isNotEmpty()) foundDepts.add(subDept)
                        foundTitles.addAll(subTitles)
                        partOutcomes.add(Triple(subDept, subTitles.isNotEmpty(), false))
                    } else {
                        val matchedTitle = matchExactOrCompoundTitle(part, preferredLang)
                        if (matchedTitle != null || isTitleToken(part, preferredLang)) {
                            foundTitles.add(matchedTitle ?: part)
                            partOutcomes.add(Triple("", true, false))
                        } else {
                            remainingParts.add(part)
                            partOutcomes.add(Triple(part, false, true))
                        }
                    }
                }
                if (isEnglishLang(preferredLang) && foundTitles.isNotEmpty()) {
                    for (part in remainingParts) {
                        if (isEnglishDepartmentCandidate(part)) {
                            foundDepts.add(part)
                        }
                    }
                }
                val slashDelims = if (preferredLang == "ja" &&
                    remainingParts.isNotEmpty() &&
                    foundDepts.isNotEmpty() &&
                    !Regex("""[|｜、,]""").containsMatchIn(line) &&
                    !Regex("""\s[/／]|[/／]\s""").containsMatchIn(line) &&
                    !line.startsWith('/') &&
                    !line.startsWith('／')
                ) {
                    Regex("""[/／]""").findAll(line).map { it.value }.toList()
                } else {
                    emptyList()
                }
                val finalDepts = if (slashDelims.size == parts.size - 1) {
                    val merged = mutableListOf<String>()
                    var pendingLeft = ""
                    var canExtendRight = false
                    for ((idx, outcome) in partOutcomes.withIndex()) {
                        val (text, hasTitles, isRem) = outcome
                        val sep = if (idx > 0) slashDelims[idx - 1] else ""
                        if (isRem) {
                            if (canExtendRight) {
                                merged[merged.lastIndex] = merged.last() + sep + text
                            } else {
                                pendingLeft = if (pendingLeft.isEmpty()) text else pendingLeft + sep + text
                            }
                        } else if (text.isNotEmpty()) {
                            merged.add(if (pendingLeft.isEmpty()) text else pendingLeft + sep + text)
                            pendingLeft = ""
                            canExtendRight = !hasTitles
                        } else {
                            pendingLeft = ""
                            canExtendRight = false
                        }
                    }
                    merged
                } else {
                    foundDepts
                }
                if (foundTitles.isNotEmpty() || finalDepts.isNotEmpty()) {
                    return Pair(finalDepts.joinToString(" "), foundTitles)
                }
            }
        }

        return parseSegmentWithoutPipeSlash(line, preferredLang)
            ?: if (preferredLang == "ja" && SUFFIX_ONLY_DEPT_LINE.matches(line)) Pair(line, emptyList()) else null
    }

    private fun parseSegmentWithoutPipeSlash(
        segment: String,
        preferredLang: String
    ): Pair<String, List<String>>? {
        if (Regex("""\s+兼\s+|[・·･]""").containsMatchIn(segment)) {
            val subParts = segment.split(Regex("""\s+兼\s+|[・·･]"""))
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            if (subParts.size >= 2) {
                val parsedSubs = subParts.map { sub ->
                    parseUnseparatedSegment(sub, preferredLang)
                        ?: if (isTitleToken(sub, preferredLang)) Pair("", listOf(sub)) else null
                }
                // Require every segment to match as title, dept, or dept+title to avoid splitting dot-joined dept names or names
                if (parsedSubs.all { it != null }) {
                    val foundDepts = mutableListOf<String>()
                    val foundTitles = mutableListOf<String>()
                    for (parsed in parsedSubs) {
                        val (d, ts) = parsed!!
                        if (d.isNotEmpty()) foundDepts.add(d)
                        foundTitles.addAll(ts)
                    }
                    if (foundDepts.isNotEmpty() || foundTitles.isNotEmpty()) {
                        return Pair(foundDepts.joinToString(" "), foundTitles)
                    }
                }
            }
        }

        return parseUnseparatedSegment(segment, preferredLang)
    }

    private fun parseUnseparatedSegment(
        line: String,
        preferredLang: String
    ): Pair<String, List<String>>? {
        val parsed = parseUnseparatedSegmentCore(line, preferredLang) ?: return null
        if (preferredLang == "ja" && parsed.first.isNotEmpty() && parsed.second.isNotEmpty()) {
            val prefix = JA_EXEC_DEPT_PREFIXES.firstOrNull { parsed.first.startsWith(it) }
            if (prefix != null) {
                val rest = parsed.first.substring(prefix.length)
                if (rest.length >= 2 && isDepartmentPhrase(rest, preferredLang)) {
                    return Pair("", listOf(parsed.first + parsed.second.joinToString("")))
                }
            }
        }
        return parsed
    }

    private fun parseUnseparatedSegmentCore(
        line: String,
        preferredLang: String
    ): Pair<String, List<String>>? {
        if (isEnglishLang(preferredLang)) {
            return parseEnglishUnseparatedLine(line)
        }

        if (isExactKeywordTitle(line)) {
            return Pair("", listOf(line))
        }

        val parenCore = line.replace(TRAILING_PARENS_REGEX, "").trim()
        if (parenCore != line.trim() && !parenCore.endsWith("士") &&
            !(parenCore.endsWith("コンサルタント") && !isExactKeywordTitle(parenCore)) &&
            isTitleToken(parenCore, preferredLang)
        ) {
            return Pair("", listOf(line))
        }

        val tokens = line.split(Regex("""\s+""")).map { it.trim() }.filter { it.isNotEmpty() }
        if (tokens.size >= 2) {
            if (tokens.all { isTitleToken(it, preferredLang) }) {
                return Pair("", tokens)
            }

            var splitPos = tokens.size
            while (splitPos > 0 && isTitleToken(tokens[splitPos - 1], preferredLang)) {
                splitPos--
            }
            if (splitPos in 1 until tokens.size) {
                val deptCandidate = tokens.subList(0, splitPos).joinToString(" ")
                val titleCandidates = tokens.subList(splitPos, tokens.size)
                if (preferredLang == "ja" &&
                    isTitleToken(tokens[0], preferredLang) &&
                    EXEC.containsMatchIn(tokens[0]) &&
                    isDepartmentPhrase(deptCandidate, preferredLang)
                ) {
                    return Pair("", tokens)
                }
                if (isDepartmentPhrase(deptCandidate, preferredLang)) {
                    return Pair(deptCandidate, titleCandidates)
                }
            }
            val leadingTitle = matchLeadingExactTitleBeforeName(line, preferredLang)
            if (leadingTitle != null) {
                return Pair("", listOf(leadingTitle))
            }
        }

        val cjkSplit = splitCjkDeptAndTitle(line, preferredLang)
        if (cjkSplit != null) {
            return cjkSplit
        }

        if (isSingleWholeTitle(line, preferredLang)) {
            return Pair("", listOf(line))
        }

        if (preferredLang == "ja") {
            val trimmedLine = line.trim()
            val prefix = JA_EXEC_DEPT_PREFIXES.firstOrNull { trimmedLine.startsWith(it) }
            if (prefix != null) {
                val rest = trimmedLine.substring(prefix.length)
                if (rest.length >= 3 && rest.none { it.isWhitespace() } && isDepartmentPhrase(rest, preferredLang)) {
                    return Pair("", listOf(trimmedLine))
                }
            }
        }

        // e.g. "取締役兼CTO": when both sides of 「兼」 are titles, assign the whole line to title
        if (preferredLang == "ja" && line.contains("兼")) {
            val sides = line.split("兼").map { it.trim() }
            if (sides.size >= 2 && sides.all { it.isNotEmpty() && isTitleToken(it, preferredLang) }) return Pair("", listOf(line))
        }

        if (preferredLang == "ja") {
            val m = DEPT_KANA_TAIL_REGEX.matchEntire(line.trim())
            if (m != null && !isTitleToken(m.groupValues[2], preferredLang)) {
                return Pair(m.groupValues[1] + " " + m.groupValues[2], emptyList())
            }
        }

        if (isDepartmentPhrase(line, preferredLang) && !isTitleToken(line, preferredLang)) {
            return Pair(line, emptyList())
        }

        return null
    }

    /**
     * Unseparated CJK "dept-suffix+title" split: scan CJK_DEPT_KEYWORDS longest-first,
     * require keyword start idx >= 1, skip "部" followed by "门/門",
     * and split only when the prefix is a dept phrase and the suffix is a title.
     */
    private fun splitCjkDeptAndTitle(
        clean: String,
        preferredLang: String
    ): Pair<String, List<String>>? {
        for (kw in CJK_DEPT_KEYWORDS) {
            var searchFrom = 1
            while (searchFrom < clean.length) {
                val idx = clean.indexOf(kw, searchFrom)
                if (idx < 0) break
                val splitIdx = idx + kw.length
                if (splitIdx < clean.length &&
                    !(preferredLang == "ja" &&
                        (kw == "グループ" || kw == "チーム") &&
                        GROUP_LEADER_TAIL_REGEX.containsMatchIn(clean.substring(splitIdx)))
                ) {
                    val isBuBeforeMen = kw == "部" &&
                        (clean[splitIdx] == '门' || clean[splitIdx] == '門')
                    if (!isBuBeforeMen) {
                        val deptPart = clean.substring(0, splitIdx).trim()
                        val rawTitlePart = clean.substring(splitIdx).trim()
                        // ST57: OCR often reads "|" as '1'/'l'/'I'; for Chinese only, strip before a Han char and check title
                        val titlePart = if (
                            isChineseLang(preferredLang) &&
                            rawTitlePart.length >= 2 &&
                            (rawTitlePart[0] == '1' || rawTitlePart[0] == 'l' || rawTitlePart[0] == 'I') &&
                            TextNormalizer.isHan(rawTitlePart[1])
                        ) {
                            rawTitlePart.substring(1)
                        } else {
                            rawTitlePart
                        }
                        if (deptPart.isNotEmpty() && titlePart.isNotEmpty() &&
                            titlePart != "統括" &&
                            isDepartmentPhrase(deptPart, preferredLang) &&
                            isTitleToken(titlePart, preferredLang)
                        ) {
                            return Pair(deptPart, listOf(titlePart))
                        }
                    }
                }
                searchFrom = idx + 1
            }
        }
        return null
    }

    private fun parseEnglishUnseparatedLine(line: String): Pair<String, List<String>>? {
        if (isExactKeywordTitle(line) || isEnglishTitlePhrase(line, strictModifiers = true)) {
            return Pair("", listOf(line))
        }

        val tokens = line.split(Regex("""\s+""")).filter { it.isNotEmpty() }
        var skippedFunctionalLead = false
        if (tokens.size >= 2) {
            // A1: try trailing multi-word phrases longest-first, strictly matching TITLE_KEYWORDS or A2 rules
            for (startIdx in 1 until tokens.size) {
                val titleCandidate = tokens.subList(startIdx, tokens.size).joinToString(" ")
                // ST57: loosely match tails starting with a rank-only word (e.g. Senior) so inner nouns (e.g. Solutions) do not push the prefix into dept
                val isRankLeadLooseTitle =
                    tokens[startIdx].lowercase() in EN_RANK_ONLY_MODIFIER_SET &&
                        isEnglishTitlePhrase(titleCandidate, strictModifiers = false)
                if (isExactKeywordTitle(titleCandidate) ||
                    isEnglishTitlePhrase(titleCandidate, strictModifiers = true) ||
                    isRankLeadLooseTitle
                ) {
                    val deptTokens = tokens.subList(0, startIdx)
                    val isFunctionalLeadSingleTitle =
                        startIdx == tokens.size - 1 &&
                            deptTokens.size in 1..3 &&
                            deptTokens.all { it.lowercase() in EN_FUNCTION_WORD_SET } &&
                            tokens.last().lowercase() !in EN_HIGH_RANK_HEAD_NOUNS
                    if (isFunctionalLeadSingleTitle) {
                        skippedFunctionalLead = true
                        continue
                    }
                    // P6w-4: function word before head noun preceded by a real dept (e.g. "Finance Design Engineer"): split into dept + (function word + head noun)
                    if (startIdx == tokens.size - 1 &&
                        deptTokens.size >= 2 &&
                        tokens[0].lowercase() !in EN_RANK_ONLY_MODIFIER_SET &&
                        deptTokens.last().lowercase() in EN_FUNCTION_WORD_SET &&
                        tokens.last().lowercase() !in EN_HIGH_RANK_HEAD_NOUNS &&
                        deptTokens.dropLast(1).none { it.lowercase() in EN_MODIFIER_SET }
                    ) {
                        val leadDept = deptTokens.dropLast(1).joinToString(" ")
                        if (isDepartmentPhrase(leadDept, "en") || isEnglishDepartmentCandidate(leadDept)) {
                            return Pair(leadDept, listOf(deptTokens.last() + " " + tokens.last()))
                        }
                    }
                    val deptCandidate = deptTokens.joinToString(" ")
                    // P54: unknown 1-word prefix + bare non-high-rank head noun (e.g. "Harbor Engineer"): keep whole line as title
                    val isUnknownSingleLeadNonHighRank =
                        startIdx == tokens.size - 1 &&
                            deptTokens.size == 1 &&
                            !isDepartmentPhrase(deptCandidate, "en") &&
                            tokens.last().lowercase() !in EN_HIGH_RANK_HEAD_NOUNS
                    if (isUnknownSingleLeadNonHighRank) {
                        skippedFunctionalLead = true
                        continue
                    }
                    val startsWithRankModifier = tokens[0].lowercase() in EN_RANK_ONLY_MODIFIER_SET
                    if (!startsWithRankModifier &&
                        (isDepartmentPhrase(deptCandidate, "en") || isEnglishDepartmentCandidate(deptCandidate))
                    ) {
                        return Pair(deptCandidate, listOf(titleCandidate))
                    }
                }
            }
        }

        // Standalone full-line title (e.g. unseparated "Senior Solutions Architect")
        if (isEnglishTitlePhrase(line, strictModifiers = false) || skippedFunctionalLead) {
            return Pair("", listOf(line))
        }

        if (isDepartmentPhrase(line, "en") && !isTitleToken(line, "en")) {
            return Pair(line, emptyList())
        }

        return null
    }

    private fun isHanName(s: String) = s.isNotEmpty() && s.all { TextNormalizer.isHan(it) || it == '々' || it == 'ヶ' }

    /**
     * Leading title + name: "部長 <surname> <given>" or glued "部長<surname>".
     * Returns (title, remainder for name); remainder must be 1–5 Han chars (<= 3 tokens) and not a title/dept.
     * Glued form also requires remainder to start with a dictionary surname.
     */
    internal fun splitLeadingTitleFromName(line: String, preferredLang: String): Pair<String, String>? {
        if (preferredLang != "ja") return null
        val tokens = line.trim().replace(Regex("^([係課部室次])\\s+(長)"), "$1$2").split(Regex("\\s+")).filter { it.isNotEmpty() }
        fun restOk(rest: List<String>): Boolean {
            val c = rest.joinToString("")
            return rest.size in 1..3 && c.length in 1..5 && rest.all { isHanName(it) } &&
                !isTitleToken(c, preferredLang) && !isDepartmentPhrase(rest.joinToString(" "), preferredLang)
        }
        if (tokens.size >= 2 && isTitleToken(tokens[0], preferredLang) && restOk(tokens.drop(1)) &&
            tokens.drop(1).joinToString("").length >= 2) {
            return tokens[0] to tokens.drop(1).joinToString(" ")
        }
        val head = tokens.firstOrNull() ?: return null
        val kw = OrgDictionaries.TITLE_KEYWORDS
            .filter { it.length >= 2 && it.any { c -> c.code >= 128 } && head.startsWith(it) && head.length > it.length }
            .maxByOrNull { it.length } ?: return null
        val rest = listOf(head.substring(kw.length)) + tokens.drop(1)
        if (!restOk(rest)) return null
        val r0 = rest[0]
        if ((1..minOf(3, r0.length)).none { NameExtractor.JA_SURNAMES.contains(r0.substring(0, it)) }) return null
        return kw to rest.joinToString(" ")
    }

    private val EN_NAME_TOKEN = Regex("""\p{Lu}[\p{L}'’.\-]*""")
    private val ZH_SURNAMES = "王李张張刘劉陈陳杨楊黄黃赵趙吴吳周徐孙孫马馬朱胡郭何高林罗羅郑鄭梁谢謝宋唐许許邓鄧韩韓冯馮曹彭曾肖蕭萧田董袁潘于蒋蔣蔡余杜叶葉程苏蘇魏吕呂丁任沈姚卢盧姜崔钟鍾鐘谭譚陆陸汪范金石廖贾賈夏韦韋付方白邹鄒孟熊秦邱江尹薛闫閻段雷侯龙龍史陶黎贺賀顾顧毛郝龚龔邵万萬钱錢严嚴覃武戴莫孔向汤湯赖賴頼温溫康施文洪游簡詹柯".toSet()
    private val ZH_COMPOUND_SURNAMES = setOf("欧阳", "歐陽", "司马", "司馬", "上官", "诸葛", "諸葛")
    private val CJK_JA_GLUED_TITLES: List<String> by lazy {
        OrgDictionaries.TITLE_KEYWORDS.filter { it.length >= 2 && it[0].code >= 128 }.sortedByDescending { it.length }
    }
    private val CJK_ZH_GLUED_TITLES: List<String> by lazy {
        (OrgDictionaries.TITLE_KEYWORDS + OrgDictionaries.ZH_TITLE_SUFFIXES)
            .filter { it.length >= 2 && it[0].code >= 128 }
            .distinct()
            .sortedByDescending { it.length }
    }

    private fun nameOk(n: String, lang: String, glued: Boolean): Boolean {
        if (isTitleToken(n, lang) || isDepartmentPhrase(n, lang) || CompanyExtractor.containsLegalEntityKeyword(n)) return false
        if (lang == "en") {
            val t = n.split(" ")
            return t.size in 2..4 && t.all { EN_NAME_TOKEN.matches(it) && it.lowercase().let { w -> w !in EN_MODIFIER_SET && w !in EN_FUNCTION_WORD_SET && w !in EN_HEAD_NOUN_SET } }
        }
        val c = n.replace(" ", "")
        if (isChineseLang(lang)) return c.length in 2..4 && isHanName(c) && c.none { it in "级級兼副总總区區" } && (!glued || c[0] in ZH_SURNAMES || c.take(2) in ZH_COMPOUND_SURNAMES)
        if (c.length !in 2..14 || !c.all { TextNormalizer.isCjkOrKana(it) || it in "々ヶー・·" }) return false
        if (c.all { TextNormalizer.isKatakana(it) || it in "ー・·" }) return !glued && c.any { it in "・·" }
        if (!glued && c.length in 3..5 && isHanName(c)) return true
        return c.length <= 7 && (1..minOf(3, c.length - 1)).any { NameExtractor.JA_SURNAMES.contains(c.take(it)) }
    }

    private fun titleOk(t: String, lang: String): Boolean {
        if (lang == "en") return isExactKeywordTitle(t) || isEnglishTitlePhrase(t, strictModifiers = true) ||
            (isEnglishTitlePhrase(t) && t.split(" ").dropLast(1).all { it.lowercase().let { w -> w in EN_MODIFIER_SET || w in EN_FUNCTION_WORD_SET } })
        val c = t.replace(TRAILING_PARENS_REGEX, "").trim()
        return isTitleToken(c, lang)
    }

    internal fun splitTitleAndNameWithPos(line: String, lang: String): Triple<String, String, Boolean>? {
        val trimmed = line.trim()
        val k = trimmed.split(Regex("\\s+"))
        for (n in k.size - 1 downTo 1) {
            fun j(x: List<String>) = x.joinToString(" ")
            if (titleOk(j(k.take(n)), lang) && nameOk(j(k.drop(n)), lang, false)) return Triple(j(k.take(n)), j(k.drop(n)), false)
            if (titleOk(j(k.takeLast(n)), lang) && nameOk(j(k.dropLast(n)), lang, false)) return Triple(j(k.takeLast(n)), j(k.dropLast(n)), true)
        }
        if (lang == "en" || isExactKeywordTitle(trimmed)) return null
        val kws = if (lang == "ja") CJK_JA_GLUED_TITLES else CJK_ZH_GLUED_TITLES
        kws.firstOrNull { trimmed.startsWith(it) && trimmed.length > it.length }?.let {
            val rest = trimmed.drop(it.length).trim()
            if (nameOk(rest, lang, true)) return Triple(it, rest, false)
        }
        kws.firstOrNull { trimmed.endsWith(it) && trimmed.length > it.length }?.let {
            val rest = trimmed.dropLast(it.length).trim()
            if (nameOk(rest, lang, true)) return Triple(it, rest, true)
        }
        return null
    }

    private fun splitGluedTitleNameNameSized(line: String, lang: String): Triple<String, String, Boolean>? {
        if (lang != "ja") return null
        val trimmed = line.trim()
        if (isSingleWholeTitle(trimmed, lang)) return null
        val kw = CJK_JA_GLUED_TITLES.firstOrNull { trimmed.startsWith(it) && trimmed.length > it.length } ?: return null
        val rest = trimmed.drop(kw.length).trim()
        if (rest.length !in 2..4 || rest.any { it.isWhitespace() } || !isHanName(rest)) return null
        if (isTitleToken(rest, lang) || isDepartmentPhrase(rest, lang) || CompanyExtractor.containsLegalEntityKeyword(rest)) return null
        return Triple(kw, rest, false)
    }

    private fun matchLeadingExactTitleBeforeName(line: String, preferredLang: String): String? {
        if (isEnglishLang(preferredLang)) return null
        val tokens = line.trim().replace(Regex("^([係課部室次])\\s+(長)"), "$1$2").split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (tokens.size < 2 || !isExactKeywordTitle(tokens[0])) return null
        val rest = tokens.subList(1, tokens.size).joinToString(" ")
        val restCompact = rest.replace(" ", "")
        return if (restCompact.length in 2..4 &&
            restCompact.all { TextNormalizer.isHan(it) || it == '々' } &&
            !isDepartmentPhrase(rest, preferredLang) &&
            !isTitleToken(rest, preferredLang)
        ) {
            tokens[0]
        } else {
            null
        }
    }

    private fun isExactKeywordTitle(clean: String): Boolean {
        return OrgDictionaries.TITLE_KEYWORDS.any { kw ->
            if (kw.all { it.code < 128 }) {
                clean.equals(kw, ignoreCase = true)
            } else {
                clean == kw
            }
        }
    }

    internal fun isEnglishTitlePhrase(phrase: String, strictModifiers: Boolean = false): Boolean {
        val clean = phrase.trim()
        if (clean.isEmpty()) return false
        if (clean.any { it.isDigit() } || clean.contains('@') || clean.contains('＠')) return false
        if (!clean.all { it.code < 128 } || clean.none { it in 'A'..'Z' || it in 'a'..'z' }) return false
        if (CompanyExtractor.containsLegalEntityKeyword(clean)) return false
        if (ContactExtractor.hasEmailOrWebsite(clean)) return false

        val joined = clean.split(EN_TITLE_AND_JOIN_REGEX)
        if (joined.size == 2 && joined.all { isExactKeywordTitle(it) || isEnglishTitlePhrase(it, strictModifiers = true) }) return true

        val words = clean.split(Regex("""\s+""")).filter { it.isNotEmpty() }
        if (words.isEmpty() || words.size > 6) return false
        // e.g. "Regional Sales Manager": modifier + exact dictionary title
        if (words.size >= 3 && words[0].lowercase() in EN_MODIFIER_SET && isExactKeywordTitle(words.drop(1).joinToString(" "))) return true
        val lowerWords = words.map { it.lowercase() }

        var modStart = 0
        while (modStart < lowerWords.size && lowerWords[modStart] in EN_MODIFIER_SET) {
            val remaining = lowerWords.subList(modStart, lowerWords.size)
            if (EN_OF_FOR_PREFIXES.any { pref -> remaining.size > pref.size + 1 && remaining.subList(0, pref.size) == pref }) {
                break
            }
            modStart++
        }
        val afterMod = lowerWords.subList(modStart, lowerWords.size)
        for (pref in EN_OF_FOR_PREFIXES) {
            if (afterMod.size > pref.size + 1 && afterMod.subList(0, pref.size) == pref) {
                val prep = afterMod[pref.size]
                if (prep == "of" || prep == "for") {
                    val nounPart = afterMod.subList(pref.size + 1, afterMod.size)
                    if (nounPart.isNotEmpty() &&
                        nounPart.any { w -> w.any { it in 'a'..'z' } } &&
                        nounPart.last().any { it in 'a'..'z' }
                    ) {
                        return true
                    }
                }
            }
        }

        if (lowerWords.size in 3..6 &&
            lowerWords.first() == "chief" &&
            lowerWords.last() == "officer" &&
            lowerWords.subList(1, lowerWords.size - 1).all { w -> w.all { it in 'a'..'z' } }
        ) {
            return true
        }
        if (words.size == 1 && words[0] in EN_C_SUITE_ABBRS) {
            return true
        }

        if (lowerWords.last() !in EN_HEAD_NOUN_SET) return false
        if (!strictModifiers) return true

        val prefixWords = lowerWords.dropLast(1)
        return prefixWords.all { it in EN_MODIFIER_SET }
    }

    private fun isEnglishDepartmentCandidate(phrase: String): Boolean {
        val clean = phrase.trim()
        if (clean.isEmpty() || clean.length > 60) return false
        if (clean.any { it.isDigit() } || clean.contains('@') || clean.contains('＠')) return false
        if (!clean.all { it.code < 128 } || clean.none { it in 'A'..'Z' || it in 'a'..'z' }) return false
        if (CompanyExtractor.containsLegalEntityKeyword(clean)) return false
        if (ContactExtractor.hasEmailOrWebsite(clean)) return false
        if (clean.contains("www.", ignoreCase = true) ||
            clean.contains("http://", ignoreCase = true) ||
            clean.contains("https://", ignoreCase = true)
        ) return false
        val words = clean.split(Regex("""\s+""")).filter { it.isNotEmpty() }
        return words.size in 1..5
    }

    // 日文里不用的字形，用来确认这一行是简体中文
    private const val SIMPLIFIED_ONLY = "经总监师务长营业级团发户询销"

    private fun isSimplifiedZhTitleLine(text: String): Boolean {
        val clean = text.trim()
        if (clean.none { it in SIMPLIFIED_ONLY }) return false
        val head = clean.substringBefore('/').trim()
        return head == "次长" || isChineseTitleWord(head)
    }

    private fun isChineseTitleWord(text: String): Boolean {
        val clean = text.trim()
        if (clean.isEmpty() || clean.length > 10) return false
        if (clean.any { it.isWhitespace() }) return false
        if (!clean.any { TextNormalizer.isHan(it) }) return false
        if (!clean.all { it.isLetter() }) return false
        // Longest match resolves dept vs title suffix conflicts (e.g. 「办」 vs 「协办」); ties go to dept
        val deptLen = CJK_DEPT_KEYWORDS.filter { clean.endsWith(it) }.maxOfOrNull { it.length }
        if (deptLen != null) {
            val titleLen = OrgDictionaries.ZH_TITLE_SUFFIXES.filter { clean.endsWith(it) }.maxOfOrNull { it.length }
            if (titleLen == null || titleLen <= deptLen) return false
        }
        return OrgDictionaries.ZH_TITLE_SUFFIXES.any { clean.endsWith(it) }
    }

    private fun isJaBodyChar(c: Char): Boolean =
        TextNormalizer.isCjkOrKana(c) || c == 'ー' || c == '々' || c == '・' || c == '·' || c == '･'

    private fun isJaLeadPrefixChar(c: Char): Boolean =
        c in 'A'..'Z' || c in 'a'..'z' || c in '0'..'9' || c == '&'

    private fun isJaCompoundTitle(clean: String): Boolean {
        if (clean.length in 3..30 &&
            GROUP_LEADER_TITLE_REGEX.containsMatchIn(clean) &&
            !clean.startsWith("兼") &&
            clean.all { TextNormalizer.isCjkOrKana(it) || it in "ー々・·･&" || it.isLetterOrDigit() } &&
            !NON_TITLE_DEPT_CHAR_REGEX.containsMatchIn(clean.dropLast(6)) &&
            !CompanyExtractor.containsLegalEntityKeyword(clean)
        ) {
            return true
        }
        if (clean.length !in 3..20) return false
        if (clean.any { it == '@' || it == ':' || it == '/' }) return false
        val hasDaiPrefix = clean.startsWith('第')
        var idx = if (hasDaiPrefix) 1 else 0
        val asciiStart = idx
        while (idx < clean.length && isJaLeadPrefixChar(clean[idx])) {
            idx++
        }
        if (idx >= clean.length) return false
        // Pure digit/symbol prefix without leading 「第」 (e.g. "1課長" from splitCjkDeptAndTitle) is not a compound title
        if (!hasDaiPrefix && idx > asciiStart &&
            (asciiStart until idx).none { clean[it] in 'A'..'Z' || clean[it] in 'a'..'z' }
        ) {
            return false
        }
        for (i in idx until clean.length) {
            if (!isJaBodyChar(clean[i]) && !isJaLeadPrefixChar(clean[i])) return false
        }
        if (clean.none { TextNormalizer.isCjkOrKana(it) }) return false
        if (CompanyExtractor.containsLegalEntityKeyword(clean)) return false
        if (CJK_DEPT_KEYWORDS.any { clean.endsWith(it) }) return false
        if (JA_COMPOUND_NUM_DEPT_REGEX.containsMatchIn(clean)) return false
        if (JA_COMPOUND_DEPT_DIGIT_REGEX.containsMatchIn(clean)) return false
        if (clean.endsWith("コンサルタント") && (clean.contains("建設") || clean.contains("総合"))) return false
        return JA_COMPOUND_TITLE_SUFFIXES.any { suffix ->
            clean.endsWith(suffix) && clean.length > suffix.length
        }
    }

    fun isSingleWholeTitle(text: String, preferredLang: String = "ja"): Boolean {
        val clean = text.trim()
        if (isExactKeywordTitle(clean)) return true
        if (preferredLang == "ja" && clean in OrgDictionaries.JA_STANDALONE_TITLES) return true
        if (preferredLang == "ja" && isJaCompoundTitle(clean)) return true
        if (isEnglishLang(preferredLang) && isEnglishTitlePhrase(clean, strictModifiers = false)) {
            return true
        }
        if (isChineseLang(preferredLang) && isChineseTitleWord(clean)) {
            return true
        }
        return false
    }

    private fun matchExactOrCompoundTitle(text: String, preferredLang: String = "ja"): String? {
        val clean = text.trim().trimEnd('、', ',', '|', '/', ':', '：')
        if (isSingleWholeTitle(clean, preferredLang)) return clean
        // Support compound titles like "董事长兼总经理"
        if (clean.contains("兼")) {
            val subTitles = clean.split("兼").map { it.trim() }.filter { it.isNotEmpty() }
            if (subTitles.size >= 2 && subTitles.all { isTitleToken(it, preferredLang) }) {
                return clean
            }
        }
        // Match despite trailing OCR noise chars (e.g. "代表取締役社長術" -> "代表取締役社長")
        val prefixMatched = OrgDictionaries.TITLE_KEYWORDS
            .filter { it.length >= 3 && clean.startsWith(it) }
            .maxByOrNull { it.length }
        if (prefixMatched != null) {
            return prefixMatched
        }
        return null
    }

    private fun isTitleToken(token: String, preferredLang: String = "ja"): Boolean {
        val clean = token.trim()
        if (isSingleWholeTitle(clean, preferredLang)) return true
        if (clean.endsWith("センター長") || clean.endsWith("研究所長") || clean.endsWith("室長") ||
            clean.endsWith("局長") || clean.endsWith("支店長") || clean.endsWith("支社長") ||
            clean.endsWith("工場長") || clean.endsWith("所長") || clean.endsWith("学長")
        ) {
            return true
        }
        return false
    }

    private val ZH_DEPT_ALNUM_SUFFIX_REGEX = Regex("""^(.*\p{IsHan})[A-Za-z0-9]{1,2}$""")

    fun isDepartmentPhrase(text: String, preferredLang: String = "ja"): Boolean {
        val clean = text.trim().replace(TRAILING_PARENS_REGEX, "").trim()
        if (clean.isEmpty() || clean.length > 35) return false
        if (preferredLang == "ja" && clean.endsWith("作業所")) return true
        if (isSingleWholeTitle(clean, preferredLang)) return false
        if (preferredLang == "ja") {
            if (clean in NameExtractor.JA_SURNAMES) return false
            val parts = clean.split(' ')
            if (parts.size == 2 &&
                parts[0] in NameExtractor.JA_SURNAMES &&
                (parts[0].endsWith("部") || parts[0].endsWith("科")) &&
                parts[1].length in 1..4 &&
                parts[1].all { isJaBodyChar(it) } &&
                !isTitleToken(parts[1], preferredLang) &&
                OrgDictionaries.DEPARTMENT_KEYWORDS.none { kw -> kw.any { it.code >= 128 } && parts[1].endsWith(kw) }
            ) {
                return false
            }
        }
        for (kw in OrgDictionaries.DEPARTMENT_KEYWORDS) {
            if (kw.all { it.code < 128 }) {
                if (Regex("""(?i)${WB}${Regex.escape(kw)}${WB}""").containsMatchIn(clean)) return true
            } else {
                if (clean.endsWith(kw) || clean.contains("${kw} ") || clean == kw) return true
            }
        }
        if (preferredLang == "ja") {
            val prevIdx = when {
                clean.endsWith("Gr") && clean.length >= 3 -> clean.length - 3
                clean.endsWith("G") && clean.length >= 2 -> clean.length - 2
                else -> -1
            }
            if (prevIdx >= 0) {
                val prev = clean[prevIdx]
                if (TextNormalizer.isCjkOrKana(prev) || prev == 'ー' || prev == '々') return true
            }
        }
        if (isChineseLang(preferredLang)) {
            for (kw in OrgDictionaries.ZH_DEPT_KEYWORDS) {
                if (clean.endsWith(kw) || clean.contains("${kw} ") || clean == kw) return true
            }
            val alnumMatch = ZH_DEPT_ALNUM_SUFFIX_REGEX.matchEntire(clean)
            if (alnumMatch != null) {
                return isDepartmentPhrase(alnumMatch.groupValues[1], preferredLang)
            }
        }
        return false
    }
}
