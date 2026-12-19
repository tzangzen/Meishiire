package com.tzangzen.meishiire.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CardLanguageDetectorTest {

    @Test
    fun simplifiedCompanyWithPlus86Mobile() {
        assertEquals("zh-CN", CardLanguageDetector.detect("华东科技有限公司\n张伟\n+86 13800138000"))
    }

    @Test
    fun standaloneMainlandMobile() {
        assertEquals("zh-CN", CardLanguageDetector.detect("科技有限公司\n13800138000"))
    }

    @Test
    fun traditionalCompanyWithPlus886() {
        assertEquals("zh-TW", CardLanguageDetector.detect("台灣電腦股份有限公司\n林總經理\n+886-2-2345-6789"))
    }

    @Test
    fun traditionalCompanyWithoutPhone() {
        assertEquals("zh-TW", CardLanguageDetector.detect("電腦股份有限公司\n總經理\n郵遞區號"))
    }

    @Test
    fun traditionalCompanySuffixWithoutOtherEvidence() {
        assertNull(CardLanguageDetector.detect("股份有限公司"))
    }

    @Test
    fun japaneseCardWithKanaAndKanji() {
        assertEquals("ja", CardLanguageDetector.detect("株式会社サンプル\n経営企画部\n山田太郎"))
    }

    @Test
    fun pureEnglish() {
        assertEquals("en", CardLanguageDetector.detect("Acme Corporation\nJohn Smith\n+1-555-0100"))
    }

    @Test
    fun simplifiedWithTwoKana() {
        assertNull(CardLanguageDetector.detect("上海华东集团のあ"))
    }

    @Test
    fun pureJapaneseKanjiWithoutKana() {
        assertNull(CardLanguageDetector.detect("業務 東京 国 広 経 斎 長 課 電"))
    }

    @Test
    fun koreanHangulReturnsNull() {
        assertNull(CardLanguageDetector.detect("삼성전자\n김철수\n张伟"))
    }

    @Test
    fun equalSimplifiedAndTraditionalCount() {
        assertNull(CardLanguageDetector.detect("专專"))
    }

    @Test
    fun emptyString() {
        assertNull(CardLanguageDetector.detect(""))
    }

    @Test
    fun englishCardWithPlus886MobileReturnsEn() {
        assertEquals(
            "en",
            CardLanguageDetector.detect("Taiwan Semiconductor Inc.\nDavid Chen\n+886-912-345-678")
        )
    }

    @Test
    fun englishCardWithTwoKanjiReturnsEn() {
        assertEquals(
            "en",
            CardLanguageDetector.detect("Acme Corporation\nTanaka 田中\n+1-555-0100")
        )
    }

    @Test
    fun fivePlusJapaneseKanjiWithoutKanaOrStReturnsNull() {
        assertNull(
            CardLanguageDetector.detect("Acme Corporation\n業務 東京 国 広 経\nJohn Smith")
        )
    }

    @Test
    fun japaneseCompanyChineseCardKana8Z3ReturnsJa() {
        assertEquals(
            "ja",
            CardLanguageDetector.detect("株式会社サンプル\nカタカナ\n华东集团")
        )
    }

    @Test
    fun japaneseCompanyChineseCardKana4Z5ReturnsNull() {
        assertNull(
            CardLanguageDetector.detect("サンプル株式会社\n华东集团有限公司\n张伟")
        )
    }

    @Test
    fun japaneseCompanyChineseCardKana3Z8ReturnsZhCn() {
        assertEquals(
            "zh-CN",
            CardLanguageDetector.detect("ソニー株式会社\n专业华东电器集团有限公司\n张伟")
        )
    }

    @Test
    fun japaneseCardWithTenKanaAndZeroZReturnsJa() {
        assertEquals(
            "ja",
            CardLanguageDetector.detect("株式会社サンプル\nビジネス部\nヤマ田太郎")
        )
    }

    @Test
    fun hasChineseClueWithCompanySuffix() {
        assertTrue(CardLanguageDetector.hasChineseClue("华东科技有限公司\n张伟"))
    }

    @Test
    fun hasChineseClueWithPlus86() {
        assertTrue(CardLanguageDetector.hasChineseClue("张伟\n+86 138 0013 8000"))
    }

    @Test
    fun hasChineseClueWithPlus886() {
        assertTrue(CardLanguageDetector.hasChineseClue("林經理\n+886-2-2345-6789"))
    }

    @Test
    fun hasChineseClueWithMainlandMobile() {
        assertTrue(CardLanguageDetector.hasChineseClue("张伟\n13812345678"))
    }

    @Test
    fun hasChineseClueWithTaiwanTaxId() {
        assertTrue(CardLanguageDetector.hasChineseClue("統一編號 12345678"))
    }

    @Test
    fun hasChineseClueFalseForPureJapaneseCard() {
        assertFalse(CardLanguageDetector.hasChineseClue("株式会社サンプル\n〒100-0001 東京都千代田区\n03-1234-5678"))
    }

    @Test
    fun detectWithZhSimplifiedEightCharsWithKanaReturnsZhCn() {
        assertEquals(
            "zh-CN",
            CardLanguageDetector.detectWithZh(
                jaText = "株式会社サンプル\nあいうえおか",
                zhText = "专业丛东丝丢两严丧丰临"
            )
        )
    }

    @Test
    fun detectWithZhTraditionalFiveCharsWithoutKanaOrClueReturnsZhTw() {
        assertEquals(
            "zh-TW",
            CardLanguageDetector.detectWithZh(
                jaText = "田中太郎",
                zhText = "丟亂亞佇佈"
            )
        )
    }

    @Test
    fun detectWithZhTraditionalFiveCharsWithSixPlusKanaReturnsNull() {
        assertNull(
            CardLanguageDetector.detectWithZh(
                jaText = "あいうえおか",
                zhText = "丟亂亞佇佈"
            )
        )
    }

    @Test
    fun detectWithZhSimplifiedThreeCharsWithAndWithoutCompanyClue() {
        assertEquals(
            "zh-CN",
            CardLanguageDetector.detectWithZh(
                jaText = "有限公司",
                zhText = "专业丛"
            )
        )
        assertNull(
            CardLanguageDetector.detectWithZh(
                jaText = "田中太郎",
                zhText = "专业丛"
            )
        )
    }

    @Test
    fun detectWithZhPureJapaneseReturnsNull() {
        assertNull(
            CardLanguageDetector.detectWithZh(
                jaText = "株式会社サンプル\n山田太郎",
                zhText = "株式会社\n東京\n山田太郎"
            )
        )
    }

    @Test
    fun detectWithZhEightSimpWithManyCommonKanjiReturnsNull() {
        assertNull(
            CardLanguageDetector.detectWithZh(
                jaText = "株式会社",
                zhText = "专业丛东丝丢两严" + "会社".repeat(200)
            )
        )
    }

    @Test
    fun detectWithZhEightSimpWithHundredCommonKanjiReturnsZhCn() {
        assertEquals(
            "zh-CN",
            CardLanguageDetector.detectWithZh(
                jaText = "株式会社",
                zhText = "专业丛东丝丢两严" + "会社".repeat(50)
            )
        )
    }
}
