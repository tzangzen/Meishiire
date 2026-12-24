package com.tzangzen.meishiire.parser

object AddressExtractor {
    private val PREFECTURES = listOf(
        "東京都", "北海道", "京都府", "大阪府",
        "青森県", "岩手県", "宮城県", "秋田県", "山形県", "福島県",
        "茨城県", "栃木県", "群馬県", "埼玉県", "千葉県", "神奈川県",
        "新潟県", "富山県", "石川県", "福井県", "山梨県", "長野県",
        "岐阜県", "静岡県", "愛知県", "三重県", "滋賀県",
        "兵庫県", "奈良県", "和歌山県", "鳥取県", "島根県", "岡山県",
        "広島県", "山口県", "徳島県", "香川県", "愛媛県", "高知県",
        "福岡県", "佐賀県", "長崎県", "熊本県", "大分県", "宮崎県", "鹿児島県", "沖縄県"
    )
    private val PREF_DEPT_ONLY_REGEX = Regex("""\S{2,6}(?:支社|支店|営業所|事業所|支局|事務所|本部|本社)""")

    private val ADDRESS_PREFIX_REGEX = Regex("""^(?:(?:住所|所在地|Address|地址)\s*[:：]?|Add\s*(?:[:：]|\.\s*[:：]?))\s*""", RegexOption.IGNORE_CASE)
    private val BASE_LABEL_ADDRESS_START_REGEX = Regex(
        """^(?:【[^】]{1,12}】|\S{0,10}(?:本社|本店|支社|支店|営業所|事務所|工場|センター)\s*[:：]?)\s*(?:〒\S*\s*)?(?:""" +
            PREFECTURES.joinToString("|") +
            """)\S*?[市区町村郡].*\d"""
    )
    private val BUILDING_WING_CONT_REGEX = Regex("""[A-Za-z0-9一-九東西南北]棟$""")
    private val KATAKANA_DOT_BUILDING_REGEX = Regex("""^[ァ-ヶー·・]{4,14}$""")
    private val JA_ADDR_END_REGEX = Regex("""(?:\d|号|番地)$""")
    private val IN_FACILITY_CONT_REGEX = Regex(
        """^[(（]?([^()（）]*(?:株式会社|有限会社|合同会社|工場|製作所|研究所|事業所)[^()（）]*内)[)）]?$"""
    )
    private val SITE_IN_FACILITY_CONT_REGEX = Regex("""^[(（]?([ァ-ヶー\u4E00-\u9FFF·・]{2,}サイト[^()（）]*内)[)）]?$""")
    private val TRAILING_JP_POSTAL_REGEX = Regex("""\s*〒\s*(?:(\d{2,3})-?(\d{4}))\s*$""")
    private val NEW_ADDR_SEGMENT_LABEL_REGEX = Regex("""^(?:【[^】]{1,12}】|\S{0,10}(?:本社|本店|支社|支店|営業所|事務所|工場|センター)\s*[:：]?)""")

    private val JP_POSTAL_REGEX = Regex("""(?:〒\s*\d{3}-?\d{4}|(?<![\d\-])(?<!\d\))(?<!\d\)\s)\d{3}-\d{4}(?![\d\-])|(?<![A-Za-z0-9])T\s?\d{3}-?\d{4}(?![\d\-]))""")
    private val POSTAL_T_PREFIX_REGEX = Regex("""(?<![A-Za-z0-9])T\s?(\d{3}-?\d{4})(?![\d\-])""")
    private val POSTAL_T_AT_START_REGEX = Regex("""^T\s?\d{3}-?\d{4}(?![\d\-])""")
    private val JA_ADDRESS_LABEL_REGEX = Regex(
        """^(?:【[^】]{1,12}】|[^0-9〒]{1,14}?)[\s:：)）]*(?=(?:〒|(?<![\d\-])\d{3}-\d{4}(?![\d\-])|(?<![A-Za-z0-9])T\s?\d{3}-?\d{4}(?![\d\-])|""" +
            PREFECTURES.joinToString("|") +
            """))"""
    )
    private val HEAD_OFFICE_LABEL_REGEX = Regex("""(?:本社|本店|本部|HeadOffice)""", RegexOption.IGNORE_CASE)
    private val PARENS_REGEX = Regex("""[()（）]""")
    private val MULTI_SPACE_REGEX = Regex("""\s+""")

