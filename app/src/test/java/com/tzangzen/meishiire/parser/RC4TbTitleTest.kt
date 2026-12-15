package com.tzangzen.meishiire.parser

import com.tzangzen.meishiire.OcrLine
import com.tzangzen.meishiire.OcrParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RC4TbTitleTest {

    private fun createContext(preferredLang: String, vararg lines: String): ParsingContext {
        val targetLines = lines.mapIndexed { idx, s ->
            IndexedLine(index = idx, raw = s, norm = s, height = 20)
        }
        val nameLine = IndexedLine(
            index = targetLines.size,
            raw = "山田 太郎",
            norm = "山田 太郎",
            height = 40
        )
        return ParsingContext(targetLines + nameLine, preferredLang = preferredLang)
    }

    private fun parseLines(preferredLang: String, vararg lines: String) =
        OcrParser.parse(
            lines.mapIndexed { idx, s ->
                OcrLine(text = s, top = idx * 30, bottom = idx * 30 + 20)
            } + OcrLine(
                text = "山田 太郎",
                top = lines.size * 30,
                bottom = lines.size * 30 + 40
            ),
            preferredLang = preferredLang
        )

    @Test
    fun testT1CompoundTitleWithDigitsAndLetters() {
        val res = parseLines("ja", "サンプル株式会社", "第7グループマネージャー")
        assertEquals("サンプル株式会社", res.company)
        assertEquals("第7グループマネージャー", res.title)

        val tech1 = DeptTitleExtractor.extract(createContext("ja", "技術1課長"))
        assertEquals("", tech1.department)
        assertEquals(listOf("技術1課長"), tech1.titles)

        assertFalse(DeptTitleExtractor.isSingleWholeTitle("技術2課課長代理", "ja"))
        val tech2 = DeptTitleExtractor.extract(createContext("ja", "技術2課課長代理"))
        assertEquals("技術2課", tech2.department)
        assertEquals(listOf("課長代理"), tech2.titles)
    }

    @Test
    fun testT2TitleWithTrailingParens() {
        val res1 = DeptTitleExtractor.extract(createContext("ja", "課長(第一工区)"))
        assertEquals("", res1.department)
        assertEquals(listOf("課長(第一工区)"), res1.titles)

        val res2 = DeptTitleExtractor.extract(createContext("ja", "労働安全コンサルタント(土木)"))
        assertEquals("", res2.department)
        assertTrue(res2.titles.isEmpty())

        val res3 = DeptTitleExtractor.extract(createContext("ja", "一級建築士(設備)"))
        assertEquals("", res3.department)
        assertTrue(res3.titles.isEmpty())
    }

    @Test
    fun testT4RepresentativeTitleVsPhoneLabel() {
        val asTitle = parseLines("ja", "代表", "サンプル株式会社")
        assertEquals("サンプル株式会社", asTitle.company)
        assertEquals("代表", asTitle.title)
        assertEquals("", asTitle.phoneMain)

        val asPhone = parseLines("ja", "代表", "03-1111-2222")
        assertEquals("03-1111-2222", asPhone.phoneMain)
        assertEquals("", asPhone.title)
    }
}
