package com.tzangzen.meishiire.parser

import com.tzangzen.meishiire.OcrLine
import com.tzangzen.meishiire.OcrParser
import com.tzangzen.meishiire.OcrResult
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume
import org.junit.Test
import java.io.File
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.Locale

/**
 * P53 新库（s53）规则解析基线评测测试。
 *
 * 通过环境变量 `P53_GT`、`P53_OCR`、`P53_OUT`、`P53_SETS` 控制；
 * 默认跳过，防止影响常规 `./gradlew testDebugUnitTest`。
 */
class P53BaselineEvalTest {

    data class P53Case(
        val id: String,
        val set: String,
        val lang: String,
        val templateId: String,
        val features: List<String>,
        val expected: RulesEvaluationTest.ExpectedFields
    )

    data class FieldEvalOutcome(
        val field: RulesEvaluationTest.EvaluatedField,
        val csvFieldName: String,
        val expected: String,
        val actual: String,
        val ocrRecoverable: Boolean,
        val correct: Boolean
    ) {
        val expectedNonEmpty: Boolean get() = expected.isNotEmpty()
        val misextracted: Boolean get() = expected.isEmpty() && actual.isNotEmpty()
    }

    private class P53FieldStats {
        var totalNonEmpty: Int = 0
        var ocrRecoverable: Int = 0
        var parserCorrect: Int = 0
        var parserCorrectGivenOcr: Int = 0
        var totalEmpty: Int = 0
        var misextracted: Int = 0

        fun record(outcome: FieldEvalOutcome) {
            if (outcome.expectedNonEmpty) {
                totalNonEmpty++
                if (outcome.ocrRecoverable) ocrRecoverable++
                if (outcome.correct) {
                    parserCorrect++
                    if (outcome.ocrRecoverable) parserCorrectGivenOcr++
                }
            } else {
                totalEmpty++
                if (outcome.misextracted) misextracted++
            }
        }

        fun recoverableRate(): String = formatRate(ocrRecoverable, totalNonEmpty)
        fun absAccuracy(): String = formatRate(parserCorrect, totalNonEmpty)
        fun condAccuracy(): String = formatRate(parserCorrectGivenOcr, ocrRecoverable)
    }

    private class P53CohortStats {
        var totalCases: Int = 0
        var exactMatchAll: Int = 0
        var nameBothNonEmptyOrEither: Int = 0
        var nameBothCorrect: Int = 0
        val fields: Map<RulesEvaluationTest.EvaluatedField, P53FieldStats> =
            EVAL_FIELDS.associate { it.first to P53FieldStats() }

        fun recordCase(outcomes: List<FieldEvalOutcome>) {
            totalCases++
            if (outcomes.all { it.correct }) exactMatchAll++

            val lnOutcome = outcomes.first { it.field == RulesEvaluationTest.EvaluatedField.LAST_NAME }
            val fnOutcome = outcomes.first { it.field == RulesEvaluationTest.EvaluatedField.FIRST_NAME }
            if (lnOutcome.expectedNonEmpty || fnOutcome.expectedNonEmpty) {
                nameBothNonEmptyOrEither++
                if (lnOutcome.correct && fnOutcome.correct) nameBothCorrect++
            }

            outcomes.forEach { fields.getValue(it.field).record(it) }
        }

        fun exactMatchRate(): String = formatRate(exactMatchAll, totalCases)
        fun nameAbsAccuracy(): String = formatRate(nameBothCorrect, nameBothNonEmptyOrEither)
        fun fieldAbsAccuracy(field: RulesEvaluationTest.EvaluatedField): String {
            val s = fields.getValue(field)
            return formatRate(s.parserCorrect, s.totalNonEmpty)
        }
    }

    private data class ErrorDetail(
        val caseId: String,
        val lang: String,
        val field: RulesEvaluationTest.EvaluatedField,
        val reason: String,
        val expected: String,
        val actual: String,
        val ocrTop6: List<String>
    )