    private val POSTAL_TAIL_REGEX = Regex(
        """${WB}(?:[A-Z]{2}\s+\d{5}(?:-\d{4})?|[A-Z]{1,2}\d[A-Z\d]?\s*\d[A-Z]{2}|[A-Z]\d[A-Z]\s?\d[A-Z]\d|[A-Za-z]+\s+\d{5,6})(?:,\s*[A-Za-z][A-Za-z\s]*)?$"""
    )

    private val ENGLISH_NUMBER_START_REGEX = Regex(
        """^(?:One|Two|Three|Four|Five|Six|Seven|Eight|Nine|Ten)\s+[A-Z]"""
    )

    private val LATIN_STREET_FLOOR_WORD_REGEX = Regex(
        """(?i)${WB}(?:Street|St|Avenue|Ave|Road|Rd|Boulevard|Blvd|Drive|Lane|Way|Place|Plaza|Square|Court|Parkway|Highway|Tower|Building|Floor|Level|Suite)${WB}"""
    )

    private val ASIA_EN_ADDR_LEAD_REGEX = Regex("""(?i)^(?:\d{1,2}[A-Za-z]{0,2}[-\d]*\.?\s*(?:Fl\.?|F)?,?\s+)?(?:No\.?\s*)?\d+[A-Za-z]?(?:-\d+[A-Za-z]?)?(?:,|\s)""")
    private val ASIA_EN_ADDR_HINT_REGEX = Regex("""(?i)(?:${WB}\w+-(?:ro|gil|gu|si|dong)${WB}|${WB}(?:Korea|Taiwan|R\.\s?O\.\s?C|Singapore|Seoul|Busan|Taipei)${WB}|${WB}(?:Industrial|Avenue|Road|Rd\.|Sec\.)\s)""")

    private val NO_SPACE_HOUSE_NUMBER_START_REGEX = Regex("""^\d+(?=[A-Z][a-z])""")

    private val EN_OFFICE_LABEL_REGEX = Regex("""(?i)^(?:(?:[A-Z]+\s+)+Office|(?:[A-Z]+\s+)?(?:H\.?Q\.?|Headquarters|Branch))\s*[:：]\s*(?=.*[A-Za-z]{3})""")
    private val EN_UNIT_START_REGEX = Regex("""(?i)^(?:(?:Suite|Unit|Level|Floor|Room|Flat|Plot|Lot|Shop|Sector|Survey|Blk|Block)\s+(?:No\.?\s*)?[A-Z]?-?\d+[A-Z]?|No\.\s*\d+[A-Z]?|[A-Z]-?\d{1,4})\s*,\s*\S|^P\.?\s?O\.?\s*Box\s+\d|^Blk\s+\d+\s+\S""")
    private val EN_DIGIT_START_POSTAL_REGEX = Regex("""^\d+\s+\p{L}.*\s(?:[A-Z]{2}\s+\d{5}|\d{5}\s+\p{Lu}\p{L}+)""")
    private const val EN_COUNTRY = "USA|U\\.S\\.A\\.|United States|United Kingdom|UK|Canada|Australia|New Zealand|Germany|France|The Netherlands|Netherlands|Belgium|Ireland|India|Malaysia|Singapore|Korea|South Korea|Hong Kong|UAE|Thailand|Indonesia|Vietnam|Philippines|Taiwan|China|Japan"
    private val EN_COUNTRY_LINE_REGEX = Regex("""(?i)^(?:$EN_COUNTRY)\.?$""")
    private val EN_CITY_COUNTRY_TAIL_REGEX = Regex("""(?i),\s*(?:$EN_COUNTRY)\.?\s*$""")
    private val EN_POSTAL_LINE_REGEX = Regex(
        """^(?!(?i:since|est|established|founded|iso|room|floor|no|tel|fax|ext|extension|license|licence|reg)${WB})(?:[A-Za-z][A-Za-z .'-]*[,.]?\s+(?:[A-Z]{2}\s+\d{5}(?:-\d{4})?|[A-Z]{1,2}\d[A-Z\d]?\s*\d[A-Z]{2}|[A-Z]{2}\s+[A-Z]\d[A-Z]\s?\d[A-Z]\d|(?:NSW|VIC|QLD|WA|SA|TAS|ACT|NT)\s+\d{4}|\d{6}|\d{3} \d{3}|\d{4,5})|\d{4,5}(?:\s+[A-Z]{2})?\s+\p{Lu}[\p{L} .-]+)(?:,\s*[A-Za-z][A-Za-z\s]*)?$"""
    )

