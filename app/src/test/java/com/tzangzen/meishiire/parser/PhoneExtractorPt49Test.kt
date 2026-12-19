package com.tzangzen.meishiire.parser

import com.tzangzen.meishiire.OcrParser
import org.junit.Assert.assertEquals
import org.junit.Test

class PhoneExtractorPt49Test {

    @Test
    fun pt49tCombinedTelFaxAndMpLabel() {
        val r1 = OcrParser.parse("山田 太郎\n株式会社テスト\nTEL& FAX: 086-282-1598\n携帯：080-6340-0202", "ja")
        assertEquals("086-282-1598", r1.phoneMain)
        assertEquals("086-282-1598", r1.fax)
        assertEquals("080-6340-0202", r1.phoneMobile)

        val r2 = OcrParser.parse("山田 太郎\n株式会社テスト\nTEL / FAX : 078-224-2935 Mobile :090-7312-7738", "ja")
        assertEquals("078-224-2935", r2.phoneMain)
        assertEquals("078-224-2935", r2.fax)
        assertEquals("090-7312-7738", r2.phoneMobile)

        val r3 = OcrParser.parse("山田 太郎\n株式会社テスト\nTel:03-6706-0977\nFax: 03-3573-4103\nMp: 050-3843-0172", "ja")
        assertEquals("03-6706-0977", r3.phoneMain)
        assertEquals("03-3573-4103", r3.fax)
        assertEquals("050-3843-0172", r3.phoneMobile)

        val r4 = OcrParser.parse("山田 太郎\n株式会社テスト\nTEL: 03-1111-2222\nFAX: 03-1111-3333", "ja")
        assertEquals("03-1111-2222", r4.phoneMain)
        assertEquals("03-1111-3333", r4.fax)
    }
}
