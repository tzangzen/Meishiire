package com.tzangzen.meishiire.parser

import org.junit.Assert.assertEquals
import org.junit.Test

class AddressTailNoiseTest {

    @Test
    fun testPostalColonFixed() {
        assertEquals(
            "〒104-0032東京都中央区八丁堀4-13-4",
            AddressExtractor.cleanTail("〒104:0032東京都中央区八丁堀4-13-4")
        )
    }

    @Test
    fun testTrailingTelCharRemoved() {
        assertEquals(
            "〒131-0031 東京都墨田区墨田5丁目43番14号",
            AddressExtractor.cleanTail("〒131-0031 東京都墨田区墨田5丁目43番14号電")
        )
    }

    @Test
    fun testTrailingBareDomainRemovedForJapanese() {
        assertEquals(
            "〒289-1708 千葉県山武郡横芝光町篠本根切5-1",
            AddressExtractor.cleanTail("〒289-1708 千葉県山武郡横芝光町篠本根切5-1 ogamat.co.jp")
        )
    }

    @Test
    fun testUnchangedCases() {
        assertEquals(
            "〒100-0005 東京都千代田区丸の内1-1-1 電気ビル",
            AddressExtractor.cleanTail("〒100-0005 東京都千代田区丸の内1-1-1 電気ビル")
        )
        assertEquals(
            "1-1 Marunouchi, Tokyo www.example.com",
            AddressExtractor.cleanTail("1-1 Marunouchi, Tokyo www.example.com")
        )
        assertEquals(
            "東京都千代田区電気街1-1",
            AddressExtractor.cleanTail("東京都千代田区電気街1-1")
        )
    }
}
