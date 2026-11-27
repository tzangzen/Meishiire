package com.tzangzen.meishiire.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNotEquals
import org.junit.Test

class S45bPatchTest {

    @Test
    fun testPhoneExtractionAndFormatting() {
        // 1. 国际写法保持原样数字序列，不被误补 080
        val r1 = PhoneFormatter.format("+81 80-1234-5678")
        assertEquals("+81-80-1234-5678", r1.formatted)

        // 2. 080 开头国内手机号保持原样
        val r2 = PhoneFormatter.format("080-1287-3206")
        assertEquals("080-1287-3206", r2.formatted)

        // 3. 携帯 070-3059-9195 完整提取
        val ctx = ParsingContext(
            allLines = listOf(
                IndexedLine(
                    index = 0,
                    raw = "携帯 070-3059-9195",
                    norm = "携帯 070-3059-9195",
                    height = 20
                )
            ),
            preferredLang = "ja"
        )
        val parseResult = PhoneExtractor.extract(ctx)
        assertEquals("070-3059-9195", parseResult.phoneMobile)
    }

    @Test
    fun testNameCorrectorHyphenAndKatakana() {
        // 4. "研 -" 修成 "研一"
        val rHyphen = NameCorrector.correct(
            lastName = "研 -",
            firstName = "",
            lastNameKana = "",
            firstNameKana = "",
            nameConfidence = "high",
            preferredLang = "ja"
        )
        assertEquals("研一", "${rHyphen.lastName}${rHyphen.firstName}".trim())

        // 5. 片假名名字 "ジョー" 不受影响
        val rKatakana = NameCorrector.correct(
            lastName = "ジョー",
            firstName = "",
            lastNameKana = "",
            firstNameKana = "",
            nameConfidence = "high",
            preferredLang = "ja"
        )
        assertEquals("ジョー", "${rKatakana.lastName}${rKatakana.firstName}".trim())

        // 6. 姓氏 "越智" 拆分支持：越智 克夫 -> 越智 / 克夫
        val rOchi = NameCorrector.correct(
            lastName = "越智 克夫",
            firstName = "",
            lastNameKana = "",
            firstNameKana = "",
            nameConfidence = "high",
            preferredLang = "ja"
        )
        assertEquals("越智", rOchi.lastName)
        assertEquals("克夫", rOchi.firstName)
    }

    @Test
    fun testCompanyAndDepartmentSplitting() {
        // 7. 清水建設株式会社 土木国際支店 営業部 拆成公司和部门
        val result = CompanyTitleCorrector.correct(
            rawCompany = "清水建設株式会社 土木国際支店 営業部",
            rawDepartment = "",
            rawTitles = emptyList()
        )
        assertEquals("清水建設株式会社", result.company)
        assertEquals("土木国際支店 営業部", result.department)

        // 8. 武蔵野銀行 识别为公司
        val isCompany = OrgDictionaries.LEGAL_ENTITY_KEYWORDS.any { "武蔵野銀行".contains(it) }
        assertTrue("武蔵野銀行 应当匹配金融法人关键字", isCompany)
    }

    @Test
    fun testSingleCharNameMergeNearby() {
        // 9. "朱" "瑛" 坐标相近合并为 "朱 瑛"
        val ctx = ParsingContext(
            allLines = listOf(
                IndexedLine(
                    index = 0,
                    raw = "朱",
                    norm = "朱",
                    height = 40,
                    left = 100,
                    top = 100,
                    right = 140,
                    bottom = 140
                ),
                IndexedLine(
                    index = 1,
                    raw = "瑛",
                    norm = "瑛",
                    height = 40,
                    left = 180, // 水平间距 40，为 1.0 倍字高（<= 2.5 倍字高）
                    top = 100,
                    right = 220,
                    bottom = 140
                )
            ),
            preferredLang = "zh"
        )
        val nameRes = NameExtractor.extract(ctx)
        assertEquals("朱", nameRes.lastName)
        assertEquals("瑛", nameRes.firstName)
    }

    @Test
    fun testSingleCharNameFarApartNotMerged() {
        // 10. 无关的两个单字行（水平距离远）不合并
        val ctx = ParsingContext(
            allLines = listOf(
                IndexedLine(
                    index = 0,
                    raw = "朱",
                    norm = "朱",
                    height = 40,
                    left = 100,
                    top = 100,
                    right = 140,
                    bottom = 140
                ),
                IndexedLine(
                    index = 1,
                    raw = "瑛",
                    norm = "瑛",
                    height = 40,
                    left = 300, // 水平间距 160，达到 4.0 倍字高（> 2.5 倍字高）
                    top = 100,
                    right = 340,
                    bottom = 140
                )
            ),
            preferredLang = "zh"
        )
        val nameRes = NameExtractor.extract(ctx)
        val combined = "${nameRes.lastName} ${nameRes.firstName}".trim()
        assertNotEquals("朱 瑛", combined)
    }
}
