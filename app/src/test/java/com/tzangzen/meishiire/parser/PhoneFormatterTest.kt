package com.tzangzen.meishiire.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneFormatterTest {

    @Test
    fun testSpacesAndFullWidthNormalization() {
        // 空格、全角数字与全角连字符处理，段落空格规整为连字符
        val result = PhoneFormatter.format("０３ １２３４ ５６７８")
        assertEquals("03-1234-5678", result.formatted)
        assertFalse(result.isUncertain)
        assertEquals("0312345678", result.formatted.filter { it.isDigit() })

        val result2 = PhoneFormatter.format("０３－１２３４－５６７８")
        assertEquals("03-1234-5678", result2.formatted)
        assertFalse(result2.isUncertain)
    }

    @Test
    fun testParenthesesConversion() {
        // 括号写法转为连字符写法
        val r1 = PhoneFormatter.format("(03) 1234-5678")
        assertEquals("03-1234-5678", r1.formatted)
        assertFalse(r1.isUncertain)

        val r2 = PhoneFormatter.format("03(1234)5678")
        assertEquals("03-1234-5678", r2.formatted)
        assertFalse(r2.isUncertain)

        val r3 = PhoneFormatter.format("(090) 1234 5678")
        assertEquals("090-1234-5678", r3.formatted)
        assertFalse(r3.isUncertain)
    }

    @Test
    fun testInternationalPrefix() {
        // 保留国际区号并规范化段落
        val r1 = PhoneFormatter.format("+81 3 1234 5678")
        assertEquals("+81-3-1234-5678", r1.formatted)
        assertFalse(r1.isUncertain)

        val r2 = PhoneFormatter.format("+81-3-1234-5678")
        assertEquals("+81-3-1234-5678", r2.formatted)
        assertFalse(r2.isUncertain)

        val r3 = PhoneFormatter.format("+86 (21) 1234-5678")
        assertEquals("+86-21-1234-5678", r3.formatted)
        assertFalse(r3.isUncertain)
    }

    @Test
    fun testExtensionStripping() {
        // 分机号不并入号码
        val r1 = PhoneFormatter.format("03-1234-5678 (内線 123)")
        assertEquals("03-1234-5678", r1.formatted)
        assertFalse(r1.isUncertain)

        val r2 = PhoneFormatter.format("03-1234-5678 Ext. 8899")
        assertEquals("03-1234-5678", r2.formatted)
        assertFalse(r2.isUncertain)
    }

    @Test
    fun testDigitSequenceInvariance() {
        // 数字序列前后一致性严格断言
        val rawList = listOf(
            "03-1234-5678",
            "090-9988-7766",
            "+81-90-1122-3344",
            "(06) 6666-7777",
            "０１２０－１１－２２３３"
        )
        for (raw in rawList) {
            val res = PhoneFormatter.format(raw)
            val digitsBefore = TextNormalizer.normalize(raw).replace(Regex("""(?i)\s*(?:内線|Ext).*"""), "").filter { it.isDigit() }
            val digitsAfter = res.formatted.filter { it.isDigit() }
            assertEquals("数字序列必须保持不变: $raw", digitsBefore, digitsAfter)
        }
    }

    @Test
    fun testInvalidOrTooShortNumbers() {
        // 不足7位或位数明显不对，保持原样并标为不确定
        val r1 = PhoneFormatter.format("12345")
        assertTrue(r1.isUncertain)
        assertEquals("12345", r1.formatted)

        val r2 = PhoneFormatter.format("ABC-DEF")
        assertTrue(r2.isUncertain)
    }
}
