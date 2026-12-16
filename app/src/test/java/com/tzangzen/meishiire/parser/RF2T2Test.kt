package com.tzangzen.meishiire.parser

import com.tzangzen.meishiire.OcrParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class RF2T2Test {

    private fun makeContext(vararg lines: String, preferredLang: String = "en"): ParsingContext {
        val indexed = lines.mapIndexed { idx, text ->
            IndexedLine(index = idx, raw = text, norm = text, height = 20)
        }
        return ParsingContext(allLines = indexed, preferredLang = preferredLang)
    }

    // --- 补一项：有标签 5+5 位号码 ---

    @Test
    fun testFivePlusFiveWithLabelAndJaUnchanged() {
        val mob = PhoneExtractor.extract(makeContext("Mobile: 98042 62555", preferredLang = "en"))
        assertEquals("98042-62555", mob.phoneMobile)

        val cell = PhoneExtractor.extract(makeContext("C: 98042 62555", preferredLang = "en"))
        assertEquals("98042-62555", cell.phoneMobile)

        val ja = PhoneExtractor.extract(makeContext("TEL 03-1234-5678", preferredLang = "ja"))
        assertEquals("03-1234-5678", ja.phoneMain)
        assertEquals("", ja.phoneMobile)
    }

    // --- 5. 英文地址扩展与办公标签剥离 ---

    @Test
    fun testEnglishUnitPostalAndEuropeanAddresses() {
        val nz = OcrParser.parse("Level 3, 188 Moorhouse Ave\nChristchurch 8011", preferredLang = "en")
        assertEquals("Level 3, 188 Moorhouse Ave Christchurch 8011", nz.address)

        val uk = OcrParser.parse("Orchard House, Park Lane\nBirmingham B4 6DP", preferredLang = "en")
        assertEquals("Orchard House, Park Lane Birmingham B4 6DP", uk.address)

        val hq = OcrParser.parse("Head Office: 1500 Broadway, Suite 2100\nDetroit, MI 48226", preferredLang = "en")
        assertEquals("1500 Broadway, Suite 2100 Detroit, MI 48226", hq.address)
        assertEquals("", hq.phoneMain)
        assertEquals("", hq.phoneDirect)
        assertEquals("", hq.phoneMobile)
        assertEquals("", hq.fax)

        val de = OcrParser.parse("Hauptstraße 45\n80331 München", preferredLang = "en")
        assertEquals("Hauptstraße 45 80331 München", de.address)
    }

    @Test
    fun testEnglishAddressNegatives() {
        val nameAboveStreet = OcrParser.parse("Kevin St. Clair\n1625 Larimer Street\nDenver, CO 80202", preferredLang = "en")
        assertEquals("1625 Larimer Street Denver, CO 80202", nameAboveStreet.address)

        val jaSince = OcrParser.parse("〒100-0001\n東京都千代田区丸の内1-1-1\nSINCE 1999", preferredLang = "ja")
        assertEquals("〒100-0001 東京都千代田区丸の内1-1-1", jaSince.address)

        val extAfterAddr = OcrParser.parse("1625 Larimer Street\nDenver, CO 80202\nExt 1234", preferredLang = "en")
        assertEquals("1625 Larimer Street Denver, CO 80202", extAfterAddr.address)

        val licenseAfterAddr = OcrParser.parse("1625 Larimer Street\nDenver, CO 80202\nLicense 12345", preferredLang = "en")
        assertEquals("1625 Larimer Street Denver, CO 80202", licenseAfterAddr.address)

        assertFalse(AddressExtractor.isAddressContinuationLine("Ext 1234"))
        assertFalse(AddressExtractor.isAddressContinuationLine("License 12345"))
        assertFalse(AddressExtractor.isAddressContinuationLine("Room 1203"))
        assertFalse(AddressExtractor.isAddressContinuationLine("ISO 9001"))
    }

    // --- 6. 中文邮编前缀与新加坡/马来西亚地址 ---

    @Test
    fun testSingaporeAndChinesePostalPrefixHandling() {
        val sg = AddressExtractor.extract(makeContext("新加坡大巴窑路22号", "#05-03 大巴窑广场", preferredLang = "zh-CN"))
        assertEquals("新加坡大巴窑路22号 #05-03 大巴窑广场", sg)

        val tw = AddressExtractor.extract(makeContext("郵遞區號708 臺南市安平區安平路770號4樓", preferredLang = "zh-TW"))
        assertEquals("臺南市安平區安平路770號4樓", tw)

        val cn = AddressExtractor.extract(makeContext("邮编:401121 重庆市渝北区金开大道8号", preferredLang = "zh-CN"))
        assertEquals("重庆市渝北区金开大道8号", cn)

        val twHouseNum = AddressExtractor.extract(makeContext("地址：188號信義路一段", preferredLang = "zh-TW"))
        assertEquals("188號信義路一段", twHouseNum)

        val ja = AddressExtractor.extract(makeContext("〒100-0001 東京都千代田区丸の内1-1-1", preferredLang = "ja"))
        assertEquals("〒100-0001 東京都千代田区丸の内1-1-1", ja)
    }

    // --- 7. 英文职位识别与回归 ---

    @Test
    fun testEnglishTitlesNotSkippedOrSplit() {
        val rsm = DeptTitleExtractor.extract(makeContext("Regional Sales Manager", preferredLang = "en"))
        assertEquals("", rsm.department)
        assertEquals(listOf("Regional Sales Manager"), rsm.titles)

        val rm = DeptTitleExtractor.extract(makeContext("Regional Manager", preferredLang = "en"))
        assertEquals("", rm.department)
        assertEquals(listOf("Regional Manager"), rm.titles)

        val chairCeo = DeptTitleExtractor.extract(makeContext("Chairman & CEO", preferredLang = "en"))
        assertEquals("", chairCeo.department)
        assertEquals(listOf("Chairman & CEO"), chairCeo.titles)

        val ownerConsult = DeptTitleExtractor.extract(makeContext("Owner & Principal Consultant", preferredLang = "en"))
        assertEquals("", ownerConsult.department)
        assertEquals(listOf("Owner & Principal Consultant"), ownerConsult.titles)

        val techSpec = DeptTitleExtractor.extract(makeContext("Technical Support Specialist", preferredLang = "en"))
        assertEquals("", techSpec.department)
        assertEquals(listOf("Technical Support Specialist"), techSpec.titles)
    }

    @Test
    fun testEnglishDeptTitleRegressions() {
        val fde = DeptTitleExtractor.extract(makeContext("Finance Design Engineer", preferredLang = "en"))
        assertEquals("Finance", fde.department)
        assertEquals(listOf("Design Engineer"), fde.titles)

        val lc = DeptTitleExtractor.extract(makeContext("Legal & Compliance", preferredLang = "en"))
        assertEquals("Legal & Compliance", lc.department)
        assertEquals(emptyList<String>(), lc.titles)
    }
}
