package com.tzangzen.meishiire.parser

import com.tzangzen.meishiire.OcrResult
import org.json.JSONObject

data class Correction(
    val field: String,
    val type: String,
    val before: String,
    val after: String,
    val rule: String,
    val description: String
)

data class CorrectedCard(
    val ocrResult: OcrResult,
    val corrections: List<Correction>,
    val uncertainFields: Set<String>
)

object AiOutputCorrector {

    private fun normalizeForCrossCheck(text: String): String {
        val half = PhoneCorrector.toHalfWidthAscii(text)
        val sb = StringBuilder()
        for (ch in half) {
            if (ch.isLetterOrDigit()) {
                sb.append(ch.lowercaseChar())
            }
        }
        return sb.toString()
    }

    private fun countDiffChars(s1: String, s2: String): Int {
        if (s1.isEmpty() || s2.isEmpty()) return s1.length.coerceAtLeast(s2.length)
        if (s2.contains(s1)) return 0
        val s1Chars = s1.toSet()
        var diff = 0
        for (c in s1Chars) {
            if (!s2.contains(c)) diff++
        }
        return diff
    }

    fun correct(
        rawCard: OcrResult,
        ocrText: String,
        preferredLang: String = "ja",
        initialUncertainFields: Set<String> = emptySet()
    ): CorrectedCard {
        val corrections = mutableListOf<Correction>()
        val uncertainFields = initialUncertainFields.toMutableSet()

        // 1. General cleanup
        var lastName = AddressCorrector.cleanText(rawCard.lastName)
        var firstName = AddressCorrector.cleanText(rawCard.firstName)
        var lastNameKana = AddressCorrector.cleanText(rawCard.lastNameKana)
        var firstNameKana = AddressCorrector.cleanText(rawCard.firstNameKana)
        var company = AddressCorrector.cleanText(rawCard.company)
        var department = AddressCorrector.cleanText(rawCard.department)
        var titles = rawCard.title.split("\n").map { AddressCorrector.cleanText(it) }.filter { it.isNotEmpty() }
        var phoneMain = PhoneCorrector.toHalfWidthAscii(rawCard.phoneMain).trim()
        var phoneDirect = PhoneCorrector.toHalfWidthAscii(rawCard.phoneDirect).trim()
        var phoneMobile = PhoneCorrector.toHalfWidthAscii(rawCard.phoneMobile).trim()
        var fax = PhoneCorrector.toHalfWidthAscii(rawCard.fax).trim()
        var email = PhoneCorrector.toHalfWidthAscii(rawCard.email).trim()
        var website = PhoneCorrector.toHalfWidthAscii(rawCard.website).trim()
        var address = AddressCorrector.cleanText(rawCard.address)
        address = AddressCorrector.chomeToHyphen(address)
        address = PrefectureCompleter.complete(address, ocrText)
        address = ZipAddressCorrector.correct(address, ocrText)
        var nameConfidence = rawCard.nameConfidence

        val g = NameGuard.guardName(lastName, firstName, ocrText)
        lastName = g.first
        firstName = g.second
        company = NameGuard.guardCompany(company)
        department = DepartmentGuard.guard(department)
        department = DepartmentGuard.extend(department, ocrText)
        titles = TitleGuard.guard(titles, department, ocrText)

        // 2. Name and reading correction
        val nameRes = NameCorrector.correct(
            lastName = lastName,
            firstName = firstName,
            lastNameKana = lastNameKana,
            firstNameKana = firstNameKana,
            nameConfidence = nameConfidence,
            preferredLang = preferredLang,
            ocrText = ocrText,
            titles = titles
        )
        if (nameRes.lastName != lastName || nameRes.firstName != firstName) {
            corrections.add(Correction("name", "拆分/清洗", "$lastName $firstName".trim(), "${nameRes.lastName} ${nameRes.firstName}".trim(), "3.0", "姓名清洗与拆分"))
            lastName = nameRes.lastName
            firstName = nameRes.firstName
        }
        lastNameKana = nameRes.lastNameKana
        firstNameKana = nameRes.firstNameKana
        nameConfidence = nameRes.nameConfidence
        if (nameRes.isUncertain) uncertainFields.add("name")
        val mutableTitles = titles.toMutableList()
        for (t in nameRes.titleAppends) {
            if (!mutableTitles.contains(t)) mutableTitles.add(t)
        }
        titles = mutableTitles

        // 3. Company, department, and title correction
        val compRes = CompanyTitleCorrector.correct(
            rawCompany = company,
            rawDepartment = department,
            rawTitles = titles
        )
        company = compRes.company
        department = compRes.department
        titles = compRes.titles
        uncertainFields.addAll(compRes.uncertainFields)

        // 4. Phone and fax correction
        val phoneRes = PhoneCorrector.correctGroup(
            rawMain = phoneMain,
            rawDirect = phoneDirect,
            rawMobile = phoneMobile,
            rawFax = fax,
            ocrText = ocrText
        )
        phoneMain = phoneRes.phoneMain
        phoneDirect = phoneRes.phoneDirect
        phoneMobile = phoneRes.phoneMobile
        fax = phoneRes.fax
        uncertainFields.addAll(phoneRes.uncertainFields)

        // 5. Email correction
        val emailRes = EmailCorrector.correct(email)
        email = emailRes.email
        if (emailRes.websiteCandidate.isNotEmpty() && website.isEmpty()) {
            website = emailRes.websiteCandidate
        }
        if (emailRes.isUncertain) uncertainFields.add("email")

        // 6. Website correction
        val urlRes = UrlCorrector.correct(website)
        website = urlRes.website
        if (urlRes.emailCandidate.isNotEmpty() && email.isEmpty()) {
            email = urlRes.emailCandidate
        }
        if (urlRes.isUncertain) uncertainFields.add("website")

        // 7. Address correction
        val addrRes = AddressCorrector.correct(address)
        address = addrRes.address
        uncertainFields.addAll(addrRes.uncertainFields)

        // 8. Cross-field correction (8.1)
        val crossRes = CrossFieldCorrector.correct(
            CrossFieldInput(
                lastName = lastName,
                firstName = firstName,
                company = company,
                department = department,
                titles = titles,
                email = email,
                website = website,
                phoneMain = phoneMain,
                phoneMobile = phoneMobile,
                fax = fax,
                address = address
            )
        )
        lastName = crossRes.lastName
        firstName = crossRes.firstName
        company = crossRes.company
        department = crossRes.department
        titles = crossRes.titles
        email = crossRes.email
        website = crossRes.website
        phoneMain = crossRes.phoneMain
        phoneMobile = crossRes.phoneMobile
        fax = crossRes.fax
        address = crossRes.address
        uncertainFields.addAll(crossRes.uncertainFields)

        // 8.5 Address truncation/zip repair and department/title post-processing
        address = AddressCorrector.repair(address, ocrText)
        val deptRepair = DepartmentGuard.repair(department, titles, ocrText)
        department = deptRepair.first
        titles = deptRepair.second

        // 9. Cross-check against OCR (8.2: flag only, never delete values)
        val normOcr = normalizeForCrossCheck(ocrText)
        if (normOcr.isNotEmpty()) {
            fun checkField(fName: String, value: String) {
                if (value.isNotEmpty()) {
                    val normVal = normalizeForCrossCheck(value)
                    if (normVal.isNotEmpty() && !normOcr.contains(normVal)) {
                        uncertainFields.add(fName)
                    }
                }
            }
            checkField("phoneMain", phoneMain)
            checkField("phoneDirect", phoneDirect)
            checkField("phoneMobile", phoneMobile)
            checkField("fax", fax)
            checkField("email", email)
            checkField("website", website)

            val cleanOcr = ocrText.replace(Regex("""\s+"""), "")
            val cleanName = "$lastName$firstName".replace(Regex("""\s+"""), "")
            if (cleanName.isNotEmpty() && countDiffChars(cleanName, cleanOcr) > 1) {
                nameConfidence = "low"
                uncertainFields.add("name")
            }
            val cleanComp = company.replace(Regex("""\s+"""), "")
            if (cleanComp.isNotEmpty() && countDiffChars(cleanComp, cleanOcr) > 2) {
                uncertainFields.add("company")
            }
        }

        val finalResult = KatakanaMisreadFix.fix(
            OcrResult(
                company = company,
                department = department,
                title = titles.joinToString("\n"),
                lastName = lastName,
                firstName = firstName,
                lastNameKana = lastNameKana,
                firstNameKana = firstNameKana,
                phoneMain = phoneMain,
                phoneDirect = phoneDirect,
                phoneMobile = phoneMobile,
                fax = fax,
                email = email,
                website = website,
                address = address,
                extraNotes = "", // Rule 13 / doc 5: notes must remain empty
                nameConfidence = nameConfidence
            )
        )

        return CorrectedCard(
            ocrResult = finalResult,
            corrections = corrections,
            uncertainFields = uncertainFields
        )
    }

