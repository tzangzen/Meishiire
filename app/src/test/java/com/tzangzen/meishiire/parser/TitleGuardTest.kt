package com.tzangzen.meishiire.parser

import org.junit.Assert.assertEquals
import org.junit.Test

class TitleGuardTest {

    @Test
    fun guard_dropsDepartmentFragmentContainedInDepartment() {
        assertEquals(
            emptyList<String>(),
            TitleGuard.guard(listOf("営業部"), "電子機器事業部営業部電子機器営業課")
        )
    }

    @Test
    fun guard_keepsTitleContainingPositionWord() {
        assertEquals(
            listOf("部長"),
            TitleGuard.guard(listOf("部長"), "営業部")
        )
    }

    @Test
    fun guard_dropsDepartmentSuffixWhenDepartmentIsEmpty() {
        assertEquals(
            emptyList<String>(),
            TitleGuard.guard(listOf("第二課"), "")
        )
    }

    @Test
    fun guard_dropsDepartmentAndKeepsPositionTitle() {
        assertEquals(
            listOf("課長"),
            TitleGuard.guard(listOf("営業部", "課長"), "営業部")
        )
    }

    @Test
    fun guard_returnsEmptyListForEmptyInput() {
        assertEquals(
            emptyList<String>(),
            TitleGuard.guard(emptyList(), "営業部")
        )
    }

    @Test
    fun guard_keepsRepresentativeTitle() {
        assertEquals(
            listOf("代表"),
            TitleGuard.guard(listOf("代表"), "システム部")
        )
    }

    @Test
    fun guard_qualificationFallbackWhenOcrHasUniquePositionLine() {
        val ocr = "架空株式会社\n技術士(建設部門)\n課長\n山田 太郎"
        assertEquals(
            listOf("課長"),
            TitleGuard.guard(listOf("技術士(建設部門)"), "", ocr)
        )
    }

    @Test
    fun guard_qualificationKeepsOriginalWhenOcrHasMultiplePositionLines() {
        val ocr = "架空株式会社\n営業部長\n課長\n山田 太郎"
        assertEquals(
            listOf("技術士(建設部門)"),
            TitleGuard.guard(listOf("技術士(建設部門)"), "", ocr)
        )
    }

    @Test
    fun guard_doesNotFallbackWhenTitleAlreadyContainsPositionWord() {
        val ocr = "架空株式会社\n課長\n山田 太郎"
        assertEquals(
            listOf("部長 技術士"),
            TitleGuard.guard(listOf("部長 技術士"), "", ocr)
        )
    }

    @Test
    fun guard_qualificationKeepsOriginalWhenOcrHasNoPositionCandidate() {
        val ocr = "架空株式会社\n1級建築士\n2025年度課長\n山田 太郎"
        assertEquals(
            listOf("技術士(建設部門)"),
            TitleGuard.guard(listOf("技術士(建設部門)"), "", ocr)
        )
    }

    @Test
    fun guard_qualificationKeepsOriginalWhenOcrIsDefaultEmpty() {
        assertEquals(
            listOf("技術士(建設部門)"),
            TitleGuard.guard(listOf("技術士(建設部門)"), "")
        )
    }

    @Test
    fun stripQualTail_stripsTrailingQualificationsAndPreservesOthers() {
        assertEquals("部長", TitleGuard.stripQualTail("部長技術士(建設部門)"))
        assertEquals("課長代理", TitleGuard.stripQualTail("課長代理JSTQB認定テスト技術者"))
        assertEquals("係長", TitleGuard.stripQualTail("係長宅地建物取引士"))
        assertEquals("部長博士(工学)", TitleGuard.stripQualTail("部長博士(工学)"))
        assertEquals("技術士補", TitleGuard.stripQualTail("技術士補"))
        assertEquals("部長", TitleGuard.stripQualTail("部長\n技術士(建設部門)"))
        assertEquals("担当部長", TitleGuard.stripQualTail("担当部長\n技術士(建設部門)"))
        assertEquals("部長", TitleGuard.stripQualTail("部長\n技術士\n労働安全コンサルタント"))
        assertEquals("技術士(建設部門)", TitleGuard.stripQualTail("技術士(建設部門)"))
        assertEquals(
            "技術士\n労働安全コンサルタント",
            TitleGuard.stripQualTail("技術士\n労働安全コンサルタント")
        )
        assertEquals("", TitleGuard.stripQualTail(""))
        assertEquals("執行役員国際事業部長", TitleGuard.stripQualTail("執行役員国際事業部長"))
    }

    @Test
    fun stripQualTail_dropsMultiWordEnglishLinesWhenJapaneseLinePresent() {
        assertEquals("課長", TitleGuard.stripQualTail("Assistant Manager\n課長"))
        assertEquals("副支店長", TitleGuard.stripQualTail("副支店長\nDeputy General Manager"))
        assertEquals("代表取締役\nCEO", TitleGuard.stripQualTail("代表取締役\nCEO"))
        assertEquals("GL\n主任", TitleGuard.stripQualTail("GL\n主任"))
        assertEquals("Deputy General Manager", TitleGuard.stripQualTail("Deputy General Manager"))
        assertEquals("部長", TitleGuard.stripQualTail("部長\nGeneral Manager\n技術士(建設部門)"))
        assertEquals("", TitleGuard.stripQualTail(""))
    }

    @Test
    fun stripQualTail_stripsAddedQualificationsAndTrailingKen() {
        assertEquals("課長", TitleGuard.stripQualTail("課長労曲安全コンサルタント"))
        assertEquals("現場代理人", TitleGuard.stripQualTail("現場代理人兼監期技術者"))
        assertEquals("副所長(西工区)", TitleGuard.stripQualTail("副所長(西工区)監理技術者"))
        assertEquals("部長", TitleGuard.stripQualTail("部長第三種電気主任技術者"))
        assertEquals("技術部長兼課長", TitleGuard.stripQualTail("技術部長兼課長"))
        assertEquals("監理技術者", TitleGuard.stripQualTail("監理技術者"))
    }
}
