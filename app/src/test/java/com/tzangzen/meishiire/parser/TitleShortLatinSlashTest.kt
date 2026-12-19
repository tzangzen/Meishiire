package com.tzangzen.meishiire.parser

import com.tzangzen.meishiire.OcrLine
import com.tzangzen.meishiire.OcrParser
import com.tzangzen.meishiire.OcrResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TitleShortLatinSlashTest {

    private fun parseCard(vararg lines: String, lang: String = "ja"): OcrResult =
        OcrParser.parse(lines.joinToString("\n"), lang)

    @Test
    fun testIsLikelyStandalonePersonNameSlashGuard() {
        assertFalse(NameExtractor.isLikelyStandalonePersonName("代表取締役／中小企業診断士", 33, 45))
        assertTrue(NameExtractor.isLikelyStandalonePersonName("山田太郎", 50, 50))
        assertFalse(NameExtractor.isLikelyStandalonePersonName("Taro/Yamada", 50, 50))
    }

    @Test
    fun testShortLatinTitleFallback() {
        val res = parseCard("株式会社テスト", "営業部", "GL", "山田 太郎")
        assertEquals("GL", res.title)
    }

    @Test
    fun testSlashCompoundTitleWithSameHeightAsName() {
        val lines = listOf(
            OcrLine("株式会社テスト", left = 100, top = 40, right = 400, bottom = 70),
            OcrLine("代表取締役／中小企業診断士", left = 100, top = 100, right = 500, bottom = 145),
            OcrLine("江口 淳", left = 100, top = 160, right = 300, bottom = 205)
        )
        val res = OcrParser.parse(lines, "ja")
        assertEquals("代表取締役中小企業診断士", res.title.replace(Regex("""[\s/／]+"""), ""))
        assertEquals("江口", res.lastName)
        assertEquals("淳", res.firstName)
    }

    @Test
    fun testMeaninglessTwoLetterLatinLineIgnored() {
        for (line in listOf("KK", "AB")) {
            val parsed = DeptTitleExtractor.parseDepartmentAndTitlesFromLine(line, "ja")
            assertTrue(parsed == null || parsed.second.isEmpty())
        }
    }
}