    private fun stripOfficeLabel(line: String): String =
        if (line.any { TextNormalizer.isCjkOrKana(it) }) line else line.replace(EN_OFFICE_LABEL_REGEX, "").trimStart('-', ' ')

    private fun matchJaAddressLabel(line: String): MatchResult? {
        if (line.startsWith("〒") ||
            POSTAL_T_AT_START_REGEX.containsMatchIn(line) ||
            PREFECTURES.any { line.startsWith(it) }
        ) {
            return null
        }
        return JA_ADDRESS_LABEL_REGEX.find(line)
    }

    private fun stripJaAddressLabel(line: String): String {
        val m = matchJaAddressLabel(line) ?: return line
        return line.substring(m.range.last + 1)
    }

    private fun isPlainLatin(line: String): Boolean =
        line.none { TextNormalizer.isCjkOrKana(it) || it == '@' } &&
            !ContactExtractor.hasEmailOrWebsite(line) && !CompanyExtractor.containsLegalEntityKeyword(line)

    /** Recognize an English address first line without street keywords when the next line is "City + postal code" */
    private fun isStartBeforePostalLine(line: String, next: String?): Boolean =
        next != null && isPlainLatin(line) && EN_POSTAL_LINE_REGEX.matches(next) &&
            !(next[0].isDigit() && LATIN_STREET_FLOOR_WORD_REGEX.containsMatchIn(next)) &&
            (line.any { it.isDigit() } || line.contains(',') && LATIN_STREET_FLOOR_WORD_REGEX.containsMatchIn(line)) &&
            !PhoneExtractor.isPurePhoneLine(line) && line.any { it.isLetter() }

    private val ZH_POSTAL_PREFIX_REGEX = Regex("""^(?:(?:邮政编码|邮编|郵編|郵遞區號|PC)[:：.]?\s*)?(?:新加坡\s*)?S?\d{3,6}\s*(?![号號弄巷楼樓室层層座栋棟大])(?=[一-龥]{2})""")
    private val SG_MY_START_REGEX = Regex("""^(?:新加坡|马来西亚|馬來西亞).*(?:[路街道].*\d|\d+[号號])""")
    private val SG_UNIT_LINE_REGEX = Regex("""^#\d{1,2}-\d{1,4}${WB}""")

    data class AddressBlock(
        val lines: List<IndexedLine>,
        val text: String,
        val isLatinOnly: Boolean,
        val allLines: List<IndexedLine> = lines
    )

