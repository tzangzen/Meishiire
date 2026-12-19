package com.tzangzen.meishiire.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class DeptKeywordSuffixTest {

    @Test
    fun recognizesSentaWithoutChoonpuAsDepartment() {
        val senta = DeptTitleExtractor.parseDepartmentAndTitlesFromLine("開発本部建機第一開発センタ", "ja")
        assertNotNull(senta)
        assertEquals("開発本部建機第一開発センタ", senta?.first)

        val bu = DeptTitleExtractor.parseDepartmentAndTitlesFromLine("営業部", "ja")
        assertNotNull(bu)
        assertEquals("営業部", bu?.first)
    }
}
