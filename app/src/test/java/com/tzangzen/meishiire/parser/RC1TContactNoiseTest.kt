package com.tzangzen.meishiire.parser

import org.junit.Assert.assertEquals
import org.junit.Test

class RC1TContactNoiseTest {

    private fun createContext(preferredLang: String, vararg lines: String): ParsingContext {
        val indexed = lines.mapIndexed { idx, s ->
            IndexedLine(index = idx, raw = s, norm = s, height = 20)
        }
        return ParsingContext(indexed, preferredLang = preferredLang)
    }

    @Test
    fun testN1ParenAt() {
        assertEquals(
            "taro@example.co.jp",
            ContactExtractor.extract(createContext("ja", "taro(@example.co.jp")).email
        )
    }

    @Test
    fun testN2MisrecognizedAt() {
        assertEquals(
            ContactParseResult(email = "taro@example.co.jp", website = ""),
            ContactExtractor.extract(createContext("ja", "E-mail: taro©example.co.jp"))
        )
        assertEquals(
            ContactParseResult(email = "taro@example.co.jp", website = ""),
            ContactExtractor.extract(createContext("ja", "E-mail:taroGexample.co.jp"))
        )
        assertEquals(
            "",
            ContactExtractor.extract(createContext("ja", "BIGexample.co.jp")).email
        )
    }

    @Test
    fun testN3MailDotPrefix() {
        assertEquals(
            "taro@example.co.jp",
            ContactExtractor.extract(createContext("ja", "E-mail.taro @example.co.jp")).email
        )
        assertEquals(
            "mail.team@example.com",
            ContactExtractor.extract(createContext("ja", "mail.team@example.com")).email
        )
    }

    @Test
    fun testN4SecondLevelTldDotFix() {
        assertEquals(
            "taro@example.co.jp",
            ContactExtractor.extract(createContext("ja", "taro@example.co jp")).email
        )
        assertEquals(
            "www.example.co.jp",
            ContactExtractor.extract(createContext("ja", "www.example.co,jp")).website
        )
    }

    @Test
    fun testN5LocalSpaceToUnderscore() {
        assertEquals(
            "yamada_taro@example.co.jp",
            ContactExtractor.extract(createContext("ja", "yamada taro@example.co.jp")).email
        )
        assertEquals(
            "taro@example.co.jp",
            ContactExtractor.extract(createContext("ja", "abc taro@example.co.jp")).email
        )
    }

    @Test
    fun testN6DomainSpaceRemoval() {
        assertEquals(
            "taro@example.co.jp",
            ContactExtractor.extract(createContext("ja", "taro@exam ple.co.jp")).email
        )
        assertEquals(
            "taro@example.co.jp",
            ContactExtractor.extract(createContext("ja", "taro@example.co.jp TEL 03-0000-0000")).email
        )
    }

    @Test
    fun testN7HostZeroToOAndIpSubdomain() {
        assertEquals(
            "www.foobar.co.jp",
            ContactExtractor.extract(createContext("ja", "www.f0obar.co.jp")).website
        )
        assertEquals(
            "www.a100b.co.jp",
            ContactExtractor.extract(createContext("ja", "www.a100b.co.jp")).website
        )
        assertEquals(
            "www.3000.co.jp",
            ContactExtractor.extract(createContext("ja", "www.3000.co.jp")).website
        )
        assertEquals(
            "taro@jp.example.com",
            ContactExtractor.extract(createContext("ja", "taro@ip.example.com")).email
        )
        assertEquals(
            "http://ip.example.com",
            ContactExtractor.extract(createContext("ja", "http://ip.example.com")).website
        )
    }

    @Test
    fun testN8EmailLabelExcludesBareWebsite() {
        assertEquals(
            "",
            ContactExtractor.extract(createContext("ja", "E-mail: example.co.jp")).website
        )
        assertEquals(
            "example.co.jp",
            ContactExtractor.extract(createContext("ja", "example.co.jp")).website
        )
    }
}
