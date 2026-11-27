package com.tzangzen.meishiire.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class S47RefinementTest {

    @Test
    fun testPhoneIntlZeroStrippingAndShortFragments() {
        // 1. 指定 7 个国家码去除冠码 0 并标记为不确定
        val resJp = PhoneCorrector.cleanNumber("+81 (0)3-1234-5678")
        assertEquals("+81 3-1234-5678", resJp.first)
        assertTrue("剥离国码后 0 应标记为不确定", resJp.second)

        val resJpPlain = PhoneCorrector.cleanNumber("+81 090-1234-5678")
        assertEquals("+81 90-1234-5678", resJpPlain.first)
        assertTrue(resJpPlain.second)

        val resCn = PhoneCorrector.cleanNumber("+86 010-88888888")
        assertEquals("+86 10-88888888", resCn.first)
        assertTrue(resCn.second)

        // 2. 非指定国家码（如意大利 +39）保持原样不动
        val resIt = PhoneCorrector.cleanNumber("+39 06 6981234")
        assertTrue("非限定国家码不应破坏前导 0", resIt.first.startsWith("+39 06"))

        // 3. 少于 6 位的纯数字碎片清空
        val resShort = PhoneCorrector.cleanNumber("123")
        assertEquals("", resShort.first)
        assertFalse(resShort.second)

        val res5Digit = PhoneCorrector.cleanNumber("12345")
        assertEquals("", res5Digit.first)

        // 4. 6 位以上纯数字保留
        val res6Digit = PhoneCorrector.cleanNumber("123456")
        assertEquals("123456", res6Digit.first)
    }

    @Test
    fun testNameLanguageRouting() {
        // 1. 谚文字符 -> 自动路由为韩语拆分
        val resKo = NameCorrector.correct(
            lastName = "김철수",
            firstName = "",
            lastNameKana = "",
            firstNameKana = "",
            nameConfidence = "HIGH",
            preferredLang = "ja" // 即使优先语言设为日语，也应根据字符特征路由至韩语
        )
        assertEquals("김", resKo.lastName)
        assertEquals("철수", resKo.firstName)

        // 2. 含有假名 -> 自动路由为日语
        val resJa = NameCorrector.correct(
            lastName = "すずき",
            firstName = "いちろう",
            lastNameKana = "",
            firstNameKana = "",
            nameConfidence = "HIGH",
            preferredLang = "zh"
        )
        assertEquals("すずき", resJa.lastName)
        assertEquals("いちろう", resJa.firstName)

        // 3. 包含纯简体汉字（GBK 支持但 EUC-JP 不支持）-> 自动路由为中文拆分
        val resZh = NameCorrector.correct(
            lastName = "张伟",
            firstName = "",
            lastNameKana = "",
            firstNameKana = "",
            nameConfidence = "HIGH",
            preferredLang = "ja"
        )
        assertEquals("张", resZh.lastName)
        assertEquals("伟", resZh.firstName)

        // 4. 中立汉字回退到 preferredLang
        val resDefaultJa = NameCorrector.correct(
            lastName = "佐藤健",
            firstName = "",
            lastNameKana = "",
            firstNameKana = "",
            nameConfidence = "HIGH",
            preferredLang = "ja"
        )
        assertEquals("佐藤", resDefaultJa.lastName)
        assertEquals("健", resDefaultJa.firstName)
    }

    @Test
    fun testEnterpriseCertificationStripping() {
        // 独立企业认证标识剔除，个人资格保留
        val rawTitles = listOf("CERTIFIED", "ISO 9001", "P-MARK", "TÜV", "CPA", "営業部長")
        val res = CompanyTitleCorrector.correct(
            rawCompany = "株式会社サンプル",
            rawDepartment = "ISMS",
            rawTitles = rawTitles
        )
        // department 中的 ISMS 认证应被清空
        assertEquals("", res.department)
        // titles 里的 CERTIFIED, ISO 9001, P-MARK, TÜV 被剥离，CPA 与 営業部長 保留
        assertEquals(listOf("CPA", "営業部長"), res.titles)
    }

    @Test
    fun testCompanyDepartmentAndTitleDeduplication() {
        // 1. 公司名尾部残留部门字符串同步截除（#53）
        val resComp = CompanyTitleCorrector.correct(
            rawCompany = "株式会社サンプル 開発部",
            rawDepartment = "開発部",
            rawTitles = listOf("部長")
        )
        assertEquals("株式会社サンプル", resComp.company)
        assertEquals("開発部", resComp.department)

        // 2. 部门尾部残留头衔去重（#55）
        val resDept = CompanyTitleCorrector.correct(
            rawCompany = "株式会社サンプル",
            rawDepartment = "営業部 部長",
            rawTitles = listOf("部長")
        )
        assertEquals("営業部", resDept.department)
        assertEquals(listOf("部長"), resDept.titles)

        // 3. 部门紧贴头衔去重
        val resDeptTight = CompanyTitleCorrector.correct(
            rawCompany = "株式会社サンプル",
            rawDepartment = "開発課課長",
            rawTitles = listOf("課長")
        )
        assertEquals("開発課", resDeptTight.department)
        assertEquals(listOf("課長"), resDeptTight.titles)
    }

    @Test
    fun testYamadaTaroSplitInTokyoAddressContext() {
        val lines = listOf(
            IndexedLine(0, "株式会社サンプル", "株式会社サンプル", height = 20, top = 10, bottom = 30, left = 10, right = 200),
            IndexedLine(1, "営業部 部長", "営業部 部長", height = 20, top = 40, bottom = 60, left = 10, right = 150),
            IndexedLine(2, "山田太郎", "山田太郎", height = 40, top = 70, bottom = 110, left = 10, right = 180),
            IndexedLine(3, "東京都千代田区丸の内1-1-1", "東京都千代田区丸の内1-1-1", height = 20, top = 120, bottom = 140, left = 10, right = 300),
            IndexedLine(4, "03-1234-5678", "03-1234-5678", height = 20, top = 150, bottom = 170, left = 10, right = 150)
        )
        val context = ParsingContext(allLines = lines, preferredLang = "ja")
        assertEquals(false, context.isChineseContext)
        val result = NameExtractor.extract(context, company = "株式会社サンプル")
        assertEquals("山田", result.lastName)
        assertEquals("太郎", result.firstName)
    }

    @Test
    fun testFourCharNameSplitFallbackToTwoTwo() {
        val lines = listOf(
            IndexedLine(0, "佐藤健一", "佐藤健一", height = 40, top = 70, bottom = 110, left = 10, right = 180),
            IndexedLine(1, "株式会社テスト", "株式会社テスト", height = 20, top = 10, bottom = 30, left = 10, right = 200)
        )
        val context = ParsingContext(allLines = lines, preferredLang = "ja")
        val result = NameExtractor.extract(context, company = "株式会社テスト")
        assertEquals("佐藤", result.lastName)
        assertEquals("健一", result.firstName)
    }
}
