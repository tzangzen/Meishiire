package com.tzangzen.meishiire.parser

import org.junit.Assert.fail
import org.junit.Test

/** P53i：en 职位句首职能词被当部门拆走。用例只来自通用职衔词表。 */
class P53iEnTitleLeadTest {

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

    // 目标：整行是“职能词(们) + 职衔”，应整体作职位，部门为空
    @Test fun singleLineFunctionalTitleStaysWhole() = check(listOf(
        whole("Design Engineer"), whole("Support Specialist"), whole("Training Manager"),
        whole("Audit Specialist"), whole("Testing Engineer"), whole("Process Engineer"),
        whole("Sales Representative"), whole("Account Executive"), whole("Account Training Administrator"),
        whole("Design Consultant"), whole("Support Analyst")
    ))

    // 目标：已有部门行存在时，职能词也不得并进部门
    @Test fun functionalTitleNextToDeptLine() = check(listOf(
        Triple(listOf("Marketing Desk", "Design Engineer"), "Marketing Desk", listOf("Design Engineer")),
        Triple(listOf("Marketing Desk", "Account Training Administrator"), "Marketing Desk", listOf("Account Training Administrator")),
        Triple(listOf("Marketing Desk", "Support Specialist"), "Marketing Desk", listOf("Support Specialist"))
    ))

    // 三行分开写：职能词单独一行时，至少不能被并入部门
    @Test fun threeSeparateLinesDoNotMergeIntoDept() = check(listOf(
        Triple(listOf("Marketing Desk", "Design", "Engineer"), "Marketing Desk", listOf("Engineer")),
        Triple(listOf("Marketing Desk", "Support", "Specialist"), "Marketing Desk", listOf("Specialist"))
    ))

    // 必须保持不变
    @Test fun keepUnchanged() = check(listOf(
        Triple(listOf("Marketing Desk"), "Marketing Desk", emptyList()),
        Triple(listOf("Sales Department"), "Sales Department", emptyList()),
        Triple(listOf("Sales | Manager"), "Sales", listOf("Manager")),
        Triple(listOf("Sales Department Manager"), "Sales Department", listOf("Manager")),
        Triple(listOf("Global Operations Managing Director"), "Global Operations", listOf("Managing Director")),
        Triple(listOf("Cloud Infrastructure | Senior Solutions Architect"), "Cloud Infrastructure", listOf("Senior Solutions Architect")),
        Triple(listOf("Sales Manager"), "", listOf("Sales Manager")),
        Triple(listOf("Marketing Department", "Senior Manager"), "Marketing Department", listOf("Senior Manager"))
    ))
}
