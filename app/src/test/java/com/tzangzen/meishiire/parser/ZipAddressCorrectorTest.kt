package com.tzangzen.meishiire.parser

import org.junit.Assert.assertEquals
import org.junit.Test

class ZipAddressCorrectorTest {

    @Test
    fun correct_fixesSingleCharCityTypo() {
        assertEquals(
            "〒151-0066 東京都渋谷区西原318パレス代々木上原4F",
            ZipAddressCorrector.correct("〒151-0066 東京都波谷区西原318パレス代々木上原4F")
        )
    }

    @Test
    fun correct_keepsAddressWhenCityDiffersByMoreThanOneChar() {
        assertEquals(
            "〒130-0026 東京都田図両国21717両国STビル6F",
            ZipAddressCorrector.correct("〒130-0026 東京都田図両国21717両国STビル6F")
        )
    }

    @Test
    fun correct_fixesSingleCharTownTypoWhenLengthAtLeastThree() {
        assertEquals(
            "〒607-8239 京都府京都市山科区勧修寺丸山町136",
            ZipAddressCorrector.correct("〒607-8239 京都府京都市山科区勧修寺丸川町136")
        )
    }

    @Test
    fun correct_keepsAlreadyCorrectAddressesUnchanged() {
        assertEquals(
            "〒102-0093 東京都千代田区平河町271塩崎ビル",
            ZipAddressCorrector.correct("〒102-0093 東京都千代田区平河町271塩崎ビル")
        )
        assertEquals(
            "〒607-8239 京都府京都市山科区勧修寺丸山町136",
            ZipAddressCorrector.correct("〒607-8239 京都府京都市山科区勧修寺丸山町136")
        )
    }

    @Test
    fun correct_keepsAddressWithoutLeadingZipUnchanged() {
        assertEquals(
            "東京都波谷区西原318パレス代々木上原4F",
            ZipAddressCorrector.correct("東京都波谷区西原318パレス代々木上原4F", "〒151-0066")
        )
    }

    @Test
    fun correct_keepsUnknownZipUnchanged() {
        assertEquals(
            "〒999-9999 東京都架空区1-2-3",
            ZipAddressCorrector.correct("〒999-9999 東京都架空区1-2-3")
        )
    }

    @Test
    fun correct_keepsEnglishAddressUnchanged() {
        assertEquals(
            "105-0013 Minato-ku, Tokyo",
            ZipAddressCorrector.correct("105-0013 Minato-ku, Tokyo")
        )
    }
}
