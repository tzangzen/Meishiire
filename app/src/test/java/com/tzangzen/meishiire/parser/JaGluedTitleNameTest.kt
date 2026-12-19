package com.tzangzen.meishiire.parser

import com.tzangzen.meishiire.OcrLine
import com.tzangzen.meishiire.OcrParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JaGluedTitleNameTest {

    private fun line(text: String, top: Int, height: Int, right: Int = 300): OcrLine =
        OcrLine(text = text, left = 0, top = top, right = right, bottom = top + height)

    @Test
    fun testGluedTitleAndUnlistedSurnameSameSizeAsName_buchoIwanaka() {
        val result = OcrParser.parse(
            listOf(
                line("株式会社テスト", top = 0, height = 30),
                line("営業部", top = 40, height = 30),
                line("部長岩中新", top = 80, height = 60)
            ),
            "ja"
        )
        assertEquals("部長", result.title)
        assertEquals("岩中新", (result.lastName + result.firstName).replace(Regex("\\s+"), ""))
    }

    @Test
    fun testGluedTitleAndUnlistedSurnameSameSizeAsName_shuninNakajo() {
        val result = OcrParser.parse(
            listOf(
                line("株式会社テスト", top = 0, height = 30),
                line("特販部", top = 40, height = 30),
                line("主任中城政樹", top = 80, height = 60)
            ),
            "ja"
        )
        assertEquals("主任", result.title)
        assertEquals("中城政樹", (result.lastName + result.firstName).replace(Regex("\\s+"), ""))
    }

    @Test
    fun testAlreadySupportedGluedTitleRemainsUnchanged() {
        val result = OcrParser.parse(
            listOf(
                line("株式会社テスト", top = 0, height = 30),
                line("営業部", top = 40, height = 30),
                line("課長荒川康広", top = 80, height = 60)
            ),
            "ja"
        )
        assertEquals("課長", result.title)
    }

    @Test
    fun testSmallHeightGluedLineNotSplitAndWholeTitleLinesPreserved() {
        val result = OcrParser.parse(
            listOf(
                line("株式会社テスト", top = 0, height = 30),
                line("営業部", top = 40, height = 30),
                line("部長岩中新", top = 75, height = 25),
                line("山田 太郎", top = 110, height = 60)
            ),
            "ja"
        )
        assertEquals("", result.title)

        assertEquals(
            Pair("", listOf("部長代理")),
            DeptTitleExtractor.parseDepartmentAndTitlesFromLine("部長代理", "ja")
        )
        assertEquals(
            Pair("", listOf("主任研究員")),
            DeptTitleExtractor.parseDepartmentAndTitlesFromLine("主任研究員", "ja")
        )
    }

    @Test
    fun testIsSingleWholeTitleForBuchoDairi() {
        assertTrue(DeptTitleExtractor.isSingleWholeTitle("部長代理", "ja"))
    }

    @Test
    fun testWholeTitlesNotSplitWhenSameHeightAsName() {
        val bucho = OcrParser.parse(
            listOf(
                line("株式会社テスト", top = 0, height = 30),
                line("営業部", top = 40, height = 30),
                line("部長心得", top = 80, height = 60),
                line("山田 太郎", top = 150, height = 60)
            ),
            "ja"
        )
        assertEquals("部長心得", bucho.title)

        val kacho = OcrParser.parse(
            listOf(
                line("株式会社テスト", top = 0, height = 30),
                line("営業部", top = 40, height = 30),
                line("課長心得", top = 80, height = 60),
                line("山田 太郎", top = 150, height = 60)
            ),
            "ja"
        )
        assertEquals("課長心得", kacho.title)
    }
}
