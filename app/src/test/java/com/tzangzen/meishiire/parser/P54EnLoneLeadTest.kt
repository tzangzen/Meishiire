package com.tzangzen.meishiire.parser

import org.junit.Assert.fail
import org.junit.Test

/**
 * P54：en 无分隔行“词典不认的 1 词前导 + 裸非高位中心词”整行当职位。
 * 保持组：HEAD 与改后都须通过。新行为组：HEAD 须失败，改后通过。
 * 前导词取通用英语名词，已确认不在 OrgDictionaries。
 */
class P54EnLoneLeadTest {

    private fun run(vararg lines: String): Pair<String, List<String>> {
        val idx = lines.mapIndexed { i, s ->
            IndexedLine(index = i, raw = s, norm = s, height = 20, left = 0, top = i * 30, right = 200, bottom = i * 30 + 20)
        }
        val name = IndexedLine(
            index = lines.size, raw = "James Wright", norm = "James Wright", height = 40,
            left = 0, top = lines.size * 30 + 10, right = 200, bottom = lines.size * 30 + 50
        )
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
    private fun split(line: String, dept: String, title: String) = Triple(listOf(line), dept, listOf(title))

    // ---- 保持组 ----

    @Test fun keepHighRankTailStillSplits() = check(listOf(
        split("Harbor Director", "Harbor", "Director"),
        split("Meadow Officer", "Meadow", "Officer"),
        split("Summit President", "Summit", "President"),
        split("Cobalt Partner", "Cobalt", "Partner")
    ))

    @Test fun keepFunctionalLeadStaysWhole() = check(listOf(
        whole("Sales Manager"), whole("Design Engineer"), whole("Account Executive"),
        whole("Support Specialist"), whole("Training Manager"), whole("Audit Specialist"),
        whole("Testing Engineer"), whole("Process Engineer")
    ))

    @Test fun keepMultiWordLeadStillSplits() = check(listOf(
        split("Human Resources Manager", "Human Resources", "Manager"),
        split("Client Relations Manager", "Client Relations", "Manager"),
        split("Harbor Meadow Engineer", "Harbor Meadow", "Engineer"),
        split("Global Operations Managing Director", "Global Operations", "Managing Director")
    ))

    @Test fun keepPipeAndSlashLinesUnchanged() = check(listOf(
        split("Harbor | Engineer", "Harbor", "Engineer"),
        split("Harbor / Engineer", "Harbor", "Engineer"),
        split("Cloud Infrastructure | Senior Solutions Architect", "Cloud Infrastructure", "Senior Solutions Architect")
    ))

    @Test fun keepRankFirstWordFallbackWhole() = check(listOf(
        whole("Senior Harbor Engineer"),
        whole("Senior Manager"),
        whole("Lead Engineer")
    ))

    // 特征测试：记录 HEAD 对词典部门词 + Manager 的现状，方案 B 未批准，不应因本次改动而变
    @Test fun characterizeDictDeptWordPlusManager() = check(listOf(
        split("Legal Manager", "Legal", "Manager"),
        whole("Marketing Manager"), // HEAD 现状：整行当职位（首版期望写成拆分，HEAD 实测不是，按实测记录）
        split("Finance Manager", "Finance", "Manager")
    ))

    // ---- 新行为组（HEAD 须失败）----

    @Test fun unknownSingleLeadPlusBareNonHighRankHeadStaysWhole() = check(listOf(
        whole("Harbor Engineer"), whole("Meadow Manager"), whole("Summit Analyst"),
        whole("Cobalt Specialist"), whole("Lantern Trainer"), whole("Pioneer Clerk"),
        whole("Maple Agent"), whole("Falcon Editor"), whole("Orchid Nurse"),
        whole("Granite Consultant")
    ))

    @Test fun unknownSingleLeadBesideDeptLine() = check(listOf(
        Triple(listOf("Marketing Desk", "Harbor Engineer"), "Marketing Desk", listOf("Harbor Engineer")),
        Triple(listOf("Marketing Desk", "Meadow Manager"), "Marketing Desk", listOf("Meadow Manager"))
    ))
}
