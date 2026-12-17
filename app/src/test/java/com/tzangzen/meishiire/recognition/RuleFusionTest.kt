package com.tzangzen.meishiire.recognition

import com.tzangzen.meishiire.OcrResult
import org.junit.Assert.assertEquals
import org.junit.Test

class RuleFusionTest {

    @Test
    fun fax_aiEmptyRulesPresent_usesRules() {
        val local = OcrResult(fax = "")
        val rules = OcrResult(fax = "03-1234-5678")
        assertEquals("03-1234-5678", RuleFusion.fuse(local, rules).fax)
    }

    @Test
    fun fax_aiPresentRulesDifferent_keepsAi() {
        val local = OcrResult(fax = "03-1111-2222")
        val rules = OcrResult(fax = "03-9999-8888")
        assertEquals("03-1111-2222", RuleFusion.fuse(local, rules).fax)
    }

    @Test
    fun phones_mainAndMobileEmptyInAi_filledIndependentlyFromRules() {
        val local = OcrResult(phoneMain = "", phoneMobile = "090-1111-2222")
        val rules = OcrResult(phoneMain = "03-1234-0000", phoneMobile = "090-9999-8888")
        val fusedMain = RuleFusion.fuse(local, rules)
        assertEquals("03-1234-0000", fusedMain.phoneMain)
        assertEquals("090-1111-2222", fusedMain.phoneMobile)

        val local2 = OcrResult(phoneMain = "03-5555-6666", phoneMobile = "")
        val rules2 = OcrResult(phoneMain = "03-7777-8888", phoneMobile = "080-1234-5678")
        val fusedMobile = RuleFusion.fuse(local2, rules2)
        assertEquals("03-5555-6666", fusedMobile.phoneMain)
        assertEquals("080-1234-5678", fusedMobile.phoneMobile)
    }

    @Test
    fun title_aiEmpty_usesRules() {
        val local = OcrResult(title = "")
        val rules = OcrResult(title = "課長")
        assertEquals("課長", RuleFusion.fuse(local, rules).title)
    }

    @Test
    fun title_rulesContainsAi_usesRules() {
        val local = OcrResult(title = "部長")
        val rules = OcrResult(title = "営業部長")
        assertEquals("営業部長", RuleFusion.fuse(local, rules).title)
    }

    @Test
    fun title_aiContainsRulesWithNormalization_usesRulesRaw() {
        val local = OcrResult(title = "（兼）営業部長")
        val rules = OcrResult(title = "営業・部長")
        assertEquals("営業・部長", RuleFusion.fuse(local, rules).title)
    }

    @Test
    fun title_neitherContainsOther_keepsAi() {
        val local = OcrResult(title = "課長")
        val rules = OcrResult(title = "部長")
        assertEquals("課長", RuleFusion.fuse(local, rules).title)
    }

    @Test
    fun department_validPrefixPlusAi_usesRules() {
        val local = OcrResult(company = "株式会社サンプル", department = "第一設計部")
        val rules = OcrResult(department = "三田製作所・第一設計部")
        assertEquals("三田製作所・第一設計部", RuleFusion.fuse(local, rules).department)
    }

    @Test
    fun department_prefixTooShort_keepsAi() {
        val local = OcrResult(company = "株式会社サンプル", department = "技術部")
        val rules = OcrResult(department = "部技術部")
        assertEquals("技術部", RuleFusion.fuse(local, rules).department)
    }

    @Test
    fun department_prefixOverlapsAiDepartment_keepsAi() {
        val local = OcrResult(company = "株式会社サンプル", department = "技術研究所")
        val rules = OcrResult(department = "筑波技術研究所技術研究所")
        assertEquals("技術研究所", RuleFusion.fuse(local, rules).department)
    }

    @Test
    fun department_prefixOverlapsCompany_usesRules() {
        val local = OcrResult(company = "株式会社カネカ大阪工場", department = "管理グループ")
        val rules = OcrResult(department = "大阪工場管理グループ")
        assertEquals("大阪工場管理グループ", RuleFusion.fuse(local, rules).department)
    }

    @Test
    fun department_prefixPartiallyOverlapsAiDepartment_usesRules() {
        val local = OcrResult(company = "株式会社サンプル", department = "製造技術推進部")
        val rules = OcrResult(department = "コンポーネント製造技術センター製造技術推進部")
        assertEquals(
            "コンポーネント製造技術センター製造技術推進部",
            RuleFusion.fuse(local, rules).department
        )
    }

    @Test
    fun department_aiEmpty_usesRules() {
        val local = OcrResult(company = "株式会社サンプル", department = "")
        val rules = OcrResult(department = "営業部")
        assertEquals("営業部", RuleFusion.fuse(local, rules).department)
    }

