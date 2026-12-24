package com.tzangzen.meishiire.parser

// Local AI often omits prefectures; complete them from the Japan Post 3-digit postal prefix table
object PrefectureCompleter {

    private const val TABLE = "001-007=北海道;010-019=秋田県;020-029=岩手県;030-031=青森県;033-039=青森県;040-099=北海道;100-108=東京都;110-116=東京都;120-121=東京都;123-125=東京都;130-136=東京都;140-146=東京都;150-158=東京都;160-171=東京都;173-198=東京都;201-208=東京都;210-216=神奈川県;220-227=神奈川県;230-259=神奈川県;260-267=千葉県;270-279=千葉県;282-290=千葉県;292-299=千葉県;300-319=茨城県;320-329=栃木県;330-369=埼玉県;370-379=群馬県;380-399=長野県;400-409=山梨県;410-422=静岡県;424-428=静岡県;430-439=静岡県;440-468=愛知県;470-497=愛知県;500-509=岐阜県;510-519=三重県;520-529=滋賀県;530-547=大阪府;549-587=大阪府;589-599=大阪府;600-607=京都府;610-617=京都府;619-627=京都府;629=京都府;630-639=奈良県;640-649=和歌山県;650-679=兵庫県;680-683=鳥取県;685=島根県;689=鳥取県;690-699=島根県;700-719=岡山県;720-723=広島県;725-739=広島県;740-747=山口県;749-759=山口県;760-769=香川県;770-779=徳島県;780-789=高知県;790-799=愛媛県;800-810=福岡県;812-816=福岡県;817=長崎県;818-839=福岡県;840-847=佐賀県;849=佐賀県;850-859=長崎県;860-869=熊本県;870=大分県;872-879=大分県;880-889=宮崎県;890-899=鹿児島県;900-907=沖縄県;910-919=福井県;920-929=石川県;930-939=富山県;940-959=新潟県;960-976=福島県;979=福島県;980-989=宮城県;990-999=山形県"

    private val ADDR_ZIP_REGEX = Regex("""^(〒?\s*)(\d{3})[-－ー]?(\d{4})(\s*)""")
    private val OCR_ZIP_REGEX = Regex("""〒?\s*(\d{3})[-－ー](\d{4})""")
    private val PREF_PREFIX_REGEX = Regex("""^(?:北海道|東京都|京都府|大阪府|[^\d\s〒]{2,3}県)""")

    private val prefixTable: Array<String?> = Array<String?>(1000) { null }.apply {
        for (entry in TABLE.split(';')) {
            val eq = entry.indexOf('=')
            if (eq <= 0) continue
            val rangePart = entry.substring(0, eq)
            val pref = entry.substring(eq + 1)
            val dash = rangePart.indexOf('-')
            if (dash < 0) {
                this[rangePart.toInt()] = pref
            } else {
                val start = rangePart.substring(0, dash).toInt()
                val end = rangePart.substring(dash + 1).toInt()
                for (i in start..end) this[i] = pref
            }
        }
    }

    internal fun prefectureForPrefix(prefix3: Int): String? = prefixTable.getOrNull(prefix3)

    fun complete(address: String, ocrText: String): String {
        if (address.isBlank()) return address

        val addrMatch = ADDR_ZIP_REGEX.find(address)
        val prefix3: Int
        val head: String
        val rest: String
        if (addrMatch != null) {
            prefix3 = addrMatch.groupValues[2].toInt()
            head = addrMatch.value
            rest = address.substring(addrMatch.range.last + 1)
        } else {
            val ocrMatch = OCR_ZIP_REGEX.find(ocrText) ?: return address
            prefix3 = ocrMatch.groupValues[1].toInt()
            head = ""
            rest = address
        }

        if (rest.isEmpty() || PREF_PREFIX_REGEX.containsMatchIn(rest)) return address
        if (Character.UnicodeScript.of(rest.codePointAt(0)) != Character.UnicodeScript.HAN) return address

        val pref = prefixTable.getOrNull(prefix3) ?: return address
        return head + pref + rest
    }
}
