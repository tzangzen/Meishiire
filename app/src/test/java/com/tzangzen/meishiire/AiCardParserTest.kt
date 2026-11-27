package com.tzangzen.meishiire

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiCardParserTest {

    @Test
    fun testShouldTriggerAi_conditions() {
        val completeLines = listOf(
            OcrLine(text = "架空商事株式会社", top = 10, bottom = 40),
            OcrLine(text = "営業部長", top = 50, bottom = 80),
            OcrLine(text = "山田 太郎", top = 90, bottom = 140),
            OcrLine(text = "TEL 03-1234-5678", top = 150, bottom = 180)
        )
        val perfectRule = OcrResult(
            lastName = "山田",
            firstName = "太郎",
            company = "架空商事株式会社",
            title = "営業部長",
            phoneMain = "03-1234-5678",
            nameConfidence = "high",
            sourceLines = mapOf(
                "company" to listOf(0),
                "title" to listOf(1),
                "name" to listOf(2),
                "phoneMain" to listOf(3)
            )
        )
        // 规则已完备且全部行已归类 -> 不触发 AI
        assertFalse(AiCardParser.shouldTriggerAi(completeLines, perfectRule))

        // 条件1：公司为空 -> 触发
        assertTrue(AiCardParser.shouldTriggerAi(completeLines, perfectRule.copy(company = "")))

        // 条件2：未找到姓名 -> 触发
        assertTrue(AiCardParser.shouldTriggerAi(completeLines, perfectRule.copy(lastName = "", firstName = "")))

        // 条件3：姓名置信度为 low -> 触发
        assertTrue(AiCardParser.shouldTriggerAi(completeLines, perfectRule.copy(nameConfidence = "low")))

        // 条件4：存在未被规则归类的有效行 -> 触发
        val extraLines = completeLines + listOf(OcrLine(text = "DX推進室", top = 190, bottom = 220))
        assertTrue(AiCardParser.shouldTriggerAi(extraLines, perfectRule))
    }

    @Test
    fun testMergeFieldLevel_protectsContactAndRefinesUncertainFields() {
        val rule = OcrResult(
            lastName = "夕凪朔",
            firstName = "",
            lastNameKana = "",
            firstNameKana = "",
            company = "",
            department = "",
            title = "課長",
            phoneMain = "03-1234-5678",
            phoneDirect = "03-1234-5679",
            phoneMobile = "090-1111-2222",
            fax = "03-1234-0000",
            email = "yuunagi@example.co.jp",
            website = "https://example.co.jp",
            address = "東京都千代田区大手町1-1",
            nameConfidence = "low"
        )

        val ai = OcrResult(
            lastName = "夕凪",
            firstName = "朔",
            lastNameKana = "ゆうなぎ",
            firstNameKana = "さく",
            company = "未来テクノロジー株式会社",
            department = "次世代基盤開発部",
            title = "担当課長",
            phoneMain = "099-9999-9999",
            email = "fake@ai.com",
            address = "火星基地1号",
            nameConfidence = "high"
        )

        val merged = AiCardParser.mergeFieldLevel(rule, ai)

        // 1. 电话、邮箱、网址、地址 100% 锁死保持规则结果
        assertEquals("03-1234-5678", merged.phoneMain)
        assertEquals("03-1234-5679", merged.phoneDirect)
        assertEquals("090-1111-2222", merged.phoneMobile)
        assertEquals("03-1234-0000", merged.fax)
        assertEquals("yuunagi@example.co.jp", merged.email)
        assertEquals("https://example.co.jp", merged.website)
        assertEquals("東京都千代田区大手町1-1", merged.address)
        assertEquals("", merged.extraNotes)

        // 2. 规则为空的公司和部门采纳 AI
        assertEquals("未来テクノロジー株式会社", merged.company)
        assertEquals("次世代基盤開発部", merged.department)

        // 3. 规则已有的头衔保持规则结果
        assertEquals("課長", merged.title)

        // 4. 规则置信度为 low 的姓名和读音由 AI 修正
        assertEquals("夕凪", merged.lastName)
        assertEquals("朔", merged.firstName)
        assertEquals("ゆうなぎ", merged.lastNameKana)
        assertEquals("さく", merged.firstNameKana)
        assertEquals("high", merged.nameConfidence)
    }

    @Test
    fun testExtractCandidateLines_excludesLockedFieldsAndIncludesLowConfidenceName() {
        val ocrLines = listOf(
            OcrLine(text = "架空商事株式会社", top = 10, bottom = 50),
            OcrLine(text = "ソリューション推進室 室長", top = 60, bottom = 90),
            OcrLine(text = "夕凪朔", top = 110, bottom = 190),
            OcrLine(text = "ゆうなぎ さく", top = 195, bottom = 220),
            OcrLine(text = "〒100-0001 東京都千代田区1-1", top = 250, bottom = 275),
            OcrLine(text = "TEL 03-1234-5678", top = 280, bottom = 305),
            OcrLine(text = "sakura@example.co.jp", top = 310, bottom = 335),
            OcrLine(text = "ISO9001認証取得", top = 340, bottom = 365)
        )

        val ruleResult = OcrResult(
            lastName = "夕凪朔",
            firstName = "",
            company = "架空商事株式会社",
            phoneMain = "03-1234-5678",
            email = "sakura@example.co.jp",
            address = "〒100-0001 東京都千代田区1-1",
            nameConfidence = "low",
            sourceLines = mapOf(
                "company" to listOf(0),
                "name" to listOf(2),
                "reading" to listOf(3),
                "address" to listOf(4),
                "phoneMain" to listOf(5),
                "email" to listOf(6)
            )
        )

        val candidates = AiCardParser.extractCandidateLines(ocrLines, ruleResult)
        assertEquals(4, candidates.size)
        assertEquals("ソリューション推進室 室長", candidates[0].normText)
        assertEquals("夕凪朔", candidates[1].normText)
        assertEquals("大", candidates[1].sizeZh)
        assertEquals("L", candidates[1].sizeEn)
        assertEquals("ゆうなぎ さく", candidates[2].normText)
        assertEquals("ISO9001認証取得", candidates[3].normText)

        val promptZh = AiCardParser.buildPromptZh(candidates)
        assertTrue(promptZh.contains("<DATA>"))
        assertTrue(promptZh.contains("[1] 大 中 夕凪朔"))

        val promptEn = AiCardParser.buildPromptEn(candidates)
        assertTrue(promptEn.contains("<DATA>"))
        assertTrue(promptEn.contains("[1] L M 夕凪朔"))
    }

    @Test
    fun testParseJsonToOcrResult_validOutputFillsFromOriginalTextAndDiscardsOther() {
        val candidates = listOf(
            AiCardParser.CandidateLine(0, 1, "営業本部 課長", "営業本部 課長", "小", "上", "S", "T"),
            AiCardParser.CandidateLine(1, 2, "青木健太", "青木健太", "大", "中", "L", "M"),
            AiCardParser.CandidateLine(2, 3, "あおき けんた", "あおき けんた", "小", "中", "S", "M"),
            AiCardParser.CandidateLine(3, 7, "プライバシーマーク認定", "プライバシーマーク認定", "小", "下", "S", "B")
        )

        val fallback = OcrResult(
            lastName = "青木健太",
            firstName = "",
            company = "架空商事株式会社",
            phoneMain = "03-1111-2222",
            email = "aoki@example.com",
            website = "https://example.com",
            address = "東京都港区1-2-3",
            nameConfidence = "low"
        )

        val aiJson = """
            {"lines":[{"id":0,"label":"department_title"},{"id":1,"label":"name"},{"id":2,"label":"reading"},{"id":3,"label":"other"}],"surname_length":2}
        """.trimIndent()

        val res = AiCardParser.parseJsonToOcrResult(aiJson, candidates, fallback)
        assertNotNull(res)
        res!!
        assertEquals("青木", res.lastName)
        assertEquals("健太", res.firstName)
        assertEquals("high", res.nameConfidence)
        assertEquals("あおき", res.lastNameKana)
        assertEquals("けんた", res.firstNameKana)
        assertEquals("営業本部", res.department)
        assertEquals("課長", res.title)
        assertEquals("03-1111-2222", res.phoneMain)
        assertEquals("aoki@example.com", res.email)
        assertEquals("https://example.com", res.website)
        assertEquals("東京都港区1-2-3", res.address)
        assertEquals("", res.extraNotes)
    }

    @Test
    fun testParseJsonToOcrResult_validationFailuresReturnNull() {
        val candidates = listOf(
            AiCardParser.CandidateLine(0, 1, "開発部", "開発部", "小", "上", "S", "T"),
            AiCardParser.CandidateLine(1, 2, "夕凪朔", "夕凪朔", "大", "中", "L", "M")
        )
        val fallback = OcrResult(lastName = "夕凪朔", nameConfidence = "low")

        val outOfRangeJson = """{"lines":[{"id":0,"label":"department"},{"id":5,"label":"name"}],"surname_length":2}"""
        assertNull(AiCardParser.parseJsonToOcrResult(outOfRangeJson, candidates, fallback))

        val duplicateIdJson = """{"lines":[{"id":0,"label":"department"},{"id":0,"label":"name"}],"surname_length":2}"""
        assertNull(AiCardParser.parseJsonToOcrResult(duplicateIdJson, candidates, fallback))

        // 1. 全部为非法 label 时，无有效字段 -> 返回 null
        val onlyInvalidLabelsJson = """{"lines":[{"id":0,"label":"phone"},{"id":1,"label":"unknown"}]}"""
        assertNull(AiCardParser.parseJsonToOcrResult(onlyInvalidLabelsJson, candidates, fallback))

        // 2. 混合非法与合法 label 时，自动忽略非法项并保留有效字段（容错机制）
        val mixedLabelsJson = """{"lines":[{"id":0,"label":"phone"},{"id":1,"label":"name"}],"surname_length":2}"""
        val resTolerant = AiCardParser.parseJsonToOcrResult(mixedLabelsJson, candidates, fallback)
        assertNotNull(resTolerant)
        assertEquals("夕凪", resTolerant!!.lastName)
        assertEquals("朔", resTolerant.firstName)

        // 3. surname_length 超出姓名长度 -> 返回 null
        val invalidSurnameLenJson = """{"lines":[{"id":0,"label":"department"},{"id":1,"label":"name"}],"surname_length":3}"""
        assertNull(AiCardParser.parseJsonToOcrResult(invalidSurnameLenJson, candidates, fallback))

        // 4. surname_length 为 0 -> 返回 null
        val zeroSurnameLenJson = """{"lines":[{"id":0,"label":"department"},{"id":1,"label":"name"}],"surname_length":0}"""
        assertNull(AiCardParser.parseJsonToOcrResult(zeroSurnameLenJson, candidates, fallback))
    }
}
