package com.tzangzen.meishiire.util

import android.view.View

/**
 * 大屏（smallestScreenWidthDp >= 600）时给视图左右加对称 padding，将内容列限制在 [maxWidthDp] 内并水平居中。
 */
fun View.limitContentWidth(maxWidthDp: Int = 640) {
    val maxWidthPx = (maxWidthDp * resources.displayMetrics.density).toInt()
    val basePaddingLeft = paddingLeft
    val basePaddingRight = paddingRight

    fun computeTargetHorizontalPadding(): Pair<Int, Int>? {
        if (resources.configuration.smallestScreenWidthDp < 600) {
            return basePaddingLeft to basePaddingRight
        }
        val parentView = parent as? View ?: return null
        val availableWidth = parentView.width - parentView.paddingLeft - parentView.paddingRight
        if (availableWidth <= 0) return null
        val extra = if (availableWidth > maxWidthPx) (availableWidth - maxWidthPx) / 2 else 0
        return (basePaddingLeft + extra) to (basePaddingRight + extra)
    }

    val applyPadding = Runnable {
        val (newLeft, newRight) = computeTargetHorizontalPadding() ?: return@Runnable
        if (paddingLeft != newLeft || paddingRight != newRight) {
            setPadding(newLeft, paddingTop, newRight, paddingBottom)
        }
    }

    addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
        val (newLeft, newRight) = computeTargetHorizontalPadding() ?: return@addOnLayoutChangeListener
        if (paddingLeft != newLeft || paddingRight != newRight) {
            post(applyPadding)
        }
    }
    post(applyPadding)
}
