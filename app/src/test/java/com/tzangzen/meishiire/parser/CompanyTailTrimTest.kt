package com.tzangzen.meishiire.parser

import com.tzangzen.meishiire.OcrParser
import org.junit.Assert.assertEquals
import org.junit.Test

class CompanyTailTrimTest {

    @Test
    fun trimsTrailingOfficeLocationAfterSpace() {
        assertEquals(
            "株式会社フジテックス",
            OcrParser.parse("株式会社フジテックス 東京本社", "ja").company
        )
        assertEquals(
            "株式会社novis",
            OcrParser.parse("株式会社novis 東京支社", "ja").company
        )
        assertEquals(
            "株式会社シー・エス・イー",
            OcrParser.parse("株式会社シー・エス・イー 関西オフィス", "ja").company
        )
    }

    @Test
    fun trimsLongTrailingParenthesisAfterLegalEntity() {
        assertEquals(
            "オプテックス・エフエー株式会社",
            OcrParser.parse("オプテックス・エフエー株式会社(東証プライム上場オプテックスグループ)", "ja").company
        )
        assertEquals(
            "オプテックス・エフエー株式会社",
            CompanyExtractor.cleanCompanyText("オプテックス・エフエー株式会社（東証プライム上場オプテックスグループ）", "ja")
        )
    }

    @Test
    fun trimsGluedOrSpacedUrlTail() {
        val result = OcrParser.parse("武蔵エナジーソリューションズ株式会社https://www.musashi-es.co.jp/", "ja")
        assertEquals("武蔵エナジーソリューションズ株式会社", result.company)
        assertEquals("https://www.musashi-es.co.jp/", result.website)
        assertEquals(
            "株式会社テスト",
            CompanyExtractor.cleanCompanyText("株式会社テスト www.example.co.jp", "ja")
        )
    }

    @Test
    fun keepsCounterExamplesIntact() {
        assertEquals(
            "株式会社 山田製作所",
            OcrParser.parse("株式会社 山田製作所", "ja").company
        )
        assertEquals(
            "山田商事株式会社 (株)",
            OcrParser.parse("山田商事株式会社 (株)", "ja").company
        )
        assertEquals(
            "三菱電機株式会社三田製作所",
            CompanyExtractor.cleanCompanyText("三菱電機株式会社三田製作所", "ja")
        )
    }

    @Test
    fun respectsGuardsAndNonJaLanguage() {
        assertEquals(
            "株式会社 東京本社",
            CompanyExtractor.cleanCompanyText("株式会社 東京本社", "ja")
        )
        assertEquals(
            "株式会社テスト 第2営業所",
            CompanyExtractor.cleanCompanyText("株式会社テスト 第2営業所", "ja")
        )
        assertEquals(
            "テスト(旧社名テスト株式会社)",
            CompanyExtractor.cleanCompanyText("テスト(旧社名テスト株式会社)", "ja")
        )
        assertEquals(
            "株式会社フジテックス 東京本社",
            CompanyExtractor.cleanCompanyText("株式会社フジテックス 東京本社", "zh-CN")
        )
    }
}
