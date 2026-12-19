package com.tzangzen.meishiire.parser

import com.tzangzen.meishiire.OcrLine
import com.tzangzen.meishiire.OcrParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AddressExtractorTest {

    private fun makeContext(vararg lines: String, preferredLang: String = "ja"): ParsingContext {
        val indexed = lines.mapIndexed { idx, text ->
            IndexedLine(index = idx, raw = text, norm = text, height = 18)
        }
        return ParsingContext(allLines = indexed, preferredLang = preferredLang)
    }

    private fun makeContextWithTop(vararg lines: Pair<String, Int>, preferredLang: String = "ja"): ParsingContext {
        val indexed = lines.mapIndexed { idx, (text, top) ->
            IndexedLine(index = idx, raw = text, norm = text, height = 18, top = top, bottom = top + 18)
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

    @Test
    fun testJaAddressSkipsOutlierLineAbove() {
        val ctx = makeContextWithTop(
            "東京都港区芝浦1-1-1" to 287,
            "Giving Shape to ldeas" to 23,
            "浜松町ビルディング(総合受付 26F) 〒105-0023" to 314,
            "Tel: 080-9367-7371" to 340
        )
        assertEquals(
            "1050023東京都港区芝浦1-1-1 浜松町ビルディング総合受付 26F",
            AddressExtractor.extract(ctx)
        )
        assertFalse(ctx.isConsumed(1))

        val parsed = OcrParser.parse(
            listOf(
                OcrLine(text = "東京都港区芝浦1-1-1", top = 287, bottom = 305),
                OcrLine(text = "Giving Shape to ldeas", top = 23, bottom = 41),
                OcrLine(text = "浜松町ビルディング(総合受付 26F) 〒105-0023", top = 314, bottom = 332),
                OcrLine(text = "Tel: 080-9367-7371", top = 340, bottom = 358)
            )
        )
        assertEquals("1050023東京都港区芝浦1-1-1 浜松町ビルディング総合受付 26F", parsed.address)
        assertEquals("080-9367-7371", parsed.phoneMobile)
    }

    @Test
    fun testJaPostalStartAddressSkipsTwoOutlierLinesAbove() {
        assertTrue(AddressExtractor.isAddressStartLine("T105-6407"))
        val ctx = makeContextWithTop(
            "T105-6407" to 332,
            "千" to 216,
            "春" to 214,
            "東京都港区虎ノ門1-17-1虎ノ門ヒルズビジネスタワー" to 355,
            "TEL: 03-0000-0000" to 380
        )
        assertEquals(
            "〒105-6407 東京都港区虎ノ門1-17-1虎ノ門ヒルズビジネスタワー",
            AddressExtractor.extract(ctx)
        )
        assertFalse(ctx.isConsumed(1))
        assertFalse(ctx.isConsumed(2))

        val parsed = OcrParser.parse(
            listOf(
                OcrLine(text = "T105-6407", top = 332, bottom = 350),
                OcrLine(text = "千", top = 216, bottom = 234),
                OcrLine(text = "春", top = 214, bottom = 232),
                OcrLine(text = "東京都港区虎ノ門1-17-1虎ノ門ヒルズビジネスタワー", top = 355, bottom = 373),
                OcrLine(text = "TEL: 03-0000-0000", top = 380, bottom = 398)
            )
        )
        assertEquals("〒105-6407 東京都港区虎ノ門1-17-1虎ノ門ヒルズビジネスタワー", parsed.address)
        assertEquals("03-0000-0000", parsed.phoneMain)
    }

    @Test
    fun testJaAddressDoesNotSkipLineBelowOrContactOrOverLimit() {
        // 反例：位置在下方（top 更大）的行不跳过
        assertEquals(
            "東京都港区芝浦1-1-1",
            AddressExtractor.extract(
                makeContextWithTop(
                    "東京都港区芝浦1-1-1" to 287,
                    "営業部" to 310,
                    "浜松町ビルディング5F" to 340
                )
            )
        )
        // 遇电话／邮箱／网址行不跳
        assertEquals(
            "東京都港区芝浦1-1-1",
            AddressExtractor.extract(
                makeContextWithTop(
                    "東京都港区芝浦1-1-1" to 287,
                    "TEL: 03-1234-5678" to 40,
                    "浜松町ビルディング5F" to 314
                )
            )
        )
        assertEquals(
            "東京都港区芝浦1-1-1",
            AddressExtractor.extract(
                makeContextWithTop(
                    "東京都港区芝浦1-1-1" to 287,
                    "info@example.co.jp" to 40,
                    "浜松町ビルディング5F" to 314
                )
            )
        )
        // 连续超过 2 行离群行不跳（第 5 行作为独立非拉丁地址块被选中，且不拼接首行邮编）
        assertEquals(
            "東京都港区虎ノ門1-17-1虎ノ門ヒルズビジネスタワー",
            AddressExtractor.extract(
                makeContextWithTop(
                    "T105-6407" to 332,
                    "一" to 218,
                    "二" to 216,
                    "三" to 214,
                    "東京都港区虎ノ門1-17-1虎ノ門ヒルズビジネスタワー" to 355
                )
            )
        )
    }

    @Test
    fun testJaPurePostalFirstLineStripsLabelOnNextAddressLine() {
        assertEquals(
            "〒523-0891 滋賀県近江八幡市鷹飼町531大増ビル2F",
            AddressExtractor.extract(
                makeContext(
                    "T523-0891",
                    "【関西支店】滋賀県近江八幡市鷹飼町531大増ビル2F"
                )
            )
        )
        assertEquals(
            "〒105-0023 東京都港区芝浦1-2-3シーバンスS館7階",
            AddressExtractor.extract(
                makeContext(
                    "〒105-0023",
                    "本社 東京都港区芝浦1-2-3シーバンスS館7階"
                )
            )
        )
    }

    @Test
    fun testJaAddressStopsBeforePlainLatinDuplicateLines() {
        val ctx = makeContext(
            "東京都渋谷区恵比寿1-5-2こうげつビル4F",
            "Kougetu Bldg.4F 1-5-2",
            "Ebisu Shibuya-ku Tokyo,150-0013 Japan"
        )
        assertEquals("東京都渋谷区恵比寿1-5-2こうげつビル4F", AddressExtractor.extract(ctx))

        assertEquals(
            "1-2-3 Marunouchi, Chiyoda-ku, Tokyo, Japan",
            AddressExtractor.extract(
                makeContext("1-2-3 Marunouchi, Chiyoda-ku, Tokyo, Japan")
            )
        )
    }

    @Test
    fun testJaAddressContinuesKatakanaDotBuildingOnlyWhenClose() {
        val closeCtx = ParsingContext(
            allLines = listOf(
                IndexedLine(
                    index = 0,
                    raw = "〒102-8151 東京都千代田区富士見2丁目10番2号",
                    norm = "〒102-8151 東京都千代田区富士見2丁目10番2号",
                    height = 21,
                    top = 0,
                    bottom = 21
                ),
                IndexedLine(
                    index = 1,
                    raw = "グラン·ブルーム",
                    norm = "グラン·ブルーム",
                    height = 21,
                    top = 24,
                    bottom = 45
                )
            ),
            preferredLang = "ja"
        )
        assertEquals(
            "〒102-8151 東京都千代田区富士見2丁目10番2号 グラン·ブルーム",
            AddressExtractor.extract(closeCtx)
        )

        val parsed = OcrParser.parse(
            listOf(
                OcrLine(text = "〒102-8151 東京都千代田区富士見2丁目10番2号", top = 0, bottom = 21),
                OcrLine(text = "グラン·ブルーム", top = 24, bottom = 45)
            )
        )
        assertEquals(
            "〒102-8151 東京都千代田区富士見2丁目10番2号 グラン・ブルーム",
            parsed.address
        )

        val noDotCtx = ParsingContext(
            allLines = listOf(
                IndexedLine(
                    index = 0,
                    raw = "〒102-8151 東京都千代田区富士見2丁目10番2号",
                    norm = "〒102-8151 東京都千代田区富士見2丁目10番2号",
                    height = 21,
                    top = 0,
                    bottom = 21
                ),
                IndexedLine(
                    index = 1,
                    raw = "ネクサス",
                    norm = "ネクサス",
                    height = 21,
                    top = 24,
                    bottom = 45
                )
            ),
            preferredLang = "ja"
        )
        assertEquals(
            "〒102-8151 東京都千代田区富士見2丁目10番2号",
            AddressExtractor.extract(noDotCtx)
        )

        val farCtx = ParsingContext(
            allLines = listOf(
                IndexedLine(
                    index = 0,
                    raw = "〒102-8151 東京都千代田区富士見2丁目10番2号",
                    norm = "〒102-8151 東京都千代田区富士見2丁目10番2号",
                    height = 21,
                    top = 0,
                    bottom = 21
                ),
                IndexedLine(
                    index = 1,
                    raw = "グラン·ブルーム",
                    norm = "グラン·ブルーム",
                    height = 21,
                    top = 35,
                    bottom = 56
                )
            ),
            preferredLang = "ja"
        )
        assertEquals(
            "〒102-8151 東京都千代田区富士見2丁目10番2号",
            AddressExtractor.extract(farCtx)
        )
    }

    @Test
    fun testJaAddressSkipsHorizontallyDisjointInterleavedLine() {
        val parsed = OcrParser.parse(
            listOf(
                OcrLine(text = "541-0056 大阪府大阪市中央区久太郎町2丁目1-30", left = 335, top = 262, right = 700, bottom = 280),
                OcrLine(text = "kawamura", left = 106, top = 271, right = 260, bottom = 289),
                OcrLine(text = "船場ダイヤモンドビル11階", left = 452, top = 285, right = 700, bottom = 303)
            )
        )
        assertTrue(parsed.address.contains("船場ダイヤモンドビル11階"))
    }

    @Test
    fun testJaAddressDoesNotSkipDisjointLegalEntityToPostalLine() {
        val parsed = OcrParser.parse(
            listOf(
                OcrLine(text = "東京都港区六本木1丁目8番7号", left = 483, top = 302, right = 772, bottom = 320),
                OcrLine(text = "本六菱ゴム株式会社", left = 52, top = 305, right = 338, bottom = 323),
                OcrLine(text = "106-0032 (MFPR六本木麻布台ビル7隆)", left = 485, top = 327, right = 774, bottom = 345)
            )
        )
        assertFalse(parsed.address.contains("MFPR"))
    }
}
