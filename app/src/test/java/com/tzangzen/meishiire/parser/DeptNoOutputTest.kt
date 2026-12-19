package com.tzangzen.meishiire.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeptNoOutputTest {

    @Test
    fun divisionKeywordIsDepartment() {
        val parsed = DeptTitleExtractor.parseDepartmentAndTitlesFromLine("第三ディビジョン", "ja")
        assertEquals("第三ディビジョン", parsed?.first)
    }

    @Test
    fun deptWithKatakanaTailSplitsIntoDepartment() {
        val parsed = DeptTitleExtractor.parseDepartmentAndTitlesFromLine("営業部セールス", "ja")
        assertEquals("営業部 セールス", parsed?.first)
    }

    @Test
    fun deptWithTitleNotEatenByKanaTailRule() {
        val parsed = DeptTitleExtractor.parseDepartmentAndTitlesFromLine("営業部マネージャー", "ja")
        assertNotNull(parsed)
        assertTrue(parsed!!.second.contains("マネージャー"))
    }

    @Test
    fun sameRowOfficeLabelsAreNotDiscarded() {
        val ctx = ParsingContext(
            allLines = listOf(
                IndexedLine(
                    index = 0,
                    raw = "土木東京支店",
                    norm = "土木東京支店",
                    height = 30,
                    left = 379,
                    top = 317,
                    right = 499,
                    bottom = 347
                ),
                IndexedLine(
                    index = 1,
                    raw = "北関東土木営業所",
                    norm = "北関東土木営業所",
                    height = 30,
                    left = 491,
                    top = 318,
                    right = 700,
                    bottom = 348
                ),
                IndexedLine(
                    index = 2,
                    raw = "330-0854 埼玉県さいたま市大宮区桜木町4-333-13",
                    norm = "330-0854 埼玉県さいたま市大宮区桜木町4-333-13",
                    height = 30,
                    left = 90,
                    top = 355,
                    right = 490,
                    bottom = 385
                )
            ),
            preferredLang = "ja"
        )
        val result = DeptTitleExtractor.extract(ctx)
        assertTrue(
            "department 应包含「北関東土木営業所」，实际为: ${result.department}",
            result.department.contains("北関東土木営業所")
        )
    }

    @Test
    fun sameRowLabelsWithUpperDeptPutLabelsFirst() {
        val ctx = ParsingContext(
            allLines = listOf(
                IndexedLine(
                    index = 0,
                    raw = "地下空間統括部",
                    norm = "地下空間統括部",
                    height = 33,
                    left = 80,
                    top = 139,
                    right = 272,
                    bottom = 172
                ),
                IndexedLine(
                    index = 1,
                    raw = "土木総本部",
                    norm = "土木総本部",
                    height = 29,
                    left = 311,
                    top = 311,
                    right = 499,
                    bottom = 340
                ),
                IndexedLine(
                    index = 2,
                    raw = "土木技術本部",
                    norm = "土木技術本部",
                    height = 27,
                    left = 499,
                    top = 312,
                    right = 639,
                    bottom = 339
                ),
                IndexedLine(
                    index = 3,
                    raw = "330-0854 埼玉県さいたま市大宮区桜木町4-333-13",
                    norm = "330-0854 埼玉県さいたま市大宮区桜木町4-333-13",
                    height = 30,
                    left = 90,
                    top = 350,
                    right = 650,
                    bottom = 380
                )
            ),
            preferredLang = "ja"
        )
        val result = DeptTitleExtractor.extract(ctx)
        assertTrue(
            "department 应以「土木総本部」开头，实际为: ${result.department}",
            result.department.startsWith("土木総本部")
        )
    }
}
