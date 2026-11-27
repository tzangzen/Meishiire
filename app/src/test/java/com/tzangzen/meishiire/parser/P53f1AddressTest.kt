package com.tzangzen.meishiire.parser

import com.tzangzen.meishiire.OcrLine
import com.tzangzen.meishiire.OcrParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class P53f1AddressTest {

    private fun createContext(vararg lines: String): ParsingContext {
        val indexed = lines.mapIndexed { idx, s ->
            IndexedLine(index = idx, raw = s, norm = s, height = 20)
        }
        return ParsingContext(indexed, preferredLang = "en")
    }

    @Test
    fun testEnglishNumberAndNoSpaceStartSingleLineAddresses() {
        val cases = listOf(
            "One Wellington Place, Floor 7",
            "Two Harbour Square, Suite 8 Ottawa, ON K1P 5G4, Canada",
            "Three Rivers Road",
            "7Kings Road, Unit 4 London SW1A 1AA"
        )
        for (line in cases) {
            assertTrue("Expected start line: $line", AddressExtractor.isAddressStartLine(line))
            assertEquals(line, AddressExtractor.extract(createContext(line)))
        }
    }

    @Test
    fun testTwoLineCanadianAndNumberStartAddresses() {
        val numStartLine1 = "One Wellington Place, Floor 7"
        val caLine2 = "Ottawa, ON K1P 5G4, Canada"
        assertTrue(AddressExtractor.isAddressStartLine(numStartLine1))
        assertTrue(AddressExtractor.isAddressContinuationLine(caLine2))
        assertEquals(
            "$numStartLine1 $caLine2",
            AddressExtractor.extract(createContext(numStartLine1, caLine2))
        )

        val granvilleLine1 = "500 Granville Street, Suite 12"
        val vancouverLine2 = "Vancouver, BC V6B 1A1"
        assertTrue(AddressExtractor.isAddressStartLine(granvilleLine1))
        assertTrue(AddressExtractor.isAddressContinuationLine(vancouverLine2))
        assertEquals(
            "$granvilleLine1 $vancouverLine2",
            AddressExtractor.extract(createContext(granvilleLine1, vancouverLine2))
        )
    }

    @Test
    fun testNegativeNonAddressLines() {
        val negatives = listOf(
            "One Direction",
            "Two Years of Experience",
            "Three Rivers Capital Inc.",
            "One Vector Cloud Ltd.",
            "Senior Manager",
            "Tel. +1 206 555 6467",
            "2Way Audio",
            "5Star Plaza"
        )
        for (line in negatives) {
            assertFalse("Expected non-address line: $line", AddressExtractor.isAddressStartLine(line))
            assertEquals("", AddressExtractor.extract(createContext(line)))
        }
    }

    @Test
    fun testFullCardParsePreservesCompanyDeptTitleName() {
        val lines = listOf(
            OcrLine(text = "Northbridge Robotics Inc.", left = 80, top = 40, right = 720, bottom = 120),
            OcrLine(text = "Engineering Division", left = 80, top = 160, right = 360, bottom = 190),
            OcrLine(text = "Senior Manager", left = 80, top = 200, right = 310, bottom = 230),
            OcrLine(text = "Daniel Carter", left = 80, top = 250, right = 420, bottom = 305),
            OcrLine(text = "daniel.carter@example.com", left = 80, top = 330, right = 460, bottom = 355),
            OcrLine(text = "TEL +1 555 234 5678", left = 80, top = 370, right = 360, bottom = 395),
            OcrLine(text = "One Wellington Place, Floor 7", left = 80, top = 410, right = 540, bottom = 435),
            OcrLine(text = "Ottawa, ON K1P 5G4, Canada", left = 80, top = 445, right = 520, bottom = 470)
        )
        val result = OcrParser.parse(lines, preferredLang = "en")
        assertEquals("Northbridge Robotics Inc.", result.company)
        assertEquals("Engineering Division", result.department)
        assertEquals("Senior Manager", result.title)
        assertEquals("Carter", result.lastName)
        assertEquals("Daniel", result.firstName)
        assertEquals("daniel.carter@example.com", result.email)
        assertEquals("One Wellington Place, Floor 7 Ottawa, ON K1P 5G4, Canada", result.address)
    }
}
