package com.tzangzen.meishiire.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class P53d2AddressExtractorTest {

    private fun createContext(vararg lines: String): ParsingContext {
        val indexed = lines.mapIndexed { idx, s ->
            IndexedLine(index = idx, raw = s, norm = s, height = 20)
        }
        return ParsingContext(indexed, preferredLang = "en")
    }

    @Test
    fun testSingleLineAddresses() {
        val cases = listOf(
            "500 Market Street, Floor 9 Denver, CO 80202, USA",
            "12 Harbour Drive, Level 3 Sydney NSW 2000",
            "1 Raffles Place, Tower 2 Singapore 048616",
            "20 Fenchurch Street London EC3M 3BY, United Kingdom"
        )
        for (line in cases) {
            assertTrue("Expected start line: $line", AddressExtractor.isAddressStartLine(line))
            assertEquals(line, AddressExtractor.extract(createContext(line)))
        }
    }

    @Test
    fun testTwoLineAddresses() {
        val usLine1 = "12 Harbour Drive, Level 3"
        val usLine2 = "San Diego, CA 92101, USA"
        assertTrue(AddressExtractor.isAddressStartLine(usLine1))
        assertTrue(AddressExtractor.isAddressContinuationLine(usLine2))
        assertEquals(
            "$usLine1 $usLine2",
            AddressExtractor.extract(createContext(usLine1, usLine2))
        )

        val sgLine1 = "1 Raffles Place, Tower 2"
        val sgLine2 = "Singapore 048616"
        assertTrue(AddressExtractor.isAddressStartLine(sgLine1))
        assertTrue(AddressExtractor.isAddressContinuationLine(sgLine2))
        assertEquals(
            "$sgLine1 $sgLine2",
            AddressExtractor.extract(createContext(sgLine1, sgLine2))
        )
    }

    @Test
    fun testDottedAbbreviationAndPostalTailStart() {
        assertTrue(AddressExtractor.isAddressStartLine("450 Oak Dr."))
        assertTrue(AddressExtractor.isAddressStartLine("15 River View, Singapore 048616"))
        assertTrue(AddressExtractor.isAddressContinuationLine("London EC3M 3BY, United Kingdom"))
    }

    @Test
    fun testNegativeNonAddressLines() {
        val negatives = listOf(
            "Senior Manager",
            "Tel. +1 206 555 6467",
            "E-mail: a@b.com",
            "Vector Cloud Ltd.",
            "2024 Annual Report",
            "100 Plaza Inc."
        )
        for (line in negatives) {
            assertFalse("Expected non-address line: $line", AddressExtractor.isAddressStartLine(line))
            assertEquals("", AddressExtractor.extract(createContext(line)))
        }
    }
}
