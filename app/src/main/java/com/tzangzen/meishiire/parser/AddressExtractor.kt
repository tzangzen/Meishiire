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

    private val ADDRESS_PREFIX_REGEX = Regex("""^(?:住所|所在地|Address|地址)\s*[:：]?\s*""", RegexOption.IGNORE_CASE)
    private val BASE_LABEL_ADDRESS_START_REGEX = Regex(
        """^(?:【[^】]{1,12}】|\S{0,10}(?:本社|本店|支社|支店|営業所|事務所|工場|センター)\s*[:：]?)\s*(?:〒\S*\s*)?(?:""" +
            PREFECTURES.joinToString("|") +
            """)\S*?[市区町村郡].*\d"""
    )
    private val BUILDING_WING_CONT_REGEX = Regex("""[A-Za-z0-9一-九東西南北]棟$""")
    private val IN_FACILITY_CONT_REGEX = Regex(
        """^[(（]?([^()（）]*(?:株式会社|有限会社|合同会社|工場|製作所|研究所|事業所)[^()（）]*内)[)）]?$"""
    )

    private val JP_POSTAL_REGEX = Regex("""(?:〒\s*\d{3}-?\d{4}|(?<![\d\-])(?<!\d\))(?<!\d\)\s)\d{3}-\d{4}(?![\d\-])|(?<![A-Za-z0-9])T\s?\d{3}-?\d{4}(?![\d\-]))""")
    private val POSTAL_T_PREFIX_REGEX = Regex("""(?<![A-Za-z0-9])T\s?(\d{3}-?\d{4})(?![\d\-])""")
    private val PARENS_REGEX = Regex("""[()（）]""")
    private val MULTI_SPACE_REGEX = Regex("""\s+""")

    private val POSTAL_TAIL_REGEX = Regex(
        """\b(?:[A-Z]{2}\s+\d{5}(?:-\d{4})?|[A-Z]{1,2}\d[A-Z\d]?\s*\d[A-Z]{2}|[A-Z]\d[A-Z]\s?\d[A-Z]\d|[A-Za-z]+\s+\d{5,6})(?:,\s*[A-Za-z][A-Za-z\s]*)?$"""
    )

    private val ENGLISH_NUMBER_START_REGEX = Regex(
        """^(?:One|Two|Three|Four|Five|Six|Seven|Eight|Nine|Ten)\s+[A-Z]"""
    )

    private val LATIN_STREET_FLOOR_WORD_REGEX = Regex(
        """(?i)\b(?:Street|St|Avenue|Ave|Road|Rd|Boulevard|Blvd|Drive|Lane|Way|Place|Plaza|Square|Court|Parkway|Highway|Tower|Building|Floor|Level|Suite)\b"""
    )

    private val NO_SPACE_HOUSE_NUMBER_START_REGEX = Regex("""^\d+(?=[A-Z][a-z])""")

    data class AddressBlock(
        val lines: List<IndexedLine>,
        val text: String,
        val isLatinOnly: Boolean
    )

    fun extract(context: ParsingContext): String {
        val allBlocks = mutableListOf<AddressBlock>()
        var cur = 0
        val lines = context.allLines

        while (cur < lines.size) {
            val item = lines[cur]
            if (!context.isConsumed(item.index) && isAddressStartLine(item.norm) && !PhoneExtractor.isPurePhoneLine(item.norm)) {
                val blockItems = mutableListOf<IndexedLine>()
                val startIdx = cur
                val isZh = context.preferredLang == "zh-CN" || context.preferredLang == "zh-TW"
                var skipped = 0
                fun canSkip(cItem: IndexedLine) = cur > startIdx && isZh && skipped < 2 &&
                    item.right > item.left && cItem.right > cItem.left &&
                    (cItem.right < item.left || cItem.left > item.right)
                while (cur < lines.size) {
                    val cItem = lines[cur]
                    val cText = cItem.norm
                    val shouldStop = context.isConsumed(cItem.index) ||
                        (cur > startIdx && !isAddressContinuationLine(cText))
                    if (shouldStop) {
                        if (canSkip(cItem)) { skipped++; cur++; continue }
                        break
                    }
                    skipped = 0
                    val cleaned = cText.replace(ADDRESS_PREFIX_REGEX, "").trim()
                    if (cleaned.isNotEmpty()) {
                        blockItems.add(cItem)
                    }
                    cur++
                }
                if (blockItems.isNotEmpty()) {
                    val fullText = blockItems.joinToString(" ") { bItem ->
                        val cleaned = bItem.norm.replace(ADDRESS_PREFIX_REGEX, "").trim()
                        matchInFacilityContinuation(cleaned) ?: cleaned
                    }
                    val isLatin = fullText.all { it.code < 128 }
                    allBlocks.add(AddressBlock(blockItems, fullText, isLatin))
                }
            } else {
                cur++
            }
        }

        if (allBlocks.isEmpty()) return ""

        val pref = context.preferredLang
        val chosenBlock = when {
            pref == "en" -> allBlocks.firstOrNull { it.isLatinOnly } ?: allBlocks.first()
            pref == "ja" || pref == "zh-CN" || pref == "zh-TW" -> allBlocks.firstOrNull { !it.isLatinOnly } ?: allBlocks.first()
            else -> allBlocks.first()
        }

        for (item in chosenBlock.lines) {
            context.recordSource("address", item.index)
        }

        // 消费所有被判定为地址块的行，防止落选的另一种语言地址遗留在其他字段或备注
        for (block in allBlocks) {
            for (item in block.lines) {
                context.markConsumed(item.index)
            }
        }

        return chosenBlock.text
            .replace(POSTAL_T_PREFIX_REGEX, "〒\$1")
            .replace(PARENS_REGEX, "")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
    }

    fun isAddressStartLine(line: String): Boolean {
        if (line.startsWith("〒") || JP_POSTAL_REGEX.containsMatchIn(line)) return true
        if (Regex("""^(?:住所|所在地|Address|地址)\s*[:：]?""", RegexOption.IGNORE_CASE).containsMatchIn(line)) return true
        if (PREFECTURES.any { line.startsWith(it) }) return true
        if (Regex("""(?:中国|北京市|上海市|天津市|重庆市|[^\s]{2,4}省|[^\s]{2,4}[市縣县]).*(?:[区區县縣路街段号號樓楼])""").containsMatchIn(line)) return true
        if (Regex("""^(?:台北市|新北市|桃園市|台中市|台南市|高雄市|基隆市|新竹市|嘉義市|臺北市|臺中市|臺南市|[^\s]{2,3}[縣市].*[區区鎮镇鄉乡路街段巷弄號号樓楼町村丁\d])""").containsMatchIn(line)) return true
        if (!CompanyExtractor.containsLegalEntityKeyword(line) &&
            Regex("""^(?:香港|九[龍龙]|新界|澳[門门]).*[號号路街道]""").containsMatchIn(line)
        ) return true
        if (Regex("""(?i)^\d+[-\d]*\s+[A-Za-z0-9.,\s-]+(?:Street|St\.|Suite|Ste\.|Avenue|Ave\.|Road|Rd\.|Boulevard|Blvd\.|Floor|Fl\.|-ku\b|Tokyo\b|Osaka\b|Japan\b|Marunouchi\b)""").containsMatchIn(line)) return true
        if (!CompanyExtractor.containsLegalEntityKeyword(line)) {
            if (Regex("""^\d+[-\d]*[A-Za-z]?\s+""").containsMatchIn(line)) {
                if (Regex("""(?i)\b(?:Drive|Lane|Way|Place|Plaza|Square|Court|Parkway|Highway|Level|Tower|Building|Unit)\b""").containsMatchIn(line)) return true
                if (Regex("""(?i)\b(?:Dr|Ln|Pl|Ct|Pkwy|Hwy)\.(?!\w)""").containsMatchIn(line)) return true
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
            if (IN_FACILITY_CONT_REGEX.matches(line)) return true
        }
        if (isStopLineForAddress(line)) return false
        if (isAddressStartLine(line)) return true
        if (Regex("""(?:\d+[层層樓楼室]|[A-Za-z0-9]+座)""").containsMatchIn(line)) return true
        if (line.any { it.isDigit() } && Regex("""(?:大厦|大廈|大樓|大楼|广场|廣場)$""").containsMatchIn(line)) return true
        if (Regex("""(?:ビル|タワー|マンション|ハイツ|コーポ|スクエア|プラザ|センター|ビルディング|号館|本館|別館|[0-9]+F|[0-9]+階|[0-9]+号室|[0-9]+丁目)""").containsMatchIn(line)) {
            if (!CompanyExtractor.containsLegalEntityKeyword(line) && !PhoneExtractor.hasExplicitPhoneOrFaxLabel(line)) return true
        }
        if (Regex("""^[A-Za-z\s.]+,\s*[A-Z]{2}\s+\d{5}(?:-\d{4})?(?:,\s*[A-Za-z][A-Za-z\s]*)?$""").matches(line)) return true
        if (Regex("""^[A-Za-z][A-Za-z\s.]*\s+\d{5,6}$""").matches(line)) return true
        if (Regex("""^[A-Za-z][A-Za-z\s.]*\s+[A-Z]{1,2}\d[A-Z\d]?\s*\d[A-Z]{2}(?:,\s*[A-Za-z][A-Za-z\s]*)?$""").matches(line)) return true
        if (Regex("""^[A-Za-z][A-Za-z\s.]*,\s*[A-Z]{2}\s+[A-Z]\d[A-Z]\s?\d[A-Z]\d(?:,\s*[A-Za-z][A-Za-z\s]*)?$""").matches(line)) return true
        return false
    }

    private fun isStopLineForAddress(line: String): Boolean {
        if (Regex("""(?i)\b(?:T\d{13}|登録番号|ISO\s*\d{4,5})\b""").containsMatchIn(line)) return true
        if (PhoneExtractor.hasExplicitPhoneOrFaxLabel(line)) return true
        if (PhoneExtractor.extractPhoneNumbersFromSegment(line).isNotEmpty()) return true
        if (ContactExtractor.hasEmailOrWebsite(line)) return true
        if (CompanyExtractor.containsLegalEntityKeyword(line)) return true
        return false
    }

    private fun matchInFacilityContinuation(line: String): String? {
        if (PhoneExtractor.hasExplicitPhoneOrFaxLabel(line) || ContactExtractor.hasEmailOrWebsite(line)) return null
        return IN_FACILITY_CONT_REGEX.matchEntire(line)?.groupValues?.get(1)?.trim()
    }
}
