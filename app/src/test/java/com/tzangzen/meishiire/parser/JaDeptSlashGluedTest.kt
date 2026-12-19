package com.tzangzen.meishiire.parser

import com.tzangzen.meishiire.OcrLine
import com.tzangzen.meishiire.OcrParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JaDeptSlashGluedTest {

    private fun line(text: String, top: Int, height: Int, right: Int = 300): OcrLine =
        OcrLine(text = text, left = 0, top = top, right = right, bottom = top + height)

    @Test
    fun testSlashDeptWithTitlePreservesPrefixSegment() {
        val result = OcrParser.parse(
            listOf(
                line("株式会社テスト", top = 0, height = 30),
                line("関西支社", top = 40, height = 30),
                line("ICTソリューション開発部", top = 80, height = 30),
                line("F/H課課長", top = 120, height = 30),
                line("坂東伸浩", top = 160, height = 60)
            ),
            "ja"
        )
        assertTrue(result.department.contains("F/H課"))
        assertTrue(result.title.contains("課長"))
    }

    @Test
    fun testSlashDeptPreservesUnrecognizedPrefixWithSlash() {
        val result = OcrParser.parse(
            listOf(
                line("株式会社テスト", top = 0, height = 30),
                line("車両開発本部 電子技術部", top = 40, height = 30),
                line("コックピット制御開発室メータ/ヒーコンGr", top = 80, height = 30),
                line("山田 太郎", top = 120, height = 60)
            ),
            "ja"
        )
        assertTrue(result.department.contains("メータ/ヒーコンGr"))
        assertTrue(result.department.contains("/"))
        assertTrue(result.department.contains("コックピット制御開発室"))
    }

    @Test
    fun testFullyRecognizedSlashLinesUnchanged() {
        val deptResult = OcrParser.parse(
            listOf(
                line("株式会社テスト", top = 0, height = 30),
                line("営業部/技術部", top = 40, height = 30),
                line("山田 太郎", top = 80, height = 60)
            ),
            "ja"
        )
        assertEquals("営業部 技術部", deptResult.department)
        assertEquals("", deptResult.title)

        val titleResult = OcrParser.parse(
            listOf(
                line("株式会社テスト", top = 0, height = 30),
                line("営業部", top = 40, height = 30),
                line("部長/CTO", top = 80, height = 30),
                line("山田 太郎", top = 120, height = 60)
            ),
            "ja"
        )
        assertEquals("営業部", titleResult.department)
        assertTrue(titleResult.title.contains("部長"))
        assertTrue(titleResult.title.contains("CTO"))
    }

    @Test
    fun testGluedExecAndDeptGoesToTitleOnly() {
        val keiri = OcrParser.parse(
            listOf(
                line("株式会社テスト", top = 0, height = 30),
                line("取締役経理部", top = 40, height = 30),
                line("山田 太郎", top = 80, height = 60)
            ),
            "ja"
        )
        assertFalse(keiri.department.contains("取締役"))
        assertTrue(keiri.title.contains("取締役経理部"))

        val proj = OcrParser.parse(
            listOf(
                line("株式会社テスト", top = 0, height = 30),
                line("取締役プロジェクト本部", top = 40, height = 30),
                line("山田 太郎", top = 80, height = 60)
            ),
            "ja"
        )
        assertFalse(proj.department.contains("取締役"))
        assertTrue(proj.title.contains("取締役プロジェクト本部"))
    }

    @Test
    fun testWholeExecTitleCounterexamplesUnchanged() {
        val daihyo = OcrParser.parse(
            listOf(
                line("株式会社テスト", top = 0, height = 30),
                line("営業部", top = 40, height = 30),
                line("代表取締役社長", top = 80, height = 30),
                line("山田 太郎", top = 120, height = 60)
            ),
            "ja"
        )
        assertEquals("営業部", daihyo.department)
        assertEquals("代表取締役社長", daihyo.title)

        val torishimariyakuShacho = OcrParser.parse(
            listOf(
                line("株式会社テスト", top = 0, height = 30),
                line("営業部", top = 40, height = 30),
                line("取締役社長", top = 80, height = 30),
                line("山田 太郎", top = 120, height = 60)
            ),
            "ja"
        )
        assertEquals("営業部", torishimariyakuShacho.department)
        assertEquals("取締役社長", torishimariyakuShacho.title)

        val torishimariyakuOnly = OcrParser.parse(
            listOf(
                line("株式会社テスト", top = 0, height = 30),
                line("営業部", top = 40, height = 30),
                line("取締役", top = 80, height = 30),
                line("山田 太郎", top = 120, height = 60)
            ),
            "ja"
        )
        assertEquals("営業部", torishimariyakuOnly.department)
        assertEquals("取締役", torishimariyakuOnly.title)
    }

    @Test
    fun testGluedExecDeptWithTitleTailGoesToTitleOnly() {
        val keiriBucho = OcrParser.parse(
            listOf(
                line("株式会社テスト", top = 0, height = 30),
                line("取締役経理部部長", top = 40, height = 30),
                line("中村勝志", top = 80, height = 60)
            ),
            "ja"
        )
        assertEquals("", keiriBucho.department)
        assertTrue(keiriBucho.title.contains("取締役経理部部長"))

        val shikko = OcrParser.parse(
            listOf(
                line("株式会社テスト", top = 0, height = 30),
                line("執行役員東京支店副支店長", top = 40, height = 30),
                line("中村勝志", top = 80, height = 60)
            ),
            "ja"
        )
        assertEquals("", shikko.department)
        assertTrue(shikko.title.contains("執行役員東京支店副支店長"))
    }

    @Test
    fun testExecDeptTitleTailCounterexamplesUnchanged() {
        val eigyoBucho = OcrParser.parse(
            listOf(
                line("株式会社テスト", top = 0, height = 30),
                line("取締役営業部長", top = 40, height = 30),
                line("中村勝志", top = 80, height = 60)
            ),
            "ja"
        )
        assertEquals("", eigyoBucho.department)
        assertEquals("取締役営業部長", eigyoBucho.title)

        val shacho = OcrParser.parse(
            listOf(
                line("株式会社テスト", top = 0, height = 30),
                line("取締役社長", top = 40, height = 30),
                line("中村勝志", top = 80, height = 60)
            ),
            "ja"
        )
        assertEquals("", shacho.department)
        assertEquals("取締役社長", shacho.title)

        val deptAndTitle = OcrParser.parse(
            listOf(
                line("株式会社テスト", top = 0, height = 30),
                line("営業部部長", top = 40, height = 30),
                line("中村勝志", top = 80, height = 60)
            ),
            "ja"
        )
        assertEquals("営業部", deptAndTitle.department)
        assertEquals("部長", deptAndTitle.title)
    }
}
