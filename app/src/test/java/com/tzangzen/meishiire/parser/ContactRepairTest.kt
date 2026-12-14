package com.tzangzen.meishiire.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class ContactRepairTest {

    @Test
    fun emailRepair_fixesMissingDotsAndPrefixes() {
        assertEquals("taro.suzuki@example.co.jp", EmailCorrector.correct("taro.suzuki@example.cojp").email)
        assertEquals("taro@jp.sample.co.jp", EmailCorrector.correct("Mail.taro®ip.sample,cojp").email)
        assertEquals("hanako@sample.jp", EmailCorrector.correct("e-mail.hanako@@samplejp").email)
    }

    @Test
    fun urlRepair_fixesHostAndPathWithoutTouchingAtSign() {
        assertEquals("www.sample.co.jp/jp/about", UrlCorrector.correct("wwwsample,cojp/ip/about").website)
        assertEquals("sample.jp", UrlCorrector.correct("samplejp").website)
        assertEquals("hanako@sample.co.jp", UrlCorrector.correct("hanako@sample.cojp").emailCandidate)
    }

    @Test
    fun phoneR1_movesMobileFromMainToMobileSlot() {
        val res = PhoneCorrector.correctGroup(
            rawMain = "090-1111-2222",
            rawDirect = "",
            rawMobile = "",
            rawFax = "",
            ocrText = ""
        )
        assertEquals("", res.phoneMain)
        assertEquals("090-1111-2222", res.phoneMobile)
    }

    @Test
    fun phoneR1_guardKeepsMainWhenDirectIsLandline() {
        val res = PhoneCorrector.correctGroup(
            rawMain = "090-1111-2222",
            rawDirect = "03-1111-2222",
            rawMobile = "",
            rawFax = "",
            ocrText = "直通 03-1111-2222\n090-1111-2222"
        )
        assertEquals("090-1111-2222", res.phoneMain)
        assertEquals("03-1111-2222", res.phoneDirect)
        assertEquals("", res.phoneMobile)
    }

    @Test
    fun phoneR2_backfillsFaxFromOcr() {
        val res = PhoneCorrector.correctGroup(
            rawMain = "03-1111-2222",
            rawDirect = "",
            rawMobile = "",
            rawFax = "",
            ocrText = "TEL 03-1111-2222\nFAX 03-3333-4444"
        )
        assertEquals("03-1111-2222", res.phoneMain)
        assertEquals("03-3333-4444", res.fax)
    }

    @Test
    fun phoneR2_skipsMobileBackfillWhenMultipleCandidatesExist() {
        val res = PhoneCorrector.correctGroup(
            rawMain = "03-1111-2222",
            rawDirect = "",
            rawMobile = "",
            rawFax = "",
            ocrText = "TEL 03-1111-2222\n携帯 090-1111-2222\n080-3333-4444"
        )
        assertEquals("", res.phoneMobile)
    }

    @Test
    fun phoneR2_backfillsMainFromTelLabelAndSkipsFreeDial() {
        val res = PhoneCorrector.correctGroup(
            rawMain = "",
            rawDirect = "",
            rawMobile = "",
            rawFax = "",
            ocrText = "TEL 0120-111-222\n代表 03-4444-5555"
        )
        assertEquals("03-4444-5555", res.phoneMain)
    }

    @Test
    fun jsonArray_takesFirstNonEmptyEmailAndWebsite() {
        val json = """
            {
              "lastName": "佐藤",
              "firstName": "花子",
              "email": ["", "hanako@sample.cojp", "second@sample.com"],
              "website": [null, "wwwsamplejp"]
            }
        """.trimIndent()
        val parsed = AiOutputCorrector.parseAndCorrectJson(json, ocrText = "", preferredLang = "ja")
        assertNotNull(parsed)
        assertEquals("hanako@sample.co.jp", parsed!!.ocrResult.email)
        assertEquals("www.sample.jp", parsed.ocrResult.website)
    }
}
