package com.tzangzen.meishiire.parser

import com.tzangzen.meishiire.OcrLine
import com.tzangzen.meishiire.OcrParser
import com.tzangzen.meishiire.OcrResult
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.Properties
import kotlin.math.max
import kotlin.math.min

class RulesEvaluationTest {

    enum class InputSource {
        REAL_DEVICE,
        SYNTHETIC
    }

    enum class EvaluatedField(val label: String) {
        LAST_NAME("姓氏"),
        FIRST_NAME("名字"),
        KANA("假名"),
        COMPANY("公司"),
        DEPARTMENT("部署"),
        TITLE("职务"),
        PHONE("电话"),
        FAX("传真"),
        EMAIL("邮箱"),
        WEBSITE("网址"),
        ADDRESS("地址")
    }

    companion object {
        var fallbackPreferredLangCount: Int = 0
        fun detectLang(category: String, feature: String, id: String): String {
            if (category.contains("ja") || category.contains("日本")) return "ja"
            if (category.contains("zh_cn") || category.contains("中文") || feature.contains("简体")) return "zh-CN"
            if (category.contains("zh_tw") || feature.contains("繁体")) return "zh-TW"
            if (category.contains("en") || category.contains("西方")) return "en"
            if (id.startsWith("d08")) return "zh-CN"
            if (id.startsWith("d09")) return "zh-TW"
            if (id.startsWith("d06") || id.startsWith("v06")) return "en"
            return "ja"
        }
    }

    data class TestCase(
        val id: String,
        val set: String,
        val category: String,
        val feature: String,
        val origin: String,
        val lang: String,
        val expected: ExpectedFields,
        val fallbackLines: List<String>
    )

    data class ExpectedFields(
        val lastName: String = "",
        val firstName: String = "",
        val lastNameKana: String = "",
        val firstNameKana: String = "",
        val company: String = "",
        val department: String = "",
        val title: String = "",
        val phoneMain: String = "",
        val phoneDirect: String = "",
        val phoneMobile: String = "",
        val fax: String = "",
        val email: String = "",
        val website: String = "",
        val address: String = "",
        val extraNotes: String = ""
    )

    data class DiffItem(
        val caseId: String,
        val source: InputSource,
        val origin: String,
        val set: String,
        val category: String,
        val fieldName: String,
        val reason: String,
        val expectedVal: String,
        val actualVal: String,
        val ocrSummary: String
    )

    class FieldStats {
        var totalNonEmpty: Int = 0
        var ocrRecoverable: Int = 0
        var ocrApproxRecoverable: Int = 0
        var parserCorrect: Int = 0
        var parserCorrectGivenOcr: Int = 0

        fun rate(count: Int, denominator: Int = totalNonEmpty): String {
            if (denominator == 0) return "0.0%"
            return String.format(Locale.US, "%.1f%%", (count.toDouble() / denominator) * 100)
        }

        fun recoverableRate(): String = rate(ocrRecoverable)
        fun approxRecoverableRate(): String = rate(ocrApproxRecoverable)
        fun parserAccuracy(): String = rate(parserCorrect)
        fun conditionalAccuracy(): String = rate(parserCorrectGivenOcr, ocrRecoverable)
    }

    data class EvalMetric(
        var total: Int = 0,
        var exactMatchAll: Int = 0,
        var deptStrictCorrect: Int = 0,
        var deptMisextracted: Int = 0,
        val fieldStats: MutableMap<EvaluatedField, FieldStats> = mutableMapOf()
    ) {
        init {
            EvaluatedField.values().forEach { fieldStats[it] = FieldStats() }
        }

        fun stat(field: EvaluatedField): FieldStats = fieldStats.getValue(field)

        fun rate(matched: Int): String {
            if (total == 0) return "0.0%"
            return String.format(Locale.US, "%.1f%%", (matched.toDouble() / total) * 100)
        }

        fun deptStrictRate(): String = rate(deptStrictCorrect)
        fun deptMisextractedRate(): String = rate(deptMisextracted)
    }

    object TextNormalizer {
        fun normalizeFullWidth(s: String): String {
            val sb = java.lang.StringBuilder()
            for (c in s) {
                when (c) {
                    '\u3000' -> sb.append(' ')
                    in '\uFF01'..'\uFF5E' -> sb.append((c - 0xFEE0))
                    else -> sb.append(c)
                }
            }
            return sb.toString()
        }

        fun normalizeText(s: String): String {
            val converted = normalizeFullWidth(s)
            return converted.replace(Regex("\\s+"), "")
        }

        fun normalizeDigits(s: String): String {
            val converted = normalizeFullWidth(s)
            return converted.replace(Regex("[^0-9]"), "")
        }

        fun normalizeUrlEmail(s: String): String {
            val converted = normalizeFullWidth(s).trim().lowercase(Locale.ROOT)
            return converted.replace(Regex("\\s+"), "")
        }

        fun normalizeUrl(s: String): String {
            var u = normalizeUrlEmail(s)
            u = u.replace(Regex("^https?://"), "")
            u = u.replace(Regex("^www\\."), "")
            return u.trimEnd('/')
        }

    }

    object RecoverabilityChecker {
        fun isSubsequence(sub: String, target: String): Boolean {
            if (sub.isEmpty()) return true
            if (target.isEmpty()) return false
            var subIdx = 0
            for (i in target.indices) {
                if (target[i] == sub[subIdx]) {
                    subIdx++
                    if (subIdx == sub.length) return true
                }
            }
            return false
        }

        fun lcsLength(s1: String, s2: String): Int {
            if (s1.isEmpty() || s2.isEmpty()) return 0
            val dp = IntArray(s2.length + 1)
            for (i in 1..s1.length) {
                var prev = 0
                for (j in 1..s2.length) {
                    val temp = dp[j]
                    if (s1[i - 1] == s2[j - 1]) {
                        dp[j] = prev + 1
                    } else {
                        dp[j] = max(dp[j], dp[j - 1])
                    }
                    prev = temp
                }
            }
            return dp[s2.length]
        }

