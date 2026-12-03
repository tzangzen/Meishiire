package com.tzangzen.meishiire

import org.junit.Assert.assertEquals
import org.junit.Test

class BackupProgressPercentTest {

    @Test
    fun backupOverallPercent_matchesExpectedValues() {
        assertEquals(0, backupOverallPercent(1, 0, 10))
        assertEquals(7, backupOverallPercent(1, 5, 10))
        assertEquals(15, backupOverallPercent(1, 10, 10))
        assertEquals(15, backupOverallPercent(1, 0, 0))
        assertEquals(15, backupOverallPercent(2, 0, 10))
        assertEquals(57, backupOverallPercent(2, 5, 10))
        assertEquals(100, backupOverallPercent(2, 10, 10))
        assertEquals(100, backupOverallPercent(2, 0, 0))
        assertEquals(100, backupOverallPercent(2, 11, 10))
    }

    @Test
    fun restoreOverallPercent_overwrite_matchesExpectedValues() {
        assertEquals(0, restoreOverallPercent(true, 1, 0, 1))
        assertEquals(10, restoreOverallPercent(true, 1, 1, 1))
        assertEquals(10, restoreOverallPercent(true, 2, 0, 100))
        assertEquals(22, restoreOverallPercent(true, 2, 50, 100))
        assertEquals(35, restoreOverallPercent(true, 2, 100, 100))
        assertEquals(35, restoreOverallPercent(true, 3, 0, 100))
        assertEquals(55, restoreOverallPercent(true, 3, 50, 100))
        assertEquals(75, restoreOverallPercent(true, 3, 100, 100))
        assertEquals(75, restoreOverallPercent(true, 4, 0, 10))
        assertEquals(87, restoreOverallPercent(true, 4, 5, 10))
        assertEquals(100, restoreOverallPercent(true, 4, 10, 10))
        assertEquals(100, restoreOverallPercent(true, 4, 0, 0))
        assertEquals(100, restoreOverallPercent(true, 4, 11, 10))
        assertEquals(87, restoreOverallPercent(true, 9, 5, 10))
    }

    @Test
    fun restoreOverallPercent_merge_matchesExpectedValues() {
        assertEquals(0, restoreOverallPercent(false, 1, 0, 1))
        assertEquals(15, restoreOverallPercent(false, 1, 1, 1))
        assertEquals(15, restoreOverallPercent(false, 2, 5, 10))
        assertEquals(15, restoreOverallPercent(false, 3, 0, 100))
        assertEquals(42, restoreOverallPercent(false, 3, 50, 100))
        assertEquals(70, restoreOverallPercent(false, 3, 100, 100))
        assertEquals(70, restoreOverallPercent(false, 4, 0, 10))
        assertEquals(85, restoreOverallPercent(false, 4, 5, 10))
        assertEquals(100, restoreOverallPercent(false, 4, 10, 10))
        assertEquals(100, restoreOverallPercent(false, 4, 0, 0))
    }
}
