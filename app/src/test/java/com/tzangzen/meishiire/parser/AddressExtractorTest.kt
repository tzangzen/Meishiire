package com.tzangzen.meishiire.parser

import com.tzangzen.meishiire.OcrParser
import org.junit.Assert.assertEquals
import org.junit.Test

class AddressExtractorTest {

    private fun makeContext(vararg lines: String, preferredLang: String = "ja"): ParsingContext {
        val indexed = lines.mapIndexed { idx, text ->
            IndexedLine(index = idx, raw = text, norm = text, height = 18)
        }
        return ParsingContext(allLines = indexed, preferredLang = preferredLang)
    }

    @Test
    fun testBuildingLineWithHalfWidthParensRemovesParens() {
        val ctx = makeContext(
            "〒100-0001 東京都千代田区丸の内1-1-1",
            "(サンプルビル5F)"
        )
        assertEquals(
            "〒100-0001 東京都千代田区丸の内1-1-1 サンプルビル5F",
            AddressExtractor.extract(ctx)
        )
    }

    @Test
    fun testBuildingLineWithFullWidthParensCollapsesSpaces() {
        val ctx = makeContext(
            "東京都港区六本木1-2-3 （ サンプルビル ） 3F"
        )
        assertEquals(
            "東京都港区六本木1-2-3 サンプルビル 3F",
            AddressExtractor.extract(ctx)
        )
    }

    @Test
    fun testAddressWithoutParensUnchanged() {
        val ctx = makeContext(
            "〒105-0001 東京都港区虎ノ門1-2-3",
            "サンプルビル5F"
        )
        assertEquals(
            "〒105-0001 東京都港区虎ノ門1-2-3 サンプルビル5F",
            AddressExtractor.extract(ctx)
        )
    }

    @Test
    fun testCleanTail() {
        assertEquals("愛知県刈谷市昭和町1-1", AddressExtractor.cleanTail("愛知県刈谷市昭和町1-1."))
        assertEquals("Suite 100, 1 Main Street.", AddressExtractor.cleanTail("Suite 100, 1 Main Street."))
        assertEquals(
            "1010021東京都千代田区外神田6-10-12KENTビル",
            AddressExtractor.cleanTail("I01-0021東京都千代田区外神田6-10-12KENTビル")
        )
        assertEquals("1058308東京都港区虎ノ門4-3-12", AddressExtractor.cleanTail("1058308東京都港区虎ノ門4-3-12"))
        assertEquals("", AddressExtractor.cleanTail(""))
        assertEquals("..", AddressExtractor.cleanTail(".."))
    }

    @Test
    fun testFixPostalGlyphs() {
        assertEquals(
            "5500002大阪府大阪市西区江戸堀2-1-1",
            AddressExtractor.extract(makeContext("5S0.0002大阪府大阪市西区江戸堀2-1-1"))
        )
        assertEquals(
            "1006114東京都千代田区永田町2-11-1",
            AddressExtractor.extract(makeContext("住所: I00-6||4東京都千代田区永田町2-11-1"))
        )
        assertEquals(
            "100-0014東京都千代田区永田町2-11-1",
            AddressExtractor.extract(makeContext("100-0014東京都千代田区永田町2-11-1"))
        )
        assertEquals(
            "〒100-0014東京都",
            AddressExtractor.extract(makeContext("〒100-0014東京都"))
        )
        assertEquals(
            "東京都千代田区",
            AddressExtractor.extract(makeContext("東京都千代田区"))
        )
        assertEquals(
            "1234東京",
            AddressExtractor.extract(makeContext("住所: 1234東京"))
        )
        assertEquals(
            "1010021 東京都千代田区外神田6-10-12KENTビル",
            AddressExtractor.extract(makeContext("住所: I01-0021 東京都千代田区外神田6-10-12KENTビル"))
        )
        assertEquals(
            "〒1010021 東京都千代田区外神田6-10-12",
            AddressExtractor.extract(makeContext("〒I01-0021 東京都千代田区外神田6-10-12"))
        )
        assertEquals(
            "1028151東京都千代田区富士見2-10-2",
            AddressExtractor.extract(makeContext("東京都千代田区富士見2-10-2I02-8151|"))
        )
        assertEquals(
            "東京都千代田区富士見2-10-2",
            AddressExtractor.extract(makeContext("東京都千代田区富士見2-10-2"))
        )
        assertEquals(
            "東京都港区1-2-3 100-0001",
            AddressExtractor.extract(makeContext("東京都港区1-2-3 100-0001"))
        )
    }

