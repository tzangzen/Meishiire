package com.tzangzen.meishiire.parser

import com.tzangzen.meishiire.OcrLine
import com.tzangzen.meishiire.OcrParser
import com.tzangzen.meishiire.OcrResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RF5TTest {

    private fun parseCard(vararg lines: String, lang: String = "ja"): OcrResult =
        OcrParser.parse(lines.joinToString("\n"), lang)

    @Test
    fun testJaStandaloneTitles() {
        for (title in listOf("店長", "薬剤師", "部長心得")) {
            val res = parseCard("架空株式会社", title, "山田 太郎")
            assertEquals("title for [$title]", title, res.title)
            assertEquals("lastName for [$title]", "山田", res.lastName)
            assertEquals("firstName for [$title]", "太郎", res.firstName)
        }

        val slashRes = parseCard("架空株式会社", "部長/店長", "山田 太郎")
        val titles = slashRes.title.split("\n")
        assertTrue(titles.contains("部長"))
        assertTrue(titles.contains("店長"))
    }

    @Test
    fun testToukatuNegative() {
        val res = parseCard("架空株式会社", "架空開発チーム統括", "山田 太郎")
        assertFalse(res.title.split("\n").any { it.trim() == "統括" })
        assertEquals("架空開発チーム統括", res.title)
    }

    @Test
    fun testKenTitleWithEnglishOrKanjiTitle() {
        val ctoRes = parseCard("架空株式会社", "取締役兼CTO", "山田 太郎")
        assertTrue(ctoRes.title.contains("CTO"))
        assertEquals("取締役兼CTO", ctoRes.title)

        val ceoRes = parseCard("架空株式会社", "代表取締役社長 兼CEO", "山田 太郎")
        assertTrue(ceoRes.title.contains("CEO"))
        assertEquals("代表取締役社長 兼CEO", ceoRes.title)

        val bothKanjiRes = parseCard("架空株式会社", "取締役兼部長", "山田 太郎")
        assertEquals("取締役兼部長", bothKanjiRes.title)
    }

    @Test
    fun testFourPieceSameRowNameMerge() {
        val lines = listOf(
            OcrLine("架空株式会社", left = 100, top = 60, right = 420, bottom = 100),
            OcrLine("中", left = 100, top = 200, right = 160, bottom = 262),
            OcrLine("村", left = 266, top = 200, right = 326, bottom = 262),
            OcrLine("悠", left = 432, top = 200, right = 492, bottom = 262),
            OcrLine("人", left = 598, top = 200, right = 658, bottom = 262)
        )
        val res = OcrParser.parse(lines, "ja")
        assertEquals("中村悠人", res.lastName + res.firstName)
    }

    @Test
    fun testKatakanaForeignNameSplit() {
        val twoPart = parseCard("架空株式会社", "ジェシカ・サントス")
        assertEquals("サントス", twoPart.lastName)
        assertEquals("ジェシカ", twoPart.firstName)
        assertEquals("low", twoPart.nameConfidence)

        val threePart = parseCard("架空株式会社", "マリア・ルイサ・サントス")
        assertEquals("", threePart.firstName)
    }

    @Test
    fun testPrefixLegalCompanyWithDepartment() {
        val noOtherDept = parseCard("株式会社架空ウェルネス 海外事業部", "山田 太郎")
        assertEquals("株式会社架空ウェルネス", noOtherDept.company)
        assertEquals("海外事業部", noOtherDept.department)

        val withOtherDept = parseCard("株式会社架空ウェルネス 海外事業部", "営業部", "山田 太郎")
        assertEquals("株式会社架空ウェルネス 海外事業部", withOtherDept.company)
        assertEquals("営業部", withOtherDept.department)
    }

    @Test
    fun testNonJaCardsUnchanged() {
        val zhCn = parseCard("架空科技有限公司", "市场部", "总经理", "张伟", lang = "zh-CN")
        assertEquals("架空科技有限公司", zhCn.company)
        assertEquals("总经理", zhCn.title)
        assertEquals("张", zhCn.lastName)
        assertEquals("伟", zhCn.firstName)

        val zhTw = parseCard("架空科技股份有限公司", "研發部", "副總經理", "陳志明", lang = "zh-TW")
        assertEquals("架空科技股份有限公司", zhTw.company)
        assertEquals("副總經理", zhTw.title)
        assertEquals("陳", zhTw.lastName)
        assertEquals("志明", zhTw.firstName)

        val en = parseCard("Fictional Tech Inc.", "Engineering", "Senior Manager", "John Smith", lang = "en")
        assertEquals("Fictional Tech Inc.", en.company)
        assertEquals("Senior Manager", en.title)
        assertEquals("Smith", en.lastName)
        assertEquals("John", en.firstName)
    }
}
