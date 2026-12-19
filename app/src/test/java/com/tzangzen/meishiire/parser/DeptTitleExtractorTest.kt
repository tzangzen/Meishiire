package com.tzangzen.meishiire.parser
import com.tzangzen.meishiire.OcrParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
class DeptTitleExtractorTest {
    private fun makeContext(text: String): ParsingContext {
        val targetLine = IndexedLine(index = 0, raw = text, norm = text, height = 20)
        val nameLine = IndexedLine(index = 1, raw = "山田太郎", norm = "山田太郎", height = 40)
        return ParsingContext(allLines = listOf(targetLine, nameLine), preferredLang = "ja")
    }
    // 正例 1: 新加坡地址含 Centre (旧代码失败，新代码通过)
    @Test fun testSingaporeAddressWithCentreInterference() {
        val ctx = makeContext("15 Pioneer Road North, #02-08 Jurong Industrial Centre, Singapore 628464")
        val res = DeptTitleExtractor.extract(ctx)
        assertEquals("", res.department)
        assertTrue("地址干扰行应被标记为已消耗", ctx.isConsumed(0))
    }
    // 正例 2: 香港地址含 1803室 (旧代码失败，新代码通过)
    @Test fun testHongKongAddressWithRoomInterference() {
        val ctx = makeContext("香港灣仔駱克道88號駱克商業大廈18樓1803室")
        val res = DeptTitleExtractor.extract(ctx)
        assertEquals("", res.department)
        assertTrue("地址干扰行应被标记为已消耗", ctx.isConsumed(0))
    }
    // 负例 1: 不足 3 位室 (旧代码与新代码均通过)
    @Test fun testDepartmentWithRoomUnderThreeDigits() {
        assertEquals("開発2室", DeptTitleExtractor.extract(makeContext("開発2室")).department)
    }
    // 负例 2: 数字前缀部门 (旧代码与新代码均通过)
    @Test fun testDepartmentWithNumberPrefix() {
        assertEquals("第2営業部", DeptTitleExtractor.extract(makeContext("第2営業部")).department)
    }
    // 负例 3: 复合部门与职务 (旧代码与新代码均通过)
    @Test fun testDepartmentWithCompoundTitle() {
        val res = DeptTitleExtractor.extract(makeContext("海外事業推進室|部長"))
        assertEquals("海外事業推進室", res.department)
        assertEquals(listOf("部長"), res.titles)
    }
    // 负例 4: 楼层加职务例外 (旧代码与新代码均通过)
    @Test fun testMixedLineWithFloorAndTitleException() {
        val res = DeptTitleExtractor.extract(makeContext("14楼 営業部 部長"))
        assertEquals("14楼 営業部", res.department)
        assertEquals(listOf("部長"), res.titles)
    }
    // 负例 5: #数字无连字符 (旧代码与新代码均通过)
    @Test fun testDepartmentWithHashNumberWithoutHyphen() {
        assertEquals("Team #3", DeptTitleExtractor.extract(makeContext("Team #3")).department)
    }

    // (a) 现状记录，非最终标准
    @Test fun testDepartmentSlashSeparatedWithSpaces() {
        val res = DeptTitleExtractor.extract(makeContext("営業部 / 開発第一課"))
        assertEquals("営業部 開発第一課", res.department)
        assertTrue(res.titles.isEmpty())
    }

    // (b) 现状记录，非最终标准
    @Test fun testDepartmentSlashSeparatedDense() {
        val res = DeptTitleExtractor.extract(makeContext("技術本部/開発部"))
        assertEquals("技術本部 開発部", res.department)
        assertTrue(res.titles.isEmpty())
    }

    // (c) 现状记录，非最终标准
    @Test fun testDepartmentCommaSeparated() {
        val res = DeptTitleExtractor.extract(makeContext("企画部、海外事業室"))
        assertEquals("企画部 海外事業室", res.department)
        assertTrue(res.titles.isEmpty())
    }

    // (d) 经理, 市场部
    @Test fun testTitleCommaDepartment() {
        val res = DeptTitleExtractor.extract(makeContext("经理, 市场部"))
        assertEquals("市场部", res.department)
        assertEquals(listOf("经理"), res.titles)
    }

