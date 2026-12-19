package com.tzangzen.meishiire.parser

import org.junit.Assert.assertEquals
import org.junit.Test

class AddressKanjiChomeTest {

    @Test
    fun convertsSingleKanjiChome() {
        assertEquals(
            "兵庫県三田市三輪2丁目3番33号",
            AddressCorrector.kanjiChomeToArabic("兵庫県三田市三輪二丁目3番33号")
        )
        assertEquals(
            "神戸市兵庫区和田崎町1丁目1番1号",
            AddressCorrector.kanjiChomeToArabic("神戸市兵庫区和田崎町一丁目1番1号")
        )
    }

    @Test
    fun keepsMixedHyphenPatternUnchanged() {
        assertEquals(
            "東京都中央区京橋二丁目16-1",
            AddressCorrector.kanjiChomeToArabic("東京都中央区京橋二丁目16-1")
        )
    }

    @Test
    fun keepsNonChomeAndEmptyUnchanged() {
        assertEquals(
            "東京都千代田区丸の内",
            AddressCorrector.kanjiChomeToArabic("東京都千代田区丸の内")
        )
        assertEquals("", AddressCorrector.kanjiChomeToArabic(""))
    }

    @Test
    fun skipsTwoDigitKanjiAndPreservesFullwidth() {
        assertEquals(
            "東京都中央区日本橋十丁目1番1号",
            AddressCorrector.kanjiChomeToArabic("東京都中央区日本橋十丁目1番1号")
        )
        assertEquals(
            "東京都中央区日本橋十一丁目1番1号",
            AddressCorrector.kanjiChomeToArabic("東京都中央区日本橋十一丁目1番1号")
        )
        assertEquals(
            "東京都港区芝1丁目１番２号",
            AddressCorrector.kanjiChomeToArabic("東京都港区芝一丁目１番２号")
        )
    }
}
