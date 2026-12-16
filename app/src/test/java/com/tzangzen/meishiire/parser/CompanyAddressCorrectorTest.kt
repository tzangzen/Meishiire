package com.tzangzen.meishiire.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CompanyAddressCorrectorTest {

    @Test
    fun test52_japanZipStandardization() {
        val res = AddressCorrector.correct("〒1000005 東京都千代田区丸の内1-1-1")
        assertEquals("〒100-0005 東京都千代田区丸の内1-1-1", res.address)
    }

    @Test
    fun test53_addressTruncatesTel() {
        val res = AddressCorrector.correct("東京都千代田区丸の内1-1-1 TEL 03-1234-5678")
        assertEquals("東京都千代田区丸の内1-1-1", res.address)
        assertTrue(res.isUncertain)
    }

    @Test
    fun test54_addressTruncatesFax() {
        val res = AddressCorrector.correct("東京都千代田区丸の内1-1-1 FAX 03-1234-5679")
        assertEquals("東京都千代田区丸の内1-1-1", res.address)
        assertTrue(res.isUncertain)
    }

    @Test
    fun test55_companyDepartmentSplit() {
        val res = CompanyTitleCorrector.correct("株式会社ABC 営業部", "", emptyList())
        assertEquals("株式会社ABC", res.company)
        assertEquals("営業部", res.department)
    }

    @Test
    fun test56_singleTitleKeep() {
        val res = CompanyTitleCorrector.correct("株式会社ABC", "営業部", listOf("代表取締役社長"))
        assertEquals(listOf("代表取締役社長"), res.titles)
    }

    @Test
    fun test57_multipleTitlesSplit() {
        val res = CompanyTitleCorrector.correct("株式会社ABC", "", listOf("営業部長／技術士"))
        assertEquals(listOf("営業部長", "技術士"), res.titles)
    }

    @Test
    fun test58_pureTitleInDepartmentMovedToTitles() {
        val res = CompanyTitleCorrector.correct("株式会社ABC", "部長", emptyList())
        assertEquals("", res.department)
        assertEquals(listOf("部長"), res.titles)
    }

    @Test
    fun test61_addressFullWidthConvertWithPreservedKatakanaProlongedSound() {
        val input = "〒１００－０００５ 東京都千代田区丸の内１ー１ー１ ＡＢＣビル５Ｆ"
        val res = AddressCorrector.correct(input)
        assertEquals("〒100-0005 東京都千代田区丸の内1-1-1 ABCビル5F", res.address)
    }

    @Test
    fun test62_addressPreservesTowerProlongedSound() {
        val input = "東京都港区六本木ヒルズ森タワー１８階"
        val res = AddressCorrector.correct(input)
        assertEquals("東京都港区六本木ヒルズ森タワー18階", res.address)
    }

    @Test
    fun testCrossField_integrationAndIdempotence() {
        val input = CrossFieldInput(
            lastName = "山田",
            firstName = "太郎",
            company = "株式会社ABC 営業部",
            department = "",
            titles = listOf("営業部長／技術士"),
            email = "info@example.com",
            website = "https://example.com",
            phoneMain = "03-1234-5678",
            phoneMobile = "090-1234-5678",
            fax = "03-1234-5679",
            address = "〒１００－０００５ 東京都千代田区丸の内１ー１ー１ ＡＢＣビル５Ｆ TEL 03-1234-5678"
        )
        val res1 = CrossFieldCorrector.correct(input)
        assertEquals("株式会社ABC", res1.company)
        assertEquals("営業部", res1.department)
        assertEquals(listOf("営業部長", "技術士"), res1.titles)
        assertEquals("〒100-0005 東京都千代田区丸の内1-1-1 ABCビル5F", res1.address)
        assertTrue(res1.isUncertain)

        // 幂等性校验：再次执行修正，结果保持完全一致
        val input2 = CrossFieldInput(
            lastName = res1.lastName,
            firstName = res1.firstName,
            company = res1.company,
            department = res1.department,
            titles = res1.titles,
            email = res1.email,
            website = res1.website,
            phoneMain = res1.phoneMain,
            phoneMobile = res1.phoneMobile,
            fax = res1.fax,
            address = res1.address
        )
        val res2 = CrossFieldCorrector.correct(input2)
        assertEquals(res1.company, res2.company)
        assertEquals(res1.department, res2.department)
        assertEquals(res1.titles, res2.titles)
        assertEquals(res1.address, res2.address)
    }

    @Test
    fun testChomeToHyphen_kanjiChomeWithHyphenRest() {
        assertEquals("東京都中央区京橋2-16-1", AddressCorrector.chomeToHyphen("東京都中央区京橋二丁目16-1"))
    }

    @Test
    fun testChomeToHyphen_chomeBanGo() {
        assertEquals("兵庫県宝塚市栄町1-12-28", AddressCorrector.chomeToHyphen("兵庫県宝塚市栄町1丁目12番28号"))
    }

    @Test
    fun testChomeToHyphen_banGoOnly() {
        assertEquals("兵庫県西宮市芦原町9-52", AddressCorrector.chomeToHyphen("兵庫県西宮市芦原町9番52号"))
    }

    @Test
    fun testChomeToHyphen_chomeBanGoFollowedByBuilding() {
        assertEquals(
            "大阪府大阪市浪速区湊町1-2-3マルイト難波ビル16階",
            AddressCorrector.chomeToHyphen("大阪府大阪市浪速区湊町1丁目2番3号マルイト難波ビル16階")
        )
    }

    @Test
    fun testChomeToHyphen_noChomeUnchanged() {
        assertEquals("東京都新宿区西新宿3-7-1", AddressCorrector.chomeToHyphen("東京都新宿区西新宿3-7-1"))
    }

    @Test
    fun testChomeToHyphen_roomNumberNotConverted() {
        assertEquals("東京都港区1-2-3 404号室", AddressCorrector.chomeToHyphen("東京都港区1丁目2番3号 404号室"))
    }

    @Test
    fun fixZip_fillsZipWithTMarker() {
        val address = "神奈川県横浜市都筑区中川中央1-1-1"
        val ocr = "神奈川県横浜市都筑区中川中央1-1-1\nT224-8501\n220-0001"
        assertEquals("〒224-8501 $address", AddressCorrector.fixZip(address, ocr))
    }

    @Test
    fun fixZip_excludesPhoneFragmentsButPreservesParenthesizedZip() {
        val address = "神奈川県横浜市都筑区中川中央1-1-1"
        val ocr1 = "神奈川県横浜市都筑区中川中央1-1-1\n224-8501\nTel 045-912-8910"
        assertEquals("〒224-8501 $address", AddressCorrector.fixZip(address, ocr1))

        val ocr2 = "神奈川県横浜市都筑区中川中央1-1-1\n(224-8501)\n(045)912-8910"
        assertEquals("〒224-8501 $address", AddressCorrector.fixZip(address, ocr2))
    }

    @Test
    fun fixZip_excludesCandidateMismatchedWithPrefecture() {
        val address = "神奈川県横浜市都筑区中川中央1-1-1"
        val ocr = "本社 100-0001\n支社 224-8501"
        assertEquals("〒224-8501 $address", AddressCorrector.fixZip(address, ocr))
    }

    @Test
    fun fixZip_keepsExistingZipUnchanged() {
        val address = "〒224-8501 神奈川県横浜市都筑区中川中央1-1-1"
        val ocr = "〒100-0001 東京都千代田区1-1-1"
        assertEquals(address, AddressCorrector.fixZip(address, ocr))
    }

    @Test
    fun fixZip_skipsWhenMultipleSamePrefectureCandidatesLackMarker() {
        val address = "神奈川県横浜市都筑区中川中央1-1-1"
        val ocr = "224-8501\n220-0001"
        assertEquals(address, AddressCorrector.fixZip(address, ocr))
    }
}
