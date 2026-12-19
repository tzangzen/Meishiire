package com.tzangzen.meishiire.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AddressTrailingPostalTest {

    private fun makeContext(vararg lines: String, preferredLang: String = "ja"): ParsingContext {
        val indexed = lines.mapIndexed { idx, text ->
            IndexedLine(index = idx, raw = text, norm = text, height = 18)
        }
        return ParsingContext(allLines = indexed, preferredLang = preferredLang)
    }

    @Test
    fun testExplicitSuffixWithMisreadPostalGlyph() {
        val result = AddressExtractor.extract(
            makeContext("東京都港区芝3-23-1セレスティン芝三井ビル8階テ105-0014")
        )
        assertTrue(result.contains("105-0014") || result.contains("1050014"))
        assertFalse(result.contains("テ105"))
        assertTrue(result.startsWith("105") || result.startsWith("〒105") || result.contains("東京都港区芝3-23-1"))
    }

    @Test
    fun testTrailingBarePostal() {
        assertEquals(
            "〒674-8555 兵庫県明石市大久保町西脇64番地",
            AddressExtractor.extract(makeContext("兵庫県明石市大久保町西脇64番地674-8555"))
        )
    }

    @Test
    fun testPlainAddressWithoutPostalRemainsUnchanged() {
        assertEquals(
            "東京都千代田区丸の内1-1-1",
            AddressExtractor.extract(makeContext("東京都千代田区丸の内1-1-1"))
        )
    }
}