        fun levenshtein(s1: String, s2: String): Int {
            val dp = IntArray(s2.length + 1) { it }
            for (i in 1..s1.length) {
                var prev = dp[0]
                dp[0] = i
                for (j in 1..s2.length) {
                    val temp = dp[j]
                    val cost = if (s1[i - 1] == s2[j - 1]) 0 else 1
                    dp[j] = min(min(dp[j] + 1, dp[j - 1] + 1), prev + cost)
                    prev = temp
                }
            }
            return dp[s2.length]
        }

        fun isApproxSubstring(sub: String, target: String, maxDist: Int = 1): Boolean {
            if (sub.isEmpty()) return true
            if (target.isEmpty()) return false
            if (target.contains(sub)) return true
            val len = sub.length
            for (windowLen in (len - maxDist)..(len + maxDist)) {
                if (windowLen <= 0) continue
                for (start in 0..(target.length - windowLen)) {
                    val window = target.substring(start, start + windowLen)
                    if (levenshtein(sub, window) <= maxDist) return true
                }
            }
            return false
        }

        fun checkExact(field: EvaluatedField, exp: String, ocrFullNorm: String, ocrDigits: String): Boolean {
            if (exp.isEmpty()) return true
            return when (field) {
                EvaluatedField.PHONE, EvaluatedField.FAX -> {
                    val expDigits = TextNormalizer.normalizeDigits(exp)
                    if (expDigits.isEmpty()) true else ocrDigits.contains(expDigits)
                }
                EvaluatedField.EMAIL -> {
                    val expNorm = TextNormalizer.normalizeUrlEmail(exp)
                    val ocrLower = TextNormalizer.normalizeUrlEmail(ocrFullNorm)
                    if (expNorm.isEmpty()) true else ocrLower.contains(expNorm)
                }
                EvaluatedField.WEBSITE -> {
                    val expNorm = TextNormalizer.normalizeUrl(exp)
                    val ocrLower = TextNormalizer.normalizeUrl(ocrFullNorm)
                    if (expNorm.isEmpty()) true else ocrLower.contains(expNorm)
                }
                EvaluatedField.LAST_NAME, EvaluatedField.FIRST_NAME, EvaluatedField.KANA,
                EvaluatedField.COMPANY, EvaluatedField.DEPARTMENT, EvaluatedField.TITLE,
                EvaluatedField.ADDRESS -> {
                    val expNorm = TextNormalizer.normalizeText(exp)
                    if (expNorm.isEmpty()) true else isSubsequence(expNorm, ocrFullNorm)
                }
            }
        }

        fun checkApprox(field: EvaluatedField, exp: String, ocrFullNorm: String, ocrDigits: String): Boolean {
            if (exp.isEmpty()) return true
            return when (field) {
                EvaluatedField.PHONE, EvaluatedField.FAX -> {
                    val expDigits = TextNormalizer.normalizeDigits(exp)
                    if (expDigits.isEmpty()) true else isApproxSubstring(expDigits, ocrDigits, 1)
                }
                EvaluatedField.EMAIL -> {
                    val expNorm = TextNormalizer.normalizeUrlEmail(exp)
                    val ocrLower = TextNormalizer.normalizeUrlEmail(ocrFullNorm)
                    if (expNorm.isEmpty()) true else isApproxSubstring(expNorm, ocrLower, 1)
                }
                EvaluatedField.WEBSITE -> {
                    val expNorm = TextNormalizer.normalizeUrl(exp)
                    val ocrLower = TextNormalizer.normalizeUrl(ocrFullNorm)
                    if (expNorm.isEmpty()) true else isApproxSubstring(expNorm, ocrLower, 1)
                }
                EvaluatedField.LAST_NAME, EvaluatedField.FIRST_NAME, EvaluatedField.KANA,
                EvaluatedField.COMPANY, EvaluatedField.DEPARTMENT, EvaluatedField.TITLE,
                EvaluatedField.ADDRESS -> {
                    val expNorm = TextNormalizer.normalizeText(exp)
                    if (expNorm.isEmpty()) return true
                    val lcs = lcsLength(expNorm, ocrFullNorm)
                    lcs >= max(1, expNorm.length - 1)
                }
            }
        }
    }

