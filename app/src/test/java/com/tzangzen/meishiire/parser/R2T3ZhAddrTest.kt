package com.tzangzen.meishiire.parser

import com.tzangzen.meishiire.OcrLine
import com.tzangzen.meishiire.OcrParser
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class R2T3ZhAddrTest {
    private data class Box(val s: String, val l: Int = 0, val t: Int = 0, val r: Int = 0, val b: Int = 0)
    private fun createContext(preferredLang: String, vararg lines: Box): ParsingContext =
        ParsingContext(lines.mapIndexed { idx, x ->
            IndexedLine(index = idx, raw = x.s, norm = x.s, height = 20, left = x.l, top = x.t, right = x.r, bottom = x.b)
        }, preferredLang = preferredLang)
    private val twBoxes = arrayOf(
        Box("臺中市大里區國光路二段500號", 797, 636, 1079, 682),
        Box("TEL +886 4 4282 3421", 226, 652, 442, 686),
        Box("大里產創廣場 5樓", 792, 678, 966, 715)
    )

    @Test fun testZhTwSkipsInterleavedTel() {
        val res = AddressExtractor.extract(createContext("zh-TW", *twBoxes))
        assertTrue(res.contains("500號") && res.contains("5樓") && !res.contains("TEL"))
    }

    @Test fun testZhCnSkipsInterleavedLines() {
        val res = AddressExtractor.extract(createContext("zh-CN",
            Box("四川省成都市成华区建设路9号", 774, 610, 1059, 646),
            Box("直通028-67098845", 230, 636, 419, 666),
            Box("高地中心9层", 775, 650, 897, 678),
            Box("M: +86 137-62523114", 233, 669, 457, 697)
        ))
        assertTrue(res.contains("9号") && res.contains("高地中心9层") && !res.contains("直通") && !res.contains("137"))
    }

    @Test fun testNegativeSameColumnJaAndNoCoords() {
        val sameCol = AddressExtractor.extract(createContext("zh-CN",
            Box("四川省成都市成华区建设路9号", 774, 610, 1059, 646),
            Box("电话 0571-88886666", 774, 650, 1000, 680),
            Box("高地中心9层", 775, 690, 897, 720)
        ))
        assertFalse(sameCol.contains("电话") || sameCol.contains("高地中心9层"))
        val jaRes = AddressExtractor.extract(createContext("ja",
            twBoxes[0].copy(s = "東京都港区芝5-7-1"), twBoxes[1].copy(s = "TEL 03-1234-5678"), twBoxes[2].copy(s = "芝ビル 5F")
        ))
        assertFalse(jaRes.contains("芝ビル"))
        val noCoord = AddressExtractor.extract(createContext("zh-TW", *twBoxes.map { Box(it.s) }.toTypedArray()))
        assertFalse(noCoord.contains("5樓"))
    }

    @Test fun testFullCardZhTwWithConsumedTel() {
        val res = OcrParser.parse(twBoxes.map { OcrLine(text = it.s, left = it.l, top = it.t, right = it.r, bottom = it.b) }, "zh-TW")
        assertTrue(res.address.contains("5樓"))
    }
}
