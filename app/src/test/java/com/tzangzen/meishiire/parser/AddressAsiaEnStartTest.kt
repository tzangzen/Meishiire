package com.tzangzen.meishiire.parser

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AddressAsiaEnStartTest {

    @Test
    fun testAsiaEnglishAddressStartLinesMatch() {
        val positives = listOf(
            "2nd FL., No.49, Sec. 3, Zhone Shan N. Rd., Taipei, Taiwan, R. O. C.",
            "557, Gyeongin-ro, Guro-gu, Seoul, Republic of Korea",
            "2F, 56, Cheongnyong-ro,",
            "18F-1808, SMART UP TOWER, 44, Charyong-ro 48beon-gil, Uichang-gu,",
            "2A Tampines Industrial Avenue 2"
        )
        for (line in positives) {
            assertTrue("Expected address start line: $line", AddressExtractor.isAddressStartLine(line))
        }
    }

    @Test
    fun testNonAddressLinesDoNotMatch() {
        val negatives = listOf(
            "FENG SHUN CONSTRUCTION CO.,LTD",
            "President",
            "TEL:886-2-25866917 FAX:886-2-25860785",
            "Hun Tae, Kim",
            "2024 Annual Report Seoul Co.,Ltd"
        )
        for (line in negatives) {
            assertFalse("Expected non-address line: $line", AddressExtractor.isAddressStartLine(line))
        }
    }
}
