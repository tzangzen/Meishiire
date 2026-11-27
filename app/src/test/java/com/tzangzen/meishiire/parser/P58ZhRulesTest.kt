package com.tzangzen.meishiire.parser

import org.junit.Assert.fail
import org.junit.Test

/**
 * ST58：zh（zh-CN/zh-TW）职位词尾、部门词尾与部门字母数字尾规则。
 * 保持组：HEAD 与改后都须通过。新行为组：HEAD 须失败，改后通过。
 */
class P58ZhRulesTest {

    private fun r(dept: String, vararg titles: String) = dept to titles.toList()

    private fun checkLines(lang: String, cases: List<Pair<String, Pair<String, List<String>>?>>) {
        val bad = mutableListOf<String>()
        for ((line, want) in cases) {
            val got = DeptTitleExtractor.parseDepartmentAndTitlesFromLine(line, lang)
            if (got != want) bad += "[$lang] '$line' => $got（期望 $want）"
        }
        if (bad.isNotEmpty()) fail("\n" + bad.joinToString("\n"))
    }

    private fun checkTitle(cases: List<Triple<String, String, Boolean>>) {
        val bad = mutableListOf<String>()
        for ((text, lang, want) in cases) {
            val got = DeptTitleExtractor.isSingleWholeTitle(text, lang)
            if (got != want) bad += "isSingleWholeTitle('$text', '$lang') => $got（期望 $want）"
        }
        if (bad.isNotEmpty()) fail("\n" + bad.joinToString("\n"))
    }

    private fun checkDept(cases: List<Triple<String, String, Boolean>>) {
        val bad = mutableListOf<String>()
        for ((text, lang, want) in cases) {
            val got = DeptTitleExtractor.isDepartmentPhrase(text, lang)
            if (got != want) bad += "isDepartmentPhrase('$text', '$lang') => $got（期望 $want）"
        }
        if (bad.isNotEmpty()) fail("\n" + bad.joinToString("\n"))
    }

    // ---- 保持组 ----

    @Test fun keepTitlesAndDepts() {
        checkTitle(listOf(
            Triple("总经理", "zh-CN", true),
            Triple("部长", "zh-CN", true),
            Triple("営業部長", "ja", true),
            Triple("Sales Manager", "en", true)
        ))
        checkDept(listOf(
            Triple("办公室", "zh-CN", true),
            Triple("营业部", "zh-CN", true)
        ))
    }

    @Test fun keepNegativeDeptsAndTitles() {
        checkDept(listOf(
            Triple("上海市浦东新区3号", "zh-CN", false),
            Triple("产品设计", "zh-CN", false),
            Triple("总监A", "zh-CN", false),
            Triple("领队", "zh-CN", false),
            Triple("站长", "zh-CN", false),
            Triple("办公室主任", "zh-CN", false)
        ))
        checkTitle(listOf(
            Triple("产品设计", "zh-CN", false),
            Triple("上海某某设计", "zh-CN", false),
            Triple("某某办", "zh-CN", false),
            Triple("某某站", "zh-CN", false)
        ))
    }

    @Test fun keepLineSplits() = checkLines("zh-CN", listOf(
        "市场办事处经理" to r("市场办事处", "经理"),
        "质量处A资深经理" to r("质量处", "A资深经理"),
        "研发部1经理" to r("研发部", "经理")
    ))

    // ---- 新行为组 ----

    @Test fun newZhTitleSuffixes() = checkTitle(listOf(
        Triple("协办", "zh-CN", true),
        Triple("協辦", "zh-TW", true),
        Triple("主办", "zh-CN", true),
        Triple("主辦", "zh-TW", true),
        Triple("经办", "zh-CN", true),
        Triple("总师", "zh-CN", true),
        Triple("總師", "zh-TW", true),
        Triple("副总师", "zh-CN", true),
        Triple("总设计", "zh-CN", true),
        Triple("技术员", "zh-CN", true),
        Triple("技術員", "zh-TW", true),
        Triple("高级工", "zh-CN", true),
        Triple("评审员", "zh-CN", true),
        Triple("評審員", "zh-TW", true),
        Triple("核查员", "zh-CN", true),
        Triple("核查員", "zh-TW", true),
        Triple("检验员", "zh-CN", true),
        Triple("檢驗員", "zh-TW", true),
        Triple("采购员", "zh-CN", true),
        Triple("採購員", "zh-TW", true),
        Triple("检验师", "zh-CN", true),
        Triple("檢驗師", "zh-TW", true),
        Triple("领队", "zh-CN", true),
        Triple("領隊", "zh-TW", true),
        Triple("副领队", "zh-CN", true),
        Triple("站长", "zh-CN", true),
        Triple("队长", "zh-CN", true),
        Triple("隊長", "zh-TW", true),
        Triple("工长", "zh-CN", true)
    ))

    @Test fun newZhDepartments() = checkDept(listOf(
        Triple("救援队", "zh-CN", true),
        Triple("救援隊", "zh-TW", true),
        Triple("监测站", "zh-CN", true),
        Triple("综合办", "zh-CN", true),
        Triple("綜合辦", "zh-TW", true),
        Triple("检验科室", "zh-CN", true),
        Triple("办公厅", "zh-CN", true),
        Triple("辦公廳", "zh-TW", true),
        Triple("质量处A", "zh-CN", true),
        Triple("一科2", "zh-CN", true),
        Triple("研发中心3", "zh-CN", true),
        Triple("营销部B", "zh-CN", true),
        Triple("某某办", "zh-CN", true),
        Triple("某某站", "zh-CN", true)
    ))

    @Test fun newZhDeptAndTitleLineSplits() = checkLines("zh-CN", listOf(
        "综合办协办" to r("综合办", "协办"),
        "救援队领队" to r("救援队", "领队"),
        "车站站长" to r("车站", "站长")
    ))
}
