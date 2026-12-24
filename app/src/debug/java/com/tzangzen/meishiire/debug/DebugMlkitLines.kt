package com.tzangzen.meishiire.debug

import com.google.mlkit.vision.text.Text
import com.tzangzen.meishiire.CharBox
import com.tzangzen.meishiire.OcrLine

fun extractOcrLines(visionText: Text): List<OcrLine> {
    return visionText.textBlocks.flatMap { block ->
        block.lines.map { line ->
            val box = line.boundingBox
            val charBoxes = mutableListOf<CharBox>()
            for (element in line.elements) {
                val symbols = element.symbols
                if (symbols.isNotEmpty()) {
                    for (sym in symbols) {
                        val sBox = sym.boundingBox ?: element.boundingBox ?: box
                        val c = sym.text.firstOrNull() ?: continue
                        charBoxes.add(
                            CharBox(
                                char = c,
                                left = sBox?.left ?: 0,
                                right = sBox?.right ?: 0,
                                top = sBox?.top ?: 0,
                                bottom = sBox?.bottom ?: 0
                            )
                        )
                    }
                } else {
                    val elemBox = element.boundingBox ?: box
                    val elemText = element.text
                    val eWidth = ((elemBox?.right ?: 0) - (elemBox?.left ?: 0)).coerceAtLeast(0)
                    val charW = if (elemText.isNotEmpty()) eWidth / elemText.length else 0
                    var curX = elemBox?.left ?: 0
                    for (c in elemText) {
                        charBoxes.add(
                            CharBox(
                                char = c,
                                left = curX,
                                right = curX + charW,
                                top = elemBox?.top ?: 0,
                                bottom = elemBox?.bottom ?: 0
                            )
                        )
                        curX += charW
                    }
                }
            }
            val l = box?.left ?: 0
            val t = box?.top ?: 0
            val r = box?.right ?: 0
            val b = box?.bottom ?: (t + 20)
            OcrLine(
                text = line.text,
                left = l,
                top = t,
                right = r,
                bottom = b,
                charBoxes = if (charBoxes.isNotEmpty()) charBoxes else null
            )
        }
    }
}
