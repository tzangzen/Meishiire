package com.tzangzen.meishiire.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
        assertNull(CardLanguageDetector.detect("Acme Corporation\nJohn Smith\n+1-555-0100"))
    }

    @Test
    fun simplifiedWithTwoKana() {
        assertEquals("ja", CardLanguageDetector.detect("上海华东集团のあ"))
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
}
