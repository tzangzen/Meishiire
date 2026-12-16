package com.tzangzen.meishiire.parser

import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.Locale

class DeptCutReplayTest {

    private val normRegex = Regex("""[\s\u3000,，、/／・-]+""")
    private val tailEndRegex = Regex("""(?:チーム|グループ|Gr|G)$""")
    private val tailHintRegex = Regex("""リーダ|マネ|長|担当|主任|統括|代理|兼""")
    private val cats = listOf("MATCH", "BOTH_EMPTY", "EXTRA", "MISSING", "DIFF")

    private fun norm(s: String): String = normRegex.replace(s, "")

    private fun classify(dbVal: String, newVal: String): String {
        val a = norm(dbVal)
        val b = norm(newVal)
        return when {
            a.isEmpty() && b.isEmpty() -> "BOTH_EMPTY"
            a.isEmpty() -> "EXTRA"
            b.isEmpty() -> "MISSING"
            a == b -> "MATCH"
            else -> "DIFF"
        }
    }

    @Test
    fun replayDeptCutBaseline() {
        val tsvPath = System.getenv("DEPT_TSV")
        assumeTrue("DEPT_TSV not set", !tsvPath.isNullOrBlank())
        val outPath = System.getenv("DEPT_OUT")?.takeIf { it.isNotBlank() }

        val lines = File(tsvPath!!).readLines(Charsets.UTF_8).filter { it.isNotEmpty() }
        assertTrue("DEPT_TSV is empty", lines.isNotEmpty())
        val idx = lines.first().split('\t').withIndex().associate { it.value.trim() to it.index }
        fun col(cols: List<String>, name: String): String = idx[name]?.let { cols.getOrNull(it) } ?: ""

        val deptStats = mapOf("tune" to mutableMapOf<String, Int>(), "val" to mutableMapOf())
        val titleStats = mapOf("tune" to mutableMapOf<String, Int>(), "val" to mutableMapOf())
        val addressStats = mapOf("tune" to mutableMapOf<String, Int>(), "val" to mutableMapOf())
        val nullCounts = mutableMapOf("tune" to 0, "val" to 0)
        val tailCounts = mutableMapOf("tune" to 0, "val" to 0)
        val outRows = if (outPath != null) {
            mutableListOf("id\tsplit\tdept_db\tdept_new\ttitle_db\ttitle_new\tdept_cat\ttitle_cat\ttail\taddress_db\taddress_new\taddress_cat")
        } else null

        var processed = 0
        for (line in lines.drop(1)) {
            val cols = line.split('\t')
            if (col(cols, "status") != "OK") continue
            processed++

            val id = col(cols, "id")
            val split = if ((id.trim().toLongOrNull() ?: 1L) % 2L != 0L) "tune" else "val"
            val lang = col(cols, "lang")
            val ocr = col(cols, "ocr").replace("⏎", "\n")
            val raw = col(cols, "raw").replace("⏎", "\n")
            val deptDb = col(cols, "department_db")
            val titleDb = col(cols, "title_db")
            val addressDb = col(cols, "address_db")

            val l = raw.indexOf('{')
            val r = raw.lastIndexOf('}')
            val jsonStr = if (l >= 0 && r > l) raw.substring(l, r + 1) else ""
            val parsed = AiOutputCorrector.parseAndCorrectJson(jsonStr, ocr, lang)

            val deptNew: String
            val titleNew: String
            val addressNew: String
            val deptCat: String
            val titleCat: String
            val addressCat: String
            val tail: Int
            if (parsed == null) {
                deptNew = ""
                titleNew = ""
                addressNew = ""
                deptCat = "PARSE_NULL"
                titleCat = "PARSE_NULL"
                addressCat = "PARSE_NULL"
                tail = 0
                nullCounts[split] = (nullCounts[split] ?: 0) + 1
            } else {
                deptNew = parsed.ocrResult.department
                titleNew = parsed.ocrResult.title
                addressNew = parsed.ocrResult.address
                deptCat = classify(deptDb, deptNew)
                titleCat = classify(titleDb, titleNew)
                addressCat = classify(addressDb, addressNew)
                deptStats.getValue(split)[deptCat] = (deptStats.getValue(split)[deptCat] ?: 0) + 1
                titleStats.getValue(split)[titleCat] = (titleStats.getValue(split)[titleCat] ?: 0) + 1
                addressStats.getValue(split)[addressCat] = (addressStats.getValue(split)[addressCat] ?: 0) + 1

                val dbNorm = norm(deptDb)
                val newNorm = norm(deptNew)
                tail = if (
                    dbNorm.isNotEmpty() && newNorm.startsWith(dbNorm) && newNorm.length > dbNorm.length &&
                    (tailEndRegex.containsMatchIn(newNorm) || tailHintRegex.containsMatchIn(newNorm.substring(dbNorm.length)))
                ) 1 else 0
                if (tail == 1) tailCounts[split] = (tailCounts[split] ?: 0) + 1
            }

            outRows?.add(
                listOf(id, split, deptDb, deptNew, titleDb, titleNew, deptCat, titleCat, tail.toString(), addressDb, addressNew, addressCat)
                    .joinToString("\t") { it.replace("\r\n", "\n").replace('\n', '⏎').replace('\t', ' ') }
            )
        }

        for (split in listOf("tune", "val")) {
            val dMap = deptStats.getValue(split)
            val tMap = titleStats.getValue(split)
            val aMap = addressStats.getValue(split)
            val dTotal = cats.sumOf { dMap[it] ?: 0 }
            val tTotal = cats.sumOf { tMap[it] ?: 0 }
            val aTotal = cats.sumOf { aMap[it] ?: 0 }
            val dRate = if (dTotal > 0) 100.0 * (dMap["MATCH"] ?: 0) / dTotal else 0.0
            val tRate = if (tTotal > 0) 100.0 * (tMap["MATCH"] ?: 0) / tTotal else 0.0
            val aRate = if (aTotal > 0) 100.0 * (aMap["MATCH"] ?: 0) / aTotal else 0.0
            println(String.format(Locale.US, "[%s] PARSE_NULL=%d TAIL=%d", split, nullCounts[split] ?: 0, tailCounts[split] ?: 0))
            println(String.format(Locale.US, "[%s][dept]  %s MATCH_RATE=%.2f%%", split, cats.joinToString(" ") { "$it=${dMap[it] ?: 0}" }, dRate))
            println(String.format(Locale.US, "[%s][title] %s MATCH_RATE=%.2f%%", split, cats.joinToString(" ") { "$it=${tMap[it] ?: 0}" }, tRate))
            println(String.format(Locale.US, "[%s][address] %s MATCH_RATE=%.2f%%", split, cats.joinToString(" ") { "$it=${aMap[it] ?: 0}" }, aRate))
        }

        if (outPath != null && outRows != null) {
            File(outPath).apply { parentFile?.mkdirs() }
                .writeText(outRows.joinToString("\n") + "\n", Charsets.UTF_8)
        }
        assertTrue("No OK rows processed from $tsvPath", processed > 0)
    }
}
