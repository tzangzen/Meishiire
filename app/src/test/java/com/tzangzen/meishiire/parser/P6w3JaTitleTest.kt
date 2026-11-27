package com.tzangzen.meishiire.parser

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class P6w3JaTitleTest {

    @Test
    fun compoundTitlesRecognized() {
        val cases = listOf(
            "地域事務員", "肥培事務員", "技術系総合職", "地域一般職",
            "品質管理職", "主任検査官", "環境調査官", "営業担当官"
        )
        for (text in cases) {
            assertTrue(text, DeptTitleExtractor.isSingleWholeTitle(text, "ja"))
        }
    }

    @Test
    fun departmentsRejected() {
        for (text in listOf("営業部", "総務課", "研究所")) {
            assertFalse(text, DeptTitleExtractor.isSingleWholeTitle(text, "ja"))
        }
    }
}
