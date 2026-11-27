package com.tzangzen.meishiire.parser

import com.tzangzen.meishiire.OcrLine
import com.tzangzen.meishiire.OcrParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class P53hDictTest {

    private fun makeContext(text: String, preferredLang: String = "ja"): ParsingContext {
        val targetLine = IndexedLine(index = 0, raw = text, norm = text, height = 20)
        val anchorName = when (preferredLang) {
            "en" -> "Daniel Carter"
            "zh-CN" -> "李明"
            "zh-TW" -> "陳志遠"
            else -> "佐藤健太"
        }
        val nameLine = IndexedLine(index = 1, raw = anchorName, norm = anchorName, height = 40)
        return ParsingContext(allLines = listOf(targetLine, nameLine), preferredLang = preferredLang)
    }

    @Test
    fun testNewDepartmentKeywords() {
        val jaRes = DeptTitleExtractor.extract(makeContext("横浜事業所", "ja"))
        assertEquals("横浜事業所", jaRes.department)
        assertTrue(jaRes.titles.isEmpty())

        val zhCnRes = DeptTitleExtractor.extract(makeContext("售后服务团队", "zh-CN"))
        assertEquals("售后服务团队", zhCnRes.department)
        assertTrue(zhCnRes.titles.isEmpty())

        val zhTwRes = DeptTitleExtractor.extract(makeContext("智慧製造事業群", "zh-TW"))
        assertEquals("智慧製造事業群", zhTwRes.department)
        assertTrue(zhTwRes.titles.isEmpty())

        val enRes = DeptTitleExtractor.extract(makeContext("Customer Success", "en"))
        assertEquals("Customer Success", enRes.department)
        assertTrue(enRes.titles.isEmpty())
    }

    @Test
    fun testNewTitleSuffixesHeadNounsModifiersAndEnglishRules() {
        val jaRes = DeptTitleExtractor.extract(makeContext("開発プランナー", "ja"))
        assertEquals("", jaRes.department)
        assertEquals(listOf("開発プランナー"), jaRes.titles)

        val zhCnRes = DeptTitleExtractor.extract(makeContext("运营设计师", "zh-CN"))
        assertEquals("", zhCnRes.department)
        assertEquals(listOf("运营设计师"), zhCnRes.titles)

        val zhTwRes = DeptTitleExtractor.extract(makeContext("資深副理", "zh-TW"))
        assertEquals("", zhTwRes.department)
        assertEquals(listOf("資深副理"), zhTwRes.titles)

        assertTrue(DeptTitleExtractor.isEnglishTitlePhrase("Group Manager", strictModifiers = true))
        val groupManagerRes = DeptTitleExtractor.extract(makeContext("Group Manager", "en"))
        assertEquals("", groupManagerRes.department)
        assertEquals(listOf("Group Manager"), groupManagerRes.titles)

        assertTrue(DeptTitleExtractor.isEnglishTitlePhrase("Corporate Controller", strictModifiers = true))
        val controllerRes = DeptTitleExtractor.extract(makeContext("Corporate Controller", "en"))
        assertEquals("", controllerRes.department)
        assertEquals(listOf("Corporate Controller"), controllerRes.titles)

        assertTrue(DeptTitleExtractor.isEnglishTitlePhrase("Chief Revenue Officer", strictModifiers = true))
        val croRes = DeptTitleExtractor.extract(makeContext("Chief Revenue Officer", "en"))
        assertEquals("", croRes.department)
        assertEquals(listOf("Chief Revenue Officer"), croRes.titles)

        assertTrue(DeptTitleExtractor.isEnglishTitlePhrase("CISO", strictModifiers = true))
        val cisoRes = DeptTitleExtractor.extract(makeContext("CISO", "en"))
        assertEquals("", cisoRes.department)
        assertEquals(listOf("CISO"), cisoRes.titles)
    }

    @Test
    fun testRankOnlyModifierNotSplitIntoDepartment() {
        val res = DeptTitleExtractor.extract(makeContext("Interim Sales Director", "en"))
        assertEquals("", res.department)
        assertFalse(res.department.contains("Interim"))
        assertEquals(listOf("Interim Sales Director"), res.titles)
    }

    @Test
    fun testNegativesAndExistingBehaviorPreserved() {
        assertFalse(DeptTitleExtractor.isSingleWholeTitle("John Smith Jr.", "en"))
        val jrRes = DeptTitleExtractor.extract(makeContext("John Smith Jr.", "en"))
        assertEquals("", jrRes.department)
        assertTrue(jrRes.titles.isEmpty())

        for (companyLine in listOf("Northstar Logistics", "Acme Analytics")) {
            val res = DeptTitleExtractor.extract(makeContext(companyLine, "en"))
            assertEquals("不应误识别无法人后缀公司名为部门: $companyLine", "", res.department)
            assertTrue("不应误识别无法人后缀公司名为职位: $companyLine", res.titles.isEmpty())
        }

        for (nonTitleAbbr in listOf("MACRO", "CLOUD")) {
            assertFalse(DeptTitleExtractor.isSingleWholeTitle(nonTitleAbbr, "en"))
            val res = DeptTitleExtractor.extract(makeContext(nonTitleAbbr, "en"))
            assertEquals("", res.department)
            assertTrue(res.titles.isEmpty())
        }

        val jaTitleRes = DeptTitleExtractor.extract(makeContext("代表取締役社長", "ja"))
        assertEquals("", jaTitleRes.department)
        assertEquals(listOf("代表取締役社長"), jaTitleRes.titles)

        val jaDeptRes = DeptTitleExtractor.extract(makeContext("セールス・マーケティング部", "ja"))
        assertEquals("セールス・マーケティング部", jaDeptRes.department)
        assertTrue(jaDeptRes.titles.isEmpty())
    }

    @Test
    fun testFullEnglishAndChineseCardsWithOcrParser() {
        val enLines = listOf(
            OcrLine(text = "Brightline Systems Inc.", left = 60, top = 40, right = 620, bottom = 100),
            OcrLine(text = "Rachel Adams", left = 60, top = 140, right = 420, bottom = 210),
            OcrLine(text = "Customer Success", left = 60, top = 225, right = 380, bottom = 250),
            OcrLine(text = "Chief Revenue Officer", left = 60, top = 265, right = 440, bottom = 290),
            OcrLine(text = "r.adams@brightline-example.com", left = 60, top = 320, right = 480, bottom = 345),
            OcrLine(text = "TEL +1-415-555-0192", left = 60, top = 360, right = 400, bottom = 385),
            OcrLine(text = "420 Howard Street, San Francisco, CA 94105", left = 60, top = 400, right = 600, bottom = 425)
        )
        val enResult = OcrParser.parse(enLines, preferredLang = "en")
        assertEquals("Brightline Systems Inc.", enResult.company)
        assertEquals("Customer Success", enResult.department)
        assertEquals("Chief Revenue Officer", enResult.title)
        assertEquals("Adams", enResult.lastName)
        assertEquals("Rachel", enResult.firstName)
        assertEquals("r.adams@brightline-example.com", enResult.email)

        val cnLines = listOf(
            OcrLine(text = "华东云智科技有限公司", left = 60, top = 40, right = 640, bottom = 105),
            OcrLine(text = "售后服务团队", left = 60, top = 135, right = 320, bottom = 165),
            OcrLine(text = "运营设计师", left = 60, top = 175, right = 300, bottom = 205),
            OcrLine(text = "周 明远", left = 60, top = 230, right = 320, bottom = 300),
            OcrLine(text = "TEL 021-5555-8800", left = 60, top = 330, right = 400, bottom = 355),
            OcrLine(text = "m.zhou@huadong-example.cn", left = 60, top = 370, right = 460, bottom = 395),
            OcrLine(text = "上海市静安区南京西路688号", left = 60, top = 410, right = 560, bottom = 435)
        )
        val cnResult = OcrParser.parse(cnLines, preferredLang = "zh-CN")
        assertEquals("华东云智科技有限公司", cnResult.company)
        assertEquals("售后服务团队", cnResult.department)
        assertEquals("运营设计师", cnResult.title)
        assertEquals("周", cnResult.lastName)
        assertEquals("明远", cnResult.firstName)
        assertEquals("m.zhou@huadong-example.cn", cnResult.email)
    }
}
