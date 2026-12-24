package com.tzangzen.meishiire

import com.tzangzen.meishiire.parser.AddressCorrector
import com.tzangzen.meishiire.parser.AddressExtractor
import com.tzangzen.meishiire.parser.CompanyExtractor
import com.tzangzen.meishiire.parser.ContactExtractor
import com.tzangzen.meishiire.parser.DeptTitleExtractor
import com.tzangzen.meishiire.parser.EmailDomainRepair
import com.tzangzen.meishiire.parser.IndexedLine
import com.tzangzen.meishiire.parser.KatakanaMisreadFix
import com.tzangzen.meishiire.parser.NameExtractor
import com.tzangzen.meishiire.parser.ParsingContext
import com.tzangzen.meishiire.parser.PhoneExtractor
import com.tzangzen.meishiire.parser.TextNormalizer
import com.tzangzen.meishiire.parser.TitleGuard

data class CharBox(
    val char: Char,
    val left: Int,
    val right: Int,
    val top: Int = 0,
    val bottom: Int = 0
)

data class OcrLine(
    val text: String,
    val left: Int = 0,
    val top: Int = 0,
    val right: Int = 0,
    val bottom: Int = 0,
    val charBoxes: List<CharBox>? = null
) {
    val height: Int get() = (bottom - top).coerceAtLeast(0)
}

data class OcrResult(
    val lastName: String = "",
    val firstName: String = "",
    val lastNameKana: String = "",
    val firstNameKana: String = "",
    val company: String = "",
    val department: String = "",
    val title: String = "",
    val phoneMain: String = "",
    val phoneDirect: String = "",
    val phoneMobile: String = "",
    val fax: String = "",
    val email: String = "",
    val website: String = "",
    val address: String = "",
    val extraNotes: String = "",
    val sourceLines: Map<String, List<Int>> = emptyMap(),
    val nameConfidence: String = "low"
)

object OcrParser {

    private val JIMUSHO_REGEX = Regex("""^\S{2,}事務所$""")

    // Common OCR non-word misreads (バ/パ, ボ/ポ, ソ/ン, ブ/プ, etc.) and stray chars; company/department only
    private val OCR_WORD_FIXES = listOf(
        "コーボレーション" to "コーポレーション", "コーボレート" to "コーポレート",
        "バワートレ" to "パワートレ", "バワトレ" to "パワトレ", "バワーエレ" to "パワーエレ", "バワエレ" to "パワエレ",
        "サボート" to "サポート", "バートナー" to "パートナー", "カンバニー" to "カンパニー",
        "ゾフト" to "ソフト", "ブロジェクト" to "プロジェクト", "プロック" to "ブロック", "ロポティクス" to "ロボティクス",
        "ジャバン" to "ジャパン", "バシフィック" to "パシフィック", "オベレーション" to "オペレーション",
        "営葉" to "営業", "事葉" to "事業", "ンリューション" to "ソリューション", "工ネルギ" to "エネルギ", "工ンジニア" to "エンジニア"
    )
    private val OCR_STRAY_BEFORE_BU = Regex("(?<=[術括])[^\\s部本第0-9一二三四五六七八九十]部")

    private fun fixOcrWords(text: String, department: Boolean): String {
        var s = text
        for ((a, b) in OCR_WORD_FIXES) s = s.replace(a, b)
        s = KatakanaMisreadFix.fixGroove(s)
        if (department) s = OCR_STRAY_BEFORE_BU.replace(s, "部")
        return s
    }

    // Municipal cards: empty company, line starts with "X県/X市" followed by 局・部・課 etc. (no digits/address) -> use that municipality as company
    private val MUNICIPALITY_REGEX = Regex("""^([一-龥]{1,4}[県市])(?![区郡町村])(?=[^0-9\d]*(?:局|部|課|室|事務所)\S*$)""")

    private fun municipalityCompany(indexed: List<IndexedLine>): String =
        indexed.firstNotNullOfOrNull { MUNICIPALITY_REGEX.find(it.norm.trim())?.groupValues?.get(1) } ?: ""

    private fun jvProjectLine(indexed: List<IndexedLine>): String {
        val jv = indexed.indexOfFirst { it.norm.trim().endsWith("共同企業体") }
        if (jv < 0) return ""
        return listOfNotNull(indexed.getOrNull(jv - 1), indexed.getOrNull(jv + 1))
            .map { it.norm.trim() }
            .firstOrNull { it.endsWith("工事") || it.endsWith("工区") } ?: ""
    }

    private fun unifyJaMiddleDots(text: String, preferredLang: String): String =
        if (preferredLang == "ja") text.replace('\u00B7', '\u30FB').replace('\u2022', '\u30FB') else text

