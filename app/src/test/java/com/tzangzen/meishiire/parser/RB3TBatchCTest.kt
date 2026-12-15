package com.tzangzen.meishiire.parser

import org.junit.Assert.assertEquals
import org.junit.Test

class RB3TBatchCTest {

    private fun createContext(preferredLang: String, vararg lines: String): ParsingContext {
        val indexed = lines.mapIndexed { idx, s ->
            IndexedLine(index = idx, raw = s, norm = s, height = 20)
        }
        return ParsingContext(indexed, preferredLang = preferredLang)
    }

    @Test
    fun testC1EmailDomainHostFix() {
        assertEquals(
            "taro@example.co.jp",
            ContactExtractor.extract(createContext("ja", "E-mail: taro@example.cojp")).email
        )
        assertEquals(
            "taro@example.co.jp",
            ContactExtractor.extract(createContext("ja", "taro@example.co.ip")).email
        )
        assertEquals(
            "taro@example.co.jp",
            ContactExtractor.extract(createContext("ja", "taro@example.co.jp")).email
        )
        assertEquals(
            "taro@example.com",
            ContactExtractor.extract(createContext("ja", "taro@example.com")).email
        )
        assertEquals(
            "taro@jp.example.com",
            ContactExtractor.extract(createContext("ja", "taro@jp.example.com")).email
        )
        assertEquals(
            "taro@mail.example.ne.jp",
            ContactExtractor.extract(createContext("ja", "taro@mail.example.ne.jp")).email
        )
        assertEquals(
            "taro.cojp@example.com",
            ContactExtractor.extract(createContext("ja", "taro.cojp@example.com")).email
        )
    }

    @Test
    fun testC2PostalTToMarkAndInvoiceExclusion() {
        assertEquals(
            "〒660-0082 兵庫県尼崎市サンプル町1-1",
            AddressExtractor.extract(createContext("ja", "T660-0082 兵庫県尼崎市サンプル町1-1"))
        )
        assertEquals(
            "〒660-0082 兵庫県尼崎市サンプル町1-1",
            AddressExtractor.extract(createContext("ja", "T 660-0082 兵庫県尼崎市サンプル町1-1"))
        )
        assertEquals(
            "〒660-0082 兵庫県尼崎市サンプル町1-1",
            AddressExtractor.extract(createContext("ja", "〒660-0082 兵庫県尼崎市サンプル町1-1"))
        )
        assertEquals(
            "",
            AddressExtractor.extract(createContext("ja", "T1234567890123"))
        )
        assertEquals(
            "東京都千代田区サンプル1-1 T1234567890123",
            AddressExtractor.extract(createContext("ja", "東京都千代田区サンプル1-1 T1234567890123"))
        )
    }
}
