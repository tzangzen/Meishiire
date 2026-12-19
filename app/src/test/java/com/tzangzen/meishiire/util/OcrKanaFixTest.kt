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
}