    companion object {
        private val LANG_ORDER = listOf("ja", "zh-CN", "zh-TW", "en")
        private val LANG_LABELS = mapOf(
            "ja" to "日语 (ja)",
            "zh-CN" to "简体中文 (zh-CN)",
            "zh-TW" to "繁体中文 (zh-TW)",
            "en" to "英文 (en)"
        )

        private val EVAL_FIELDS = listOf(
            RulesEvaluationTest.EvaluatedField.LAST_NAME to "lastName",
            RulesEvaluationTest.EvaluatedField.FIRST_NAME to "firstName",
            RulesEvaluationTest.EvaluatedField.COMPANY to "company",
            RulesEvaluationTest.EvaluatedField.DEPARTMENT to "department",
            RulesEvaluationTest.EvaluatedField.TITLE to "title",
            RulesEvaluationTest.EvaluatedField.PHONE to "phone",
            RulesEvaluationTest.EvaluatedField.FAX to "fax",
            RulesEvaluationTest.EvaluatedField.EMAIL to "email",
            RulesEvaluationTest.EvaluatedField.WEBSITE to "website",
            RulesEvaluationTest.EvaluatedField.ADDRESS to "address"
        )

        private fun formatRate(num: Int, den: Int): String {
            if (den == 0) return "0.0% (0/0)"
            return String.format(Locale.US, "%.1f%% (%d/%d)", (num.toDouble() / den) * 100.0, num, den)
        }

        internal fun parseRequestedSets(setsEnv: String?): List<String> {
            val raw = if (setsEnv.isNullOrBlank()) "tune,val" else setsEnv
            val sets = raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            if (sets.isEmpty()) {
                throw IllegalArgumentException("P53_SETS 不能为空")
            }
            return sets
        }

        internal fun validateHoldoutGate(requestedSets: List<String>, allowHoldoutEnv: String?) {
            if (requestedSets.any { it.equals("holdout", ignoreCase = true) } && allowHoldoutEnv != "1") {
                throw AssertionError("holdout 集已封存：P53_SETS 包含 holdout 但 P53_ALLOW_HOLDOUT != \"1\"")
            }
        }

        internal fun normalizeForTextCompare(s: String): String =
            RulesEvaluationTest.TextNormalizer.normalizeText(s).lowercase(Locale.ROOT)

        private val POSTAL_CODE_REGEX = Regex("〒?\\d{3}[-‐‑–—―－−]?\\d{4}")
        private val PREFECTURE_PREFIX_REGEX = Regex("^(東京都|北海道|京都府|大阪府|.{2,3}県)")
        private val NUMBER_PROLONGED_SOUND_REGEX = Regex("(?<=\\d)ー|ー(?=\\d)")
        private val DASH_RUN_REGEX = Regex("[-‐‑–—―－−]+")

        internal fun normalizeAddressForCompare(s: String): String =
            normalizeForTextCompare(s)
                .replace(POSTAL_CODE_REGEX, "")
                .replace("〒", "")
                .replaceFirst(PREFECTURE_PREFIX_REGEX, "")
                .replace("丁目", "-")
                .replace("番地", "-")
                .replace("番", "-")
                .replace("号", "")
                .replace(NUMBER_PROLONGED_SOUND_REGEX, "-")
                .replace(DASH_RUN_REGEX, "-")
                .trim('-')

        internal fun evaluateField(
            field: RulesEvaluationTest.EvaluatedField,
            exp: RulesEvaluationTest.ExpectedFields,
            parsed: OcrResult
        ): Pair<Pair<String, String>, Boolean> {
            return when (field) {
                RulesEvaluationTest.EvaluatedField.LAST_NAME -> {
                    val e = exp.lastName
                    val a = parsed.lastName
                    val ok = if (e.isEmpty()) a.isEmpty() else normalizeForTextCompare(e) == normalizeForTextCompare(a)
                    (e to a) to ok
                }
                RulesEvaluationTest.EvaluatedField.FIRST_NAME -> {
                    val e = exp.firstName
                    val a = parsed.firstName
                    val ok = if (e.isEmpty()) a.isEmpty() else normalizeForTextCompare(e) == normalizeForTextCompare(a)
                    (e to a) to ok
                }
                RulesEvaluationTest.EvaluatedField.COMPANY -> {
                    val e = exp.company
                    val a = parsed.company
                    val ok = evalBidirectionalContains(e, a)
                    (e to a) to ok
                }
                RulesEvaluationTest.EvaluatedField.DEPARTMENT -> {
                    val e = exp.department
                    val a = parsed.department
                    val ok = evalBidirectionalContains(e, a)
                    (e to a) to ok
                }
                RulesEvaluationTest.EvaluatedField.TITLE -> {
                    val e = exp.title
                    val a = parsed.title
                    val ok = if (e.isEmpty()) {
                        a.isEmpty()
                    } else {
                        val eNorm = normalizeForTextCompare(e)
                        val aNorm = normalizeForTextCompare(a)
                        aNorm.isNotEmpty() && aNorm.contains(eNorm)
                    }
                    (e to a) to ok
                }
                RulesEvaluationTest.EvaluatedField.ADDRESS -> {
                    val e = exp.address
                    val a = parsed.address
                    val ok = if (e.isEmpty()) {
                        a.isEmpty()
                    } else {
                        val eAddr = normalizeAddressForCompare(e)
                        if (eAddr.isEmpty()) {
                            val eNorm = normalizeForTextCompare(e)
                            val aNorm = normalizeForTextCompare(a)
                            aNorm.isNotEmpty() && aNorm.contains(eNorm)
                        } else {
                            val aAddr = normalizeAddressForCompare(a)
                            aAddr.isNotEmpty() && aAddr.contains(eAddr)
                        }
                    }
                    (e to a) to ok
                }
                RulesEvaluationTest.EvaluatedField.PHONE -> {
                    val expList = listOf(exp.phoneMain, exp.phoneMobile, exp.phoneDirect).filter { it.isNotEmpty() }
                    val actList = listOf(parsed.phoneMain, parsed.phoneMobile, parsed.phoneDirect).filter { it.isNotEmpty() }
                    val e = expList.joinToString("/")
                    val a = actList.joinToString("/")
                    val ok = if (e.isEmpty()) {
                        a.isEmpty()
                    } else {
                        val expDigits = expList.map { RulesEvaluationTest.TextNormalizer.normalizeDigits(it) }.filter { it.isNotEmpty() }
                        val actDigits = actList.map { RulesEvaluationTest.TextNormalizer.normalizeDigits(it) }.filter { it.isNotEmpty() }
                        if (expDigits.isEmpty()) {
                            actDigits.isEmpty()
                        } else {
                            expDigits.all { ed -> actDigits.any { ad -> ad.contains(ed) || ed.contains(ad) } }
                        }
                    }
                    (e to a) to ok
                }
                RulesEvaluationTest.EvaluatedField.FAX -> {
                    val e = exp.fax
                    val a = parsed.fax
                    val ok = if (e.isEmpty()) {
                        a.isEmpty()
                    } else {
                        val ed = RulesEvaluationTest.TextNormalizer.normalizeDigits(e)
                        val ad = RulesEvaluationTest.TextNormalizer.normalizeDigits(a)
                        if (ed.isEmpty()) ad.isEmpty() else ad.isNotEmpty() && (ad.contains(ed) || ed.contains(ad))
                    }
                    (e to a) to ok
                }
                RulesEvaluationTest.EvaluatedField.EMAIL -> {
                    val e = exp.email
                    val a = parsed.email
                    val ok = if (e.isEmpty()) {
                        a.isEmpty()
                    } else {
                        val en = RulesEvaluationTest.TextNormalizer.normalizeUrlEmail(e)
                        val an = RulesEvaluationTest.TextNormalizer.normalizeUrlEmail(a)
                        an.isNotEmpty() && an == en
                    }
                    (e to a) to ok
                }
                RulesEvaluationTest.EvaluatedField.WEBSITE -> {
                    val e = exp.website
                    val a = parsed.website
                    val ok = if (e.isEmpty()) {
                        a.isEmpty()
                    } else {
                        val en = RulesEvaluationTest.TextNormalizer.normalizeUrl(e)
                        val an = RulesEvaluationTest.TextNormalizer.normalizeUrl(a)
                        if (en.isEmpty()) an.isEmpty() else an.isNotEmpty() && (an.contains(en) || en.contains(an))
                    }
                    (e to a) to ok
                }
                RulesEvaluationTest.EvaluatedField.KANA -> {
                    throw IllegalArgumentException("P53 基线评测不评估假名字段")
                }
            }
        }

        private fun evalBidirectionalContains(exp: String, act: String): Boolean {
            if (exp.isEmpty()) return act.isEmpty()
            val eNorm = normalizeForTextCompare(exp)
            val aNorm = normalizeForTextCompare(act)
            if (eNorm.isEmpty()) return aNorm.isEmpty()
            return aNorm.isNotEmpty() && (aNorm.contains(eNorm) || eNorm.contains(aNorm))
        }
    }

