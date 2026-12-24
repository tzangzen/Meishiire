package com.tzangzen.meishiire

import android.content.Context
import android.net.Uri
import java.io.BufferedInputStream
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.Reader
import java.nio.charset.Charset

object CsvStreamReader {

    /**
     * Auto-detect charset (distinguish UTF-8 from Shift_JIS/Windows-31J)
     */
    fun detectCharset(context: Context, uri: Uri): Charset {
        return context.contentResolver.openInputStream(uri)?.use { raw ->
            val buf = BufferedInputStream(raw)
            buf.mark(8192)
            val header = ByteArray(8192)
            val readLen = buf.read(header)

            if (readLen >= 3 &&
                (header[0].toInt() and 0xFF) == 0xEF &&
                (header[1].toInt() and 0xFF) == 0xBB &&
                (header[2].toInt() and 0xFF) == 0xBF
            ) {
                return@use Charsets.UTF_8
            }

            if (isValidUtf8(header, readLen)) {
                Charsets.UTF_8
            } else {
                Charset.forName("windows-31j")
            }
        } ?: Charsets.UTF_8
    }

    private fun isValidUtf8(bytes: ByteArray, length: Int): Boolean {
        var i = 0
        while (i < length) {
            val b = bytes[i].toInt() and 0xFF
            if (b <= 0x7F) {
                i++
            } else if ((b in 0xC2..0xDF)) {
                if (i + 1 >= length) break
                if ((bytes[i + 1].toInt() and 0xC0) != 0x80) return false
                i += 2
            } else if ((b in 0xE0..0xEF)) {
                if (i + 2 >= length) break
                if ((bytes[i + 1].toInt() and 0xC0) != 0x80 || (bytes[i + 2].toInt() and 0xC0) != 0x80) return false
                i += 3
            } else if ((b in 0xF0..0xF4)) {
                if (i + 3 >= length) break
                if ((bytes[i + 1].toInt() and 0xC0) != 0x80 ||
                    (bytes[i + 2].toInt() and 0xC0) != 0x80 ||
                    (bytes[i + 3].toInt() and 0xC0) != 0x80
                ) return false
                i += 4
            } else {
                return false
            }
        }
        return true
    }

    /**
     * Preview header row and up to sampleLimit data rows
     */
    fun readHeaderAndSamples(
        context: Context,
        uri: Uri,
        sampleLimit: Int = 3
    ): Pair<List<String>, List<List<String>>> {
        val charset = detectCharset(context, uri)
        val headers = mutableListOf<String>()
        val samples = mutableListOf<List<String>>()

        context.contentResolver.openInputStream(uri)?.use { stream ->
            val reader = BufferedReader(InputStreamReader(stream, charset))
            val parser = CsvRowParser(reader)
            val firstRow = parser.nextRow()
            if (firstRow != null) {
                val cleanFirstHeader = firstRow.mapIndexed { idx, col ->
                    if (idx == 0) col.replace("\uFEFF", "").trim() else col.trim()
                }
                headers.addAll(cleanFirstHeader)

                var row = parser.nextRow()
                while (row != null && samples.size < sampleLimit) {
                    samples.add(row)
                    row = parser.nextRow()
                }
            }
        }
        return headers to samples
    }

    /**
     * Character-level CSV row parser following RFC 4180
     */
    class CsvRowParser(private val reader: Reader) {
        private var endOfStream = false

        fun nextRow(): List<String>? {
            if (endOfStream) return null

            val row = mutableListOf<String>()
            val curVal = java.lang.StringBuilder()
            var inQuotes = false
            var seenData = false

            while (true) {
                val r = reader.read()
                if (r == -1) {
                    endOfStream = true
                    if (seenData || curVal.isNotEmpty() || inQuotes) {
                        row.add(curVal.toString().trim())
                        return row
                    }
                    return if (row.isEmpty()) null else row
                }

                seenData = true
                val c = r.toChar()

                if (inQuotes) {
                    if (c == '"') {
                        reader.mark(1)
                        val next = reader.read()
                        if (next != -1 && next.toChar() == '"') {
                            curVal.append('"')
                        } else {
                            inQuotes = false
                            if (next != -1) {
                                reader.reset()
                            }
                        }
                    } else {
                        curVal.append(c)
                    }
                } else {
                    when (c) {
                        '"' -> inQuotes = true
                        ',' -> {
                            row.add(curVal.toString().trim())
                            curVal.setLength(0)
                        }
                        '\r' -> {
                            reader.mark(1)
                            val next = reader.read()
                            if (next != -1 && next.toChar() != '\n') {
                                reader.reset()
                            }
                            row.add(curVal.toString().trim())
                            return row
                        }
                        '\n' -> {
                            row.add(curVal.toString().trim())
                            return row
                        }
                        else -> curVal.append(c)
                    }
                }
            }
        }
    }
}
