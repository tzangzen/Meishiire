package com.tzangzen.meishiire.parser

import com.tzangzen.meishiire.OcrParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RC4TaTitleTest {

    private fun createContext(preferredLang: String, vararg lines: String): ParsingContext {
        val indexed = lines.mapIndexed { idx, s ->
            IndexedLine(index = idx, raw = s, norm = s, height = 20)
        }
        return ParsingContext(indexed, preferredLang = preferredLang)
    }

    @Test
    fun testAGroupLeaderNotSplitAsDept() {
        val res = DeptTitleExtractor.extract(createContext("ja", "品質グループリーダー"))
        assertEquals("", res.department)
        assertEquals(listOf("品質グループリーダー"), res.titles)
    }

    @Test
    fun testCAndC2ExecSandwichVsNonExec() {
        val execSandwich = DeptTitleExtractor.extract(createContext("ja", "取締役", "営業部", "部長"))
        assertEquals("", execSandwich.department)
        assertTrue(execSandwich.titles.contains("取締役"))
        assertTrue(execSandwich.titles.contains("部長"))
        assertEquals(listOf("取締役", "営業部", "部長"), execSandwich.titles)

        val nonExec = DeptTitleExtractor.extract(createContext("ja", "部長", "営業部", "課長"))
        assertEquals("営業部", nonExec.department)
        assertEquals(listOf("部長", "課長"), nonExec.titles)
    }

    @Test
    fun testDAndD2DegreeLines() {
        val deg = DeptTitleExtractor.extract(createContext("ja", "博士(工学)"))
        assertEquals("", deg.department)
        assertEquals(listOf("博士(工学)"), deg.titles)

        val degKatakanaE = DeptTitleExtractor.extract(createContext("ja", "博士(エ学)"))
        assertEquals("", degKatakanaE.department)
        assertEquals(listOf("博士(工学)"), degKatakanaE.titles)

        val degStandalone = DeptTitleExtractor.extract(createContext("ja", "理学博士"))
        assertEquals("", degStandalone.department)
        assertEquals(listOf("理学博士"), degStandalone.titles)
    }

    @Test
    fun testEExecutiveAndCompoundTitles() {
        val jomu = DeptTitleExtractor.extract(createContext("ja", "常務"))
        assertEquals("", jomu.department)
        assertEquals(listOf("常務"), jomu.titles)

        val compoundJomu = DeptTitleExtractor.extract(createContext("ja", "営業常務"))
        assertEquals("", compoundJomu.department)
        assertEquals(listOf("営業常務"), compoundJomu.titles)
    }

    @Test
    fun testFGishichoSingleWholeTitle() {
        val res = DeptTitleExtractor.extract(createContext("ja", "技師長"))
        assertEquals("", res.department)
        assertEquals(listOf("技師長"), res.titles)
    }

    @Test
    fun testGAndHGroupLeaderFullCardAndCompanyExclusion() {
        val full = OcrParser.parse("サンプル株式会社\n品質評価グループリーダー\n山田太郎", "ja")
        assertEquals("サンプル株式会社", full.company)
        assertNotEquals("品質評価グループリーダー", full.company)
        assertTrue(full.title.contains("品質評価グループリーダー"))

        val longGroupTitle = DeptTitleExtractor.extract(
            createContext("ja", "第1品質評価システム開発グループマネージャー")
        )
        assertEquals("", longGroupTitle.department)
        assertEquals(listOf("第1品質評価システム開発グループマネージャー"), longGroupTitle.titles)

        assertEquals("", CompanyExtractor.extract(createContext("ja", "品質評価グループリーダー")))
        assertEquals("", CompanyExtractor.extract(createContext("ja", "品質グループ長補佐")))
    }
}
