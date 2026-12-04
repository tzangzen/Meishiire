package com.tzangzen.meishiire

object CsvUpdateMatcher {
    /** csvId 对应的现有名片；且邮箱／手机或直通电话／全名至少一项一致才命中，否则 null。 */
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

    /** fieldKey 映射：CSV 非空→INCOMING，空→EXISTING（空白不清除）。 */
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

    /** 并集，保持 existing 顺序，incoming 新项追加在后。 */
    fun mergeTags(existing: List<String>, incoming: List<String>): List<String> =
        (existing + incoming).map { it.trim() }.filter { it.isNotEmpty() }.distinct()
}
