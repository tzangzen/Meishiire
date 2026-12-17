package com.tzangzen.meishiire.parser

import com.tzangzen.meishiire.Meishi
import com.tzangzen.meishiire.OcrResult
import org.junit.Assert.assertEquals
import org.junit.Test

class LibrarySnapTest {
    private fun card(
        lastName: String = "山田", firstName: String = "太郎", company: String = "",
        address: String = "", phoneMain: String = "", fax: String = "", email: String = ""
    ) = Meishi(lastName = lastName, firstName = firstName, company = company, address = address, phoneMain = phoneMain, fax = fax, email = email)

    @Test
    fun ratio_matchesPythonDifflib() {
        assertEquals(0.9444444444444444, LibrarySnap.ratio("東京都港区港南2-15-2品川ビル", "東京都港区港南2-15-2品川ビルb棟"), 1e-9)
        assertEquals(0.9411764705882353, LibrarySnap.ratio("株式会社清水建認設", "株式会社清水建設"), 1e-9)
        assertEquals(0.5, LibrarySnap.ratio("ab", "ba"), 1e-9)
        assertEquals(0.9310344827586207, LibrarySnap.ratio("兵庫県神戸市中央区御幸通7-1-15三宮ビル南館10f", "兵庫県神戸市中央区御幸通7-1-15三宮ビルディング南館10f"), 1e-9)
        assertEquals(0.75, LibrarySnap.ratio("abcd", "bcde"), 1e-9)
        assertEquals(1.0, LibrarySnap.ratio("", ""), 1e-9)
    }

    @Test
    fun company_snapsWithAddressAndEmailClues() {
        val lib = listOf(card(company = "清水建設株式会社", address = "東京都中央区京橋2-16-1", email = "yamada@shimz.co.jp"))
        val input = OcrResult(lastName = "佐藤", firstName = "花子", company = "清水建認設株式会社", address = "東京都中央区京橋2-16-1", email = "sato@shimz.co.jp")
        assertEquals("清水建設株式会社", LibrarySnap.snap(input, lib).company)
    }

    @Test
    fun snap_skipsIneligibleCases() {
        val addr = "東京都渋谷区道玄坂1-2-3"
        assertEquals("富士通テン株式会社", LibrarySnap.snap(OcrResult(lastName = "鈴木", company = "富士通テン株式会社", address = addr, email = "a@ten.co.jp"), listOf(card(company = "株式会社デンソーテン", address = addr, email = "b@ten.co.jp"))).company)
        assertEquals("清水建認設株式会社", LibrarySnap.snap(OcrResult(lastName = "鈴木", company = "清水建認設株式会社", address = addr), listOf(card(company = "清水建設株式会社", address = "東京都新宿区西新宿1-1-1"))).company)
        assertEquals("清水建認設株式会社", LibrarySnap.snap(OcrResult(lastName = "鈴木", company = "清水建認設株式会社", address = addr, email = "a@shimz.co.jp"), listOf(card(lastName = "田中", company = "清水建設株式会社", address = addr, email = "b@shimz.co.jp"), card(lastName = "高橋", company = "清水建設東京支店", address = addr, email = "c@shimz.co.jp"))).company)
        assertEquals("", LibrarySnap.snap(OcrResult(lastName = "鈴木", company = "", address = addr, email = "a@shimz.co.jp"), listOf(card(company = "清水建設株式会社", address = addr, email = "b@shimz.co.jp"))).company)
        assertEquals("清水建認設株式会社", LibrarySnap.snap(OcrResult(lastName = "山田", firstName = "太郎", company = "清水建認設株式会社", address = addr, email = "a@shimz.co.jp"), listOf(card(lastName = "山田", firstName = "太郎", company = "清水建設株式会社", address = addr, email = "b@shimz.co.jp"))).company)
        assertEquals("清水建認設株式会社", LibrarySnap.snap(OcrResult(lastName = "鈴木", company = "清水建認設株式会社", address = addr, email = "a@shimz.co.jp"), emptyList()).company)
    }

    @Test
    fun address_snapsWithCompanyClueAndSkipsWithoutCompanyOrAddressClue() {
        val lib = listOf(card(company = "株式会社サンプル", address = "東京都港区港南2-15-2品川ビル", phoneMain = "03-1234-5678", email = "a@sample.co.jp"))
        assertEquals("東京都港区港南2-15-2品川ビル", LibrarySnap.snap(OcrResult(lastName = "佐藤", company = "株式会社サンプル", address = "東京都港区港南2-15-2品川ビルB棟", phoneMain = "03-1234-5678"), lib).address)
        assertEquals("東京都港区港南2-15-3品川ビルB棟", LibrarySnap.snap(OcrResult(lastName = "佐藤", company = "別会社商事", address = "東京都港区港南2-15-3品川ビルB棟", phoneMain = "03-1234-5678", email = "b@sample.co.jp"), lib).address)
    }

    @Test
    fun snap_preservesAllOtherFields() {
        val lib = listOf(card(company = "清水建設株式会社", address = "東京都中央区京橋2-16-1", email = "a@shimz.co.jp"))
        val input = OcrResult(lastName = "佐藤", firstName = "花子", lastNameKana = "サトウ", firstNameKana = "ハナコ", company = "清水建認設株式会社", department = "営業部", title = "課長", phoneMain = "03-1111-2222", phoneDirect = "03-1111-2223", phoneMobile = "090-1111-2222", fax = "03-1111-2224", email = "sato@shimz.co.jp", website = "https://shimz.co.jp", address = "東京都中央区京橋2-16-1", sourceLines = mapOf("company" to listOf(0)), nameConfidence = "high")
        val out = LibrarySnap.snap(input, lib)
        assertEquals("清水建設株式会社", out.company)
        assertEquals(input.copy(company = out.company, address = out.address), out)
    }

    @Test
    fun company_snapsWithCorpTypePreserved() {
        val lib = listOf(card(company = "株式会社ダイセル", address = "大阪府大阪市北区梅田3-1-1", email = "a@daicel.co.jp"))
        val input = OcrResult(lastName = "佐藤", company = "株式会社タイセル", address = "大阪府大阪市北区梅田3-1-1", email = "b@daicel.co.jp")
        assertEquals("株式会社ダイセル", LibrarySnap.snap(input, lib).company)
    }
}
