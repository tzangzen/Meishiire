package com.tzangzen.meishiire.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContactCorrectorTest {

    @Test
    fun test35_fullWidthDigitsAndHyphen() {
        val (res, u) = PhoneCorrector.cleanNumber("０３－１２３４－５６７８")
        assertEquals("03-1234-5678", res)
        assertEquals(false, u)
    }

    @Test
    fun test36_labelPrefixStripped() {
        val (res, _) = PhoneCorrector.cleanNumber("TEL: 03-1234-5678")
        assertEquals("03-1234-5678", res)
    }

    @Test
    fun test37_extensionRemoved() {
        val (res, _) = PhoneCorrector.cleanNumber("03-1234-5678 内線123")
        assertEquals("03-1234-5678", res)
    }

    @Test
    fun test38_internationalZeroStripped() {
        val (res, _) = PhoneCorrector.cleanNumber("+81 (0)3-1234-5678")
        assertEquals("+81 3-1234-5678", res)
    }

    @Test
    fun test39_parenthesesConvertedToHyphen() {
        val (res, _) = PhoneCorrector.cleanNumber("(03) 1234-5678")
        assertEquals("03-1234-5678", res)
    }

    @Test
    fun test40_tooFewDigitsMarkedUncertain() {
        val (res, u) = PhoneCorrector.cleanNumber("123-456")
        assertEquals("123-456", res)
        assertEquals(true, u)
    }

    @Test
    fun test41_faxInMainMovedToFaxByOcrEvidence() {
        val res = PhoneCorrector.correctGroup(
            rawMain = "03-1234-5678",
            rawDirect = "",
            rawMobile = "",
            rawFax = "",
            ocrText = "FAX: 03-1234-5678"
        )
        assertEquals("", res.phoneMain)
        assertEquals("03-1234-5678", res.fax)
    }

    @Test
    fun test42_sameNumberInMainAndFaxDeduplicated() {
        val res = PhoneCorrector.correctGroup(
            rawMain = "03-1234-5678",
            rawDirect = "",
            rawMobile = "",
            rawFax = "03-1234-5678",
            ocrText = "TEL 03-1234-5678"
        )
        assertEquals("03-1234-5678", res.phoneMain)
        assertEquals("", res.fax)
    }

    @Test
    fun test43_mobileInMainMovedToMobile() {
        val res = PhoneCorrector.correctGroup(
            rawMain = "090-1234-5678",
            rawDirect = "",
            rawMobile = "",
            rawFax = "",
            ocrText = "携帯: 090-1234-5678"
        )
        assertEquals("", res.phoneMain)
        assertEquals("090-1234-5678", res.phoneMobile)
    }

    @Test
    fun test44_emailPrefixAndAngleBracketsStripped() {
        val res = EmailCorrector.correct("Email: <tanaka@example.com>")
        assertEquals("tanaka@example.com", res.email)
    }

    @Test
    fun test45_emailJapaneseAtReplaced() {
        val res = EmailCorrector.correct("tanaka(at)example.com")
        assertEquals("tanaka@example.com", res.email)
    }

    @Test
    fun test46_emailDomainLowercased() {
        val res = EmailCorrector.correct("tanaka@EXAMPLE.COM")
        assertEquals("tanaka@example.com", res.email)
    }

    @Test
    fun test47_socialIdRejected() {
        val res = EmailCorrector.correct("@tanaka_taro")
        assertEquals("", res.email)
    }

    @Test
    fun test48_urlInEmailDetected() {
        val res = EmailCorrector.correct("www.example.com")
        assertEquals("", res.email)
        assertEquals("www.example.com", res.websiteCandidate)
    }

    @Test
    fun test49_urlPrefixStrippedNoSchemeAdded() {
        val res = UrlCorrector.correct("HP: example.com")
        assertEquals("example.com", res.website)
    }

    @Test
    fun test50_socialUrlFiltered() {
        val res = UrlCorrector.correct("https://twitter.com/example")
        assertEquals("", res.website)
    }

    @Test
    fun test51_invalidUrlMarkedUncertain() {
        val res = UrlCorrector.correct("example.c")
        assertEquals("", res.website)
        assertEquals(true, res.isUncertain)
    }

    @Test
    fun test52_directKeptWhenOcrHasDirectLabel() {
        val res = PhoneCorrector.correctGroup(
            rawMain = "",
            rawDirect = "03-1234-5678",
            rawMobile = "",
            rawFax = "",
            ocrText = "直通 03-1234-5678"
        )
        assertEquals("03-1234-5678", res.phoneDirect)
    }

    @Test
    fun test53_directClearedWhenOcrHasOnlyTelLabel() {
        val res = PhoneCorrector.correctGroup(
            rawMain = "",
            rawDirect = "03-1111-2222",
            rawMobile = "",
            rawFax = "",
            ocrText = "TEL 03-1111-2222"
        )
        assertEquals("", res.phoneDirect)
    }

    @Test
    fun test54_directClearedWhenOcrHasDirectorOnly() {
        val res = PhoneCorrector.correctGroup(
            rawMain = "",
            rawDirect = "03-1234-5678",
            rawMobile = "",
            rawFax = "",
            ocrText = "Sales Director\nTEL 03-1234-5678"
        )
        assertEquals("", res.phoneDirect)
    }

    @Test
    fun test55_directKeptWhenOcrTextIsBlank() {
        val res = PhoneCorrector.correctGroup(
            rawMain = "",
            rawDirect = "03-1234-5678",
            rawMobile = "",
            rawFax = "",
            ocrText = ""
        )
        assertEquals("03-1234-5678", res.phoneDirect)
    }
}
