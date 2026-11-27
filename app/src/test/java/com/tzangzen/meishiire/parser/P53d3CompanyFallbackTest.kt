package com.tzangzen.meishiire.parser

import com.tzangzen.meishiire.OcrLine
import com.tzangzen.meishiire.OcrParser
import org.junit.Assert.assertEquals
import org.junit.Test

class P53d3CompanyFallbackTest {

    @Test
    fun testEnglishNoSuffixCompanyFullCard() {
        val lines = listOf(
            OcrLine(text = "Northbridge Robotics", left = 80, top = 40, right = 720, bottom = 130),
            OcrLine(text = "Engineering Division", left = 80, top = 160, right = 360, bottom = 190),
            OcrLine(text = "Senior Manager", left = 80, top = 200, right = 310, bottom = 230),
            OcrLine(text = "Daniel Carter", left = 80, top = 250, right = 420, bottom = 305),
            OcrLine(text = "daniel.carter@example.com", left = 80, top = 330, right = 460, bottom = 355),
            OcrLine(text = "TEL +1 555 234 5678", left = 80, top = 370, right = 360, bottom = 395),
            OcrLine(text = "500 Market Street, Suite 400", left = 80, top = 410, right = 540, bottom = 435)
        )
        val result = OcrParser.parse(lines, preferredLang = "en")
        assertEquals("Northbridge Robotics", result.company)
        assertEquals("Carter", result.lastName)
        assertEquals("Daniel", result.firstName)
        assertEquals("daniel.carter@example.com", result.email)
    }

    @Test
    fun testJapaneseNoSuffixCompany() {
        val lines = listOf(
            OcrLine(text = "蒼穹ロボティクス", left = 80, top = 50, right = 560, bottom = 130),
            OcrLine(text = "開発本部", left = 80, top = 160, right = 240, bottom = 190),
            OcrLine(text = "部長", left = 80, top = 200, right = 180, bottom = 230),
            OcrLine(text = "高橋 誠", left = 80, top = 250, right = 340, bottom = 310),
            OcrLine(text = "makoto.takahashi@example.jp", left = 80, top = 340, right = 480, bottom = 365),
            OcrLine(text = "TEL 03-5555-0123", left = 80, top = 380, right = 340, bottom = 405)
        )
        val result = OcrParser.parse(lines, preferredLang = "ja")
        assertEquals("蒼穹ロボティクス", result.company)
        assertEquals("高橋", result.lastName)
        assertEquals("誠", result.firstName)
    }

    @Test
    fun testSimplifiedChineseNoSuffixCompany() {
        val lines = listOf(
            OcrLine(text = "启明智造科技", left = 80, top = 50, right = 520, bottom = 130),
            OcrLine(text = "研发中心", left = 80, top = 160, right = 240, bottom = 190),
            OcrLine(text = "产品总监", left = 80, top = 200, right = 240, bottom = 230),
            OcrLine(text = "林志远", left = 80, top = 250, right = 320, bottom = 310),
            OcrLine(text = "zhiyuan.lin@example.cn", left = 80, top = 340, right = 460, bottom = 365),
            OcrLine(text = "手机: +86 138 0013 8000", left = 80, top = 380, right = 420, bottom = 405)
        )
        val result = OcrParser.parse(lines, preferredLang = "zh-CN")
        assertEquals("启明智造科技", result.company)
        assertEquals("林", result.lastName)
        assertEquals("志远", result.firstName)
    }

    @Test
    fun testTraditionalChineseNoSuffixCompany() {
        val lines = listOf(
            OcrLine(text = "晨光雲端數位", left = 80, top = 50, right = 520, bottom = 130),
            OcrLine(text = "技術研發處", left = 80, top = 160, right = 260, bottom = 190),
            OcrLine(text = "資深經理", left = 80, top = 200, right = 240, bottom = 230),
            OcrLine(text = "陳怡君", left = 80, top = 250, right = 320, bottom = 310),
            OcrLine(text = "yijun.chen@example.tw", left = 80, top = 340, right = 460, bottom = 365),
            OcrLine(text = "TEL +886 2 5555 0144", left = 80, top = 380, right = 420, bottom = 405)
        )
        val result = OcrParser.parse(lines, preferredLang = "zh-TW")
        assertEquals("晨光雲端數位", result.company)
        assertEquals("陳", result.lastName)
        assertEquals("怡君", result.firstName)
    }

    @Test
    fun testSloganWithPeriodNotSelectedAsCompany() {
        val withCompany = listOf(
            OcrLine(text = "Horizon Dynamics", left = 80, top = 50, right = 600, bottom = 120),
            OcrLine(text = "Empowering sustainable growth.", left = 80, top = 130, right = 460, bottom = 150),
            OcrLine(text = "Hannah Brooks", left = 80, top = 180, right = 420, bottom = 230),
            OcrLine(text = "hannah.brooks@example.com", left = 80, top = 260, right = 480, bottom = 280),
            OcrLine(text = "+1 555 019 8822", left = 80, top = 300, right = 340, bottom = 320)
        )
        val resWithCompany = OcrParser.parse(withCompany, preferredLang = "en")
        assertEquals("Horizon Dynamics", resWithCompany.company)

        val sloganOnly = listOf(
            OcrLine(text = "Empowering sustainable growth.", left = 80, top = 130, right = 460, bottom = 150),
            OcrLine(text = "Hannah Brooks", left = 80, top = 180, right = 420, bottom = 230),
            OcrLine(text = "hannah.brooks@example.com", left = 80, top = 260, right = 480, bottom = 280),
            OcrLine(text = "+1 555 019 8822", left = 80, top = 300, right = 340, bottom = 320)
        )
        val resSloganOnly = OcrParser.parse(sloganOnly, preferredLang = "en")
        assertEquals("", resSloganOnly.company)
    }

