package com.tzangzen.meishiire.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JaTitleCompoundTest {

    @Test
    fun testPositiveWholeTitles() {
        val cases = listOf(
            "営業・企画担当マネージャー",
            "施工支援・調達グループ長",
            "採用・研修担当課長",
            "マーケティング・ディレクター",
            "取締役経理・総務部長",
            "環境・施設管理課長",
            "統括",
            "主担",
            "寮務長",
            "主幹部員",
            "現場代理人",
            "ダイレクター",
            "日経コンストラクション編集長",
            "編集長"
        )
        for (line in cases) {
            assertTrue("isSingleWholeTitle 应为 true: $line", DeptTitleExtractor.isSingleWholeTitle(line, "ja"))
            assertEquals(
                "parseDepartmentAndTitlesFromLine 应识别为整行职位: $line",
                Pair("", listOf(line)),
                DeptTitleExtractor.parseDepartmentAndTitlesFromLine(line, "ja")
            )
        }
    }

    @Test
    fun testPositiveDeptAndCompoundTitleSplit() {
        val res = DeptTitleExtractor.parseDepartmentAndTitlesFromLine("製造管理部環境・施設管理課長", "ja")
        assertEquals(Pair("製造管理部", listOf("環境・施設管理課長")), res)
    }

    @Test
    fun testNegativeMustRemainDepartment() {
        val cases = listOf("営業・企画部", "開発・設計部", "総務・人事部", "営業部")
        for (line in cases) {
            assertFalse("部门不得被判为职位: $line", DeptTitleExtractor.isSingleWholeTitle(line, "ja"))
            val res = DeptTitleExtractor.parseDepartmentAndTitlesFromLine(line, "ja")
            assertNotNull("部门行应有解析结果: $line", res)
            assertTrue("部门应非空: $line", res!!.first.isNotEmpty())
            assertTrue("职位应为空: $line", res.second.isEmpty())
        }
    }

    @Test
    fun testNegativeLegalEntityNotTitle() {
        assertFalse(DeptTitleExtractor.isSingleWholeTitle("株式会社〇〇・システムズ", "ja"))
    }

    @Test
    fun testExistingTitleUnchanged() {
        assertTrue(DeptTitleExtractor.isSingleWholeTitle("次長", "ja"))
    }
}
