package com.tzangzen.meishiire

object CsvUpdateMatcher {
    /** Match existing card by csvId if at least one of email, mobile/direct phone, or full name matches; otherwise null. */
    fun findByIdWithGuard(csvId: Long?, existingById: Map<Long, Meishi>, incoming: Meishi): Meishi? {
        if (csvId == null || csvId <= 0L) return null
        val existing = existingById[csvId] ?: return null
        val inEmail = MeishiDuplicateDetector.normalizeEmail(incoming.email)
        val exEmail = MeishiDuplicateDetector.normalizeEmail(existing.email)
        if (inEmail.isNotBlank() && inEmail == exEmail) return existing
        val inPhones = listOf(incoming.phoneMobile, incoming.phoneDirect)
            .map(MeishiDuplicateDetector::normalizePhone).filter { it.isNotBlank() }
        val exPhones = listOf(existing.phoneMobile, existing.phoneDirect)
            .map(MeishiDuplicateDetector::normalizePhone).filter { it.isNotBlank() }
        if (inPhones.any { it in exPhones }) return existing
        val inName = MeishiDuplicateDetector.normalizeName(incoming.lastName, incoming.firstName)
        val exName = MeishiDuplicateDetector.normalizeName(existing.lastName, existing.firstName)
        if (inName.isNotBlank() && inName == exName) return existing
        return null
    }

    /** Field choices: non-blank CSV -> INCOMING, blank -> EXISTING (blanks never clear existing data). */
    fun buildUpdateChoices(incoming: Meishi): Map<String, PickSide> {
        fun side(v: String) = if (v.trim().isNotEmpty()) PickSide.INCOMING else PickSide.EXISTING
        val hasKana = incoming.lastNameKana.trim().isNotEmpty() || incoming.firstNameKana.trim().isNotEmpty()
        return mapOf(
            "name" to PickSide.INCOMING,
            "kana" to if (hasKana) PickSide.INCOMING else PickSide.EXISTING,
            "company" to side(incoming.company),
            "department" to side(incoming.department),
            "title" to side(incoming.title),
            "phoneMain" to side(incoming.phoneMain),
            "phoneDirect" to side(incoming.phoneDirect),
            "phoneMobile" to side(incoming.phoneMobile),
            "fax" to side(incoming.fax),
            "email" to side(incoming.email),
            "website" to side(incoming.website),
            "address" to side(incoming.address)
        )
    }

    /** Union preserving existing order with new incoming items appended. */
    fun mergeTags(existing: List<String>, incoming: List<String>): List<String> =
        (existing + incoming).map { it.trim() }.filter { it.isNotEmpty() }.distinct()
}
