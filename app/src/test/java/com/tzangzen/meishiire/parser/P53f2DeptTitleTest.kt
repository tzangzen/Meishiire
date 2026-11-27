package com.tzangzen.meishiire.parser

import com.tzangzen.meishiire.OcrLine
import com.tzangzen.meishiire.OcrParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class P53f2DeptTitleTest {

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
        val zhRes = DeptTitleExtractor.extract(makeContext("先进材料研究院", "zh-CN"))
        assertEquals("先进材料研究院", zhRes.department)
        assertTrue(zhRes.titles.isEmpty())

        val jaRes = DeptTitleExtractor.extract(makeContext("開発部門", "ja"))
        assertEquals("開発部門", jaRes.department)
        assertTrue(jaRes.titles.isEmpty())

        for (enDept in listOf("Corporate Strategy", "Digital Development", "Corporate Sustainability")) {
            val enRes = DeptTitleExtractor.extract(makeContext(enDept, "en"))
            assertEquals(enDept, enRes.department)
            assertTrue(enRes.titles.isEmpty())
        }
    }

    @Test
    fun testNewTitleKeywordsAndSuffixes() {
        val zhCnRes = DeptTitleExtractor.extract(makeContext("资深专家", "zh-CN"))
        assertEquals("", zhCnRes.department)
        assertEquals(listOf("资深专家"), zhCnRes.titles)

        val zhTwRes = DeptTitleExtractor.extract(makeContext("首席分析師", "zh-TW"))
        assertEquals("", zhTwRes.department)
        assertEquals(listOf("首席分析師"), zhTwRes.titles)

        for (jaTitle in listOf(
            "開発ディレクター",
            "マーケティングディレクター",
            "クラウドエンジニア",
            "ビジネスコンサルタント",
            "シニアアドバイザー",
            "メディアプロデューサー"
        )) {
            val jaRes = DeptTitleExtractor.extract(makeContext(jaTitle, "ja"))
            assertEquals("", jaRes.department)
            assertEquals(listOf(jaTitle), jaRes.titles)
        }

        val enRes = DeptTitleExtractor.extract(makeContext("Global Director", "en"))
        assertEquals("", enRes.department)
        assertEquals(listOf("Global Director"), enRes.titles)
    }

    @Test
    fun testSameLineSeparatedAndCjkCompoundDeptTitle() {
        val zhDot = DeptTitleExtractor.extract(makeContext("华东大区处·高级总监", "zh-CN"))
        assertEquals("华东大区处", zhDot.department)
        assertEquals(listOf("高级总监"), zhDot.titles)

        val jaDot = DeptTitleExtractor.extract(makeContext("顧客支援課·課長", "ja"))
        assertEquals("顧客支援課", jaDot.department)
        assertEquals(listOf("課長"), jaDot.titles)

        val reversedDot = DeptTitleExtractor.extract(makeContext("首席经理·华东大区部", "zh-CN"))
        assertEquals("华东大区部", reversedDot.department)
        assertEquals(listOf("首席经理"), reversedDot.titles)

        val spaceAndDot = DeptTitleExtractor.extract(makeContext("數位金融組 區域顧問·副經理", "zh-TW"))
        assertEquals("數位金融組", spaceAndDot.department)
        assertEquals(listOf("區域顧問", "副經理"), spaceAndDot.titles)

        val leadingPipe = DeptTitleExtractor.extract(makeContext("|供應鏈組首席工程師", "zh-TW"))
        assertEquals("供應鏈組", leadingPipe.department)
        assertEquals(listOf("首席工程師"), leadingPipe.titles)

        val jaUnseparated = DeptTitleExtractor.extract(makeContext("情報システムセンター営業課長", "ja"))
        assertEquals("情報システムセンター", jaUnseparated.department)
        assertEquals(listOf("営業課長"), jaUnseparated.titles)

        val slashCombo = DeptTitleExtractor.extract(makeContext("先进材料研究院/特聘专家", "zh-CN"))
        assertEquals("先进材料研究院", slashCombo.department)
        assertEquals(listOf("特聘专家"), slashCombo.titles)
    }

    @Test
    fun testNegativesNotMisSplitOrMisclassified() {
        val katakanaDotDept = DeptTitleExtractor.extract(makeContext("セールス・マーケティング部", "ja"))
        assertEquals("セールス・マーケティング部", katakanaDotDept.department)
        assertTrue(katakanaDotDept.titles.isEmpty())

        val middleDotName = DeptTitleExtractor.extract(makeContext("ジョン・スミス", "ja"))
        assertEquals("", middleDotName.department)
        assertTrue(middleDotName.titles.isEmpty())

        // "部門" 不应被 "部" 切开
        val bumenDept = DeptTitleExtractor.extract(makeContext("技術部門マネージャー", "ja"))
        assertEquals("技術部門", bumenDept.department)
        assertEquals(listOf("マネージャー"), bumenDept.titles)

        val zhBumenTitle = DeptTitleExtractor.extract(makeContext("研发部门经理", "zh-CN"))
        assertFalse(zhBumenTitle.department == "研发部")
        assertEquals(listOf("研发部门经理"), zhBumenTitle.titles)

        // 无后缀公司名与地址行不应被误拆为部门/职位
        val nonDeptCompanies = listOf(
            "Apex Analytics" to "en",
            "量子ラボ" to "ja",
            "星辰科技" to "zh-CN"
        )
        for ((companyLine, lang) in nonDeptCompanies) {
            val res = DeptTitleExtractor.extract(makeContext(companyLine, lang))
            assertEquals("不应误识别无后缀公司名: $companyLine", "", res.department)
            assertTrue("不应误识别无后缀公司名职位: $companyLine", res.titles.isEmpty())
        }

        val addressLines = listOf(
            "東京都港区芝公園4-2-8" to "ja",
            "上海市浦东新区张江路188号" to "zh-CN",
            "150 Market Street, Suite 400" to "en"
        )
        for ((addrLine, lang) in addressLines) {
            val res = DeptTitleExtractor.extract(makeContext(addrLine, lang))
            assertEquals("不应误识别地址行: $addrLine", "", res.department)
            assertTrue("不应误识别地址行职位: $addrLine", res.titles.isEmpty())
        }
    }

    @Test
    fun testFullCardParseWithOcrParser() {
        val jaLines = listOf(
            OcrLine(text = "株式会社青葉テクノロジーズ", left = 60, top = 40, right = 680, bottom = 110),
            OcrLine(text = "情報システムセンター営業課長", left = 60, top = 140, right = 450, bottom = 170),
            OcrLine(text = "佐藤 健太", left = 60, top = 210, right = 340, bottom = 275),
            OcrLine(text = "k.sato@example.co.jp", left = 60, top = 310, right = 420, bottom = 335),
            OcrLine(text = "TEL 03-5555-1234", left = 60, top = 350, right = 380, bottom = 375),
            OcrLine(text = "東京都千代田区霞が関1-2-3", left = 60, top = 390, right = 540, bottom = 415)
        )
        val jaResult = OcrParser.parse(jaLines, preferredLang = "ja")
        assertEquals("株式会社青葉テクノロジーズ", jaResult.company)
        assertEquals("情報システムセンター", jaResult.department)
        assertEquals("営業課長", jaResult.title)
        assertEquals("佐藤", jaResult.lastName)
        assertEquals("健太", jaResult.firstName)
        assertEquals("k.sato@example.co.jp", jaResult.email)

        val twLines = listOf(
            OcrLine(text = "遠東數位科技股份有限公司", left = 60, top = 40, right = 680, bottom = 110),
            OcrLine(text = "|供應鏈組首席工程師", left = 60, top = 140, right = 420, bottom = 170),
            OcrLine(text = "陳 志遠", left = 60, top = 210, right = 300, bottom = 275),
            OcrLine(text = "TEL 02-2345-6789", left = 60, top = 310, right = 380, bottom = 335),
            OcrLine(text = "chen.zy@example.com", left = 60, top = 350, right = 440, bottom = 375),
            OcrLine(text = "台北市信義區松仁路99號10樓", left = 60, top = 390, right = 580, bottom = 415)
        )
        val twResult = OcrParser.parse(twLines, preferredLang = "zh-TW")
        assertEquals("遠東數位科技股份有限公司", twResult.company)
        assertEquals("供應鏈組", twResult.department)
        assertEquals("首席工程師", twResult.title)
        assertEquals("陳", twResult.lastName)
        assertEquals("志遠", twResult.firstName)
        assertEquals("chen.zy@example.com", twResult.email)
    }
}
