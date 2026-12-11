package com.tzangzen.meishiire.parser

import com.tzangzen.meishiire.OcrResult
import org.junit.Assert.assertEquals
import org.junit.Test

class NameGuardTest {

    @Test
    fun guardName_stripsDuplicatedFirstNameFromLastName() {
        assertEquals(Pair("山下", "光徳"), NameGuard.guardName("山下光徳", "光徳", "山下光徳"))
        assertEquals(Pair("原", "拓土"), NameGuard.guardName("原拓土", "拓土", "原拓土"))
        assertEquals(Pair("太郎", ""), NameGuard.guardName("太郎", "太郎", ""))
    }

    @Test
    fun guardName_dropsNonCjkFirstNameWhenLastNameIsCjk() {
        assertEquals(Pair("島中洋輔", ""), NameGuard.guardName("島中洋輔", "Yosuke", "島中洋輔 Yosuke"))
        assertEquals(Pair("佐々木", "さくら"), NameGuard.guardName("佐々木", "さくら", "佐々木"))
    }

    @Test
    fun guardName_recoversDroppedKanjiFromUniqueOcrCandidate() {
        assertEquals(
            Pair("美濃部", "周吾"),
            NameGuard.guardName("美濃", "周吾", "株式会社サンプル\n美濃部周吾\n部長")
        )
        // Joins up to 5 consecutive short lines (<=2 chars)
        assertEquals(
            Pair("美濃部", "周吾"),
            NameGuard.guardName("美濃", "周吾", "美\n濃\n部\n周\n吾")
        )
        // When firstName is empty and candidate starts with lastName, recovers full candidate
        assertEquals(
            Pair("徳田良輔", ""),
            NameGuard.guardName("徳田良", "", "徳田良輔")
        )
    }

    @Test
    fun guardName_doesNotModifyUncertainOrAlreadyGroundedCases() {
        // firstName non-empty ("良") does not match suffix of "徳田良輔" -> unchanged
        assertEquals(Pair("徳田", "良輔"), NameGuard.guardName("徳田", "良", "徳田良輔"))
        // Grounded full name stays unchanged
        assertEquals(Pair("森田大介", ""), NameGuard.guardName("森田大介", "", "森田大介"))
        // Candidate with adjacent duplicate character (.)\1 is rejected
        assertEquals(Pair("浦山", "和也"), NameGuard.guardName("浦山", "和也", "浦山和和也"))
        // Multiple candidates -> ambiguous -> unchanged
        assertEquals(Pair("美濃", "周吾"), NameGuard.guardName("美濃", "周吾", "美濃部周吾\n美濃田周吾"))
    }

    @Test
    fun guardCompany_normalizesMiddleDotAndTruncatesBranchSuffix() {
        assertEquals("三菱電機株式会社", NameGuard.guardCompany("三菱電機株式会社産業システム"))
        assertEquals("三菱電機株式会社", NameGuard.guardCompany("三菱電機株式会社 三田製作所"))
        assertEquals("三菱電機株式会社", NameGuard.guardCompany("三菱電機株式会社姫路製作所"))
        assertEquals("三菱電機エンジニアリング株式会社", NameGuard.guardCompany("三菱電機エンジニアリング株式会社西日本営業支社"))
        assertEquals("清水建設株式会社", NameGuard.guardCompany("清水建設株式会社"))
        assertEquals("株式会社島精機製作所", NameGuard.guardCompany("株式会社島精機製作所"))
        assertEquals("SHIMA SEIKI 株式会社島精機製作所", NameGuard.guardCompany("SHIMA SEIKI 株式会社島精機製作所"))
        assertEquals("SHIMA SEIKI 株式会社島精機", NameGuard.guardCompany("SHIMA SEIKI 株式会社島精機"))
        assertEquals("株式会社タカトリ", NameGuard.guardCompany("株式会社タカトリ"))
        assertEquals("クリーク・アンド・リバー社", NameGuard.guardCompany("クリーク·アンド·リバー社"))
        assertEquals("クリーク・アンド・リバー社", NameGuard.guardCompany("クリーク･アンド･リバー社"))
        assertEquals("株式会社クリーク・アンド・リバー社", NameGuard.guardCompany("株式会社クリーク·アンド·リバー社"))
        // Preserves whitespace when not truncated
        assertEquals("株式会社 ABC", NameGuard.guardCompany("株式会社 ABC"))
    }

    @Test
    fun guardCompany_preservesOfficeBranchSuffix() {
        assertEquals("中国国家電網有限公司日本事務所", NameGuard.guardCompany("中国国家電網有限公司日本事務所"))
    }

    @Test
    fun guardCompany_stripsTrailingAsciiTail() {
        assertEquals("株式会社永輝商事", NameGuard.guardCompany("株式会社永輝商事EIKISHOJICO.,LTD"))
        assertEquals("国家电网公司", NameGuard.guardCompany("国家电网公司STATEGRIDCORPORATIONOFCHINA"))
        assertEquals("武蔵野銀行", NameGuard.guardCompany("武蔵野銀行OMLANCE"))
        assertEquals("IMVCORPORATION", NameGuard.guardCompany("IMVCORPORATION"))
        assertEquals("IMV株式会社", NameGuard.guardCompany("IMV株式会社"))
        assertEquals("株式会社日経BP", NameGuard.guardCompany("株式会社日経BP"))
        assertEquals("ABC株式会社", NameGuard.guardCompany("ABC株式会社"))
        assertEquals("武蔵野銀行ABC", NameGuard.guardCompany("武蔵野銀行ABC"))
    }

    @Test
    fun guard_whenDisabled_passesThroughUnchanged() {
        try {
            NameGuard.enabled = false
            assertEquals(Pair("山下光徳", "光徳"), NameGuard.guardName("山下光徳", "光徳", "山下光徳"))
            assertEquals("三菱電機株式会社産業システム", NameGuard.guardCompany("三菱電機株式会社産業システム"))
            assertEquals("クリーク·アンド·リバー社", NameGuard.guardCompany("クリーク·アンド·リバー社"))
        } finally {
            NameGuard.enabled = true
        }
    }

    @Test
    fun aiOutputCorrector_appliesNameGuardBeforeNameCorrector() {
        val raw = OcrResult(
            company = "三菱電機株式会社産業システム",
            department = "",
            title = "",
            lastName = "美濃",
            firstName = "周吾",
            lastNameKana = "",
            firstNameKana = "",
            phoneMain = "",
            phoneDirect = "",
            phoneMobile = "",
            fax = "",
            email = "",
            website = "",
            address = "",
            extraNotes = "",
            nameConfidence = "high"
        )
        val corrected = AiOutputCorrector.correct(raw, "三菱電機株式会社産業システム\n美濃部周吾", preferredLang = "ja")
        assertEquals("美濃部", corrected.ocrResult.lastName)
        assertEquals("周吾", corrected.ocrResult.firstName)
        assertEquals("三菱電機株式会社", corrected.ocrResult.company)
    }

    @Test
    fun guardName_restoresGivenNameCutToOneChar() {
        assertEquals(Pair("徳田", "良輔"), NameGuard.guardName("徳田", "良", "株式会社X\n徳田良輔\nTEL"))
        assertEquals(Pair("徳田", "良"), NameGuard.guardName("徳田", "良", "徳田良輔と徳田良介"))
    }
}
