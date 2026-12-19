package com.tzangzen.meishiire.parser

import com.tzangzen.meishiire.OcrLine
import com.tzangzen.meishiire.OcrParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CompanyLegalPrefixJoinTest {

    @Test
    fun testBelowAlignedLegalPrefixJoinsNameAndIgnoresShortLatinLogo() {
        val res = OcrParser.parse(
            listOf(
                OcrLine(text = "一般社団法人", left = 156, top = 28, right = 327, bottom = 60),
                OcrLine(text = "JSPE", left = 23, top = 68, right = 128, bottom = 96),
                OcrLine(text = "プラズマ・核融合学会", left = 154, top = 58, right = 598, bottom = 110),
                OcrLine(text = "会長", left = 154, top = 140, right = 210, bottom = 166),
                OcrLine(text = "花田 磨砂也", left = 154, top = 180, right = 360, bottom = 215)
            ),
            preferredLang = "ja"
        )
        assertEquals("一般社団法人プラズマ・核融合学会", res.company)
        assertEquals("会長", res.title)
        assertEquals("花田", res.lastName)
        assertEquals("磨砂也", res.firstName)
        assertEquals(listOf(0, 2), res.sourceLines["company"])
    }

    @Test
    fun testRightSameRowLegalPrefixJoinsMixedLatinKanaName() {
        val res = OcrParser.parse(
            listOf(
                OcrLine(text = "株式会社", left = 59, top = 40, right = 184, bottom = 77),
                OcrLine(text = "SKテック", left = 182, top = 34, right = 428, bottom = 89)
            ),
            preferredLang = "ja"
        )
        assertEquals("株式会社SKテック", res.company)
        assertEquals(listOf(0, 1), res.sourceLines["company"])
    }

    @Test
    fun testStandaloneLegalPrefixDoesNotJoinDigitsOrTitle() {
        val res = OcrParser.parse(
            listOf(
                OcrLine(text = "株式会社", left = 50, top = 30, right = 170, bottom = 60),
                OcrLine(text = "ISO9001", left = 50, top = 68, right = 170, bottom = 92),
                OcrLine(text = "課長", left = 180, top = 32, right = 250, bottom = 58)
            ),
            preferredLang = "ja"
        )
        assertEquals("株式会社", res.company)
        assertEquals("課長", res.title)
        assertEquals(listOf(0), res.sourceLines["company"])
    }

    @Test
    fun testMultipleCandidatesPickClosestAndDisabledOutsideJa() {
        val ctxJa = ParsingContext(
            allLines = listOf(
                IndexedLine(index = 0, raw = "一般財団法人", norm = "一般財団法人", height = 30, left = 100, top = 20, right = 280, bottom = 50),
                IndexedLine(index = 1, raw = "エンジニアリング協会", norm = "エンジニアリング協会", height = 30, left = 100, top = 56, right = 420, bottom = 86),
                IndexedLine(index = 2, raw = "事業開発部", norm = "事業開発部", height = 24, left = 100, top = 92, right = 240, bottom = 116)
            ),
            preferredLang = "ja"
        )
        assertEquals("一般財団法人エンジニアリング協会", CompanyExtractor.extract(ctxJa))
        assertTrue(ctxJa.isConsumed(1))

        val ctxEn = ParsingContext(
            allLines = listOf(
                IndexedLine(index = 0, raw = "株式会社", norm = "株式会社", height = 30, left = 100, top = 20, right = 220, bottom = 50),
                IndexedLine(index = 1, raw = "日本風力発電協会", norm = "日本風力発電協会", height = 30, left = 100, top = 56, right = 380, bottom = 86)
            ),
            preferredLang = "en"
        )
        assertEquals("株式会社", CompanyExtractor.extract(ctxEn))
    }
}
