package com.tzangzen.meishiire.util

import com.tzangzen.meishiire.OcrLine
import java.io.InputStream
import kotlin.math.max
import kotlin.math.min

/**
 * Per-character kanji arbiter between primary Japanese OCR and secondary Chinese OCR for names.
 * Replaces a single misread kanji in a Japanese line with the Chinese OCR char only under strict rules.
 */
object NameKanjiArbiter {

    const val ENABLED = true

    private const val FILE_FREQ = "name_kanji_freq.txt"
    private const val FILE_READING = "name_kanji_reading.txt"
    private const val FILE_VARIANT = "name_kanji_variant.txt"
    private val NON_ALPHA_REGEX = Regex("[^a-z]+")

    internal class Tables(
        val freq: Map<Char, Int>,
        val reading: Map<Char, Set<String>>,
        val variant: Map<Char, Set<Char>>
    )

    private val defaultTables: Tables by lazy { loadTables() }

    internal fun loadTables(
        openStream: (String) -> InputStream? = { name ->
            NameKanjiArbiter::class.java.classLoader?.getResourceAsStream(name)
        }
    ): Tables = Tables(
        freq = loadFreqTable(openStream),
        reading = loadReadingTable(openStream),
        variant = loadVariantTable(openStream)
    )

    private fun loadFreqTable(openStream: (String) -> InputStream?): Map<Char, Int> {
        return try {
            val stream = openStream(FILE_FREQ) ?: return emptyMap()
            val map = HashMap<Char, Int>(4096)
            stream.bufferedReader(Charsets.UTF_8).useLines { lines ->
                for (line in lines) {
                    val tab = line.indexOf('\t')
                    if (tab != 1) continue
                    val score = line.substring(tab + 1).trim().toIntOrNull() ?: continue
                    map[line[0]] = score
                }
            }
            map
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun loadReadingTable(openStream: (String) -> InputStream?): Map<Char, Set<String>> {
        return try {
            val stream = openStream(FILE_READING) ?: return emptyMap()
            val map = HashMap<Char, Set<String>>(4096)
            stream.bufferedReader(Charsets.UTF_8).useLines { lines ->
                for (line in lines) {
                    val tab = line.indexOf('\t')
                    if (tab != 1) continue
                    val readings = line.substring(tab + 1)
                        .split(',')
                        .map { it.trim() }
                        .filter { it.length >= 2 }
                        .toSet()
                    if (readings.isNotEmpty()) {
                        map[line[0]] = readings
                    }
                }
            }
            map
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun loadVariantTable(openStream: (String) -> InputStream?): Map<Char, Set<Char>> {
        return try {
            val stream = openStream(FILE_VARIANT) ?: return emptyMap()
            val map = HashMap<Char, MutableSet<Char>>(4096)
            stream.bufferedReader(Charsets.UTF_8).useLines { lines ->
                for (line in lines) {
                    val tab = line.indexOf('\t')
                    if (tab != 1) continue
                    val key = line[0]
                    for (ch in line.substring(tab + 1)) {
                        if (ch.isSurrogate() || ch.isWhitespace()) continue
                        map.getOrPut(key) { HashSet() }.add(ch)
                        map.getOrPut(ch) { HashSet() }.add(key)
                    }
                }
            }
            map
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun arbitrate(jaLines: List<OcrLine>, zhLines: List<OcrLine>): List<OcrLine> =
        arbitrateInternal(jaLines, zhLines, ENABLED, defaultTables)

    internal fun arbitrateInternal(
        jaLines: List<OcrLine>,
        zhLines: List<OcrLine>,
        enabled: Boolean = ENABLED,
        tables: Tables = defaultTables
    ): List<OcrLine> {
        if (!enabled || jaLines.isEmpty() || zhLines.isEmpty() || tables.freq.isEmpty()) {
            return jaLines
        }

        val emailSegments = extractEmailSegments(jaLines)
        var changed = false
        val out = ArrayList<OcrLine>(jaLines.size)

        for (jaLine in jaLines) {
            val updated = arbitrateLine(jaLine, zhLines, emailSegments, tables)
            if (updated !== jaLine) changed = true
            out.add(updated)
        }
        return if (changed) out else jaLines
    }

    private fun arbitrateLine(
        jaLine: OcrLine,
        zhLines: List<OcrLine>,
        emailSegments: List<String>,
        tables: Tables
    ): OcrLine {
        val t = stripIgnored(jaLine.text)
        if (t.length !in 2..5 || !t.all { isJaNameChar(it) }) return jaLine

        val zhMatch = zhLines.firstOrNull { boxIoU(jaLine, it) > 0.5 } ?: return jaLine
        val z = stripIgnored(zhMatch.text)
        if (z.length != t.length || !z.all { isJaNameChar(it) }) return jaLine

        var diffIdx = -1
        var diffCount = 0
        for (i in t.indices) {
            if (t[i] != z[i]) {
                diffIdx = i
                diffCount++
                if (diffCount > 1) return jaLine
            }
        }
        if (diffCount != 1) return jaLine

        val j = t[diffIdx]
        val zc = z[diffIdx]
        if (!isCjkKanji(zc)) return jaLine
        if (tables.variant[j]?.contains(zc) == true) return jaLine

        val fj = (tables.freq[j] ?: 0).toLong()
        val fz = (tables.freq[zc] ?: 0).toLong()
        if (fz <= 0L) return jaLine

        val passB = fz >= 5L * fj
        val passA = !passB &&
            fz * 2L >= fj &&
            readingHit(zc, emailSegments, tables) &&
            !readingHit(j, emailSegments, tables)
        if (!passB && !passA) return jaLine

        val newText = replaceAtNonIgnoredIndex(jaLine.text, diffIdx, zc)
        val newCharBoxes = jaLine.charBoxes?.let { boxes ->
            if (boxes.size == t.length) {
                boxes.mapIndexed { idx, box ->
                    if (idx == diffIdx) box.copy(char = zc) else box
                }
            } else {
                boxes
            }
        }
        return jaLine.copy(text = newText, charBoxes = newCharBoxes)
    }

    private fun isIgnoredInName(c: Char): Boolean =
        c.isWhitespace() || c == '.' || c == '・' || c == '･'

    private fun stripIgnored(text: String): String = buildString(text.length) {
        for (c in text) {
            if (!isIgnoredInName(c)) append(c)
        }
    }

    private fun isCjkKanji(c: Char): Boolean = c in '\u4E00'..'\u9FFF'

    private fun isJaNameChar(c: Char): Boolean = isCjkKanji(c) || c == '々' || c == '〆'

    private fun replaceAtNonIgnoredIndex(text: String, targetIdx: Int, replacement: Char): String {
        var pos = 0
        return buildString(text.length) {
            for (c in text) {
                if (!isIgnoredInName(c)) {
                    append(if (pos == targetIdx) replacement else c)
                    pos++
                } else {
                    append(c)
                }
            }
        }
    }

    private fun boxIoU(a: OcrLine, b: OcrLine): Double {
        val aW = (a.right - a.left).toLong()
        val aH = (a.bottom - a.top).toLong()
        val bW = (b.right - b.left).toLong()
        val bH = (b.bottom - b.top).toLong()
        if (aW <= 0L || aH <= 0L || bW <= 0L || bH <= 0L) return 0.0

        val interW = (min(a.right, b.right) - max(a.left, b.left)).toLong()
        val interH = (min(a.bottom, b.bottom) - max(a.top, b.top)).toLong()
        if (interW <= 0L || interH <= 0L) return 0.0

        val inter = interW * interH
        val union = aW * aH + bW * bH - inter
        if (union <= 0L) return 0.0
        return inter.toDouble() / union.toDouble()
    }

    private fun extractEmailSegments(jaLines: List<OcrLine>): List<String> {
        val segments = mutableListOf<String>()
        for (line in jaLines) {
            val atIdx = line.text.indexOf('@')
            if (atIdx < 0) continue
            val beforeAt = line.text.substring(0, atIdx).lowercase()
            val colonIdx = beforeAt.indexOf(':')
            val localPart = if (colonIdx >= 0) beforeAt.substring(colonIdx + 1) else beforeAt
            for (seg in NON_ALPHA_REGEX.split(localPart)) {
                if (seg.isNotEmpty()) segments.add(seg)
            }
        }
        return segments
    }

    private fun readingHit(c: Char, segments: List<String>, tables: Tables): Boolean {
        if (segments.isEmpty()) return false
        if ((tables.freq[c] ?: 0) == 0) return false
        val readings = tables.reading[c] ?: return false
        for (w in readings) {
            if (w.length < 2) continue
            for (s in segments) {
                if (s.startsWith(w) || s.endsWith(w)) return true
            }
        }
        return false
    }
}
