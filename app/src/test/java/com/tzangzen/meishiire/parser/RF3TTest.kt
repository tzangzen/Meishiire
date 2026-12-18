package com.tzangzen.meishiire.parser

import com.tzangzen.meishiire.OcrLine
import com.tzangzen.meishiire.OcrParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RF3TTest {

    private fun assertParsed(
        text: String,
        lang: String,
        expectedLast: String,
        expectedFirst: String,
        expectedTitle: String
    ) {
        val res = OcrParser.parse(text, lang)
        assertEquals("lastName for [$text]", expectedLast, res.lastName)
        assertEquals("firstName for [$text]", expectedFirst, res.firstName)
        assertEquals("title for [$text]", expectedTitle, res.title)
    }

    @Test
    fun testJaTitleAndNameSameLine() {
        assertParsed("代表取締役社長 宇都宮さくら", "ja", "宇都宮", "さくら", "代表取締役社長")
        assertParsed("部長(兼務) 大久保奈津子", "ja", "大久保", "奈津子", "部長(兼務)")
        assertParsed("森紗希 講師", "ja", "森", "紗希", "講師")
        assertParsed("青木 幸雄 主任技師", "ja", "青木", "幸雄", "主任技師")
        assertParsed("高橋典子担当部長", "ja", "高橋", "典子", "担当部長")
        assertParsed("大久保航 Manager", "ja", "大久保", "航", "Manager")
        assertParsed("コーディネーター 宮崎 典子", "ja", "宮崎", "典子", "コーディネーター")
    }

    @Test
    fun testJaForeignKatakanaNameWithTrailingTitle() {
        val res = OcrParser.parse("アンナ·ロドリゲス 課長", "ja")
        assertEquals("課長", res.title)
        val fullName = res.lastName + res.firstName
        assertTrue(fullName.isNotEmpty())
        assertFalse(fullName.contains("課長"))
    }

    @Test
    fun testZhTitleAndNameSameLine() {
        assertParsed("邹伟科长", "zh-CN", "邹", "伟", "科长")
        assertParsed("胡莉莉 院长", "zh-CN", "胡", "莉莉", "院长")
        assertParsed("主任欧阳 婉清", "zh-CN", "欧阳", "婉清", "主任")
        assertParsed("張肇基合夥人", "zh-TW", "張", "肇基", "合夥人")
        assertParsed("組長頼倚瑄", "zh-TW", "頼", "倚瑄", "組長")
    }

    @Test
    fun testEnTitleAndNameSameLine() {
        assertParsed("Jason Carpenter Creative Director", "en", "Carpenter", "Jason", "Creative Director")
        assertParsed("Office Manager Ryan J. Bouchard", "en", "Bouchard", "Ryan J.", "Office Manager")
        assertParsed("Mary Ann MacGregor Chief Executive Officer", "en", "MacGregor", "Mary Ann", "Chief Executive Officer")
        assertParsed("George A. Davies-Hughes Attorney at Law", "en", "Davies-Hughes", "George A.", "Attorney at Law")
    }

    @Test
    fun testNegativesReturnNull() {
        for (line in listOf("部長 営業部", "営業部 部長", "主任技師")) {
            assertNull("ja negative [$line]", DeptTitleExtractor.splitTitleAndNameWithPos(line, "ja"))
        }
        for (line in listOf("高级经理", "销售部经理", "区域经理")) {
            assertNull("zh-CN negative [$line]", DeptTitleExtractor.splitTitleAndNameWithPos(line, "zh-CN"))
        }
        for (line in listOf("高級主任", "董事兼總經理")) {
            assertNull("zh-TW negative [$line]", DeptTitleExtractor.splitTitleAndNameWithPos(line, "zh-TW"))
        }
        for (line in listOf("Finance Design Engineer", "Regional Sales Manager", "Global Account Manager")) {
            assertNull("en negative [$line]", DeptTitleExtractor.splitTitleAndNameWithPos(line, "en"))
        }
    }

    @Test
    fun testSmallHeightLineNotSplit() {
        val res = OcrParser.parse(
            listOf(
                OcrLine("森紗希 講師", left = 100, top = 100, right = 260, bottom = 120),
                OcrLine("田中 一郎", left = 100, top = 140, right = 280, bottom = 180)
            ),
            "ja"
        )
        assertEquals("田中", res.lastName)
        assertEquals("一郎", res.firstName)
        assertEquals("", res.title)
    }

    @Test
    fun testOutOfDictTitleAtSmallHeightDoesNotSwallowName() {
        val zhRes = OcrParser.parse(
            listOf(
                OcrLine("方案经理", left = 100, top = 100, right = 180, bottom = 120),
                OcrLine("张三", left = 100, top = 140, right = 200, bottom = 180)
            ),
            "zh-CN"
        )
        assertEquals("张", zhRes.lastName)
        assertEquals("三", zhRes.firstName)
        assertEquals("方案经理", zhRes.title)

        val enRes = OcrParser.parse(
            listOf(
                OcrLine("Brand Partnership Manager", left = 100, top = 100, right = 320, bottom = 120),
                OcrLine("John Doe", left = 100, top = 140, right = 260, bottom = 180)
            ),
            "en"
        )
        assertEquals("Doe", enRes.lastName)
        assertEquals("John", enRes.firstName)
        assertEquals("Manager", enRes.title)
        assertEquals("Brand Partnership", enRes.department)
    }

    @Test
    fun testNameViewBoundsForTrailingAndLeadingTitle() {
        val trailingLine = IndexedLine(0, "森紗希 講師", "森紗希 講師", height = 30, left = 100, top = 100, right = 300, bottom = 130)
        val trailingCtx = ParsingContext(listOf(trailingLine), preferredLang = "ja")
        val trailingDept = DeptTitleExtractor.extract(trailingCtx)
        assertEquals(listOf("講師"), trailingDept.titles)
        val trailingView = trailingCtx.nameView(trailingLine)
        assertEquals("森紗希", trailingView.norm)
        assertEquals(100, trailingView.left)
        assertEquals(220, trailingView.right)

        val leadingLine = IndexedLine(0, "部長 佐藤太郎", "部長 佐藤太郎", height = 30, left = 100, top = 100, right = 300, bottom = 130)
        val leadingCtx = ParsingContext(listOf(leadingLine), preferredLang = "ja")
        val leadingDept = DeptTitleExtractor.extract(leadingCtx)
        assertEquals(listOf("部長"), leadingDept.titles)
        val leadingView = leadingCtx.nameView(leadingLine)
        assertEquals("佐藤太郎", leadingView.norm)
        assertEquals(166, leadingView.left)
        assertEquals(300, leadingView.right)
    }
}
