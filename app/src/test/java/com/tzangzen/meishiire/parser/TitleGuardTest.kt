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
}
