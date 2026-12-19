package com.tzangzen.meishiire.parser

import com.tzangzen.meishiire.OcrLine
import com.tzangzen.meishiire.OcrParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AddressPostalOnlySkipTest {

    private fun line(text: String, top: Int, height: Int = 30, right: Int = 300): OcrLine =
        OcrLine(text = text, left = 0, top = top, right = right, bottom = top + height)

    @Test
    fun testPostalOnlySkipsDeptNoiseWithoutSwallowingDept() {
        val result = OcrParser.parse(
            listOf(
                line("株式会社テスト", top = 0),
                line("〒224-8501", top = 40),
                line("ECU技術開発部", top = 80),
                line("神奈川県横浜市都筑区牛久保3-9-1", top = 120)
            ),
            "ja"
        )
        assertTrue(result.address.contains("牛久保3-9-1"))
        assertTrue(result.department.contains("ECU技術開発部"))
    }

    @Test
    fun testPostalOnlySkipsNameNoiseAndPreservesName() {
        val result = OcrParser.parse(
            listOf(
                line("〒143-0006", top = 0),
                line("日比野嘉一", top = 40),
                line("東京都大田区平和島6-1-1", top = 80)
            ),
            "ja"
        )
        assertTrue(result.address.contains("平和島6-1-1"))
        assertEquals("日比野嘉一", result.lastName + result.firstName)
    }

    @Test
    fun testDirectAndAdjacentPostalAddressUnchanged() {
        val singleLine = OcrParser.parse(
            listOf(
                line("〒224-8501 神奈川県横浜市都筑区牛久保3-9-1", top = 0)
            ),
            "ja"
        )
        assertEquals("〒224-8501 神奈川県横浜市都筑区牛久保3-9-1", singleLine.address)

        val twoLines = OcrParser.parse(
            listOf(
                line("〒224-8501", top = 0),
                line("神奈川県横浜市都筑区牛久保3-9-1", top = 40)
            ),
            "ja"
        )
        assertEquals("〒224-8501 神奈川県横浜市都筑区牛久保3-9-1", twoLines.address)
    }

    @Test
    fun testPostalOnlyDoesNotSkipPhoneOrEmail() {
        val noAddrAfter = OcrParser.parse(
            listOf(
                line("〒224-8501", top = 0),
                line("TEL 045-123-4567", top = 40),
                line("E-mail:a@b.co.jp", top = 80)
            ),
            "ja"
        )
        assertEquals("〒224-8501", noAddrAfter.address)

        val addrAfterPhone = OcrParser.parse(
            listOf(
                line("〒224-8501", top = 0),
                line("TEL 045-123-4567", top = 40),
                line("神奈川県横浜市都筑区牛久保3-9-1", top = 80)
            ),
            "ja"
        )
        assertEquals("〒224-8501", addrAfterPhone.address)
    }
}