    @Test
    fun testNegativeOnlyNameEmailPhone() {
        val lines = listOf(
            OcrLine(text = "Claire Bennett", left = 80, top = 100, right = 420, bottom = 160),
            OcrLine(text = "claire.bennett@example.com", left = 80, top = 200, right = 480, bottom = 225),
            OcrLine(text = "+44 20 7946 0192", left = 80, top = 240, right = 360, bottom = 265)
        )
        val result = OcrParser.parse(lines, preferredLang = "en")
        assertEquals("", result.company)
        assertEquals("Bennett", result.lastName)
        assertEquals("Claire", result.firstName)
    }

    @Test
    fun testWithLegalSuffixUsesPrimaryExtractor() {
        val lines = listOf(
            OcrLine(text = "Meridian Systems Co., Ltd.", left = 80, top = 50, right = 540, bottom = 80),
            OcrLine(text = "Engineering Department", left = 80, top = 100, right = 380, bottom = 130),
            OcrLine(text = "Ryan Foster", left = 80, top = 160, right = 420, bottom = 220),
            OcrLine(text = "ryan.foster@example.com", left = 80, top = 240, right = 460, bottom = 260),
            OcrLine(text = "+1 555 014 7700", left = 80, top = 280, right = 340, bottom = 300)
        )
        val result = OcrParser.parse(lines, preferredLang = "en")
        assertEquals("Meridian Systems Co., Ltd.", result.company)
        assertEquals(listOf(0), result.sourceLines["company"])
    }

    @Test
    fun testPlainTextWithoutLayoutHeightZeroSelectsSmallestIndex() {
        val rawText = """
            Vertex Foundry
            Regional Manager
            Owen Taylor
            owen.taylor@example.com
            +1 555 018 4411
            Precision Craft
        """.trimIndent()
        val result = OcrParser.parse(rawText, preferredLang = "en")
        assertEquals("Vertex Foundry", result.company)
        assertEquals("Taylor", result.lastName)
        assertEquals("Owen", result.firstName)
    }

    @Test
    fun testTwoWordEnglishNoSuffixCompanyWithEnglishName() {
        val lines = listOf(
            OcrLine(text = "Apex Studio", left = 80, top = 50, right = 420, bottom = 100),
            OcrLine(text = "Senior Manager", left = 80, top = 120, right = 320, bottom = 145),
            OcrLine(text = "Ethan Brooks", left = 80, top = 170, right = 460, bottom = 235),
            OcrLine(text = "ethan.brooks@example.com", left = 80, top = 260, right = 480, bottom = 280),
            OcrLine(text = "+1 555 012 3344", left = 80, top = 290, right = 340, bottom = 310)
        )
        val result = OcrParser.parse(lines, preferredLang = "en")
        assertEquals("Apex Studio", result.company)
        assertEquals("Brooks", result.lastName)
        assertEquals("Ethan", result.firstName)
    }

    @Test
    fun testCjkNameWithRomajiSublineAndNoCompany() {
        val lines = listOf(
            OcrLine(text = "佐藤 健太", left = 80, top = 100, right = 380, bottom = 160),
            OcrLine(text = "Kenta Sato", left = 80, top = 170, right = 320, bottom = 200),
            OcrLine(text = "営業部", left = 80, top = 220, right = 200, bottom = 245),
            OcrLine(text = "kenta.sato@example.jp", left = 80, top = 260, right = 440, bottom = 280),
            OcrLine(text = "TEL 03-5555-0199", left = 80, top = 300, right = 340, bottom = 320)
        )
        val result = OcrParser.parse(lines, preferredLang = "ja")
        assertEquals("", result.company)
        assertEquals("佐藤", result.lastName)
        assertEquals("健太", result.firstName)
    }

    @Test
    fun testNameExtractorUnchangedWhenCompanyEmpty() {
        val jaCtx = ParsingContext(
            allLines = listOf(
                IndexedLine(index = 0, raw = "さとう けんた", norm = "さとう けんた", height = 22),
                IndexedLine(index = 1, raw = "佐藤 健太", norm = "佐藤 健太", height = 56),
                IndexedLine(index = 2, raw = "Kenta Sato", norm = "Kenta Sato", height = 26)
            ),
            preferredLang = "ja"
        )
        val jaRes = NameExtractor.extract(jaCtx, company = "")
        assertEquals("佐藤", jaRes.lastName)
        assertEquals("健太", jaRes.firstName)
        assertEquals("さとう", jaRes.lastNameKana)
        assertEquals("けんた", jaRes.firstNameKana)

        val enCtx = ParsingContext(
            allLines = listOf(
                IndexedLine(index = 0, raw = "Apex Studio", norm = "Apex Studio", height = 45),
                IndexedLine(index = 1, raw = "Ethan Brooks", norm = "Ethan Brooks", height = 60)
            ),
            preferredLang = "en"
        )
        val enRes = NameExtractor.extract(enCtx, company = "")
        assertEquals("Brooks", enRes.lastName)
        assertEquals("Ethan", enRes.firstName)
    }
}
