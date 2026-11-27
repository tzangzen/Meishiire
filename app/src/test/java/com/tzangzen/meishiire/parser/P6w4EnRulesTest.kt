package com.tzangzen.meishiire.parser

import org.junit.Assert.fail
import org.junit.Test

/** P6w-4：en 部门词＋Manager 关键词补充与功能词补丁放宽。 */
class P6w4EnRulesTest {

    private fun run(vararg lines: String): Pair<String, List<String>> {
        val idx = lines.mapIndexed { i, s ->
            IndexedLine(index = i, raw = s, norm = s, height = 20, left = 0, top = i * 30, right = 200, bottom = i * 30 + 20)
        }
        val name = IndexedLine(index = lines.size, raw = "James Wright", norm = "James Wright",
            height = 40, left = 0, top = lines.size * 30 + 10, right = 200, bottom = lines.size * 30 + 50)
        val res = DeptTitleExtractor.extract(ParsingContext(allLines = idx + name, preferredLang = "en"))
        return res.department to res.titles
    }

    private fun check(cases: List<Triple<List<String>, String, List<String>>>) {
        val bad = mutableListOf<String>()
        for ((lines, dept, titles) in cases) {
            val (d, t) = run(*lines.toTypedArray())
            if (d != dept || t != titles) bad += "$lines => dept='$d' titles=$t（期望 dept='$dept' titles=$titles）"
        }
        if (bad.isNotEmpty()) fail("\n" + bad.joinToString("\n"))
    }

    private fun whole(vararg l: String) = Triple(l.toList(), "", listOf(l.last()))

    @Test fun deptManagerKeywordsStayWhole() = check(listOf(
        whole("IT Manager"), whole("HR Manager"), whole("R&D Manager"), whole("Administration Manager"),
        whole("Centre Manager"), whole("Center Manager"), whole("Laboratory Manager"), whole("Lab Manager")
    ))

    @Test fun deptManagerWithLeadingDeptAndKeep() = check(listOf(
        Triple(listOf("Finance IT Manager"), "Finance", listOf("IT Manager")),
        Triple(listOf("Finance Laboratory Manager"), "Finance", listOf("Laboratory Manager")),
        Triple(listOf("Administration | Manager"), "Administration", listOf("Manager")),
        Triple(listOf("Legal Manager"), "Legal", listOf("Manager"))
    ))

    @Test fun functionalLeadAfterDeptSplitsAtDept() = check(listOf(
        Triple(listOf("Finance Design Engineer"), "Finance", listOf("Design Engineer")),
        Triple(listOf("Finance Support Specialist"), "Finance", listOf("Support Specialist")),
        Triple(listOf("Finance Audit Analyst"), "Finance", listOf("Audit Analyst")),
        Triple(listOf("Finance Training Coordinator"), "Finance", listOf("Training Coordinator"))
    ))

    @Test fun keepUnchanged() = check(listOf(
        Triple(listOf("Finance Design Director"), "Finance Design", listOf("Director")),
        whole("Senior Design Engineer"), whole("Design Engineer"), whole("Account Training Administrator")
    ))
}
