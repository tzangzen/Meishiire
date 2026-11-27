package com.tzangzen.meishiire.parser

import com.tzangzen.meishiire.OcrLine
import com.tzangzen.meishiire.OcrParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class P53d4ZhAddressTest {

    private fun createContext(preferredLang: String, vararg lines: String): ParsingContext {
        val indexed = lines.mapIndexed { idx, s ->
            IndexedLine(index = idx, raw = s, norm = s, height = 20)
        }
        return ParsingContext(indexed, preferredLang = preferredLang)
    }

    @Test
    fun testSimplifiedChineseTwoLineAddresses() {
        val cases = listOf(
            "江苏省苏州市工业园区星湖街328号" to "创意产业园B座1608室",
            "浙江省杭州市滨江区江南大道188号" to "2号星云大厦",
            "湖北省武汉市洪山区珞喻路99号" to "光谷科技中心15层"
        )
        for ((line1, line2) in cases) {
            assertTrue("Expected start line: $line1", AddressExtractor.isAddressStartLine(line1))
            assertTrue("Expected continuation line: $line2", AddressExtractor.isAddressContinuationLine(line2))
            assertEquals(
                "$line1 $line2",
                AddressExtractor.extract(createContext("zh-CN", line1, line2))
            )
        }
    }

    @Test
    fun testTraditionalChineseTwoLineAddresses() {
        val cases = listOf(
            "台北市信義區松仁路100號" to "遠景金融大樓18樓",
            "臺中市西屯區市政路400號" to "3期誠信廣場"
        )
        for ((line1, line2) in cases) {
            assertTrue("Expected start line: $line1", AddressExtractor.isAddressStartLine(line1))
            assertTrue("Expected continuation line: $line2", AddressExtractor.isAddressContinuationLine(line2))
            assertEquals(
                "$line1 $line2",
                AddressExtractor.extract(createContext("zh-TW", line1, line2))
            )
        }
    }

    @Test
    fun testHongKongAndMacauAddresses() {
        val singleLine = "香港中環德輔道中68號萬宜大廈15樓1502室"
        assertTrue(AddressExtractor.isAddressStartLine(singleLine))
        assertEquals(singleLine, AddressExtractor.extract(createContext("zh-TW", singleLine)))

        val hkLine1 = "香港九龍尖沙咀廣東道25號"
        val hkLine2 = "海港城A座9樓"
        assertTrue(AddressExtractor.isAddressStartLine(hkLine1))
        assertTrue(AddressExtractor.isAddressContinuationLine(hkLine2))
        assertEquals(
            "$hkLine1 $hkLine2",
            AddressExtractor.extract(createContext("zh-TW", hkLine1, hkLine2))
        )

        assertTrue(AddressExtractor.isAddressStartLine("九龍旺角彌敦道580號"))
        assertTrue(AddressExtractor.isAddressStartLine("新界沙田源禾路18號"))
        assertTrue(AddressExtractor.isAddressStartLine("澳門新馬路120號"))
        assertFalse(AddressExtractor.isAddressStartLine("香港雲端路橋有限公司"))
    }

    @Test
    fun testNegativeDepartmentAndPhoneNotMerged() {
        val addrStart = "江苏省苏州市工业园区星湖街328号"
        assertEquals(
            addrStart,
            AddressExtractor.extract(createContext("zh-CN", addrStart, "品质市场部"))
        )
        assertEquals(
            addrStart,
            AddressExtractor.extract(createContext("zh-CN", addrStart, "TEL 0512-5555-0188 1608室"))
        )

        val nonAddressLines = listOf("品质市场部", "数字化中心", "品质市场处")
        for (line in nonAddressLines) {
            assertFalse("Expected non-start line: $line", AddressExtractor.isAddressStartLine(line))
            assertFalse("Expected non-continuation line: $line", AddressExtractor.isAddressContinuationLine(line))
        }
    }

    @Test
    fun testJapaneseAndEnglishAddressRegression() {
        assertTrue(AddressExtractor.isAddressStartLine("つくば市吾妻1-1-1"))
        assertTrue(AddressExtractor.isAddressStartLine("横浜市西区みなとみらい"))

        val jaLine1 = "東京都千代田区丸の内1-1-1"
        val jaLine2 = "丸の内センタービル 10F"
        assertEquals(
            "$jaLine1 $jaLine2",
            AddressExtractor.extract(createContext("ja", jaLine1, jaLine2))
        )

        val enLine1 = "12 Harbour Drive, Level 3"
        val enLine2 = "San Diego, CA 92101, USA"
        assertEquals(
            "$enLine1 $enLine2",
            AddressExtractor.extract(createContext("en", enLine1, enLine2))
        )
    }

    @Test
    fun testDepartmentWithShiCharNotMisclassifiedAsAddressFullCard() {
        val lines = listOf(
            OcrLine(text = "启明智造科技有限公司", left = 80, top = 40, right = 600, bottom = 90),
            OcrLine(text = "运营主管", left = 80, top = 110, right = 260, bottom = 140),
            OcrLine(text = "品质市场处", left = 80, top = 150, right = 300, bottom = 180),
            OcrLine(text = "陈志明", left = 80, top = 210, right = 260, bottom = 270),
            OcrLine(text = "TEL: +86 755 5555 0199", left = 80, top = 300, right = 460, bottom = 325),
            OcrLine(text = "zhiming.chen@example.cn", left = 80, top = 340, right = 480, bottom = 365),
            OcrLine(text = "江苏省苏州市工业园区星湖街328号", left = 80, top = 385, right = 620, bottom = 410),
            OcrLine(text = "创意产业园B座1608室", left = 80, top = 420, right = 440, bottom = 445)
        )
        val result = OcrParser.parse(lines, preferredLang = "zh-CN")
        assertEquals("启明智造科技有限公司", result.company)
        assertEquals("品质市场处", result.department)
        assertEquals("江苏省苏州市工业园区星湖街328号 创意产业园B座1608室", result.address)
    }
}