    fun parseAndCorrectJson(
        jsonStr: String,
        ocrText: String,
        preferredLang: String = "ja"
    ): com.tzangzen.meishiire.AiDirectImageParser.DirectParsedResult? {
        return try {
            val root = JSONObject(jsonStr)

            fun optStr(key: String): String {
                if (!root.has(key) || root.isNull(key)) return ""
                return root.optString(key, "").trim()
            }

            fun optStrOrFirst(key: String): String {
                if (!root.has(key) || root.isNull(key)) return ""
                val arr = root.optJSONArray(key)
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        if (arr.isNull(i)) continue
                        val item = arr.optString(i, "").trim()
                        if (item.isNotEmpty()) return item
                    }
                    return ""
                }
                return root.optString(key, "").trim()
            }

            val titlesList = mutableListOf<String>()
            val titlesArr = root.optJSONArray("titles")
            if (titlesArr != null) {
                for (i in 0 until titlesArr.length()) {
                    val item = titlesArr.optString(i, "").trim()
                    if (item.isNotEmpty()) titlesList.add(item)
                }
            }

            val declaredUncertain = mutableSetOf<String>()
            val uncertainArr = root.optJSONArray("uncertainFields")
            if (uncertainArr != null) {
                for (i in 0 until uncertainArr.length()) {
                    val f = uncertainArr.optString(i, "").trim()
                    if (f.isNotEmpty()) declaredUncertain.add(f)
                }
            }

