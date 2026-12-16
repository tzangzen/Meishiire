package com.tzangzen.meishiire.parser

import com.tzangzen.meishiire.OcrParser
import com.tzangzen.meishiire.OcrResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RF6TTest {

    private fun parseCard(vararg lines: String, lang: String = "ja"): OcrResult =
        OcrParser.parse(lines.joinToString("\n"), lang)

    @Test
    fun testLabelOAsZeroRestored() {
        val compactFax = parseCard("架空株式会社", "T 06-6370-3989 FO552-11-1304")
        assertEquals("06-6370-3989", compactFax.phoneMain)
        assertEquals("0552-11-1304", compactFax.fax)

        val telZero = parseCard("架空株式会社", "TEL O99-123-4567")
        assertEquals("099-123-4567", telZero.phoneMain)
    }

    @Test
    fun testPostalTOPrefixNotTreatedAsPhone() {
        val res = parseCard("架空株式会社", "TO60-0807 北海道札幌市架空区1-1")
        assertTrue(
            "address should start with 〒060-0807 or TO60-0807, got: ${res.address}",
            res.address.startsWith("〒060-0807") || res.address.startsWith("TO60-0807")
        )
        assertEquals("", res.phoneMain)
        assertEquals("", res.fax)
    }

    @Test
    fun testZhChuanYeAsFaxLabel() {
        val res = parseCard("架空科技有限公司", "传頁:025-8559-6881", lang = "zh-CN")
        assertTrue("fax should not be empty", res.fax.isNotEmpty())
        assertEquals("025-8559-6881", res.fax)
    }

    @Test
    fun testMailPrefixWithoutAtNotBareWebsite() {
        val withUrl = parseCard(
            "架空株式会社",
            "E-mail a.yamadakakuu-nori.co.jp",
            "URL https://kakuu-nori.co.jp"
        )
        assertEquals("https://kakuu-nori.co.jp", withUrl.website)

        val mailOnly = parseCard(
            "架空株式会社",
            "E-mail a.yamadakakuu-nori.co.jp"
        )
        assertEquals("", mailOnly.website)
    }

    @Test
    fun testPrefixedWebsiteOverridesBareDomain() {
        val both = parseCard(
            "架空株式会社",
            "yamadakakuu.co.jp",
            "http://www.kakuu.co.jp"
        )
        assertEquals("http://www.kakuu.co.jp", both.website)

        val bareOnly = parseCard("架空株式会社", "kakuu.co.jp")
        assertEquals("kakuu.co.jp", bareOnly.website)
    }
}
