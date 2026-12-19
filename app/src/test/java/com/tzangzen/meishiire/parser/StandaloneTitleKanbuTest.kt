package com.tzangzen.meishiire.parser

import org.junit.Assert.assertEquals
import org.junit.Test

class StandaloneTitleKanbuTest {

    @Test
    fun standaloneTitlesMatchJyoukiAndKanbu() {
        assertEquals(
            listOf("上席主幹"),
            DeptTitleExtractor.parseDepartmentAndTitlesFromLine("上席主幹", "ja")?.second
        )
        assertEquals(
            listOf("幹部職"),
            DeptTitleExtractor.parseDepartmentAndTitlesFromLine("幹部職", "ja")?.second
        )
    }

    @Test
    fun jimukyokuJichouStillSplits() {
        assertEquals(
            "事務局" to listOf("次長"),
            DeptTitleExtractor.parseDepartmentAndTitlesFromLine("事務局次長", "ja")
        )
    }
}
