package com.tzangzen.meishiire.parser

import org.junit.Assert.assertEquals
import org.junit.Test

class R5T1EmailStitchTest {

    private fun createContext(preferredLang: String, vararg lines: String): ParsingContext {
        val indexed = lines.mapIndexed { idx, s ->
            IndexedLine(index = idx, raw = s, norm = s, height = 20)
        }
        return ParsingContext(indexed, preferredLang = preferredLang)
    }

    @Test
    fun testEmailPunctuationSpaceStitching() {
        val cases = listOf(
            "taro . tanaka@example.co.jp" to "taro.tanaka@example.co.jp",
            "taro - tanaka@example.com" to "taro-tanaka@example.com",
            "info@example. co.jp" to "info@example.co.jp",
            "info@example .co.jp" to "info@example.co.jp"
        )
        for ((line, expected) in cases) {
            val result = ContactExtractor.extract(createContext("en", line))
            assertEquals(expected, result.email)
        }
    }

    @Test
    fun testEmailLabelProtection() {
        assertEquals(
            "info@example.co.jp",
            ContactExtractor.extract(createContext("en", "Mail. info@example.co.jp")).email
        )
        assertEquals(
            "info@example.co.jp",
            ContactExtractor.extract(createContext("en", "E-mail. info@example.co.jp")).email
        )
    }

    @Test
    fun testUnchangedEmailAndNonEmailLine() {
        assertEquals(
            "info@example.co.jp",
            ContactExtractor.extract(createContext("en", "E-mail: info@example.co.jp")).email
        )
        assertEquals(
            "",
            ContactExtractor.extract(createContext("en", "TEL 03 - 1234 - 5678")).email
        )
    }

    @Test
    fun testEmailAndWebsiteOnSameLine() {
        val result = ContactExtractor.extract(
            createContext("en", "info@example.co.jp www.example.co.jp")
        )
        assertEquals("info@example.co.jp", result.email)
        assertEquals("www.example.co.jp", result.website)
    }

    @Test
    fun testSingleLetterEmailLabelProtection() {
        assertEquals("info@example.co.jp", ContactExtractor.extract(createContext("en", "E. info@example.co.jp")).email)
        assertEquals("taro.tanaka@example.co.jp", ContactExtractor.extract(createContext("en", "E. taro . tanaka@example.co.jp")).email)
        assertEquals("info@e.com", ContactExtractor.extract(createContext("en", "info@e. com")).email)
    }
}
