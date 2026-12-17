package com.tzangzen.meishiire.recognition

import com.tzangzen.meishiire.OcrResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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

    @Test
    fun address_rulesHasBuildingTail_appendsTail() {
        val local = OcrResult(address = "〒532-0003 大阪府大阪市淀川区宮原4-6-18")
        val rules = OcrResult(address = "大阪府大阪市淀川区宮原4-6-18〒532-0003 新大阪和幸ビル 11F")
        assertEquals(
            "〒532-0003 大阪府大阪市淀川区宮原4-6-18 新大阪和幸ビル11F",
            RuleFusion.fuse(local, rules).address
        )
    }

    @Test
    fun address_tailHasCompany_keepsAi() {
        val local = OcrResult(address = "兵庫県明石市大久保町西脇64番地")
        val rules = OcrResult(address = "兵庫県明石市大久保町西脇64番地 〒674-8555 富士通株式会社明石工場内")
        assertEquals("兵庫県明石市大久保町西脇64番地", RuleFusion.fuse(local, rules).address)

        val local2 = OcrResult(address = "東京都千代田区1-1")
        val rules2 = OcrResult(address = "東京都千代田区1-1 サンプル株式会社ビル")
        assertEquals("東京都千代田区1-1", RuleFusion.fuse(local2, rules2).address)
    }

    @Test
    fun address_tailEndsWithDot_keepsAi() {
        val local = OcrResult(address = "東京都港区芝1-1-1")
        val rules = OcrResult(address = "東京都港区芝1-1-1 芝公園ビル.")
        assertEquals("東京都港区芝1-1-1", RuleFusion.fuse(local, rules).address)
    }

    @Test
    fun address_tailHasThreeLetters_keepsAi() {
        val local = OcrResult(address = "東京都港区芝1-1-1")
        val rules = OcrResult(address = "東京都港区芝1-1-1 Shibaビル")
        assertEquals("東京都港区芝1-1-1", RuleFusion.fuse(local, rules).address)
    }

    @Test
    fun address_tailWithoutBuildingKeyword_keepsAi() {
        val local = OcrResult(address = "東京都港区芝1-1-1")
        val rules = OcrResult(address = "東京都港区芝1-1-1 201号室")
        assertEquals("東京都港区芝1-1-1", RuleFusion.fuse(local, rules).address)
    }

    @Test
    fun address_rulesNotPrefixedByLocal_keepsAi() {
        val local = OcrResult(address = "東京都港区芝1-1-1")
        val rules = OcrResult(address = "東京都渋谷区道玄坂1-1-1 渋谷ビル")
        assertEquals("東京都港区芝1-1-1", RuleFusion.fuse(local, rules).address)
    }

    @Test
    fun address_rulesSameAsLocal_keepsAi() {
        val local = OcrResult(address = "〒105-0014 東京都港区芝1-1-1 芝ビル")
        val rules = OcrResult(address = "東京都港区芝1-1-1 〒105-0014 芝ビル")
        assertEquals("〒105-0014 東京都港区芝1-1-1 芝ビル", RuleFusion.fuse(local, rules).address)
    }

    @Test
    fun address_localEmpty_usesRules() {
        val local = OcrResult(address = "")
        val rules = OcrResult(address = "東京都港区芝1-1-1 芝ビル")
        assertEquals("東京都港区芝1-1-1 芝ビル", RuleFusion.fuse(local, rules).address)
    }

    @Test
    fun address_tailTooLong_keepsAi() {
        val local = OcrResult(address = "東京都港区芝1-1-1")
        val rules = OcrResult(address = "東京都港区芝1-1-1 新大阪ステーションフロントセンターアネックスビル11階")
        assertEquals("東京都港区芝1-1-1", RuleFusion.fuse(local, rules).address)
    }

    @Test
    fun address_rulesMissingPrefecturePrefix_appendsTailAndRespectsGuards() {
        val appended = RuleFusion.fuse(
            OcrResult(address = "〒541-0053 大阪府大阪市中央区本町1-4-8"),
            OcrResult(address = "大阪市中央区本町1-4-8 〒541-0053 エスリードビル本町")
        ).address
        assertTrue(appended.endsWith(" エスリードビル本町"))

        assertEquals(
            "大阪府大阪市中央区本町1-4-8",
            RuleFusion.fuse(
                OcrResult(address = "大阪府大阪市中央区本町1-4-8"),
                OcrResult(address = "大阪市中央区本町1-4-9エスリードビル")
            ).address
        )

        assertEquals(
            "〒541-0053 大阪府大阪市中央区本町1-4-8",
            RuleFusion.fuse(
                OcrResult(address = "〒541-0053 大阪府大阪市中央区本町1-4-8"),
                OcrResult(address = "大阪市中央区本町1-4-8 〒541-0053 株式会社エスリードビル")
            ).address
        )
    }

    @Test
    fun department_tidyDept_foldsTailRepeatAndStripsHeadTitle() {
        assertEquals(
            "技術営業部",
            RuleFusion.fuse(OcrResult(department = "技術営業部営業部"), OcrResult()).department
        )
        assertEquals(
            "先端技術センター技術開発室",
            RuleFusion.fuse(
                OcrResult(department = "技術理事先端技術センター技術開発室"),
                OcrResult()
            ).department
        )
        assertEquals(
            "営業部",
            RuleFusion.fuse(OcrResult(department = "営業部"), OcrResult()).department
        )
        assertEquals(
            "総務部人事課",
            RuleFusion.fuse(OcrResult(department = "総務部人事課"), OcrResult()).department
        )
        assertEquals(
            "部長室",
            RuleFusion.fuse(OcrResult(department = "部長室"), OcrResult()).department
        )
        assertEquals(
            "人事グループ",
            RuleFusion.fuse(OcrResult(department = "人事グループ"), OcrResult()).department
        )
    }

    @Test
    fun department_tidyDept_stripsTailTitle() {
        assertEquals(
            "技術統括本部設計第2部",
            RuleFusion.fuse(
                OcrResult(department = "技術統括本部設計第2部グループ長兼本社営業部"),
                OcrResult()
            ).department
        )
        assertEquals(
            "ロボティクス生産本部生産技術第一部",
            RuleFusion.fuse(
                OcrResult(department = "ロボティクス生産本部生産技術第一部副部長施工技術課長兼務"),
                OcrResult()
            ).department
        )
        assertEquals(
            "営業部",
            RuleFusion.fuse(OcrResult(department = "営業部"), OcrResult()).department
        )
        assertEquals(
            "技術部",
            RuleFusion.fuse(OcrResult(department = "技術部"), OcrResult()).department
        )
        assertEquals(
            "開発センター",
            RuleFusion.fuse(OcrResult(department = "開発センター"), OcrResult()).department
        )
        assertEquals(
            "総務部人事課",
            RuleFusion.fuse(OcrResult(department = "総務部人事課"), OcrResult()).department
        )
        assertEquals(
            "第一技術室",
            RuleFusion.fuse(OcrResult(department = "第一技術室"), OcrResult()).department
        )
        assertEquals(
            "部長室",
            RuleFusion.fuse(OcrResult(department = "部長室"), OcrResult()).department
        )
        assertEquals(
            "人事部課長",
            RuleFusion.fuse(OcrResult(department = "人事部課長"), OcrResult()).department
        )
    }

    @Test
    fun department_tidyDept_stripsTailTitleAcrossNewline() {
        assertEquals(
            "技術統括本部設計第2部",
            RuleFusion.fuse(
                OcrResult(department = "技術統括本部設計第2部\nグループ長兼本社営業部"),
                OcrResult()
            ).department
        )
    }

    @Test
    fun department_tidyDept_stripsTailTitleWithWhitespace() {
        assertEquals(
            "ロボティクス生産本部生産技術第一部",
            RuleFusion.fuse(
                OcrResult(department = "ロボティクス生産本部生産技術第一部 副部長施工技術課長兼務"),
                OcrResult()
            ).department
        )
    }

    @Test
    fun address_stripAddrOrgTail_stripsOnlyDigitPrecededTail() {
        assertEquals(
            "1040032東京都中央区八丁堀4-13-4",
            RuleFusion.fuse(
                OcrResult(address = "1040032東京都中央区八丁堀4-13-4秦野工場"),
                OcrResult()
            ).address
        )
        assertEquals(
            "1030014東京都中央区日本橋蛎殻町1-38-4",
            RuleFusion.fuse(
                OcrResult(address = "1030014東京都中央区日本橋蛎殻町1-38-4本社"),
                OcrResult()
            ).address
        )
        assertEquals(
            "6748555兵庫県明石市大久保町西脇64番地富士通株式会社明石工場内",
            RuleFusion.fuse(
                OcrResult(address = "6748555兵庫県明石市大久保町西脇64番地富士通株式会社明石工場内"),
                OcrResult()
            ).address
        )
        assertEquals(
            "東京都港区芝1-1-1ビル",
            RuleFusion.fuse(
                OcrResult(address = "東京都港区芝1-1-1ビル"),
                OcrResult()
            ).address
        )
        assertEquals(
            "東京都中央区八丁堀4-13-4",
            RuleFusion.fuse(
                OcrResult(address = "東京都中央区八丁堀4-13-4 秦野工場"),
                OcrResult()
            ).address
        )
        assertEquals(
            "東京都中央区日本橋蛎殻町1-38-4",
            RuleFusion.fuse(
                OcrResult(address = "東京都中央区日本橋蛎殻町1-38-4 本 社"),
                OcrResult()
            ).address
        )
        assertEquals(
            "",
            RuleFusion.fuse(
                OcrResult(address = ""),
                OcrResult()
            ).address
        )
    }

    @Test
    fun voicingFix_handakutenToDakuten_usesRulesForSupportedFieldsOnly() {
        assertEquals(
            "AE技術本部パワトレ技術部",
            RuleFusion.fuse(
                OcrResult(department = "AE技術本部バワトレ技術部"),
                OcrResult(department = "AE技術本部パワトレ技術部")
            ).department
        )
        assertEquals(
            "部長パワトレ開発室",
            RuleFusion.fuse(
                OcrResult(department = "部長バワトレ開発室"),
                OcrResult(department = "部長パワトレ開発室")
            ).department
        )
        assertEquals(
            "コーポレート株式会社",
            RuleFusion.fuse(
                OcrResult(company = "コーボレート株式会社"),
                OcrResult(company = "コーポレート株式会社")
            ).company
        )
        assertEquals(
            "サポート部長",
            RuleFusion.fuse(
                OcrResult(title = "サボート部長"),
                OcrResult(title = "サポート部長")
            ).title
        )
        assertEquals(
            "東京都サポートビル",
            RuleFusion.fuse(
                OcrResult(address = "東京都サボートビル"),
                OcrResult(address = "東京都サポートビル")
            ).address
        )
        assertEquals(
            "バパ",
            RuleFusion.fuse(
                OcrResult(lastNameKana = "バパ"),
                OcrResult(lastNameKana = "パパ")
            ).lastNameKana
        )
    }

    @Test
    fun voicingFix_nonMatchingCases_keepFused() {
        assertEquals(
            "プロジェクト推進室",
            RuleFusion.fuse(
                OcrResult(department = "プロジェクト推進室"),
                OcrResult(department = "ブロジェグト推進室")
            ).department
        )
        assertEquals(
            "プロジェクト推進室",
            RuleFusion.fuse(
                OcrResult(department = "部長プロジェクト推進室"),
                OcrResult(department = "部長ブロジェグト推進室")
            ).department
        )
        assertEquals(
            "バワトレ部",
            RuleFusion.fuse(
                OcrResult(department = "バワトレ部"),
                OcrResult(department = "パワトレ技術部")
            ).department
        )
        assertEquals(
            "技術営業部",
            RuleFusion.fuse(
                OcrResult(department = "技術営業部営業部"),
                OcrResult(department = "技術営業部営業部")
            ).department
        )
        assertEquals(
            "バワ事推進室",
            RuleFusion.fuse(
                OcrResult(department = "バワ事推進室"),
                OcrResult(department = "パワ集推進室")
            ).department
        )
        assertEquals(
            "",
            RuleFusion.fuse(
                OcrResult(department = ""),
                OcrResult(department = "")
            ).department
        )
    }

    private fun preferRuleTitle(local: String, rules: String): Boolean {
        val method = RuleFusion::class.java.getDeclaredMethod(
            "preferRuleTitle",
            String::class.java,
            String::class.java
        )
        method.isAccessible = true
        return method.invoke(RuleFusion, local, rules) as Boolean
    }

    @Test
    fun title_preferRuleTitle_cases() {
        assertTrue(preferRuleTitle("執行役員CI技術本部長", "執行役員事業統括本部CI事業統括兼CI技術本部長"))
        assertTrue(preferRuleTitle("SENIOR DEPUTY MANAGER", "上席主任チーム統括"))
        assertTrue(preferRuleTitle("技術士(上下水道部門)\n測量士", "副査"))
        assertFalse(preferRuleTitle("取締役経理・総務部長", "取締役総務部長"))
        assertFalse(preferRuleTitle("AssistantManager課長", "機械設計部課長"))
        assertFalse(preferRuleTitle("部長", "部長"))
        assertFalse(preferRuleTitle("課長", ""))
        assertFalse(preferRuleTitle("技術士", "技術士"))
    }

    @Test
    fun title_englishOnlyLocal_usesRulesInFuse() {
        val local = OcrResult(title = "SENIOR DEPUTY MANAGER")
        val rules = OcrResult(title = "上席主任チーム統括")
        assertEquals("上席主任チーム統括", RuleFusion.fuse(local, rules).title)
    }

    @Test
    fun email_fillBlankCases() {
        assertEquals(
            "rules@example.com",
            RuleFusion.fuse(OcrResult(email = ""), OcrResult(email = "rules@example.com")).email
        )
        assertEquals(
            "ai@example.com",
            RuleFusion.fuse(
                OcrResult(email = "ai@example.com"),
                OcrResult(email = "rules@example.com")
            ).email
        )
        assertEquals(
            "",
            RuleFusion.fuse(OcrResult(email = ""), OcrResult(email = "")).email
        )
    }

    @Test
    fun website_fillBlankCases() {
        assertEquals(
            "https://rules.example.com",
            RuleFusion.fuse(
                OcrResult(website = ""),
                OcrResult(website = "https://rules.example.com")
            ).website
        )
        assertEquals(
            "https://ai.example.com",
            RuleFusion.fuse(
                OcrResult(website = "https://ai.example.com"),
                OcrResult(website = "https://rules.example.com")
            ).website
        )
        assertEquals(
            "",
            RuleFusion.fuse(OcrResult(website = ""), OcrResult(website = "")).website
        )
    }

    @Test
    fun address_fillBlankCases() {
        assertEquals(
            "東京都港区芝1-1-1",
            RuleFusion.fuse(
                OcrResult(address = "東京都港区芝1-1-1"),
                OcrResult(address = "大阪府大阪市2-2-2")
            ).address
        )
        assertEquals(
            "",
            RuleFusion.fuse(OcrResult(address = ""), OcrResult(address = "")).address
        )
    }

    @Test
    fun name_fillBlankCases() {
        val filled = RuleFusion.fuse(
            OcrResult(lastName = "", firstName = "", nameConfidence = "low"),
            OcrResult(
                lastName = "山田",
                firstName = "太郎",
                lastNameKana = "ヤマダ",
                firstNameKana = "タロウ",
                nameConfidence = "high"
            )
        )
        assertEquals("山田", filled.lastName)
        assertEquals("太郎", filled.firstName)
        assertEquals("ヤマダ", filled.lastNameKana)
        assertEquals("タロウ", filled.firstNameKana)
        assertEquals("low", filled.nameConfidence)

        val partial = RuleFusion.fuse(
            OcrResult(lastName = "佐藤", firstName = ""),
            OcrResult(
                lastName = "山田",
                firstName = "太郎",
                lastNameKana = "ヤマダ",
                firstNameKana = "タロウ"
            )
        )
        assertEquals("佐藤", partial.lastName)
        assertEquals("", partial.firstName)
        assertEquals("", partial.lastNameKana)
        assertEquals("", partial.firstNameKana)

        val kept = RuleFusion.fuse(
            OcrResult(lastName = "佐藤", firstName = "花子"),
            OcrResult(lastName = "山田", firstName = "太郎")
        )
        assertEquals("佐藤", kept.lastName)
        assertEquals("花子", kept.firstName)

        val empty = RuleFusion.fuse(OcrResult(), OcrResult())
        assertEquals("", empty.lastName)
        assertEquals("", empty.firstName)
    }

    @Test
    fun address_stripJpPrefBeforeCn_cases() {
        assertEquals(
            "广东省广州市花都区新华街",
            RuleFusion.fuse(OcrResult(address = "群馬県广东省广州市花都区新华街"), OcrResult()).address
        )
        assertEquals(
            "福建省泉州市丰泽区",
            RuleFusion.fuse(OcrResult(address = "秋田県福建省泉州市丰泽区"), OcrResult()).address
        )
        assertEquals(
            "广东省广州市花都区新华街",
            RuleFusion.fuse(OcrResult(address = "  群馬県广东省广州市花都区新华街"), OcrResult()).address
        )
        assertEquals(
            "神奈川県横浜市西区",
            RuleFusion.fuse(OcrResult(address = "神奈川県横浜市西区"), OcrResult()).address
        )
        assertEquals(
            "1500043東京都渋谷区道玄坂1-12-5",
            RuleFusion.fuse(OcrResult(address = "1500043東京都渋谷区道玄坂1-12-5"), OcrResult()).address
        )
        assertEquals(
            "广东省深圳市",
            RuleFusion.fuse(OcrResult(address = "广东省深圳市"), OcrResult()).address
        )
        assertEquals(
            "  广东省深圳市",
            RuleFusion.fuse(OcrResult(address = "  广东省深圳市"), OcrResult()).address
        )
        assertEquals(
            "",
            RuleFusion.fuse(OcrResult(address = ""), OcrResult()).address
        )
        assertEquals(
            "广东省深圳市福田区深南大道4003号三辉大厦15层",
            RuleFusion.fuse(
                OcrResult(address = "大阪府广东省深圳市福田区深南大道4003号三辉大厦15层"),
                OcrResult()
            ).address
        )
        assertEquals(
            "吉林省吉林市船营区解放大路58号",
            RuleFusion.fuse(
                OcrResult(address = "東京都吉林省吉林市船营区解放大路58号"),
                OcrResult()
            ).address
        )
        assertEquals(
            "上海市浦东新区张江高科技园区祖冲之路887弄71号3楼",
            RuleFusion.fuse(
                OcrResult(address = "山口県上海市浦东新区张江高科技园区祖冲之路887弄71号3楼"),
                OcrResult()
            ).address
        )
        assertEquals(
            "新北市汐止區新台五路一段97號13樓",
            RuleFusion.fuse(
                OcrResult(address = "宮崎県新北市汐止區新台五路一段97號13樓"),
                OcrResult()
            ).address
        )
        assertEquals(
            "235 桃園市桃園區中正路1200號8樓",
            RuleFusion.fuse(
                OcrResult(address = "235 愛知県桃園市桃園區中正路1200號8樓"),
                OcrResult()
            ).address
        )
        assertEquals(
            "臺中市西屯區臺灣大道四段1000號",
            RuleFusion.fuse(
                OcrResult(address = "兵庫県臺中市西屯區臺灣大道四段1000號"),
                OcrResult()
            ).address
        )
        assertEquals(
            "PC. 235 桃園市桃園區中正路1200號8樓",
            RuleFusion.fuse(
                OcrResult(address = "PC. 235 愛知県桃園市桃園區中正路1200號8樓"),
                OcrResult()
            ).address
        )
        assertEquals(
            "愛知県豊田市小坂本町1-9 豊田小坂ビル2階",
            RuleFusion.fuse(
                OcrResult(address = "愛知県豊田市小坂本町1-9 豊田小坂ビル2階"),
                OcrResult()
            ).address
        )
        assertEquals(
            "東京都千代田区丸の内1-1-1",
            RuleFusion.fuse(
                OcrResult(address = "東京都千代田区丸の内1-1-1"),
                OcrResult()
            ).address
        )
        assertEquals(
            "兵庫県神戸市中央区筒井町2-1-1",
            RuleFusion.fuse(
                OcrResult(address = "兵庫県神戸市中央区筒井町2-1-1"),
                OcrResult()
            ).address
        )
        assertEquals(
            "東京都府中市新町1-1-1樓",
            RuleFusion.fuse(
                OcrResult(address = "東京都府中市新町1-1-1樓"),
                OcrResult()
            ).address
        )
        assertEquals(
            "東京都新宿区西新宿1-1-1の樓",
            RuleFusion.fuse(
                OcrResult(address = "東京都新宿区西新宿1-1-1の樓"),
                OcrResult()
            ).address
        )
    }

    @Test
    fun fixKanaVoicing_companyAndAddressCases() {
        assertEquals(
            "新宿パークタワー31F",
            RuleFusion.fuse(OcrResult(address = "新宿バークタワー31F"), OcrResult()).address
        )
        assertEquals(
            "サンプラザ8F",
            RuleFusion.fuse(OcrResult(address = "サンブラザ8F"), OcrResult()).address
        )
        assertEquals(
            "パシフィックコンサルタンツ株式会社",
            RuleFusion.fuse(
                OcrResult(company = "バシフィックコンサルタンツ株式会社"),
                OcrResult()
            ).company
        )
        assertEquals(
            "パークタワー",
            RuleFusion.fuse(OcrResult(address = "パークタワー"), OcrResult()).address
        )
        assertEquals(
            "ブラザー工業株式会社",
            RuleFusion.fuse(OcrResult(company = "ブラザー工業株式会社"), OcrResult()).company
        )
        assertEquals("", RuleFusion.fuse(OcrResult(company = ""), OcrResult()).company)
        assertEquals("", RuleFusion.fuse(OcrResult(address = ""), OcrResult()).address)
        assertEquals(
            "バーク部",
            RuleFusion.fuse(OcrResult(department = "バーク部"), OcrResult()).department
        )
    }

    @Test
    fun department_extendDeptByShortRuleTail_cases() {
        assertEquals(
            "関西事業部開発",
            RuleFusion.fuse(
                OcrResult(department = "関西事業部"),
                OcrResult(department = "関西事業部開発")
            ).department
        )
        assertEquals(
            "技術事業部モデリング室CAD2",
            RuleFusion.fuse(
                OcrResult(department = "技術事業部モデリング室"),
                OcrResult(department = "技術事業部モデリング室CAD2")
            ).department
        )
        // PD8T 取代 PD5T 的封顶 4 字
        assertEquals(
            "開発本部開発第4部",
            RuleFusion.fuse(
                OcrResult(department = "開発本部"),
                OcrResult(department = "開発本部開発第4部")
            ).department
        )
        // PD8T 取代 PD5T 的封顶 4 字
        assertEquals(
            "土木営業本部(官庁担当)",
            RuleFusion.fuse(
                OcrResult(department = "土木営業本部"),
                OcrResult(department = "土木営業本部(官庁担当)")
            ).department
        )
        assertEquals(
            "",
            RuleFusion.fuse(
                OcrResult(department = ""),
                OcrResult(department = "XYZ")
            ).department
        )
        assertEquals(
            "関西事業部",
            RuleFusion.fuse(
                OcrResult(department = "関西事業部"),
                OcrResult(department = "関西事業部")
            ).department
        )
        assertEquals(
            "関西営業部",
            RuleFusion.fuse(
                OcrResult(department = "関西営業部"),
                OcrResult(department = "関東営業部開発")
            ).department
        )
    }

    @Test
    fun department_dropDeptTitleTail_cases() {
        assertEquals(
            "AE事業本部パワートレイン技術部第一技術室",
            RuleFusion.fuse(
                OcrResult(department = "AE事業本部パワートレイン技術部第一技術室第三技術課長兼第二技術室"),
                OcrResult(department = "AE事業本部パワートレイン技術部第一技術室")
            ).department
        )
        assertEquals(
            "土木事業本部",
            RuleFusion.fuse(
                OcrResult(department = "土木事業本部営業第1部長(官庁営業統括)"),
                OcrResult(department = "土木事業本部")
            ).department
        )
        assertEquals(
            "土木事業部",
            RuleFusion.fuse(
                OcrResult(department = "土木事業部主幹一級土木施工管理技士"),
                OcrResult(department = "土木事業部")
            ).department
        )
        assertEquals(
            "事業企画部営業統括部",
            RuleFusion.fuse(
                OcrResult(department = "事業企画部営業統括部"),
                OcrResult(department = "事業企画部")
            ).department
        )
        assertEquals(
            "関西事業部主幹",
            RuleFusion.fuse(
                OcrResult(department = "関西事業部主幹"),
                OcrResult(department = "関東事業部")
            ).department
        )
        assertEquals(
            "技術開発部主幹",
            RuleFusion.fuse(
                OcrResult(department = "技術開発部主幹"),
                OcrResult(department = "")
            ).department
        )
        assertEquals(
            "土木事業本部",
            RuleFusion.fuse(
                OcrResult(department = "土木事業本部 営業第1部長"),
                OcrResult(department = " 土木事業本部 ")
            ).department
        )
    }

    @Test
    fun department_dropDeptTitleTail_slashAndCnTitleCases() {
        // 用规则：规则部门 ≥3 字且尾巴以 / 开头或含指定职务词
        assertEquals(
            "西北大区售后服务部",
            RuleFusion.fuse(
                OcrResult(department = "西北大区售后服务部产品经理"),
                OcrResult(department = "西北大区售后服务部")
            ).department
        )
        assertEquals(
            "設計部CreativeTeam",
            RuleFusion.fuse(
                OcrResult(department = "設計部CreativeTeam/合夥人"),
                OcrResult(department = "設計部CreativeTeam")
            ).department
        )
        assertEquals(
            "行政部",
            RuleFusion.fuse(
                OcrResult(department = "行政部创办人董事经理注册建筑师"),
                OcrResult(department = "行政部")
            ).department
        )
        assertEquals(
            "董事会办公室",
            RuleFusion.fuse(
                OcrResult(department = "董事会办公室/处长"),
                OcrResult(department = "董事会办公室")
            ).department
        )

        // 不动：相同、规则为空、不以规则开头、尾巴无职务词、规则部门 <3 字
        assertEquals(
            "西北大区售后服务部",
            RuleFusion.fuse(
                OcrResult(department = "西北大区售后服务部"),
                OcrResult(department = "西北大区售后服务部")
            ).department
        )
        assertEquals(
            "西北大区售后服务部产品经理",
            RuleFusion.fuse(
                OcrResult(department = "西北大区售后服务部产品经理"),
                OcrResult(department = "")
            ).department
        )
        assertEquals(
            "华东大区售后服务部产品经理",
            RuleFusion.fuse(
                OcrResult(department = "华东大区售后服务部产品经理"),
                OcrResult(department = "西北大区售后服务部")
            ).department
        )
        assertEquals(
            "営業部第一課",
            RuleFusion.fuse(
                OcrResult(department = "営業部第一課"),
                OcrResult(department = "営業部")
            ).department
        )
        assertEquals(
            "IT/マネージャー",
            RuleFusion.fuse(
                OcrResult(department = "IT/マネージャー"),
                OcrResult(department = "IT")
            ).department
        )
    }

    @Test
    fun department_stripOwnTitleFromDept_cases() {
        assertEquals(
            "人材紹介事業部関西統括部関西RA部関西EMCグループ",
            RuleFusion.fuse(
                OcrResult(
                    department = "人材紹介事業部関西統括部関西RA部関西EMCグループリクルーティングアドバイザー",
                    title = "リクルーティングアドバイザー"
                ),
                OcrResult()
            ).department
        )
        assertEquals(
            "人材紹介事業部関西統括部関西RA部関西EMCグループリクルーティングアドバイザー",
            RuleFusion.fuse(
                OcrResult(
                    department = "人材紹介事業部関西統括部関西RA部関西EMCグループリクルーティングアドバイザー",
                    title = ""
                ),
                OcrResult()
            ).department
        )
        assertEquals(
            "関西支社支配人",
            RuleFusion.fuse(
                OcrResult(department = "関西支社支配人", title = "支配人"),
                OcrResult()
            ).department
        )
        assertEquals(
            "営業部",
            RuleFusion.fuse(
                OcrResult(department = "営業部", title = "部長"),
                OcrResult()
            ).department
        )
        assertEquals(
            "営業部アドバイザー",
            RuleFusion.fuse(
                OcrResult(department = "営業部アドバイザー", title = "アドバイザー"),
                OcrResult()
            ).department
        )
        assertEquals(
            "技術統括本部統括",
            RuleFusion.fuse(
                OcrResult(department = "技術統括本部統括", title = "技術統括本部統括"),
                OcrResult()
            ).department
        )
        assertEquals(
            "関西統括部営業担当",
            RuleFusion.fuse(
                OcrResult(department = "関西統括部営業担当", title = "営業企画"),
                OcrResult()
            ).department
        )
        assertEquals(
            "人材紹介事業部関西統括部",
            RuleFusion.fuse(
                OcrResult(
                    department = "人材紹介事業部関西統括部リクルーティングアドバイザー",
                    title = "アドバイザー"
                ),
                OcrResult(title = "リクルーティングアドバイザー")
            ).department
        )
    }

    @Test
    fun department_extendDeptByCleanLongRuleTail_cases() {
        assertEquals(
            "タイヤ技術本部総務グループ",
            RuleFusion.fuse(
                OcrResult(department = "タイヤ技術本部"),
                OcrResult(department = "タイヤ技術本部総務グループ")
            ).department
        )
        assertEquals(
            "VICT技術本部第三技術部",
            RuleFusion.fuse(
                OcrResult(department = "VICT技術本部"),
                OcrResult(department = "VICT技術本部第三技術部")
            ).department
        )
        assertEquals(
            "車両開発本部車両性能開発部機能開発室人間工学Gr",
            RuleFusion.fuse(
                OcrResult(department = "車両開発本部車両性能開発部機能開発室"),
                OcrResult(department = "車両開発本部車両性能開発部機能開発室人間工学Gr")
            ).department
        )
        assertEquals(
            "神戸事業所AD&ADAS技術2部第1技術室",
            RuleFusion.fuse(
                OcrResult(department = "神戸事業所"),
                OcrResult(department = "神戸事業所AD&ADAS技術2部第1技術室")
            ).department
        )
        assertEquals(
            "総務部人材開発課",
            RuleFusion.fuse(
                OcrResult(department = "総務部人材開発課"),
                OcrResult(department = "総務部人材開発課東京準備室")
            ).department
        )
        assertEquals(
            "第2技術部",
            RuleFusion.fuse(
                OcrResult(department = "第2技術部"),
                OcrResult(department = "第2技術部人夢・技術グループ")
            ).department
        )
        assertEquals(
            "開発本部",
            RuleFusion.fuse(
                OcrResult(department = "開発本部"),
                OcrResult(department = "開発本部開発営業部長")
            ).department
        )
        assertEquals(
            "開発本部",
            RuleFusion.fuse(
                OcrResult(department = "開発本部"),
                OcrResult(department = "開発本部営業部長室")
            ).department
        )
        assertEquals(
            "開発本部",
            RuleFusion.fuse(
                OcrResult(department = "開発本部"),
                OcrResult(department = "開発本部営業担当部")
            ).department
        )
        assertEquals(
            "開発本部",
            RuleFusion.fuse(
                OcrResult(department = "開発本部"),
                OcrResult(department = "開発本部本社研究所")
            ).department
        )
        assertEquals(
            "開発本部",
            RuleFusion.fuse(
                OcrResult(department = "開発本部"),
                OcrResult(department = "開発本部本社営業部")
            ).department
        )
        assertEquals(
            "開発本部",
            RuleFusion.fuse(
                OcrResult(department = "開発本部"),
                OcrResult(department = "開発本部www.u-dsk.co.jp事業部")
            ).department
        )
        assertEquals(
            "開発本部",
            RuleFusion.fuse(
                OcrResult(department = "開発本部"),
                OcrResult(department = "開発本部sample.jp営業部")
            ).department
        )
        assertEquals(
            "開発本部",
            RuleFusion.fuse(
                OcrResult(department = "開発本部"),
                OcrResult(department = "開発本部第123開発部")
            ).department
        )
        assertEquals(
            "技術開発部",
            RuleFusion.fuse(
                OcrResult(department = "技術開発部"),
                OcrResult(department = "技術開発部技術開発課")
            ).department
        )
        assertEquals(
            "神戸事業所",
            RuleFusion.fuse(
                OcrResult(department = "神戸事業所"),
                OcrResult(department = "神戸事業所一二三四五六七八九十一二三四五六七八九十部")
            ).department
        )
    }

    @Test
    fun address_preferRuleAddrWhenAiGarbage_cases() {
        assertEquals(
            "5500002大阪府大阪市西区江戸堀2-1-1江戸堀センタービル",
            RuleFusion.fuse(
                OcrResult(address = "5S0.0002"),
                OcrResult(address = "5500002大阪府大阪市西区江戸堀2-1-1江戸堀センタービル")
            ).address
        )
        assertEquals(
            "1010021東京都千代田区外神田6-10-12KENTビル",
            RuleFusion.fuse(
                OcrResult(address = "I01-0021"),
                OcrResult(address = "1010021東京都千代田区外神田6-10-12KENTビル")
            ).address
        )
        assertEquals(
            "東京都千代田区外神田6-10-12",
            RuleFusion.fuse(
                OcrResult(address = "東京都千代田区外神田6-10-12"),
                OcrResult(address = "1010021東京都千代田区外神田6-10-12KENTビル")
            ).address
        )
        assertEquals(
            "5S0.0002",
            RuleFusion.fuse(
                OcrResult(address = "5S0.0002"),
                OcrResult(address = "KIBC Bldg.S-5F, 5-5-2, Minatojima Minami-machi, Chuo-ku, Kobe")
            ).address
        )
        assertEquals(
            "5S0.0002",
            RuleFusion.fuse(
                OcrResult(address = "5S0.0002"),
                OcrResult(address = "")
            ).address
        )
        assertEquals(
            "〒369-1412 埼玉県秩父市大宮字上町13-6",
            RuleFusion.fuse(
                OcrResult(address = "〒770-0841 徳島県研究所"),
                OcrResult(address = "〒369-1412 埼玉県秩父市大宮字上町13-6")
            ).address
        )
        assertEquals(
            "〒105-0003 東京都港区西新橋1-1-1",
            RuleFusion.fuse(
                OcrResult(address = "〒105-0003 東京都本社所在地"),
                OcrResult(address = "〒105-0003 東京都港区西新橋1-1-1")
            ).address
        )
        assertEquals(
            "〒105-0003 東京都港区西新橋2-2-2",
            RuleFusion.fuse(
                OcrResult(address = "〒105-0003 東京都港区西新橋2-2-2"),
                OcrResult(address = "〒105-0003 東京都港区西新橋1-1-1")
            ).address
        )
        assertEquals(
            "〒105-0003 東京都本社所在地",
            RuleFusion.fuse(
                OcrResult(address = "〒105-0003 東京都本社所在地"),
                OcrResult(address = "〒105-0003 東京都港区西新橋")
            ).address
        )
    }

    @Test
    fun address_extendAddrByRuleInsideTail_cases() {
        val siteFused = RuleFusion.fuse(
            OcrResult(address = "〒525-0055 滋賀県草津市野路町3023番地"),
            OcrResult(address = "〒525-0055 滋賀県草津市野路町3023番地 ニプロ・ライフサイエンスサイト内")
        ).address
        assertTrue(siteFused.contains("ニプロ・ライフサイエンスサイト内"))

        val floorFused = RuleFusion.fuse(
            OcrResult(address = "〒171-0051 東京都豊島区長崎1-28-23"),
            OcrResult(address = "東京都豊島区長崎1-28-23 〒171-0051 MUSE西池袋5階")
        ).address
        assertTrue(floorFused.contains("MUSE西池袋5階"))

        assertEquals(
            "〒674-8555 兵庫県明石市大久保町西脇64番地",
            RuleFusion.fuse(
                OcrResult(address = "〒674-8555 兵庫県明石市大久保町西脇64番地"),
                OcrResult(address = "兵庫県明石市大久保町西脇64番地 〒674-8555 富士通株式会社 明石工場内")
            ).address
        )

        assertEquals(
            "〒650-0047 兵庫県神戸市中央区港島南町5-5-2",
            RuleFusion.fuse(
                OcrResult(address = "〒650-0047 兵庫県神戸市中央区港島南町5-5-2"),
                OcrResult(address = "兵庫県神戸市中央区港島南町5-5-2,,JAPAN本社神戸市中央区港島南町5-5-2KIBCビル")
            ).address
        )
    }

    @Test
    fun address_stripAddrTrailJunk_cases() {
        assertEquals(
            "東京都品川区東五反田2-17-1 オーバルコート大崎マークウエスト",
            RuleFusion.fuse(
                OcrResult(address = "東京都品川区東五反田2-17-1 オーバルコート大崎マークウエスト 〒41-8639"),
                OcrResult()
            ).address
        )
        assertEquals(
            "東京都品川区東五反田2-17-1 オーバルコート大崎マークウエスト",
            RuleFusion.fuse(
                OcrResult(address = "東京都品川区東五反田2-17-1 オーバルコート大崎マークウエスト 41-8639"),
                OcrResult()
            ).address
        )
        assertEquals(
            "千葉県山武郡横芝光町篠本根切5-1",
            RuleFusion.fuse(
                OcrResult(address = "千葉県山武郡横芝光町篠本根切5-1ogamat.co.jp"),
                OcrResult()
            ).address
        )
        assertEquals(
            "千葉県山武郡横芝光町篠本根切5-1",
            RuleFusion.fuse(
                OcrResult(address = "千葉県山武郡横芝光町篠本根切5-1 ogamat.co.jp"),
                OcrResult()
            ).address
        )
        assertEquals(
            "東京都品川区東五反田2-17-1",
            RuleFusion.fuse(
                OcrResult(address = "東京都品川区東五反田2-17-1 〒41-8639 ogamat.co.jp"),
                OcrResult()
            ).address
        )
        assertEquals(
            "〒141-8639 東京都品川区東五反田2-17-1",
            RuleFusion.fuse(
                OcrResult(address = "〒141-8639 東京都品川区東五反田2-17-1"),
                OcrResult()
            ).address
        )
        assertEquals(
            "東京都千代田区丸の内3-4-1 Tokyo",
            RuleFusion.fuse(
                OcrResult(address = "東京都千代田区丸の内3-4-1 Tokyo"),
                OcrResult()
            ).address
        )
        assertEquals(
            "1-2-3 Foo Bar Bldg. foo.com",
            RuleFusion.fuse(
                OcrResult(address = "1-2-3 Foo Bar Bldg. foo.com"),
                OcrResult()
            ).address
        )
        assertEquals(
            "千葉 41-8639",
            RuleFusion.fuse(
                OcrResult(address = "千葉 41-8639"),
                OcrResult()
            ).address
        )
        assertEquals(
            "〒471-0034 愛知県豊田市小坂本町1-9 豊田小坂ビル2階",
            RuleFusion.fuse(
                OcrResult(address = "〒471-0034 愛知県豊田市小坂本町1-9 豊田小坂ビル2階 1-9 Kosakahoncho, Toyota, Aichi"),
                OcrResult()
            ).address
        )
        assertEquals(
            "〒780-0841 高知県高知市帯屋町パークサイドタワー9F",
            RuleFusion.fuse(
                OcrResult(address = "〒780-0841 高知県高知市帯屋町パークサイドタワー9F 4-1-37 Honmachi, Kochi"),
                OcrResult()
            ).address
        )
        assertEquals(
            "東京都千代田区丸の内1-1-1 ThinkPark Tower",
            RuleFusion.fuse(
                OcrResult(address = "東京都千代田区丸の内1-1-1 ThinkPark Tower"),
                OcrResult()
            ).address
        )
        assertEquals(
            "東京都千代田区丸の内1-1-1 TODA BUILDING",
            RuleFusion.fuse(
                OcrResult(address = "東京都千代田区丸の内1-1-1 TODA BUILDING"),
                OcrResult()
            ).address
        )
        assertEquals(
            "東京都渋谷区1, Tokyo, Japan",
            RuleFusion.fuse(
                OcrResult(address = "東京都渋谷区1, Tokyo, Japan"),
                OcrResult()
            ).address
        )
    }

    @Test
    fun address_stripAddrTrailTransitAndEnter_cases() {
        assertEquals(
            "東京都渋谷区代々木1-30-12",
            RuleFusion.fuse(
                OcrResult(address = "東京都渋谷区代々木1-30-12 地下鉄東西線「大手町」駅C2出コまり徒歩3分"),
                OcrResult()
            ).address
        )
        assertEquals(
            "東京都豊島区南池袋2-27-12 池袋南ビル6階",
            RuleFusion.fuse(
                OcrResult(address = "東京都豊島区南池袋2-27-12 池袋南ビル6階 JR京都駅鳥丸中央口より徒歩5分"),
                OcrResult()
            ).address
        )
        assertEquals(
            "Suite 725 Houston, TX 77056",
            RuleFusion.fuse(
                OcrResult(address = "Suite 725 Houston, TX 77056 (Enter on 3rd Ave.)"),
                OcrResult()
            ).address
        )
        assertEquals(
            "Suite 725 Houston, TX 77056",
            RuleFusion.fuse(
                OcrResult(address = "Suite 725 Houston, TX 77056 (Entrance on 3rd Ave.)"),
                OcrResult()
            ).address
        )
        assertEquals(
            "東京都渋谷区渋谷1-16-14 渋谷地下鉄ビル内",
            RuleFusion.fuse(
                OcrResult(address = "東京都渋谷区渋谷1-16-14 渋谷地下鉄ビル内"),
                OcrResult()
            ).address
        )
        assertEquals(
            "東京都渋谷区渋谷1-16-14 (渋谷地下鉄ビル内)",
            RuleFusion.fuse(
                OcrResult(address = "東京都渋谷区渋谷1-16-14 (渋谷地下鉄ビル内)"),
                OcrResult()
            ).address
        )
    }

    @Test
    fun address_stripAddrTrailOffice_cases() {
        assertEquals(
            "〒101-0024 東京都千代田区神田和泉町 1番地(神田和泉町ビル)",
            RuleFusion.fuse(
                OcrResult(address = "〒101-0024 東京都千代田区神田和泉町 1番地(神田和泉町ビル), 京都本社:"),
                OcrResult()
            ).address
        )
        assertEquals(
            "〒105-0012 東京都港区芝大門1-7-7(浜松町Kビル)",
            RuleFusion.fuse(
                OcrResult(address = "〒105-0012 東京都港区芝大門1-7-7(浜松町Kビル) 千葉工場"),
                OcrResult()
            ).address
        )
        assertEquals(
            "東京都港区芝大門1-7-7 浜松町ビル 千葉工場",
            RuleFusion.fuse(
                OcrResult(address = "東京都港区芝大門1-7-7 浜松町ビル 千葉工場"),
                OcrResult()
            ).address
        )
        assertEquals(
            "東京都港区芝大門1-7-7(浜松町Kビル)",
            RuleFusion.fuse(
                OcrResult(address = "東京都港区芝大門1-7-7(浜松町Kビル)"),
                OcrResult()
            ).address
        )
        assertEquals(
            "〒101-0024 東京都千代田区神田和泉町 1番地（神田和泉町ビル）",
            RuleFusion.fuse(
                OcrResult(address = "〒101-0024 東京都千代田区神田和泉町 1番地（神田和泉町ビル），大阪支店："),
                OcrResult()
            ).address
        )
        assertEquals(
            "東), 京都本社",
            RuleFusion.fuse(
                OcrResult(address = "東), 京都本社"),
                OcrResult()
            ).address
        )
    }

    @Test
    fun splitKatakanaDeptTitle_cases() {
        val managerFused = RuleFusion.fuse(
            OcrResult(department = "", title = "コーポレートアカウントマネージャー"),
            OcrResult()
        )
        assertEquals("コーポレートアカウント", managerFused.department)
        assertEquals("マネージャー", managerFused.title)

        val directorFused = RuleFusion.fuse(
            OcrResult(department = "", title = "リージョナルセールス ディレクター"),
            OcrResult()
        )
        assertEquals("リージョナルセールス", directorFused.department)
        assertEquals("ディレクター", directorFused.title)

        val nonEmptyDept = RuleFusion.fuse(
            OcrResult(department = "営業部", title = "コーポレートアカウントマネージャー"),
            OcrResult()
        )
        assertEquals("営業部", nonEmptyDept.department)
        assertEquals("コーポレートアカウントマネージャー", nonEmptyDept.title)

        val shortKana = RuleFusion.fuse(
            OcrResult(department = "", title = "プロダクトマネージャー"),
            OcrResult()
        )
        assertEquals("", shortKana.department)
        assertEquals("プロダクトマネージャー", shortKana.title)

        val englishTitle = RuleFusion.fuse(
            OcrResult(department = "", title = "Manager"),
            OcrResult()
        )
        assertEquals("", englishTitle.department)
        assertEquals("Manager", englishTitle.title)

        val kanjiTitle = RuleFusion.fuse(
            OcrResult(department = "", title = "営業マネージャー"),
            OcrResult()
        )
        assertEquals("", kanjiTitle.department)
        assertEquals("営業マネージャー", kanjiTitle.title)
    }

    @Test
    fun address_stripLeadingCnZip_cases() {
        assertEquals(
            "新北市中和區景平路 508巷3弄10號2樓",
            RuleFusion.fuse(OcrResult(address = "235新北市中和區景平路 508巷3弄10號2樓"), OcrResult()).address
        )
        assertEquals(
            "高雄市左營區博愛二路 777號",
            RuleFusion.fuse(OcrResult(address = "郵遞區號813 高雄市左營區博愛二路 777號"), OcrResult()).address
        )
        assertEquals(
            "上海市长宁区仙霞路317号",
            RuleFusion.fuse(OcrResult(address = "200336 上海市长宁区仙霞路317号"), OcrResult()).address
        )
        assertEquals(
            "台北市中山區南京東路3段287巷8弄5號3樓之2",
            RuleFusion.fuse(OcrResult(address = "10491 台北市中山區南京東路3段287巷8弄5號3樓之2"), OcrResult()).address
        )
        assertEquals(
            "北京市海淀区",
            RuleFusion.fuse(OcrResult(address = "  邮编：100080 北京市海淀区"), OcrResult()).address
        )
        assertEquals(
            "觀塘區開源道",
            RuleFusion.fuse(OcrResult(address = "100 觀塘區開源道"), OcrResult()).address
        )
        assertEquals(
            "〒100-0005 東京都千代田区丸の内1-1-1",
            RuleFusion.fuse(OcrResult(address = "〒100-0005 東京都千代田区丸の内1-1-1"), OcrResult()).address
        )
        assertEquals(
            "東京都新宿区西新宿2-8-1",
            RuleFusion.fuse(OcrResult(address = "東京都新宿区西新宿2-8-1"), OcrResult()).address
        )
        assertEquals(
            "1-2-3 北京市海淀区",
            RuleFusion.fuse(OcrResult(address = "1-2-3 北京市海淀区"), OcrResult()).address
        )
        assertEquals(
            "Suite 725 Houston, TX 77056",
            RuleFusion.fuse(OcrResult(address = "Suite 725 Houston, TX 77056"), OcrResult()).address
        )
    }

    @Test
    fun address_stripLeadingLabeledCnZip_cases() {
        assertEquals(
            "桃園市平鎮區工業一路12號 平鎮工業區",
            RuleFusion.fuse(
                OcrResult(address = "郵遞區號324桃園市平鎮區工業一路12號 平鎮工業區"),
                OcrResult()
            ).address
        )
        assertEquals(
            "重庆市渝北区黄山大道中段64号",
            RuleFusion.fuse(
                OcrResult(address = "山口県邮政编码:401121 重庆市渝北区黄山大道中段64号"),
                OcrResult()
            ).address
        )
        assertEquals(
            "上海市浦东新区世纪大道1600号",
            RuleFusion.fuse(
                OcrResult(address = "P.C. 200122 上海市浦东新区世纪大道1600号"),
                OcrResult()
            ).address
        )
        assertEquals(
            "河南省安阳市文峰区中华路35号",
            RuleFusion.fuse(
                OcrResult(address = "邮政编码:455000河南省安阳市文峰区中华路35号"),
                OcrResult()
            ).address
        )
        assertEquals(
            "深圳市南山区科技园",
            RuleFusion.fuse(
                OcrResult(address = "S518057深圳市南山区科技园"),
                OcrResult()
            ).address
        )
        assertEquals(
            "〒150-0001 東京都渋谷区渋谷1-1-1",
            RuleFusion.fuse(
                OcrResult(address = "〒150-0001 東京都渋谷区渋谷1-1-1"),
                OcrResult()
            ).address
        )
        assertEquals(
            "P.C. 200122 Shanghai, China",
            RuleFusion.fuse(
                OcrResult(address = "P.C. 200122 Shanghai, China"),
                OcrResult()
            ).address
        )
    }

    @Test
    fun address_fixAddrKatakanaConfusion_cases() {
        assertEquals(
            "東京都渋谷区東2-23-3 タゴシンビル6F",
            RuleFusion.fuse(OcrResult(address = "東京都渋谷区東2-23-3 タゴシンセル6F"), OcrResult()).address
        )
        assertEquals(
            "東京都渋谷区東2-23-3 タゴシンビル",
            RuleFusion.fuse(OcrResult(address = "東京都渋谷区東2-23-3 タゴシンセル"), OcrResult()).address
        )
        assertEquals(
            "東京都港区虎ノ門1-17-1 虎ノ門ヒルズビジネスタワー",
            RuleFusion.fuse(
                OcrResult(address = "東京都港区虎ノ門1-17-1 虎ノ門ヒルズピジネスタワー"),
                OcrResult()
            ).address
        )
        assertEquals(
            "大阪府大阪市北区梅田1-1 サンプルビル 3F",
            RuleFusion.fuse(OcrResult(address = "大阪府大阪市北区梅田1-1 サンプルピル 3F"), OcrResult()).address
        )
        assertEquals(
            "ABCビル",
            RuleFusion.fuse(OcrResult(address = "ABCビノレ"), OcrResult()).address
        )
        assertEquals(
            "セルフ通り2-1",
            RuleFusion.fuse(OcrResult(address = "セルフ通り2-1"), OcrResult()).address
        )
        assertEquals(
            "東京都千代田区セル町1-1",
            RuleFusion.fuse(OcrResult(address = "東京都千代田区セル町1-1"), OcrResult()).address
        )
        assertEquals(
            "東京都港区芝1-1-1 タゴシンセルタワー",
            RuleFusion.fuse(OcrResult(address = "東京都港区芝1-1-1 タゴシンセルタワー"), OcrResult()).address
        )
        assertEquals(
            "大阪府大阪市北区梅田1-1 ABCピル 3F",
            RuleFusion.fuse(OcrResult(address = "大阪府大阪市北区梅田1-1 ABCピル 3F"), OcrResult()).address
        )
        assertEquals(
            "東京都新宿区西新宿2-8-1",
            RuleFusion.fuse(OcrResult(address = "東京都新宿区西新宿2-8-1"), OcrResult()).address
        )
    }

    @Test
    fun address_fixAddrChomeConfusion_cases() {
        assertEquals(
            "大阪府大阪市淀川区西宮原1丁目5-10 ミタビル",
            RuleFusion.fuse(
                OcrResult(address = "大阪府大阪市淀川区西宮原ー丁目5-10 ミタビル"),
                OcrResult()
            ).address
        )
        assertEquals(
            "神奈川県伊勢原市伊勢原2丁目7-1",
            RuleFusion.fuse(
                OcrResult(address = "神奈川県伊勢原市伊勢原2丁日7-1"),
                OcrResult()
            ).address
        )
        assertEquals(
            "神奈川県横須賀市大滝町2丁目6番",
            RuleFusion.fuse(
                OcrResult(address = "神奈川県横須賀市大滝町2丁日6番"),
                OcrResult()
            ).address
        )
        assertEquals(
            "横浜市西区高島二丁目16-1",
            RuleFusion.fuse(
                OcrResult(address = "横浜市西区高島二丁日16-1"),
                OcrResult()
            ).address
        )
        assertEquals(
            "東京都渋谷区神宮前丁目1-2",
            RuleFusion.fuse(
                OcrResult(address = "東京都渋谷区神宮前丁日1-2"),
                OcrResult()
            ).address
        )
        assertEquals(
            "東京都千代田区丸の内1丁目1-1",
            RuleFusion.fuse(
                OcrResult(address = "東京都千代田区丸の内1丁目1-1"),
                OcrResult()
            ).address
        )
        assertEquals(
            "札幌市中央区北四条西12丁目1番28号",
            RuleFusion.fuse(
                OcrResult(address = "札幌市中央区北四条西12丁目1番28号"),
                OcrResult()
            ).address
        )
        assertEquals(
            "ミタビルー階",
            RuleFusion.fuse(
                OcrResult(address = "ミタビルー階"),
                OcrResult()
            ).address
        )
        assertEquals(
            "日本橋1-1-1",
            RuleFusion.fuse(
                OcrResult(address = "日本橋1-1-1"),
                OcrResult()
            ).address
        )
    }

    @Test
    fun address_fixAddrPlaceNameConfusion_cases() {
        assertEquals(
            "野区美3丁目17-2",
            RuleFusion.fuse(OcrResult(address = "野区美3T目17-2"), OcrResult()).address
        )
        assertEquals(
            "神戸市兵庫区御所通1-2-28",
            RuleFusion.fuse(OcrResult(address = "神戸市兵車区御所通1-2-28"), OcrResult()).address
        )
        assertEquals(
            "尼崎市塚口本町8-1-1",
            RuleFusion.fuse(OcrResult(address = "尼崎市塚二本町8-1-1"), OcrResult()).address
        )
        assertEquals(
            "尼崎市塚口本町8-1-1",
            RuleFusion.fuse(OcrResult(address = "尼崎市塚「1本町8-1-1"), OcrResult()).address
        )
        assertEquals(
            "尼崎市塚口本町8-1-1",
            RuleFusion.fuse(OcrResult(address = "尼崎市塚「本町8-1-1"), OcrResult()).address
        )
        assertEquals(
            "池田市桃園2-1-1",
            RuleFusion.fuse(OcrResult(address = "池田市桃画2-1-1"), OcrResult()).address
        )
        assertEquals(
            "兵庫県明石市大久保町",
            RuleFusion.fuse(OcrResult(address = "兵庫県明有市大久保町"), OcrResult()).address
        )
        assertEquals(
            "滋賀県蒲生郡竜王町",
            RuleFusion.fuse(OcrResult(address = "滋賀県浦生郡竜王町"), OcrResult()).address
        )
        assertEquals(
            "奈良県橿原市新堂町",
            RuleFusion.fuse(OcrResult(address = "奈良県機原市新堂町"), OcrResult()).address
        )
        assertEquals(
            "京都市下京区烏丸通七条",
            RuleFusion.fuse(OcrResult(address = "京都市下京区鳥丸通七条"), OcrResult()).address
        )
        assertEquals(
            "桃園市桃園區中正路",
            RuleFusion.fuse(OcrResult(address = "桃園市桃園區中正路"), OcrResult()).address
        )
        assertEquals(
            "東京都千代田区丸の内1-1-1",
            RuleFusion.fuse(OcrResult(address = "東京都千代田区丸の内1-1-1"), OcrResult()).address
        )
        assertEquals(
            "ABT目",
            RuleFusion.fuse(OcrResult(address = "ABT目"), OcrResult()).address
        )
        assertEquals(
            "桃画町1-1",
            RuleFusion.fuse(OcrResult(address = "桃画町1-1"), OcrResult()).address
        )
        assertEquals(
            "東京都港区西新橋2-34-7 第一三須ビル3階",
            RuleFusion.fuse(OcrResult(address = "東京都港区西新橋2-34-7 第一三須紀ル3階"), OcrResult()).address
        )
        assertEquals(
            "大阪府大阪市浪速区敷津東1-2-47 クボタ第二ビル6F",
            RuleFusion.fuse(OcrResult(address = "大阪府大阪市浪速区敷津東1-2-47 クボタ第ニビル6F"), OcrResult()).address
        )
        assertEquals(
            "兵庫県神戸市兵庫区御所通1-2-28",
            RuleFusion.fuse(OcrResult(address = "兵庫県神戸市兵庫区御所通通1-2-28"), OcrResult()).address
        )
        assertEquals(
            "大阪府大阪市西区江戸堀2-1-1江戸堀センタービル",
            RuleFusion.fuse(OcrResult(address = "大阪府大阪市西区江戸揃2-1-1江戸揃センタービル"), OcrResult()).address
        )
        assertEquals(
            "東京都江東区豊洲5-6-15 NBF豊洲ガーデン",
            RuleFusion.fuse(OcrResult(address = "東京都江東区雲洲5-6-15 NBF雲洲ガーデン"), OcrResult()).address
        )
        assertEquals(
            "第二ビル",
            RuleFusion.fuse(OcrResult(address = "第二ビル"), OcrResult()).address
        )
        assertEquals(
            "紀伊國屋ビル",
            RuleFusion.fuse(OcrResult(address = "紀伊國屋ビル"), OcrResult()).address
        )
        assertEquals(
            "通り",
            RuleFusion.fuse(OcrResult(address = "通り"), OcrResult()).address
        )
        assertEquals(
            "通町",
            RuleFusion.fuse(OcrResult(address = "通町"), OcrResult()).address
        )
    }

    @Test
    fun address_fixAddrPlaceNameConfusion_doubleMachi_cases() {
        assertEquals(
            "新千里西町1-2-2",
            RuleFusion.fuse(OcrResult(address = "新千里西町町1-2-2"), OcrResult()).address
        )
        assertEquals(
            "ニュー本町ビル",
            RuleFusion.fuse(OcrResult(address = "ニュー本町町ビル"), OcrResult()).address
        )
    }

    @Test
    fun department_dropDeptTailDuplicatingTitle_cases() {
        assertEquals(
            "AE技術本部",
            RuleFusion.fuse(
                OcrResult(department = "AE技術本部PFソフト開発部", title = "PFソフト開発部長"),
                OcrResult(department = "AE技術本部")
            ).department
        )
        assertEquals(
            "東日本営業本部",
            RuleFusion.fuse(
                OcrResult(department = "東日本営業本部営業部", title = "営業部長"),
                OcrResult(department = "東日本営業本部")
            ).department
        )
        assertEquals(
            "生産本部生産技術部生技開発グループ",
            RuleFusion.fuse(
                OcrResult(
                    department = "生産本部生産技術部生技開発グループ組立開発チーム",
                    title = "組立開発チームリーダ兼グローバル生産企画"
                ),
                OcrResult(department = "生産本部生産技術部生技開発グループ")
            ).department
        )
        assertEquals(
            "AE技術 本部",
            RuleFusion.fuse(
                OcrResult(department = "AE技術本部 PFソフト開発部", title = "PFソフト 開発部長"),
                OcrResult(department = "AE技術 本部")
            ).department
        )
        assertEquals(
            "技術本部機械設計部",
            RuleFusion.fuse(
                OcrResult(department = "技術本部機械設計部", title = "課長"),
                OcrResult(department = "技術本部")
            ).department
        )
        assertEquals(
            "営業部",
            RuleFusion.fuse(
                OcrResult(department = "営業部", title = "部長"),
                OcrResult(department = "営業部")
            ).department
        )
        assertEquals(
            "AE技術本部PFソフト開発部",
            RuleFusion.fuse(
                OcrResult(department = "AE技術本部PFソフト開発部", title = "PFソフト開発部長"),
                OcrResult(department = "")
            ).department
        )
        assertEquals(
            "営業本部企画",
            RuleFusion.fuse(
                OcrResult(department = "営業本部企画", title = "企画部長"),
                OcrResult(department = "営業本部")
            ).department
        )
    }

    private fun preferRuleNameOverAi(fusedName: String, ruleName: String): String {
        val method = RuleFusion::class.java.getDeclaredMethod(
            "preferRuleNameOverAi",
            String::class.java,
            String::class.java
        )
        method.isAccessible = true
        return method.invoke(RuleFusion, fusedName, ruleName) as String
    }

    @Test
    fun name_preferRuleNameOverAi_cases() {
        // 漏字
        assertEquals("藤堂敏幸", preferRuleNameOverAi("藤敏幸", "藤堂敏幸"))
        assertEquals("松井貴志", preferRuleNameOverAi("松井", "松井貴志"))
        assertEquals("北川尚作", preferRuleNameOverAi("川尚作", "北川尚作"))
        assertEquals("藤堂 敏幸", preferRuleNameOverAi("藤 敏幸", "藤堂 敏幸"))

        // 漏字守卫不动
        assertEquals("浦山和也", preferRuleNameOverAi("浦山和也", "浦山和和也"))
        assertEquals("坂東伸浩", preferRuleNameOverAi("坂東伸浩", "坂東伸浩告"))
        assertEquals("岩口大樹", preferRuleNameOverAi("岩口大樹", "課長岩口大樹"))
        assertEquals("山田", preferRuleNameOverAi("山田", "山田"))
        assertEquals("Yamada", preferRuleNameOverAi("Yamada", "YamadaTaro"))
        assertEquals("山田", preferRuleNameOverAi("山田", "山田A"))

        // 颠倒（2-6 字）
        assertEquals("清家利通", preferRuleNameOverAi("利通清家", "清家利通"))
        assertEquals("韓帥", preferRuleNameOverAi("帥韓", "韓帥"))

        // 读音尾
        assertEquals("岩村昌則", preferRuleNameOverAi("岩村昌則のり", "岩村昌則"))
        assertEquals("乾裕いぬい", preferRuleNameOverAi("乾裕いぬい", "乾裕"))
        assertEquals("山本はるか", preferRuleNameOverAi("山本はるか", "山本"))
    }

    @Test
    fun name_preferRuleNameOverAi_inFuse() {
        val dropped = RuleFusion.fuse(
            OcrResult(lastName = "藤", firstName = "敏幸"),
            OcrResult(lastName = "藤堂", firstName = "敏幸")
        )
        assertEquals("藤堂", dropped.lastName)
        assertEquals("敏幸", dropped.firstName)

        val swapped = RuleFusion.fuse(
            OcrResult(lastName = "利通", firstName = "清家"),
            OcrResult(lastName = "清家", firstName = "利通")
        )
        assertEquals("清家", swapped.lastName)
        assertEquals("利通", swapped.firstName)

        val swappedTwo = RuleFusion.fuse(
            OcrResult(lastName = "帥", firstName = "韓"),
            OcrResult(lastName = "韓", firstName = "帥")
        )
        assertEquals("韓", swappedTwo.lastName)
        assertEquals("帥", swappedTwo.firstName)

        val kanaTail = RuleFusion.fuse(
            OcrResult(lastName = "岩村", firstName = "昌則のり"),
            OcrResult(lastName = "岩村", firstName = "昌則")
        )
        assertEquals("岩村", kanaTail.lastName)
        assertEquals("昌則", kanaTail.firstName)

        val shortKanaTailKept = RuleFusion.fuse(
            OcrResult(lastName = "乾", firstName = "裕いぬい"),
            OcrResult(lastName = "乾", firstName = "裕")
        )
        assertEquals("乾", shortKanaTailKept.lastName)
        assertEquals("裕いぬい", shortKanaTailKept.firstName)
    }

    @Test
    fun name_preferRuleNameOverAi_titleRomanAndLatin_cases() {
        // 取规则：职称尾、拼音/罗马字尾、纯拉丁名回退中日文规则名
        assertEquals("茂木彰", preferRuleNameOverAi("茂木彰社長", "茂木彰"))
        assertEquals("張肇基", preferRuleNameOverAi("張肇基合夥人", "張肇基"))
        assertEquals("梁采璇", preferRuleNameOverAi("梁采璇Tsai-Hsuan", "梁采璇"))
        assertEquals("紀建宏", preferRuleNameOverAi("紀建宏CHIChien-Hung", "紀建宏"))
        assertEquals("史大卫", preferRuleNameOverAi("SMITHDavid", "史大卫"))
        assertEquals("布雅各", preferRuleNameOverAi("BrownJacob", "布雅各"))

        val latinInFuse = RuleFusion.fuse(
            OcrResult(lastName = "SMITH", firstName = "David"),
            OcrResult(lastName = "史", firstName = "大卫")
        )
        assertEquals("史", latinInFuse.lastName)
        assertEquals("大卫", latinInFuse.firstName)

        val titleTailInFuse = RuleFusion.fuse(
            OcrResult(lastName = "茂木", firstName = "彰社長"),
            OcrResult(lastName = "茂木", firstName = "彰")
        )
        assertEquals("茂木", titleTailInFuse.lastName)
        assertEquals("彰", titleTailInFuse.firstName)

        // 不动场景
        assertEquals("茂木彰", preferRuleNameOverAi("茂木彰", ""))
        assertEquals("YamadaTaro", preferRuleNameOverAi("YamadaTaro", "Yamada太郎"))
        assertEquals("SMITHDavid", preferRuleNameOverAi("SMITHDavid", "史A卫"))
        assertEquals("林陸", preferRuleNameOverAi("林陸", "林睦"))
        assertEquals("山田太郎部", preferRuleNameOverAi("山田太郎部", "山田太郎"))
    }

    @Test
    fun name_preferRuleNameOverAi_titleTailSuffix_cases() {
        // 返回规则：2-4 汉字规则姓名 + 2-8 汉字且以指定职称尾结尾的尾巴
        assertEquals("邹伟", preferRuleNameOverAi("邹伟科长", "邹伟"))
        assertEquals("郭明德", preferRuleNameOverAi("郭明德业务拓展经理", "郭明德"))
        assertEquals("森紗希", preferRuleNameOverAi("森紗希講師", "森紗希"))

        val fusedTitleTail = RuleFusion.fuse(
            OcrResult(lastName = "郭", firstName = "明德业务拓展经理"),
            OcrResult(lastName = "郭", firstName = "明德")
        )
        assertEquals("郭", fusedTitleTail.lastName)
        assertEquals("明德", fusedTitleTail.firstName)

        // 不动：尾巴不以指定词结尾、相同、规则为空
        assertEquals("山本昌也", preferRuleNameOverAi("山本昌也", "山本"))
        assertEquals("室井雄一郎", preferRuleNameOverAi("室井雄一郎", "室井"))
        assertEquals("邹伟", preferRuleNameOverAi("邹伟", "邹伟"))
        assertEquals("邹伟科长", preferRuleNameOverAi("邹伟科长", ""))
    }

    @Test
    fun name_preferRuleNameOverAi_latinHeadWord_cases() {
        // 返回规则：规则拉丁姓名比融合拉丁姓名多出首词
        assertEquals("TeoLakshmi", preferRuleNameOverAi("Lakshmi", "TeoLakshmi"))
        assertEquals("KohJiaHao", preferRuleNameOverAi("JiaHao", "KohJiaHao"))
        assertEquals("WiremuLachlan", preferRuleNameOverAi("Lachlan", "WiremuLachlan"))

        val fusedHead = RuleFusion.fuse(
            OcrResult(firstName = "Lakshmi"),
            OcrResult(lastName = "Teo", firstName = "Lakshmi")
        )
        assertEquals("Teo", fusedHead.lastName)
        assertEquals("Lakshmi", fusedHead.firstName)

        // 不动：R=F、F 含非拉丁字符、R 比 F 只长 1 字、R 为空
        assertEquals("Lakshmi", preferRuleNameOverAi("Lakshmi", "Lakshmi"))
        assertEquals("Lakshmi田中", preferRuleNameOverAi("Lakshmi田中", "TeoLakshmi田中"))
        assertEquals("Lakshmi", preferRuleNameOverAi("Lakshmi", "ALakshmi"))
        assertEquals("Lakshmi", preferRuleNameOverAi("Lakshmi", ""))
    }

    @Test
    fun company_preferRuleCompanyOverLatinAi_cases() {
        assertEquals(
            "フィブイントラロジスティクス株式会社",
            RuleFusion.fuse(
                OcrResult(company = "FivesIntralogisticsK.K."),
                OcrResult(company = "フィブイントラロジスティクス株式会社")
            ).company
        )
        assertEquals(
            "IMV株式会社",
            RuleFusion.fuse(
                OcrResult(company = "IMVCORPORATION"),
                OcrResult(company = "IMV株式会社")
            ).company
        )
        assertEquals(
            "サンプル 有限会社",
            RuleFusion.fuse(
                OcrResult(company = "Sample Inc."),
                OcrResult(company = "サンプル 有限会社")
            ).company
        )
        assertEquals(
            "合同会社テスト",
            RuleFusion.fuse(
                OcrResult(company = "Test LLC"),
                OcrResult(company = "合同会社テスト")
            ).company
        )

        // 不动场景
        assertEquals(
            "Toyota Motor Corporation",
            RuleFusion.fuse(
                OcrResult(company = "Toyota Motor Corporation"),
                OcrResult(company = "")
            ).company
        )
        assertEquals(
            "ABC Co.,Ltd.",
            RuleFusion.fuse(
                OcrResult(company = "ABC Co.,Ltd."),
                OcrResult(company = "ABC Co.,Ltd.")
            ).company
        )
        assertEquals(
            "日本電気株式会社",
            RuleFusion.fuse(
                OcrResult(company = "日本電気株式会社"),
                OcrResult(company = "NEC株式会社")
            ).company
        )
        assertEquals(
            "ファイブズ",
            RuleFusion.fuse(
                OcrResult(company = "ファイブズ"),
                OcrResult(company = "フィブイントラロジスティクス株式会社")
            ).company
        )
        assertEquals(
            "Fives",
            RuleFusion.fuse(
                OcrResult(company = "Fives"),
                OcrResult(company = "Fives Inc.")
            ).company
        )
        assertEquals(
            "Example Corp.",
            RuleFusion.fuse(
                OcrResult(company = "Example Corp."),
                OcrResult(company = "あいうえおかきくけこさしすせそたちつてとなにぬねのはひふ株式会社")
            ).company
        )
        assertEquals(
            "Fives",
            RuleFusion.fuse(
                OcrResult(company = "Fives"),
                OcrResult(company = "フィブイントラロジスティクス")
            ).company
        )
        assertEquals(
            "12345",
            RuleFusion.fuse(
                OcrResult(company = "12345"),
                OcrResult(company = "サンプル株式会社")
            ).company
        )
    }

    @Test
    fun company_dropCompanyTailAfterRule_cases() {
        assertEquals(
            "NTN株式会社",
            RuleFusion.fuse(
                OcrResult(company = "NTN株式会社電動ジュール商品事業部"),
                OcrResult(company = "NTN株式会社")
            ).company
        )
        assertEquals(
            "和歌山県",
            RuleFusion.fuse(
                OcrResult(company = "和歌山県農林水産部農業生産局"),
                OcrResult(company = "和歌山県")
            ).company
        )
        assertEquals(
            "倉敷市",
            RuleFusion.fuse(
                OcrResult(company = "倉敷市環境リサイクル局"),
                OcrResult(company = "倉敷市")
            ).company
        )
        assertEquals(
            "札幌市",
            RuleFusion.fuse(
                OcrResult(company = "札幌市建設局土木部道路設備課"),
                OcrResult(company = "札幌市")
            ).company
        )
        assertEquals(
            "防衛省",
            RuleFusion.fuse(
                OcrResult(company = "防衛省航空幕僚監部"),
                OcrResult(company = "防衛省")
            ).company
        )
        assertEquals(
            "社会医療法人愛仁会",
            RuleFusion.fuse(
                OcrResult(company = "社会医療法人愛仁会総合健康センター"),
                OcrResult(company = "社会医療法人愛仁会")
            ).company
        )

        // 不动场景
        assertEquals(
            "株式会社アルファシビルエンジニアリング",
            RuleFusion.fuse(
                OcrResult(company = "株式会社アルファシビルエンジニアリング"),
                OcrResult(company = "株式会社")
            ).company
        )
        assertEquals(
            "大阪市立大学",
            RuleFusion.fuse(
                OcrResult(company = "大阪市立大学"),
                OcrResult(company = "大阪市")
            ).company
        )
        assertEquals(
            "倉敷市役所",
            RuleFusion.fuse(
                OcrResult(company = "倉敷市役所"),
                OcrResult(company = "倉敷市")
            ).company
        )
        assertEquals(
            "NTN株式会社",
            RuleFusion.fuse(
                OcrResult(company = "NTN株式会社"),
                OcrResult(company = "NTN株式会社")
            ).company
        )
        assertEquals(
            "NTN株式会社X",
            RuleFusion.fuse(
                OcrResult(company = "NTN株式会社X"),
                OcrResult(company = "NTN株式会社")
            ).company
        )
        assertEquals(
            "NTN株式会社事業部",
            RuleFusion.fuse(
                OcrResult(company = "NTN株式会社事業部"),
                OcrResult(company = "")
            ).company
        )
        assertEquals(
            "防衛省庁舎管理部",
            RuleFusion.fuse(
                OcrResult(company = "防衛省庁舎管理部"),
                OcrResult(company = "防衛省")
            ).company
        )
        assertEquals(
            "倉敷市議会事務局",
            RuleFusion.fuse(
                OcrResult(company = "倉敷市議会事務局"),
                OcrResult(company = "倉敷市")
            ).company
        )
        assertEquals(
            "倉敷市民病院",
            RuleFusion.fuse(
                OcrResult(company = "倉敷市民病院"),
                OcrResult(company = "倉敷市")
            ).company
        )
        assertEquals(
            "NTN株式会社あいうえおかきくけこさしすせそたちつてとな",
            RuleFusion.fuse(
                OcrResult(company = "NTN株式会社あいうえおかきくけこさしすせそたちつてとな"),
                OcrResult(company = "NTN株式会社")
            ).company
        )
    }

    @Test
    fun department_dropCompanyPrefixFromDept_cases() {
        assertEquals(
            "高雄分行企金部",
            RuleFusion.fuse(
                OcrResult(
                    company = "明德國際法律事務所",
                    department = "明德國際法律事務所高雄分行企金部"
                ),
                OcrResult()
            ).department
        )
        assertEquals(
            "プロジェクト推進室",
            RuleFusion.fuse(
                OcrResult(department = "新宿西部協同組合プロジェクト推進室"),
                OcrResult()
            ).department
        )
        assertEquals(
            "CustomerService",
            RuleFusion.fuse(
                OcrResult(
                    company = "ChangiMedicalCentre",
                    department = "ChangiMedicalCentreCustomerService"
                ),
                OcrResult()
            ).department
        )
        assertEquals(
            "財務部",
            RuleFusion.fuse(
                OcrResult(department = "永安會計師事務所財務部"),
                OcrResult()
            ).department
        )
        assertEquals(
            "HumanResources",
            RuleFusion.fuse(
                OcrResult(
                    company = "TamarSoftwareLtd",
                    department = "TamarSoftwareLtdHumanResources"
                ),
                OcrResult()
            ).department
        )
        assertEquals(
            "高雄分行企金部",
            RuleFusion.fuse(
                OcrResult(department = "明德國際法律事務所高雄分行企金部"),
                OcrResult(company = "明德國際法律事務所")
            ).department
        )

        // 不动场景
        assertEquals(
            "札幌市建設局土木部道路設備課",
            RuleFusion.fuse(
                OcrResult(
                    company = "札幌市",
                    department = "札幌市建設局土木部道路設備課"
                ),
                OcrResult()
            ).department
        )
        assertEquals(
            "農林水産部農業生産局経営支援課農地活用班",
            RuleFusion.fuse(
                OcrResult(
                    company = "農林水産部",
                    department = "農林水産部農業生産局経営支援課農地活用班"
                ),
                OcrResult()
            ).department
        )
        assertEquals(
            "営業部",
            RuleFusion.fuse(
                OcrResult(
                    company = "サンプル株式会社",
                    department = "営業部"
                ),
                OcrResult()
            ).department
        )
    }

    @Test
    fun title_stripDegreeSuffix_cases() {
        assertEquals(
            "President",
            RuleFusion.fuse(OcrResult(title = "PresidentPh.D."), OcrResult()).title
        )
        assertEquals(
            "ManagingDirector&Representative",
            RuleFusion.fuse(
                OcrResult(title = "ManagingDirector&RepresentativePh.D."),
                OcrResult()
            ).title
        )
        assertEquals(
            "院长",
            RuleFusion.fuse(OcrResult(title = "院长博士"), OcrResult()).title
        )
        assertEquals(
            "顧問",
            RuleFusion.fuse(OcrResult(title = "顧問博士"), OcrResult()).title
        )
        assertEquals(
            "DeputyGeneralManager",
            RuleFusion.fuse(OcrResult(title = "Ph.D.DeputyGeneralManager"), OcrResult()).title
        )

        // 不动场景
        assertEquals(
            "課長農学博士",
            RuleFusion.fuse(OcrResult(title = "課長農学博士"), OcrResult()).title
        )
        assertEquals(
            "博士",
            RuleFusion.fuse(OcrResult(title = "博士"), OcrResult()).title
        )
        assertEquals(
            "Ph.D.",
            RuleFusion.fuse(OcrResult(title = "Ph.D."), OcrResult()).title
        )
        assertEquals(
            "研究員",
            RuleFusion.fuse(OcrResult(title = "研究員"), OcrResult()).title
        )
    }

    @Test
    fun email_preferRuleEmailOverGenericAi_cases() {
        // 取规则：AI 选通用邮箱而规则有个人邮箱
        assertEquals(
            "shizukay@kawasemi-kobo.co.jp",
            RuleFusion.fuse(
                OcrResult(email = "info@kawasemi-kobo.co.jp"),
                OcrResult(email = "shizukay@kawasemi-kobo.co.jp")
            ).email
        )
        assertEquals(
            "k.takada@nishiki-setsubi.com",
            RuleFusion.fuse(
                OcrResult(email = "soumu@nishiki-setsubi.com"),
                OcrResult(email = "k.takada@nishiki-setsubi.com")
            ).email
        )
        assertEquals(
            "yen-i@ndut.edu.tw",
            RuleFusion.fuse(
                OcrResult(email = "emailyen-i@ndut.edu.tw"),
                OcrResult(email = "yen-i@ndut.edu.tw")
            ).email
        )
        assertEquals(
            "s.wong@nexa.sg",
            RuleFusion.fuse(
                OcrResult(email = "enquiry@nexa.sg"),
                OcrResult(email = "s.wong@nexa.sg")
            ).email
        )

        // 不动场景
        assertEquals(
            "info@a.com",
            RuleFusion.fuse(
                OcrResult(email = "info@a.com"),
                OcrResult(email = "tanaka@b.com")
            ).email
        )
        assertEquals(
            "info@a.com",
            RuleFusion.fuse(
                OcrResult(email = "info@a.com"),
                OcrResult(email = "sales@a.com")
            ).email
        )
        assertEquals(
            "info@a.com",
            RuleFusion.fuse(
                OcrResult(email = "info@a.com"),
                OcrResult(email = "")
            ).email
        )
        assertEquals(
            "shimizuk@keyence.co.jp",
            RuleFusion.fuse(
                OcrResult(email = "shimizuk@keyence.co.jp"),
                OcrResult(email = "shim_izuk@keyence.co.jp")
            ).email
        )
        assertEquals(
            "tanaka@a.com",
            RuleFusion.fuse(
                OcrResult(email = "tanaka@a.com"),
                OcrResult(email = "suzuki@a.com")
            ).email
        )
    }

    @Test
    fun website_fixFusedWebsite_cases() {
        // 取规则：fused 与 rule 域名不同且 rule 域名与邮箱域名一致
        assertEquals(
            "www.denso-ten.com/jp",
            RuleFusion.fixFusedWebsite(
                "www.dens0-ten.com/jp",
                "www.denso-ten.com/jp",
                "a@denso-ten.com"
            )
        )
        assertEquals(
            "www.denso.co.jp",
            RuleFusion.fixFusedWebsite(
                "www.dens0.co.jp",
                "www.denso.co.jp",
                "x@denso.co.jp"
            )
        )
        assertEquals(
            "www.denso-ten.com/jp",
            RuleFusion.fuse(
                OcrResult(email = "", website = "www.dens0-ten.com/jp"),
                OcrResult(email = "a@denso-ten.com", website = "www.denso-ten.com/jp")
            ).website
        )

        // 不动：子域名保护、仅差连字符/点号、rule 域名与邮箱域名不同、email 为空
        assertEquals(
            "jp.idec.com",
            RuleFusion.fixFusedWebsite("jp.idec.com", "idec.com", "a@idec.com")
        )
        assertEquals(
            "www.sma-japan.com",
            RuleFusion.fixFusedWebsite(
                "www.sma-japan.com",
                "www.smajapan.com",
                "a@smajapan.com"
            )
        )
        assertEquals(
            "www.npbu.edu.tw",
            RuleFusion.fixFusedWebsite("www.npbu.edu.tw", "www.npbu.edutw", "a@npbu.edutw")
        )
        assertEquals(
            "www.dens0.co.jp",
            RuleFusion.fixFusedWebsite("www.dens0.co.jp", "www.denso.co.jp", "x@other.co.jp")
        )
        assertEquals(
            "www.dens0.co.jp",
            RuleFusion.fixFusedWebsite("www.dens0.co.jp", "www.denso.co.jp", "")
        )

        // 去前导 l/ll（仅紧跟 www.）与 www.w. -> www.
        assertEquals(
            "www.deccanms.in",
            RuleFusion.fixFusedWebsite("lwww.deccanms.in", "", "")
        )
        assertEquals(
            "www.a.com",
            RuleFusion.fixFusedWebsite("llwww.a.com", "", "")
        )
        assertEquals(
            "www.nape-intl.com",
            RuleFusion.fixFusedWebsite("www.w.nape-intl.com", "", "")
        )
        assertEquals(
            "lwebsite.com",
            RuleFusion.fixFusedWebsite("lwebsite.com", "", "")
        )
        assertEquals(
            "www.deccanms.in",
            RuleFusion.fuse(
                OcrResult(website = "lwww.deccanms.in"),
                OcrResult()
            ).website
        )
    }

    @Test
    fun department_fillGuardAllowsMergedDeptAndTitle_cases() {
        // 补回：AI 职位＝规则部门＋规则职位
        assertEquals(
            "Procurement",
            RuleFusion.fuse(
                OcrResult(department = "", title = "ProcurementChiefExecutiveOfficer"),
                OcrResult(department = "Procurement", title = "ChiefExecutiveOfficer")
            ).department
        )
        assertEquals(
            "FacultyofScience",
            RuleFusion.fuse(
                OcrResult(department = "", title = "FacultyofScienceAssociateAttorney"),
                OcrResult(department = "FacultyofScience", title = "AssociateAttorney")
            ).department
        )

        // 不动（仍不补）
        assertEquals(
            "",
            RuleFusion.fuse(
                OcrResult(department = "", title = "ProcurementChiefExecutiveOfficer"),
                OcrResult(department = "Procurement", title = "")
            ).department
        )
        assertEquals(
            "",
            RuleFusion.fuse(
                OcrResult(department = "", title = "ProcurementManager"),
                OcrResult(department = "Procurement", title = "ChiefExecutiveOfficer")
            ).department
        )
        assertEquals(
            "",
            RuleFusion.fuse(
                OcrResult(department = "", title = "Procurement"),
                OcrResult(department = "Procurement", title = "ChiefExecutiveOfficer")
            ).department
        )
        assertEquals(
            "",
            RuleFusion.fuse(
                OcrResult(department = "", title = "第一事業推進部第一事業推進課長"),
                OcrResult(department = "第一事業推進部", title = "第一事業推進課長")
            ).department
        )
    }

    @Test
    fun company_dropSiteTailFromCompany_cases() {
        // 剥尾：地名 + 工場／支社／本社／オフィス
        assertEquals(
            "株式会社カネカ",
            RuleFusion.fuse(OcrResult(company = "株式会社カネカ大阪工場"), OcrResult()).company
        )
        assertEquals(
            "株式会社フジテックス",
            RuleFusion.fuse(OcrResult(company = "株式会社フジテックス東京本社"), OcrResult()).company
        )
        assertEquals(
            "株式会社奥村組",
            RuleFusion.fuse(OcrResult(company = "株式会社奥村組東日本支社"), OcrResult()).company
        )
        assertEquals(
            "株式会社シー・エス・イー",
            RuleFusion.fuse(OcrResult(company = "株式会社シー・エス・イー関西オフィス"), OcrResult()).company
        )
        assertEquals(
            "株式会社九州ビルサービス",
            RuleFusion.fuse(OcrResult(company = "株式会社九州ビルサービス東京支社"), OcrResult()).company
        )
        assertEquals(
            "株式会社 カネカ",
            RuleFusion.fuse(OcrResult(company = "株式会社 カネカ 大阪工場"), OcrResult()).company
        )

        // 不动：製作所／支店、主体不足、无尾、无主体
        assertEquals(
            "三菱電機株式会社三田製作所",
            RuleFusion.fuse(OcrResult(company = "三菱電機株式会社三田製作所"), OcrResult()).company
        )
        assertEquals(
            "株式会社カネカ",
            RuleFusion.fuse(OcrResult(company = "株式会社カネカ"), OcrResult()).company
        )
        assertEquals(
            "株式会社大阪工場",
            RuleFusion.fuse(OcrResult(company = "株式会社大阪工場"), OcrResult()).company
        )
        assertEquals(
            "日本銀行東京支店",
            RuleFusion.fuse(OcrResult(company = "日本銀行東京支店"), OcrResult()).company
        )
        assertEquals(
            "株式会社奥村組",
            RuleFusion.fuse(OcrResult(company = "株式会社奥村組"), OcrResult()).company
        )
        assertEquals(
            "東京支社",
            RuleFusion.fuse(OcrResult(company = "東京支社"), OcrResult()).company
        )
    }

    @Test
    fun email_preferRuleWithSeparatorOverAi_cases() {
        // 返回规则：AI 丢了点号或下划线分隔符
        assertEquals(
            "t.yamada@hoshino-js.co.jp",
            RuleFusion.fuse(
                OcrResult(email = "tyamada@hoshino-js.co.jp"),
                OcrResult(email = "t.yamada@hoshino-js.co.jp")
            ).email
        )
        assertEquals(
            "liu_yating@dadi-eco.com.tw",
            RuleFusion.fuse(
                OcrResult(email = "liuyating@dadi-eco.com.tw"),
                OcrResult(email = "liu_yating@dadi-eco.com.tw")
            ).email
        )
        assertEquals(
            "nakayama_sota@bellwood-jp.co.jp",
            RuleFusion.fuse(
                OcrResult(email = "nakayamasota@bellwood-jp.co.jp"),
                OcrResult(email = "nakayama_sota@bellwood-jp.co.jp")
            ).email
        )

        // 不动：2 段短碎片排除、域名不同、去分隔符后不相等、R 或 F 为空
        assertEquals(
            "shimizuk@keyence.co.jp",
            RuleFusion.fuse(
                OcrResult(email = "shimizuk@keyence.co.jp"),
                OcrResult(email = "shim_izuk@keyence.co.jp")
            ).email
        )
        assertEquals(
            "tyamada@a.co.jp",
            RuleFusion.fuse(
                OcrResult(email = "tyamada@a.co.jp"),
                OcrResult(email = "t.yamada@b.co.jp")
            ).email
        )
        assertEquals(
            "yamada@hoshino-js.co.jp",
            RuleFusion.fuse(
                OcrResult(email = "yamada@hoshino-js.co.jp"),
                OcrResult(email = "t.yamada@hoshino-js.co.jp")
            ).email
        )
        assertEquals(
            "tyamada@hoshino-js.co.jp",
            RuleFusion.fuse(
                OcrResult(email = "tyamada@hoshino-js.co.jp"),
                OcrResult(email = "")
            ).email
        )
        assertEquals(
            "",
            RuleFusion.fuse(
                OcrResult(email = ""),
                OcrResult(email = "")
            ).email
        )
    }

    @Test
    fun email_preferRuleOnCharConfusionOrDoubleDot_cases() {
        // 返回规则：双点或单字符混淆 (l->i, 1->i, 0->o)
        assertEquals(
            "hirokot@kashiwa-shokai.co.jp",
            RuleFusion.fuse(
                OcrResult(email = "hirokot@kashiwa-shokal.co.jp"),
                OcrResult(email = "hirokot@kashiwa-shokai.co.jp")
            ).email
        )
        assertEquals(
            "park@kannichi-bridge.co.jp",
            RuleFusion.fuse(
                OcrResult(email = "park@kannichi-bridge..co.jp"),
                OcrResult(email = "park@kannichi-bridge.co.jp")
            ).email
        )
        assertEquals(
            "akariu@ochi-tekko.co.jp",
            RuleFusion.fuse(
                OcrResult(email = "akarlu@ochi-tekko.co.jp"),
                OcrResult(email = "akariu@ochi-tekko.co.jp")
            ).email
        )
        assertEquals(
            "satoi@example.co.jp",
            RuleFusion.fuse(
                OcrResult(email = "sato1@example.co.jp"),
                OcrResult(email = "satoi@example.co.jp")
            ).email
        )
        assertEquals(
            "sato@example.co.jp",
            RuleFusion.fuse(
                OcrResult(email = "sat0@example.co.jp"),
                OcrResult(email = "sato@example.co.jp")
            ).email
        )

        // 不动：方向反、两处以上不同、长度不同、F 或 R 为空
        assertEquals(
            "k.miyazaki@sagamihara-bosai.co.jp",
            RuleFusion.fuse(
                OcrResult(email = "k.miyazaki@sagamihara-bosai.co.jp"),
                OcrResult(email = "k.miyazaki@sagamihara-bosal.co.jp")
            ).email
        )
        assertEquals(
            "hlrokot@kashiwa-shokal.co.jp",
            RuleFusion.fuse(
                OcrResult(email = "hlrokot@kashiwa-shokal.co.jp"),
                OcrResult(email = "hirokot@kashiwa-shokai.co.jp")
            ).email
        )
        assertEquals(
            "hirokot@kashiwa-shokal.co.jp",
            RuleFusion.fuse(
                OcrResult(email = "hirokot@kashiwa-shokal.co.jp"),
                OcrResult(email = "hirokot@kashiwa-shokai.jp")
            ).email
        )
        assertEquals(
            "hirokot@kashiwa-shokal.co.jp",
            RuleFusion.fuse(
                OcrResult(email = "hirokot@kashiwa-shokal.co.jp"),
                OcrResult(email = "")
            ).email
        )
        assertEquals(
            "",
            RuleFusion.fuse(
                OcrResult(email = ""),
                OcrResult(email = "")
            ).email
        )
    }

    @Test
    fun company_preferRuleCompanyCorpSuffix_cases() {
        // 返回规则：补回株式会社／有限会社，或修复缺「株」的「式会社」
        assertEquals(
            "住友電工システムソリューション株式会社",
            RuleFusion.fuse(
                OcrResult(company = "住友電工システムソリューション"),
                OcrResult(company = "住友電工システムソリューション株式会社")
            ).company
        )
        assertEquals(
            "サンプル有限会社",
            RuleFusion.fuse(
                OcrResult(company = "サンプル"),
                OcrResult(company = "サンプル有限会社")
            ).company
        )
        assertEquals(
            "ニチコン株式会社",
            RuleFusion.fuse(
                OcrResult(company = "ニチコン式会社"),
                OcrResult(company = "ニチコン株式会社")
            ).company
        )

        // 不动：F=R、AI 含株式会社而规则不含、R 为空、F 为空、仅「式会社」无主体
        assertEquals(
            "住友電工システムソリューション株式会社",
            RuleFusion.fuse(
                OcrResult(company = "住友電工システムソリューション株式会社"),
                OcrResult(company = "住友電工システムソリューション株式会社")
            ).company
        )
        assertEquals(
            "ニチコン株式会社",
            RuleFusion.fuse(
                OcrResult(company = "ニチコン株式会社"),
                OcrResult(company = "ニチコン")
            ).company
        )
        assertEquals(
            "住友電工システムソリューション",
            RuleFusion.fuse(
                OcrResult(company = "住友電工システムソリューション"),
                OcrResult(company = "")
            ).company
        )
        assertEquals(
            "",
            RuleFusion.fuse(
                OcrResult(company = ""),
                OcrResult(company = "")
            ).company
        )
        assertEquals(
            "式会社",
            RuleFusion.fuse(
                OcrResult(company = "式会社"),
                OcrResult(company = "株式会社")
            ).company
        )
    }

    @Test
    fun name_preferRuleNameOverAi_mixedKanaAndTitlePrefix_cases() {
        // 返回规则：融合姓名混入假名读音或前缀职称字
        assertEquals("藤田暢彦", preferRuleNameOverAi("藤田まさ", "藤田暢彦"))
        assertEquals("神行寿章", preferRuleNameOverAi("寿章としふみ", "神行寿章"))
        assertEquals("俵屋隆典", preferRuleNameOverAi("たわらや隆典", "俵屋隆典"))
        assertEquals("師田茂生", preferRuleNameOverAi("もろた茂生", "師田茂生"))
        assertEquals("荒川康広", preferRuleNameOverAi("長荒川康広", "荒川康広"))
        assertEquals("佐藤琢磨", preferRuleNameOverAi("長佐藤琢磨", "佐藤琢磨"))

        val fusedMixed = RuleFusion.fuse(
            OcrResult(lastName = "藤田", firstName = "まさ"),
            OcrResult(lastName = "藤田", firstName = "暢彦")
        )
        assertEquals("藤田", fusedMixed.lastName)
        assertEquals("暢彦", fusedMixed.firstName)

        val fusedPrefix = RuleFusion.fuse(
            OcrResult(lastName = "長荒川", firstName = "康広"),
            OcrResult(lastName = "荒川", firstName = "康広")
        )
        assertEquals("荒川", fusedPrefix.lastName)
        assertEquals("康広", fusedPrefix.firstName)

        // 不动：f=r+平假名、r 为 1 字、r 含假名、f=r
        assertEquals("山本はるか", preferRuleNameOverAi("山本はるか", "山本"))
        assertEquals("乾裕いぬい", preferRuleNameOverAi("乾裕いぬい", "乾裕"))
        assertEquals("たろう中", preferRuleNameOverAi("たろう中", "中"))
        assertEquals("長山", preferRuleNameOverAi("長山", "山"))
        assertEquals("藤田まさ", preferRuleNameOverAi("藤田まさ", "藤田ま"))
        assertEquals("長さくら", preferRuleNameOverAi("長さくら", "さくら"))
        assertEquals("藤田暢彦", preferRuleNameOverAi("藤田暢彦", "藤田暢彦"))
        assertEquals("ふじた", preferRuleNameOverAi("ふじた", "藤田暢彦"))
    }

    @Test
    fun email_preferRuleWhenDomainDroppedDot_cases() {
        // 返回规则：融合域名丢点而规则有更多点
        assertEquals(
            "todot@tdicorp.co.jp",
            RuleFusion.fuse(
                OcrResult(email = "todot@tdicorpco.jp"),
                OcrResult(email = "todot@tdicorp.co.jp")
            ).email
        )
        assertEquals(
            "pohanw@lueshui.org.tw",
            RuleFusion.fuse(
                OcrResult(email = "pohanw@lueshuiorg.tw"),
                OcrResult(email = "pohanw@lueshui.org.tw")
            ).email
        )

        // 不动：规则少点、本地部分不同、F=R
        assertEquals(
            "changchien-c@gbpa.org.tw",
            RuleFusion.fuse(
                OcrResult(email = "changchien-c@gbpa.org.tw"),
                OcrResult(email = "changchien-c@gbpa.orgtw")
            ).email
        )
        assertEquals(
            "a@tdicorpco.jp",
            RuleFusion.fuse(
                OcrResult(email = "a@tdicorpco.jp"),
                OcrResult(email = "b@tdicorp.co.jp")
            ).email
        )
        assertEquals(
            "todot@tdicorp.co.jp",
            RuleFusion.fuse(
                OcrResult(email = "todot@tdicorp.co.jp"),
                OcrResult(email = "todot@tdicorp.co.jp")
            ).email
        )
    }

    @Test
    fun website_preferRuleWhenHostDroppedDot_cases() {
        // 返回规则：主机丢点而规则有更多点且路径相同
        assertEquals(
            "www.shikino.co.jp",
            RuleFusion.fixFusedWebsite("www.shikinoco.jp", "www.shikino.co.jp", "")
        )
        assertEquals(
            "www.naruto-nori.co.jp",
            RuleFusion.fixFusedWebsite("www.naruto-norico.jp", "www.naruto-nori.co.jp", "")
        )
        assertEquals(
            "www.shikino.co.jp/about",
            RuleFusion.fixFusedWebsite("www.shikinoco.jp/about", "www.shikino.co.jp/about", "")
        )
        assertEquals(
            "www.shikino.co.jp",
            RuleFusion.fuse(
                OcrResult(website = "www.shikinoco.jp"),
                OcrResult(website = "www.shikino.co.jp")
            ).website
        )

        // 不动：规则少点、路径不同、F=R
        assertEquals(
            "www.shikino.co.jp",
            RuleFusion.fixFusedWebsite("www.shikino.co.jp", "www.shikinoco.jp", "")
        )
        assertEquals(
            "www.shikinoco.jp/a",
            RuleFusion.fixFusedWebsite("www.shikinoco.jp/a", "www.shikino.co.jp/b", "")
        )
        assertEquals(
            "www.shikinoco.jp",
            RuleFusion.fixFusedWebsite("www.shikinoco.jp", "www.shikino.co.jp/a", "")
        )
        assertEquals(
            "www.shikino.co.jp",
            RuleFusion.fixFusedWebsite("www.shikino.co.jp", "www.shikino.co.jp", "")
        )
    }

    @Test
    fun title_preferAiTitleWithRoleTail_cases() {
        // 返回 AI：融合职位是 AI 职位前缀，且 AI 多出的尾为纯职务词
        assertEquals(
            "部長大阪技術センター長",
            RuleFusion.fuse(
                OcrResult(title = "部長大阪技術センター長"),
                OcrResult(title = "部長")
            ).title
        )
        assertEquals(
            "社長総経理",
            RuleFusion.fuse(
                OcrResult(title = "社長総経理"),
                OcrResult(title = "社長")
            ).title
        )
        assertEquals(
            "VicePresident,Sales",
            RuleFusion.fuse(
                OcrResult(title = "VicePresident,Sales"),
                OcrResult(title = "VicePresident")
            ).title
        )
        assertEquals(
            "代表取締役CEO",
            RuleFusion.fuse(
                OcrResult(title = "代表取締役CEO"),
                OcrResult(title = "代表取締役")
            ).title
        )
        assertEquals(
            "總監首席營運官",
            RuleFusion.fuse(
                OcrResult(title = "總監首席營運官"),
                OcrResult(title = "總監")
            ).title
        )

        // 不动：非纯职务词尾、资格/学位尾、F=A、A 为空、F 为空
        assertEquals(
            "CEO",
            RuleFusion.fuse(
                OcrResult(title = "CEOChiefoftheGuild"),
                OcrResult(title = "CEO")
            ).title
        )
        assertEquals(
            "部長",
            RuleFusion.fuse(
                OcrResult(title = "部長技術士(建設部門)"),
                OcrResult(title = "部長")
            ).title
        )
        assertEquals(
            "President",
            RuleFusion.fuse(
                OcrResult(title = "PresidentPh.D."),
                OcrResult(title = "President")
            ).title
        )
        assertEquals(
            "部長",
            RuleFusion.fuse(
                OcrResult(title = "部長"),
                OcrResult(title = "部長")
            ).title
        )
        assertEquals(
            "部長",
            RuleFusion.fuse(
                OcrResult(title = ""),
                OcrResult(title = "部長")
            ).title
        )
        assertEquals(
            "",
            RuleFusion.fuse(
                OcrResult(title = ""),
                OcrResult(title = "")
            ).title
        )
    }

    @Test
    fun company_preferRuleCompanyCorpSuffix_latinCases() {
        // 返回规则：拉丁公司名在规则中带 Group/Ltd/Inc 等尾缀
        assertEquals(
            "AravaliGroup",
            RuleFusion.fuse(
                OcrResult(company = "Aravali"),
                OcrResult(company = "AravaliGroup")
            ).company
        )
        assertEquals(
            "CapeWinelandsGroup",
            RuleFusion.fuse(
                OcrResult(company = "CapeWinelands"),
                OcrResult(company = "CapeWinelandsGroup")
            ).company
        )

        // 不动：非拉丁公司名、f 含 CJK、f=r、r 尾为 Department
        assertEquals(
            "华联五金私人有限公司",
            RuleFusion.fuse(
                OcrResult(company = "华联五金私人有限公司"),
                OcrResult(company = "华联五金私人有限公司行政部")
            ).company
        )
        assertEquals(
            "Aravali株式会社",
            RuleFusion.fuse(
                OcrResult(company = "Aravali株式会社"),
                OcrResult(company = "Aravali株式会社Group")
            ).company
        )
        assertEquals(
            "AravaliGroup",
            RuleFusion.fuse(
                OcrResult(company = "AravaliGroup"),
                OcrResult(company = "AravaliGroup")
            ).company
        )
        assertEquals(
            "Aravali",
            RuleFusion.fuse(
                OcrResult(company = "Aravali"),
                OcrResult(company = "AravaliDepartment")
            ).company
        )
    }

    @Test
    fun department_preferRuleDeptWhenMiddleDropped_cases() {
        // 返回规则：融合部门是规则部门删掉中间 2–4 字
        assertEquals(
            "営業本部東京支社東部営業部",
            RuleFusion.fuse(
                OcrResult(department = "営業本部東部営業部"),
                OcrResult(department = "営業本部東京支社東部営業部")
            ).department
        )
        assertEquals(
            "営業本部東日本営業部",
            RuleFusion.fuse(
                OcrResult(department = "営業本部営業部"),
                OcrResult(department = "営業本部東日本営業部")
            ).department
        )

        // 不动：f=r、r 只比 f 多 1 字、r 比 f 多 5 字、f 长度 <5、仅末尾追加、f 为空
        assertEquals(
            "営業本部東部営業部",
            RuleFusion.fuse(
                OcrResult(department = "営業本部東部営業部"),
                OcrResult(department = "営業本部東部営業部")
            ).department
        )
        assertEquals(
            "営業本部東部営業部",
            RuleFusion.fuse(
                OcrResult(department = "営業本部東部営業部"),
                OcrResult(department = "営業本部東東部営業部")
            ).department
        )
        assertEquals(
            "営業本部東部営業部",
            RuleFusion.fuse(
                OcrResult(department = "営業本部東部営業部"),
                OcrResult(department = "営業本部東京支社第東部営業部")
            ).department
        )
        assertEquals(
            "営業総部",
            RuleFusion.fuse(
                OcrResult(department = "営業総部"),
                OcrResult(department = "営業東京総部")
            ).department
        )
        assertEquals(
            "営業本部東部営業部",
            RuleFusion.preferRuleDeptWhenMiddleDropped(
                "営業本部東部営業部",
                "営業本部東部営業部企画"
            )
        )
        assertEquals(
            "技術営業部",
            RuleFusion.fuse(
                OcrResult(department = "技術営業部営業部"),
                OcrResult(department = "技術営業部営業部")
            ).department
        )
        assertEquals(
            "",
            RuleFusion.fuse(
                OcrResult(department = ""),
                OcrResult(department = "XYZ")
            ).department
        )
        assertEquals(
            "",
            RuleFusion.preferRuleDeptWhenMiddleDropped("", "営業本部")
        )
    }
}
