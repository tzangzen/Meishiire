package com.tzangzen.meishiire.parser

import org.junit.Assert.assertEquals
import org.junit.Test

class CompanyAsciiPrefixTest {
    @Test
    fun stripsNonWhitelistAsciiLogoPrefixAndKeepsShortOrWhitelistedOnes() {
        assertEquals(
            "三菱電機マイコン機器ソフトウエア株式会社",
            CompanyExtractor.cleanCompanyText("MMS三菱電機マイコン機器ソフトウエア株式会社", "ja")
        )
        assertEquals(
            "日本金銭機械株式会社",
            CompanyExtractor.cleanCompanyText("JCM日本金銭機械株式会社", "ja")
        )
        assertEquals(
            "NTT東日本株式会社",
            CompanyExtractor.cleanCompanyText("NTT東日本株式会社", "ja")
        )
        assertEquals(
            "ABC株式会社",
            CompanyExtractor.cleanCompanyText("ABC株式会社", "ja")
        )
        assertEquals(
            "ESRIジャパン株式会社",
            CompanyExtractor.cleanCompanyText("ESRIジャパン株式会社", "ja")
        )
        assertEquals(
            "SRI研究開発株式会社",
            CompanyExtractor.cleanCompanyText("SRI研究開発株式会社", "ja")
        )
        assertEquals(
            "BCC株式会社スマイル",
            CompanyExtractor.cleanCompanyText("BCC株式会社スマイル", "ja")
        )
    }
}
