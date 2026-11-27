package com.tzangzen.meishiire.parser

import com.tzangzen.meishiire.OcrResult
import org.junit.Assert.*
import org.junit.Test

class AiOutputCorrectorTest {

    @Test
    fun testEndToEndCorrectionAndIdempotence() {
        val raw = OcrResult(
            company = "株式会社ABC 営業部",
            department = "",
            title = "代表取締役社長\n営業部長／技術士",
            lastName = "山田 太郎",
            firstName = "",
            lastNameKana = "やまだ たろう",
            firstNameKana = "",
            phoneMain = "TEL: 03-1234-5678",
            phoneDirect = "",
            phoneMobile = "+86 138 0013 8000",
            fax = "03-1234-5678",
            email = "mailto:Taro@Example.CO.JP",
            website = "HP: www.example.co.jp",
            address = "〒１００－０００５ 東京都千代田区丸の内１ー１ー１ ５Ｆ TEL 03-1234-5678",
            extraNotes = "should be dropped",
            nameConfidence = "high"
        )
        val ocrText = "株式会社ABC 営業部 代表取締役社長 営業部長 山田 太郎 やまだ たろう TEL 03-1234-5678 +86 138 0013 8000 Taro@Example.CO.JP www.example.co.jp 東京都千代田区丸の内1-1-1"

        val corrected = AiOutputCorrector.correct(raw, ocrText, preferredLang = "ja")
        val res = corrected.ocrResult

        assertEquals("株式会社ABC", res.company)
        assertEquals("営業部", res.department)
        assertTrue(res.title.contains("代表取締役社長"))
        assertTrue(res.title.contains("技術士"))
        assertEquals("山田", res.lastName)
        assertEquals("太郎", res.firstName)
        assertEquals("03-1234-5678", res.phoneMain)
        assertEquals("+86 138 0013 8000", res.phoneMobile)
        assertEquals("Taro@example.co.jp", res.email)
        assertEquals("www.example.co.jp", res.website)
        assertTrue(res.address.startsWith("〒100-0005"))
        assertFalse(res.address.contains("TEL"))
        assertEquals("", res.extraNotes)

        // 用例 59: 幂等性测试
        val secondCorrected = AiOutputCorrector.correct(res, ocrText, preferredLang = "ja")
        assertEquals(res, secondCorrected.ocrResult)
    }

    @Test
    fun testPreserveCompatibleKanji_Case60() {
        val raw = OcrResult(
            company = "株式会社\uFA10山興業",
            department = "",
            title = "",
            lastName = "\uFA10山 誠",
            firstName = "",
            lastNameKana = "",
            firstNameKana = "",
            phoneMain = "",
            phoneDirect = "",
            phoneMobile = "",
            fax = "",
            email = "",
            website = "",
            address = "",
            extraNotes = "",
            nameConfidence = "high"
        )
        val corrected = AiOutputCorrector.correct(raw, "株式会社\uFA10山興業 \uFA10山 誠", preferredLang = "ja")
        assertEquals("\uFA10山", corrected.ocrResult.lastName)
        assertEquals("誠", corrected.ocrResult.firstName)
        assertEquals("株式会社\uFA10山興業", corrected.ocrResult.company)
    }

    @Test
    fun testOcrCrossCheckMarksOnlyAndNeverDeletes_Rule8_2() {
        val raw = OcrResult(
            company = "未来科技有限公司",
            department = "",
            title = "",
            lastName = "张",
            firstName = "伟",
            lastNameKana = "",
            firstNameKana = "",
            phoneMain = "010-88889999",
            phoneDirect = "",
            phoneMobile = "13800138000",
            fax = "",
            email = "zhangwei@example.com",
            website = "www.example.com",
            address = "北京市海淀区中关村南大街1号",
            extraNotes = "",
            nameConfidence = "high"
        )
        // OCR 文本里完全没有包含电话、邮箱、网址
        val ocrText = "未来科技有限公司 张伟 北京市海淀区中关村南大街1号"
        val corrected = AiOutputCorrector.correct(raw, ocrText, preferredLang = "zh-CN")

        // 绝不删除值
        assertEquals("010-88889999", corrected.ocrResult.phoneMain)
        assertEquals("13800138000", corrected.ocrResult.phoneMobile)
        assertEquals("zhangwei@example.com", corrected.ocrResult.email)
        assertEquals("www.example.com", corrected.ocrResult.website)

        // 标记不确定
        assertTrue(corrected.uncertainFields.contains("phoneMain"))
        assertTrue(corrected.uncertainFields.contains("phoneMobile"))
        assertTrue(corrected.uncertainFields.contains("email"))
        assertTrue(corrected.uncertainFields.contains("website"))
    }
}
