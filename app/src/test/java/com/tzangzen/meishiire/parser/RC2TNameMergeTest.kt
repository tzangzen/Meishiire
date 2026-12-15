package com.tzangzen.meishiire.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RC2TNameMergeTest {

    private fun createContext(preferredLang: String, vararg lines: IndexedLine): ParsingContext {
        return ParsingContext(lines.toList(), preferredLang = preferredLang)
    }

    @Test
    fun testMergeTwoSingleCharPiecesOnSameRow() {
        val ctx = createContext(
            "ja",
            IndexedLine(0, "山", "山", height = 40, left = 100, top = 100, right = 140, bottom = 140),
            IndexedLine(1, "田", "田", height = 40, left = 180, top = 100, right = 220, bottom = 140)
        )
        val res = NameExtractor.extract(ctx)
        assertEquals("山", res.lastName)
        assertEquals("田", res.firstName)
        assertEquals("山田", res.lastName + res.firstName)
    }

    @Test
    fun testMergeTwoMultiCharPiecesOnSameRow() {
        val ctx = createContext(
            "ja",
            IndexedLine(0, "佐藤", "佐藤", height = 40, left = 100, top = 100, right = 180, bottom = 140),
            IndexedLine(1, "花子", "花子", height = 40, left = 220, top = 100, right = 300, bottom = 140)
        )
        val res = NameExtractor.extract(ctx)
        assertEquals("佐藤", res.lastName)
        assertEquals("花子", res.firstName)
    }

    @Test
    fun testDoNotMergeVerticallyDistantPieces() {
        val ctx = createContext(
            "ja",
            IndexedLine(0, "山", "山", height = 40, left = 100, top = 100, right = 140, bottom = 140),
            IndexedLine(1, "田", "田", height = 40, left = 180, top = 200, right = 220, bottom = 240)
        )
        val res = NameExtractor.extract(ctx)
        val full = res.lastName + res.firstName
        assertEquals(1, full.length)
    }

    @Test
    fun testDoNotMergeDifferentHeightPieces() {
        val ctx = createContext(
            "ja",
            IndexedLine(0, "山", "山", height = 40, left = 100, top = 100, right = 140, bottom = 140),
            IndexedLine(1, "田", "田", height = 20, left = 180, top = 110, right = 200, bottom = 130)
        )
        val res = NameExtractor.extract(ctx)
        assertEquals("山", res.lastName)
        assertEquals("", res.firstName)
        assertFalse(ctx.isConsumed(1))
    }

    @Test
    fun testDoNotMergeHorizontallyDistantPieces() {
        val ctx = createContext(
            "ja",
            IndexedLine(0, "山", "山", height = 40, left = 100, top = 100, right = 140, bottom = 140),
            IndexedLine(1, "田", "田", height = 40, left = 340, top = 100, right = 380, bottom = 140)
        )
        val res = NameExtractor.extract(ctx)
        val full = res.lastName + res.firstName
        assertEquals(1, full.length)
    }

    @Test
    fun testDoNotMergeDepartmentPhrasePiece() {
        val ctx = createContext(
            "ja",
            IndexedLine(0, "山田", "山田", height = 40, left = 100, top = 100, right = 180, bottom = 140),
            IndexedLine(1, "営業部", "営業部", height = 36, left = 200, top = 102, right = 310, bottom = 138)
        )
        val res = NameExtractor.extract(ctx)
        val full = res.lastName + res.firstName
        assertNotEquals("山田営業部", full)
        assertFalse(full.contains("山田") && full.contains("営業部"))
    }

    @Test
    fun testSplitLeadingTitleFromName() {
        assertEquals("部長" to "山田太郎", DeptTitleExtractor.splitLeadingTitleFromName("部長 山田太郎", "ja"))
        assertEquals("部長" to "佐藤", DeptTitleExtractor.splitLeadingTitleFromName("部長佐藤", "ja"))
        assertNull(DeptTitleExtractor.splitLeadingTitleFromName("部長 営業部", "ja"))
        assertNull(DeptTitleExtractor.splitLeadingTitleFromName("部長 山田太郎", "en"))
        assertNull(DeptTitleExtractor.splitLeadingTitleFromName("部長 山田太郎", "zh-CN"))
    }

    @Test
    fun testDeptTitleStripAndNameRemainderEndToEnd() {
        val ctxSpaced = createContext(
            "ja",
            IndexedLine(0, "部長 山田太郎", "部長 山田太郎", height = 30, left = 100, top = 100, right = 310, bottom = 130)
        )
        val deptSpaced = DeptTitleExtractor.extract(ctxSpaced)
        val nameSpaced = NameExtractor.extract(ctxSpaced)
        assertEquals(listOf("部長"), deptSpaced.titles)
        assertEquals("山田", nameSpaced.lastName)
        assertEquals("太郎", nameSpaced.firstName)

        val ctxGlued = createContext(
            "ja",
            IndexedLine(0, "部長佐藤", "部長佐藤", height = 30, left = 100, top = 100, right = 220, bottom = 130),
            IndexedLine(1, "太郎", "太郎", height = 30, left = 240, top = 100, right = 300, bottom = 130)
        )
        val deptGlued = DeptTitleExtractor.extract(ctxGlued)
        val nameGlued = NameExtractor.extract(ctxGlued)
        assertEquals(listOf("部長"), deptGlued.titles)
        assertEquals("佐藤", nameGlued.lastName)
        assertEquals("太郎", nameGlued.firstName)
    }
}