    fun parse(rawText: String, preferredLang: String = "ja"): OcrResult {
        val rawLines = rawText.lines()
        val ocrLines = rawLines.map { OcrLine(text = it) }
        return parse(ocrLines, preferredLang)
    }

    fun parse(lines: List<OcrLine>, preferredLang: String = "ja"): OcrResult {
        val indexed = mutableListOf<IndexedLine>()
        for ((idx, line) in lines.withIndex()) {
            val norm = TextNormalizer.normalize(line.text)
            if (norm.isNotBlank() && !TextNormalizer.isNoiseLine(norm)) {
                indexed.add(
                    IndexedLine(
                        index = idx,
                        raw = line.text.trim(),
                        norm = norm,
                        height = line.height,
                        left = line.left,
                        top = line.top,
                        right = line.right,
                        bottom = line.bottom,
                        charBoxes = line.charBoxes
                    )
                )
            }
        }

        if (indexed.isEmpty()) return OcrResult()

        val context = ParsingContext(indexed, preferredLang)

        // 1. Phone and fax (PhoneExtractor)
        val phoneResult = PhoneExtractor.extract(context)
        // 2. Email and website (ContactExtractor)
        val contactResult = ContactExtractor.extract(context)
        // 3. Address (AddressExtractor)
        val address = com.tzangzen.meishiire.parser.ZipAddressCorrector.correct(
            AddressExtractor.cleanTail(AddressExtractor.extract(context))
        )
        // 4. Company name (CompanyExtractor)
        val company = CompanyExtractor.extract(context)
        // 5. Department and title (DeptTitleExtractor)
        val deptTitleResult = DeptTitleExtractor.extract(context)
        // 6. Name and reading (NameExtractor)
        val nameResult = NameExtractor.extract(context, company)
        var dep0 = deptTitleResult.department
        var comp0 = company
        if (preferredLang == "ja" && company.isEmpty()) {
            val org = context.sourceLineItems("department")
                .filter { it.norm.matches(JIMUSHO_REGEX) && !it.norm.contains("工事") }
            if (org.size == 1 && org[0].height >= indexed.maxOf { it.height } * 0.5) {
                comp0 = org[0].norm
                dep0 = dep0.replace(org[0].norm, "").trim()
                context.moveSourceIndex("department", "company", org[0].index)
            }
        }
        if (preferredLang == "ja" && comp0.isEmpty()) comp0 = municipalityCompany(indexed)
        val fallbackCompany = comp0.ifEmpty { CompanyExtractor.fallback(context) }
        val (splitCompany, splitDepartment) =
            CompanyExtractor.splitDepartmentFromCompany(fallbackCompany, dep0, preferredLang)
        // PT55T: 公司行尾被截掉的営業点文字按 PT17T 前同一规则补回部门，保留公司截尾收益
        val mergedDepartment = if (preferredLang == "ja" && context.companyOfficeTail.isNotEmpty()) {
            val withTail = CompanyExtractor.splitDepartmentFromCompany(
                "$fallbackCompany ${context.companyOfficeTail}",
                dep0,
                preferredLang
            ).second
            if (withTail != dep0) withTail else splitDepartment
        } else {
            splitDepartment
        }
        val (finalCompany, backfilledDepartment) =
            CompanyExtractor.backfillFromDepartment(context, splitCompany, mergedDepartment)
        // PT73T: 共同企業体的工事名行不属公司名；部门为空时取紧邻的工事名行
        val finalDepartment = backfilledDepartment.ifEmpty {
            if (preferredLang == "ja") jvProjectLine(indexed) else ""
        }

        return context.buildResult(
            lastName = nameResult.lastName,
            firstName = nameResult.firstName,
            lastNameKana = nameResult.lastNameKana,
            firstNameKana = nameResult.firstNameKana,
            company = unifyJaMiddleDots(if (preferredLang == "ja") fixOcrWords(finalCompany, false) else finalCompany, preferredLang),
            department = unifyJaMiddleDots(if (preferredLang == "ja") fixOcrWords(finalDepartment, true) else finalDepartment, preferredLang),
            title = TitleGuard.stripQualTail(unifyJaMiddleDots(deptTitleResult.titles.joinToString("\n"), preferredLang)),
            phoneMain = phoneResult.phoneMain,
            phoneDirect = phoneResult.phoneDirect,
            phoneMobile = phoneResult.phoneMobile,
            fax = phoneResult.fax,
            email = EmailDomainRepair.repair(contactResult.email, contactResult.website, indexed.map { it.norm }),
            website = contactResult.website,
            address = unifyJaMiddleDots(address, preferredLang).let {
                if (preferredLang == "ja") AddressCorrector.kanjiChomeToArabic(it) else it
            },
            nameConfidence = nameResult.nameConfidence
        )
    }
}