    fun extract(context: ParsingContext): String {
        val allBlocks = mutableListOf<AddressBlock>()
        var cur = 0
        val lines = context.allLines
        val pref = context.preferredLang

        while (cur < lines.size) {
            val item = lines[cur]
            if (!context.isConsumed(item.index) && (isAddressStartLine(item.norm) && !PhoneExtractor.isPurePhoneLine(stripOfficeLabel(item.norm)) ||
                    isStartBeforePostalLine(stripOfficeLabel(item.norm), lines.getOrNull(cur + 1)?.takeIf { !context.isConsumed(it.index) }?.norm))) {
                val blockItems = mutableListOf<IndexedLine>()
                val startIdx = cur
                val isZh = pref == "zh-CN" || pref == "zh-TW"
                var skipped = 0
                fun isJaPrefBlock(): Boolean =
                    blockItems.any { b -> b.norm.any { it in "都道府県" } } &&
                        blockItems.any { b -> b.norm.any { TextNormalizer.isHan(it) } }
                fun isBlockContinuation(cItem: IndexedLine): Boolean {
                    val cText = cItem.norm
                    val hasJaPref = isJaPrefBlock()
                    if (hasJaPref && isPlainLatin(cText)) return false
                    if (isAddressContinuationLine(cText)) return true
                    blockItems.lastOrNull()?.let { p ->
                        if (p.norm.trimEnd().endsWith(",") && isPlainLatin(cText) &&
                            cText.length <= 60 && !CompanyExtractor.containsLegalEntityKeyword(cText) &&
                            !PhoneExtractor.hasExplicitPhoneOrFaxLabel(cText) && !ContactExtractor.hasEmailOrWebsite(cText) &&
                            PhoneExtractor.extractPhoneNumbersFromSegment(cText).isEmpty() &&
                            !isStopLineForAddress(cText)
                        ) return true
                    }
                    val prev = blockItems.lastOrNull() ?: return false
                    return hasJaPref && isKatakanaDotBuildingCont(cItem, prev)
                }
                fun isPurePostalLine(norm: String): Boolean =
                    JP_POSTAL_REGEX.containsMatchIn(norm) &&
                        norm.replace(JP_POSTAL_REGEX, "").trim().isEmpty()
                fun isHorizontallyDisjoint(cItem: IndexedLine): Boolean {
                    val first = blockItems.firstOrNull() ?: return false
                    return first.right > first.left && cItem.right > cItem.left &&
                        (cItem.right <= first.left || cItem.left >= first.right)
                }
                fun isJaSkippableOutlier(cItem: IndexedLine, prevTop: Int, postalOnly: Boolean): Boolean {
                    val t = cItem.norm
                    return !context.isConsumed(cItem.index) &&
                        !isBlockContinuation(cItem) &&
                        (!postalOnly || !isStopLineForAddress(t)) &&
                        !PhoneExtractor.hasExplicitPhoneOrFaxLabel(t) &&
                        PhoneExtractor.extractPhoneNumbersFromSegment(t).isEmpty() &&
                        !ContactExtractor.hasEmailOrWebsite(t) &&
                        (postalOnly || prevTop - cItem.top >= 40 ||
                            (isHorizontallyDisjoint(cItem) && !CompanyExtractor.containsLegalEntityKeyword(t)))
                }
                fun canSkipJa(cItem: IndexedLine): Boolean {
                    if (pref != "ja" || blockItems.isEmpty() || skipped >= 2) return false
                    val postalOnly = blockItems.all { isPurePostalLine(it.norm) }
                    val prevTop = blockItems.last().top
                    if (!isJaSkippableOutlier(cItem, prevTop, postalOnly)) return false
                    var viaDisjoint = !postalOnly && prevTop - cItem.top < 40
                    val hasJaPref = isJaPrefBlock()
                    val maxMore = 2 - skipped
                    for (step in 1..maxMore) {
                        val next = lines.getOrNull(cur + step) ?: return false
                        if (!context.isConsumed(next.index) &&
                            !(hasJaPref && isPlainLatin(next.norm)) &&
                            (isBlockContinuation(next) || (!isStopLineForAddress(next.norm) && isAddressStartLine(next.norm)))
                        ) {
                            return !(viaDisjoint && JP_POSTAL_REGEX.containsMatchIn(next.norm))
                        }
                        if (step == maxMore || !isJaSkippableOutlier(next, prevTop, postalOnly)) return false
                        if (!postalOnly && prevTop - next.top < 40) viaDisjoint = true
                    }
                    return false
                }
                fun canSkip(cItem: IndexedLine) = cur > startIdx && (
                    (isZh && skipped < 2 && item.right > item.left && cItem.right > cItem.left &&
                        (cItem.right < item.left || cItem.left > item.right)) ||
                    canSkipJa(cItem)
                )
                while (cur < lines.size) {
                    val cItem = lines[cur]
                    val cText = cItem.norm
                    val shouldStop = context.isConsumed(cItem.index) ||
                        (cur > startIdx && !isBlockContinuation(cItem))
                    if (shouldStop) {
                        if (canSkip(cItem)) { skipped++; cur++; continue }
                        break
                    }
                    skipped = 0
                    val cleaned = stripOfficeLabel(cText.replace(ADDRESS_PREFIX_REGEX, "").trim())
                    if (cleaned.isNotEmpty()) {
                        blockItems.add(cItem)
                    }
                    cur++
                }
                if (blockItems.isNotEmpty()) {
                    val chosenItems = if (pref == "ja") {
                        val segments = mutableListOf<List<IndexedLine>>()
                        var current = mutableListOf<IndexedLine>()
                        var seenPostal = false
                        for (bItem in blockItems) {
                            val hasPostal = JP_POSTAL_REGEX.containsMatchIn(bItem.norm)
                            val startsNewAddress = bItem.norm.startsWith("〒") ||
                                POSTAL_T_AT_START_REGEX.containsMatchIn(bItem.norm) ||
                                PREFECTURES.any { bItem.norm.contains(it) } ||
                                NEW_ADDR_SEGMENT_LABEL_REGEX.containsMatchIn(bItem.norm)
                            if (seenPostal && hasPostal && startsNewAddress) {
                                segments.add(current)
                                current = mutableListOf()
                            }
                            current.add(bItem)
                            if (hasPostal) seenPostal = true
                        }
                        if (current.isNotEmpty()) segments.add(current)
                        if (segments.size > 1) {
                            segments.firstOrNull { seg ->
                                val firstLine = seg.first().norm.replace(ADDRESS_PREFIX_REGEX, "").trim()
                                val label = matchJaAddressLabel(firstLine)?.value ?: ""
                                HEAD_OFFICE_LABEL_REGEX.containsMatchIn(label.replace(" ", ""))
                            } ?: segments.firstOrNull { seg -> seg.any { l -> l.norm.any { TextNormalizer.isCjkOrKana(it) } } } ?: segments.first()
                        } else {
                            segments.first()
                        }
                    } else {
                        blockItems
                    }

                    var hasPostalInChosen = false
                    var allPrevPurePostal = true
                    val fullText = chosenItems.mapIndexed { idx, bItem ->
                        var cleaned = stripOfficeLabel(bItem.norm.replace(ADDRESS_PREFIX_REGEX, "").trim())
                        val isPurePostal = pref == "ja" &&
                            JP_POSTAL_REGEX.containsMatchIn(cleaned) &&
                            cleaned.replace(JP_POSTAL_REGEX, "").trim().isEmpty()
                        if (pref == "ja" && !isPurePostal && allPrevPurePostal) {
                            cleaned = stripJaAddressLabel(cleaned)
                        }
                        if (!isPurePostal) {
                            allPrevPurePostal = false
                        }
                        if (idx > 0) {
                            val pm = TRAILING_JP_POSTAL_REGEX.find(cleaned)
                            if (pm != null) {
                                val isSevenDigits = pm.groupValues[1].length + pm.groupValues[2].length == 7
                                if (!isSevenDigits || hasPostalInChosen) {
                                    cleaned = cleaned.substring(0, pm.range.first).trim()
                                }
                            }
                        }
                        if (JP_POSTAL_REGEX.containsMatchIn(cleaned)) {
                            hasPostalInChosen = true
                        }
                        cleaned
                    }.joinToString(" ")
                    val isLatin = fullText.all { it.code < 128 }
                    allBlocks.add(AddressBlock(chosenItems, fullText, isLatin, blockItems))
                }
            } else {
                cur++
            }
        }

        if (allBlocks.isEmpty()) return ""

        val chosenBlock = when {
            pref == "en" -> allBlocks.firstOrNull { it.isLatinOnly } ?: allBlocks.first()
            pref == "ja" || pref == "zh-CN" || pref == "zh-TW" -> allBlocks.firstOrNull { !it.isLatinOnly } ?: allBlocks.first()
            else -> allBlocks.first()
        }

        for (item in chosenBlock.lines) {
            context.recordSource("address", item.index)
        }

        // Consume every line assigned to any address block so discarded alternate-language/secondary addresses do not leak elsewhere
        for (block in allBlocks) {
            for (item in block.allLines) {
                context.markConsumed(item.index)
            }
        }

        return chosenBlock.text
            .let { if (pref == "zh-CN" || pref == "zh-TW") it.replace(ZH_POSTAL_PREFIX_REGEX, "") else it }
            .replace(POSTAL_T_PREFIX_REGEX, "〒\$1")
            .replace(PARENS_REGEX, "")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
            .let(::fixPostalGlyphs)
            .let(::cleanTail)
    }

