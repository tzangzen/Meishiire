package com.tzangzen.meishiire

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.util.EnumMap

object VCardHelper {

    /**
     * 构建用于独立 .vcf 文件分享的完整 vCard (vCard 3.0 标准)
     */
    fun buildFullVCard(card: Meishi): String {
        val sb = StringBuilder()
        sb.append("BEGIN:VCARD\r\n")
        sb.append("VERSION:3.0\r\n")

        val fullName = "${card.lastName} ${card.firstName}".trim()
        sb.append("N:${escapeVCard(card.lastName)};${escapeVCard(card.firstName)};;;\r\n")
        sb.append("FN:${escapeVCard(fullName.ifEmpty { "Unknown" })}\r\n")

        if (card.lastNameKana.isNotEmpty() || card.firstNameKana.isNotEmpty()) {
            sb.append("X-PHONETIC-LAST-NAME:${escapeVCard(card.lastNameKana)}\r\n")
            sb.append("X-PHONETIC-FIRST-NAME:${escapeVCard(card.firstNameKana)}\r\n")
        }

        if (card.company.isNotEmpty()) {
            val orgValue = if (card.department.isNotEmpty()) "${card.company};${card.department}" else card.company
            sb.append("ORG:${escapeVCard(orgValue)}\r\n")
        }

        if (card.title.isNotEmpty()) {
            sb.append("TITLE:${escapeVCard(card.title)}\r\n")
        }

        if (card.phoneMobile.isNotEmpty()) {
            sb.append("TEL;TYPE=CELL:${card.phoneMobile.trim()}\r\n")
        }
        if (card.phoneDirect.isNotEmpty()) {
            sb.append("TEL;TYPE=WORK:${card.phoneDirect.trim()}\r\n")
        }
        if (card.phoneMain.isNotEmpty() && card.phoneMain != card.phoneDirect) {
            sb.append("TEL;TYPE=MAIN:${card.phoneMain.trim()}\r\n")
        }
        if (card.fax.isNotEmpty()) {
            sb.append("TEL;TYPE=FAX:${card.fax.trim()}\r\n")
        }

        if (card.email.isNotEmpty()) {
            sb.append("EMAIL;TYPE=INTERNET:${card.email.trim()}\r\n")
        }

        if (card.website.isNotEmpty()) {
            sb.append("URL:${card.website.trim()}\r\n")
        }

        if (card.address.isNotEmpty()) {
            sb.append("ADR;TYPE=WORK:;;${escapeVCard(card.address)};;;;\r\n")
        }

        if (card.notes.isNotEmpty()) {
            sb.append("NOTE:${escapeVCard(card.notes)}\r\n")
        }

        sb.append("END:VCARD\r\n")
        return sb.toString()
    }

    /**
     * 构建用于二维码展示的精简型 vCard
     * 策略：
     * 1. 绝不包含大容量二进制字段（如头像）
     * 2. 备注限制截取前 40 字符，保留核心联络信息
     * 3. 严格控制总文本体积，保障手机摄像头快速对焦识别
     */
    fun buildCompactQrVCard(card: Meishi): String {
        val sb = StringBuilder()
        sb.append("BEGIN:VCARD\r\n")
        sb.append("VERSION:3.0\r\n")

        val fullName = "${card.lastName} ${card.firstName}".trim()
        sb.append("N:${escapeVCard(card.lastName)};${escapeVCard(card.firstName)};;;\r\n")
        sb.append("FN:${escapeVCard(fullName.ifEmpty { "Unknown" })}\r\n")

        if (card.company.isNotEmpty()) {
            val org = if (card.department.isNotEmpty()) "${card.company} ${card.department}" else card.company
            sb.append("ORG:${escapeVCard(org)}\r\n")
        }

        if (card.title.isNotEmpty()) {
            sb.append("TITLE:${escapeVCard(card.title)}\r\n")
        }

        val primaryPhone = card.phoneMobile.ifEmpty { card.phoneDirect.ifEmpty { card.phoneMain } }
        if (primaryPhone.isNotEmpty()) {
            sb.append("TEL;TYPE=CELL:${primaryPhone.trim()}\r\n")
        }

        if (card.email.isNotEmpty()) {
            sb.append("EMAIL;TYPE=INTERNET:${card.email.trim()}\r\n")
        }

        if (card.website.isNotEmpty()) {
            sb.append("URL:${card.website.trim()}\r\n")
        }

        if (card.address.isNotEmpty()) {
            sb.append("ADR;TYPE=WORK:;;${escapeVCard(card.address)};;;;\r\n")
        }

        if (card.notes.isNotEmpty()) {
            val shortNote = if (card.notes.length > 40) card.notes.take(40) + "..." else card.notes
            sb.append("NOTE:${escapeVCard(shortNote)}\r\n")
        }

        sb.append("END:VCARD\r\n")
        return sb.toString()
    }

    private fun escapeVCard(value: String): String {
        return value.replace("\\", "\\\\")
            .replace(";", "\\;")
            .replace(",", "\\,")
            .replace("\n", "\\n")
            .replace("\r", "")
    }

    /**
     * 使用 ZXing 生成二维码 Bitmap
     */
    fun generateQrBitmap(content: String, size: Int = 600): Bitmap {
        val hints = EnumMap<EncodeHintType, Any>(EncodeHintType::class.java).apply {
            put(EncodeHintType.CHARACTER_SET, "UTF-8")
            put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M)
            put(EncodeHintType.MARGIN, 2)
        }

        val bitMatrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size, hints)
        val pixels = IntArray(size * size)
        for (y in 0 until size) {
            for (x in 0 until size) {
                pixels[y * size + x] = if (bitMatrix.get(x, y)) Color.BLACK else Color.WHITE
            }
        }

        return Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, size, 0, 0, size, size)
        }
    }
}
