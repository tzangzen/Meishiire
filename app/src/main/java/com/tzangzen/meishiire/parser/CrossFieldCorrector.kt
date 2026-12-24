package com.tzangzen.meishiire.parser

data class CrossFieldInput(
    val lastName: String,
    val firstName: String,
    val company: String,
    val department: String,
    val titles: List<String>,
    val email: String,
    val website: String,
    val phoneMain: String,
    val phoneMobile: String,
    val fax: String,
    val address: String
)

data class CrossFieldResult(
    val lastName: String,
    val firstName: String,
    val company: String,
    val department: String,
    val titles: List<String>,
    val email: String,
    val website: String,
    val phoneMain: String,
    val phoneMobile: String,
    val fax: String,
    val address: String,
    val isUncertain: Boolean = false,
    val uncertainFields: Set<String> = emptySet()
)

object CrossFieldCorrector {

    fun correct(input: CrossFieldInput): CrossFieldResult {
        var lName = input.lastName
        var fName = input.firstName
        var comp = input.company
        var dept = input.department
        var titles = input.titles.toMutableList()
        var email = input.email
        var web = input.website
        var pMain = input.phoneMain
        var pMob = input.phoneMobile
        var fax = input.fax
        var addr = input.address
        val uncertain = mutableSetOf<String>()

        // 8.1.1 Name/company overlap (3.1.4)
        val fullName = "$lName$fName".trim()
        if (comp.length >= 2 && fullName.length >= 2) {
            if (fullName.contains(comp)) {
                lName = lName.replace(comp, "").trim()
                fName = fName.replace(comp, "").trim()
                uncertain.add("name")
            } else if (comp.contains(fullName)) {
                // Mark uncertain when name is a substring of company
                uncertain.add("name")
            }
        }

        // 8.1.2 Company/department/title correction (4.1.3 & 4.2.4)
        val ctRes = CompanyTitleCorrector.correct(comp, dept, titles)
        comp = ctRes.company
        dept = ctRes.department
        titles = ctRes.titles.toMutableList()
        uncertain.addAll(ctRes.uncertainFields)

        // 8.1.5 Swap email/website placed in wrong field (6.2.6)
        if (web.contains("@") && !web.contains("://")) {
            val mailRes = EmailCorrector.correct(web)
            if (mailRes.email.isNotEmpty()) {
                if (email.isEmpty()) email = mailRes.email
                web = ""
            }
        }
        if (email.isNotEmpty() && !email.contains("@")) {
            val emRes = EmailCorrector.correct(email)
            if (emRes.websiteCandidate.isNotEmpty() && web.isEmpty()) {
                web = emRes.websiteCandidate
                email = ""
            }
        }

        // 8.1.6 Phone field contains "@" or "://"
        val checkPhone = { p: String, field: String ->
            if (p.contains("@") || p.contains("://")) {
                uncertain.add(field)
                ""
            } else p
        }
        pMain = checkPhone(pMain, "phoneMain")
        pMob = checkPhone(pMob, "phoneMobile")
        fax = checkPhone(fax, "fax")

        // 8.1.7 Address truncation (7.1.2)
        val addrRes = AddressCorrector.correct(addr)
        addr = addrRes.address
        uncertain.addAll(addrRes.uncertainFields)

        return CrossFieldResult(
            lastName = lName,
            firstName = fName,
            company = comp,
            department = dept,
            titles = titles,
            email = email,
            website = web,
            phoneMain = pMain,
            phoneMobile = pMob,
            fax = fax,
            address = addr,
            isUncertain = uncertain.isNotEmpty(),
            uncertainFields = uncertain
        )
    }
}
