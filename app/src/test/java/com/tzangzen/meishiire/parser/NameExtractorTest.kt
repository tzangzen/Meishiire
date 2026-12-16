package com.tzangzen.meishiire.parser

import org.junit.Assert.assertEquals
import org.junit.Test

class NameExtractorTest {

    private fun extractName(text: String, preferredLang: String = "ja"): NameParseResult {
        val ctx = ParsingContext(
            allLines = listOf(IndexedLine(index = 0, raw = text, norm = text, height = 40)),
            preferredLang = preferredLang
        )
        return NameExtractor.extract(ctx)
    }

    @Test
    fun testKatakanaRoInMiddleOfHanNameCorrected() {
        val res = extractName("山ロ太郎")
        assertEquals("山口", res.lastName)
        assertEquals("太郎", res.firstName)
    }

    @Test
    fun testKatakanaNiAtEndOfHanNameCorrected() {
        val res = extractName("田ニ")
        assertEquals("田", res.lastName)
        assertEquals("二", res.firstName)
    }

    @Test
    fun testKatakanaNiAtStartOfNameUnchanged() {
        val res = extractName("ニ田")
        assertEquals("ニ田", res.lastName)
        assertEquals("", res.firstName)
    }

    @Test
    fun testRealKatakanaNameUnchanged() {
        val res = extractName("ロバート")
        assertEquals("ロバート", res.lastName)
        assertEquals("", res.firstName)
    }

    @Test
    fun testKatakanaProlongedMarkInMiddleOfHanNameCorrected() {
        val res = extractName("佐ー木")
        assertEquals("佐", res.lastName)
        assertEquals("一木", res.firstName)
    }

    @Test
    fun testKatakanaProlongedMarkWithSpaceInHanNameCorrected() {
        val res = extractName("田中 ー郎")
        assertEquals("田中", res.lastName)
        assertEquals("一郎", res.firstName)
    }
}
