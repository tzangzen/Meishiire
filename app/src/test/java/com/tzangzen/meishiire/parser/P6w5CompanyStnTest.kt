package com.tzangzen.meishiire.parser

import com.tzangzen.meishiire.OcrLine
import com.tzangzen.meishiire.OcrParser
import org.junit.Assert.assertEquals
import org.junit.Test

class P6w5CompanyStnTest {

    private fun callBackfill(lang: String, company: String, dept: String): Pair<String, String> =
        CompanyExtractor.backfillFromDepartment(ParsingContext(emptyList(), lang), company, dept)

    @Test
    fun testBackfillMatches() {
        assertEquals(Pair("华北应急救援队", ""), callBackfill("zh-CN", "", "华北应急救援队"))
        assertEquals(Pair("華北應急救援隊", ""), callBackfill("zh-TW", "", "華北應急救援隊"))
        assertEquals(Pair("市应急监测站", ""), callBackfill("zh-CN", "", "市应急监测站"))
        assertEquals(Pair("区综合协调办", ""), callBackfill("zh-CN", "", "区综合协调办"))
    }

    @Test
    fun testBackfillSkippedCases() {
        assertEquals(Pair("启明智造有限公司", "华北应急救援队"), callBackfill("zh-CN", "启明智造有限公司", "华北应急救援队"))
        assertEquals(Pair("", "北京站"), callBackfill("zh-CN", "", "北京站"))
        assertEquals(Pair("", "监测站"), callBackfill("zh-CN", "", "监测站"))
        assertEquals(Pair("", "综合办"), callBackfill("zh-CN", "", "综合办"))
        assertEquals(Pair("", "售后服务团队"), callBackfill("zh-CN", "", "售后服务团队"))
        assertEquals(Pair("", "华北应急 救援队"), callBackfill("zh-CN", "", "华北应急 救援队"))
        assertEquals(Pair("", "销售部"), callBackfill("zh-CN", "", "销售部"))
        assertEquals(Pair("", "华北应急救援队"), callBackfill("ja", "", "华北应急救援队"))
        assertEquals(Pair("", "华北应急救援队"), callBackfill("en", "", "华北应急救援队"))
    }

    @Test
    fun testSourceLinesMovedAndPreserved() {
        val ctxMoved = ParsingContext(emptyList(), "zh-CN")
        ctxMoved.recordSource("department", 3)
        CompanyExtractor.backfillFromDepartment(ctxMoved, "", "华北应急救援队")
        val movedLines = ctxMoved.buildResult().sourceLines
        assertEquals(listOf(3), movedLines["company"])
        assertEquals(null, movedLines["department"])

        val ctxKept = ParsingContext(emptyList(), "zh-CN")
        ctxKept.recordSource("department", 3)
        CompanyExtractor.backfillFromDepartment(ctxKept, "", "北京站")
        val keptLines = ctxKept.buildResult().sourceLines
        assertEquals(listOf(3), keptLines["department"])
    }

    @Test
    fun testOcrParserIntegrationZhCn() {
        val lines = listOf(
            OcrLine(text = "华北应急救援队", left = 80, top = 50, right = 520, bottom = 130),
            OcrLine(text = "研发总监", left = 80, top = 160, right = 240, bottom = 190),
            OcrLine(text = "林志远", left = 80, top = 220, right = 320, bottom = 280),
            OcrLine(text = "zhiyuan.lin@example.cn", left = 80, top = 310, right = 460, bottom = 335),
            OcrLine(text = "手机: +86 138 0013 8000", left = 80, top = 350, right = 420, bottom = 375)
        )
        val result = OcrParser.parse(lines, preferredLang = "zh-CN")
        assertEquals("华北应急救援队", result.company)
        assertEquals("", result.department)
    }
}
