package com.tzangzen.meishiire.parser

import org.junit.Assert.fail
import org.junit.Test

/** P53l：en 职衔中心词收录补缺。用例只来自通用职衔词表。 */
class P53lEnCenterWordsTest {

    private fun run(vararg lines: String): Pair<String, List<String>> {
        val idx = lines.mapIndexed { i, s ->
            IndexedLine(index = i, raw = s, norm = s, height = 20, left = 0, top = i * 30, right = 200, bottom = i * 30 + 20)
        }
        val name = IndexedLine(
            index = lines.size,
            raw = "James Wright",
            norm = "James Wright",
            height = 40,
            left = 0,
            top = lines.size * 30 + 10,
            right = 200,
            bottom = lines.size * 30 + 50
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

    // 1. 单词成行：对照行 Manager（HEAD 通过）+ 56 个新增中心词全覆盖（HEAD 应失败）
    @Test fun standaloneNewHeadNounAsTitle() = check(listOf(
        whole("Manager"),
        // -or (13)
        whole("Facilitator"), whole("Estimator"), whole("Inspector"), whole("Investigator"),
        whole("Curator"), whole("Mediator"), whole("Moderator"), whole("Translator"),
        whole("Evaluator"), whole("Examiner"), whole("Educator"), whole("Negotiator"),
        whole("Mentor"),
        // -ar (1)
        whole("Registrar"),
        // -ist (12)
        whole("Archivist"), whole("Economist"), whole("Therapist"), whole("Pharmacist"),
        whole("Psychologist"), whole("Receptionist"), whole("Journalist"), whole("Technologist"),
        whole("Publicist"), whole("Chemist"), whole("Biologist"), whole("Geologist"),
        // -er (16)
        whole("Trainer"), whole("Buyer"), whole("Dispatcher"), whole("Reporter"),
        whole("Writer"), whole("Organizer"), whole("Scheduler"), whole("Surveyor"),
        whole("Appraiser"), whole("Underwriter"), whole("Adjuster"), whole("Photographer"),
        whole("Teacher"), whole("Lawyer"), whole("Merchandiser"), whole("Copywriter"),
        // -ian / -ant / -ent (7)
        whole("Statistician"), whole("Clinician"), whole("Librarian"), whole("Electrician"),
        whole("Attendant"), whole("Agent"), whole("Intern"),
        // 其他词尾 (7)
        whole("Clerk"), whole("Trainee"), whole("Notary"), whole("Actuary"),
        whole("Detective"), whole("Nurse"), whole("Foreman")
    ))

    // 2. 职级修饰词 + 新中心词：对照行（HEAD 通过）+ 各类别代表（HEAD 应失败）
    @Test fun rankModifierPlusNewHeadNoun() = check(listOf(
        whole("Senior Manager"),
        whole("Lead Manager"),
        whole("Principal Manager"),
        whole("Associate Manager"),
        whole("Deputy Manager"),
        whole("Chief Manager"),
        // -or
        whole("Senior Facilitator"), whole("Lead Estimator"), whole("Principal Examiner"),
        // -ar
        whole("Deputy Registrar"),
        // -ist
        whole("Senior Archivist"), whole("Lead Economist"), whole("Principal Therapist"),
        // -er
        whole("Senior Trainer"), whole("Lead Surveyor"), whole("Associate Underwriter"),
        // -ian / -ant / -ent
        whole("Senior Statistician"), whole("Lead Librarian"), whole("Senior Agent"),
        // 其他词尾
        whole("Senior Clerk"), whole("Associate Notary"), whole("Chief Actuary")
    ))

    // 3. 句首职能词 + 新中心词保持整行作职位：对照行（HEAD 通过）+ 各类别代表（HEAD 应失败）
    @Test fun functionalLeadPlusNewHeadNounStaysWhole() = check(listOf(
        whole("Support Manager"),
        whole("Audit Manager"),
        whole("Design Manager"),
        whole("Process Manager"),
        whole("Training Manager"),
        whole("Testing Manager"),
        whole("Account Manager"),
        // -or
        whole("Audit Examiner"), whole("Training Facilitator"), whole("Process Inspector"),
        // -ar
        whole("Support Registrar"),
        // -ist
        whole("Support Therapist"), whole("Process Economist"), whole("Audit Archivist"),
        // -er
        whole("Design Writer"), whole("Account Underwriter"), whole("Testing Surveyor"),
        // -ian / -ant / -ent
        whole("Support Agent"), whole("Audit Statistician"), whole("Design Librarian"),
        // 其他词尾
        whole("Account Clerk"), whole("Audit Actuary"), whole("Support Trainee")
    ))

    // 4. 部门行与新中心词并列时保留部门且识别职位：对照行（HEAD 通过）+ 各类别代表（HEAD 应失败）
    @Test fun deptLineBesideNewHeadNounPreservesBoth() = check(listOf(
        Triple(listOf("Marketing Desk", "Manager"), "Marketing Desk", listOf("Manager")),
        Triple(listOf("Finance", "Manager"), "Finance", listOf("Manager")),
        Triple(listOf("Editorial Desk", "Manager"), "Editorial Desk", listOf("Manager")),
        Triple(listOf("Academic Affairs", "Manager"), "Academic Affairs", listOf("Manager")),
        Triple(listOf("Operations", "Manager"), "Operations", listOf("Manager")),
        Triple(listOf("Legal", "Manager"), "Legal", listOf("Manager")),
        // -or
        Triple(listOf("Marketing Desk", "Facilitator"), "Marketing Desk", listOf("Facilitator")),
        Triple(listOf("Finance", "Estimator"), "Finance", listOf("Estimator")),
        Triple(listOf("Quality Assurance", "Inspector"), "Quality Assurance", listOf("Inspector")),
        // -ar
        Triple(listOf("Academic Affairs", "Registrar"), "Academic Affairs", listOf("Registrar")),
        // -ist
        Triple(listOf("Marketing Desk", "Publicist"), "Marketing Desk", listOf("Publicist")),
        Triple(listOf("Finance", "Economist"), "Finance", listOf("Economist")),
        Triple(listOf("Research & Development", "Chemist"), "Research & Development", listOf("Chemist")),
        // -er
        Triple(listOf("Procurement", "Buyer"), "Procurement", listOf("Buyer")),
        Triple(listOf("Editorial Desk", "Copywriter"), "Editorial Desk", listOf("Copywriter")),
        Triple(listOf("Operations", "Dispatcher"), "Operations", listOf("Dispatcher")),
        // -ian / -ant / -ent
        Triple(listOf("Finance", "Statistician"), "Finance", listOf("Statistician")),
        Triple(listOf("Customer Support", "Agent"), "Customer Support", listOf("Agent")),
        Triple(listOf("Engineering", "Intern"), "Engineering", listOf("Intern")),
        // 其他词尾
        Triple(listOf("Administration", "Clerk"), "Administration", listOf("Clerk")),
        Triple(listOf("Legal", "Notary"), "Legal", listOf("Notary")),
        Triple(listOf("Operations", "Foreman"), "Operations", listOf("Foreman"))
    ))

    // 5. 保持不变：非职衔行、既有部门行、已删词 Broker/Operator 与现有基线（HEAD 与改后均须通过）
    @Test fun keepUnchangedNonTitlesAndExistingDeptLines() = check(listOf(
        Triple(listOf("Customer Service Center"), "Customer Service Center", emptyList()),
        Triple(listOf("Quality Assurance Department"), "Quality Assurance Department", emptyList()),
        Triple(listOf("Computer Systems"), "", emptyList()),
        Triple(listOf("Tokyo Branch Office"), "Tokyo Branch Office", emptyList()),
        Triple(listOf("Server Operations Group"), "Server Operations Group", emptyList()),
        Triple(listOf("Global Freight Broker"), "", emptyList()),
        Triple(listOf("Regional Tour Operator"), "", emptyList()),
        Triple(listOf("Marketing Desk"), "Marketing Desk", emptyList()),
        Triple(listOf("Sales Department Manager"), "Sales Department", listOf("Manager")),
        Triple(listOf("Support Specialist"), "", listOf("Support Specialist")),
        Triple(listOf("Global Operations Managing Director"), "Global Operations", listOf("Managing Director"))
    ))
}
