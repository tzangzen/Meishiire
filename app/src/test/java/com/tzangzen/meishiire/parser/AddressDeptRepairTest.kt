package com.tzangzen.meishiire.parser

import com.tzangzen.meishiire.OcrResult
import org.junit.Assert.assertEquals
import org.junit.Test

class AddressDeptRepairTest {

    @Test
    fun cutSecond_keepsOnlyFirstAddress() {
        assertEquals(
            "〒100-0001東京都千代田区1-1",
            AddressCorrector.cutSecond("〒100-0001東京都千代田区1-1,大阪府大阪市北区2-2")
        )
    }

    @Test
    fun fixZip_movesTrailingJoinedZipToHead() {
        assertEquals(
            "〒100-0001 東京都千代田区1-1",
            AddressCorrector.fixZip("東京都千代田区1-1100-0001", "")
        )
    }

    @Test
    fun fixZip_skipsWhenOcrZipIsNotUnique() {
        val address = "東京都架空区架空町1-2-3"
        val ocr = "架空本社 100-0001\n架空分室 102-0071"
        assertEquals(address, AddressCorrector.repair(address, ocr))
    }

    @Test
    fun splitDept_splitsTrailingSectionTitle() {
        assertEquals(
            "生産システム部" to "情報システム課長",
            DepartmentGuard.splitDept("生産システム部情報システム課長", "課長")
        )
    }

    @Test
    fun splitDept_splitsSenNinKeepingOrg() {
        assertEquals(
            "総務部人事課" to "専任",
            DepartmentGuard.splitDept("総務部人事課専任", "")
        )
    }

    @Test
    fun splitDept_keepsPureDepartmentWhenTitleIsShort() {
        assertEquals(
            "営業部" to "",
            DepartmentGuard.splitDept("営業部", "部長")
        )
    }

    @Test
    fun fixDot_normalizesMiddleDotsWhenOcrHasKana() {
        val ocr = "架空テスト株式会社\n企画・開発"
        assertEquals(
            "企画・開発・推進",
            DepartmentGuard.fixDot("企画·開発•推進", ocr)
        )
    }

    @Test
    fun repair_backfillsTitleFromCutSegment() {
        val (dept, titles) = DepartmentGuard.repair(
            department = "開発部架空開発課長",
            titles = listOf("課長"),
            ocrText = ""
        )
        assertEquals("開発部", dept)
        assertEquals(listOf("架空開発課長"), titles)
    }

    @Test
    fun aiOutputCorrector_runsAddressAndDeptRepairPreservingQualification() {
        val raw = OcrResult(
            company = "架空テクノ株式会社",
            department = "開発部架空課長",
            title = "課長\n技術士",
            lastName = "山田",
            firstName = "太郎",
            lastNameKana = "",
            firstNameKana = "",
            phoneMain = "",
            phoneDirect = "",
            phoneMobile = "",
            fax = "",
            email = "",
            website = "",
            address = "東京都架空区架空町1-2-3, 大阪府大阪市架空区4-5-6",
            extraNotes = "",
            nameConfidence = "high"
        )
        val ocr = "架空テクノ株式会社\n開発部 架空課長\n山田 太郎\n〒100-0001 東京都架空区架空町1-2-3"
        val res = AiOutputCorrector.correct(raw, ocr, preferredLang = "ja")
        assertEquals("〒100-0001 東京都架空区架空町1-2-3", res.ocrResult.address)
        assertEquals("開発部", res.ocrResult.department)
        assertEquals("架空課長\n技術士", res.ocrResult.title)
    }
}
