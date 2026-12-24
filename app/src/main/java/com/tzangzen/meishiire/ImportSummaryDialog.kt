package com.tzangzen.meishiire

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.View
import android.view.Window
import android.widget.Button
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

data class ImportMergedRecord(
    val name: String,
    val updatedFields: List<String>
)

data class ImportSummaryData(
    val totalProcessed: Int,
    val addedCount: Int,
    val mergedRecords: List<ImportMergedRecord>,
    val keptBothNames: List<String>,
    val skippedNames: List<String>
)

class ImportSummaryDialog(
    private val context: Context,
    private val summary: ImportSummaryData,
    private val onDone: () -> Unit,
    private val onViewNew: () -> Unit
) {

    private val dialog = Dialog(context, R.style.Theme_Meishiire)

    fun show() {
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setContentView(R.layout.dialog_import_summary)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(false)

        initViews()
        dialog.show()
    }

    private fun formatNameList(names: List<String>, maxShow: Int = 3): String {
        if (names.isEmpty()) return ""
        val shown = names.take(maxShow)
        val rest = names.size - maxShow
        val joined = shown.joinToString("、")
        return if (rest > 0) {
            "$joined ${context.getString(R.string.dup_summary_overflow_format, rest)}"
        } else {
            joined
        }
    }

    private fun initViews() {
        val rootView = dialog.findViewById<View>(android.R.id.content) ?: dialog.window?.decorView
        val layoutSummaryTopBar = dialog.findViewById<View>(R.id.layoutSummaryTopBar)

        if (rootView != null) {
            ViewCompat.setOnApplyWindowInsetsListener(rootView) { _, insets ->
                val statusInsets = insets.getInsets(WindowInsetsCompat.Type.statusBars())
                val density = context.resources.displayMetrics.density

                val resourceId = context.resources.getIdentifier("status_bar_height", "dimen", "android")
                val fallbackStatusHeight = if (resourceId > 0) context.resources.getDimensionPixelSize(resourceId) else (24 * density).toInt()
                val topPadding = if (statusInsets.top > 0) statusInsets.top else fallbackStatusHeight

                layoutSummaryTopBar?.setPadding(
                    layoutSummaryTopBar.paddingLeft,
                    topPadding + (16 * density).toInt(),
                    layoutSummaryTopBar.paddingRight,
                    layoutSummaryTopBar.paddingBottom
                )

                insets
            }
        }

        val tvSummaryTotalSub = dialog.findViewById<TextView>(R.id.tvSummaryTotalSub)
        val tvProcessedHeader = dialog.findViewById<TextView>(R.id.tvProcessedHeader)

        val tvCountAdded = dialog.findViewById<TextView>(R.id.tvCountAdded)
        val tvCountMerged = dialog.findViewById<TextView>(R.id.tvCountMerged)
        val tvMergedDetailList = dialog.findViewById<TextView>(R.id.tvMergedDetailList)

        val tvCountKeptBoth = dialog.findViewById<TextView>(R.id.tvCountKeptBoth)
        val tvKeptBothDetailList = dialog.findViewById<TextView>(R.id.tvKeptBothDetailList)

        val tvCountSkipped = dialog.findViewById<TextView>(R.id.tvCountSkipped)
        val tvSkippedDetailList = dialog.findViewById<TextView>(R.id.tvSkippedDetailList)

        val btnSummaryDone = dialog.findViewById<Button>(R.id.btnSummaryDone)
        val btnSummaryViewNew = dialog.findViewById<Button>(R.id.btnSummaryViewNew)

        tvSummaryTotalSub.text = context.getString(R.string.dup_summary_total_sub, summary.totalProcessed)
        tvProcessedHeader.text = context.getString(R.string.dup_summary_processed_header, summary.totalProcessed)

        // 1. Added
        tvCountAdded.text = summary.addedCount.toString()

        // 2. Merged
        tvCountMerged.text = summary.mergedRecords.size.toString()
        if (summary.mergedRecords.isNotEmpty()) {
            val shown = summary.mergedRecords.take(3).map {
                context.getString(R.string.dup_summary_merged_details, it.name, it.updatedFields.joinToString("、"))
            }
            val rest = summary.mergedRecords.size - 3
            val text = shown.joinToString("\n") + if (rest > 0) "\n${context.getString(R.string.dup_summary_overflow_format, rest)}" else ""
            tvMergedDetailList.text = text
        } else {
            tvMergedDetailList.text = ""
        }

        // 3. Kept both
        tvCountKeptBoth.text = summary.keptBothNames.size.toString()
        tvKeptBothDetailList.text = formatNameList(summary.keptBothNames)

        // 4. Skipped
        tvCountSkipped.text = summary.skippedNames.size.toString()
        tvSkippedDetailList.text = formatNameList(summary.skippedNames)

        // Bottom buttons
        btnSummaryDone.setOnClickListener {
            dialog.dismiss()
            onDone()
        }

        val totalNewAdded = summary.addedCount + summary.keptBothNames.size
        if (totalNewAdded > 0) {
            btnSummaryViewNew.visibility = android.view.View.VISIBLE
            btnSummaryViewNew.text = context.getString(R.string.dup_summary_btn_view_new, totalNewAdded)
            btnSummaryViewNew.setOnClickListener {
                dialog.dismiss()
                onViewNew()
            }
        } else {
            btnSummaryViewNew.visibility = android.view.View.GONE
        }
    }
}
