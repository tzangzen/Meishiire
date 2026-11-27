package com.tzangzen.meishiire.parser

import com.tzangzen.meishiire.OcrParser
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * ST56-2：整行职位被 CompanyExtractor 当集团公司候选吞掉；日文职衔词尾补缺。
 * 正例（HEAD 上应红）：group 行是整段职位时不当公司；统括/技师/担当員/エキスパート 词尾。
 * 反例（HEAD 上应绿，改后仍绿）：集团名仍当公司、统括本部仍当部门。
 */
class P56TitleRulesTest {

    private fun parse(lang: String, vararg lines: String) = OcrParser.parse(lines.joinToString("\n"), lang)

    // ---- 正例：集团词行是整段职位 ----
    @Test fun jaGroupLeaderLineIsTitleNotCompany() {
        val r = parse("ja", "サンプル商事株式会社", "営業グループ長", "山田 太郎")
        assertEquals("営業グループ長", r.title)
        assertEquals("サンプル商事株式会社", r.company)
    }

    @Test fun enGroupManagerLineIsTitleNotCompany() {
        val r = parse("en", "Sample Trading Co., Ltd.", "Group Manager", "John Smith")
        assertEquals("Group Manager", r.title)
        assertEquals("Sample Trading Co., Ltd.", r.company)
    }

    @Test fun zhGroupPresidentLineIsTitleNotCompany() {
        val r = parse("zh-CN", "示例贸易有限公司", "集团总经理", "王小明")
        assertEquals("集团总经理", r.title)
        assertEquals("示例贸易有限公司", r.company)
    }

    // ---- 正例：词尾补缺 ----
    @Test fun jaTouatsuSuffix() = assertEquals("営業統括", parse("ja", "サンプル商事株式会社", "営業統括", "山田 太郎").title)
    @Test fun jaGishiSuffix() = assertEquals("品質技師", parse("ja", "サンプル商事株式会社", "品質技師", "山田 太郎").title)
    @Test fun jaTantouinSuffix() = assertEquals("営業担当員", parse("ja", "サンプル商事株式会社", "営業担当員", "山田 太郎").title)
    @Test fun jaExpertSuffix() = assertEquals("技術エキスパート", parse("ja", "サンプル商事株式会社", "技術エキスパート", "山田 太郎").title)

    // ---- 反例：保持 ----
    @Test fun jaGroupNameWithoutLegalStaysCompany() {
        val r = parse("ja", "サンプルグループ", "山田 太郎")
        assertEquals("サンプルグループ", r.company)
        assertEquals("", r.title)
    }

    @Test fun jaHoldingsNameStaysCompany() {
        val r = parse("ja", "サンプルホールディングス", "山田 太郎")
        assertEquals("サンプルホールディングス", r.company)
        assertEquals("", r.title)
    }

    @Test fun zhGroupNameStaysCompany() {
        val r = parse("zh-CN", "蜀汉集团", "王小明")
        assertEquals("蜀汉集团", r.company)
        assertEquals("", r.title)
    }

    @Test fun jaTouatsuHonbuStaysDepartment() {
        val r = parse("ja", "サンプル商事株式会社", "営業統括本部", "山田 太郎")
        assertEquals("営業統括本部", r.department)
        assertEquals("", r.title)
    }
}
