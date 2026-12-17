package com.tzangzen.meishiire

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.StringReader
import java.nio.charset.StandardCharsets

class CsvExportHelperTest {

    @Test
    fun writeMeishiCsv_exportsIdTagsAndSpecialChars() {
        val cards = listOf(
            Meishi(
                id = 7,
                lastName = "山田",
                firstName = "太郎",
                company = "A, \"B\"\nC",
                phoneMobile = "09012345678",
                tags = listOf("a", "b")
            ),
            Meishi(id = 8, lastName = "佐藤", firstName = "花子")
        )
        val out = ByteArrayOutputStream()
        CsvExportHelper.writeMeishiCsv(cards, out)
        val text = out.toString(StandardCharsets.UTF_8.name())

        assertTrue(text.startsWith("\uFEFF"))
        val body = text.removePrefix("\uFEFF")
        val headerCols = body.substringBefore("\r\n").split(",")
        assertEquals(17, headerCols.size)
        assertEquals("ID", headerCols.last())

        val parser = CsvStreamReader.CsvRowParser(StringReader(body))
        val header = parser.nextRow()!!
        val dataRows = generateSequence { parser.nextRow() }.toList()
        assertEquals(17, header.size)
        assertEquals(2, dataRows.size)
        assertEquals("A, \"B\"\nC", dataRows[0][4])
        assertEquals("=09012345678", dataRows[0][9])
        assertEquals("a;b", dataRows[0][15])
        assertEquals("7", dataRows[0][16])
        assertEquals("8", dataRows[1][16])
    }

    @Test
    fun splitTags_parsesAndDeduplicates() {
        assertEquals(listOf("a", "b"), CsvExportHelper.splitTags("a;b"))
        assertEquals(listOf("a", "b"), CsvExportHelper.splitTags(" a ； b ;;a"))
        assertEquals(emptyList<String>(), CsvExportHelper.splitTags(""))
    }

    @Test
    fun writeMeishiCsv_wrapsDigitsOnlyPhonesAndPreservesEmptyOrHyphenated() {
        val cards = listOf(
            Meishi(
                id = 1,
                lastName = "田中",
                firstName = "一郎",
                phoneMain = "03-1234-5678",
                phoneDirect = "+819012345678",
                phoneMobile = "09012345678",
                fax = "",
                email = "a@example.com"
            )
        )
        val out = ByteArrayOutputStream()
        CsvExportHelper.writeMeishiCsv(cards, out)
        val body = out.toString(StandardCharsets.UTF_8.name()).removePrefix("\uFEFF")
        val dataLine = body.split("\r\n")[1]
        val cols = dataLine.split(",")

        assertEquals("03-1234-5678", cols[7])
        assertEquals("=\"+819012345678\"", cols[8])
        assertEquals("=\"09012345678\"", cols[9])
        assertEquals("", cols[10])
        assertTrue(dataLine.contains("=\"09012345678\",,a@example.com"))
    }

    @Test
    fun phoneCell_skipsWrappingForSpacesAndEscapesCommas() {
        assertEquals("03 1234 5678", CsvExportHelper.phoneCell("03 1234 5678"))
        assertEquals("\"0312345678,\"", CsvExportHelper.phoneCell("0312345678,"))
        assertEquals("", CsvExportHelper.phoneCell(""))
        assertEquals("", CsvExportHelper.phoneCell(null))
    }

    @Test
    fun phoneCell_wrapsPlusPrefixedFormattedPhonesAndUnwraps() {
        val hyphenated = CsvExportHelper.phoneCell("+81-3-1234-5678")
        val spaced = CsvExportHelper.phoneCell("+81 3 1234 5678")
        val parenthesized = CsvExportHelper.phoneCell("+81(3)1234-5678")

        assertEquals("=\"+81-3-1234-5678\"", hyphenated)
        assertEquals("=\"+81 3 1234 5678\"", spaced)
        assertEquals("=\"+81(3)1234-5678\"", parenthesized)
        assertEquals("+81-3-1234-5678", CsvExportHelper.unwrapTextCell(hyphenated))
        assertEquals("+81 3 1234 5678", CsvExportHelper.unwrapTextCell(spaced))
        assertEquals("+81(3)1234-5678", CsvExportHelper.unwrapTextCell(parenthesized))
    }

    @Test
    fun unwrapTextCell_handlesLiteralAndParsedForms() {
        assertEquals("09012345678", CsvExportHelper.unwrapTextCell("=\"09012345678\""))
        assertEquals("09012345678", CsvExportHelper.unwrapTextCell("=09012345678"))
        assertEquals("+819012345678", CsvExportHelper.unwrapTextCell("=\"+819012345678\""))
        assertEquals("+819012345678", CsvExportHelper.unwrapTextCell("=+819012345678"))
        assertEquals("09012345678", CsvExportHelper.unwrapTextCell("09012345678"))
        assertEquals("=\"abc", CsvExportHelper.unwrapTextCell("=\"abc"))
        assertEquals("=abc", CsvExportHelper.unwrapTextCell("=abc"))
        assertEquals("", CsvExportHelper.unwrapTextCell("=\"\""))
    }

    @Test
    fun writeMeishiCsv_roundTripWithCsvRowParserAndUnwrap() {
        val cards = listOf(
            Meishi(
                id = 42,
                lastName = "鈴木",
                firstName = "健太",
                phoneMain = "03-1234-5678",
                phoneDirect = "+819012345678",
                phoneMobile = "09012345678",
                fax = "",
                address = "東京都千代田区1-1, 2F"
            )
        )
        val out = ByteArrayOutputStream()
        CsvExportHelper.writeMeishiCsv(cards, out)
        val body = out.toString(StandardCharsets.UTF_8.name()).removePrefix("\uFEFF")
        assertTrue(body.contains("=\"09012345678\""))

        val parser = CsvStreamReader.CsvRowParser(StringReader(body))
        parser.nextRow() // header
        val row = parser.nextRow()!!

        assertEquals("=09012345678", row[9])
        assertEquals("=+819012345678", row[8])
        assertEquals("03-1234-5678", CsvExportHelper.unwrapTextCell(row[7]))
        assertEquals("+819012345678", CsvExportHelper.unwrapTextCell(row[8]))
        assertEquals("09012345678", CsvExportHelper.unwrapTextCell(row[9]))
        assertEquals("", CsvExportHelper.unwrapTextCell(row[10]))
        assertEquals("東京都千代田区1-1, 2F", row[13])
        assertEquals("42", row[16])
    }
}
