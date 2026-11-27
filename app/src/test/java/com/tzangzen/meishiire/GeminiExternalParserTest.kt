package com.tzangzen.meishiire

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GeminiExternalParserTest {

    @Test
    fun testParseAndValidateJson_validPayload() {
        val jsonPayload = """
        {
          "lastName": "佐藤",
          "firstName": "太郎",
          "lastNameKana": "サトウ",
          "firstNameKana": "タロウ",
          "company": "株式会社サンプル",
          "department": "営業部",
          "titles": ["部長"],
          "phoneMain": "03-1234-5678",
          "phoneDirect": "",
          "phoneMobile": "090-1234-5678",
          "fax": "",
          "email": "taro.sato@example.com",
          "website": "https://example.com",
          "address": "東京都千代田区1-1-1",
          "nameConfidence": "high",
          "uncertainFields": []
        }
        """.trimIndent()

        val parseMethod = GeminiExternalParser::class.java.getDeclaredMethod(
            "parseAndValidateJson",
            String::class.java,
            String::class.java,
            String::class.java
        )
        parseMethod.isAccessible = true

        val result = parseMethod.invoke(
            GeminiExternalParser,
            jsonPayload,
            "株式会社サンプル 営業部 部长 佐藤 太郎 03-1234-5678 090-1234-5678 taro.sato@example.com https://example.com 東京都千代田区1-1-1",
            "ja"
        ) as? AiDirectImageParser.DirectParsedResult

        assertNotNull(result)
        val ocr = result!!.ocrResult
        assertEquals("佐藤", ocr.lastName)
        assertEquals("太郎", ocr.firstName)
        assertEquals("サトウ", ocr.lastNameKana)
        assertEquals("タロウ", ocr.firstNameKana)
        assertEquals("株式会社サンプル", ocr.company)
        assertEquals("営業部", ocr.department)
        assertEquals("部長", ocr.title)
        assertEquals("03-1234-5678", ocr.phoneMain)
        assertEquals("090-1234-5678", ocr.phoneMobile)
        assertEquals("taro.sato@example.com", ocr.email)
        assertEquals("https://example.com", ocr.website)
        assertEquals("東京都千代田区1-1-1", ocr.address)
        assertEquals("", ocr.extraNotes)
    }

    @Test
    fun testParseAndValidateJson_invalidFormatDiscard() {
        val jsonPayload = """
        {
          "lastName": "山田",
          "firstName": "花子",
          "email": "invalid-email-address",
          "website": "not a website address @@@",
          "phoneMain": "0312345678"
        }
        """.trimIndent()

        val parseMethod = GeminiExternalParser::class.java.getDeclaredMethod(
            "parseAndValidateJson",
            String::class.java,
            String::class.java,
            String::class.java
        )
        parseMethod.isAccessible = true

        val result = parseMethod.invoke(
            GeminiExternalParser,
            jsonPayload,
            "山田 花子 0312345678",
            "ja"
        ) as? AiDirectImageParser.DirectParsedResult

        assertNotNull(result)
        val ocr = result!!.ocrResult
        assertEquals("山田", ocr.lastName)
        assertEquals("花子", ocr.firstName)
        assertEquals("", ocr.email)
        assertEquals("", ocr.website)
        assertEquals("0312345678", ocr.phoneMain)
        assertEquals("", ocr.extraNotes)
    }

    @Test
    fun testParseAndValidateJson_crossCheckUncertainDetection() {
        val jsonPayload = """
        {
          "lastName": "田中",
          "firstName": "一郎",
          "email": "tanaka@external-domain.com",
          "phoneMain": "03-9999-8888"
        }
        """.trimIndent()

        val parseMethod = GeminiExternalParser::class.java.getDeclaredMethod(
            "parseAndValidateJson",
            String::class.java,
            String::class.java,
            String::class.java
        )
        parseMethod.isAccessible = true

        val result = parseMethod.invoke(
            GeminiExternalParser,
            jsonPayload,
            "田中 一郎 03-9999-8888",
            "ja"
        ) as? AiDirectImageParser.DirectParsedResult

        assertNotNull(result)
        assertTrue(result!!.uncertainFields.contains("email"))
    }
}
