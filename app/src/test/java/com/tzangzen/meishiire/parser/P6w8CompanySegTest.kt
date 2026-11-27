package com.tzangzen.meishiire.parser

import com.tzangzen.meishiire.OcrLine
import com.tzangzen.meishiire.OcrParser
import org.junit.Assert.assertEquals
import org.junit.Test

class P6w8CompanySegTest {

    private fun ctx(vararg specs: Pair<String, Int>, lang: String = "zh-CN"): ParsingContext {
        val lines = specs.mapIndexed { idx, (text, h) ->
            IndexedLine(index = idx, raw = text, norm = text, height = h)
        }
        return ParsingContext(lines, lang).apply {
            lines.forEach { recordSource("department", it.index) }
        }
    }

    private fun backfill(c: ParsingContext, dept: String, company: String = "") =
        CompanyExtractor.backfillFromDepartment(c, company, dept)

    @Test
    fun testCompanyFirst() {
        val c = ctx("华北应急救援队" to 50, "仓储作业队" to 30)
        assertEquals(Pair("华北应急救援队", "仓储作业队"), backfill(c, "华北应急救援队 仓储作业队"))
        val src = c.buildResult().sourceLines
        assertEquals(listOf(0), src["company"])
        assertEquals(listOf(1), src["department"])
    }

    @Test
    fun testCompanySecond() {
        val c = ctx("仓储作业队" to 30, "华北应急救援队" to 50)
        assertEquals(Pair("华北应急救援队", "仓储作业队"), backfill(c, "仓储作业队 华北应急救援队"))
        val src = c.buildResult().sourceLines
        assertEquals(listOf(1), src["company"])
        assertEquals(listOf(0), src["department"])
    }

    @Test
    fun testDepartmentWithDigitsZhCnAndZhTw() {
        val cn = ctx("东岸水文站" to 38, "港務作业队1" to 25, lang = "zh-CN")
        assertEquals(Pair("东岸水文站", "港務作业队1"), backfill(cn, "东岸水文站 港務作业队1"))
        val tw = ctx("東岸水文站" to 38, "港務作業隊1" to 25, lang = "zh-TW")
        assertEquals(Pair("東岸水文站", "港務作業隊1"), backfill(tw, "東岸水文站 港務作業隊1"))
    }

    @Test
    fun testTiedOrZeroHeightKept() {
        val tied = ctx("华北应急救援队" to 40, "仓储作业队" to 40)
        assertEquals(Pair("", "华北应急救援队 仓储作业队"), backfill(tied, "华北应急救援队 仓储作业队"))
        assertEquals(listOf(0, 1), tied.buildResult().sourceLines["department"])

        val zero = ctx("华北应急救援队" to 0, "仓储作业队" to 0)
        assertEquals(Pair("", "华北应急救援队 仓储作业队"), backfill(zero, "华北应急救援队 仓储作业队"))
    }

    @Test
    fun testNonEligibleOrLowerCandidateKept() {
        val shortPrefix = ctx("北京站" to 50, "仓储作业队" to 30)
        assertEquals(Pair("", "北京站 仓储作业队"), backfill(shortPrefix, "北京站 仓储作业队"))

        val teamSuffix = ctx("售后服务团队" to 50, "华北应急救援队" to 30)
        assertEquals(Pair("", "售后服务团队 华北应急救援队"), backfill(teamSuffix, "售后服务团队 华北应急救援队"))
    }

    @Test
    fun testGuardsAndMissingSourceLineKept() {
        val hasCompany = ctx("华北应急救援队" to 50, "仓储作业队" to 30)
        assertEquals(
            Pair("启明智造有限公司", "华北应急救援队 仓储作业队"),
            backfill(hasCompany, "华北应急救援队 仓储作业队", company = "启明智造有限公司")
        )
        val ja = ctx("华北应急救援队" to 50, "仓储作业队" to 30, lang = "ja")
        assertEquals(Pair("", "华北应急救援队 仓储作业队"), backfill(ja, "华北应急救援队 仓储作业队"))
        val en = ctx("华北应急救援队" to 50, "仓储作业队" to 30, lang = "en")
        assertEquals(Pair("", "华北应急救援队 仓储作业队"), backfill(en, "华北应急救援队 仓储作业队"))
        val missing = ctx("华北应急救援队" to 50)
        assertEquals(Pair("", "华北应急救援队 仓储作业队"), backfill(missing, "华北应急救援队 仓储作业队"))
    }

    @Test
    fun testSingleSegmentBehaviorUnchanged() {
        val match = ctx("华北应急救援队" to 50)
        assertEquals(Pair("华北应急救援队", ""), backfill(match, "华北应急救援队"))
        val skip = ctx("北京站" to 50)
        assertEquals(Pair("", "北京站"), backfill(skip, "北京站"))
    }

    @Test
    fun testOcrParserIntegrationS53n0267() {
        val lines = listOf(
            OcrLine(text = "北辰施工队", left = 1192, top = 160, right = 1380, bottom = 203),
            OcrLine(text = "工艺大队长", left = 1269, top = 293, right = 1387, bottom = 321),
            OcrLine(text = "仓储作业队", left = 1270, top = 322, right = 1389, bottom = 354),
            OcrLine(text = "赵明远", left = 1211, top = 387, right = 1394, bottom = 454),
            OcrLine(text = "Tel. 010-00000000", left = 1217, top = 566, right = 1407, bottom = 593),
            OcrLine(text = "E-mail: zhaomy@example.cn", left = 1051, top = 599, right = 1408, bottom = 633),
            OcrLine(text = "北京市朝阳区示例路1号示例大厦5层", left = 957, top = 628, right = 1410, bottom = 672)
        )
        val result = OcrParser.parse(lines, preferredLang = "zh-CN")
        assertEquals("北辰施工队", result.company)
        assertEquals("仓储作业队", result.department)
    }
}