    @Test
    fun testBuildingContinuationWithIncompleteTrailingPostal() {
        val ctx = makeContext(
            "東京都品川区東五反田2-17-1",
            "オーバルコート大崎マークウエスト 〒41-8639",
            "E-mail: test@example.com"
        )
        assertEquals(
            "東京都品川区東五反田2-17-1 オーバルコート大崎マークウエスト",
            AddressExtractor.extract(ctx)
        )

        val withLeadingPostal = makeContext(
            "〒141-8639 東京都品川区東五反田2-17-1",
            "オーバルコート大崎マークウエスト 〒141-8639",
            "E-mail: test@example.com"
        )
        assertEquals(
            "〒141-8639 東京都品川区東五反田2-17-1 オーバルコート大崎マークウエスト",
            AddressExtractor.extract(withLeadingPostal)
        )
    }

    @Test
    fun testBuildingContinuationWithTrailingPostalMovesPostalToPrefix() {
        val ctx = makeContext(
            "東京都港区芝浦1-1-1",
            "浜松町ビルディング(総合受付 26F) 〒105-0023",
            "Tel: 080-9367-7371"
        )
        assertEquals(
            "1050023東京都港区芝浦1-1-1 浜松町ビルディング総合受付 26F",
            AddressExtractor.extract(ctx)
        )

        val spacedFloorResult = OcrParser.parse(
            "東京都港区芝浦1-1-1\n浜松町ビルディング(総合受付 26 F) 〒105-0023\nTel: 080-9367-7371"
        )
        assertEquals(
            "1050023東京都港区芝浦1-1-1 浜松町ビルディング総合受付 26 F",
            spacedFloorResult.address
        )
        assertEquals("080-9367-7371", spacedFloorResult.phoneMobile)
    }

    @Test
    fun testSiteInFacilityContinuation() {
        val ctx = makeContext(
            "〒525-0055 滋賀県草津市野路町3023番地",
            "ニプロ·ライフサイエンスサイト内",
            "TEL077-562-1234"
        )
        assertEquals(
            "〒525-0055 滋賀県草津市野路町3023番地 ニプロ·ライフサイエンスサイト内",
            AddressExtractor.extract(ctx)
        )

        val parsed = OcrParser.parse(
            "〒525-0055 滋賀県草津市野路町3023番地\nニプロ·ライフサイエンスサイト内\nTEL077-562-1234"
        )
        assertEquals(
            "〒525-0055 滋賀県草津市野路町3023番地 ニプロ・ライフサイエンスサイト内",
            parsed.address
        )
        assertEquals("077-562-1234", parsed.phoneMain)
    }

    @Test
    fun testContinuationGuardsRejectNonAddressLines() {
        assertEquals(
            "東京都品川区東五反田2-17-1",
            AddressExtractor.extract(
                makeContext(
                    "東京都品川区東五反田2-17-1",
                    "株式会社テスト 〒41-8639"
                )
            )
        )
        assertEquals(
            "東京都品川区東五反田2-17-1",
            AddressExtractor.extract(
                makeContext(
                    "東京都品川区東五反田2-17-1",
                    "テスト 〒41-8639"
                )
            )
        )
        assertEquals(
            "東京都品川区東五反田2-17-1",
            AddressExtractor.extract(
                makeContext(
                    "東京都品川区東五反田2-17-1",
                    "営業部",
                    "オーバルコート大崎マークウエスト 〒41-8639"
                )
            )
        )
    }
}