    // (e) 双行回归: 真实部门保留，地址干扰行被过滤并消费
    @Test fun testMultiLineDepartmentWithAddressInterference() {
        val deptLine = IndexedLine(index = 0, raw = "亞太區業務發展部 部長", norm = "亞太區業務發展部 部長", height = 20)
        val addrLine = IndexedLine(index = 1, raw = "香港銅鑼灣告士打道311號皇室大廈26樓2608室", norm = "香港銅鑼灣告士打道311號皇室大廈26樓2608室", height = 20)
        val nameLine = IndexedLine(index = 2, raw = "山田太郎", norm = "山田太郎", height = 40)
        val ctx = ParsingContext(allLines = listOf(deptLine, addrLine, nameLine), preferredLang = "ja")
        val res = DeptTitleExtractor.extract(ctx)
        assertEquals("亞太區業務發展部", res.department)
        assertEquals(listOf("部長"), res.titles)
        assertTrue("真实部门行应被标记为已消耗", ctx.isConsumed(0))
        assertTrue("地址干扰行应被标记为已消耗", ctx.isConsumed(1))
    }

    private fun makeContextWithLang(text: String, preferredLang: String): ParsingContext {
        val targetLine = IndexedLine(index = 0, raw = text, norm = text, height = 20)
        val nameLine = IndexedLine(index = 1, raw = "James Wright", norm = "James Wright", height = 40)
        return ParsingContext(allLines = listOf(targetLine, nameLine), preferredLang = preferredLang)
    }

    @Test fun testEnglishTrailingMultiWordTitle() {
        val res = DeptTitleExtractor.extract(makeContextWithLang("Global Operations Managing Director", "en"))
        assertEquals("Global Operations", res.department)
        assertEquals(listOf("Managing Director"), res.titles)
    }

    @Test fun testEnglishHeadOfComplianceTitle() {
        assertTrue(DeptTitleExtractor.isSingleWholeTitle("Head of Compliance", "en"))
        val res = DeptTitleExtractor.extract(makeContextWithLang("Head of Compliance", "en"))
        assertEquals("", res.department)
        assertEquals(listOf("Head of Compliance"), res.titles)
    }

    @Test fun testEnglishPipeSeparatedDeptAndLooseTitle() {
        val res = DeptTitleExtractor.extract(makeContextWithLang("Cloud Infrastructure | Senior Solutions Architect", "en"))
        assertEquals("Cloud Infrastructure", res.department)
        assertEquals(listOf("Senior Solutions Architect"), res.titles)
    }

    @Test fun testTraditionalChineseDeptAndTitleSuffix() {
        val res = DeptTitleExtractor.extract(makeContextWithLang("技術研發處 業務協理", "zh-TW"))
        assertEquals("技術研發處", res.department)
        assertEquals(listOf("業務協理"), res.titles)

        val pipeRes = DeptTitleExtractor.extract(makeContextWithLang("商務拓展部|董事總經理", "zh-TW"))
        assertEquals("商務拓展部", pipeRes.department)
        assertEquals(listOf("董事總經理"), pipeRes.titles)
    }

    @Test fun testSimplifiedChineseCenterDepartment() {
        assertTrue(DeptTitleExtractor.isDepartmentPhrase("海外业务拓展中心", "zh-CN"))
        val res = DeptTitleExtractor.extract(makeContextWithLang("海外业务拓展中心", "zh-CN"))
        assertEquals("海外业务拓展中心", res.department)
        assertTrue(res.titles.isEmpty())
    }

    @Test fun testJapaneseCompoundSingleWholeTitles() {
        val titles = listOf("人事課長", "総務室長", "技術マネージャー", "経理主任")
        for (title in titles) {
            assertTrue("应识别为日文复合职衔: $title", DeptTitleExtractor.isSingleWholeTitle(title, "ja"))
            val res = DeptTitleExtractor.extract(makeContext(title))
            assertEquals("", res.department)
            assertEquals(listOf(title), res.titles)
        }
    }

    @Test fun testJapaneseMiddleDotMultipleTitles() {
        val res = DeptTitleExtractor.extract(makeContext("企画主任·マネージャー"))
        assertEquals("", res.department)
        assertEquals(listOf("企画主任", "マネージャー"), res.titles)
    }

