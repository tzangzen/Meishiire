package com.tzangzen.meishiire.parser

import org.junit.Assert.assertTrue
import org.junit.Test

class GroupLineKeepGeometryTest {

    @Test
    fun keepGroupDeptLineWhenDirectlyAboveDeptExistsAcrossUnrelatedLine() {
        val ctx = ParsingContext(
            listOf(
                IndexedLine(0, "関西支社", "関西支社", height = 33, left = 81, top = 123, right = 188, bottom = 156),
                IndexedLine(1, "Version 1.2", "Version 1.2", height = 18, left = 560, top = 137, right = 637, bottom = 155),
                IndexedLine(2, "資材グループ", "資材グループ", height = 34, left = 80, top = 147, right = 239, bottom = 181),
                IndexedLine(3, "三菱電機インフォメーションシステムズ株式会社", "三菱電機インフォメーションシステムズ株式会社", height = 38, left = 81, top = 304, right = 718, bottom = 342)
            ),
            preferredLang = "ja"
        )
        CompanyExtractor.extract(ctx)
        val department = DeptTitleExtractor.extract(ctx).department
        assertTrue(
            "department 应包含「資材グループ」，实际为: $department",
            department.contains("資材グループ")
        )
    }

    @Test
    fun parseDeptLineWithBuZukeSuffix() {
        val dept = DeptTitleExtractor.parseDepartmentAndTitlesFromLine("車両開発部 部付", "ja")?.first
        assertTrue(
            "department 应包含「部付」，实际为: $dept",
            dept?.contains("部付") == true
        )
    }
}
