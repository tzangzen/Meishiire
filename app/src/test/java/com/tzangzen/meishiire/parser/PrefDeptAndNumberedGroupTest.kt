package com.tzangzen.meishiire.parser

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PrefDeptAndNumberedGroupTest {

    @Test
    fun excludesPrefecturePlusDepartmentOnlyFromAddressStart() {
        assertFalse(AddressExtractor.isAddressStartLine("北海道支社"))
        assertTrue(AddressExtractor.isAddressStartLine("北海道札幌市中央区大通西18丁目1番30号"))
    }

    @Test
    fun excludesNumberedGroupFromCompanyFallbackCandidate() {
        assertFalse(CompanyExtractor.isEligibleFallbackCandidate("第3グループ", "ja"))
        assertTrue(CompanyExtractor.isEligibleFallbackCandidate("日本企画糕式会社", "ja"))
    }

    @Test
    fun excludesNumberedGroupFromCompanyExtractInJa() {
        val ctx = ParsingContext(
            allLines = listOf(
                IndexedLine(index = 0, raw = "第3グループ", norm = "第3グループ", height = 24, left = 100, top = 20, right = 240, bottom = 44),
                IndexedLine(index = 1, raw = "日本企画糕式会社", norm = "日本企画糕式会社", height = 30, left = 100, top = 56, right = 380, bottom = 86)
            ),
            preferredLang = "ja"
        )
        assertNotEquals("第3グループ", CompanyExtractor.extract(ctx))
    }
}
