package com.tzangzen.meishiire.parser

import org.junit.Assert.assertEquals
import org.junit.Test

class CompanyExtraTailTest {
    @Test
    fun stripsExtraCompanyTailsAndKeepsNormalNames() {
        assertEquals(
            "株式会社ファインド",
            CompanyExtractor.stripExtraCompanyTail("株式会社ファインド大阪府知事免許(2)第54647号")
        )
        assertEquals(
            "パナソニック株式会社",
            CompanyExtractor.stripExtraCompanyTail("パナソニック株式会社\u3000アプライアンス社")
        )
        assertEquals(
            "みずほ銀行",
            CompanyExtractor.stripExtraCompanyTail("みずほ銀行浜松町法人第一部")
        )
        assertEquals(
            "株式会社大気社",
            CompanyExtractor.stripExtraCompanyTail("株式会社大気社")
        )
        assertEquals(
            "株式会社 日立製作所",
            CompanyExtractor.stripExtraCompanyTail("株式会社 日立製作所")
        )
        assertEquals(
            "みずほ銀行",
            CompanyExtractor.stripExtraCompanyTail("みずほ銀行")
        )
        assertEquals(
            "三菱UFJ銀行",
            CompanyExtractor.stripExtraCompanyTail("三菱UFJ銀行")
        )
        assertEquals(
            "日本銀行 営業部",
            CompanyExtractor.stripExtraCompanyTail("日本銀行 営業部")
        )
    }
}
