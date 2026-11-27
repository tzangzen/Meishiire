package com.tzangzen.meishiire.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NameSanitizerTest {

    @Test
    fun testStripLatinAnnotation() {
        // 验证截图中的实际案例：汉字姓名后附带罗马字/英文
        assertEquals("島中 洋輔", NameSanitizer.stripLatinAnnotation("島中 洋輔 Yosuke Shimanaka"))
        assertEquals("島中洋輔", NameSanitizer.stripLatinAnnotation("島中洋輔 Yosuke"))
        assertEquals("李 旻", NameSanitizer.stripLatinAnnotation("李 旻 LI Min"))
        assertEquals("李旻", NameSanitizer.stripLatinAnnotation("李旻 LI Min"))

        // 纯英文姓名或纯汉字姓名不应受到影响
        assertEquals("John Smith", NameSanitizer.stripLatinAnnotation("John Smith"))
        assertEquals("高木敢太", NameSanitizer.stripLatinAnnotation("高木敢太"))
    }

    @Test
    fun testSplitChineseName() {
        // 验证截图 1021.png：单字姓中文名未拆分的问题
        val (last1, first1) = NameSanitizer.splitChineseNameIfApplicable("李書明", "")
        assertEquals("李", last1)
        assertEquals("書明", first1)

        val (last2, first2) = NameSanitizer.splitChineseNameIfApplicable("张伟", "")
        assertEquals("张", last2)
        assertEquals("伟", first2)

        val (last3, first3) = NameSanitizer.splitChineseNameIfApplicable("诸葛孔明", "")
        assertEquals("诸葛", last3)
        assertEquals("孔明", first3)
    }

    @Test
    fun testNameJoinedWithCompanyName() {
        val company = "株式会社山田商事"
        val contaminatedName = "株式会社山田太郎"
        assertTrue(NameSanitizer.isContaminated(contaminatedName, company))

        val contaminatedName2 = "山田太郎商事"
        val company2 = "商事"
        assertTrue(NameSanitizer.isContaminated(contaminatedName2, company2))
    }

    @Test
    fun testNameWithUniversity() {
        assertTrue(NameSanitizer.isContaminated("東京大学佐藤健", ""))
        assertTrue(NameSanitizer.isContaminated("佐藤健大学", ""))
    }

    @Test
    fun testNameWithHospital() {
        assertTrue(NameSanitizer.isContaminated("中央病院鈴木一郎", ""))
        assertTrue(NameSanitizer.isContaminated("鈴木一郎病院", ""))
    }

    @Test
    fun testNormalCompoundSurname() {
        assertFalse(NameSanitizer.isContaminated("西園寺", "日立製作所"))
        assertFalse(NameSanitizer.isContaminated("勘解由小路", "日立製作所"))
        assertFalse(NameSanitizer.isContaminated("勅使河原", "日立製作所"))
    }

    @Test
    fun testEnglishName() {
        assertFalse(NameSanitizer.isContaminated("John Smith", "Google LLC"))
        assertFalse(NameSanitizer.isContaminated("Alex van der Bellen", "Tech Corp"))
    }

    @Test
    fun testChineseName() {
        assertFalse(NameSanitizer.isContaminated("张伟", "华为技术有限公司"))
        assertFalse(NameSanitizer.isContaminated("诸葛孔明", "蜀汉集团"))
        assertFalse(NameSanitizer.isContaminated("司马懿", "曹魏科技"))
    }

    @Test
    fun testFallbackMechanism() {
        val res1 = NameSanitizer.sanitizeAndFallback(
            aiLastName = "株式会社山田",
            aiFirstName = "太郎",
            aiLastNameKana = "",
            aiFirstNameKana = "",
            aiConfidence = "high",
            company = "株式会社山田",
            ruleLastName = "山田",
            ruleFirstName = "太郎",
            ruleLastNameKana = "ヤマダ",
            ruleFirstNameKana = "タロウ",
            ruleConfidence = "high"
        )
        assertTrue(res1.isContaminated)
        assertEquals("山田", res1.lastName)
        assertEquals("太郎", res1.firstName)
        assertEquals("ヤマダ", res1.lastNameKana)

        val res2 = NameSanitizer.sanitizeAndFallback(
            aiLastName = "東京大学病院",
            aiFirstName = "",
            aiLastNameKana = "",
            aiFirstNameKana = "",
            aiConfidence = "high",
            company = "東京大学病院",
            ruleLastName = "",
            ruleFirstName = "",
            ruleLastNameKana = "",
            ruleFirstNameKana = "",
            ruleConfidence = "low"
        )
        assertTrue(res2.isContaminated)
        assertEquals("", res2.lastName)
        assertEquals("low", res2.nameConfidence)
    }
}
