package com.tzangzen.meishiire.parser

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class R2T2JaTest {

    @Test
    fun compoundTitlesRecognized() {
        val cases = listOf(
            "グループリーダ", "チームリーダー", "プロジェクトマネージャ",
            "営業専任", "技術専任"
        )
        for (text in cases) {
            assertTrue(text, DeptTitleExtractor.isSingleWholeTitle(text, "ja"))
        }
    }

    @Test
    fun departmentsRejectedAsTitle() {
        for (text in listOf("営業部", "品質保証課", "金型設計調査班")) {
            assertFalse(text, DeptTitleExtractor.isSingleWholeTitle(text, "ja"))
        }
    }

    @Test
    fun hanDepartmentsRecognized() {
        for (text in listOf("金型設計調査班", "輸送計画作業班")) {
            assertTrue(text, DeptTitleExtractor.isDepartmentPhrase(text, "ja"))
        }
    }

    @Test
    fun hanchoRemainsTitle() {
        assertTrue("班長", DeptTitleExtractor.isSingleWholeTitle("班長", "ja"))
        assertTrue("製造班長", DeptTitleExtractor.isSingleWholeTitle("製造班長", "ja"))
        assertFalse("製造班長", DeptTitleExtractor.isDepartmentPhrase("製造班長", "ja"))
    }
}
