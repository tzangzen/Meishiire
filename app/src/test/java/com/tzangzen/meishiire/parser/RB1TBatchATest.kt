package com.tzangzen.meishiire.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RB1TBatchATest {

    private fun createContext(preferredLang: String, vararg lines: String): ParsingContext {
        val indexed = lines.mapIndexed { idx, s ->
            IndexedLine(index = idx, raw = s, norm = s, height = 20)
        }
        return ParsingContext(indexed, preferredLang = preferredLang)
    }

    @Test
    fun testA1TelFaxNoSpaceAndSuffixLabel() {
        val r1 = PhoneExtractor.extract(createContext("ja", "TEL 06-1111-2222他FAX 06-1111-3333"))
        assertEquals("06-1111-2222", r1.phoneMain)
        assertEquals("06-1111-3333", r1.fax)

        val r2 = PhoneExtractor.extract(createContext("ja", "TEL:06-1111-2222(代)FAX:06-1111-3333"))
        assertEquals("06-1111-2222", r2.phoneMain)
        assertEquals("06-1111-3333", r2.fax)

        val r3 = PhoneExtractor.extract(createContext("ja", "TEL 06-1111-2222/FAX 06-1111-3333"))
        assertEquals("06-1111-2222", r3.phoneMain)
        assertEquals("06-1111-3333", r3.fax)

        val r4 = PhoneExtractor.extract(createContext("ja", "TEL 06-1111-2222代FAX06-1111-3333"))
        assertEquals("06-1111-2222", r4.phoneMain)
        assertEquals("06-1111-3333", r4.fax)

        val r5 = PhoneExtractor.extract(createContext("ja", "080-1111-2222(携帯) 06-1111-3333(代表)"))
        assertEquals("080-1111-2222", r5.phoneMobile)
        assertEquals("06-1111-3333", r5.phoneMain)

        val r6 = PhoneExtractor.extract(createContext("ja", "TEL/FAX 03-1111-2222"))
        assertEquals("03-1111-2222", r6.fax)
        assertEquals("03-1111-2222", r6.phoneMain) // PT49T: TEL/FAX 合并标签的号码同时是主号
    }

    @Test
    fun testA2OcrSingleDigitSpaceCleanup() {
        assertEquals("06-1111-3161", PhoneExtractor.extract(createContext("ja", "Fax:06-1111-31 61")).fax)
        assertEquals("050-1111-2222", PhoneExtractor.extract(createContext("ja", "050- 1111-2222")).phoneMain)
        assertEquals("078-671-2222", PhoneExtractor.extract(createContext("ja", "(078)67 1 -2222")).phoneMain)
        assertEquals("072-692-1111", PhoneExtractor.extract(createContext("ja", "0 7 2-69 2-1111")).phoneMain)
        assertEquals(listOf("03 1234 5678"), PhoneExtractor.extractPhoneNumbersFromSegment("03 1234 5678"))
        assertEquals("03-1234-5678", PhoneExtractor.extract(createContext("ja", "03 1234 5678")).phoneMain)
    }

    @Test
    fun testA3LicenseAndIsoRejection() {
        assertEquals(PhoneParseResult(), PhoneExtractor.extract(createContext("ja", "ISO90012008")))
        assertEquals(PhoneParseResult(), PhoneExtractor.extract(createContext("ja", "派14-090003")))
        assertEquals(PhoneParseResult(), PhoneExtractor.extract(createContext("ja", "13-307435")))
        assertEquals("072-111-2222", PhoneExtractor.extract(createContext("ja", "TEL 072-111-2222")).phoneMain)
        assertEquals("13800001111", PhoneExtractor.extract(createContext("zh-CN", "13800001111")).phoneMobile)
    }

    @Test
    fun testA4WebsiteHostSuffixFix() {
        assertEquals("http://www.example.co.jp", ContactExtractor.extract(createContext("ja", "http://www.example.cojp")).website)
        assertEquals("www.example.co.jp", ContactExtractor.extract(createContext("ja", "www.example.co.ip")).website)
        assertEquals("www.example.co.jp", ContactExtractor.extract(createContext("ja", "www.example.co.jp")).website)
        assertEquals("example.com", ContactExtractor.extract(createContext("en", "example.com")).website)
        assertEquals("www.example.co.jp", UrlCorrector.fixHost("www.example.coj"))
        assertEquals("www.example.co.jp", UrlCorrector.fixHost("www.example.co.jp"))
        assertEquals("example.com", UrlCorrector.fixHost("example.com"))
    }

    @Test
    fun testA5RegisteredMarkAsAtInEmail() {
        val result = ContactExtractor.extract(createContext("ja", "taro.tanaka®example.co.jp"))
        assertEquals("taro.tanaka@example.co.jp", result.email)
        assertEquals("", result.website)
    }

    @Test
    fun testA6EmailLocalPartAndBrokenLabels() {
        assertEquals(
            "morijun-ichi@example.co.jp",
            ContactExtractor.extract(createContext("ja", "E-mail: mori jun-ichi@example.co.jp")).email
        )
        assertEquals(
            "taro@example.com",
            ContactExtractor.extract(createContext("ja", "E-ma il: taro@example.com")).email
        )
        assertEquals(
            "taro@example.com",
            ContactExtractor.extract(createContext("ja", "E -m a il: taro@example.com")).email
        )
        assertEquals(
            "taro@example.com",
            ContactExtractor.extract(createContext("ja", "E-nail: taro@example.com")).email
        )
        assertEquals(
            "taro@example.com",
            ContactExtractor.extract(createContext("ja", "E-mai | taro@example.com")).email
        )
        assertEquals(
            "Iwasaki@example.com",
            ContactExtractor.extract(createContext("ja", "E-mailIwasaki@example.com")).email
        )
        assertEquals(
            "m-akagami@example.com",
            ContactExtractor.extract(createContext("ja", "E-mailm-akagami@example.com")).email
        )
        assertEquals(
            "john@example.com",
            ContactExtractor.extract(createContext("en", "John Smith john@example.com")).email
        )
        assertEquals(
            "email@example.com",
            ContactExtractor.extract(createContext("en", "email@example.com")).email
        )
    }

    @Test
    fun testA7PostalTOcrAndInvoiceExclusion() {
        assertTrue(AddressExtractor.isAddressStartLine("T660-0082 兵庫県尼崎市テスト1-2-3"))
        assertEquals(
            "〒660-0082 兵庫県尼崎市テスト1-2-3",
            AddressExtractor.extract(createContext("ja", "T660-0082 兵庫県尼崎市テスト1-2-3"))
        )
        assertFalse(AddressExtractor.isAddressStartLine("T1234567890123"))
        assertEquals("", AddressExtractor.extract(createContext("ja", "T1234567890123")))
    }

    @Test
    fun testA8DeptTitleThreeFixes() {
        assertEquals(DeptTitleParseResult("", listOf("課長")), DeptTitleExtractor.extract(createContext("ja", "課 長")))
        assertEquals(DeptTitleParseResult("", listOf("部長")), DeptTitleExtractor.extract(createContext("ja", "部 長")))

        assertFalse(DeptTitleExtractor.isSingleWholeTitle("総合建設コンサルタント", "ja"))
        assertTrue(DeptTitleExtractor.isSingleWholeTitle("経営コンサルタント", "ja"))
        assertEquals(DeptTitleParseResult("", emptyList()), DeptTitleExtractor.extract(createContext("ja", "総合建設コンサルタント")))
        assertEquals(DeptTitleParseResult("", listOf("経営コンサルタント")), DeptTitleExtractor.extract(createContext("ja", "経営コンサルタント")))

        assertTrue(DeptTitleExtractor.isDepartmentPhrase("設計室(設計管理)", "ja"))
        assertEquals(DeptTitleParseResult("設計室(設計管理)", emptyList()), DeptTitleExtractor.extract(createContext("ja", "設計室(設計管理)")))
        assertTrue(DeptTitleExtractor.isDepartmentPhrase("価値共創G", "ja"))
        assertTrue(DeptTitleExtractor.isDepartmentPhrase("価値共創Gr", "ja"))
        assertFalse(DeptTitleExtractor.isDepartmentPhrase("Google", "ja"))
        assertFalse(DeptTitleExtractor.isDepartmentPhrase("IGLOO", "ja"))
    }
}
