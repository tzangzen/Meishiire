package com.tzangzen.meishiire.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RC5TbCompAddrTest {

    private fun createContext(preferredLang: String, vararg lines: String): ParsingContext {
        val indexed = lines.mapIndexed { idx, s ->
            IndexedLine(index = idx, raw = s, norm = s, height = 20)
        }
        return ParsingContext(indexed, preferredLang = preferredLang)
    }

    @Test
    fun testA1BaseLabelAddressStartLine() {
        assertTrue(AddressExtractor.isAddressStartLine("本社 東京都千代田区丸の内1-1-1"))
        assertTrue(AddressExtractor.isAddressStartLine("【関西支店】大阪府大阪市北区梅田1-1-1"))
        assertFalse(AddressExtractor.isAddressStartLine("営業部 山田"))
        assertFalse(AddressExtractor.isAddressStartLine("サンプル株式会社 東京都千代田区1-1-1"))
    }

    @Test
    fun testA2BuildingWingAndInFacilityContinuation() {
        assertTrue(AddressExtractor.isAddressContinuationLine("品川インターシティB棟"))
        assertFalse(AddressExtractor.isAddressContinuationLine("TEL 03-1111-2222"))
        assertTrue(AddressExtractor.isAddressContinuationLine("(サンプル株式会社 明石工場内)"))
        assertFalse(AddressExtractor.isAddressContinuationLine("TEL 03-1111-2222 サンプルB棟"))
        assertFalse(AddressExtractor.isAddressContinuationLine("(サンプル株式会社 明石工場内 TEL 03-1111-2222)"))

        assertEquals(
            "〒108-0075 東京都港区港南1-1-1 サンプルシティB棟",
            AddressExtractor.extract(createContext("ja", "〒108-0075 東京都港区港南1-1-1", "サンプルシティB棟"))
        )
        assertEquals(
            "〒100-0001 東京都千代田区丸の内1-1-1 サンプル株式会社 明石工場内",
            AddressExtractor.extract(createContext("ja", "〒100-0001 東京都千代田区丸の内1-1-1", "(サンプル株式会社 明石工場内)"))
        )
    }

    @Test
    fun testP2KatakanaEKougyouFix() {
        assertEquals(
            "工業株式会社",
            CompanyExtractor.extract(createContext("ja", "エ工業株式会社"))
        )
        assertEquals(
            "サンプル工業株式会社",
            CompanyExtractor.extract(createContext("ja", "サンプルエ業株式会社"))
        )
        assertEquals(
            "サンプル工業協会",
            CompanyExtractor.fallback(createContext("ja", "サンプルエ工業協会"))
        )
    }

    @Test
    fun testP4LegalEntityTypos() {
        assertEquals(
            "サンプル株式会社",
            CompanyExtractor.extract(createContext("ja", "サンプル株式式会社"))
        )
        assertEquals(
            "サンプル株式会社",
            CompanyExtractor.extract(createContext("ja", "サンプル様式会社"))
        )
        assertEquals(
            "サンプル株式会社",
            CompanyExtractor.extract(createContext("ja", "サンプル株武会社"))
        )
        assertEquals(
            "サンプル株式会社",
            CompanyExtractor.extract(createContext("ja", "サンプル式会社"))
        )
    }
}