    private val POSTAL_GLYPH_PREFIX_REGEX = Regex("""^〒?\s*([0-9OISlBZo|.\-]{6,12})(?=\s*[\u4E00-\u9FFF])""")
    private val POSTAL_EXPLICIT_SUFFIX_REGEX = Regex("""^(?!〒|\d{7})([\u4E00-\u9FFF\u3040-\u30FFー0-9A-Za-z\-]*[都道府県].*?)\s*[〒テデ=＝]\s*(\d{3})-?(\d{4})\|?$""")
    private val TRAILING_BARE_POSTAL_REGEX = Regex("""^(?!〒)([\u4E00-\u9FFF\u3040-\u30FFー0-9A-Za-z\-]*[都道府県].*?[^\d\-\s])\s*(\d{3})-(\d{4})$""")
    private val POSTAL_GLYPH_SUFFIX_REGEX = Regex("""^([\u4E00-\u9FFF\u3040-\u30FFー0-9A-Za-z\-]*[都道府県].*?)\s*〒?\s*([0-9OISlBZo|](?:[.\-]*[0-9OISlBZo|]){6})\|?$""")
    private val POSTAL_COLON_REGEX = Regex("""^(〒?\s*)(\d{3})[:：;；]\s*(\d{4})""")
    private val TRAILING_TEL_CHAR_REGEX = Regex("""(?<=[0-9号番地階F])\s*電$""")
    private val TRAILING_BARE_DOMAIN_REGEX = Regex("""\s+[a-z0-9][a-z0-9.-]*\.(?:co\.jp|or\.jp|ne\.jp|go\.jp|ac\.jp|com|jp|net|org)$""")

