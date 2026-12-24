package com.tzangzen.meishiire.util

import com.tzangzen.meishiire.OcrLine
import kotlin.math.abs
import kotlin.math.min

object PaddleLineOrder {

    // Paddle 按 top 排序，同行左右块 top 抖动会颠倒
    fun fix(lines: List<OcrLine>): List<OcrLine> {
        val ls = lines.toMutableList()
        repeat(50) {
            var changed = false
            for (i in 1 until ls.size) {
                val p = ls[i - 1]
                val l = ls[i]
                val h = min(p.bottom - p.top, l.bottom - l.top).toDouble()
                if (abs((p.top + p.bottom) / 2.0 - (l.top + l.bottom) / 2.0) < 0.5 * h &&
                    l.right <= p.left + 0.3 * h &&
                    p.left - l.right < 2 * h
                ) {
                    ls[i - 1] = l
                    ls[i] = p
                    changed = true
                }
            }
            if (!changed) return ls
        }
        return ls
    }
}
