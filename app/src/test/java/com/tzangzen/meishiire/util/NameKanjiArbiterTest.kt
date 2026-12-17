package com.tzangzen.meishiire.util

import com.tzangzen.meishiire.CharBox
import com.tzangzen.meishiire.OcrLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NameKanjiArbiterTest {

    @Test
    fun testTierBReplacesWhenZhFreqAtLeastFiveTimesJaAndUpdatesCharBoxes() {
        // 真实频次表：是=180，明=2647（2647 >= 5 * 180），且非变体
        val jaLines = listOf(
            OcrLine(
                text = "李 是",
                left = 10,
                top = 10,
                right = 110,
                bottom = 50,
                charBoxes = listOf(
                    CharBox('李', 10, 50, 10, 50),
                    CharBox('是', 70, 110, 10, 50)
                )
            )
        )
        val zhLines = listOf(
            OcrLine(text = "李明", left = 10, top = 10, right = 110, bottom = 50)
        )

        val res = NameKanjiArbiter.arbitrate(jaLines, zhLines)
        assertEquals(1, res.size)
        assertEquals("李 明", res[0].text)
        assertEquals(listOf('李', '明'), res[0].charBoxes?.map { it.char })
    }

    @Test
    fun testTierBDoesNotReplaceWhenFreqRatioInsufficient() {
        // 真实频次表：是=180，旻=6（6 < 5 * 180）
        val jaLines = listOf(
            OcrLine(text = "李是", left = 10, top = 10, right = 110, bottom = 50)
        )
        val zhLines = listOf(
            OcrLine(text = "李旻", left = 10, top = 10, right = 110, bottom = 50)
        )

        val res = NameKanjiArbiter.arbitrate(jaLines, zhLines)
        assertEquals("李是", res[0].text)
    }

    @Test
    fun testTierAReplacesWhenEmailSegmentEdgeMatchesReading() {
        // 真实表：樹(freq=1446, ju/ki/tateru/ueru) vs 林(freq=928, hayashi/rin)
        // 928 >= 0.5 * 1446 且 < 5 * 1446，仅靠 A 档读音命中触发
        val jaLines = listOf(
            OcrLine(text = "藤田樹", left = 10, top = 10, right = 150, bottom = 50),
            OcrLine(text = "E-mail : t.hayashi@example.com", left = 10, top = 100, right = 350, bottom = 130)
        )
        val zhLines = listOf(
            OcrLine(text = "藤田林", left = 10, top = 10, right = 150, bottom = 50)
        )

        val res = NameKanjiArbiter.arbitrate(jaLines, zhLines)
        assertEquals("藤田林", res[0].text)
        assertEquals("E-mail : t.hayashi@example.com", res[1].text)
    }

    @Test
    fun testTierADoesNotReplaceWhenReadingInMiddleOfSegment() {
        val jaLines = listOf(
            OcrLine(text = "藤田樹", left = 10, top = 10, right = 150, bottom = 50),
            OcrLine(text = "ahayashib@example.com", left = 10, top = 100, right = 350, bottom = 130)
        )
        val zhLines = listOf(
            OcrLine(text = "藤田林", left = 10, top = 10, right = 150, bottom = 50)
        )

        val res = NameKanjiArbiter.arbitrate(jaLines, zhLines)
        assertEquals("藤田樹", res[0].text)
    }

    @Test
    fun testVariantVetoPreventsReplacement() {
        // 真实表：彌(freq=135) 与 弥(freq=1605 >= 5 * 135) 互为变体；彦(1464) 与 彥(0) 互为变体
        val jaLines = listOf(
            OcrLine(text = "田中彌", left = 10, top = 10, right = 150, bottom = 50),
            OcrLine(text = "文彥", left = 10, top = 60, right = 120, bottom = 100)
        )
        val zhLines = listOf(
            OcrLine(text = "田中弥", left = 10, top = 10, right = 150, bottom = 50),
            OcrLine(text = "文彦", left = 10, top = 60, right = 120, bottom = 100)
        )

        val res = NameKanjiArbiter.arbitrate(jaLines, zhLines)
        assertEquals("田中彌", res[0].text)
        assertEquals("文彥", res[1].text)
    }

    @Test
    fun testRejectsTwoDiffsLengthMismatchLowIoUZeroBoxAndNonKanji() {
        val jaLines = listOf(
            OcrLine(text = "李是是", left = 0, top = 0, right = 100, bottom = 40),
            OcrLine(text = "李是", left = 0, top = 50, right = 100, bottom = 90),
            OcrLine(text = "李是", left = 0, top = 100, right = 100, bottom = 140),
            OcrLine(text = "李是", left = 0, top = 150, right = 0, bottom = 190),
            OcrLine(text = "山田タ", left = 0, top = 200, right = 100, bottom = 240)
        )
        val zhLines = listOf(
            OcrLine(text = "李明明", left = 0, top = 0, right = 100, bottom = 40),
            OcrLine(text = "李明明", left = 0, top = 50, right = 100, bottom = 90),
            OcrLine(text = "李明", left = 80, top = 100, right = 180, bottom = 140),
            OcrLine(text = "李明", left = 0, top = 150, right = 100, bottom = 190),
            OcrLine(text = "山田明", left = 0, top = 200, right = 100, bottom = 240)
        )

        val res = NameKanjiArbiter.arbitrate(jaLines, zhLines)
        assertEquals(jaLines.map { it.text }, res.map { it.text })
    }

    @Test
    fun testDisabledOrMissingResourcesReturnsOriginalLines() {
        val jaLines = listOf(
            OcrLine(text = "李是", left = 10, top = 10, right = 110, bottom = 50)
        )
        val zhLines = listOf(
            OcrLine(text = "李明", left = 10, top = 10, right = 110, bottom = 50)
        )

        val disabledRes = NameKanjiArbiter.arbitrateInternal(
            jaLines = jaLines,
            zhLines = zhLines,
            enabled = false
        )
        assertEquals(jaLines, disabledRes)

        val emptyTables = NameKanjiArbiter.loadTables { null }
        assertNull(emptyTables.freq['明'])
        val missingRes = NameKanjiArbiter.arbitrateInternal(
            jaLines = jaLines,
            zhLines = zhLines,
            enabled = true,
            tables = emptyTables
        )
        assertEquals(jaLines, missingRes)
    }
}
