package com.tzangzen.meishiire

import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

enum class FieldGroup {
    PHONES,
    CONTACT,
    ADDRESS,
    ORG,
    NAME,
    READING,
    NOTES
}

object TestConfig {
    // 10D-5：启用全部字段组
    val ENABLED_GROUPS = setOf(
        FieldGroup.NOTES,
        FieldGroup.PHONES,
        FieldGroup.CONTACT,
        FieldGroup.ADDRESS,
        FieldGroup.ORG,
        FieldGroup.NAME,
        FieldGroup.READING
    )
}

@RunWith(Parameterized::class)
class OcrParserTest(
    private val caseId: String,
    private val caseSet: String,
    private val note: String,
    private val ocrLines: List<OcrLine>,
    private val expectedJson: JSONObject,
    private val checkGroups: Set<FieldGroup>
) {

    companion object {
        @BeforeClass
        @JvmStatic
        fun warmup() {
            val warmupLines = listOf(
                OcrLine(text = "株式会社テスト", top = 0, bottom = 30),
                OcrLine(text = "営業部 部長", top = 30, bottom = 50),
                OcrLine(text = "山田 太郎", top = 50, bottom = 90),
                OcrLine(text = "TEL 03-0000-0000 FAX 03-0000-0001", top = 90, bottom = 110),
                OcrLine(text = "Mobile 090-0000-0000", top = 110, bottom = 130),
                OcrLine(text = "T +1-555-0100 D +1-555-0101", top = 130, bottom = 150)
            )
            for (i in 0 until 5) {
                OcrParser.parse(warmupLines)
            }
        }

        @JvmStatic
        @Parameterized.Parameters(name = "{0} ({1})")
        fun data(): Collection<Array<Any>> {
            val targetSet = System.getProperty("ocr.test.set", "dev")
            val resourceFiles = listOf("ocr_cases.json", "ocr_name_cases.json")
            val params = mutableListOf<Array<Any>>()

            for (resName in resourceFiles) {
                val stream = OcrParserTest::class.java.classLoader!!.getResourceAsStream(resName) ?: continue
                val jsonText = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val root = JSONObject(jsonText)
                val casesArray = root.getJSONArray("cases")

                for (i in 0 until casesArray.length()) {
                    val obj = casesArray.getJSONObject(i)
                    val set = obj.getString("set")
                    // 严格只运行 dev 集，跳过 val 集
                    if (targetSet != "all" && set != targetSet) continue

                    val id = obj.getString("id")
                    // 避免重复 id
                    if (params.any { it[0] == id }) continue

                    val note = obj.optString("note", "")
                    val linesArr = obj.getJSONArray("lines")
                    val lines = mutableListOf<OcrLine>()
                    var currentTop = 0
                    for (j in 0 until linesArr.length()) {
                        val lineObj = linesArr.getJSONObject(j)
                        val text = lineObj.getString("text")
                        val h = if (lineObj.isNull("h")) 0 else lineObj.optInt("h", 0)
                        val charBoxesArr = lineObj.optJSONArray("charBoxes") ?: lineObj.optJSONArray("chars")
                        val charBoxes = if (charBoxesArr != null) {
                            val list = mutableListOf<CharBox>()
                            for (k in 0 until charBoxesArr.length()) {
                                val cbObj = charBoxesArr.getJSONObject(k)
                                val cChar = if (cbObj.has("char")) cbObj.getString("char").first() else cbObj.getString("c").first()
                                val cLeft = if (cbObj.has("left")) cbObj.getInt("left") else cbObj.getInt("l")
                                val cRight = if (cbObj.has("right")) cbObj.getInt("right") else cbObj.getInt("r")
                                list.add(
                                    CharBox(
                                        char = cChar,
                                        left = cLeft,
                                        right = cRight,
                                        top = cbObj.optInt("top", currentTop),
                                        bottom = cbObj.optInt("bottom", currentTop + h)
                                    )
                                )
                            }
                            list
                        } else null

                        lines.add(
                            OcrLine(
                                text = text,
                                left = 0,
                                top = currentTop,
                                right = 500,
                                bottom = currentTop + h,
                                charBoxes = charBoxes
                            )
                        )
                        currentTop += (if (h > 0) h + 10 else 25)
                    }

                    val expObj = obj.getJSONObject("expected")
                    val checkGroupsArr = obj.optJSONArray("checkGroups")
                    val explicitGroups = if (checkGroupsArr != null) {
                        val set = mutableSetOf<FieldGroup>()
                        for (gIdx in 0 until checkGroupsArr.length()) {
                            val gName = checkGroupsArr.getString(gIdx).uppercase()
                            try {
                                set.add(FieldGroup.valueOf(gName))
                            } catch (_: Exception) {}
                        }
                        set
                    } else null
                    params.add(arrayOf<Any>(id, set, note, lines, expObj, explicitGroups ?: emptySet<FieldGroup>()))
                }
            }
            return params
        }

        private fun norm(s: String): String {
            return s.trim().replace('（', '(').replace('）', ')').replace('：', ':')
        }
    }

    @Test
    fun evaluateCase() {
        val startNanos = System.nanoTime()
        val actual = OcrParser.parse(ocrLines)
        val elapsedMs = (System.nanoTime() - startNanos) / 1_000_000.0

        val groupDiffs = mutableMapOf<FieldGroup, MutableList<String>>()
        if (elapsedMs > 50.0) {
            groupDiffs.getOrPut(FieldGroup.NOTES) { mutableListOf() }
                .add("耗时超标: 预期 <= 50ms, 实际 = ${"%.2f".format(elapsedMs)}ms")
        }

        val activeGroups = if (checkGroups.isNotEmpty()) TestConfig.ENABLED_GROUPS.intersect(checkGroups) else TestConfig.ENABLED_GROUPS

        fun checkField(group: FieldGroup, name: String, exp: String, act: String) {
            if (!activeGroups.contains(group)) return
            if (norm(exp) != norm(act)) {
                groupDiffs.getOrPut(group) { mutableListOf() }
                    .add("[$name] 预期: \"$exp\" | 实际: \"$act\"")
            }
        }

        // PHONES 组
        checkField(FieldGroup.PHONES, "phoneMain", expectedJson.optString("phoneMain", ""), actual.phoneMain)
        checkField(FieldGroup.PHONES, "phoneDirect", expectedJson.optString("phoneDirect", ""), actual.phoneDirect)
        checkField(FieldGroup.PHONES, "phoneMobile", expectedJson.optString("phoneMobile", ""), actual.phoneMobile)
        checkField(FieldGroup.PHONES, "fax", expectedJson.optString("fax", ""), actual.fax)

        // CONTACT 组
        checkField(FieldGroup.CONTACT, "email", expectedJson.optString("email", ""), actual.email)
        checkField(FieldGroup.CONTACT, "website", expectedJson.optString("website", ""), actual.website)

        // ADDRESS 组
        checkField(FieldGroup.ADDRESS, "address", expectedJson.optString("address", ""), actual.address)

        // ORG 组
        checkField(FieldGroup.ORG, "company", expectedJson.optString("company", ""), actual.company)
        checkField(FieldGroup.ORG, "department", expectedJson.optString("department", ""), actual.department)
        if (activeGroups.contains(FieldGroup.ORG)) {
            val titlesArr = expectedJson.optJSONArray("titles")
            val expTitles = if (titlesArr != null) (0 until titlesArr.length()).map { norm(titlesArr.getString(it)) } else emptyList()
            val actTitles = actual.title.lines().map { norm(it) }.filter { it.isNotEmpty() }
            if (expTitles != actTitles) {
                groupDiffs.getOrPut(FieldGroup.ORG) { mutableListOf() }
                    .add("[titles] 预期: $expTitles | 实际: $actTitles")
            }
        }

        // NAME 组
        checkField(FieldGroup.NAME, "lastName", expectedJson.optString("lastName", ""), actual.lastName)
        checkField(FieldGroup.NAME, "firstName", expectedJson.optString("firstName", ""), actual.firstName)
        if (expectedJson.has("nameConfidence")) {
            checkField(FieldGroup.NAME, "nameConfidence", expectedJson.optString("nameConfidence", ""), actual.nameConfidence)
        }

        // READING 组
        checkField(FieldGroup.READING, "lastNameKana", expectedJson.optString("lastNameKana", ""), actual.lastNameKana)
        checkField(FieldGroup.READING, "firstNameKana", expectedJson.optString("firstNameKana", ""), actual.firstNameKana)

        // NOTES 组
        if (activeGroups.contains(FieldGroup.NOTES)) {
            if (actual.extraNotes.isNotEmpty()) {
                groupDiffs.getOrPut(FieldGroup.NOTES) { mutableListOf() }
                    .add("[extraNotes] 预期备注必须为空, 实际为: \"${actual.extraNotes}\"")
            }
        }

        val enabledDiffs = groupDiffs.filterKeys { activeGroups.contains(it) }
        val hasFailure = enabledDiffs.isNotEmpty()

        if (!hasFailure) {
            println("PASS [$caseId] (${String.format("%.2f", elapsedMs)}ms) - $note")
        } else {
            println("FAIL [$caseId] - $note")
            enabledDiffs.forEach { (grp, errs) ->
                println("  [${grp.name}]")
                errs.forEach { println("    -> $it") }
            }
        }

        assertTrue("用例 $caseId 失败:\n" + enabledDiffs.values.flatten().joinToString("\n"), !hasFailure)
    }
}
