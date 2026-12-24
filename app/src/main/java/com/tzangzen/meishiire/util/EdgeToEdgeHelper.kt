package com.tzangzen.meishiire.util

import android.app.Activity
import android.content.res.Configuration
import android.view.View
import android.view.ViewGroup
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

object EdgeToEdgeHelper {

    fun applyEdgeToEdge(
        activity: Activity,
        rootView: View,
        applyTopPadding: Boolean = true,
        applyBottomPadding: Boolean = true
    ) {
        WindowCompat.setDecorFitsSystemWindows(activity.window, false)

        val isNightMode = (activity.resources.configuration.uiMode and
                Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

        val insetsController = WindowInsetsControllerCompat(activity.window, rootView)
        // Dark status/nav icons in light mode, light icons in dark mode
        insetsController.isAppearanceLightStatusBars = !isNightMode
        insetsController.isAppearanceLightNavigationBars = !isNightMode

        val initialPaddingLeft = rootView.paddingLeft
        val initialPaddingTop = rootView.paddingTop
        val initialPaddingRight = rootView.paddingRight
        val initialPaddingBottom = rootView.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(rootView) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(
                initialPaddingLeft,
                if (applyTopPadding) initialPaddingTop + systemBars.top else initialPaddingTop,
                initialPaddingRight,
                if (applyBottomPadding) initialPaddingBottom + systemBars.bottom else initialPaddingBottom
            )
            insets
        }
    }

    fun applyBottomInsetMargin(targetView: View, additionalMarginDp: Int = 0) {
        val density = targetView.resources.displayMetrics.density
        val extraMarginPx = (additionalMarginDp * density).toInt()
        val initialBottomMargin = (targetView.layoutParams as? ViewGroup.MarginLayoutParams)?.bottomMargin ?: 0

        ViewCompat.setOnApplyWindowInsetsListener(targetView) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val lp = v.layoutParams as? ViewGroup.MarginLayoutParams
            if (lp != null) {
                lp.bottomMargin = initialBottomMargin + systemBars.bottom + extraMarginPx
                v.layoutParams = lp
            }
            insets
        }
    }

    fun applyEdgeToEdgeWithIme(
        activity: Activity,
        rootView: View
    ) {
        WindowCompat.setDecorFitsSystemWindows(activity.window, false)

        val isNightMode = (activity.resources.configuration.uiMode and
                Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

        val insetsController = WindowInsetsControllerCompat(activity.window, rootView)
        insetsController.isAppearanceLightStatusBars = !isNightMode
        insetsController.isAppearanceLightNavigationBars = !isNightMode

        val initialPaddingLeft = rootView.paddingLeft
        val initialPaddingTop = rootView.paddingTop
        val initialPaddingRight = rootView.paddingRight
        val initialPaddingBottom = rootView.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(rootView) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            val bottomInset = kotlin.math.max(systemBars.bottom, ime.bottom)

            v.setPadding(
                initialPaddingLeft,
                initialPaddingTop + systemBars.top,
                initialPaddingRight,
                initialPaddingBottom + bottomInset
            )
            insets
        }
    }
}
