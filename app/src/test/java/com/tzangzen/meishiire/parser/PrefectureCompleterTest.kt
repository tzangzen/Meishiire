package com.tzangzen.meishiire.parser

import org.junit.Assert.assertEquals
import org.junit.Test

class PrefectureCompleterTest {

    @Test
    fun complete_prependsPrefectureAfterCompactZip() {
        assertEquals(
            "6528510兵庫県神戸市兵庫区御所通1-2-28",
            PrefectureCompleter.complete("6528510神戸市兵庫区御所通1-2-28", "")
        )
    }

    @Test
    fun complete_prependsPrefectureAfterFormattedZipAndSpace() {
        assertEquals(
            "〒104-8370 東京都中央区京橋2-16-1",
            PrefectureCompleter.complete("〒104-8370 中央区京橋2-16-1", "")
        )
    }

    @Test
    fun complete_keepsAddressWhenPrefectureAlreadyPresent() {
        assertEquals(
            "6528510兵庫県神戸市兵庫区御所通1-2-28",
            PrefectureCompleter.complete("6528510兵庫県神戸市兵庫区御所通1-2-28", "")
        )
    }

    @Test
    fun complete_usesOcrZipWhenAddressHasNoZip() {
        assertEquals(
            "東京都渋谷区渋谷1-1",
            PrefectureCompleter.complete("渋谷区渋谷1-1", "株式会社サンプル\n〒150-0002\n渋谷区渋谷1-1")
        )
    }

    @Test
    fun complete_keepsAddressWhenNeitherAddressNorOcrHasZip() {
        assertEquals(
            "渋谷区渋谷1-1",
            PrefectureCompleter.complete("渋谷区渋谷1-1", "株式会社サンプル\n渋谷区渋谷1-1")
        )
    }

    @Test
    fun complete_keepsAddressWhenPrefixIsExcluded() {
        assertEquals(
            "6840000隠岐の島町",
            PrefectureCompleter.complete("6840000隠岐の島町", "")
        )
    }

    @Test
    fun complete_keepsEnglishAddressUnchanged() {
        assertEquals(
            "1050013Minato-ku,Tokyo",
            PrefectureCompleter.complete("1050013Minato-ku,Tokyo", "")
        )
    }
}
