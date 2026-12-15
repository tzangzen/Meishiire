package com.tzangzen.meishiire.parser

import org.junit.Assert.assertEquals
import org.junit.Test

class RC3TPhoneFaxTest {

    private fun createContext(preferredLang: String, vararg lines: String): ParsingContext {
        val indexed = lines.mapIndexed { idx, s ->
            IndexedLine(index = idx, raw = s, norm = s, height = 20)
        }
        return ParsingContext(indexed, preferredLang = preferredLang)
    }

    @Test
    fun testZhLabelOcrConfusion() {
        val res = PhoneExtractor.extract(createContext("ja", "电话 03-1111-2222 侍真 03-1111-3333"))
        assertEquals("03-1111-2222", res.phoneMain)
        assertEquals("03-1111-3333", res.fax)
    }

    @Test
    fun testSecondUnlabeledFixedLineBecomesFax() {
        val res = PhoneExtractor.extract(createContext("ja", "TEL 03-1111-2222 03-1111-3333"))
        assertEquals("03-1111-2222", res.phoneMain)
        assertEquals("03-1111-3333", res.fax)
    }

    @Test
    fun testCoordinatePairStandaloneFaxLabel() {
        val context = ParsingContext(
            listOf(
                IndexedLine(index = 0, raw = "FAX", norm = "FAX", height = 20, left = 10, top = 100, right = 60, bottom = 120),
                IndexedLine(index = 1, raw = "03-1111-3333", norm = "03-1111-3333", height = 20, left = 70, top = 100, right = 220, bottom = 120)
            ),
            preferredLang = "ja"
        )
        val res = PhoneExtractor.extract(context)
        assertEquals("03-1111-3333", res.fax)
        assertEquals("", res.phoneMain)
    }

    @Test
    fun testLoneUnlabeledFixedLineBecomesFax() {
        val res = PhoneExtractor.extract(createContext("ja", "TEL 03-1111-2222", "03-1111-3333"))
        assertEquals("03-1111-2222", res.phoneMain)
        assertEquals("03-1111-3333", res.fax)
    }

    @Test
    fun testSeparatorAndSpacedDigitsFixes() {
        assertEquals(
            "03-1111-2222",
            PhoneExtractor.extract(createContext("ja", "TEL (O3)1111-2222")).phoneMain
        )
        assertEquals(
            "03-1111-2222",
            PhoneExtractor.extract(createContext("ja", "TEL 03一1111一2222")).phoneMain
        )
        assertEquals(
            "03-1111-2222",
            PhoneExtractor.extract(createContext("ja", "TEL 03)1111-2222")).phoneMain
        )
        assertEquals(
            "03-1111-2222",
            PhoneExtractor.extract(createContext("ja", "TEL 0 3 - 1111 - 2222")).phoneMain
        )
    }

    @Test
    fun testTelImmediatelyFollowedByDigitsAndDialin() {
        assertEquals(
            "03-1111-2222",
            PhoneExtractor.extract(createContext("ja", "TEL03-1111-2222")).phoneMain
        )
        val dialin = PhoneExtractor.extract(createContext("ja", "TEL 03-1111-2222", "ダイヤルイン 03-1111-4444"))
        assertEquals("03-1111-2222", dialin.phoneMain)
        assertEquals("03-1111-4444", dialin.phoneDirect)
    }

    @Test
    fun testTollFreeStillDropped() {
        val res = PhoneExtractor.extract(createContext("ja", "フリーダイヤル 0120-123-456"))
        assertEquals("", res.phoneMain)
        assertEquals("", res.phoneDirect)
        assertEquals("", res.phoneMobile)
        assertEquals("", res.fax)
    }
}
