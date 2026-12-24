package com.tzangzen.meishiire

import android.content.Context

data class DuplicateCheckResult(
    val matchedCard: Meishi,
    val score: Int,
    val reasons: List<String>
)

object MeishiDuplicateDetector {

    private const val THRESHOLD_SCORE = 60

    private val COMPANY_SUFFIX_LIST = listOf(
        "株式会社", "有限会社", "合同会社", "合資会社", "合名会社", "一般社団法人", "公益社団法人",
        "一般財団法人", "公益財団法人", "特定非営利活動法人", "NPO法人", "学校法人", "医療法人",
        "社会福祉法人", "相互会社", "Co., Ltd.", "Inc.", "Corp.", "LLC"
    )

    fun normalizePhone(phone: String): String {
        var p = phone.replace(Regex("[^0-9+]"), "")
        if (p.startsWith("+81")) {
            p = "0" + p.removePrefix("+81")
        } else if (p.startsWith("0081")) {
            p = "0" + p.removePrefix("0081")
        }
        return p.replace("+", "")
    }

    fun normalizeEmail(email: String): String {
        return email.trim().lowercase().replace(" ", "")
    }

    fun normalizeCompany(company: String): String {
        var clean = company.replace(" ", "").replace(" ", "")
        for (suffix in COMPANY_SUFFIX_LIST) {
            clean = clean.replace(suffix, "")
        }
        return clean.trim().lowercase()
    }

    fun normalizeName(lastName: String, firstName: String): String {
        return (lastName + firstName).replace(" ", "").replace(" ", "").lowercase()
    }

    /**
     * Check a single card for duplicates among existing database cards.
     * @param target Card to be saved
     * @param existingCards All existing cards in the database
     * @param excludeId Card ID to exclude (when editing an existing card)
     */
    fun findTopDuplicate(
        context: Context,
        target: Meishi,
        existingCards: List<Meishi>,
        excludeId: Long = -1L
    ): DuplicateCheckResult? {
        val targetName = normalizeName(target.lastName, target.firstName)
        val targetCompany = normalizeCompany(target.company)
        val targetEmail = normalizeEmail(target.email)
        val targetMainPhone = normalizePhone(target.phoneMain)
        val targetPersonalPhones = listOf(
            normalizePhone(target.phoneMobile),
            normalizePhone(target.phoneDirect)
        ).filter { it.isNotBlank() }

        var highestScore = 0
        var bestMatch: Meishi? = null
        var bestReasons = listOf<String>()

        for (card in existingCards) {
            if (excludeId != -1L && card.id == excludeId) continue

            var currentScore = 0
            val reasons = mutableListOf<String>()

            // 1. Exact email match (45 pts)
            val cardEmail = normalizeEmail(card.email)
            if (targetEmail.isNotBlank() && cardEmail.isNotBlank() && targetEmail == cardEmail) {
                currentScore += 45
                reasons.add(context.getString(R.string.dup_reason_email))
            }

            // 2. Personal phone (mobile/direct) match (40 pts)
            val cardPersonalPhones = listOf(
                normalizePhone(card.phoneMobile),
                normalizePhone(card.phoneDirect)
            ).filter { it.isNotBlank() }
            val hasPersonalPhoneMatch = targetPersonalPhones.any { tp -> cardPersonalPhones.contains(tp) }
            if (hasPersonalPhoneMatch) {
                currentScore += 40
                reasons.add(context.getString(R.string.dup_reason_personal_phone))
            }

            // 3. Exact full name match (30 pts)
            val cardName = normalizeName(card.lastName, card.firstName)
            if (targetName.isNotBlank() && cardName.isNotBlank() && targetName == cardName) {
                currentScore += 30
                reasons.add(context.getString(R.string.dup_reason_name))
            }

            // 4. Core company name match (20 pts)
            val cardCompany = normalizeCompany(card.company)
            if (targetCompany.isNotBlank() && cardCompany.isNotBlank() && targetCompany == cardCompany) {
                currentScore += 20
                reasons.add(context.getString(R.string.dup_reason_company))
            }

            // 5. Main/office phone match (15 pts)
            val cardMainPhone = normalizePhone(card.phoneMain)
            if (targetMainPhone.isNotBlank() && cardMainPhone.isNotBlank() && targetMainPhone == cardMainPhone) {
                currentScore += 15
                reasons.add(context.getString(R.string.dup_reason_main_phone))
            }

            if (currentScore > highestScore) {
                highestScore = currentScore
                bestMatch = card
                bestReasons = reasons
            }
        }

        return if (highestScore >= THRESHOLD_SCORE && bestMatch != null) {
            DuplicateCheckResult(
                matchedCard = bestMatch,
                score = highestScore.coerceAtMost(100),
                reasons = bestReasons
            )
        } else {
            null
        }
    }
}
