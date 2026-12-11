package com.tzangzen.meishiire.debug

import com.tzangzen.meishiire.OcrResult
import com.tzangzen.meishiire.parser.AiOutputCorrector
import com.tzangzen.meishiire.parser.NameGuard
import org.junit.Test
import java.io.File

class NameGuardReplayTest {

    private fun sanitizeTsvCell(value: String): String =
        value.replace("\r\n", " ")
            .replace('\t', ' ')
            .replace('\n', ' ')
            .replace('\r', ' ')

    private fun unquoteCsvCell(value: String): String =
        if (value.length >= 2 && value.startsWith('"') && value.endsWith('"')) {
            value.substring(1, value.length - 1).replace("\"\"", "\"")
        } else {
            value
        }

    @Test
    fun replayDetailTsvWithAndWithoutNameGuard() {
        val dirPath = System.getenv("REPLAY_DIR")?.takeIf { it.isNotBlank() }
            ?: "/home/tzangzen/meishiire-ws/rescan-log/pla3-nameguard"
        val dir = File(dirPath)
        val detailFile = File(dir, "detail.tsv")
        val lines = detailFile.readLines(Charsets.UTF_8)
        require(lines.isNotEmpty()) { "Empty detail.tsv at ${detailFile.absolutePath}" }

        val headerIndex = lines.first().split('\t').withIndex().associate { it.value to it.index }
        fun colIdx(name: String): Int = headerIndex[name] ?: error("Missing column '$name' in detail.tsv")

        val idIdx = colIdx("id")
        val statusIdx = colIdx("status")
        val lastNameDbIdx = colIdx("lastName_db")
        val firstNameDbIdx = colIdx("firstName_db")
        val companyDbIdx = colIdx("company_db")
        val ocrIdx = colIdx("ocr")
        val rawIdx = colIdx("raw")

        val outLines = mutableListOf(
            listOf(
                "id",
                "lastName_db",
                "firstName_db",
                "company_db",
                "last_on",
                "first_on",
                "company_on",
                "last_off",
                "first_off",
                "company_off"
            ).joinToString("\t")
        )

        var totalRows = 0
        var parsedRows = 0
        var skippedRows = 0

        for (line in lines.drop(1)) {
            if (line.isEmpty()) continue
            totalRows++
            val cols = line.split('\t')
            fun cell(index: Int): String = cols.getOrElse(index) { "" }

            if (cell(statusIdx) != "OK") {
                skippedRows++
                continue
            }

            val ocr = unquoteCsvCell(cell(ocrIdx)).replace('⏎', '\n')
            val raw = unquoteCsvCell(cell(rawIdx)).replace('⏎', '\n')
            val json = DebugDirectParser.stripJson(raw)
            if (json == null) {
                skippedRows++
                continue
            }

            val onResult: OcrResult?
            val offResult: OcrResult?
            try {
                NameGuard.enabled = true
                onResult = AiOutputCorrector.parseAndCorrectJson(json, ocr, "ja")?.ocrResult
                NameGuard.enabled = false
                offResult = AiOutputCorrector.parseAndCorrectJson(json, ocr, "ja")?.ocrResult
            } finally {
                NameGuard.enabled = true
            }

            if (onResult == null || offResult == null) {
                skippedRows++
                continue
            }

            parsedRows++
            outLines.add(
                listOf(
                    cell(idIdx),
                    cell(lastNameDbIdx),
                    cell(firstNameDbIdx),
                    cell(companyDbIdx),
                    onResult.lastName,
                    onResult.firstName,
                    onResult.company,
                    offResult.lastName,
                    offResult.firstName,
                    offResult.company
                ).joinToString("\t", transform = ::sanitizeTsvCell)
            )
        }

        File(dir, "replay.tsv").writeText(outLines.joinToString("\n", postfix = "\n"), Charsets.UTF_8)
        println("total=$totalRows, parsed=$parsedRows, skipped=$skippedRows")
    }
}
