package com.tzangzen.meishiire.parser

import com.tzangzen.meishiire.OcrParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RF2T1Test {

    private fun makeContext(vararg lines: String, preferredLang: String = "ja"): ParsingContext {
        val indexed = lines.mapIndexed { idx, text ->
            IndexedLine(index = idx, raw = text, norm = text, height = 20)
        }
        return ParsingContext(allLines = indexed, preferredLang = preferredLang)
    }

    // --- 1. 日本 09x 固话与台湾手机区分 ---

    @Test
    fun testJa092FixedLineAndMobileStaySeparate() {
        val res = PhoneExtractor.extract(makeContext("TEL 092-613-2230", "Mobile 080-6218-3021", preferredLang = "ja"))
        assertEquals("092-613-2230", res.phoneMain)
        assertEquals("080-6218-3021", res.phoneMobile)
    }

    @Test
    fun testJa0980FixedLineGoesToMain() {
        val res = PhoneExtractor.extract(makeContext("0980-12-3456", preferredLang = "ja"))
        assertEquals("0980-12-3456", res.phoneMain)
        assertEquals("", res.phoneMobile)
    }

    @Test
    fun testTaiwanMobileOnJaAndZhTwCards() {
        val jaDash = PhoneExtractor.extract(makeContext("0957-024-344", preferredLang = "ja"))
        assertEquals("", jaDash.phoneMain)
        assertEquals("0957-024-344", jaDash.phoneMobile)

        val jaCompact = PhoneExtractor.extract(makeContext("0912345678", preferredLang = "ja"))
        assertEquals("", jaCompact.phoneMain)
        assertEquals("0912345678", jaCompact.phoneMobile)

        val twDash = PhoneExtractor.extract(makeContext("0957-024-344", preferredLang = "zh-TW"))
        assertEquals("", twDash.phoneMain)
        assertEquals("0957-024-344", twDash.phoneMobile)
    }

    // --- 2. 海外标签同义归一、括号后导、紧贴传真分段 ---

    @Test
    fun testOverseasLabelSynonyms() {
        val oc = PhoneExtractor.extract(makeContext("O: 6839 0103", "C: 9534 2039", preferredLang = "en"))
        assertEquals("6839-0103", oc.phoneMain)
        assertEquals("9534-2039", oc.phoneMobile)

        val pf = PhoneExtractor.extract(makeContext("P: 554 747 0788 F: (345) 373-2572", preferredLang = "en"))
        assertEquals("554-747-0788", pf.phoneMain)
        assertEquals("345-373-2572", pf.fax)

        val directParen = PhoneExtractor.extract(makeContext("D: (668) 880-2637", preferredLang = "en"))
        assertEquals("668-880-2637", directParen.phoneDirect)

        val zh = PhoneExtractor.extract(makeContext("電話:2857 9313", "手提: 6307 8890", preferredLang = "zh-TW"))
        assertEquals("2857-9313", zh.phoneMain)
        assertEquals("6307-8890", zh.phoneMobile)
    }

    @Test
    fun testAdjacentChineseFaxSplitsFromMain() {
        val res = PhoneExtractor.extract(makeContext("办公电话:0755-8543-0774传真:021-6878-8753", preferredLang = "zh-CN"))
        assertEquals("0755-8543-0774", res.phoneMain)
        assertEquals("021-6878-8753", res.fax)
    }

    @Test
    fun testSingleLetterLabelNegatives() {
        val res1 = PhoneExtractor.extract(makeContext("下C200122 上海市浦东新区", preferredLang = "zh-CN"))
        assertEquals(PhoneParseResult(), res1)

        val res2 = PhoneExtractor.extract(makeContext("Vitamin C: 100", preferredLang = "en"))
        assertEquals(PhoneParseResult(), res2)
    }

    // --- 3. 海外号码形状、ZIP+4、(011) 回归 ---

    @Test
    fun testDotSeparatedAndNanpParenShapes() {
        val dotted = PhoneExtractor.extract(makeContext("TEL: 775.158.3000", preferredLang = "en"))
        assertEquals("775-158-3000", dotted.phoneMain)

        val unlabeledDotted = PhoneExtractor.extract(makeContext("775.158.3000", preferredLang = "en"))
        assertEquals("", unlabeledDotted.phoneMain)

        val nanp = PhoneExtractor.extract(makeContext("(259) 989-9300", preferredLang = "en"))
        assertEquals("259-989-9300", nanp.phoneMain)
    }

    @Test
    fun testInternationalSpacedAndOcrT65() {
        val fr = PhoneExtractor.extract(makeContext("TEL: +33 1 60 64 11 93", preferredLang = "en"))
        assertEquals("+33-1-60-64-11-93", fr.phoneMain)

        val ae = PhoneExtractor.extract(makeContext("TEL: +971 4 606 8774", preferredLang = "en"))
        assertEquals("+971-4-606-8774", ae.phoneMain)

        val au = PhoneExtractor.extract(makeContext("Mobile: +61 (0)499 891 436", preferredLang = "en"))
        assertEquals("+61-499-891-436", au.phoneMobile)

        val sgTel = PhoneExtractor.extract(makeContext("TEL: t65 6123 4567", preferredLang = "en"))
        assertEquals("+65-6123-4567", sgTel.phoneMain)

        val sgO = PhoneExtractor.extract(makeContext("O: t65 6123 4567", preferredLang = "en"))
        assertEquals("+65-6123-4567", sgO.phoneMain)
    }

    @Test
    fun testUsZipPlus4NotPhoneAndDoesNotBreakAddress() {
        val phoneRes = PhoneExtractor.extract(makeContext("Denver, CO 80209-3101", preferredLang = "en"))
        assertEquals(PhoneParseResult(), phoneRes)

        val full = OcrParser.parse("1234 Blake Street\nDenver, CO 80209-3101", preferredLang = "en")
        assertEquals("", full.phoneMain)
        assertEquals("1234 Blake Street Denver, CO 80209-3101", full.address)
    }

    @Test
    fun testParenAreaCode011NotMisreadAsJpPostal() {
        assertFalse(AddressExtractor.isAddressStartLine("(011)911-1668"))
        val full = OcrParser.parse("(011)911-1668", preferredLang = "ja")
        assertEquals("011-911-1668", full.phoneMain)
        assertEquals("", full.address)
    }

    @Test
    fun testParenPrefixPostalVsParenAreaCode() {
        assertTrue(AddressExtractor.isAddressStartLine("(本社) 100-0001 千代田1-1"))
        assertTrue(AddressExtractor.isAddressStartLine("(本社)100-0001 千代田1-1"))
        assertFalse(AddressExtractor.isAddressStartLine("(011)911-1668"))
        assertFalse(AddressExtractor.isAddressStartLine("(259) 989-9300"))
    }

    @Test
    fun testRegressionCombinedTelDirectFaxLine() {
        val res = PhoneExtractor.extract(
            makeContext("TEL.(03)1234-5678(代表)TEL.(03)1234-5679(直通)FAX.(03)1234-5670", preferredLang = "ja")
        )
        // 锁定改前现行为，并非理想结果
        assertEquals("", res.phoneMain)
        assertEquals("03-1234-5678", res.phoneDirect)
        assertEquals("", res.phoneMobile)
        assertEquals("03-1234-5670", res.fax)
    }

    @Test
    fun testOcrT03NotMisreadAsPlusPrefix() {
        val res = PhoneExtractor.extract(makeContext("T:t03-1234-5678", preferredLang = "ja"))
        assertFalse(res.phoneMain.startsWith("+"))
        assertFalse(res.phoneDirect.startsWith("+"))
        assertFalse(res.phoneMobile.startsWith("+"))
        assertFalse(res.fax.startsWith("+"))
    }

    // --- 4. CJK 部门 + 单独英文职位补充 ---

    @Test
    fun testCjkDeptWithStandaloneEnglishTitleFallback() {
        val res = DeptTitleExtractor.extract(makeContext("技術部", "CTO", preferredLang = "ja"))
        assertEquals("技術部", res.department)
        assertEquals(listOf("CTO"), res.titles)

        val resMgr = DeptTitleExtractor.extract(makeContext("技術部", "General Manager", preferredLang = "ja"))
        assertEquals("技術部", resMgr.department)
        assertEquals(listOf("General Manager"), resMgr.titles)
    }

    @Test
    fun testCjkExistingTitleSkipsEnglishFallback() {
        val res = DeptTitleExtractor.extract(makeContext("営業部 部長", "Sales Manager", preferredLang = "ja"))
        assertEquals("営業部", res.department)
        assertEquals(listOf("部長"), res.titles)
    }

    @Test
    fun testShortTwoCharEnglishTitleTakenInFallback() {
        val res = DeptTitleExtractor.extract(makeContext("営業部", "GL", preferredLang = "ja"))
        assertEquals("営業部", res.department)
        assertEquals(listOf("GL"), res.titles)

        val neg = DeptTitleExtractor.extract(makeContext("営業部", "KK", preferredLang = "ja"))
        assertEquals("営業部", neg.department)
        assertTrue(neg.titles.isEmpty())
    }
}
