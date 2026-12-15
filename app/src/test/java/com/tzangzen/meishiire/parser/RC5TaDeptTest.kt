package com.tzangzen.meishiire.parser

import com.tzangzen.meishiire.OcrLine
import com.tzangzen.meishiire.OcrParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RC5TaDeptTest {

    private fun createContext(preferredLang: String, vararg lines: String): ParsingContext {
        val indexed = lines.mapIndexed { idx, s ->
            IndexedLine(index = idx, raw = s, norm = s, height = 20)
        }
        return ParsingContext(indexed, preferredLang = preferredLang)
    }

    @Test
    fun testSagyoDepartment() {
        assertTrue(DeptTitleExtractor.isDepartmentPhrase("第一作業所", "ja"))
        assertFalse(DeptTitleExtractor.isDepartmentPhrase("第一作業所", "en"))
        val res = DeptTitleExtractor.extract(createContext("ja", "第一作業所"))
        assertEquals("第一作業所", res.department)
        assertTrue(res.titles.isEmpty())
    }

    @Test
    fun testGrpExcludesTitleLineFromGroupCompanyCandidate() {
        val result = OcrParser.parse(
            listOf(
                OcrLine("サンプル株式会社"),
                OcrLine("第一グループマネージャー"),
                OcrLine("山田太郎")
            ),
            preferredLang = "ja"
        )
        assertEquals("サンプル株式会社", result.company)
        assertEquals("第一グループマネージャー", result.title)

        val parsedDtResult = OcrParser.parse(
            listOf(
                OcrLine("営業グループ 顧問"),
                OcrLine("サンプル株式会社"),
                OcrLine("山田太郎")
            ),
            preferredLang = "ja"
        )
        assertEquals("サンプル株式会社", parsedDtResult.company)
    }

    @Test
    fun testGrp2DepartmentWithoutLegalCompany() {
        val result = OcrParser.parse(
            listOf(
                OcrLine("システム設計グループ"),
                OcrLine("山田太郎")
            ),
            preferredLang = "ja"
        )
        assertEquals("", result.company)
        assertEquals("システム設計グループ", result.department)
    }

    @Test
    fun testJimushoEndToEnd() {
        val result = OcrParser.parse(
            listOf(
                OcrLine("山田事務所", left = 10, top = 10, right = 120, bottom = 30),
                OcrLine("山田太郎", left = 10, top = 50, right = 150, bottom = 90)
            ),
            preferredLang = "ja"
        )
        assertEquals("山田事務所", result.company)
        assertEquals("", result.department)
    }

    @Test
    fun testLabel2OfficeAddressLabels() {
        val nameLine = IndexedLine(index = 9, raw = "山田太郎", norm = "山田太郎", height = 40, left = 10, top = 120, right = 150, bottom = 160)

        // 1. 仅有「東京本社」+ 正下方地址：非 ^本社(?:[·・]工場)?$ 且无其他部门，保持不变
        val singleTokyo = DeptTitleExtractor.extract(
            ParsingContext(
                listOf(
                    IndexedLine(0, "東京本社", "東京本社", 20, 10, 40, 110, 60),
                    IndexedLine(1, "東京都千代田区丸の内1-1-1", "東京都千代田区丸の内1-1-1", 20, 10, 70, 280, 90),
                    nameLine
                ),
                "ja"
            )
        )
        assertEquals("東京本社", singleTokyo.department)

        // 2. 仅有「本社」+ 正下方地址：匹配 ^本社(?:[·・]工場)?$，删除标签
        val singlePlainHead = DeptTitleExtractor.extract(
            ParsingContext(
                listOf(
                    IndexedLine(0, "本社", "本社", 20, 10, 40, 110, 60),
                    IndexedLine(1, "東京都千代田区丸の内1-1-1", "東京都千代田区丸の内1-1-1", 20, 10, 70, 280, 90),
                    nameLine
                ),
                "ja"
            )
        )
        assertEquals("", singlePlainHead.department)

        // 3. 另有其他部门 + 「東京本社」：HEAD_OFFICE 被过滤
        val withOtherHead = DeptTitleExtractor.extract(
            ParsingContext(
                listOf(
                    IndexedLine(0, "営業部", "営業部", 20, 10, 10, 110, 30),
                    IndexedLine(1, "東京本社", "東京本社", 20, 10, 40, 110, 60),
                    IndexedLine(2, "東京都千代田区丸の内1-1-1", "東京都千代田区丸の内1-1-1", 20, 10, 70, 280, 90),
                    nameLine
                ),
                "ja"
            )
        )
        assertEquals("営業部", withOtherHead.department)

        // 4. 另有其他部门 + 非 HEAD_OFFICE 标签（如支社）：标签放最前
        val withOtherBranch = DeptTitleExtractor.extract(
            ParsingContext(
                listOf(
                    IndexedLine(0, "営業部", "営業部", 20, 10, 10, 110, 30),
                    IndexedLine(1, "大阪支社", "大阪支社", 20, 10, 40, 110, 60),
                    IndexedLine(2, "大阪府大阪市北区1-1", "大阪府大阪市北区1-1", 20, 10, 70, 260, 90),
                    nameLine
                ),
                "ja"
            )
        )
        assertEquals("大阪支社 営業部", withOtherBranch.department)
    }

    @Test
    fun testKenLeadingDeptMovesToTitlesAfterDept() {
        val res = DeptTitleExtractor.extract(
            createContext("ja", "営業部", "兼企画部", "山田太郎")
        )
        assertEquals("営業部", res.department)
        assertEquals(listOf("兼企画部"), res.titles)
    }

    @Test
    fun testJaMiddleDotUnification() {
        val jaResult = OcrParser.parse(
            listOf(
                OcrLine("株式会社テスト·サンプル"),
                OcrLine("営業·企画部"),
                OcrLine("企画·開発リーダー"),
                OcrLine("東京都千代田区1•2"),
                OcrLine("山田太郎")
            ),
            preferredLang = "ja"
        )
        assertEquals("株式会社テスト・サンプル", jaResult.company)
        assertEquals("営業・企画部", jaResult.department)
        assertEquals("東京都千代田区1・2", jaResult.address)

        val enResult = OcrParser.parse(
            listOf(
                OcrLine("Sample · Co., Ltd."),
                OcrLine("Sales•Dept."),
                OcrLine("John Smith")
            ),
            preferredLang = "en"
        )
        assertEquals("Sample · Co., Ltd.", enResult.company)
        assertEquals("Sales•Dept.", enResult.department)
    }
}
