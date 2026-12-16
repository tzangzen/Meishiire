package com.tzangzen.meishiire.parser

import org.junit.Assert.assertEquals
import org.junit.Test

class RD1TEmailPrefixTest {

    private fun createContext(preferredLang: String, vararg lines: String): ParsingContext {
        val indexed = lines.mapIndexed { idx, s ->
            IndexedLine(index = idx, raw = s, norm = s, height = 20)
        }
        return ParsingContext(indexed, preferredLang = preferredLang)
    }

    @Test
    fun testOcrNoiseSingleCharAfterGluedEmailLabel() {
        assertEquals(
            "tiejun.qiu@jingdeporc.cn",
            ContactExtractor.extract(createContext("en", "E-mailt tiejun.qiu@jingdeporc.cn")).email
        )
        assertEquals(
            "peilan.huang@huitonglianluo.tw",
            ContactExtractor.extract(createContext("en", "E-mailt peilan.huang @huitonglianluo.tw")).email
        )
    }

    @Test
    fun testLeadingDotAfterColonEmailLabel() {
        assertEquals(
            "humphrey.lovelace@starlightneon.com",
            ContactExtractor.extract(createContext("en", "E-mail:. humphrey.lovelace@starlightneon.com")).email
        )
        assertEquals(
            "chienfan.luo@hhjewelry.hk",
            ContactExtractor.extract(createContext("en", "E-mail:. chienfan.luo@hhjewelry.hk")).email
        )
    }

    @Test
    fun testGluedAndStandardEmailLabelRegression() {
        assertEquals(
            "taro@example.co.jp",
            ContactExtractor.extract(createContext("ja", "E-mailtaro@example.co.jp")).email
        )
        assertEquals(
            "john.doe@x.com",
            ContactExtractor.extract(createContext("en", "E-mailjohn.doe@x.com")).email
        )
        assertEquals(
            "taro@example.co.jp",
            ContactExtractor.extract(createContext("ja", "E-mail: taro@example.co.jp")).email
        )
    }
}