    @Test
    fun runP53BaselineEvaluation() {
        val gtPath = System.getenv("P53_GT")
        val ocrPath = System.getenv("P53_OCR")
        val outPath = System.getenv("P53_OUT")
        val setsEnv = System.getenv("P53_SETS")

        println("P53_GT=$gtPath")
        println("P53_OCR=$ocrPath")
        println("P53_OUT=$outPath")
        println("P53_SETS=$setsEnv")

        Assume.assumeTrue("P53_GT 未设置，跳过 P53 基线评测", !gtPath.isNullOrBlank())

        if (ocrPath.isNullOrBlank()) throw AssertionError("P53_OCR 未设置")
        if (outPath.isNullOrBlank()) throw AssertionError("P53_OUT 未设置")

        val requestedSets = parseRequestedSets(setsEnv)
        validateHoldoutGate(requestedSets, System.getenv("P53_ALLOW_HOLDOUT"))

        val gtFile = resolvePath(gtPath!!)
        if (!gtFile.exists() || !gtFile.isFile) {
            throw AssertionError("ground_truth.json 不存在: ${gtFile.absolutePath}")
        }
        val ocrDir = resolvePath(ocrPath)
        if (!ocrDir.exists() || !ocrDir.isDirectory) {
            throw AssertionError("P53_OCR 目录不存在: ${ocrDir.absolutePath}")
        }
        val outDir = resolvePath(outPath)
        if (!outDir.exists() && !outDir.mkdirs()) {
            throw AssertionError("无法创建输出目录: ${outDir.absolutePath}")
        }

        val gtBytes = gtFile.readBytes()
        val gtSha256 = sha256Hex(gtBytes)
        val casesBySet = loadFilteredGroundTruth(String(gtBytes, StandardCharsets.UTF_8), requestedSets)

        println("ground_truth_sha256=$gtSha256")
        val countSummary = requestedSets.joinToString(", ") { s -> "$s=${casesBySet[s]?.size ?: 0}" }
        println("loaded_counts=$countSummary")

        for (setName in requestedSets) {
            val cases = casesBySet[setName].orEmpty()
            evaluateAndWriteSet(
                setName = setName,
                cases = cases,
                ocrDir = ocrDir,
                outDir = outDir,
                gtSha256 = gtSha256,
                requestedSets = requestedSets
            )
        }
    }

