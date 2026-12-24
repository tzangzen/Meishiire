// Derived from ocr-paddle PT44T/PT45T; uses Japanese literals only and applies to ML Kit Japanese OCR results.
package com.tzangzen.meishiire.util

import com.tzangzen.meishiire.OcrLine

object OcrLineMerge {

    private val KATAKANA_CORP_NAME_RE = Regex("^[ァ-ヶー・]{4,}$")

    fun merge(lines: List<OcrLine>): List<OcrLine> {
        val fixed = lines.map { it.copy(text = OcrKanaFix.fixLine(it.text)) }
        val out = ArrayList<OcrLine>(fixed.size)
        var i = 0
        while (i < fixed.size) {
            val a = fixed[i]
            val aTrim = a.text.trim()
            if (i + 2 < fixed.size) {
                val b = fixed[i + 1]
                val c = fixed[i + 2]
                val bTrim = b.text.trim()
                val cTrim = c.text.trim()
                if ((aTrim == "株式" || aTrim == "有限") &&
                    bTrim == "会社" &&
                    kotlin.math.abs(a.left - b.left) <= 20 &&
                    b.top - a.bottom <= 0 &&
                    a.height > 0 && b.height > 0 && c.height > 0 &&
                    c.height.toDouble() >= 1.5 * maxOf(a.height, b.height) &&
                    c.left >= a.right - 15 &&
                    c.top <= b.bottom && c.bottom >= a.top
                ) {
                    out.add(
                        OcrLine(
                            text = aTrim + bTrim + cTrim,
                            left = minOf(a.left, b.left, c.left),
                            top = minOf(a.top, b.top, c.top),
                            right = maxOf(a.right, b.right, c.right),
                            bottom = maxOf(a.bottom, b.bottom, c.bottom),
                            charBoxes = null
                        )
                    )
                    i += 3
                    continue
                }
            }
            if (i + 1 < fixed.size) {
                val b = fixed[i + 1]
                val bTrim = b.text.trim()
                if (bTrim.endsWith("共同企業体") &&
                    (aTrim.endsWith("工事") || aTrim.endsWith("工区")) &&
                    a.height > 0 && b.height > 0 &&
                    maxOf(a.height, b.height).toDouble() / minOf(a.height, b.height) <= 1.25 &&
                    kotlin.math.abs(a.left - b.left) <= 30 &&
                    b.top - a.bottom <= maxOf(a.height, b.height)
                ) {
                    out.add(
                        OcrLine(
                            text = aTrim + bTrim,
                            left = minOf(a.left, b.left),
                            top = minOf(a.top, b.top),
                            right = maxOf(a.right, b.right),
                            bottom = maxOf(a.bottom, b.bottom),
                            charBoxes = null
                        )
                    )
                    i += 2
                    continue
                }
                if ((bTrim == "株式会社" || bTrim == "有限会社" || bTrim == "合同会社") &&
                    KATAKANA_CORP_NAME_RE.matches(aTrim) &&
                    a.height > 0 && b.height > 0 &&
                    maxOf(a.height, b.height).toDouble() / minOf(a.height, b.height) <= 1.5 &&
                    kotlin.math.abs(a.left - b.left) <= 30 &&
                    b.top - a.bottom <= maxOf(a.height, b.height)
                ) {
                    out.add(
                        OcrLine(
                            text = aTrim + bTrim,
                            left = minOf(a.left, b.left),
                            top = minOf(a.top, b.top),
                            right = maxOf(a.right, b.right),
                            bottom = maxOf(a.bottom, b.bottom),
                            charBoxes = null
                        )
                    )
                    i += 2
                    continue
                }
            }
            out.add(a)
            i++
        }
        return out
    }
}
