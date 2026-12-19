package com.tzangzen.meishiire.parser

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AddressEnContinuationTest {

    @Test
    fun testEnglishCityCountryContinuationLinesMatch() {
        val positives = listOf(
            "Makati City, Metro Manila, Philippines",
            "Zhongshan City, Gungdong province, China."
        )
        for (line in positives) {
            assertTrue("Expected address continuation line: $line", AddressExtractor.isAddressContinuationLine(line))
        }
    }

    @Test
    fun testNonContinuationLinesDoNotMatch() {
        val negatives = listOf(
            "Tel. No.: +63(0)2 8811-2638",
            "Email: matsuda.taro@shmz-sample.biz",
            "President",
            "FENG SHUN CONSTRUCTION CO.,LTD"
        )
        for (line in negatives) {
            assertFalse("Expected non-continuation line: $line", AddressExtractor.isAddressContinuationLine(line))
        }
    }
}