            val nameConf = if (root.optString("nameConfidence", "high").lowercase() == "low") "low" else "high"

            val rawCard = OcrResult(
                company = optStr("company"),
                department = optStr("department"),
                title = titlesList.joinToString("\n"),
                lastName = optStr("lastName"),
                firstName = optStr("firstName"),
                lastNameKana = if (preferredLang == "ja") optStr("lastNameKana") else "",
                firstNameKana = if (preferredLang == "ja") optStr("firstNameKana") else "",
                phoneMain = optStr("phoneMain"),
                phoneDirect = optStr("phoneDirect"),
                phoneMobile = optStr("phoneMobile"),
                fax = optStr("fax"),
                email = optStrOrFirst("email"),
                website = optStrOrFirst("website"),
                address = optStr("address"),
                extraNotes = "",
                nameConfidence = nameConf
            )

            val corrected = correct(
                rawCard = rawCard,
                ocrText = ocrText,
                preferredLang = preferredLang,
                initialUncertainFields = declaredUncertain
            )

            com.tzangzen.meishiire.AiDirectImageParser.DirectParsedResult(
                ocrResult = corrected.ocrResult,
                uncertainFields = corrected.uncertainFields,
                rawJson = jsonStr
            )
        } catch (_: Exception) {
            null
        }
    }
}
