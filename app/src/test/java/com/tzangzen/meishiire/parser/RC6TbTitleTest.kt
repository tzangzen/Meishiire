package com.tzangzen.meishiire.parser

import com.tzangzen.meishiire.OcrLine
import com.tzangzen.meishiire.OcrParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RC6TbTitleTest {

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
    fun testGurubuNormalizeAndNegativeLookahead() {
        val normCtx = createContext("ja", "システム設計グルーブマネージャー")
        val normRes = DeptTitleExtractor.extract(normCtx)
        assertEquals("", normRes.department)
        assertEquals(listOf("システム設計グループマネージャー"), normRes.titles)

        val e2eNorm = parseLines("ja", "サンプル株式会社", "システム設計グルーブマネージャー")
        assertEquals("システム設計グループマネージャー", e2eNorm.title)

        val keepCtx = createContext("ja", "設計グルーブグループ長")
        val keepRes = DeptTitleExtractor.extract(keepCtx)
        assertEquals("", keepRes.department)
        assertEquals(listOf("設計グルーブグループ長"), keepRes.titles)
        assertFalse(keepRes.titles.any { it.contains("グループグループ") })
    }

    @Test
    fun testSplitTitleMergeWithNameRemainder() {
        val leftLine = IndexedLine(
            index = 0,
            raw = "課",
            norm = "課",
            height = 20,
            left = 40,
            top = 100,
            right = 60,
            bottom = 120
        )
        val rightLine = IndexedLine(
            index = 1,
            raw = "長 山田",
            norm = "長 山田",
            height = 20,
            left = 70,
            top = 100,
            right = 150,
            bottom = 120
        )
        val bigNameLine = IndexedLine(
            index = 2,
            raw = "佐藤 花子",
            norm = "佐藤 花子",
            height = 40,
            left = 40,
            top = 160,
            right = 200,
            bottom = 200
        )
        val ctx = ParsingContext(listOf(leftLine, rightLine, bigNameLine), preferredLang = "ja")
        val res = DeptTitleExtractor.extract(ctx)
        assertTrue(res.titles.contains("課長"))
        assertEquals("山田", ctx.nameRemainder[1])
        assertTrue(ctx.isConsumed(0))
        assertFalse(ctx.isConsumed(1))

        val e2e = OcrParser.parse(
            listOf(
                OcrLine(text = "サンプル株式会社", left = 40, top = 20, right = 300, bottom = 50),
                OcrLine(text = "課", left = 40, top = 80, right = 60, bottom = 100),
                OcrLine(text = "長 山田", left = 70, top = 80, right = 150, bottom = 100),
                OcrLine(text = "太郎", left = 170, top = 80, right = 210, bottom = 100)
            ),
            preferredLang = "ja"
        )
        assertEquals("課長", e2e.title)
        assertEquals("山田", e2e.lastName)
        assertEquals("太郎", e2e.firstName)
    }

    @Test
    fun testSpacedTitlePrefixBeforeName() {
        val ctx = createContext("ja", "課 長 山田 太郎")
        val res = DeptTitleExtractor.extract(ctx)
        assertEquals(listOf("課長"), res.titles)
        assertEquals("山田 太郎", ctx.nameRemainder[0])
    }
}
