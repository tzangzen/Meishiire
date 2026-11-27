package com.tzangzen.meishiire.parser

import com.tzangzen.meishiire.OcrLine
import com.tzangzen.meishiire.OcrParser
import com.tzangzen.meishiire.util.OcrRecognizerManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class P52NonJaRulesTest {

    @Test
    fun testA1EnglishTrailingMultiWordTitle() {
        val ctx = ParsingContext(
            allLines = listOf(
                IndexedLine(
                    index = 0,
                    raw = "Global Operations Managing Director",
                    norm = "Global Operations Managing Director",
                    height = 30
                )
            ),
            preferredLang = "en"
        )
        val res = DeptTitleExtractor.extract(ctx)
        assertEquals("Global Operations", res.department)
        assertEquals(listOf("Managing Director"), res.titles)
    }

    @Test
    fun testA2EnglishTitlePhraseAndPipeSeparated() {
        assertTrue(DeptTitleExtractor.isSingleWholeTitle("Head of Compliance", "en"))

        val lineRes = DeptTitleExtractor.parseDepartmentAndTitlesFromLine(
            "Cloud Infrastructure | Senior Solutions Architect",
            "en"
        )
        assertEquals("Cloud Infrastructure", lineRes?.first)
        assertEquals(listOf("Senior Solutions Architect"), lineRes?.second)
    }

    @Test
    fun testA3Case166AdjacentDepartmentWithCoordinates() {
        // 7 行坐标取自 app/src/test/resources/eval/ocr_inputs/case_166_ocr.json
        val lines = listOf(
            OcrLine(text = "OmniHealth Diagnostics Inc.", left = 132, top = 99, right = 822, bottom = 152),
            OcrLine(text = "Mergers & Acquisitions", left = 133, top = 355, right = 420, bottom = 386),
            OcrLine(text = "Head of Compliance", left = 132, top = 401, right = 423, bottom = 432),
            OcrLine(text = "James Wright", left = 132, top = 435, right = 627, bottom = 513),
            OcrLine(text = "TEL +44 20 7946 4818", left = 131, top = 661, right = 391, bottom = 680),
            OcrLine(text = "MAIL james.wright@example.com", left = 133, top = 699, right = 537, bottom = 726),
            OcrLine(text = "1Canada Square, Canary Whar氏 London E145AA, United Kingdom", left = 132, top = 739, right = 926, bottom = 766)
        )
        val result = OcrParser.parse(lines, preferredLang = "en")
        assertEquals("Mergers & Acquisitions", result.department)
        assertEquals("Head of Compliance", result.title)
        assertEquals("Wright", result.lastName)
        assertEquals("James", result.firstName)
    }

    @Test
    fun testB1TraditionalChineseTitleSuffixes() {
        val spaceRes = DeptTitleExtractor.parseDepartmentAndTitlesFromLine("技術研發處 業務協理", "zh-TW")
        assertEquals("技術研發處", spaceRes?.first)
        assertEquals(listOf("業務協理"), spaceRes?.second)

        val pipeRes = DeptTitleExtractor.parseDepartmentAndTitlesFromLine("商務拓展部|董事總經理", "zh-TW")
        assertEquals("商務拓展部", pipeRes?.first)
        assertEquals(listOf("董事總經理"), pipeRes?.second)
    }

    @Test
    fun testB2SimplifiedChineseCenterDepartment() {
        assertTrue(DeptTitleExtractor.isDepartmentPhrase("海外业务拓展中心", "zh-CN"))
    }

    @Test
    fun testCSameLinePhoneAndEmail() {
        val phoneOnly = OcrParser.parse(
            listOf(OcrLine(text = "+65 6789 4841")),
            preferredLang = "en"
        )
        val combined = OcrParser.parse(
            listOf(
                OcrLine(text = "Alexander Evans", top = 100, bottom = 160),
                OcrLine(text = "+65 6789 4841 | alexander.evans@example.com", top = 200, bottom = 230)
            ),
            preferredLang = "en"
        )
        assertEquals("alexander.evans@example.com", combined.email)
        assertTrue(phoneOnly.phoneMain.isNotEmpty())
        assertEquals(phoneOnly.phoneMain, combined.phoneMain)
    }

    @Test
    fun testDChineseMergeOcrLinesKanaThreshold() {
        // 用例 1：辅行仅 1 个假名「き」（1/8 = 0.125 < 0.3 且 < 2），保留中文主行
        val pri1 = listOf(OcrLine(text = "战略研发部 运营总监", left = 100, top = 200, right = 500, bottom = 240))
        val sec1 = listOf(OcrLine(text = "成略研报部 近き息", left = 100, top = 200, right = 500, bottom = 240))
        val merged1 = OcrRecognizerManager.mergeOcrLines(pri1, sec1, primaryIsChinese = true)
        assertEquals(1, merged1.size)
        assertEquals("战略研发部 运营总监", merged1[0].text)

        // 用例 2：辅行「サンプル株式会社」含 4 个假名（4/8 = 0.5 >= 0.3 且 >= 2），改用日文辅行
        val pri2 = listOf(OcrLine(text = "乱码汉字株式会社", left = 100, top = 100, right = 500, bottom = 140))
        val sec2 = listOf(OcrLine(text = "サンプル株式会社", left = 100, top = 100, right = 500, bottom = 140))
        val merged2 = OcrRecognizerManager.mergeOcrLines(pri2, sec2, primaryIsChinese = true)
        assertEquals(1, merged2.size)
        assertEquals("サンプル株式会社", merged2[0].text)
    }

    @Test
    fun testJapaneseBehaviorUnchanged() {
        /*
         * 改前逻辑推演依据（源自改前 read_file 读取的 DeptTitleExtractor.kt 与 OrgDictionaries.kt）：
         * 1. "営業部 部長" (preferredLang = "ja")：
         *    DeptTitleExtractor.parseDepartmentAndTitlesFromLine (改前 L133-L149) 按空格拆分为 ["営業部", "部長"]，
         *    从行尾往前调用 isTitleToken："部長" 命中 OrgDictionaries.TITLE_KEYWORDS (L56)，splitPos=1；
         *    deptCandidate="営業部" 命中 OrgDictionaries.DEPARTMENT_KEYWORDS (L20) -> department="営業部", title="部長"。
         * 2. "Global Operations Managing Director" (preferredLang = "ja")：
         *    改前 DeptTitleExtractor.parseDepartmentAndTitlesFromLine (L133-L149) 按空格拆分为
         *    ["Global", "Operations", "Managing", "Director"]，仅逐词调用 isTitleToken 从行尾剥离：
         *    "Director" 命中 TITLE_KEYWORDS (L68)，"Managing" 单独不在 TITLE_KEYWORDS 中，循环在 splitPos=3 停止；
         *    deptCandidate="Global Operations Managing" 因包含单词 "Operations" (DEPARTMENT_KEYWORDS L26) 命中 isDepartmentPhrase (L208)，
         *    故改前输出为 department="Global Operations Managing", title="Director"。
         *    同时 NameExtractor.isLikelyStandalonePersonName (L154) 因长度 33 > 25 返回 false，不拦截该行。
         */
        val jaRes = OcrParser.parse("営業部 部長", preferredLang = "ja")
        assertEquals("営業部", jaRes.department)
        assertEquals("部長", jaRes.title)

        val enLineUnderJa = OcrParser.parse("Global Operations Managing Director", preferredLang = "ja")
        assertEquals("Global Operations Managing", enLineUnderJa.department)
        assertEquals("Director", enLineUnderJa.title)
    }
}
