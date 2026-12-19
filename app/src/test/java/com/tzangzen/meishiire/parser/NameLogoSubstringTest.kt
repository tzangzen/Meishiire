package com.tzangzen.meishiire.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NameLogoSubstringTest {

    @Test
    fun logoSubstringOfCompanyIsExcludedWhenOtherCandidateExists() {
        val ctx = ParsingContext(
            allLines = listOf(
                IndexedLine(
                    index = 0,
                    raw = "鹿島",
                    norm = "鹿島",
                    height = 59,
                    left = 53,
                    top = 153,
                    right = 161,
                    bottom = 212
                ),
                IndexedLine(
                    index = 1,
                    raw = "岩田憲彦",
                    norm = "岩田憲彦",
                    height = 58,
                    left = 305,
                    top = 203,
                    right = 576,
                    bottom = 261
                ),
                IndexedLine(
                    index = 2,
                    raw = "鹿島建設株式会社",
                    norm = "鹿島建設株式会社",
                    height = 30,
                    left = 309,
                    top = 327,
                    right = 510,
                    bottom = 357
                )
            ),
            preferredLang = "ja"
        )
        val res = NameExtractor.extract(ctx, "鹿島建設株式会社")
        assertEquals("岩田憲彦", res.lastName + res.firstName)
    }

    @Test
    fun logoSubstringFallbackKeptWhenNoOtherCandidate() {
        val ctx = ParsingContext(
            allLines = listOf(
                IndexedLine(
                    index = 0,
                    raw = "鹿島",
                    norm = "鹿島",
                    height = 59,
                    left = 53,
                    top = 153,
                    right = 161,
                    bottom = 212
                ),
                IndexedLine(
                    index = 1,
                    raw = "鹿島建設株式会社",
                    norm = "鹿島建設株式会社",
                    height = 30,
                    left = 309,
                    top = 327,
                    right = 510,
                    bottom = 357
                )
            ),
            preferredLang = "ja"
        )
        val res = NameExtractor.extract(ctx, "鹿島建設株式会社")
        assertTrue((res.lastName + res.firstName).isNotEmpty())
    }
}
