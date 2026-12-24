package com.tzangzen.meishiire.parser

import com.tzangzen.meishiire.OcrResult

data class IndexedLine(
    val index: Int,
    val raw: String,
    val norm: String,
    val height: Int,
    val left: Int = 0,
    val top: Int = 0,
    val right: Int = 0,
    val bottom: Int = 0,
    val charBoxes: List<com.tzangzen.meishiire.CharBox>? = null
)

class ParsingContext(
    val allLines: List<IndexedLine>,
    val preferredLang: String = "ja"
) {
    private val consumed = mutableSetOf<Int>()
    private val sourceMap = mutableMapOf<String, MutableList<Int>>()

    companion object {
        // Full names of all 47 Japanese prefectures (excludes standalone 都/道/府/県)
        private val JA_PREFECTURES = setOf(
            "東京都", "北海道", "京都府", "大阪府",
            "青森県", "岩手県", "宮城県", "秋田県", "山形県", "福島県",
            "茨城県", "栃木県", "群馬県", "埼玉県", "千葉県", "神奈川県",
            "新潟県", "富山県", "石川県", "福井県", "山梨県", "長野県",
            "岐阜県", "静岡県", "愛知県", "三重県", "滋賀県", "兵庫県",
            "奈良県", "和歌山県", "鳥取県", "島根県", "岡山県", "広島県",
            "山口県", "徳島県", "香川県", "愛媛県", "高知県", "福岡県",
            "佐賀県", "長崎県", "熊本県", "大分県", "宮崎県", "鹿児島県", "沖縄県"
        )

        // Japanese-only kokuji and shinjitai (must not include shared Chinese Han chars)
        private const val JA_EXCLUSIVE_KANJI = "辻峠畑畠笹栃働枠込駅売図広渋沢浜転桜麿匂雫"

        // Japanese-exclusive org/address keywords (excludes shared words like 営業所/支店/事業所)
        private val JA_EXCLUSIVE_KEYWORDS = listOf(
            "株式会社", "有限会社", "合同会社",
            "丁目", "番地", "号室", "〒"
        )
    }

    val hasKanaOnCard: Boolean = allLines.any { l ->
        l.norm.any { TextNormalizer.isHiragana(it) || TextNormalizer.isKatakana(it) }
    }

    val hasJapaneseKanjiOrKeyword: Boolean = allLines.any { l ->
        val text = l.norm
        val hasJaKanji = text.any { c -> c in JA_EXCLUSIVE_KANJI }
        val hasPrefecture = JA_PREFECTURES.any { pref -> text.contains(pref) }
        val hasJaExclusiveWord = JA_EXCLUSIVE_KEYWORDS.any { kw -> text.contains(kw) }
        hasJaKanji || hasPrefecture || hasJaExclusiveWord
    }

    val isChineseContext: Boolean = if (hasKanaOnCard || hasJapaneseKanjiOrKeyword) {
        preferredLang == "zh-CN" || preferredLang == "zh-TW"
    } else {
        (preferredLang == "zh-CN" || preferredLang == "zh-TW") ||
            allLines.any { l ->
                val text = l.norm
                text.contains("+86") || text.contains("+886") ||
                    text.contains("有限公司") || text.contains("有限责任公司") ||
                    text.contains("街道") || text.contains("大厦") || text.contains("广场") ||
                    text.contains("胡同") || text.contains("电话：") || text.contains("手机：") ||
                    text.contains("成都市") || Regex("""[\u4e00-\u9fa5]+路""").containsMatchIn(text)
            }
    }

    /** Remaining text for name after a leading/trailing title is extracted (line index -> text). */
    val nameRemainder = mutableMapOf<Int, String>()
    /** Line indices where name precedes title; nameView shifts right bound left instead of left bound right. */
    val nameRemainderAtStart = mutableSetOf<Int>()
    /** 公司行尾被截掉的営業点文字（如「中国支店」），供拆分部门时按 PT17T 前逻辑复用。 */
    var companyOfficeTail: String = ""

    /** Line view for name extraction: trims the consumed side proportionally by char count when a remainder exists. */
    fun nameView(l: IndexedLine): IndexedLine {
        val rest = nameRemainder[l.index] ?: return l
        val total = l.norm.replace(" ", "").length.coerceAtLeast(1)
        val cut = (total - rest.replace(" ", "").length).coerceAtLeast(0)
        return if (l.index in nameRemainderAtStart) {
            l.copy(norm = rest, right = l.right - (l.right - l.left) * cut / total, charBoxes = null)
        } else {
            l.copy(norm = rest, left = l.left + (l.right - l.left) * cut / total, charBoxes = null)
        }
    }

    fun isConsumed(index: Int): Boolean = index in consumed

    fun markConsumed(index: Int) {
        consumed.add(index)
    }

    fun recordSource(field: String, index: Int) {
        sourceMap.getOrPut(field) { mutableListOf() }.apply {
            if (!contains(index)) add(index)
        }
    }

    fun moveSource(from: String, to: String) {
        val indices = sourceMap.remove(from) ?: return
        indices.forEach { recordSource(to, it) }
    }

    /** Source lines for a field (sorted by line index ascending). */
    fun sourceLineItems(field: String): List<IndexedLine> =
        (sourceMap[field] ?: emptyList<Int>()).sorted().mapNotNull { i -> allLines.firstOrNull { it.index == i } }

    /** Move a single line index from one field to another. */
    fun moveSourceIndex(from: String, to: String, index: Int) {
        sourceMap[from]?.let { list ->
            list.remove(index)
            if (list.isEmpty()) sourceMap.remove(from)
        }
        recordSource(to, index)
    }

    fun getUnconsumedLines(): List<IndexedLine> = allLines.filter { it.index !in consumed }

    fun buildResult(
        lastName: String = "",
        firstName: String = "",
        lastNameKana: String = "",
        firstNameKana: String = "",
        company: String = "",
        department: String = "",
        title: String = "",
        phoneMain: String = "",
        phoneDirect: String = "",
        phoneMobile: String = "",
        fax: String = "",
        email: String = "",
        website: String = "",
        address: String = "",
        nameConfidence: String = "low"
    ): OcrResult {
        return OcrResult(
            lastName = lastName,
            firstName = firstName,
            lastNameKana = lastNameKana,
            firstNameKana = firstNameKana,
            company = company,
            department = department,
            title = title,
            phoneMain = phoneMain,
            phoneDirect = phoneDirect,
            phoneMobile = phoneMobile,
            fax = fax,
            email = email,
            website = website,
            address = address,
            extraNotes = "",
            sourceLines = sourceMap.mapValues { it.value.toList() },
            nameConfidence = nameConfidence
        )
    }
}
