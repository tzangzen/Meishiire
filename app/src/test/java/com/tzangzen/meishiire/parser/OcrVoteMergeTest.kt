package com.tzangzen.meishiire.parser

import com.tzangzen.meishiire.OcrResult
import org.junit.Assert.assertEquals
import org.junit.Test

class OcrVoteMergeTest {

    @Test
    fun singleResultReturnsAsIs() {
        val r0 = OcrResult(company = "株式会社テスト", phoneMain = "03-1234-5678")
        assertEquals(r0, OcrVoteMerge.vote(listOf(r0)))
    }

    @Test
    fun emptyOriginalAdoptsVariantAtMinVotesOnly() {
        val emptyOrig = OcrResult(company = "")
        val variant = OcrResult(company = "ABC株式会社")

        val singleVariant = OcrVoteMerge.vote(listOf(emptyOrig, variant))
        assertEquals("", singleVariant.company)

        val twoVariants = OcrVoteMerge.vote(listOf(emptyOrig, variant, variant))
        assertEquals("ABC株式会社", twoVariants.company)
    }

    @Test
    fun charVoteChangesOnlyWhenMarginReachesCharMargin() {
        val orig = OcrResult(company = "テクノブレーン株式会社")
        val variant = OcrResult(company = "テクノプレーン株式会社")

        // 7 variants vs orig weight 3.0 -> margin = 4.0 < 5.0 -> unchanged
        val sevenVariants = OcrVoteMerge.vote(listOf(orig) + List(7) { variant })
        assertEquals("テクノブレーン株式会社", sevenVariants.company)

        // 8 variants vs orig weight 3.0 -> margin = 5.0 >= 5.0 -> changed
        val eightVariants = OcrVoteMerge.vote(listOf(orig) + List(8) { variant })
        assertEquals("テクノプレーン株式会社", eightVariants.company)
    }

    @Test
    fun truncationProtectionKeepsOriginal() {
        val orig = OcrResult(lastName = "藤原", firstName = "慎")
        val truncated = OcrResult(lastName = "藤原", firstName = "")

        val res = OcrVoteMerge.vote(listOf(orig) + List(10) { truncated })
        assertEquals("藤原", res.lastName)
        assertEquals("慎", res.firstName)
    }

    @Test
    fun droppedPunctuationProtectionKeepsOriginal() {
        val orig = OcrResult(email = "higa.ryota@itf.co.jp")
        val dropped = OcrResult(email = "higaryota@itf.co.jp")

        val res = OcrVoteMerge.vote(listOf(orig) + List(10) { dropped })
        assertEquals("higa.ryota@itf.co.jp", res.email)
    }

    @Test
    fun fullNameSupportsCharLevelAndEmptyOriginalAdoption() {
        val orig = OcrResult(lastName = "岡本", firstName = "諭士")
        val variant = OcrResult(lastName = "岡本", firstName = "論士")
        val charVoted = OcrVoteMerge.vote(listOf(orig) + List(8) { variant })
        assertEquals("岡本", charVoted.lastName)
        assertEquals("論士", charVoted.firstName)

        val emptyOrig = OcrResult(lastName = "", firstName = "")
        val yamada = OcrResult(lastName = "山田", firstName = "太郎")
        val adopted = OcrVoteMerge.vote(listOf(emptyOrig, yamada, yamada))
        assertEquals("山田", adopted.lastName)
        assertEquals("太郎", adopted.firstName)
    }

    @Test
    fun phoneAndNonVotedFieldsAlwaysKeepOriginal() {
        val orig = OcrResult(
            lastNameKana = "ヤマダ",
            firstNameKana = "タロウ",
            phoneMain = "03-1111-2222",
            phoneDirect = "03-1111-3333",
            phoneMobile = "090-1111-4444",
            fax = "03-1111-5555",
            extraNotes = "orig-note",
            nameConfidence = "high"
        )
        val other = OcrResult(
            lastNameKana = "タナカ",
            firstNameKana = "ジロウ",
            phoneMain = "06-9999-8888",
            phoneDirect = "06-9999-7777",
            phoneMobile = "080-9999-6666",
            fax = "06-9999-5555",
            extraNotes = "other-note",
            nameConfidence = "low"
        )

        val res = OcrVoteMerge.vote(listOf(orig) + List(10) { other })
        assertEquals("ヤマダ", res.lastNameKana)
        assertEquals("タロウ", res.firstNameKana)
        assertEquals("03-1111-2222", res.phoneMain)
        assertEquals("03-1111-3333", res.phoneDirect)
        assertEquals("090-1111-4444", res.phoneMobile)
        assertEquals("03-1111-5555", res.fax)
        assertEquals("orig-note", res.extraNotes)
        assertEquals("high", res.nameConfidence)
    }
}