    private fun fixPostalGlyphs(s: String): String {
        fun mapDigits(raw: String): String? {
            if (raw.all { it in '0'..'9' || it == '-' }) return null
            val digits = buildString(raw.length) {
                for (c in raw) {
                    when (c) {
                        in '0'..'9' -> append(c)
                        'I', 'l', '|' -> append('1')
                        'O', 'o' -> append('0')
                        'S' -> append('5')
                        'B' -> append('8')
                        'Z' -> append('2')
                        '.', '-' -> {}
                    }
                }
            }
            return digits.takeIf { it.length == 7 }
        }

        val m = POSTAL_GLYPH_PREFIX_REGEX.find(s)
        if (m != null) {
            val prefix = m.groupValues[1]
            val digits = mapDigits(prefix) ?: return s
            val head = m.value.length - prefix.length
            return s.substring(0, head).trim() + digits + s.substring(m.value.length)
        }

        val esm = POSTAL_EXPLICIT_SUFFIX_REGEX.find(s)
        if (esm != null) {
            return esm.groupValues[2] + esm.groupValues[3] + esm.groupValues[1].trimEnd()
        }

        val tm = TRAILING_BARE_POSTAL_REGEX.find(s)
        if (tm != null) {
            return "〒" + tm.groupValues[2] + "-" + tm.groupValues[3] + " " + tm.groupValues[1].trimEnd()
        }

        val sm = POSTAL_GLYPH_SUFFIX_REGEX.find(s) ?: return s
        val rawPostal = sm.groupValues[2]
        if (rawPostal.length !in 7..10) return s
        val digits = mapDigits(rawPostal) ?: return s
        return digits + sm.groupValues[1]
    }

