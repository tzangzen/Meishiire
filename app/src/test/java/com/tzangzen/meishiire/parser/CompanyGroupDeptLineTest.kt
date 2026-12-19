package com.tzangzen.meishiire.parser

import com.tzangzen.meishiire.OcrParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CompanyGroupDeptLineTest {

    @Test
    fun legalCompanyDoesNotConsumeGroupDeptLine() {
        val result = OcrParser.parse(
            "管理本部\n人材開発室\n要員・採用グループ\nダイハツ工業株式会社\n主査\n山田 太郎"
        )
        assertEquals("ダイハツ工業株式会社", result.company)
        assertTrue(
            "department 应包含「要員・採用グループ」，实际为: ${result.department}",
            result.department.contains("要員・採用グループ")
        )
    }

    @Test
    fun groupSloganWithoutAdjacentDeptStillConsumed() {
        val result = OcrParser.parse(
            "サンプル株式会社\nサンプルグループ\n山田太郎",
            "ja"
        )
        assertEquals("サンプル株式会社", result.company)
        assertEquals("", result.department)
    }

    @Test
    fun groupSloganBeforeDeptLineIsConsumed() {
        val result = OcrParser.parse(
            "阪急阪神東宝グループ\n都市交通事業本部\n工務部\n課長\nダイハツ工業株式会社\n山田 太郎",
            "ja"
        )
        assertFalse(
            "department 不应包含「阪急阪神東宝グループ」，实际为: ${result.department}",
            result.department.contains("阪急阪神東宝グループ")
        )
    }
}