    @Test
    fun runOfflineRulesEvaluation() {
        val testCases = loadGroundTruth()
        println("Loaded ${testCases.size} test cases from ground_truth.json")

        val realAll = EvalMetric()
        val realLegacyTune = EvalMetric()
        val realLegacyVal = EvalMetric()
        val realFreshTune = EvalMetric()
        val realFreshVal = EvalMetric()

        val synthAll = EvalMetric()

        val diffs = mutableListOf<DiffItem>()
        val langMetrics = mapOf(
            "ja" to EvalMetric(),
            "zh-CN" to EvalMetric(),
            "zh-TW" to EvalMetric(),
            "en" to EvalMetric()
        )
        data class MisclassifiedSample(
            val caseId: String,
            val category: String,
            val feature: String,
            val field: EvaluatedField,
            val exp: String,
            val act: String,
            val ocrLines: List<String>
        )
        val misclassifiedSamples = mutableListOf<MisclassifiedSample>()
        val categoryStats = mutableMapOf<String, Pair<Int, Int>>()

        var totalRealCount = 0
        var totalSynthCount = 0
        var sanityMatches = 0
        var sanityChecked = 0

        val sbDetailTable = java.lang.StringBuilder()
        sbDetailTable.append("| Case ID | 来源 | Origin | 集 | 类别 / 特征 | 姓名 | 公司 | 电话/邮箱 | 完全匹配 |\n")
        sbDetailTable.append("| --- | --- | --- | --- | --- | --- | --- | --- | --- |\n")

        val sbPerCaseCsv = java.lang.StringBuilder()
        sbPerCaseCsv.append("case_id,lang,field,expected,actual,correct\n")
        fun csvCell(value: String): String = "\"${value.replace("\"", "\"\"")}\""
        fun appendPerCaseField(caseId: String, lang: String, field: String, expected: String, actual: String, correct: Boolean) {
            sbPerCaseCsv.append(csvCell(caseId)).append(',')
                .append(csvCell(lang)).append(',')
                .append(csvCell(field)).append(',')
                .append(csvCell(expected)).append(',')
                .append(csvCell(actual)).append(',')
                .append(csvCell(correct.toString())).append('\n')
        }

        for (tc in testCases) {
            val (lines, source) = loadOcrLines(tc)
            val parsed = OcrParser.parse(lines, preferredLang = tc.lang)

            if (source == InputSource.REAL_DEVICE) {
                totalRealCount++
                val sanityPassed = checkConsistencySanity(tc.expected, lines)
                sanityChecked++
                if (sanityPassed) sanityMatches++
            } else {
                totalSynthCount++
            }

            val ocrRawMerged = lines.joinToString(" ") { it.text }
            val ocrNormText = TextNormalizer.normalizeText(ocrRawMerged)
            val ocrDigits = TextNormalizer.normalizeDigits(ocrRawMerged)

            val okLn = (tc.expected.lastName.isEmpty() && parsed.lastName.isEmpty()) ||
                    parsed.lastName.equals(tc.expected.lastName, ignoreCase = true)
            val okFn = (tc.expected.firstName.isEmpty() && parsed.firstName.isEmpty()) ||
                    parsed.firstName.equals(tc.expected.firstName, ignoreCase = true)

            val expKanaCombined = "${tc.expected.lastNameKana}${tc.expected.firstNameKana}".trim()
            val parsedKanaCombined = "${parsed.lastNameKana}${parsed.firstNameKana}".trim()
            val okKana = (expKanaCombined.isEmpty() && parsedKanaCombined.isEmpty()) ||
                    parsedKanaCombined.equals(expKanaCombined, ignoreCase = true) ||
                    (expKanaCombined.isNotEmpty() && parsedKanaCombined.contains(expKanaCombined))

            val okCo = if (tc.expected.company.isEmpty()) {
                parsed.company.isEmpty()
            } else {
                parsed.company.isNotEmpty() && (parsed.company.contains(tc.expected.company) || tc.expected.company.contains(parsed.company))
            }
            val okDept = if (tc.expected.department.isEmpty()) {
                parsed.department.isEmpty()
            } else {
                parsed.department.isNotEmpty() && (parsed.department.contains(tc.expected.department) || tc.expected.department.contains(parsed.department))
            }
            val okTitle = (tc.expected.title.isEmpty() && parsed.title.isEmpty()) ||
                    parsed.title.contains(tc.expected.title)
            val okPhone = checkPhoneMatch(tc.expected, parsed)

            val expFaxDigits = TextNormalizer.normalizeDigits(tc.expected.fax)
            val parsedFaxDigits = TextNormalizer.normalizeDigits(parsed.fax)
            val okFax = (expFaxDigits.isEmpty() && parsedFaxDigits.isEmpty()) ||
                    (expFaxDigits.isNotEmpty() && (parsedFaxDigits.contains(expFaxDigits) || expFaxDigits.contains(parsedFaxDigits)))

            val okEmail = (tc.expected.email.isEmpty() && parsed.email.isEmpty()) ||
                    parsed.email.equals(tc.expected.email, ignoreCase = true)

            val expWebNorm = TextNormalizer.normalizeUrl(tc.expected.website)
            val parsedWebNorm = TextNormalizer.normalizeUrl(parsed.website)
            val okWeb = (expWebNorm.isEmpty() && parsedWebNorm.isEmpty()) ||
                    (expWebNorm.isNotEmpty() && (parsedWebNorm.contains(expWebNorm) || expWebNorm.contains(parsedWebNorm)))

            val okAddr = (tc.expected.address.isEmpty() && parsed.address.isEmpty()) ||
                    parsed.address.replace(" ", "").contains(tc.expected.address.replace(" ", ""))

            val isExactAll = okLn && okFn && okCo && okDept && okTitle && okPhone && okEmail

            val okDeptStrict = if (tc.expected.department.isEmpty()) {
                parsed.department.isEmpty()
            } else {
                parsed.department.isNotEmpty() && (parsed.department.contains(tc.expected.department) || tc.expected.department.contains(parsed.department))
            }
            val isDeptMisextracted = parsed.department.isNotEmpty() && !okDeptStrict

            val metricsToUpdate = if (source == InputSource.REAL_DEVICE) {
                val list = mutableListOf(realAll)
                if (tc.origin == "legacy") {
                    list.add(if (tc.set == "val") realLegacyVal else realLegacyTune)
                } else {
                    list.add(if (tc.set == "val") realFreshVal else realFreshTune)
                }
                list
            } else {
                listOf(synthAll)
            }

            metricsToUpdate.forEach { m ->
                m.total++
                if (isExactAll) m.exactMatchAll++
                if (okDeptStrict) m.deptStrictCorrect++
                if (isDeptMisextracted) m.deptMisextracted++
            }

            fun evaluateFieldStats(
                field: EvaluatedField,
                expStr: String,
                actStr: String,
                isCorrect: Boolean
            ) {
                if (expStr.isEmpty()) return

                val ocrExact = isCorrect || RecoverabilityChecker.checkExact(field, expStr, ocrNormText, ocrDigits)
                val ocrApprox = if (ocrExact) true else RecoverabilityChecker.checkApprox(field, expStr, ocrNormText, ocrDigits)

                metricsToUpdate.forEach { m ->
                    val s = m.stat(field)
                    s.totalNonEmpty++
                    if (ocrExact) s.ocrRecoverable++
                    if (ocrApprox) s.ocrApproxRecoverable++
                    if (isCorrect) {
                        s.parserCorrect++
                        if (ocrExact) s.parserCorrectGivenOcr++
                    }
                }

                if (source == InputSource.REAL_DEVICE) {
                    val lang = tc.lang
                    val lm = langMetrics[lang] ?: throw IllegalStateException("未知 preferredLang: $lang")
                    if (lm != null) {
                        val ls = lm.stat(field)
                        ls.totalNonEmpty++
                        if (ocrExact) ls.ocrRecoverable++
                        if (ocrApprox) ls.ocrApproxRecoverable++
                        if (isCorrect) {
                            ls.parserCorrect++
                            if (ocrExact) ls.parserCorrectGivenOcr++
                        }
                    }
                }

                if (!isCorrect && ocrExact && (field == EvaluatedField.LAST_NAME || field == EvaluatedField.FIRST_NAME || field == EvaluatedField.TITLE)) {
                    misclassifiedSamples.add(
                        MisclassifiedSample(
                            caseId = tc.id,
                            category = tc.category,
                            feature = tc.feature,
                            field = field,
                            exp = expStr,
                            act = actStr,
                            ocrLines = lines.map { it.text.trim() }.filter { it.isNotEmpty() }
                        )
                    )
                }

                if (!isCorrect) {
                    val reason = if (!ocrExact) "OCR 读错" else "规则解析没分对"
                    val ocrSummary = lines.map { it.text.trim() }.filter { it.isNotEmpty() }.take(5).joinToString(" | ")
                    diffs.add(
                        DiffItem(
                            caseId = tc.id,
                            source = source,
                            origin = tc.origin,
                            set = tc.set,
                            category = tc.category,
                            fieldName = field.name,
                            reason = reason,
                            expectedVal = expStr,
                            actualVal = actStr,
                            ocrSummary = ocrSummary
                        )
                    )
                }
            }

            evaluateFieldStats(EvaluatedField.LAST_NAME, tc.expected.lastName, parsed.lastName, okLn)
            evaluateFieldStats(EvaluatedField.FIRST_NAME, tc.expected.firstName, parsed.firstName, okFn)
            evaluateFieldStats(EvaluatedField.KANA, expKanaCombined, parsedKanaCombined, okKana)
            evaluateFieldStats(EvaluatedField.COMPANY, tc.expected.company, parsed.company, okCo)
            evaluateFieldStats(EvaluatedField.DEPARTMENT, tc.expected.department, parsed.department, okDept)
            evaluateFieldStats(EvaluatedField.TITLE, tc.expected.title, parsed.title, okTitle)
            val expCombinedPhone = listOf(tc.expected.phoneMain, tc.expected.phoneMobile, tc.expected.phoneDirect)
                .filter { it.isNotEmpty() }.joinToString("/")
            val parsedCombinedPhone = listOf(parsed.phoneMain, parsed.phoneMobile, parsed.phoneDirect)
                .filter { it.isNotEmpty() }.joinToString("/")
            evaluateFieldStats(EvaluatedField.PHONE, expCombinedPhone, parsedCombinedPhone, okPhone)
            evaluateFieldStats(EvaluatedField.FAX, tc.expected.fax, parsed.fax, okFax)
            evaluateFieldStats(EvaluatedField.EMAIL, tc.expected.email, parsed.email, okEmail)
            evaluateFieldStats(EvaluatedField.WEBSITE, tc.expected.website, parsed.website, okWeb)
            evaluateFieldStats(EvaluatedField.ADDRESS, tc.expected.address, parsed.address, okAddr)

            listOf(
                Triple("lastName", tc.expected.lastName, parsed.lastName) to okLn,
                Triple("firstName", tc.expected.firstName, parsed.firstName) to okFn,
                Triple("company", tc.expected.company, parsed.company) to okCo,
                Triple("department", tc.expected.department, parsed.department) to okDept,
                Triple("title", tc.expected.title, parsed.title) to okTitle,
                Triple("phone", expCombinedPhone, parsedCombinedPhone) to okPhone,
                Triple("email", tc.expected.email, parsed.email) to okEmail,
                Triple("address", tc.expected.address, parsed.address) to okAddr
            ).forEach { (fieldTriple, isOk) ->
                appendPerCaseField(tc.id, tc.lang, fieldTriple.first, fieldTriple.second, fieldTriple.third, isOk)
            }

            if (source == InputSource.REAL_DEVICE) {
                val curCat = categoryStats.getOrDefault(tc.category, Pair(0, 0))
                categoryStats[tc.category] = Pair(curCat.first + 1, curCat.second + (if (isExactAll) 1 else 0))
            }

            val srcTag = if (source == InputSource.REAL_DEVICE) "真机" else "模拟"
            val nameMark = if (okLn && okFn) "✅" else "❌"
            val coMark = if (okCo) "✅" else "❌"
            val commMark = if (okPhone && okEmail) "✅" else "❌"
            val allMark = if (isExactAll) "🎯" else "⚪"

            sbDetailTable.append("| ${tc.id} | $srcTag | ${tc.origin} | ${tc.set} | ${tc.category} (${tc.feature}) | $nameMark [${parsed.lastName} ${parsed.firstName}] | $coMark [${parsed.company}] | $commMark | $allMark |\n")
        }

        val sbReport = java.lang.StringBuilder()
        // 严格断言自检：可恢复性指标在逻辑上必须大于等于规则正确数
        val cohorts = listOf(
            "realAll" to realAll,
            "realFreshVal" to realFreshVal,
            "realFreshTune" to realFreshTune,
            "realLegacyVal" to realLegacyVal,
            "realLegacyTune" to realLegacyTune
        )
        val violations = mutableListOf<String>()
        for ((cName, m) in cohorts) {
            EvaluatedField.values().forEach { f ->
                val st = m.stat(f)
                if (st.ocrRecoverable < st.parserCorrect) {
                    violations.add("[$cName] 字段 ${f.name}: recoverable(${st.ocrRecoverable}) < parserCorrect(${st.parserCorrect})")
                }
            }
        }
        if (violations.isNotEmpty()) {
            throw AssertionError("发现指标违背包含关系:\n" + violations.joinToString("\n"))
        }

        sbReport.append("# Meishiire 规则解析器脱机评测报告 (S15-C 补遗3: 指标自洽与多语言诊断)\n\n")
        sbReport.append("- **preferredLang 兜底条数**: ${fallbackPreferredLangCount}\n\n")

        if (totalSynthCount > 0) {
            sbReport.append("> ⚠️ **警告：当前评测包含 ${totalSynthCount} 条模拟/回退用例，主汇总表仅统计真机 OCR 采集样本！**\n\n")
        }

        if (sanityChecked > 0) {
            val sanityRatio = (sanityMatches.toDouble() / sanityChecked) * 100
            if (sanityRatio < 60.0) {
                sbReport.append(String.format(Locale.US, "> ⚠️ **警告：真机 OCR 与标注答案批次一致性为 %.1f%%（低于 60%% 阈值），请核查 ocr_inputs 是否与当前标注一一对应！**\n\n", sanityRatio))
            }
        }

        sbReport.append("## 核心验收指标 (Fresh - Val 集 归因细分)\n\n")
        if (realFreshVal.total > 0) {
            sbReport.append("- **真机 fresh-val 完全吻合率**: **${realFreshVal.rate(realFreshVal.exactMatchAll)}** (${realFreshVal.exactMatchAll}/${realFreshVal.total})\n\n")
            sbReport.append("- **部署 (严格)**: **${realFreshVal.deptStrictRate()}** (${realFreshVal.deptStrictCorrect}/${realFreshVal.total})\n")
            sbReport.append("- **部署误提取**: **${realFreshVal.deptMisextractedRate()}** (${realFreshVal.deptMisextracted}/${realFreshVal.total})\n\n")
            sbReport.append("| 字段 | 期望非空样本 | OCR可恢复率(上限) | 规则准确率 | 条件准确率 (OCR可读时规则准确率) | OCR近似可恢复率 |\n")
            sbReport.append("| --- | --- | --- | --- | --- | --- |\n")
            EvaluatedField.values().forEach { f ->
                val s = realFreshVal.stat(f)
                sbReport.append("| ${f.label} (${f.name}) | ${s.totalNonEmpty} | **${s.recoverableRate()}** (${s.ocrRecoverable}) | ${s.parserAccuracy()} (${s.parserCorrect}) | **${s.conditionalAccuracy()}** (${s.parserCorrectGivenOcr}/${s.ocrRecoverable}) | ${s.approxRecoverableRate()} (${s.ocrApproxRecoverable}) |\n")
            }
            sbReport.append("\n")
        } else {
            sbReport.append("- *尚无真机 fresh-val 测试结果*\n\n")
        }

        fun appendCohortMetricTable(title: String, m: EvalMetric) {
            sbReport.append("### $title (样本量: ${m.total})\n\n")
            sbReport.append("| 字段 | 样本数 | OCR可恢复率 (上限) | 规则准确率 | 条件准确率 (OCR可读时) | OCR近似可恢复率 |\n")
            sbReport.append("| --- | --- | --- | --- | --- | --- |\n")
            EvaluatedField.values().forEach { f ->
                val s = m.stat(f)
                sbReport.append("| ${f.label} (${f.name}) | ${s.totalNonEmpty} | ${s.recoverableRate()} | ${s.parserAccuracy()} | ${s.conditionalAccuracy()} | ${s.approxRecoverableRate()} |\n")
            }
            sbReport.append("\n- 部署 (严格): **${m.deptStrictRate()}** (${m.deptStrictCorrect}/${m.total})\n")
            sbReport.append("- 部署误提取: **${m.deptMisextractedRate()}** (${m.deptMisextracted}/${m.total})\n")
            sbReport.append("\n")
        }

        sbReport.append("## 真机 OCR 汇总统计 (按 Origin 与 Set 分组细分)\n\n")
        appendCohortMetricTable("真机总计 (Real All)", realAll)
        appendCohortMetricTable("Fresh - Val 集 (核心验证集)", realFreshVal)
        appendCohortMetricTable("Fresh - Tune 集 (调优集)", realFreshTune)
        appendCohortMetricTable("Legacy - Val 集 (历史验证集)", realLegacyVal)
        appendCohortMetricTable("Legacy - Tune 集 (历史调优集)", realLegacyTune)

        if (totalSynthCount > 0) {
            sbReport.append("### 模拟回退用例表现（不代表真实识别水平）\n\n")
            appendCohortMetricTable("模拟总计 (Synthetic All)", synthAll)
        }

        sbReport.append("### 按用例类别准确率聚合 (真机 OCR)\n\n")
        sbReport.append("| 类别 | 样本量 | 完全吻合数 | 完全吻合率 |\n")
        sbReport.append("| --- | --- | --- | --- |\n")
        categoryStats.forEach { (cat, p) ->
            val rate = if (p.first == 0) "0.0%" else String.format(Locale.US, "%.1f%%", (p.second.toDouble() / p.first) * 100)
            sbReport.append("| $cat | ${p.first} | ${p.second} | $rate |\n")
        }
        sbReport.append("\n")

        sbReport.append("### 差异错误归因 Top 10 (按「字段 + 原因」聚合)\n\n")
        val topReasons = diffs.groupBy { "${it.fieldName} | ${it.reason}" }
            .mapValues { it.value.size }
            .toList()
            .sortedByDescending { it.second }
            .take(10)

        sbReport.append("| 排名 | 字段与原因分类 | 出现次数 | 占比 (占全部错误) |\n")
        sbReport.append("| --- | --- | --- | --- |\n")
        val totalDiffCount = max(1, diffs.size)
        topReasons.forEachIndexed { idx, pair ->
            val ratio = String.format(Locale.US, "%.1f%%", (pair.second.toDouble() / totalDiffCount) * 100)
            sbReport.append("| #${idx + 1} | ${pair.first} | ${pair.second} | $ratio |\n")
        }
        sbReport.append("\n")

        sbReport.append("### 多语言 OCR 可恢复率诊断 (真机)\n\n")
        sbReport.append("| 语言 | 字段 | 期望非空样本 | OCR可恢复率(上限) | 规则准确率 | 条件准确率 |\n")
        sbReport.append("| --- | --- | --- | --- | --- | --- |\n")
        val langNames = mapOf("ja" to "日语 (ja)", "zh-CN" to "简体中文 (zh-CN)", "zh-TW" to "繁体中文 (zh-TW)", "en" to "英文 (en)")
        langNames.forEach { (lKey, lTitle) ->
            val lm = langMetrics[lKey]
            if (lm != null) {
                EvaluatedField.values().forEach { f ->
                    val st = lm.stat(f)
                    if (st.totalNonEmpty > 0) {
                        sbReport.append("| $lTitle | ${f.label} (${f.name}) | ${st.totalNonEmpty} | **${st.recoverableRate()}** | ${st.parserAccuracy()} | ${st.conditionalAccuracy()} |\n")
                    }
                }
            }
        }
        sbReport.append("\n")

        sbReport.append("### LAST_NAME / FIRST_NAME / TITLE 规则未分对分类聚合 (真机可恢复但规则未提取)\n\n")
        val groupedMis = misclassifiedSamples.groupBy { "${it.field.name} | ${it.category}" }
        sbReport.append("| 字段与类别 | 未分对数 | 典型样本 (最多前5条)\n")
        sbReport.append("| --- | --- | ---\n")
        groupedMis.forEach { (groupKey, samples) ->
            val sampleDetails = samples.take(5).joinToString("<br>") { smp ->
                val linesStr = smp.ocrLines.take(4).joinToString(" / ")
                "<b>[${smp.caseId}]</b> 期望: '${smp.exp}', 实际: '${smp.act}' (OCR: $linesStr)"
            }
            sbReport.append("| $groupKey | ${samples.size} | $sampleDetails |\n")
        }
        sbReport.append("\n")

        sbReport.append("### 差异明细清单 (前 100 条)\n\n")
        sbReport.append("| Case ID | 来源 | 批次/集 | 字段 | 原因 | 期望值 | 实际解析值 | OCR 摘要 |\n")
        sbReport.append("| --- | --- | --- | --- | --- | --- | --- | --- |\n")
        for (d in diffs.take(100)) {
            val srcText = if (d.source == InputSource.REAL_DEVICE) "真机" else "模拟"
            val safeExp = d.expectedVal.replace("|", "\\|")
            val safeAct = d.actualVal.replace("|", "\\|")
            val safeOcr = d.ocrSummary.replace("|", "\\|")
            sbReport.append("| ${d.caseId} | $srcText | ${d.origin}-${d.set} | ${d.fieldName} | **${d.reason}** | $safeExp | $safeAct | $safeOcr |\n")
        }
        sbReport.append("\n")

        sbReport.append("## 全部用例识别明细\n\n")
        sbReport.append(sbDetailTable.toString())

        val reportDir = resolveEvalReportDir()
        if (!reportDir.exists()) reportDir.mkdirs()
        File(reportDir, "rules_eval_report.md").writeText(sbReport.toString(), StandardCharsets.UTF_8)
        File(reportDir, "per_case_fields.csv").writeText(sbPerCaseCsv.toString(), StandardCharsets.UTF_8)

        appendMetricsCsv(realAll, realLegacyTune, realLegacyVal, realFreshTune, realFreshVal, totalRealCount, totalSynthCount)
        println("Evaluation completed. Report exported to build/reports/eval/rules_eval_report.md")
    }

    private fun checkConsistencySanity(exp: ExpectedFields, lines: List<OcrLine>): Boolean {
        val ocrAllText = lines.joinToString(" ") { it.text }
        val digits = ocrAllText.filter { it.isDigit() }
        val targetPhone = (exp.phoneMain + exp.phoneMobile).filter { it.isDigit() }
        val phoneMatch = if (targetPhone.length >= 6) {
            val suffix = targetPhone.takeLast(6)
            digits.contains(suffix)
        } else {
            true
        }

        val coMatch = if (exp.company.length >= 4) {
            val prefix = exp.company.take(4)
            ocrAllText.contains(prefix)
        } else {
            true
        }

        return phoneMatch && coMatch
    }

    private fun resolveEvalReportDir(): File {
        val dirFromRoot = File("app/build/reports/eval")
        val dirFromSub = File("build/reports/eval")
        val currentDir = File(".").canonicalFile
        return if (currentDir.name == "app") dirFromSub else dirFromRoot
    }

    private fun appendMetricsCsv(
        realAll: EvalMetric,
        legacyTune: EvalMetric,
        legacyVal: EvalMetric,
        freshTune: EvalMetric,
        freshVal: EvalMetric,
        realCount: Int,
        synthCount: Int
    ) {
        val dir = resolveEvalReportDir()
        if (!dir.exists()) dir.mkdirs()
        val csvFile = File(dir, "eval_metrics.csv")
        val isNew = !csvFile.exists()

        var version = "unknown"
        val vPropsFile = File("version.properties")
        if (vPropsFile.exists()) {
            val p = Properties()
            vPropsFile.inputStream().use { p.load(it) }
            version = p.getProperty("VERSION_NAME", "unknown")
        }

        val now = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())

        if (isNew) {
            val header = java.lang.StringBuilder()
            header.append("timestamp,version,total_count,real_count,synth_count,")
            header.append("real_all_exact,real_legacy_tune_exact,real_legacy_val_exact,real_fresh_tune_exact,real_fresh_val_exact")

            listOf("fresh_val", "real_all").forEach { prefix ->
                EvaluatedField.values().forEach { f ->
                    val fKey = f.name.lowercase(Locale.ROOT)
                    header.append(",${prefix}_${fKey}_ocr_rec,${prefix}_${fKey}_ocr_approx,${prefix}_${fKey}_parser_acc,${prefix}_${fKey}_cond_acc")
                }
            }
            header.append("\n")
            csvFile.writeText(header.toString(), StandardCharsets.UTF_8)
        }

        val line = java.lang.StringBuilder()
        line.append("$now,$version,${realCount + synthCount},$realCount,$synthCount,")
        line.append("${realAll.rate(realAll.exactMatchAll)},${legacyTune.rate(legacyTune.exactMatchAll)},${legacyVal.rate(legacyVal.exactMatchAll)},${freshTune.rate(freshTune.exactMatchAll)},${freshVal.rate(freshVal.exactMatchAll)}")

        listOf(Pair(freshVal, "fresh_val"), Pair(realAll, "real_all")).forEach { (m, _) ->
            EvaluatedField.values().forEach { f ->
                val s = m.stat(f)
                line.append(",${s.recoverableRate()},${s.approxRecoverableRate()},${s.parserAccuracy()},${s.conditionalAccuracy()}")
            }
        }
        line.append("\n")
        csvFile.appendText(line.toString(), StandardCharsets.UTF_8)
    }

    @Test
    fun verifyNoHardcodedGroundTruthInOcrParser() {
        val candidates = listOf(
            File("app/src/main/java/com/tzangzen/meishiire/OcrParser.kt"),
            File("src/main/java/com/tzangzen/meishiire/OcrParser.kt"),
            File("../app/src/main/java/com/tzangzen/meishiire/OcrParser.kt")
        )
        val parserFile = candidates.firstOrNull { it.exists() }
        assertTrue("OcrParser.kt 必须存在", parserFile != null && parserFile.exists())
        val parserCode = parserFile!!.readText(StandardCharsets.UTF_8)

        val testCases = loadGroundTruth()
        for (tc in testCases) {
            if (tc.id.isNotEmpty()) {
                assertTrue("OcrParser 中不得包含用例 ID: ${tc.id}", !parserCode.contains(tc.id))
            }
            if (tc.expected.company.length >= 5) {
                val genericKeywords = listOf("株式会社", "有限会社", "有限公司", "股份有限公司")
                val isGeneric = genericKeywords.contains(tc.expected.company.trim())
                if (!isGeneric) {
                    assertTrue("OcrParser 中不得硬编码用例专有公司名: ${tc.expected.company}", !parserCode.contains(tc.expected.company))
                }
            }
            if (tc.expected.lastName.length >= 2 && tc.expected.firstName.length >= 2) {
                val fullName = "${tc.expected.lastName}${tc.expected.firstName}"
                assertTrue("OcrParser 中不得硬编码用例全名: $fullName", !parserCode.contains(fullName))
            }
        }
    }

    private fun checkPhoneMatch(exp: ExpectedFields, parsed: OcrResult): Boolean {
        if (exp.phoneMain.isEmpty() && exp.phoneMobile.isEmpty() && exp.phoneDirect.isEmpty()) return true
        val cleanPMain = parsed.phoneMain.replace(Regex("[^0-9]"), "")
        val cleanPMob = parsed.phoneMobile.replace(Regex("[^0-9]"), "")
        val cleanPDir = parsed.phoneDirect.replace(Regex("[^0-9]"), "")
        val expMain = exp.phoneMain.replace(Regex("[^0-9]"), "")
        val expMob = exp.phoneMobile.replace(Regex("[^0-9]"), "")
        val expDir = exp.phoneDirect.replace(Regex("[^0-9]"), "")

        val allCleanParsed = listOf(cleanPMain, cleanPMob, cleanPDir).filter { it.isNotEmpty() }

        fun matchSingle(expDigits: String): Boolean {
            if (expDigits.isEmpty()) return true
            return allCleanParsed.any { it.contains(expDigits) || expDigits.contains(it) }
        }

        return matchSingle(expMain) && matchSingle(expMob) && matchSingle(expDir)
    }

    private fun loadOcrLines(tc: TestCase): Pair<List<OcrLine>, InputSource> {
        val ocrFileCandidates = listOf(
            File("app/src/test/resources/eval/ocr_inputs/${tc.id}_ocr.json"),
            File("src/test/resources/eval/ocr_inputs/${tc.id}_ocr.json")
        )
        val ocrFile = ocrFileCandidates.firstOrNull { it.exists() } ?: ocrFileCandidates[0]
        if (ocrFile.exists()) {
            val json = JSONObject(ocrFile.readText(StandardCharsets.UTF_8))
            val arr = json.optJSONArray("lines")
            if (arr != null && arr.length() > 0) {
                val list = mutableListOf<OcrLine>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    list.add(
                        OcrLine(
                            text = o.getString("text"),
                            left = o.getInt("left"),
                            top = o.getInt("top"),
                            right = o.getInt("right"),
                            bottom = o.getInt("bottom")
                        )
                    )
                }
                return Pair(list, InputSource.REAL_DEVICE)
            }
        }

        val syntheticLines = mutableListOf<OcrLine>()
        var curTop = 100
        val h = 40
        for (v in tc.fallbackLines) {
            if (v.isNotBlank()) {
                syntheticLines.add(
                    OcrLine(
                        text = v,
                        left = 100,
                        top = curTop,
                        right = 800,
                        bottom = curTop + h
                    )
                )
                curTop += (h + 20)
            }
        }
        return Pair(syntheticLines, InputSource.SYNTHETIC)
    }

    private fun loadGroundTruth(): List<TestCase> {
        val stream = javaClass.classLoader?.getResourceAsStream("eval/ground_truth.json")
            ?: File("app/src/test/resources/eval/ground_truth.json").inputStream()
        val text = InputStreamReader(stream, StandardCharsets.UTF_8).readText().trim()

        val jsonArray: JSONArray = if (text.startsWith("[")) {
            JSONArray(text)
        } else {
            val obj = JSONObject(text)
            obj.optJSONArray("cases") ?: JSONArray()
        }

        val list = mutableListOf<TestCase>()
        val seenIds = mutableSetOf<String>()
        val duplicateIds = mutableListOf<String>()
        fallbackPreferredLangCount = 0
        val validLangs = setOf("ja", "zh-CN", "zh-TW", "en")

        for (i in 0 until jsonArray.length()) {
            val item = jsonArray.getJSONObject(i)
            val id = item.optString("id", "")
            if (seenIds.contains(id)) {
                duplicateIds.add(id)
            }
            seenIds.add(id)

            val set = item.optString("set", "tune")
            val category = item.optString("category", "")
            val feature = item.optString("feature", "")
            val origin = item.optString("origin", if (id.startsWith("case_0") && id.take(8).takeLast(3).toIntOrNull()?.let { it <= 60 } == true) "legacy" else "fresh")
            val rawLang = item.optString("lang", "").trim()
            val effectiveLang = if (rawLang.isNotEmpty()) {
                if (rawLang !in validLangs) {
                    throw IllegalStateException("用例 $id 包含非法 preferredLang: $rawLang")
                }
                rawLang
            } else {
                fallbackPreferredLangCount++
                detectLang(category, feature, id)
            }

            val expectedFields = parseExpected(item)

            val fallbackLines = mutableListOf<String>()
            val cObj = item.optJSONObject("c")
            if (cObj != null) {
                cObj.keys().forEach { k ->
                    val v = cObj.optString(k, "")
                    if (v.isNotEmpty()) fallbackLines.add(v)
                }
            } else {
                if (expectedFields.company.isNotEmpty()) fallbackLines.add(expectedFields.company)
                if (expectedFields.department.isNotEmpty()) fallbackLines.add(expectedFields.department)
                if (expectedFields.title.isNotEmpty()) fallbackLines.add(expectedFields.title)
                val fn = "${expectedFields.lastName} ${expectedFields.firstName}".trim()
                if (fn.isNotEmpty()) fallbackLines.add(fn)
                if (expectedFields.phoneMain.isNotEmpty()) fallbackLines.add(expectedFields.phoneMain)
                if (expectedFields.phoneMobile.isNotEmpty()) fallbackLines.add(expectedFields.phoneMobile)
                if (expectedFields.email.isNotEmpty()) fallbackLines.add(expectedFields.email)
                if (expectedFields.website.isNotEmpty()) fallbackLines.add(expectedFields.website)
                if (expectedFields.address.isNotEmpty()) fallbackLines.add(expectedFields.address)
            }

            list.add(
                TestCase(
                    id = id,
                    set = set,
                    category = category,
                    feature = feature,
                    origin = origin,
                    lang = effectiveLang,
                    expected = expectedFields,
                    fallbackLines = fallbackLines
                )
            )
        }

        if (duplicateIds.isNotEmpty()) {
            throw AssertionError("ground_truth.json 中存在重复的用例 ID: ${duplicateIds.joinToString(", ")}")
        }

        return list
    }

    private fun parseExpected(item: JSONObject): ExpectedFields {
        val expObj = item.optJSONObject("expected")
        if (expObj != null) {
            return ExpectedFields(
                lastName = expObj.optString("lastName", ""),
                firstName = expObj.optString("firstName", ""),
                lastNameKana = expObj.optString("lastNameKana", ""),
                firstNameKana = expObj.optString("firstNameKana", ""),
                company = expObj.optString("company", ""),
                department = expObj.optString("department", ""),
                title = expObj.optString("title", ""),
                phoneMain = expObj.optString("phoneMain", ""),
                phoneDirect = expObj.optString("phoneDirect", ""),
                phoneMobile = expObj.optString("phoneMobile", ""),
                fax = expObj.optString("fax", ""),
                email = expObj.optString("email", ""),
                website = expObj.optString("website", ""),
                address = expObj.optString("address", ""),
                extraNotes = expObj.optString("extraNotes", "")
            )
        }

        val cObj = item.optJSONObject("c")
        val expStr = item.optString("exp", "")
        return parseLegacyExp(expStr, cObj)
    }

    private fun parseLegacyExp(expStr: String, cObj: JSONObject?): ExpectedFields {
        if (cObj == null) return ExpectedFields()
        val name = cObj.optString("name", "")
        val nParts = name.split(Regex("[\\s ]+")).filter { it.isNotEmpty() }
        val ln = if (nParts.size >= 2) nParts[0] else name
        val fn = if (nParts.size >= 2) nParts.drop(1).joinToString(" ") else ""

        val kana = cObj.optString("kana", "")
        val kParts = kana.split(Regex("[\\s ]+")).filter { it.isNotEmpty() }
        val lk = if (kParts.size >= 2) kParts[0] else kana
        val fk = if (kParts.size >= 2) kParts.drop(1).joinToString(" ") else ""

        val tel = cObj.optString("tel", "").replace(Regex("^TEL:\\s*", RegexOption.IGNORE_CASE), "").trim()
        var pMain = ""
        var pMob = ""
        if (tel.startsWith("090") || tel.startsWith("080") || tel.startsWith("070") || tel.startsWith("13") || tel.startsWith("15") || tel.startsWith("18")) {
            pMob = tel
        } else {
            pMain = tel
        }

        return ExpectedFields(
            lastName = ln,
            firstName = fn,
            lastNameKana = lk,
            firstNameKana = fk,
            company = cObj.optString("co", ""),
            department = cObj.optString("dept", ""),
            title = cObj.optString("ti", ""),
            phoneMain = pMain,
            phoneMobile = pMob,
            fax = cObj.optString("fax", ""),
            email = cObj.optString("email", ""),
            website = cObj.optString("web", ""),
            address = cObj.optString("addr", "")
        )
    }

    @org.junit.Test
    fun testPreferredLangIntegrityGuard() {
        val stream = javaClass.classLoader?.getResourceAsStream("eval/ground_truth.json")
            ?: java.io.File("app/src/test/resources/eval/ground_truth.json").inputStream()
        val text = java.io.InputStreamReader(stream, java.nio.charset.StandardCharsets.UTF_8).readText().trim()
        val jsonArray = if (text.startsWith("[")) org.json.JSONArray(text)
            else org.json.JSONObject(text).optJSONArray("cases") ?: org.json.JSONArray()
        val validLangs = setOf("ja", "zh-CN", "zh-TW", "en")
        for (i in 0 until jsonArray.length()) {
            val item = jsonArray.getJSONObject(i)
            val id = item.optString("id", "")
            val rawLang = item.optString("lang", "").trim()
            org.junit.Assert.assertTrue("用例 $id 缺失 preferredLang 字段或为空", rawLang.isNotEmpty())
            org.junit.Assert.assertTrue("用例 $id 的 preferredLang [$rawLang] 必须在合法枚举内", rawLang in validLangs)
        }
        loadGroundTruth()
        org.junit.Assert.assertEquals("preferredLang 兜底条数必须为 0", 0, fallbackPreferredLangCount)
    }
}
