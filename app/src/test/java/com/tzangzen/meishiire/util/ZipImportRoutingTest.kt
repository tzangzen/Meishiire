package com.tzangzen.meishiire.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ZipImportRoutingTest {

    @Test
    fun testIsExactlyOneCsvEntry() {
        assertTrue(ZipImportRoutingUtil.isExactlyOneCsvEntry(listOf("cards.csv")))
        assertTrue(ZipImportRoutingUtil.isExactlyOneCsvEntry(listOf("CARDS.CSV")))
        assertTrue(ZipImportRoutingUtil.isExactlyOneCsvEntry(listOf("folder/", "data.csv")))
        assertFalse(ZipImportRoutingUtil.isExactlyOneCsvEntry(listOf("cards.csv", "extra.txt")))
        assertFalse(ZipImportRoutingUtil.isExactlyOneCsvEntry(listOf("data.xlsx")))
        assertFalse(ZipImportRoutingUtil.isExactlyOneCsvEntry(emptyList()))
    }
}