    @Test fun testJapaneseMultiLineTitles() {
        val titleLine1 = IndexedLine(index = 0, raw = "課長", norm = "課長", height = 20)
        val titleLine2 = IndexedLine(index = 1, raw = "品質課長", norm = "品質課長", height = 20)
        val nameLine = IndexedLine(index = 2, raw = "山田太郎", norm = "山田太郎", height = 40)
        val ctx = ParsingContext(allLines = listOf(titleLine1, titleLine2, nameLine), preferredLang = "ja")
        val res = DeptTitleExtractor.extract(ctx)
        assertEquals("", res.department)
        assertEquals(listOf("課長", "品質課長"), res.titles)
    }

    @Test fun testJapaneseCompoundTitleNegatives() {
        for (nonTitle in listOf("営業部", "営業課", "株式会社サンプル", "東京都千代田区", "山田太郎")) {
            assertFalse("不应误判为日文职衔: $nonTitle", DeptTitleExtractor.isSingleWholeTitle(nonTitle, "ja"))
        }

        val deptRes1 = DeptTitleExtractor.extract(makeContext("営業部"))
        assertEquals("営業部", deptRes1.department)
        assertTrue(deptRes1.titles.isEmpty())

        val deptRes2 = DeptTitleExtractor.extract(makeContext("営業課"))
        assertEquals("営業課", deptRes2.department)
        assertTrue(deptRes2.titles.isEmpty())

        for (nonOrgTitle in listOf("株式会社サンプル", "東京都千代田区", "山田太郎")) {
            val res = DeptTitleExtractor.extract(makeContext(nonOrgTitle))
            assertEquals("", res.department)
            assertTrue(res.titles.isEmpty())
        }
    }

    @Test fun testJapaneseCompanyKeywordDepartment() {
        val lineRes = DeptTitleExtractor.parseDepartmentAndTitlesFromLine("車両カンパニー", "ja")
        assertEquals("車両カンパニー", lineRes?.first)

        val parseRes = OcrParser.parse(
            "川崎重工業株式会社\n車両カンパニー\n生産本部\n生産技術部\n担当部長\n山田 太郎",
            "ja"
        )
        assertEquals("川崎重工業株式会社", parseRes.company)
        assertTrue(parseRes.department.contains("車両カンパニー"))
    }

    @Test fun testJaGluedDeptTitleSplit() {
        val r1 = OcrParser.parse("関西事業部\n業務部資材課課長\n山田 太郎", "ja")
        assertEquals("関西事業部 業務部 資材課", r1.department)
        assertEquals("課長", r1.title)

        val r2 = OcrParser.parse("営業本部\nアフターセールス部課長\n山田 太郎", "ja")
        assertTrue(r2.department.contains("アフターセールス部"))
        assertEquals("課長", r2.title)

        val r3 = OcrParser.parse("営業部長\n山田 太郎", "ja")
        assertEquals("営業部長", r3.title)
        assertEquals("", r3.department)

        val r4 = OcrParser.parse("人事課専任\n山田 太郎", "ja")
        assertTrue(r4.department.contains("人事課"))
        assertEquals("専任", r4.title)

        val r5 = OcrParser.parse("購買部資材課担当課長\n山田 太郎", "ja")
        assertEquals("購買部 資材課", r5.department)
        assertEquals("担当課長", r5.title)

        val r6 = OcrParser.parse("取締役経理部部長\n山田 太郎", "ja")
        assertEquals("取締役経理部部長", r6.title)
        assertEquals("", r6.department)
    }

    @Test fun pt48tKenContinuationKeptAfterTitle() {
        val result = OcrParser.parse("執行役員\n事業統括本部CI事業統括\n兼 CI 技術本部長\n山田 太郎", "ja")
        assertTrue(result.title.replace(Regex("""\s+"""), "").contains("兼CI技術本部長"))
    }

    @Test fun pt48tKenContinuationWithoutPriorLineIgnored() {
        val result = OcrParser.parse("兼 CI 技術本部長\n山田 太郎", "ja")
        assertFalse(result.title.replace(Regex("""\s+"""), "").contains("兼CI技術本部長"))
    }

    @Test fun pt48tKenAddressLikeLineDropped() {
        val result = OcrParser.parse("部長\n兼東京都港区虎門\n山田 太郎", "ja")
        assertFalse(result.title.contains("港区"))
    }
}
