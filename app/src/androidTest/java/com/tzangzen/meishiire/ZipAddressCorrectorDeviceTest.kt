package com.tzangzen.meishiire

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tzangzen.meishiire.parser.ZipAddressCorrector
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ZipAddressCorrectorDeviceTest {

    @Test
    fun correct_fixesCityTypoFromBundledTable() {
        assertEquals(
            "〒151-0066 東京都渋谷区西原318パレス代々木上原4F",
            ZipAddressCorrector.correct("〒151-0066 東京都波谷区西原318パレス代々木上原4F")
        )
    }

    @Test
    fun correct_fixesTownTypoFromBundledTable() {
        assertEquals(
            "〒607-8239 京都府京都市山科区勧修寺丸山町136",
            ZipAddressCorrector.correct("〒607-8239 京都府京都市山科区勧修寺丸川町136")
        )
    }
}
