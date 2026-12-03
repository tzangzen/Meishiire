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
}
