package com.tzangzen.meishiire.parser

import org.junit.Assert.assertTrue
import org.junit.Test

class TitleSplitGapTest {

    @Test
    fun splitTitleAllowsGapUpToOnePointSixLineHeights() {
        val ctx = ParsingContext(
            allLines = listOf(
                IndexedLine(0, "ケイヒン株式会社", "ケイヒン株式会社", height = 34, left = 261, top = 43, right = 568, bottom = 77),
                IndexedLine(1, "港湾運送営業部プロジェクトカーゴ営業課", "港湾運送営業部プロジェクトカーゴ営業課", height = 28, left = 287, top = 115, right = 747, bottom = 143),
                IndexedLine(2, "課", "課", height = 31, left = 109, top = 195, right = 143, bottom = 226),
                IndexedLine(3, "長小林秀規", "長小林秀規", height = 70, left = 216, top = 176, right = 684, bottom = 246)
            ),
            preferredLang = "ja"
        )
        val result = DeptTitleExtractor.extract(ctx)
        assertTrue(
            "titles 应包含「課長」，实际为: ${result.titles}",
            result.titles.contains("課長")
        )
    }
}
