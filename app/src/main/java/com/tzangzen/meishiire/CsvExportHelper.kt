package com.tzangzen.meishiire

import java.io.OutputStream
import java.io.OutputStreamWriter
import java.nio.charset.StandardCharsets

object CsvExportHelper {

    const val TAG_SEPARATOR = ";"

    val HEADERS = listOf(
        "姓", "名", "姓カナ", "名カナ",
        "会社名", "部署", "役職",
        "代表電話", "直通電話", "携帯電話", "FAX",
        "メールアドレス", "ウェブサイト", "住所",
        "備考", "タグ", "ID"
    )

    fun writeMeishiCsv(meishiList: List<Meishi>, outputStream: OutputStream) {
        OutputStreamWriter(outputStream, StandardCharsets.UTF_8).use { writer ->
            // Write UTF-8 BOM so Excel opens the file without garbled text
            writer.write("\uFEFF")

            // Write header row
            writer.write(HEADERS.joinToString(",") { escapeCsvCell(it) })
            writer.write("\r\n")

            // Write data rows
            for (card in meishiList) {
                val row = listOf(
                    escapeCsvCell(card.lastName),
                    escapeCsvCell(card.firstName),
                    escapeCsvCell(card.lastNameKana),
                    escapeCsvCell(card.firstNameKana),
                    escapeCsvCell(card.company),
                    escapeCsvCell(card.department),
                    escapeCsvCell(card.title),
                    phoneCell(card.phoneMain),
                    phoneCell(card.phoneDirect),
                    phoneCell(card.phoneMobile),
                    phoneCell(card.fax),
                    escapeCsvCell(card.email),
                    escapeCsvCell(card.website),
                    escapeCsvCell(card.address),
                    escapeCsvCell(card.notes),
                    escapeCsvCell(card.tags.joinToString(TAG_SEPARATOR)),
                    escapeCsvCell(card.id)
                )
                writer.write(row.joinToString(","))
                writer.write("\r\n")
            }
            writer.flush()
        }
    }

    private const val FORMULA_PREFIX_CHARS = "=+-@\t\r"
    private val PHONE_DIGITS_REGEX = Regex("^(\\+?\\d+|\\+[\\d\\- ()]*\\d[\\d\\- ()]*)$")
    private val WRAPPED_LITERAL_REGEX = Regex("^=\"(.*)\"$")
    private val WRAPPED_PARSED_REGEX = Regex("^=(\\+[\\d\\- ()]*\\d[\\d\\- ()]*|\\d+)$")

    fun phoneCell(raw: String?): String {
        val trimmed = raw?.trim() ?: ""
        return if (PHONE_DIGITS_REGEX.matches(trimmed)) {
            "=\"$trimmed\""
        } else {
            escapeCsvCell(raw ?: "")
        }
    }

    fun unwrapTextCell(value: String): String {
        WRAPPED_LITERAL_REGEX.matchEntire(value)?.let { return it.groupValues[1] }
        WRAPPED_PARSED_REGEX.matchEntire(value)?.let { return it.groupValues[1] }
        if (value.length >= 2 && value[0] == '\'' && value[1] in FORMULA_PREFIX_CHARS) {
            return value.substring(1)
        }
        return value
    }

    fun splitTags(raw: String): List<String> =
        raw.split(';', '；').map { it.trim() }.filter { it.isNotEmpty() }.distinct()

    private fun escapeCsvCell(raw: Any?): String {
        var str = raw?.toString() ?: ""
        if (str.isNotEmpty() && str[0] in FORMULA_PREFIX_CHARS) {
            str = "'$str"
        }
        val needsQuotes = str.contains(',') || str.contains('"') || str.contains('\n') || str.contains('\r')
        if (str.contains('"')) {
            str = str.replace("\"", "\"\"")
        }
        return if (needsQuotes) "\"$str\"" else str
    }
}
