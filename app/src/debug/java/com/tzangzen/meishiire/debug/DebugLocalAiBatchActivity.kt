package com.tzangzen.meishiire.debug

import android.graphics.*
import android.os.*
import android.util.Log
import android.view.WindowManager
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.vision.common.InputImage
import com.tzangzen.meishiire.*
import com.tzangzen.meishiire.debug.LocalAiFieldCompare.Category
import com.tzangzen.meishiire.debug.LocalAiFieldCompare.NameDiffKind
import com.tzangzen.meishiire.debug.LocalAiFieldCompare.FIELDS
import com.tzangzen.meishiire.debug.LocalAiFieldCompare.norm
import com.tzangzen.meishiire.debug.LocalAiFieldCompare.normFullName
import com.tzangzen.meishiire.debug.LocalAiFieldCompare.classify
import com.tzangzen.meishiire.debug.LocalAiFieldCompare.fullNameKind
import com.tzangzen.meishiire.recognition.*
import com.tzangzen.meishiire.util.*
import kotlinx.coroutines.*
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import kotlin.coroutines.resume

class DebugLocalAiBatchActivity : AppCompatActivity() {

    private val nonEmptyCats = setOf(Category.MATCH, Category.MISSING, Category.DIFF)
    private lateinit var tv: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        tv = TextView(this).apply { textSize = 13f; setPadding(24, 24, 24, 24); text = "Starting..." }
        setContentView(ScrollView(this).apply { fitsSystemWindows = true; addView(tv) })
        val offset = intent.getIntExtra("offset", 0).coerceAtLeast(0)
        val limit = intent.getIntExtra("limit", 0).coerceAtLeast(0)
        val timeoutSec = intent.getIntExtra("timeoutSec", 15).coerceAtLeast(1)
        val pauseEvery = intent.getIntExtra("pauseEvery", 30).coerceAtLeast(0)
        val pauseSec = intent.getIntExtra("pauseSec", 120).coerceAtLeast(0)
        val retryDelaySec = intent.getIntExtra("retryDelaySec", 3).coerceAtLeast(0)
        lifecycleScope.launch { runBench(offset, limit, timeoutSec, pauseEvery, pauseSec, retryDelaySec) }
    }

    private suspend fun runBench(offset: Int, limit: Int, timeoutSec: Int, pauseEvery: Int, pauseSec: Int, retryDelaySec: Int) {
        val tsDir = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val outDir = File(getExternalFilesDir(null) ?: filesDir, "localai-bench/$tsDir").apply { mkdirs() }
        val summaryFile = File(outDir, "summary.txt")
        val startStr = nowStr()
        val statusCounts = linkedMapOf<String, Int>()
        var retried = 0
        var retryOK = 0
        val okLatencies = mutableListOf<Long>()
        val fieldCats = FIELDS.associateWith { mutableMapOf<Category, Int>() }
        val kindCounts = mutableMapOf<NameDiffKind, Int>()
        val langStats = linkedMapOf<String, IntArray>()

        fun writeSummary(end: String, total: Int) {
            summaryFile.writeText(buildString {
                appendLine("start=$startStr  end=$end")
                appendLine("params: offset=$offset limit=$limit timeoutSec=$timeoutSec total=$total pauseEvery=$pauseEvery pauseSec=$pauseSec retryDelaySec=$retryDelaySec")
                appendLine("status: " + statusCounts.entries.joinToString(" ") { "${it.key}=${it.value}" })
                appendLine("retry: retried=$retried retryOK=$retryOK")
                if (okLatencies.isEmpty()) appendLine("okLatencyMs: N/A") else {
                    val s = okLatencies.sorted(); val n = s.size
                    appendLine("okLatencyMs: n=$n median=${(s[(n - 1) / 2] + s[n / 2]) / 2L} p90=${s[((n * 9 + 9) / 10 - 1).coerceIn(0, n - 1)]}")
                }
                appendLine("fields:")
                for (f in FIELDS) {
                    val m = fieldCats[f].orEmpty(); val match = m[Category.MATCH] ?: 0
                    appendLine("  $f: ${Category.entries.joinToString(" ") { "${it.name}=${m[it] ?: 0}" }} rate=${rate(match, nonEmptyCats.sumOf { m[it] ?: 0 })}")
                }
                appendLine("fullNameKind: " + NameDiffKind.entries.joinToString(" ") { "${it.name}=${kindCounts[it] ?: 0}" })
                appendLine("byLang:")
                for ((lang, a) in langStats) appendLine("  $lang: fullName=${rate(a[0], a[1])} company=${rate(a[2], a[3])}")
            })
        }

        val available = withContext(Dispatchers.IO) {
            try { Generation.getClient().checkStatus() == FeatureStatus.AVAILABLE } catch (_: Exception) { false }
        }
        if (!available) {
            statusCounts["MODEL_UNAVAILABLE"] = 1
            withContext(Dispatchers.IO) { writeSummary(nowStr(), 0) }
            tv.text = "MODEL_UNAVAILABLE\n${summaryFile.absolutePath}"
            Log.i("LocalAiBench", "LocalAiBench DONE ${outDir.absolutePath}")
            return
        }

        val cards = withContext(Dispatchers.IO) {
            MeishiDatabaseHelper(this@DebugLocalAiBatchActivity).getAllMeishi().sortedBy { it.id }.drop(offset).let { if (limit > 0) it.take(limit) else it }
        }
        val recognizer = LocalDirectAiRecognizer { Generation.getClient() }
        val header = (listOf("id", "lang", "status", "elapsedMs") + FIELDS.flatMap { f ->
            if (f == "fullName") listOf("${f}_cat", "${f}_db", "${f}_ai", "fullName_kind") else listOf("${f}_cat", "${f}_db", "${f}_ai")
        }).joinToString("\t")
        val writer = withContext(Dispatchers.IO) { File(outDir, "detail.tsv").bufferedWriter(Charsets.UTF_8).apply { write(header); newLine(); flush() } }
        try {
            for ((idx, card) in cards.withIndex()) {
                tv.text = "Running ${idx + 1}/${cards.size} (id=${card.id})\n${outDir.absolutePath}"
                val lang = card.cardLang.orEmpty().ifBlank { CardLanguageHelper.getPreferredLanguage(this) }.replace('\t', ' ').replace('\n', ' ')
                var (status, elapsed, res) = processCard(card, lang, recognizer, timeoutSec * 1000L)
                if (status == "PARSING_FAILED") {
                    retried++
                    delay(retryDelaySec * 1000L)
                    processCard(card, lang, recognizer, timeoutSec * 1000L).let {
                        status = it.first; elapsed = it.second; res = it.third
                    }
                    if (status == "OK") retryOK++
                }
                statusCounts[status] = (statusCounts[status] ?: 0) + 1
                val cols = ArrayList<String>(50).apply { add("${card.id}"); add(lang); add(status); add("$elapsed") }
                if (status == "OK" && res != null) {
                    okLatencies.add(elapsed)
                    val dbArr = dbVals(card); val aiArr = aiVals(res)
                    val cats = arrayOfNulls<Category>(FIELDS.size); var dbFull = ""; var aiFull = ""; var kindIdx = -1
                    for (i in FIELDS.indices) {
                        val f = FIELDS[i]
                        val dbN = if (f == "fullName") normFullName(card.lastName, card.firstName) else norm(f, dbArr[i])
                        val aiN = if (f == "fullName") normFullName(res.lastName, res.firstName) else norm(f, aiArr[i])
                        val cat = classify(dbN, aiN)
                        cats[i] = cat; fieldCats[f]!![cat] = (fieldCats[f]!![cat] ?: 0) + 1
                        cols.add(cat.name); cols.add(dbN); cols.add(aiN)
                        if (f == "fullName") { dbFull = dbN; aiFull = aiN; cols.add(""); kindIdx = cols.lastIndex }
                    }
                    fullNameKind(cats[2]!!, cats[0]!!, cats[1]!!, dbFull, aiFull)?.let {
                        kindCounts[it] = (kindCounts[it] ?: 0) + 1; cols[kindIdx] = it.name
                    }
                    val ls = langStats.getOrPut(lang) { IntArray(4) }
                    if (cats[2] in nonEmptyCats) { ls[1]++; if (cats[2] == Category.MATCH) ls[0]++ }
                    if (cats[5] in nonEmptyCats) { ls[3]++; if (cats[5] == Category.MATCH) ls[2]++ }
                } else repeat(46) { cols.add("") }
                withContext(Dispatchers.IO) {
                    writer.write(cols.joinToString("\t")); writer.newLine(); writer.flush()
                    if ((idx + 1) % 50 == 0) writeSummary("(in progress)", cards.size)
                }
                if (pauseEvery > 0 && (idx + 1) % pauseEvery == 0 && idx + 1 < cards.size) {
                    tv.text = "Pausing ${pauseSec}s after ${idx + 1}/${cards.size}"
                    delay(pauseSec * 1000L)
                }
            }
        } finally { try { writer.close() } catch (_: Exception) {} }
        withContext(Dispatchers.IO) { writeSummary(nowStr(), cards.size) }
        tv.text = "DONE (${cards.size} cards)\n${summaryFile.absolutePath}"
        Log.i("LocalAiBench", "LocalAiBench DONE ${outDir.absolutePath}")
    }

    private suspend fun processCard(card: Meishi, lang: String, recognizer: LocalDirectAiRecognizer, timeoutMs: Long): Triple<String, Long, OcrResult?> {
        var bmp: Bitmap? = null; var timedOut = false
        return try {
            if (card.imagePath.isBlank() || !File(card.imagePath).exists()) return Triple("NO_IMAGE", 0L, null)
            val bitmap = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(card.imagePath) } ?: return Triple("DECODE_FAIL", 0L, null)
            bmp = bitmap
            val ocr = suspendCancellableCoroutine<Result<OcrRecognizerManager.OcrBatchOutput>> { cont ->
                OcrRecognizerManager.recognizeForReOcr(InputImage.fromBitmap(bitmap, 0), lang,
                    onSuccess = { if (cont.isActive) cont.resume(Result.success(it)) },
                    onFailure = { if (cont.isActive) cont.resume(Result.failure(it)) })
            }.getOrElse { return Triple("OCR_FAIL", 0L, null) }
            if (ocr.lines.isEmpty()) return Triple("OCR_EMPTY", 0L, null)
            val t0 = SystemClock.elapsedRealtime()
            val out = withContext(Dispatchers.Default) { withTimeoutOrNull(timeoutMs) { recognizer.recognize(RecognitionInput(bitmap, ocr.lines, ocr.rawText, lang)) } }
            val elapsed = SystemClock.elapsedRealtime() - t0
            when (out) {
                null -> { timedOut = true; Triple("TIMEOUT", elapsed, null) }
                is RecognizeOutcome.Failure -> Triple(out.errorType.name, elapsed, null)
                is RecognizeOutcome.Success -> Triple("OK", elapsed, out.result)
            }
        } catch (e: CancellationException) { throw e } catch (_: Exception) { Triple("EXCEPTION", 0L, null) }
        finally { if (!timedOut) bmp?.recycle() }
    }

    private fun rate(m: Int, n: Int) = if (n > 0) String.format(Locale.US, "%.1f%%(%d/%d)", m * 100.0 / n, m, n) else "N/A(0/0)"
    private fun nowStr() = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
    private fun dbVals(c: Meishi) = arrayOf(c.lastName, c.firstName, "", c.lastNameKana, c.firstNameKana, c.company, c.department, c.title, c.phoneMain, c.phoneDirect, c.phoneMobile, c.fax, c.email, c.website, c.address)
    private fun aiVals(r: OcrResult) = arrayOf(r.lastName, r.firstName, "", r.lastNameKana, r.firstNameKana, r.company, r.department, r.title, r.phoneMain, r.phoneDirect, r.phoneMobile, r.fax, r.email, r.website, r.address)
}
