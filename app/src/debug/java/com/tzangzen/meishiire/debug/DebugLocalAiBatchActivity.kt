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
import com.google.mlkit.genai.prompt.GenerativeModel
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.tzangzen.meishiire.*
import com.tzangzen.meishiire.debug.LocalAiFieldCompare.Category
import com.tzangzen.meishiire.debug.LocalAiFieldCompare.NameDiffKind
import com.tzangzen.meishiire.debug.LocalAiFieldCompare.FIELDS
import com.tzangzen.meishiire.debug.LocalAiFieldCompare.norm
import com.tzangzen.meishiire.debug.LocalAiFieldCompare.normFullName
import com.tzangzen.meishiire.debug.LocalAiFieldCompare.classify
import com.tzangzen.meishiire.debug.LocalAiFieldCompare.fullNameKind
import com.tzangzen.meishiire.parser.NameGuard
import com.tzangzen.meishiire.util.*
import com.tzangzen.meishiire.util.PpocrEngine
import kotlinx.coroutines.*
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import kotlin.coroutines.resume

class DebugLocalAiBatchActivity : AppCompatActivity() {

    private data class CardRun(val status: String, val elapsedMs: Long, val result: OcrResult?, val ocrText: String, val raw: String?)

    private val nonEmptyCats = setOf(Category.MATCH, Category.MISSING, Category.DIFF)
    private lateinit var tv: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        tv = TextView(this).apply { textSize = 13f; setPadding(24, 24, 24, 24); text = "Starting..." }
        setContentView(ScrollView(this).apply { fitsSystemWindows = true; addView(tv) })
        val run = intent.getBooleanExtra("run", false)
        if (!run) {
            tv.text = "空闲：未开跑。启动批测请加 --ez run true"
            return
        }
        val offset = intent.getIntExtra("offset", 0).coerceAtLeast(0)
        val limit = intent.getIntExtra("limit", 0).coerceAtLeast(0)
        val ocrDump = intent.getBooleanExtra("ocrDump", false)
        val zoomDump = intent.getBooleanExtra("zoomDump", false)
        val idsRaw = intent.getStringExtra("ids").orEmpty()
        val ids = idsRaw.split(',').mapNotNull { it.trim().toLongOrNull() }.toSet()
        when {
            ocrDump && zoomDump -> tv.text = "ERROR: ocrDump and zoomDump are mutually exclusive"
            ocrDump -> lifecycleScope.launch { runOcrDump(offset, limit, ids, idsRaw.isNotBlank()) }
            zoomDump -> lifecycleScope.launch { runZoomDump(offset, limit, ids, idsRaw.isNotBlank()) }
            else -> {
                val timeoutSec = intent.getIntExtra("timeoutSec", 15).coerceAtLeast(1)
                val pauseEvery = intent.getIntExtra("pauseEvery", 30).coerceAtLeast(0)
                val pauseSec = intent.getIntExtra("pauseSec", 120).coerceAtLeast(0)
                val retryDelaySec = intent.getIntExtra("retryDelaySec", 3).coerceAtLeast(0)
                val promptVariant = intent.getStringExtra("promptVariant") ?: "default"
                val imgDir = intent.getStringExtra("imgDir").orEmpty()
                NameGuard.enabled = intent.getBooleanExtra("nameGuard", true)
                lifecycleScope.launch { runBench(offset, limit, timeoutSec, pauseEvery, pauseSec, retryDelaySec, promptVariant, ids, imgDir) }
            }
        }
    }

    private suspend fun runBench(offset: Int, limit: Int, timeoutSec: Int, pauseEvery: Int, pauseSec: Int, retryDelaySec: Int, variant: String, ids: Set<Long> = emptySet(), imgDir: String = "") {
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

        var systemText: String? = null

        fun writeSummary(end: String, total: Int) {
            summaryFile.writeText(buildString {
                appendLine("start=$startStr  end=$end")
                appendLine("params: offset=$offset limit=$limit timeoutSec=$timeoutSec total=$total pauseEvery=$pauseEvery pauseSec=$pauseSec retryDelaySec=$retryDelaySec promptVariant=$variant promptChars=${systemText?.length ?: 0}" + (if (ids.isNotEmpty()) " ids=${ids.size}" else "") + (if (imgDir.isNotBlank()) " imgDir=$imgDir" else ""))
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

        systemText = withContext(Dispatchers.IO) {
            try {
                DebugDirectParser.resolveSystemText(variant) {
                    assets.open("$variant.txt").bufferedReader(Charsets.UTF_8).use { it.readText() }
                }?.takeIf { it.length >= 1000 }
            } catch (_: Exception) { null }
        }
        val activeSystemText = systemText
        if (activeSystemText == null) {
            statusCounts["BAD_VARIANT"] = 1
            withContext(Dispatchers.IO) { writeSummary(nowStr(), 0) }
            tv.text = "BAD_VARIANT\n${summaryFile.absolutePath}"
            Log.i("LocalAiBench", "LocalAiBench DONE ${outDir.absolutePath}")
            return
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
            val base = if (imgDir.isNotBlank()) {
                loadCardsFromDir(File(imgDir))
            } else {
                MeishiDatabaseHelper(this@DebugLocalAiBatchActivity).getAllMeishi().sortedBy { it.id }
            }
            base.let { if (ids.isNotEmpty()) it.filter { c -> c.id in ids } else it }
                .drop(offset)
                .let { if (limit > 0) it.take(limit) else it }
        }
        PpocrEngine.init(applicationContext)
        val model = Generation.getClient()
        val header = (listOf("id", "lang", "status", "elapsedMs") + FIELDS.flatMap { f ->
            if (f == "fullName") listOf("${f}_cat", "${f}_db", "${f}_ai", "fullName_kind") else listOf("${f}_cat", "${f}_db", "${f}_ai")
        } + listOf("ocr", "raw")).joinToString("\t")
        val writer = withContext(Dispatchers.IO) { File(outDir, "detail.tsv").bufferedWriter(Charsets.UTF_8).apply { write(header); newLine(); flush() } }
        try {
            for ((idx, card) in cards.withIndex()) {
                tv.text = "Running ${idx + 1}/${cards.size} (id=${card.id})\n${outDir.absolutePath}"
                val lang = card.cardLang.orEmpty().ifBlank { CardLanguageHelper.getPreferredLanguage(this) }.replace('\t', ' ').replace('\n', ' ')
                var run = processCard(card, lang, model, activeSystemText, timeoutSec * 1000L)
                if (run.status == "PARSING_FAILED") {
                    retried++
                    delay(retryDelaySec * 1000L)
                    run = processCard(card, lang, model, activeSystemText, timeoutSec * 1000L)
                    if (run.status == "OK") retryOK++
                }
                val status = run.status; val elapsed = run.elapsedMs; val res = run.result
                statusCounts[status] = (statusCounts[status] ?: 0) + 1
                val cols = ArrayList<String>(52).apply { add("${card.id}"); add(lang); add(status); add("$elapsed") }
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
                cols.add(DebugDirectParser.oneLine(run.ocrText))
                cols.add(DebugDirectParser.oneLine(run.raw))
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

    private suspend fun processCard(card: Meishi, lang: String, model: GenerativeModel, systemText: String, timeoutMs: Long): CardRun {
        var bmp: Bitmap? = null; var timedOut = false; var ocrText = ""
        return try {
            if (card.imagePath.isBlank() || !File(card.imagePath).exists()) return CardRun("NO_IMAGE", 0L, null, ocrText, null)
            val bitmap = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(card.imagePath) } ?: return CardRun("DECODE_FAIL", 0L, null, ocrText, null)
            bmp = bitmap
            val ocr = suspendCancellableCoroutine<Result<OcrRecognizerManager.OcrBatchOutput>> { cont ->
                OcrRecognizerManager.recognizeForReOcr(bitmap, lang,
                    onSuccess = { if (cont.isActive) cont.resume(Result.success(it)) },
                    onFailure = { if (cont.isActive) cont.resume(Result.failure(it)) })
            }.getOrElse { return CardRun("OCR_FAIL", 0L, null, ocrText, null) }
            if (ocr.lines.isEmpty()) return CardRun("OCR_EMPTY", 0L, null, "", null)
            ocrText = ocr.rawText.ifBlank { ocr.lines.joinToString("\n") { it.text } }
            val t0 = SystemClock.elapsedRealtime()
            var outcome: DebugDirectParser.Outcome? = null; var aiError = false
            try {
                outcome = withContext(Dispatchers.Default) {
                    withTimeoutOrNull(timeoutMs) { DebugDirectParser.parse(model, bitmap, ocrText, systemText, lang) }
                }
            } catch (e: CancellationException) { throw e } catch (_: Exception) { aiError = true }
            val elapsed = SystemClock.elapsedRealtime() - t0
            when {
                aiError -> CardRun("UNKNOWN", elapsed, null, ocrText, null)
                outcome == null -> { timedOut = true; CardRun("TIMEOUT", elapsed, null, ocrText, null) }
                outcome.result == null -> CardRun("PARSING_FAILED", elapsed, null, outcome.ocrText, outcome.raw)
                else -> CardRun("OK", elapsed, outcome.result, outcome.ocrText, outcome.raw)
            }
        } catch (e: CancellationException) { throw e } catch (_: Exception) { CardRun("EXCEPTION", 0L, null, ocrText, null) }
        finally { if (!timedOut) bmp?.recycle() }
    }

    private suspend fun loadCards(offset: Int, limit: Int, ids: Set<Long>, filterByIds: Boolean): List<Meishi> =
        withContext(Dispatchers.IO) {
            MeishiDatabaseHelper(this@DebugLocalAiBatchActivity).getAllMeishi()
                .sortedBy { it.id }
                .let { if (filterByIds) it.filter { c -> c.id in ids } else it }
                .drop(offset)
                .let { if (limit > 0) it.take(limit) else it }
        }

    private suspend fun runOcrDump(offset: Int, limit: Int, ids: Set<Long>, filterByIds: Boolean) {
        val tsDir = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val outDir = File(getExternalFilesDir(null) ?: filesDir, "localai-bench/$tsDir").apply { mkdirs() }
        val ocrFile = File(outDir, "ocr.tsv")
        val cards = loadCards(offset, limit, ids, filterByIds)
        val jaClient = TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build())
        val zhClient = TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
        val header = "id\tlang\tengine\tleft\ttop\tright\tbottom\ttext"
        val writer = withContext(Dispatchers.IO) {
            ocrFile.bufferedWriter(Charsets.UTF_8).apply { write(header); newLine(); flush() }
        }
        try {
            for ((idx, card) in cards.withIndex()) {
                tv.text = "OCR dump ${idx + 1}/${cards.size} (id=${card.id})\n${outDir.absolutePath}"
                val lang = card.cardLang.orEmpty().ifBlank { CardLanguageHelper.getPreferredLanguage(this) }.replace('\t', ' ').replace('\n', ' ')
                val rows = dumpCardOcr(card, lang, jaClient, zhClient)
                withContext(Dispatchers.IO) {
                    for (row in rows) {
                        writer.write(row)
                        writer.newLine()
                    }
                    writer.flush()
                }
            }
        } finally {
            try { writer.close() } catch (_: Exception) {}
        }
        tv.text = "DONE (${cards.size} cards)\n${ocrFile.absolutePath}"
        Log.i("LocalAiBench", "LocalAiBench DONE ${outDir.absolutePath}")
    }

    private suspend fun dumpCardOcr(
        card: Meishi,
        lang: String,
        jaClient: TextRecognizer,
        zhClient: TextRecognizer,
    ): List<String> {
        var bmp: Bitmap? = null
        return try {
            if (card.imagePath.isBlank() || !File(card.imagePath).exists()) {
                return listOf("${card.id}\t$lang\tERR\t\t\t\t\t")
            }
            val bitmap = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(card.imagePath) }
                ?: return listOf("${card.id}\t$lang\tERR\t\t\t\t\t")
            bmp = bitmap
            val image = InputImage.fromBitmap(bitmap, 0)
            val jaLines = recognizeSingle(jaClient, image)
            val zhLines = recognizeSingle(zhClient, image)
            buildList(jaLines.size + zhLines.size) {
                for (line in jaLines) add(ocrRow(card.id, lang, "ja", line))
                for (line in zhLines) add(ocrRow(card.id, lang, "zh", line))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            listOf("${card.id}\t$lang\tERR\t\t\t\t\t")
        } finally {
            bmp?.recycle()
        }
    }

    private fun sanitizeTsv(s: String): String =
        s.replace('\t', ' ').replace('\r', ' ').replace('\n', ' ')

    private fun ocrRow(id: Long, lang: String, engine: String, line: OcrLine): String =
        "$id\t$lang\t$engine\t${line.left}\t${line.top}\t${line.right}\t${line.bottom}\t${sanitizeTsv(line.text)}"

    private suspend fun runZoomDump(offset: Int, limit: Int, ids: Set<Long>, filterByIds: Boolean) {
        val tsDir = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val outDir = File(getExternalFilesDir(null) ?: filesDir, "localai-bench/$tsDir").apply { mkdirs() }
        val zoomFile = File(outDir, "zoom.tsv")
        val cards = loadCards(offset, limit, ids, filterByIds)
        val jaClient = TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build())
        val header = "id\tidx\tleft\ttop\tright\tbottom\torig\tzoom"
        val writer = withContext(Dispatchers.IO) {
            zoomFile.bufferedWriter(Charsets.UTF_8).apply { write(header); newLine(); flush() }
        }
        try {
            for ((idx, card) in cards.withIndex()) {
                tv.text = "Zoom dump ${idx + 1}/${cards.size} (id=${card.id})\n${outDir.absolutePath}"
                val rows = zoomCardOcr(card, jaClient)
                withContext(Dispatchers.IO) {
                    for (row in rows) {
                        writer.write(row)
                        writer.newLine()
                    }
                    writer.flush()
                }
            }
        } finally {
            try { writer.close() } catch (_: Exception) {}
        }
        tv.text = "DONE (${cards.size} cards)\n${zoomFile.absolutePath}"
        Log.i("LocalAiBench", "LocalAiBench DONE ${outDir.absolutePath}")
    }

    private suspend fun zoomCardOcr(card: Meishi, jaClient: TextRecognizer): List<String> {
        var bmp: Bitmap? = null
        return try {
            if (card.imagePath.isBlank() || !File(card.imagePath).exists()) return listOf("${card.id}\tERR")
            val bitmap = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(card.imagePath) }
                ?: return listOf("${card.id}\tERR")
            bmp = bitmap
            val jaLines = recognizeSingle(jaClient, InputImage.fromBitmap(bitmap, 0))
            jaLines.mapIndexed { idx, line ->
                val zoomText = zoomLineOcr(bitmap, line, jaClient)
                "${card.id}\t$idx\t${line.left}\t${line.top}\t${line.right}\t${line.bottom}\t${sanitizeTsv(line.text)}\t$zoomText"
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            listOf("${card.id}\tERR")
        } finally {
            bmp?.recycle()
        }
    }

    private suspend fun zoomLineOcr(bitmap: Bitmap, line: OcrLine, jaClient: TextRecognizer): String {
        var cropped: Bitmap? = null
        var scaled: Bitmap? = null
        var padded: Bitmap? = null
        return try {
            val lineH = (line.bottom - line.top).coerceAtLeast(0)
            val pad = maxOf(8, (lineH * 0.3f).toInt())
            val l = (line.left - pad).coerceIn(0, bitmap.width)
            val t = (line.top - pad).coerceIn(0, bitmap.height)
            val r = (line.right + pad).coerceIn(0, bitmap.width)
            val b = (line.bottom + pad).coerceIn(0, bitmap.height)
            val w = r - l
            val h = b - t
            if (w <= 0 || h <= 0) return ""
            val inputBitmap = withContext(Dispatchers.Default) {
                val c = Bitmap.createBitmap(bitmap, l, t, w, h).also { cropped = it }
                val s = Bitmap.createScaledBitmap(c, w * 2, h * 2, true).also { scaled = it }
                Bitmap.createBitmap(s.width + 32, s.height + 32, Bitmap.Config.ARGB_8888).also { p ->
                    padded = p
                    val canvas = Canvas(p)
                    canvas.drawColor(Color.WHITE)
                    canvas.drawBitmap(s, 16f, 16f, null)
                }
            }
            val lines = recognizeSingle(jaClient, InputImage.fromBitmap(inputBitmap, 0))
            lines.sortedBy { it.top }.joinToString(" ") { sanitizeTsv(it.text) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            ""
        } finally {
            padded?.recycle()
            if (scaled !== cropped) scaled?.recycle()
            cropped?.recycle()
        }
    }

    private suspend fun recognizeSingle(client: TextRecognizer, image: InputImage): List<OcrLine> =
        suspendCancellableCoroutine { cont ->
            client.process(image)
                .addOnSuccessListener { visionText ->
                    if (cont.isActive) cont.resume(extractOcrLines(visionText))
                }
                .addOnFailureListener { e ->
                    if (cont.isActive) cont.resumeWith(Result.failure(e))
                }
        }

    private fun rate(m: Int, n: Int) = if (n > 0) String.format(Locale.US, "%.1f%%(%d/%d)", m * 100.0 / n, m, n) else "N/A(0/0)"
    private fun nowStr() = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
    private fun dbVals(c: Meishi) = arrayOf(c.lastName, c.firstName, "", c.lastNameKana, c.firstNameKana, c.company, c.department, c.title, c.phoneMain, c.phoneDirect, c.phoneMobile, c.fax, c.email, c.website, c.address)
    private fun aiVals(r: OcrResult) = arrayOf(r.lastName, r.firstName, "", r.lastNameKana, r.firstNameKana, r.company, r.department, r.title, r.phoneMain, r.phoneDirect, r.phoneMobile, r.fax, r.email, r.website, r.address)

    companion object {
        private val LAST_DIGITS_RE = Regex("\\d+")

        internal fun parseImgId(name: String): Long? =
            LAST_DIGITS_RE.findAll(name.substringBeforeLast('.')).lastOrNull()?.value?.toLongOrNull()

        internal fun loadCardsFromDir(dir: File): List<Meishi> {
            if (!dir.isDirectory) return emptyList()
            val langFile = File(dir, "lang.tsv")
            val langMap = if (langFile.isFile) {
                buildMap {
                    langFile.forEachLine(Charsets.UTF_8) { line ->
                        if (line.isBlank()) return@forEachLine
                        val parts = line.split('\t')
                        if (parts.size >= 2) {
                            val key = parts[0].removePrefix("\uFEFF").trim()
                            val lang = parts[1].trim()
                            if (key.isNotEmpty() && lang.isNotEmpty()) put(key, lang)
                        }
                    }
                }
            } else {
                emptyMap()
            }
            return dir.listFiles()
                ?.asSequence()
                ?.filter { it.isFile && it.name.endsWith(".jpg", ignoreCase = true) }
                ?.sortedBy { it.name }
                ?.mapNotNull { file ->
                    val id = parseImgId(file.name) ?: return@mapNotNull null
                    Meishi(
                        id = id,
                        lastName = "",
                        firstName = "",
                        imagePath = file.absolutePath,
                        cardLang = langMap[file.nameWithoutExtension],
                    )
                }
                ?.toList()
                .orEmpty()
        }
    }
}