    @Test
    fun testHoldoutRejectedWithoutAllowFlag() {
        val exNull = runCatching { validateHoldoutGate(listOf("tune", "holdout"), null) }.exceptionOrNull()
        assertTrue("未设 P53_ALLOW_HOLDOUT 时包含 holdout 必须抛出 AssertionError", exNull is AssertionError)

        val exZero = runCatching { validateHoldoutGate(listOf("holdout"), "0") }.exceptionOrNull()
        assertTrue("P53_ALLOW_HOLDOUT=0 时包含 holdout 必须抛出 AssertionError", exZero is AssertionError)

        // 不含 holdout 或显式允许时应通过
        validateHoldoutGate(listOf("tune", "val"), null)
        validateHoldoutGate(listOf("tune", "holdout"), "1")
        assertEquals(listOf("tune", "val"), parseRequestedSets(null))
        assertEquals(listOf("tune"), parseRequestedSets(" tune "))
    }

    @Test
    fun testTextNormalizationAndStrictEmptyScoring() {
        // 换行拼接的多职位、空格拼接的两行地址与全角/大小写归一化
        assertEquals(
            normalizeForTextCompare("部長\nシニアマネージャー"),
            normalizeForTextCompare("部長 シニアマネージャー")
        )
        assertEquals(
            normalizeForTextCompare("ＴＯＫＹＯ　Ｃｏｒｐ．"),
            normalizeForTextCompare("tokyo corp.")
        )
        assertEquals(
            normalizeForTextCompare("東京都渋谷区 1-2-3"),
            normalizeForTextCompare("東京都渋谷区1-2-3")
        )

        // 地址对比规范化（去邮编、开头都道府县、丁目番地号及横线归一）
        assertEquals(
            normalizeAddressForCompare("〒100-0005 東京都千代田区丸の内1-1-1 ABCビル5F"),
            normalizeAddressForCompare("千代田区丸の内1丁目1番1号ABCビル5F")
        )
        assertEquals(
            normalizeAddressForCompare("大阪府大阪市北区梅田2-4-9"),
            normalizeAddressForCompare("〒530-0001\n大阪市北区梅田2丁目4番9号")
        )
        assertFalse(normalizeAddressForCompare("東京都港区芝5-7-1") == normalizeAddressForCompare("東京都港区芝5-7-2"))
        assertTrue(normalizeAddressForCompare("東京都港区センタービル").contains("センタービル"))
        assertEquals("", normalizeAddressForCompare("〒100−0005"))

        val (_, titleMatch) = evaluateField(
            RulesEvaluationTest.EvaluatedField.TITLE,
            RulesEvaluationTest.ExpectedFields(title = "Senior\nManager"),
            OcrResult(title = "SENIOR MANAGER")
        )
        assertTrue("多职位去除空白并转小写后应匹配", titleMatch)

        val (_, addrMatch) = evaluateField(
            RulesEvaluationTest.EvaluatedField.ADDRESS,
            RulesEvaluationTest.ExpectedFields(address = "東京都港区六本木1-2-3 ビル4F"),
            OcrResult(address = "東京都港区六本木 1-2-3\nビル4f")
        )
        assertTrue("两行地址去空白并转小写后应匹配", addrMatch)

        // 期望为空的字段（含 title、address、phone）解析非空必须判错
        val (_, titleMis) = evaluateField(
            RulesEvaluationTest.EvaluatedField.TITLE,
            RulesEvaluationTest.ExpectedFields(title = ""),
            OcrResult(title = "Manager")
        )
        assertFalse("期望 title 为空而解析非空应判错", titleMis)

        val (_, addrMis) = evaluateField(
            RulesEvaluationTest.EvaluatedField.ADDRESS,
            RulesEvaluationTest.ExpectedFields(address = ""),
            OcrResult(address = "Tokyo")
        )
        assertFalse("期望 address 为空而解析非空应判错", addrMis)

        val (_, phoneMis) = evaluateField(
            RulesEvaluationTest.EvaluatedField.PHONE,
            RulesEvaluationTest.ExpectedFields(),
            OcrResult(phoneMain = "03-1234-5678")
        )
        assertFalse("期望 phone 全为空而解析非空应判错", phoneMis)

        val (_, faxEmptyParsed) = evaluateField(
            RulesEvaluationTest.EvaluatedField.FAX,
            RulesEvaluationTest.ExpectedFields(fax = "03-1234-5678"),
            OcrResult(fax = "")
        )
        assertFalse("期望 fax 非空而解析为空应判错", faxEmptyParsed)
    }

