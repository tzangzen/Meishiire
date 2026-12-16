package com.tzangzen.meishiire.parser

import com.tzangzen.meishiire.OcrParser
import com.tzangzen.meishiire.OcrResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RF4TTest {

    private fun parseCard(vararg lines: String, lang: String = "ja"): OcrResult =
        OcrParser.parse(lines.joinToString("\n"), lang)

    private fun assertNoFieldContains(res: OcrResult, vararg forbidden: String) {
        val fields = listOf(
            res.lastName, res.firstName, res.lastNameKana, res.firstNameKana,
            res.company, res.department, res.title,
            res.phoneMain, res.phoneDirect, res.phoneMobile, res.fax,
            res.email, res.website, res.address, res.extraNotes
        )
        for (token in forbidden) {
            for (value in fields) {
                assertFalse("unexpected [$token] in [$value]", value.contains(token))
            }
        }
    }

    @Test
    fun testJaAddressLabelsStripped() {
        val cases = listOf(
            "本社 〒100-0001 東京都千代田区架空1-1-1" to "〒100-0001 東京都千代田区架空1-1-1",
            "架空支店東京都千代田区架空1-1-1" to "東京都千代田区架空1-1-1",
            "【本社】〒100-0001 東京都千代田区架空1-1-1" to "〒100-0001 東京都千代田区架空1-1-1",
            "本社: 〒100-0001 東京都千代田区架空1-1-1" to "〒100-0001 東京都千代田区架空1-1-1",
            "本社T100-0001 東京都千代田区架空1-1-1" to "〒100-0001 東京都千代田区架空1-1-1"
        )
        for ((addrLine, expected) in cases) {
            val res = parseCard("架空株式会社", addrLine, "山田 太郎")
            assertEquals("address for [$addrLine]", expected, res.address)
        }
        assertTrue(
            parseCard("架空株式会社", "本社T100-0001 東京都千代田区架空1-1-1", "山田 太郎")
                .address.startsWith("〒100-0001")
        )
    }

    @Test
    fun testAddressNotStrippedWhenPrefectureOrTPostalOrNonJa() {
        val tPostal = parseCard("架空株式会社", "T100-0001 東京都千代田区架空1-1-1", "山田 太郎")
        assertEquals("〒100-0001 東京都千代田区架空1-1-1", tPostal.address)

        val prefContainsPref = parseCard("架空株式会社", "東京都府中市架空町1-1", "山田 太郎")
        assertEquals("東京都府中市架空町1-1", prefContainsPref.address)

        val zhCn = parseCard("架空有限公司", "总部 北京市朝阳区架空路1号", "张伟", lang = "zh-CN")
        assertEquals("总部 北京市朝阳区架空路1号", zhCn.address)

        val zhTw = parseCard("架空股份有限公司", "台北市信義區架空路100號", "陳志明", lang = "zh-TW")
        assertEquals("台北市信義區架空路100號", zhTw.address)

        val en = parseCard("Fictional Inc.", "Head Office: 100 Fictional Ave, New York, NY 10001", "John Smith", lang = "en")
        assertEquals("100 Fictional Ave, New York, NY 10001", en.address)
    }

    @Test
    fun testAdjacentAddressesHeadOfficeFirst() {
        val res = parseCard(
            "架空株式会社",
            "本社 〒100-0001 東京都千代田区架空1-1-1",
            "架空支店 〒530-0001 大阪府大阪市北区架空2-2-2",
            "山田 太郎"
        )
        assertEquals("〒100-0001 東京都千代田区架空1-1-1", res.address)
        assertNoFieldContains(res, "架空支店", "530-0001", "大阪", "架空2-2-2")
    }

    @Test
    fun testAdjacentAddressesHeadOfficeSecond() {
        val res = parseCard(
            "架空株式会社",
            "架空支店 〒530-0001 大阪府大阪市北区架空2-2-2",
            "本社 〒100-0001 東京都千代田区架空1-1-1",
            "山田 太郎"
        )
        assertEquals("〒100-0001 東京都千代田区架空1-1-1", res.address)
        assertNoFieldContains(res, "架空支店", "530-0001", "大阪", "架空2-2-2")
    }

    @Test
    fun testAdjacentAddressesWithoutHeadOfficeTakesFirst() {
        val res = parseCard(
            "架空株式会社",
            "東京支店 〒100-0001 東京都千代田区架空1-1-1",
            "大阪支店 〒530-0001 大阪府大阪市北区架空2-2-2",
            "山田 太郎"
        )
        assertEquals("〒100-0001 東京都千代田区架空1-1-1", res.address)
        assertNoFieldContains(res, "大阪支店", "530-0001", "大阪", "架空2-2-2")
    }

    @Test
    fun testAdjacentAddressesEnglishFirstAndSpacedHeadOffice() {
        val res = parseCard(
            "架空株式会社",
            "1-1-1, Kakuu, Chiyoda-ku, Tokyo 100-0001, Japan",
            "本 社〒100-0001 東京都千代田区架空1-1-1",
            "架空支社 〒530-0001 大阪府大阪市北区架空2-2-2",
            "山田 太郎"
        )
        assertEquals("〒100-0001 東京都千代田区架空1-1-1", res.address)
        assertNoFieldContains(res, "Kakuu", "Japan", "架空支社", "530-0001", "大阪", "架空2-2-2")
    }

    @Test
    fun testAdjacentAddressesHeadOfficeNoSpace() {
        val res = parseCard(
            "架空株式会社",
            "架空支店 〒530-0001 大阪府大阪市北区架空2-2-2",
            "HEADOFFICE 〒100-0001 東京都千代田区架空1-1-1",
            "山田 太郎"
        )
        assertEquals("〒100-0001 東京都千代田区架空1-1-1", res.address)
        assertNoFieldContains(res, "架空支店", "530-0001", "大阪", "架空2-2-2")
    }

    @Test
    fun testSingleAddressWithPostalAndBuildingNotSplit() {
        val res = parseCard(
            "架空株式会社",
            "本社 〒100-0001 東京都千代田区架空1-1-1",
            "架空ビル5F",
            "山田 太郎"
        )
        assertEquals("〒100-0001 東京都千代田区架空1-1-1 架空ビル5F", res.address)
    }

    @Test
    fun testSeparatedByPhoneTakesFirstBlock() {
        val res = parseCard(
            "架空株式会社",
            "架空支店 〒530-0001 大阪府大阪市北区架空2-2-2",
            "TEL 06-0000-0000",
            "本社 〒100-0001 東京都千代田区架空1-1-1",
            "山田 太郎"
        )
        assertEquals("〒530-0001 大阪府大阪市北区架空2-2-2", res.address)
        assertNoFieldContains(res, "100-0001", "千代田", "架空1-1-1")
    }

    @Test
    fun testDeptSkipsLongDigitLineWhenCleanDeptExists() {
        val res = parseCard(
            "架空株式会社",
            "営業部",
            "代表部門(ダイヤルイン: 0000)",
            "山田 太郎"
        )
        assertEquals("営業部", res.department)
        assertNoFieldContains(res, "代表部門", "ダイヤルイン", "0000")
    }

    @Test
    fun testDeptKeepsTitleOnSkippedLongDigitDeptLine() {
        val res = parseCard(
            "架空株式会社",
            "営業部",
            "総務部(内線1234) 部長",
            "山田 太郎"
        )
        assertEquals("営業部", res.department)
        assertEquals("部長", res.title)
        assertNoFieldContains(res, "総務部", "1234")
    }

    @Test
    fun testDeptNotClearedWhenOnlyLongDigitDeptExists() {
        val res = parseCard(
            "架空株式会社",
            "代表部門(ダイヤルイン: 0000)",
            "山田 太郎"
        )
        assertTrue(res.department.isNotEmpty())
        assertEquals("代表部門(ダイヤルイン: 0000)", res.department)
    }

    @Test
    fun testDeptShortDigitsStillConcatenated() {
        val res = parseCard(
            "架空株式会社",
            "第2営業部",
            "開発123課",
            "山田 太郎"
        )
        assertEquals("第2営業部 開発123課", res.department)
    }
}