    fun isAddressStartLine(line: String): Boolean {
        if (!CompanyExtractor.containsLegalEntityKeyword(line) && SG_MY_START_REGEX.containsMatchIn(line.replace(ZH_POSTAL_PREFIX_REGEX, ""))) return true
        val body = stripOfficeLabel(line)
        if (body != line && isAddressStartLine(body)) return true
        if (isPlainLatin(line) && (EN_UNIT_START_REGEX.containsMatchIn(line) ||
                line.isNotEmpty() && line[0].isDigit() && EN_DIGIT_START_POSTAL_REGEX.containsMatchIn(line))) return true
        if (line.startsWith("〒") || JP_POSTAL_REGEX.containsMatchIn(line)) return true
        if (Regex("""^(?:(?:住所|所在地|Address|地址)\s*[:：]?|Add\s*(?:[:：]|\.\s*[:：]?))""", RegexOption.IGNORE_CASE).containsMatchIn(line)) return true
        if (PREFECTURES.any { line.startsWith(it) } && !PREF_DEPT_ONLY_REGEX.matches(line.trim())) return true
        if (Regex("""(?:中国|北京市|上海市|天津市|重庆市|[^\s]{2,4}省|[^\s]{2,4}[市縣县]).*(?:[区區县縣路街段号號樓楼])""").containsMatchIn(line)) return true
        if (Regex("""^(?:台北市|新北市|桃園市|台中市|台南市|高雄市|基隆市|新竹市|嘉義市|臺北市|臺中市|臺南市|[^\s]{2,3}[縣市].*[區区鎮镇鄉乡路街段巷弄號号樓楼町村丁\d])""").containsMatchIn(line)) return true
        if (!CompanyExtractor.containsLegalEntityKeyword(line) &&
            Regex("""^(?:香港|九[龍龙]|新界|澳[門门]).*[號号路街道]""").containsMatchIn(line)
        ) return true
        if (Regex("""(?i)^\d+[-\d]*\s+[A-Za-z0-9.,\s-]+(?:Street|St\.|Suite|Ste\.|Avenue|Ave\.|Road|Rd\.|Boulevard|Blvd\.|Floor|Fl\.|-ku${WB}|Tokyo${WB}|Osaka${WB}|Japan${WB}|Marunouchi${WB})""").containsMatchIn(line)) return true
        if (!CompanyExtractor.containsLegalEntityKeyword(line) && isPlainLatin(line) &&
            ASIA_EN_ADDR_LEAD_REGEX.containsMatchIn(line) && ASIA_EN_ADDR_HINT_REGEX.containsMatchIn(line) &&
            !Regex("""(?i)${WB}(?:Co\.?\s*,?\s*Ltd|Corp(?:oration)?|Inc|Limited|Company)${WB}""").containsMatchIn(line)
        ) return true
        if (!CompanyExtractor.containsLegalEntityKeyword(line)) {
            if (Regex("""^\d+[-\d]*[A-Za-z]?\s+""").containsMatchIn(line)) {
                if (Regex("""(?i)${WB}(?:Drive|Lane|Way|Place|Plaza|Square|Court|Parkway|Highway|Level|Tower|Building|Unit)${WB}""").containsMatchIn(line)) return true
                if (Regex("""(?i)${WB}(?:Dr|Ln|Pl|Ct|Pkwy|Hwy)\.(?!\w)""").containsMatchIn(line)) return true
                if (POSTAL_TAIL_REGEX.containsMatchIn(line)) return true
            }
            if (ENGLISH_NUMBER_START_REGEX.containsMatchIn(line) &&
                (LATIN_STREET_FLOOR_WORD_REGEX.containsMatchIn(line) || POSTAL_TAIL_REGEX.containsMatchIn(line))
            ) {
                return true
            }
            if (NO_SPACE_HOUSE_NUMBER_START_REGEX.containsMatchIn(line) &&
                POSTAL_TAIL_REGEX.containsMatchIn(line)
            ) {
                return true
            }
        }
        if (!CompanyExtractor.containsLegalEntityKeyword(line) &&
            BASE_LABEL_ADDRESS_START_REGEX.containsMatchIn(line)
        ) {
            return true
        }
        return false
    }

    fun isAddressContinuationLine(line: String): Boolean {
        if (!PhoneExtractor.hasExplicitPhoneOrFaxLabel(line) && !ContactExtractor.hasEmailOrWebsite(line)) {
            if (PhoneExtractor.extractPhoneNumbersFromSegment(line).isEmpty() &&
                !CompanyExtractor.containsLegalEntityKeyword(line) &&
                BUILDING_WING_CONT_REGEX.containsMatchIn(line)
            ) return true
            if (PhoneExtractor.extractPhoneNumbersFromSegment(line).isEmpty() &&
                IN_FACILITY_CONT_REGEX.matches(line)
            ) return true
        }
        if (isStopLineForAddress(line)) return false
        if (!CompanyExtractor.containsLegalEntityKeyword(line) && SITE_IN_FACILITY_CONT_REGEX.matches(line)) return true
        if (isJapaneseTrailingPostalCont(line)) return true
        if (EN_COUNTRY_LINE_REGEX.matches(line) || isPlainLatin(line) && EN_POSTAL_LINE_REGEX.matches(line)) return true
        if (isPlainLatin(line) && line.contains(',') && EN_CITY_COUNTRY_TAIL_REGEX.containsMatchIn(line) && !CompanyExtractor.containsLegalEntityKeyword(line)) return true
        if (SG_UNIT_LINE_REGEX.containsMatchIn(line)) return true
        if (isAddressStartLine(line)) return true
        if (Regex("""(?:\d+[层層樓楼室]|[A-Za-z0-9]+座)""").containsMatchIn(line)) return true
        if (line.any { it.isDigit() } && Regex("""(?:大厦|大廈|大樓|大楼|广场|廣場)$""").containsMatchIn(line)) return true
        if (Regex("""(?:ビル|タワー|マンション|ハイツ|コーポ|スクエア|プラザ|センター|ビルディング|号館|本館|別館|[0-9]+F|[0-9]+階|[0-9]+号室|[0-9]+丁目)""").containsMatchIn(line)) {
            if (!CompanyExtractor.containsLegalEntityKeyword(line) && !PhoneExtractor.hasExplicitPhoneOrFaxLabel(line)) return true
        }
        return false
    }