    private fun resolvePath(raw: String): File {
        return if (raw.startsWith("~/")) {
            File(System.getProperty("user.home"), raw.removePrefix("~/"))
        } else {
            File(raw)
        }
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun loadFilteredGroundTruth(jsonText: String, requestedSets: List<String>): Map<String, List<P53Case>> {
        val arr = JSONArray(jsonText.trim())
        val requestedSetLookup = requestedSets.toSet()
        val result = requestedSets.associateWith { mutableListOf<P53Case>() }
        val seenIds = mutableSetOf<String>()

        for (i in 0 until arr.length()) {
            val item = arr.getJSONObject(i)
            val id = item.optString("id", "").trim()
            if (id.isEmpty()) throw AssertionError("ground_truth 第 $i 条缺失 id")
            if (!seenIds.add(id)) throw AssertionError("ground_truth 存在重复 id: $id")

            val set = item.optString("set", "").trim()
            if (set !in requestedSetLookup) {
                // 不含 holdout 时，holdout 条目一律不读 OCR、不解析、不计入任何输出
                continue
            }

            val lang = item.optString("lang", "").trim()
            if (lang.isEmpty()) throw AssertionError("用例 $id 缺失 lang")

            val templateId = item.optString("template_id", "").trim()
            val featuresArr = item.optJSONArray("features")
            val features = mutableListOf<String>()
            if (featuresArr != null) {
                for (j in 0 until featuresArr.length()) {
                    val f = featuresArr.optString(j, "").trim()
                    if (f.isNotEmpty()) features.add(f)
                }
            }

            val expObj = item.optJSONObject("expected")
                ?: throw AssertionError("用例 $id 缺失 expected 对象")
            val expected = RulesEvaluationTest.ExpectedFields(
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

            result.getValue(set).add(
                P53Case(
                    id = id,
                    set = set,
                    lang = lang,
                    templateId = templateId,
                    features = features,
                    expected = expected
                )
            )
        }
        return result
    }

    private fun loadStrictOcrLines(tc: P53Case, ocrDir: File): List<OcrLine> {
        val ocrFile = File(ocrDir, "${tc.id}_ocr.json")
        if (!ocrFile.exists() || !ocrFile.isFile) {
            throw AssertionError("OCR 文件缺失 [${tc.id}]: ${ocrFile.absolutePath}")
        }
        val json = JSONObject(ocrFile.readText(StandardCharsets.UTF_8))
        val ocrLang = json.optString("preferred_lang", "")
        if (ocrLang != tc.lang) {
            throw AssertionError("OCR preferred_lang 不一致 [${tc.id}]: expected=${tc.lang}, actual=$ocrLang")
        }

        val expectedRecognizer = when (tc.lang) {
            "en", "ja" -> "ja"
            "zh-CN", "zh-TW" -> "Dual(zh+ja)"
            else -> throw AssertionError("未知语言 [${tc.id}]: ${tc.lang}")
        }
        val actualRecognizer = json.optString("recognizer_used", "")
        if (actualRecognizer != expectedRecognizer) {
            throw AssertionError(
                "OCR recognizer_used 不符 [${tc.id}]: lang=${tc.lang}, expected=$expectedRecognizer, actual=$actualRecognizer"
            )
        }

        val linesArr = json.optJSONArray("lines")
        if (linesArr == null || linesArr.length() == 0) {
            throw AssertionError("OCR lines 为空 [${tc.id}]: ${ocrFile.absolutePath}")
        }

        val list = ArrayList<OcrLine>(linesArr.length())
        for (i in 0 until linesArr.length()) {
            val o = linesArr.getJSONObject(i)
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
        return if (System.getenv("P53_MERGE") == "1") com.tzangzen.meishiire.util.OcrLineMerge.merge(list) else list
    }

    private fun evaluateAndWriteSet(
        setName: String,
        cases: List<P53Case>,
        ocrDir: File,
        outDir: File,
        gtSha256: String,
        requestedSets: List<String>
    ) {
        val totalStats = P53CohortStats()
        val langStats = mutableMapOf<String, P53CohortStats>()
        val langTemplateStats = mutableMapOf<Pair<String, String>, P53CohortStats>()
        val langFeatureStats = mutableMapOf<Pair<String, String>, P53CohortStats>()
        val errorCounts = mutableMapOf<String, Int>()
        val ruleFailureDetails = mutableListOf<ErrorDetail>()

        val csvSb = StringBuilder()
        csvSb.append("case_id,lang,template_id,features,field,expected,actual,ocr_recoverable,correct\n")

        for (tc in cases) {
            val lines = loadStrictOcrLines(tc, ocrDir)
            val parsed = OcrParser.parse(lines, preferredLang = tc.lang)

            val ocrRawMerged = lines.joinToString(" ") { it.text }
            val ocrNormText = RulesEvaluationTest.TextNormalizer.normalizeText(ocrRawMerged)
            val ocrDigits = RulesEvaluationTest.TextNormalizer.normalizeDigits(ocrRawMerged)
            val ocrTop6 = lines.map { it.text.trim() }.filter { it.isNotEmpty() }.take(6)

            val outcomes = EVAL_FIELDS.map { (field, csvName) ->
                val (expAct, ok) = evaluateField(field, tc.expected, parsed)
                val (expStr, actStr) = expAct
                val ocrRec = if (expStr.isEmpty()) {
                    true
                } else if (ok) {
                    true
                } else if (field == RulesEvaluationTest.EvaluatedField.PHONE) {
                    listOf(tc.expected.phoneMain, tc.expected.phoneMobile, tc.expected.phoneDirect)
                        .filter { it.isNotEmpty() }
                        .all { p -> RulesEvaluationTest.RecoverabilityChecker.checkExact(field, p, ocrNormText, ocrDigits) }
                } else if (field == RulesEvaluationTest.EvaluatedField.ADDRESS) {
                    val expAddr = normalizeAddressForCompare(expStr)
                    if (expAddr.isEmpty()) {
                        RulesEvaluationTest.RecoverabilityChecker.checkExact(field, expStr, ocrNormText, ocrDigits)
                    } else {
                        normalizeAddressForCompare(ocrRawMerged).contains(expAddr)
                    }
                } else {
                    RulesEvaluationTest.RecoverabilityChecker.checkExact(field, expStr, ocrNormText, ocrDigits)
                }
                FieldEvalOutcome(
                    field = field,
                    csvFieldName = csvName,
                    expected = expStr,
                    actual = actStr,
                    ocrRecoverable = ocrRec,
                    correct = ok
                )
            }

            totalStats.recordCase(outcomes)
            langStats.getOrPut(tc.lang) { P53CohortStats() }.recordCase(outcomes)
            langTemplateStats.getOrPut(tc.lang to tc.templateId) { P53CohortStats() }.recordCase(outcomes)

            val featList = if (tc.features.isEmpty()) listOf("(none)") else tc.features
            featList.forEach { feat ->
                langFeatureStats.getOrPut(tc.lang to feat) { P53CohortStats() }.recordCase(outcomes)
            }

            val featuresCell = tc.features.joinToString("|")
            for (o in outcomes) {
                csvSb.append(csvCell(tc.id)).append(',')
                    .append(csvCell(tc.lang)).append(',')
                    .append(csvCell(tc.templateId)).append(',')
                    .append(csvCell(featuresCell)).append(',')
                    .append(csvCell(o.csvFieldName)).append(',')
                    .append(csvCell(o.expected)).append(',')
                    .append(csvCell(o.actual)).append(',')
                    .append(csvCell(o.ocrRecoverable.toString())).append(',')
                    .append(csvCell(o.correct.toString())).append('\n')

                if (!o.correct) {
                    val reason = if (!o.ocrRecoverable) "OCR 读错" else "规则没分对"
                    val errKey = "${tc.lang} | ${o.csvFieldName} | $reason"
                    errorCounts[errKey] = (errorCounts[errKey] ?: 0) + 1
                    if (reason == "规则没分对") {
                        ruleFailureDetails.add(
                            ErrorDetail(
                                caseId = tc.id,
                                lang = tc.lang,
                                field = o.field,
                                reason = reason,
                                expected = o.expected,
                                actual = o.actual,
                                ocrTop6 = ocrTop6
                            )
                        )
                    }
                }
            }
        }

        val includeTuneDetails = (setName == "tune")
        val reportMd = buildReportMarkdown(
            setName = setName,
            gtSha256 = gtSha256,
            requestedSets = requestedSets,
            totalStats = totalStats,
            langStats = langStats,
            langTemplateStats = langTemplateStats,
            langFeatureStats = langFeatureStats,
            errorCounts = errorCounts,
            ruleFailureDetails = ruleFailureDetails,
            includeTuneDetails = includeTuneDetails
        )

        File(outDir, "p53_report_$setName.md").writeText(reportMd, StandardCharsets.UTF_8)
        File(outDir, "per_case_fields_$setName.csv").writeText(csvSb.toString(), StandardCharsets.UTF_8)
    }

    private fun buildReportMarkdown(
        setName: String,
        gtSha256: String,
        requestedSets: List<String>,
        totalStats: P53CohortStats,
        langStats: Map<String, P53CohortStats>,
        langTemplateStats: Map<Pair<String, String>, P53CohortStats>,
        langFeatureStats: Map<Pair<String, String>, P53CohortStats>,
        errorCounts: Map<String, Int>,
        ruleFailureDetails: List<ErrorDetail>,
        includeTuneDetails: Boolean
    ): String {
        val sb = StringBuilder()
        val orderedLangs = orderedLangKeys(langStats.keys)

        sb.append("# P53 规则解析基线评测报告（$setName 集）\n\n")
        sb.append("- **本次读取集合**: ${requestedSets.joinToString(", ")}\n")
        sb.append("- **本报告对应集合**: $setName（样本数: ${totalStats.totalCases}）\n")
        sb.append("- **ground_truth.json SHA-256**: `$gtSha256`\n")
        sb.append("- **与 RulesEvaluationTest 判分口径的两点差异**:\n")
        sb.append("  1. 文本类字段比较前先经 `RulesEvaluationTest.TextNormalizer.normalizeText`（全角转半角并去掉全部空白）再 `lowercase(Locale.ROOT)`（适配 `\\n` 拼接多职位、空格拼接两行地址）；地址另去邮编、开头都道府县，丁目番地号统一为 -（R2-T1）。\n")
        sb.append("  2. 期望为空的字段（含 `title`、`address`、`phone`）要求解析结果也必须为空，否则判错并单列计入「误提取」；完全吻合按全部 10 个字段（姓、名、公司、部门、职位、电话、传真、邮箱、网址、地址；不含假名）均正确统计。\n\n")

        // a. 总表
        sb.append("## a. 总表\n\n")
        sb.append("| 语言 | 样本数 | 完全吻合数 | 完全吻合率 |\n")
        sb.append("| --- | --- | --- | --- |\n")
        for (lang in orderedLangs) {
            val st = langStats.getValue(lang)
            val label = LANG_LABELS[lang] ?: lang
            sb.append("| $label | ${st.totalCases} | ${st.exactMatchAll} | ${st.exactMatchRate()} |\n")
        }
        sb.append("| **合计** | **${totalStats.totalCases}** | **${totalStats.exactMatchAll}** | **${totalStats.exactMatchRate()}** |\n\n")

        // b. 字段表
        sb.append("## b. 字段表（语言 × 字段）\n\n")
        sb.append("| 语言 | 字段 | 期望非空数 | OCR 可恢复率 | 绝对准确率 | 条件准确率 (OCR 可读时) | 误提取数 (期望为空而解析非空) |\n")
        sb.append("| --- | --- | --- | --- | --- | --- | --- |\n")
        for (lang in orderedLangs) {
            val cohort = langStats.getValue(lang)
            val label = LANG_LABELS[lang] ?: lang
            for ((field, csvName) in EVAL_FIELDS) {
                val fs = cohort.fields.getValue(field)
                sb.append(
                    "| $label | ${field.label} ($csvName) | ${fs.totalNonEmpty} | ${fs.recoverableRate()} | **${fs.absAccuracy()}** | ${fs.condAccuracy()} | ${fs.misextracted} / ${fs.totalEmpty} |\n"
                )
            }
        }
        sb.append("\n")

        // c. 语言 × 模板
        sb.append("## c. 语言 × 模板\n\n")
        sb.append("| 语言 | 模板 | 样本数 | 完全吻合率 | 部门绝对准确率 | 职位绝对准确率 | 姓绝对准确率 | 名绝对准确率 | 姓名(双全)绝对准确率 | 公司绝对准确率 |\n")
        sb.append("| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |\n")
        val sortedTemplates = langTemplateStats.entries.sortedWith(
            compareBy({ langSortIndex(it.key.first) }, { it.key.first }, { it.key.second })
        )
        for ((key, st) in sortedTemplates) {
            val (lang, tpl) = key
            sb.append(
                "| $lang | ${mdCell(tpl)} | ${st.totalCases} | ${st.exactMatchRate()} | " +
                    "${st.fieldAbsAccuracy(RulesEvaluationTest.EvaluatedField.DEPARTMENT)} | " +
                    "${st.fieldAbsAccuracy(RulesEvaluationTest.EvaluatedField.TITLE)} | " +
                    "${st.fieldAbsAccuracy(RulesEvaluationTest.EvaluatedField.LAST_NAME)} | " +
                    "${st.fieldAbsAccuracy(RulesEvaluationTest.EvaluatedField.FIRST_NAME)} | " +
                    "${st.nameAbsAccuracy()} | " +
                    "${st.fieldAbsAccuracy(RulesEvaluationTest.EvaluatedField.COMPANY)} |\n"
            )
        }
        sb.append("\n")

        // d. 错误分类 Top 30
        sb.append("## d. 错误分类（前 30 项）\n\n")
        val totalErrors = errorCounts.values.sum()
        sb.append("总错误字段实例数：$totalErrors\n\n")
        sb.append("| 排名 | 语言 \\| 字段 \\| 原因 | 出现次数 | 占全部错误比例 |\n")
        sb.append("| --- | --- | --- | --- |\n")
        val topErrors = errorCounts.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .take(30)
        topErrors.forEachIndexed { idx, entry ->
            val ratio = if (totalErrors == 0) "0.0%" else String.format(Locale.US, "%.1f%%", (entry.value.toDouble() / totalErrors) * 100.0)
            sb.append("| #${idx + 1} | ${mdCell(entry.key)} | ${entry.value} | $ratio |\n")
        }
        sb.append("\n")

        // e. 仅 tune 报告附加：语言 × features 表与规则没分对明细前 150 条
        if (includeTuneDetails) {
            sb.append("## e. 语言 × 难度特征（features）字段绝对准确率（仅 tune）\n\n")
            sb.append("| 语言 | 特征 | 样本数 | 完全吻合率 | 姓 | 名 | 公司 | 部门 | 职位 | 电话 | 传真 | 邮箱 | 网址 | 地址 |\n")
            sb.append("| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |\n")
            val sortedFeatures = langFeatureStats.entries.sortedWith(
                compareBy({ langSortIndex(it.key.first) }, { it.key.first }, { it.key.second })
            )
            for ((key, st) in sortedFeatures) {
                val (lang, feat) = key
                val fieldCols = EVAL_FIELDS.joinToString(" | ") { (f, _) -> st.fieldAbsAccuracy(f) }
                sb.append("| $lang | ${mdCell(feat)} | ${st.totalCases} | ${st.exactMatchRate()} | $fieldCols |\n")
            }
            sb.append("\n")

            sb.append("### 「规则没分对」明细（前 150 条，仅 tune）\n\n")
            sb.append("| Case ID | 语言 | 字段 | 期望 | 实际 | OCR 前 6 行 |\n")
            sb.append("| --- | --- | --- | --- | --- | --- |\n")
            for (d in ruleFailureDetails.take(150)) {
                val ocrSummary = d.ocrTop6.joinToString(" / ")
                sb.append(
                    "| ${mdCell(d.caseId)} | ${mdCell(d.lang)} | ${d.field.label} (${d.field.name}) | " +
                        "${mdCell(d.expected)} | ${mdCell(d.actual)} | ${mdCell(ocrSummary)} |\n"
                )
            }
            sb.append("\n")
        }

        return sb.toString()
    }

    private fun orderedLangKeys(keys: Set<String>): List<String> {
        val known = LANG_ORDER.filter { it in keys }
        val extra = keys.filter { it !in LANG_ORDER }.sorted()
        return known + extra
    }

    private fun langSortIndex(lang: String): Int {
        val idx = LANG_ORDER.indexOf(lang)
        return if (idx >= 0) idx else LANG_ORDER.size
    }

    private fun csvCell(value: String): String = "\"${value.replace("\"", "\"\"")}\""

    private fun mdCell(value: String): String =
        value.replace("|", "\\|").replace("\r\n", "\\n").replace("\n", "\\n").replace("\r", "")
}
