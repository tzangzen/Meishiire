package com.tzangzen.meishiire.util

import com.tzangzen.meishiire.Meishi
import java.text.Normalizer
import java.util.Locale

object CardSearch {
    private val PHONE_QUERY_REGEX = Regex("""^[0-9\s\-()+]+$""")

    fun matches(card: Meishi, query: String): Boolean {
        val nfkcQuery = Normalizer.normalize(query, Normalizer.Form.NFKC)
        val normalizedQuery = normalize(nfkcQuery)
        if (normalizedQuery.isEmpty()) return true

        val textFields = listOf(
            "${card.lastName}${card.firstName}",
            "${card.lastNameKana}${card.firstNameKana}",
            card.company,
            card.department,
            card.title,
            card.notes,
            card.email
        )
        if (textFields.any { normalize(Normalizer.normalize(it, Normalizer.Form.NFKC)).contains(normalizedQuery) }) {
            return true
        }

        if (PHONE_QUERY_REGEX.matches(nfkcQuery)) {
            val queryDigits = nfkcQuery.filter { it in '0'..'9' }
            if (queryDigits.length >= 3) {
                val phoneFields = listOf(card.phoneMain, card.phoneDirect, card.phoneMobile, card.fax)
                return phoneFields.any { toDigits(it).contains(queryDigits) }
            }
        }
        return false
    }

    private fun normalize(nfkc: String): String =
        nfkc.lowercase(Locale.ROOT).filterNot { it.isWhitespace() }

    private fun toDigits(value: String): String =
        Normalizer.normalize(value, Normalizer.Form.NFKC).filter { it in '0'..'9' }
}
