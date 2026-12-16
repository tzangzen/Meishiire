package com.tzangzen.meishiire.parser

import com.tzangzen.meishiire.OcrLine
import com.tzangzen.meishiire.OcrParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RF1TTest {

    // 1. 以“部／科”结尾的姓不被当成部门
    @Test
    fun surnameEndingWithBuOrKaOnSingleLine() {
        for ((line, last, first) in listOf(
            Triple("阿部 陽斗", "阿部", "陽斗"),
            Triple("美濃部 由紀", "美濃部", "由紀"),
            Triple("保科 裕子", "保科", "裕子")
        )) {
            val res = OcrParser.parse(listOf(OcrLine("株式会社サンプル"), OcrLine(line)), "ja")
            assertEquals(line, last, res.lastName)
            assertEquals(line, first, res.firstName)
            assertEquals(line, "", res.department)
        }
    }

    @Test
    fun splitSurnameEndingWithBuSameRow() {
        val lines = listOf(
            OcrLine("株式会社サンプル", left = 0, top = 0, right = 200, bottom = 20),
            OcrLine("阿部", left = 0, top = 40, right = 80, bottom = 80),
            OcrLine("陽斗", left = 100, top = 40, right = 180, bottom = 80)
        )
        val res = OcrParser.parse(lines, "ja")
        assertEquals("阿部", res.lastName)
        assertEquals("陽斗", res.firstName)
        assertEquals("", res.department)
    }

    @Test
    fun departmentPhraseRegression() {
        assertTrue(DeptTitleExtractor.isDepartmentPhrase("営業部 第一課", "ja"))
        assertTrue(DeptTitleExtractor.isDepartmentPhrase("服部 部長", "ja"))
        assertTrue(DeptTitleExtractor.isDepartmentPhrase("総務部 田中", "ja"))
    }

    // 2. TEL 后并列两个号码不误填传真
    @Test
    fun parallelPhonesWithSlashOrCommaDoNotFillFax() {
        val r1 = OcrParser.parse("TEL 03-1234-5678/03-2345-6789 FAX 03-3456-7890", "ja")
        assertEquals("03-1234-5678", r1.phoneMain)
        assertEquals("03-3456-7890", r1.fax)

        val r2 = OcrParser.parse("TEL 03-1234-5678、03-2345-6789 FAX 03-3456-7890", "ja")
        assertEquals("03-1234-5678", r2.phoneMain)
        assertEquals("03-3456-7890", r2.fax)

        val r3 = OcrParser.parse("TEL 03-1234-5678/03-2345-6789", "ja")
        assertEquals("03-1234-5678", r3.phoneMain)
        assertEquals("", r3.fax)

        val r4 = OcrParser.parse("電03-1234-5678/03-2345-6789", "ja")
        assertEquals("03-1234-5678", r4.phoneMain)
        assertEquals("", r4.fax)

        val reg = OcrParser.parse("TEL 03-1234-5678  03-2345-6789", "ja")
        assertEquals("03-1234-5678", reg.phoneMain)
        assertEquals("03-2345-6789", reg.fax)
    }

    // 3. 免费电话与客服热线分类及兜底
    @Test
    fun hotlineAndTollFreeHandling() {
        val r1 = OcrParser.parse("Hotline: 1800-377-2063\nO: +65 6023 1497", "en")
        assertEquals("+65-6023-1497", r1.phoneMain)

        val r2 = OcrParser.parse("全国服务热线:400-195-3662", "zh-CN")
        assertEquals("400-195-3662", r2.phoneMain)

        val r3 = OcrParser.parse("フリーダイヤル 0120-123-456", "ja")
        assertEquals("", r3.phoneMain)

        val r4 = OcrParser.parse("T: 03-1234-5678 Hotline: 1800-377-2063", "ja")
        assertEquals("03-1234-5678", r4.phoneMain)
    }

    // 4. 两个邮箱时优先非公共邮箱
    @Test
    fun preferPersonalEmailOverGeneric() {
        assertEquals("taro@example.com", OcrParser.parse("info@example.com\ntaro@example.com", "ja").email)
        assertEquals("taro@example.com", OcrParser.parse("taro@example.com\ninfo@example.com", "ja").email)
        assertEquals("info@example.com", OcrParser.parse("info@example.com", "ja").email)
        assertEquals("taro@example.com", OcrParser.parse("taro@example.com\nhanako@example.com", "ja").email)
        assertEquals("information.taro@example.com", OcrParser.parse("information.taro@example.com\nhanako@example.com", "ja").email)
        assertEquals("taro@example.com", OcrParser.parse("info@example.com / taro@example.com", "ja").email)
    }
}
