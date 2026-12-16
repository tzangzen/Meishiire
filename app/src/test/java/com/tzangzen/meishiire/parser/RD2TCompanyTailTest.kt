package com.tzangzen.meishiire.parser

import org.junit.Assert.assertEquals
import org.junit.Test

class RD2TCompanyTailTest {

    @Test
    fun splitsGluedTailAndPrependsToExistingDepartment() {
        assertEquals(
            Pair("三菱電機株式会社", "先端技術総合研究所 総務部 人事課"),
            CompanyExtractor.splitDepartmentFromCompany(
                "三菱電機株式会社先端技術総合研究所",
                "総務部 人事課",
                "ja"
            )
        )
    }

    @Test
    fun splitsSpacedTailWhenDepartmentIsEmpty() {
        assertEquals(
            Pair("三菱電機株式会社", "先端技術総合研究所"),
            CompanyExtractor.splitDepartmentFromCompany(
                "三菱電機株式会社 先端技術総合研究所",
                "",
                "ja"
            )
        )
    }

    @Test
    fun doesNotDuplicateTailAlreadyInDepartment() {
        assertEquals(
            Pair("三菱電機株式会社", "先端技術総合研究所 総務部"),
            CompanyExtractor.splitDepartmentFromCompany(
                "三菱電機株式会社 先端技術総合研究所",
                "先端技術総合研究所 総務部",
                "ja"
            )
        )
    }

    @Test
    fun keepsPureCompanyNamesUnchanged() {
        assertEquals(
            Pair("株式会社テスト", "営業部"),
            CompanyExtractor.splitDepartmentFromCompany("株式会社テスト", "営業部", "ja")
        )
        assertEquals(
            Pair("三菱電機株式会社", "営業部"),
            CompanyExtractor.splitDepartmentFromCompany("三菱電機株式会社", "営業部", "ja")
        )
        assertEquals(
            Pair("株式会社〇〇研究所", "営業部"),
            CompanyExtractor.splitDepartmentFromCompany("株式会社〇〇研究所", "営業部", "ja")
        )
    }

    @Test
    fun keepsNonDepartmentTailUnchanged() {
        assertEquals(
            Pair("〇〇株式会社東京", "営業部"),
            CompanyExtractor.splitDepartmentFromCompany("〇〇株式会社東京", "営業部", "ja")
        )
    }
}
