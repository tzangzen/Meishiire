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
            // 写入 UTF-8 BOM，确保 Excel 打开不乱码
            writer.write("\uFEFF")

            // 写入表头
            writer.write(HEADERS.joinToString(",") { escapeCsvCell(it) })
            writer.write("\r\n")

            // 写入数据行
            for (card in meishiList) {
                val row = listOf(
                    card.lastName,
                    card.firstName,
                    card.lastNameKana,
                    card.firstNameKana,
                    card.company,
                    card.department,
                    card.title,
                    card.phoneMain,
                    card.phoneDirect,
                    card.phoneMobile,
                    card.fax,
                    card.email,
                    card.website,
                    card.address,
                    card.notes,
                    card.tags.joinToString(TAG_SEPARATOR),
                    card.id
                )
                writer.write(row.joinToString(",") { escapeCsvCell(it ?: "") })
                writer.write("\r\n")
            }
            writer.flush()
        }
    }

    fun splitTags(raw: String): List<String> =
        raw.split(';', '；').map { it.trim() }.filter { it.isNotEmpty() }.distinct()

    private fun escapeCsvCell(raw: Any?): String {
        var str = raw?.toString() ?: ""
        val needsQuotes = str.contains(',') || str.contains('"') || str.contains('\n') || str.contains('\r')
        if (str.contains('"')) {
            str = str.replace("\"", "\"\"")
        }
        return if (needsQuotes) "\"$str\"" else str
    }
}
