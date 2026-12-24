package com.tzangzen.meishiire

import com.tzangzen.meishiire.recognition.RecognitionLog
import com.tzangzen.meishiire.util.EdgeToEdgeHelper

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerativeModel
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class PromptEvaluationActivity : AppCompatActivity() {

    private lateinit var tvModelInfo: TextView
    private lateinit var tvEvalStatus: TextView
    private lateinit var tvEvalResult: TextView
    private lateinit var btnRunEval: Button
    private lateinit var btnCopyReport: Button
    private lateinit var cardCopyLog: android.view.View
    private lateinit var pbEvalProgress: ProgressBar
    private var tvRecognitionLog: TextView? = null

    private var generativeModel: GenerativeModel? = null
    private var baseModelName: String = ""
    private var lastGeneratedReport: String = ""

    data class TestCase(
        val id: String,
        val note: String,
        val lines: List<OcrLine>,
        val expected: ExpectedResult
    )

    data class ExpectedResult(
        val lastName: String,
        val firstName: String,
        val company: String,
        val department: String,
        val titles: List<String>
    )

    data class StrategyScore(
        val config: AiCardParser.EvaluationConfig,
        var totalCases: Int = 0,
        var nameMatchCount: Int = 0,
        var companyMatchCount: Int = 0,
        var orgMatchCount: Int = 0,
        var totalDurationMs: Long = 0,
        var aiFallbackCount: Int = 0
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_prompt_evaluation)

        baseModelName = getString(R.string.prompt_eval_model_disconnected)
        title = getString(R.string.prompt_eval_title)

        val rootLayout = findViewById<android.view.View>(R.id.rootLayoutPromptEval) ?: findViewById(android.R.id.content)
        EdgeToEdgeHelper.applyEdgeToEdge(this, rootLayout, applyTopPadding = true, applyBottomPadding = true)

        val toolbar = findViewById<com.google.android.material.appbar.MaterialToolbar>(R.id.toolbarPromptEval)
        if (toolbar != null) {
            setSupportActionBar(toolbar)
            supportActionBar?.setDisplayHomeAsUpEnabled(true)
            supportActionBar?.title = getString(R.string.prompt_eval_title)
            toolbar.setNavigationOnClickListener { finish() }
        }

        tvModelInfo = findViewById(R.id.tvModelInfo)
        tvEvalStatus = findViewById(R.id.tvEvalStatus)
        tvEvalResult = findViewById(R.id.tvEvalResult)
        btnRunEval = findViewById(R.id.btnRunEval)
        btnCopyReport = findViewById(R.id.btnCopyReport)
        cardCopyLog = findViewById(R.id.cardCopyLog)
        pbEvalProgress = findViewById(R.id.pbEvalProgress)

        btnCopyReport.setOnClickListener {
            if (lastGeneratedReport.isNotBlank()) {
                val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("Evaluation Report", lastGeneratedReport))
                Toast.makeText(this, getString(R.string.prompt_eval_toast_report_copied), Toast.LENGTH_SHORT).show()
            }
        }

        cardCopyLog.setOnClickListener {
            copyAppLog()
        }

        val switchSimulateNoScanner = findViewById<com.google.android.material.materialswitch.MaterialSwitch>(R.id.switchSimulateNoScanner)
        switchSimulateNoScanner.isChecked = AppPreferences.isSimulateNoScanner(this)
        switchSimulateNoScanner.setOnCheckedChangeListener { _, checked ->
            AppPreferences.setSimulateNoScanner(this, checked)
        }
        findViewById<android.view.View>(R.id.cardSimulateNoScanner).setOnClickListener {
            switchSimulateNoScanner.toggle()
        }

        val cardRecognitionLog = findViewById<View>(R.id.cardRecognitionLog)
        if (!BuildConfig.DEBUG) {
            cardRecognitionLog.visibility = View.GONE
        } else {
            tvRecognitionLog = findViewById(R.id.tvRecognitionLog)
            val switchRecognitionLog = findViewById<com.google.android.material.materialswitch.MaterialSwitch>(R.id.switchRecognitionLog)
            val btnRecognitionLogCopy = findViewById<com.google.android.material.button.MaterialButton>(R.id.btnRecognitionLogCopy)
            val btnRecognitionLogClear = findViewById<com.google.android.material.button.MaterialButton>(R.id.btnRecognitionLogClear)

            switchRecognitionLog.isChecked = RecognitionLog.enabled
            switchRecognitionLog.setOnCheckedChangeListener { _, checked ->
                RecognitionLog.enabled = checked
                refreshRecognitionLog()
            }
            btnRecognitionLogCopy.setOnClickListener {
                val content = RecognitionLog.formatAll()
                if (content.isEmpty()) {
                    Toast.makeText(this, getString(R.string.prompt_eval_reclog_toast_empty), Toast.LENGTH_SHORT).show()
                } else {
                    val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("Recognition Log", content))
                    Toast.makeText(this, getString(R.string.prompt_eval_reclog_toast_copied), Toast.LENGTH_SHORT).show()
                }
            }
            btnRecognitionLogClear.setOnClickListener {
                RecognitionLog.clear()
                refreshRecognitionLog()
            }
            refreshRecognitionLog()
        }

        btnRunEval.setOnClickListener {
            runEvaluationSuite()
        }

        val btnBatchOcr = findViewById<android.widget.Button>(R.id.btnBatchOcrCollector)
        try {
            val debugClass = Class.forName("com.tzangzen.meishiire.debug.DebugBatchOcrActivity")
            btnBatchOcr.visibility = android.view.View.VISIBLE
            btnBatchOcr.setOnClickListener {
                startActivity(android.content.Intent(this, debugClass))
            }
        } catch (_: ClassNotFoundException) {
            btnBatchOcr.visibility = android.view.View.GONE
        }

        checkAndInitModel()
    }

    override fun onResume() {
        super.onResume()
        refreshRecognitionLog()
    }

    private fun refreshRecognitionLog() {
        if (!BuildConfig.DEBUG) return
        val text = RecognitionLog.formatAll()
        tvRecognitionLog?.text = text.ifEmpty { getString(R.string.prompt_eval_reclog_empty) }
    }

    private fun checkAndInitModel() {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val model = Generation.getClient()
                generativeModel = model
                baseModelName = AiCardParser.getBaseModelName(model)
                withContext(Dispatchers.Main) {
                    tvModelInfo.text = getString(R.string.prompt_eval_model_ready, baseModelName)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    tvModelInfo.text = getString(R.string.prompt_eval_model_init_failed, e.message ?: "")
                }
            }
        }
    }

    private fun runEvaluationSuite() {
        val model = generativeModel
        if (model == null) {
            Toast.makeText(this, getString(R.string.prompt_eval_toast_model_not_ready), Toast.LENGTH_LONG).show()
            return
        }

        btnRunEval.isEnabled = false
        pbEvalProgress.visibility = View.VISIBLE
        pbEvalProgress.progress = 0
        tvEvalStatus.text = getString(R.string.prompt_eval_status_loading)

        lifecycleScope.launch(Dispatchers.IO) {
            val cases = loadAllTestCases()
            if (cases.isEmpty()) {
                withContext(Dispatchers.Main) {
                    tvEvalStatus.text = getString(R.string.prompt_eval_status_no_cases)
                    btnRunEval.isEnabled = true
                    pbEvalProgress.visibility = View.GONE
                }
                return@launch
            }

            // 4 key evaluation combinations:
            // 1. ZH + 2 few-shot + unused lines only (baseline)
            // 2. EN + 2 few-shot + unused lines only (language comparison)
            // 3. ZH + 0 few-shot + unused lines only (few-shot effect)
            // 4. ZH + 2 few-shot + all valid lines (context scope comparison)
            val strategies = listOf(
                AiCardParser.EvaluationConfig(AiCardParser.PromptLang.ZH, AiCardParser.FewShotCount.TWO, AiCardParser.InputLineScope.UNUSED_ONLY),
                AiCardParser.EvaluationConfig(AiCardParser.PromptLang.EN, AiCardParser.FewShotCount.TWO, AiCardParser.InputLineScope.UNUSED_ONLY),
                AiCardParser.EvaluationConfig(AiCardParser.PromptLang.ZH, AiCardParser.FewShotCount.ZERO, AiCardParser.InputLineScope.UNUSED_ONLY),
                AiCardParser.EvaluationConfig(AiCardParser.PromptLang.ZH, AiCardParser.FewShotCount.TWO, AiCardParser.InputLineScope.ALL_VALID)
            )

            val totalSteps = cases.size * strategies.size
            var currentStep = 0
            val scores = strategies.map { StrategyScore(it, totalCases = cases.size) }

            for ((stratIdx, strategy) in strategies.withIndex()) {
                val score = scores[stratIdx]

                for (tc in cases) {
                    currentStep++
                    val progressPercent = (currentStep * 100) / totalSteps
                    withContext(Dispatchers.Main) {
                        pbEvalProgress.progress = progressPercent
                        tvEvalStatus.text = getString(
                            R.string.prompt_eval_status_running,
                            strategy.label,
                            tc.id,
                            currentStep,
                            totalSteps
                        )
                    }

                    // 1. Rule-based parsing
                    val ruleResult = OcrParser.parse(tc.lines)

                    // 2. Prepare candidate lines
                    val candidates = if (strategy.scope == AiCardParser.InputLineScope.UNUSED_ONLY) {
                        AiCardParser.extractCandidateLines(tc.lines, ruleResult)
                    } else {
                        AiCardParser.extractAllValidCandidateLines(tc.lines)
                    }

                    val finalResult = if (candidates.isEmpty()) {
                        ruleResult
                    } else {
                        val promptText = AiCardParser.buildCustomPrompt(candidates, strategy)
                        val startTime = System.currentTimeMillis()
                        try {
                            val req = generateContentRequest(TextPart(promptText)) { temperature = 0.0f }
                            val resp = model.generateContent(req)
                            val elapsed = System.currentTimeMillis() - startTime
                            score.totalDurationMs += elapsed

                            val outText = resp.candidates.firstOrNull()?.text
                            if (outText != null) {
                                val aiRaw = AiCardParser.parseJsonToOcrResult(outText, candidates, ruleResult)
                                if (aiRaw != null) {
                                    AiCardParser.mergeFieldLevel(ruleResult, aiRaw)
                                } else {
                                    score.aiFallbackCount++
                                    ruleResult
                                }
                            } else {
                                score.aiFallbackCount++
                                ruleResult
                            }
                        } catch (_: Exception) {
                            score.aiFallbackCount++
                            ruleResult
                        }
                    }

                    // 3. Score result
                    val nameMatch = (finalResult.lastName == tc.expected.lastName) &&
                            (tc.expected.firstName.isEmpty() || finalResult.firstName == tc.expected.firstName)
                    if (nameMatch) score.nameMatchCount++

                    val companyMatch = finalResult.company.replace(" ", "") == tc.expected.company.replace(" ", "")
                    if (companyMatch) score.companyMatchCount++

                    val deptOrTitleMatch = (tc.expected.department.isNotEmpty() && finalResult.department == tc.expected.department) ||
                            (tc.expected.titles.isNotEmpty() && tc.expected.titles.any { finalResult.title.contains(it) })
                    if (deptOrTitleMatch) score.orgMatchCount++
                }
            }

            val report = buildReportString(baseModelName, cases.size, scores)
            lastGeneratedReport = report

            withContext(Dispatchers.Main) {
                pbEvalProgress.visibility = View.GONE
                tvEvalStatus.text = getString(R.string.prompt_eval_status_done)
                tvEvalResult.text = report
                btnRunEval.isEnabled = true
            }
        }
    }

    private fun buildReportString(
        modelName: String,
        caseCount: Int,
        scores: List<StrategyScore>
    ): String {
        val sb = StringBuilder()
        sb.appendLine("==========================================")
        sb.appendLine("       Gemini Nano 调优评估报告")
        sb.appendLine("==========================================")
        sb.appendLine("底座模型: $modelName")
        sb.appendLine("评估样本数: $caseCount")
        sb.appendLine("------------------------------------------")

        for (s in scores) {
            val nameAcc = (s.nameMatchCount * 100.0) / s.totalCases
            val compAcc = (s.companyMatchCount * 100.0) / s.totalCases
            val orgAcc = (s.orgMatchCount * 100.0) / s.totalCases
            val avgTime = if (s.totalCases > 0) s.totalDurationMs / s.totalCases else 0

            sb.appendLine("【策略: ${s.config.label}】")
            sb.appendLine("  * 姓名准确率:   ${String.format("%.1f", nameAcc)}% (${s.nameMatchCount}/${s.totalCases})")
            sb.appendLine("  * 公司名准确率: ${String.format("%.1f", compAcc)}% (${s.companyMatchCount}/${s.totalCases})")
            sb.appendLine("  * 组织/职位率:  ${String.format("%.1f", orgAcc)}% (${s.orgMatchCount}/${s.totalCases})")
            sb.appendLine("  * 平均推理耗时: ${avgTime}ms")
            sb.appendLine("  * 异常回退次数: ${s.aiFallbackCount}")
            sb.appendLine()
        }

        sb.appendLine("------------------------------------------")
        sb.appendLine("【说明与限制提醒】")
        sb.appendLine("1. 样本规模: 当前全量用例为二十余条，覆盖基础版式但规模有限，统计结果具阶段性参考价值。")
        sb.appendLine("2. 设备与版本差异: 各机型搭载的 AICore / Gemini Nano 底座版本不同，当前最佳组合针对本机运行环境。")
        return sb.toString()
    }

    private fun loadAllTestCases(): List<TestCase> {
        val list = mutableListOf<TestCase>()
        val files = listOf("ocr_cases.json", "ocr_name_cases.json")
        for (f in files) {
            try {
                assets.open(f).bufferedReader().use { r ->
                    val root = JSONObject(r.readText())
                    val casesArr = root.optJSONArray("cases") ?: JSONArray()
                    for (i in 0 until casesArr.length()) {
                        val obj = casesArr.getJSONObject(i)
                        val id = obj.optString("id", "case_$i")
                        val note = obj.optString("note", "")
                        val linesArr = obj.optJSONArray("lines") ?: JSONArray()
                        val lines = mutableListOf<OcrLine>()
                        for (j in 0 until linesArr.length()) {
                            val lObj = linesArr.getJSONObject(j)
                            val h = lObj.optInt("h", 20)
                            val t = lObj.optInt("top", j * 30)
                            val b = lObj.optInt("bottom", t + h)
                            lines.add(
                                OcrLine(
                                    text = lObj.optString("text", ""),
                                    top = t,
                                    bottom = b
                                )
                            )
                        }

                        val expObj = obj.optJSONObject("expected") ?: JSONObject()
                        val titlesList = mutableListOf<String>()
                        val tArr = expObj.optJSONArray("titles")
                        if (tArr != null) {
                            for (k in 0 until tArr.length()) {
                                titlesList.add(tArr.getString(k))
                            }
                        }

                        val expected = ExpectedResult(
                            lastName = expObj.optString("lastName", ""),
                            firstName = expObj.optString("firstName", ""),
                            company = expObj.optString("company", ""),
                            department = expObj.optString("department", ""),
                            titles = titlesList
                        )
                        list.add(TestCase(id, note, lines, expected))
                    }
                }
            } catch (_: Exception) {}
        }
        return list
    }

    override fun onCreateOptionsMenu(menu: android.view.Menu?): Boolean {
        menuInflater.inflate(R.menu.menu_prompt_evaluation, menu)
        return true
    }

    override fun onOptionsItemSelected(item: android.view.MenuItem): Boolean {
        return when (item.itemId) {
            android.R.id.home -> {
                finish()
                true
            }
            R.id.action_disable_dev_mode -> {
                AppPreferences.setDeveloperModeUnlocked(this, false)
                Toast.makeText(applicationContext, getString(R.string.toast_dev_mode_disabled), Toast.LENGTH_SHORT).show()
                finish()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun copyAppLog() {
        cardCopyLog.isEnabled = false
        try {
            Thread {
                var process: Process? = null
                var output = ""
                var succeeded = false
                var empty = false
                try {
                    val pid = android.os.Process.myPid()
                    val proc = ProcessBuilder("logcat", "-d", "-t", "500", "--pid=$pid", "*:W").start()
                    process = proc
                    val stdoutRef = java.util.concurrent.atomic.AtomicReference("")
                    val readerThread = Thread {
                        try {
                            proc.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                                stdoutRef.set(reader.readText())
                            }
                        } catch (_: Exception) {
                        }
                    }
                    readerThread.start()
                    val finished = proc.waitFor(10, TimeUnit.SECONDS)
                    if (!finished) {
                        proc.destroyForcibly()
                    } else if (proc.exitValue() == 0) {
                        readerThread.join(1000)
                        output = stdoutRef.get()
                        succeeded = output.isNotBlank()
                        empty = !succeeded
                    }
                } catch (_: Exception) {
                    succeeded = false
                } finally {
                    try {
                        process?.destroyForcibly()
                    } catch (_: Exception) {
                    }
                }

                runOnUiThread {
                    cardCopyLog.isEnabled = true
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    try {
                        if (succeeded) {
                            val content = "${getString(R.string.prompt_eval_log_sensitive_warning)}\n$output"
                            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("App Log", content))
                            Toast.makeText(this, getString(R.string.prompt_eval_toast_log_copied), Toast.LENGTH_SHORT).show()
                        } else if (empty) {
                            Toast.makeText(this, getString(R.string.prompt_eval_toast_log_empty), Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(this, getString(R.string.prompt_eval_toast_log_failed), Toast.LENGTH_SHORT).show()
                        }
                    } catch (_: Exception) {
                        Toast.makeText(this, getString(R.string.prompt_eval_toast_log_failed), Toast.LENGTH_SHORT).show()
                    }
                }
            }.start()
        } catch (_: Exception) {
            cardCopyLog.isEnabled = true
            Toast.makeText(this, getString(R.string.prompt_eval_toast_log_failed), Toast.LENGTH_SHORT).show()
        }
    }
}
