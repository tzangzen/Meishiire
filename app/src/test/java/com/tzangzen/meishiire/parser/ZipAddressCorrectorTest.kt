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

    @Test
    fun pt46tCorrectsPaddleStyleAddressWithoutPostalMark() {
        assertEquals(
            "246-0008 神奈川県横浜市瀬谷区五貫目町11番7号",
            ZipAddressCorrector.correct("246-0008 神奈川県横浜市濒谷区五貫目町11番7号")
        )
        assertEquals(
            "607-8239京都府京都市山科区勧修寺丸山町1-36",
            ZipAddressCorrector.correct("607-8239京都府京都市山科区彻修寺丸山町1-36")
        )
        assertEquals(
            "東京都港区六本木1-2-3",
            ZipAddressCorrector.correct("東京都港区六本木1-2-3")
        )
    }

    @Test
    fun pt47tCompletesMissingPrefecture() {
        assertEquals(
            "530-0013 大阪府大阪市北区茶屋町19番19号",
            ZipAddressCorrector.correct("530-0013 大阪市北区茶屋町19番19号")
        )
    }

    @Test
    fun pt47tFixesCityWithTwoWrongChars() {
        assertEquals(
            "252-0331 神奈川県相模原市南区大野台2-12-6",
            ZipAddressCorrector.correct("252-0331 神奈川果相横原市南区大野台2-12-6")
        )
    }

    @Test
    fun pt47tFixesKatakanaLookalikeInTown() {
        assertEquals(
            "333-0801埼玉県川口市東川口2-3-6",
            ZipAddressCorrector.correct("333-0801埼玉県川口市東川ロ2-3-6")
        )
    }

    @Test
    fun pt47tFixesTwoCharTownBeforeDigit() {
        assertEquals(
            "552-0004 大阪府大阪市港区夕凪2-1-18",
            ZipAddressCorrector.correct("552-0004 大阪府大阪市港区夕屈2-1-18")
        )
        assertEquals(
            "409-3301山梨県南巨摩郡身延町西嶋385",
            ZipAddressCorrector.correct("409-3301山梨県南巨摩郡身延町西暢385")
        )
    }

    @Test
    fun pt47tKeepsOtherPrefecture() {
        assertEquals(
            "530-0013 東京都北区茶屋町19番19号",
            ZipAddressCorrector.correct("530-0013 東京都北区茶屋町19番19号")
        )
    }

    @Test
    fun pt47tFixesMissingPrefectureAndTownTogether() {
        assertEquals(
            "600-8815京都府京都市下京区中堂寺粟田町91",
            ZipAddressCorrector.correct("600-8815京都市下京区中堂寺票田町91")
        )
    }
}
