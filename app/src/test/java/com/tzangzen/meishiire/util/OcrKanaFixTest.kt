package com.tzangzen.meishiire.util

import org.junit.Assert.assertEquals
import org.junit.Test

class OcrKanaFixTest {

    @Test
    fun kaBetweenKanjiFixedToPower() {
        assertEquals("原子力事業部", OcrKanaFix.fixLine("原子カ事業部"))
    }

    @Test
    fun niBetweenKanjiAndKatakanaUnchanged() {
        assertEquals("第ニビル", OcrKanaFix.fixLine("第ニビル"))
    }

    @Test
    fun niBetweenKanjiFixedToTwo() {
        assertEquals("明石市二見町", OcrKanaFix.fixLine("明石市ニ見町"))
    }

    @Test
    fun yuAfterKatakanaFixedToTa() {
        assertEquals("Tデータ関西", OcrKanaFix.fixLine("Tデー夕関西"))
    }

    @Test
    fun lotNotSurroundedByLettersFixedToIot() {
        assertEquals("本部 IoT統", OcrKanaFix.fixLine("本部 loT統"))
    }

    @Test
    fun yuAtStartOfLineUnchanged() {
        assertEquals("夕方", OcrKanaFix.fixLine("夕方"))
    }

    @Test
    fun kaAtStartBeforeKatakanaUnchanged() {
        assertEquals("カメラ", OcrKanaFix.fixLine("カメラ"))
    }

    @Test
    fun kaAtEndOfLineUnchanged() {
        assertEquals("東京カ", OcrKanaFix.fixLine("東京カ"))
    }

    @Test
    fun lotFollowedByLetterUnchanged() {
        assertEquals("loTech", OcrKanaFix.fixLine("loTech"))
    }

    @Test
    fun emptyStringReturnsEmpty() {
        assertEquals("", OcrKanaFix.fixLine(""))
    }

    @Test
    fun haBetweenKatakanaFixed() {
        assertEquals("ソフトハウス", OcrKanaFix.fixLine("ソフト八ウス"))
    }

    @Test
    fun roBetweenKatakanaFixed() {
        assertEquals("デロン", OcrKanaFix.fixLine("デ口ン"))
    }

    @Test
    fun toBetweenKatakanaFixed() {
        assertEquals("ストップ", OcrKanaFix.fixLine("ス卜ップ"))
    }

    @Test
    fun kaBetweenKatakanaFixed() {
        assertEquals("メカニック", OcrKanaFix.fixLine("メ力ニック"))
    }

    @Test
    fun prolongedSoundAfterKatakanaFixed() {
        assertEquals("ノロジー株式会社", OcrKanaFix.fixLine("ノロジ一株式会社"))
        assertEquals("ネルギー学会", OcrKanaFix.fixLine("ネルギ一学会"))
    }

    @Test
    fun kanjiEBetweenKanjiFixed() {
        assertEquals("化工大阪", OcrKanaFix.fixLine("化エ大阪"))
        assertEquals("建設工事", OcrKanaFix.fixLine("建設エ事"))
    }

    @Test
    fun ichiBeforeBanOrChoOrDigitUnchanged() {
        assertEquals("一番町", OcrKanaFix.fixLine("一番町"))
        assertEquals("東京一丁目", OcrKanaFix.fixLine("東京一丁目"))
        assertEquals("ビル一2階", OcrKanaFix.fixLine("ビル一2階"))
    }

    @Test
    fun kuchiAndKatakanaEUnchangedWhenNotMatchingContext() {
        assertEquals("口座", OcrKanaFix.fixLine("口座"))
        assertEquals("人口", OcrKanaFix.fixLine("人口"))
        assertEquals("エンジン", OcrKanaFix.fixLine("エンジン"))
    }
}
