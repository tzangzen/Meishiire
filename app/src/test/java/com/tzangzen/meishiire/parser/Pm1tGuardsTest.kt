package com.tzangzen.meishiire.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Pm1tGuardsTest {
    @Test
    fun cleanCompanyTextKeepsBranchTailForDepartment() {
        assertEquals(
            "前田建設工業株式会社 中国支店",
            CompanyExtractor.cleanCompanyText("前田建設工業株式会社 中国支店")
        )
    }

    @Test
    fun isDepartmentPhraseRejectsSeisakusho() {
        assertFalse(DeptTitleExtractor.isDepartmentPhrase("岡崎製作所"))
    }

    @Test
    fun isDepartmentPhraseKeepsNormalDepartment() {
        assertTrue(DeptTitleExtractor.isDepartmentPhrase("営業部"))
    }
}