    @Test
    fun department_guardKw_keepsAiEmpty() {
        val local = OcrResult(company = "株式会社サンプル", department = "")
        val rules = OcrResult(department = "XYZ")
        assertEquals("", RuleFusion.fuse(local, rules).department)
    }

    @Test
    fun department_guardCo_keepsAiEmpty() {
        val local = OcrResult(company = "株式会社サンプル営業部", department = "")
        val rules = OcrResult(department = "営業部")
        assertEquals("", RuleFusion.fuse(local, rules).department)
    }

    @Test
    fun department_guardTi_keepsAiEmpty() {
        val local = OcrResult(company = "株式会社サンプル", title = "営業部長", department = "")
        val rules = OcrResult(department = "営業部")
        assertEquals("", RuleFusion.fuse(local, rules).department)
    }

    @Test
    fun department_guardBal_keepsAiEmpty() {
        val local = OcrResult(company = "株式会社サンプル", department = "")
        val rules = OcrResult(department = "営業部(")
        assertEquals("", RuleFusion.fuse(local, rules).department)
    }

    @Test
    fun department_guardNm_keepsAiEmpty() {
        val local = OcrResult(
            lastName = "阿部",
            firstName = "太郎",
            company = "株式会社サンプル",
            department = ""
        )
        val rules = OcrResult(department = "阿部太郎")
        assertEquals("", RuleFusion.fuse(local, rules).department)
    }

    @Test
    fun department_guardCorp_keepsAiEmpty() {
        val local = OcrResult(company = "株式会社サンプル", department = "")
        val rules = OcrResult(department = "○○有限公司事務所")
        assertEquals("", RuleFusion.fuse(local, rules).department)
    }

    @Test
    fun department_guardBrk_keepsAiEmpty() {
        val local = OcrResult(company = "株式会社サンプル", department = "")
        val rules = OcrResult(department = "[Branch]X部")
        assertEquals("", RuleFusion.fuse(local, rules).department)
    }

    @Test
    fun department_guardConcurrent_keepsAiEmpty() {
        val local = OcrResult(company = "株式会社サンプル", department = "")
        val rules = OcrResult(department = "A部兼B部")
        assertEquals("", RuleFusion.fuse(local, rules).department)
    }

    @Test
    fun department_guardRco_keepsAiEmpty() {
        val local = OcrResult(company = "株式会社サンプル", department = "")
        val rules = OcrResult(company = "サンプル工業株式会社東京支社", department = "東京支社")
        assertEquals("", RuleFusion.fuse(local, rules).department)
    }

    @Test
    fun department_guardRcbare_keepsAiEmpty() {
        val local = OcrResult(company = "株式会社サンプル", department = "")
        val rules = OcrResult(company = "株式会社", department = "営業部")
        assertEquals("", RuleFusion.fuse(local, rules).department)
    }

    @Test
    fun department_guardLcs_keepsAiEmpty() {
        val local = OcrResult(
            company = "株式会社サンプル",
            title = "第一事業推進統括責任者",
            department = ""
        )
        val rules = OcrResult(department = "第一事業推進部")
        assertEquals("", RuleFusion.fuse(local, rules).department)
    }

    @Test
    fun department_guardAnagram_keepsAiEmpty() {
        val local = OcrResult(
            lastName = "Ismail",
            firstName = "Siti Nurhaliza",
            company = "Sample Corp",
            department = ""
        )
        val rules = OcrResult(department = "Siti Nurhaliza Ismail")
        assertEquals("", RuleFusion.fuse(local, rules).department)
    }

    @Test
    fun otherFields_alwaysKeepAi() {
        val sourceLines = mapOf("company" to listOf(0))
        val local = OcrResult(
            lastName = "山田",
            firstName = "太郎",
            lastNameKana = "ヤマダ",
            firstNameKana = "タロウ",
            company = "AI株式会社",
            phoneDirect = "",
            email = "ai@example.com",
            website = "https://ai.example.com",
            address = "東京都千代田区1-1",
            extraNotes = "AI備考",
            sourceLines = sourceLines,
            nameConfidence = "high"
        )
        val rules = OcrResult(
            lastName = "山田太郎",
            firstName = "花子",
            lastNameKana = "サトウ",
            firstNameKana = "ハナコ",
            company = "規則株式会社",
            phoneDirect = "03-9999-0000",
            email = "rules@example.com",
            website = "https://rules.example.com",
            address = "大阪府大阪市2-2",
            extraNotes = "規則備考",
            sourceLines = mapOf("company" to listOf(5)),
            nameConfidence = "low"
        )
        val fused = RuleFusion.fuse(local, rules)
        assertEquals(local, fused)
    }
}
