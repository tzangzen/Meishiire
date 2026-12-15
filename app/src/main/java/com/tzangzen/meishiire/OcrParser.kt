package com.tzangzen.meishiire

import com.tzangzen.meishiire.parser.AddressExtractor
import com.tzangzen.meishiire.parser.CompanyExtractor
import com.tzangzen.meishiire.parser.ContactExtractor
import com.tzangzen.meishiire.parser.DeptTitleExtractor
import com.tzangzen.meishiire.parser.IndexedLine
import com.tzangzen.meishiire.parser.NameExtractor
import com.tzangzen.meishiire.parser.ParsingContext
import com.tzangzen.meishiire.parser.PhoneExtractor
import com.tzangzen.meishiire.parser.TextNormalizer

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

        // 1. 电话与传真 (PhoneExtractor)
        val phoneResult = PhoneExtractor.extract(context)
        // 2. 邮箱与网址 (ContactExtractor)
        val contactResult = ContactExtractor.extract(context)
        // 3. 地址 (AddressExtractor)
        val address = AddressExtractor.extract(context)
        // 4. 公司名 (CompanyExtractor)
        val company = CompanyExtractor.extract(context)
        // 5. 部署与头衔 (DeptTitleExtractor)
        val deptTitleResult = DeptTitleExtractor.extract(context)
        // 6. 姓名与读音 (NameExtractor)
        val nameResult = NameExtractor.extract(context, company)
        val fallbackCompany = company.ifEmpty { CompanyExtractor.fallback(context) }
        val (splitCompany, splitDepartment) =
            CompanyExtractor.splitDepartmentFromCompany(fallbackCompany, deptTitleResult.department, preferredLang)
        val (finalCompany, finalDepartment) =
            CompanyExtractor.backfillFromDepartment(context, splitCompany, splitDepartment)

        return context.buildResult(
            lastName = nameResult.lastName,
            firstName = nameResult.firstName,
            lastNameKana = nameResult.lastNameKana,
            firstNameKana = nameResult.firstNameKana,
            company = finalCompany,
            department = finalDepartment,
            title = deptTitleResult.titles.joinToString("\n"),
            phoneMain = phoneResult.phoneMain,
            phoneDirect = phoneResult.phoneDirect,
            phoneMobile = phoneResult.phoneMobile,
            fax = phoneResult.fax,
            email = contactResult.email,
            website = contactResult.website,
            address = address,
            nameConfidence = nameResult.nameConfidence
        )
    }
}
