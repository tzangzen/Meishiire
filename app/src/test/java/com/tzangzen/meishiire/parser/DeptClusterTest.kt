package com.tzangzen.meishiire.parser

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeptClusterTest {

    @Test
    fun dropsIsolatedFarDeptClusterWhenStrictLargestExists() {
        val ctx = ParsingContext(
            allLines = listOf(
                IndexedLine(index = 0, raw = "サポート本部", norm = "サポート本部", height = 30, left = 100, top = 100, right = 300, bottom = 130),
                IndexedLine(index = 1, raw = "総務部", norm = "総務部", height = 30, left = 100, top = 132, right = 250, bottom = 162),
                IndexedLine(index = 2, raw = "人事労務グループ", norm = "人事労務グループ", height = 30, left = 100, top = 164, right = 350, bottom = 194),
                IndexedLine(index = 3, raw = "関西電カグループ", norm = "関西電カグループ", height = 30, left = 700, top = 20, right = 950, bottom = 50)
            ),
            preferredLang = "ja"
        )
        val res = DeptTitleExtractor.extract(ctx)
        assertFalse(res.department.contains("関西電カ"))
        assertTrue(res.department.contains("人事労務グループ"))
    }

    @Test
    fun keepsBothDeptLinesWhenOnlyTwoExistEvenIfFarApart() {
        val ctx = ParsingContext(
            allLines = listOf(
                IndexedLine(index = 0, raw = "サポート本部", norm = "サポート本部", height = 30, left = 100, top = 100, right = 300, bottom = 130),
                IndexedLine(index = 1, raw = "総務部", norm = "総務部", height = 30, left = 700, top = 400, right = 850, bottom = 430)
            ),
            preferredLang = "ja"
        )
        val res = DeptTitleExtractor.extract(ctx)
        assertTrue(res.department.contains("サポート本部"))
        assertTrue(res.department.contains("総務部"))
    }

    @Test
    fun keepsIsolatedFarDeptWithStrongDeptTailWhenStrictLargestExists() {
        val ctx = ParsingContext(
            allLines = listOf(
                IndexedLine(index = 0, raw = "サポート本部", norm = "サポート本部", height = 30, left = 100, top = 100, right = 300, bottom = 130),
                IndexedLine(index = 1, raw = "総務部", norm = "総務部", height = 30, left = 100, top = 132, right = 250, bottom = 162),
                IndexedLine(index = 2, raw = "人事労務グループ", norm = "人事労務グループ", height = 30, left = 100, top = 164, right = 350, bottom = 194),
                IndexedLine(index = 3, raw = "神戸事業所", norm = "神戸事業所", height = 30, left = 700, top = 300, right = 900, bottom = 330)
            ),
            preferredLang = "ja"
        )
        val res = DeptTitleExtractor.extract(ctx)
        assertTrue(res.department.contains("神戸事業所"))
    }
}
