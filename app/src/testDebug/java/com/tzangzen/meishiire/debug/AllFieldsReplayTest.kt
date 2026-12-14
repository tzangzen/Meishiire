package com.tzangzen.meishiire.debug

import com.tzangzen.meishiire.OcrResult
import com.tzangzen.meishiire.parser.AiOutputCorrector
import org.junit.Assume
import org.junit.Test
import java.io.File
import java.util.Locale

class AllFieldsReplayTest {

    private fun unquoteCsvCell(value: String): String =
        if (value.length >= 2 && value.startsWith('"') && value.endsWith('"')) {
            value.substring(1, value.length - 1).replace("\"\"", "\"")
        } else {
            value
        }

    private fun aiVals(r: OcrResult) = arrayOf(
        r.lastName,
        r.firstName,
        "",
        r.lastNameKana,
        r.firstNameKana,
        r.company,
        r.department,
        r.title,
        r.phoneMain,
        r.phoneDirect,
        r.phoneMobile,
        r.fax,
        r.email,
        r.website,
        r.address,
    )

    @Test
    fun replayDetailTsvAllFields() {
        val dirPath = System.getenv("REPLAY_DIR")?.takeIf { it.isNotBlank() }
        Assume.assumeTrue("REPLAY_DIR is not set", dirPath != null)

        val dir = File(dirPath!!)
        val detailFile = File(dir, "detail.tsv")
        val lines = detailFile.readLines(Charsets.UTF_8)
        require(lines.isNotEmpty()) { "Empty detail.tsv at ${detailFile.absolutePath}" }

        val headerLine = lines.first()
        val headerCols = headerLine.split('\t')
        val headerIndex = headerCols.withIndex().associate { it.value to it.index }
        fun colIdx(name: String): Int = headerIndex[name] ?: error("Missing column '$name' in detail.tsv")

        val langIdx = colIdx("lang")
        val statusIdx = colIdx("status")
        val ocrIdx = colIdx("ocr")
        val rawIdx = colIdx("raw")
        val fullNameKindIdx = colIdx("fullName_kind")

        val fields = LocalAiFieldCompare.FIELDS
        val catIndices = fields.map { colIdx("${it}_cat") }
        val dbIndices = fields.map { colIdx("${it}_db") }
        val aiIndices = fields.map { colIdx("${it}_ai") }

        val outLines = mutableListOf(headerLine)
        val fieldCats = fields.associateWith { mutableMapOf<LocalAiFieldCompare.Category, Int>() }

        var totalRows = 0
        var reparsedRows = 0
        var parseFailedRows = 0

        for (line in lines.drop(1)) {
            if (line.isEmpty()) {
                outLines.add(line)
                continue
            }
            totalRows++
            val cols = line.split('\t').toMutableList()
            fun cell(index: Int): String = cols.getOrElse(index) { "" }

            if (cell(statusIdx) != "OK") {
                outLines.add(line)
                continue
            }

            val lang = unquoteCsvCell(cell(langIdx))
            val ocr = unquoteCsvCell(cell(ocrIdx)).replace('⏎', '\n')
            val raw = unquoteCsvCell(cell(rawIdx)).replace('⏎', '\n')
            val json = DebugDirectParser.stripJson(raw)
            val res = json?.let { AiOutputCorrector.parseAndCorrectJson(it, ocr, lang)?.ocrResult }
            if (res == null) {
                parseFailedRows++
                outLines.add(line)
                continue
            }

            while (cols.size < headerCols.size) cols.add("")
            reparsedRows++

            val aiArr = aiVals(res)
            val cats = arrayOfNulls<LocalAiFieldCompare.Category>(fields.size)
            var dbFull = ""
            var aiFull = ""

            for (i in fields.indices) {
                val f = fields[i]
                val dbN = unquoteCsvCell(cols[dbIndices[i]])
                val aiN = if (f == "fullName") {
                    LocalAiFieldCompare.normFullName(res.lastName, res.firstName)
                } else {
                    LocalAiFieldCompare.norm(f, aiArr[i])
                }
                val cat = LocalAiFieldCompare.classify(dbN, aiN)
                cats[i] = cat
                fieldCats[f]!![cat] = (fieldCats[f]!![cat] ?: 0) + 1
                cols[catIndices[i]] = cat.name
                cols[aiIndices[i]] = aiN
                if (f == "fullName") {
                    dbFull = dbN
                    aiFull = aiN
                }
            }

            cols[fullNameKindIdx] = LocalAiFieldCompare.fullNameKind(
                cats[2]!!, cats[0]!!, cats[1]!!, dbFull, aiFull
            )?.name.orEmpty()

            outLines.add(cols.joinToString("\t"))
        }

        File(dir, "replay_all.tsv").writeText(outLines.joinToString("\n", postfix = "\n"), Charsets.UTF_8)

        println("total=$totalRows, reparsed=$reparsedRows, parseFailed=$parseFailedRows")
        for (f in fields) {
            val m = fieldCats[f].orEmpty()
            val match = m[LocalAiFieldCompare.Category.MATCH] ?: 0
            val missing = m[LocalAiFieldCompare.Category.MISSING] ?: 0
            val diff = m[LocalAiFieldCompare.Category.DIFF] ?: 0
            val denom = match + missing + diff
            val pct = if (denom > 0) String.format(Locale.US, "%.1f%%(%d/%d)", match * 100.0 / denom, match, denom) else "N/A(0/0)"
            println("  $f: $pct")
        }
    }
}
