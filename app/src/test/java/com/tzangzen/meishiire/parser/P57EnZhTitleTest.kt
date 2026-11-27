package com.tzangzen.meishiire.parser

import org.junit.Assert.fail
import org.junit.Test

/**
 * ST57：en/zh 职位规则。
 * 保持组：HEAD 与改后都须通过。新行为组：HEAD 须失败，改后通过。
 * A（en）：纯职级词（Senior 等）开头的尾部短语可作职位起点，职位中间的非修饰词（如 Solutions）不再使前导整段被当部门。
 * B（zh）：部门词尾与职位之间被 OCR 误读为 1/l/I 的分隔符，先剥离再判职衔；只对 zh-CN/zh-TW 生效。
 */
class P57EnZhTitleTest {

    private fun check(lang: String, cases: List<Pair<String, Pair<String, List<String>>?>>) {
        val bad = mutableListOf<String>()
        for ((line, want) in cases) {
            val got = DeptTitleExtractor.parseDepartmentAndTitlesFromLine(line, lang)
            if (got != want) bad += "[$lang] '$line' => $got（期望 $want）"
        }
        if (bad.isNotEmpty()) fail("\n" + bad.joinToString("\n"))
    }

    private fun r(dept: String, vararg titles: String) = dept to titles.toList()

    // ---- 保持组 ----

    @Test fun enKeepSplitsAndWholeLines() = check("en", listOf(
        "Sales Senior Manager" to r("Sales", "Senior Manager"),
        "Assistant Manager" to r("", "Assistant Manager"),
        "Associate Director" to r("", "Associate Director"),
        "Harbor Senior Engineer" to r("Harbor", "Senior Engineer"),
        "Legal Manager" to r("Legal", "Manager"),
        "Senior Solutions Architect" to r("", "Senior Solutions Architect"),
        "Senior Manager Support" to null
    ))

    @Test fun zhKeepDeptOnlyAndNoSplit() {
        check("zh-TW", listOf(
            "第1事業部" to r("第1事業部"),
            "研發1部" to r("研發1部"),
            "上海市1號樓經理" to null
        ))
    }

    @Test fun jaIsNotAffectedByOcrSeparatorStrip() = check("ja", listOf(
        "営業部1課長" to null
    ))

    // ---- 新行为组 ----

    @Test fun enRankLedTitleKeepsModifierAndFunctionWord() = check("en", listOf(
        "Cloud Infrastructure Senior Solutions Architect" to r("Cloud Infrastructure", "Senior Solutions Architect"),
        "Marketing Senior Account Manager" to r("Marketing", "Senior Account Manager"),
        "Finance Lead Software Engineer" to r("Finance", "Lead Software Engineer")
    ))

    @Test fun zhOcrSeparatorBetweenDeptAndTitle() {
        check("zh-TW", listOf(
            "市場戰略室1資深專案經理" to r("市場戰略室", "資深專案經理"),
            "市場戰略室l資深專案經理" to r("市場戰略室", "資深專案經理"),
            "市場戰略室I資深專案經理" to r("市場戰略室", "資深專案經理"),
            "技術部1經理" to r("技術部", "經理")
        ))
        check("zh-CN", listOf(
            "市场战略室1资深项目经理" to r("市场战略室", "资深项目经理")
        ))
    }
}