    private fun isKatakanaDotBuildingCont(cItem: IndexedLine, prev: IndexedLine): Boolean {
        val trimmed = cItem.norm.trim()
        if (!KATAKANA_DOT_BUILDING_REGEX.matches(trimmed)) return false
        if (trimmed.none { it == '·' || it == '・' }) return false
        if (isStopLineForAddress(trimmed)) return false
        if (!JA_ADDR_END_REGEX.containsMatchIn(prev.norm.trim())) return false
        if (prev.bottom > prev.top && cItem.bottom > cItem.top) {
            val prevH = if (prev.height > 0) prev.height else (prev.bottom - prev.top)
            val curH = if (cItem.height > 0) cItem.height else (cItem.bottom - cItem.top)
            val lineH = minOf(prevH, curH)
            if (cItem.top < prev.top + prevH * 0.5 || cItem.top - prev.bottom > lineH * 0.4) return false
        }
        return true
    }

    private fun isStopLineForAddress(line: String): Boolean {
        if (Regex("""(?i)${WB}(?:T\d{13}|登録番号|ISO\s*\d{4,5})${WB}""").containsMatchIn(line)) return true
        if (PhoneExtractor.hasExplicitPhoneOrFaxLabel(line)) return true
        if (PhoneExtractor.extractPhoneNumbersFromSegment(line).isNotEmpty()) return true
        if (ContactExtractor.hasEmailOrWebsite(line)) return true
        if (CompanyExtractor.containsLegalEntityKeyword(line)) return true
        return false
    }

    private fun isJapaneseTrailingPostalCont(line: String): Boolean {
        val m = TRAILING_JP_POSTAL_REGEX.find(line) ?: return false
        val body = line.substring(0, m.range.first).trim()
        val compact = body.replace(" ", "")
        if (compact.length < 4) return false
        if (!compact.all { TextNormalizer.isCjkOrKana(it) || it in "ー々ヶ・·" }) return false
        if (DeptTitleExtractor.isSingleWholeTitle(body, "ja")) return false
        return true
    }


    private val CLEAN_TAIL_CJK_OR_DIGIT_REGEX = Regex("""[\u3040-\u30FF\u4E00-\u9FFF\d]""")
    private val CLEAN_TAIL_EN_WORD_REGEX = Regex("""[A-Za-z]{3,}""")
    private val CLEAN_TAIL_TRAILING_DOT_REGEX = Regex("""(?<=[\u3040-\u30FF\u4E00-\u9FFF\dA-Za-z])\.$""")
    private val CLEAN_TAIL_POSTAL_PREFIX_REGEX = Regex("""^[Il|](\d\d)-?(\d{4})(?=[\u3040-\u30FF\u4E00-\u9FFF])""")

    fun cleanTail(address: String): String {
        var s = address
        if (CLEAN_TAIL_CJK_OR_DIGIT_REGEX.containsMatchIn(s) && !CLEAN_TAIL_EN_WORD_REGEX.containsMatchIn(s)) {
            s = s.replace(CLEAN_TAIL_TRAILING_DOT_REGEX, "")
        }
        s = s.replace(CLEAN_TAIL_POSTAL_PREFIX_REGEX, "1\$1\$2")
        s = POSTAL_COLON_REGEX.replace(s, "\$1\$2-$3")
        s = TRAILING_TEL_CHAR_REGEX.replace(s, "")
        if (s.any { TextNormalizer.isCjkOrKana(it) }) s = TRAILING_BARE_DOMAIN_REGEX.replace(s, "")
        return s.ifEmpty { address }
    }
}
