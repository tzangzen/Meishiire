package com.tzangzen.meishiire

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CsvUpdateMatcherTest {

    @Test
    fun findByIdWithGuard_idExistsAndEmailMatches_returnsExisting() {
        val existing = Meishi(id = 10L, lastName = "山田", firstName = "太郎", email = "taro@example.com")
        val incoming = Meishi(lastName = "佐藤", firstName = "花子", email = " TARO@EXAMPLE.COM ")
        val result = CsvUpdateMatcher.findByIdWithGuard(10L, mapOf(10L to existing), incoming)
        assertEquals(existing, result)
    }

    @Test
    fun findByIdWithGuard_onlyCompanyMatches_returnsNull() {
        val existing = Meishi(
            id = 10L,
            lastName = "山田",
            firstName = "太郎",
            company = "株式会社テスト",
            email = "taro@example.com",
            phoneMobile = "090-1111-2222"
        )
        val incoming = Meishi(
            lastName = "佐藤",
            firstName = "花子",
            company = "株式会社テスト",
            email = "hanako@example.com",
            phoneMobile = "080-9999-8888"
        )
        val result = CsvUpdateMatcher.findByIdWithGuard(10L, mapOf(10L to existing), incoming)
        assertNull(result)
    }

    @Test
    fun findByIdWithGuard_missingIdOrNullCsvId_returnsNull() {
        val existing = Meishi(id = 10L, lastName = "山田", firstName = "太郎", email = "taro@example.com")
        val incoming = Meishi(lastName = "山田", firstName = "太郎", email = "taro@example.com")
        val map = mapOf(10L to existing)

        assertNull(CsvUpdateMatcher.findByIdWithGuard(99L, map, incoming))
        assertNull(CsvUpdateMatcher.findByIdWithGuard(null, map, incoming))
    }

    @Test
    fun findByIdWithGuard_emailAndPhoneDifferButFullNameMatches_returnsExisting() {
        val existing = Meishi(
            id = 10L,
            lastName = "山田",
            firstName = "太郎",
            email = "old@example.com",
            phoneMobile = "090-1111-2222"
        )
        val incoming = Meishi(
            lastName = "山田",
            firstName = "太郎",
            email = "new@example.com",
            phoneMobile = "080-9999-8888"
        )
        val result = CsvUpdateMatcher.findByIdWithGuard(10L, mapOf(10L to existing), incoming)
        assertEquals(existing, result)
    }

    @Test
    fun buildUpdateChoices_blankExistingNonBlankIncomingNameAlwaysIncoming() {
        val incoming = Meishi(
            lastName = "山田",
            firstName = "",
            company = "   ",
            email = "taro@example.com"
        )
        val choices = CsvUpdateMatcher.buildUpdateChoices(incoming)

        assertEquals(PickSide.INCOMING, choices["name"])
        assertEquals(PickSide.EXISTING, choices["company"])
        assertEquals(PickSide.INCOMING, choices["email"])
        assertEquals(PickSide.EXISTING, choices["kana"])
    }

    @Test
    fun mergeTags_preservesOrderAndHandlesEmpty() {
        assertEquals(
            listOf("a", "b", "c"),
            CsvUpdateMatcher.mergeTags(listOf("a", "b"), listOf("b", "c"))
        )
        assertEquals(
            emptyList<String>(),
            CsvUpdateMatcher.mergeTags(emptyList(), emptyList())
        )
    }
}
