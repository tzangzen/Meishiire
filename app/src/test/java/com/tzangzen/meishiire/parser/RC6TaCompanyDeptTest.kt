package com.tzangzen.meishiire.parser

import com.tzangzen.meishiire.OcrLine
import com.tzangzen.meishiire.OcrParser
import org.junit.Assert.assertEquals
import org.junit.Test

class RC6TaCompanyDeptTest {

    @Test
    fun testOcrWordFixesCompanyAndDepartment() {
        val result = OcrParser.parse(
            listOf(
                OcrLine("サンプルコーボレーション株式会社"),
                OcrLine("ゾフト開発部"),
                OcrLine("山田太郎")
            ),
            preferredLang = "ja"
        )
        assertEquals("サンプルコーポレーション株式会社", result.company)
        assertEquals("ソフト開発部", result.department)

        val strayBuResult = OcrParser.parse(
            listOf(
                OcrLine("サンプル株式会社"),
                OcrLine("技術ア部"),
                OcrLine("山田太郎")
            ),
            preferredLang = "ja"
        )
        assertEquals("技術部", strayBuResult.department)
    }

    @Test
    fun testMunicipalityCompany() {
        val prefResult = OcrParser.parse(
            listOf(
                OcrLine("和歌山県総務局"),
                OcrLine("山田太郎")
            ),
            preferredLang = "ja"
        )
        assertEquals("和歌山県", prefResult.company)

        val cityResult = OcrParser.parse(
            listOf(
                OcrLine("和歌山市総務課"),
                OcrLine("山田太郎")
            ),
            preferredLang = "ja"
        )
        assertEquals("和歌山市", cityResult.company)
    }

    @Test
    fun testJvAndResearchLegalEntities() {
        val jvResult = OcrParser.parse(
            listOf(
                OcrLine("サンプルダム建設工事共同企業体"),
                OcrLine("山田太郎")
            ),
            preferredLang = "ja"
        )
        assertEquals("サンプルダム建設工事共同企業体", jvResult.company)

        val nrdResult = OcrParser.parse(
            listOf(
                OcrLine("国立研究開発法人サンプル機構"),
                OcrLine("山田太郎")
            ),
            preferredLang = "ja"
        )
        assertEquals("国立研究開発法人サンプル機構", nrdResult.company)

        val researchGroupResult = OcrParser.parse(
            listOf(
                OcrLine("研究開発グループ"),
                OcrLine("山田太郎")
            ),
            preferredLang = "ja"
        )
        assertEquals("", researchGroupResult.company)
        assertEquals("研究開発グループ", researchGroupResult.department)
    }
}
