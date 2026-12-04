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
        assertEquals("09012345678", dataRows[0][9])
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
}
