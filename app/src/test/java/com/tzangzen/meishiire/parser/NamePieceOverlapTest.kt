package com.tzangzen.meishiire.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class NamePieceOverlapTest {

    @Test
    fun overlappingLeftRightNamePiecesAreMerged() {
        val ctx = ParsingContext(
            allLines = listOf(
                IndexedLine(
                    index = 0,
                    raw = "株式会社デンソーテン",
                    norm = "株式会社デンソーテン",
                    height = 34,
                    left = 65,
                    top = 292,
                    right = 324,
                    bottom = 326
                ),
                IndexedLine(
                    index = 1,
                    raw = "西川",
                    norm = "西川",
                    height = 55,
                    left = 66,
                    top = 194,
                    right = 190,
                    bottom = 249
                ),
                IndexedLine(
                    index = 2,
                    raw = "彰",
                    norm = "彰",
                    height = 65,
                    left = 158,
                    top = 189,
                    right = 307,
                    bottom = 254
                )
            ),
            preferredLang = "ja"
        )
        val res = NameExtractor.extract(ctx, "株式会社デンソーテン")
        assertEquals("西川", res.lastName)
        assertEquals("彰", res.firstName)
    }

    @Test
    fun overlappingNoisePieceBetweenNamePiecesIsNotMerged() {
        val ctx = ParsingContext(
            allLines = listOf(
                IndexedLine(
                    index = 0,
                    raw = "株式会社デンソーテン",
                    norm = "株式会社デンソーテン",
                    height = 34,
                    left = 65,
                    top = 292,
                    right = 324,
                    bottom = 326
                ),
                IndexedLine(
                    index = 1,
                    raw = "太田",
                    norm = "太田",
                    height = 52,
                    left = 70,
                    top = 197,
                    right = 186,
                    bottom = 249
                ),
                IndexedLine(
                    index = 2,
                    raw = "日",
                    norm = "日",
                    height = 50,
                    left = 165,
                    top = 198,
                    right = 259,
                    bottom = 248
                ),
                IndexedLine(
                    index = 3,
                    raw = "隆",
                    norm = "隆",
                    height = 62,
                    left = 232,
                    top = 191,
                    right = 309,
                    bottom = 253
                )
            ),
            preferredLang = "ja"
        )
        val res = NameExtractor.extract(ctx, "株式会社デンソーテン")
        assertFalse((res.lastName + res.firstName).contains("日"))
    }
}
