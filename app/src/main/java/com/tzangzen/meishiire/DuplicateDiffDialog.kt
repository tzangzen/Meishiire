package com.tzangzen.meishiire

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.Window
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import android.widget.Button
import android.widget.CheckBox
import android.widget.ImageButton
import android.graphics.Bitmap
import android.graphics.Matrix
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.tzangzen.meishiire.util.limitContentWidth

enum class DuplicateScenario {
    CSV_IMPORT,
    ADD_CARD,
    BACKUP_RESTORE
}

sealed class DuplicateUserChoice {
    data class Merge(val fieldChoices: Map<String, PickSide>, val applyToRest: Boolean) : DuplicateUserChoice()
    data class KeepBoth(val applyToRest: Boolean) : DuplicateUserChoice()
    data class Skip(val applyToRest: Boolean) : DuplicateUserChoice()
    object Abort : DuplicateUserChoice()
}

class DuplicateDiffDialog(
    private val context: Context,
    private val existing: Meishi,
    private val incoming: Meishi,
    private val reasons: List<DuplicateReasonItem>,
    private val isNameOnlyMatch: Boolean,
    private val currentIndex: Int,
    private val totalDuplicates: Int,
    private val csvRowIndex: Int = 0,
    private val scenario: DuplicateScenario = DuplicateScenario.CSV_IMPORT,
    private val customIncomingSubInfo: String? = null,
    private val incomingFrontRotationDegrees: Int = 0,
    private val onDecision: (DuplicateUserChoice) -> Unit
) {

    private val dialog = Dialog(context, R.style.Theme_Meishiire)
    private val choicesMap = mutableMapOf<String, PickSide>()
    private var isNameOnlyExpanded = false

    fun show() {
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setContentView(R.layout.dialog_duplicate_diff)
        dialog.window?.apply {
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        }
        dialog.setCancelable(false)

        initViews()
        dialog.show()
    }

    private fun initViews() {
        val rootView = dialog.findViewById<View>(android.R.id.content) ?: dialog.window?.decorView
        val layoutTopBar = dialog.findViewById<View>(R.id.layoutTopBar)
        val layoutBottomBar = dialog.findViewById<View>(R.id.layoutBottomBar)

        if (rootView != null) {
            ViewCompat.setOnApplyWindowInsetsListener(rootView) { _, insets ->
                val statusInsets = insets.getInsets(WindowInsetsCompat.Type.statusBars())
                val navInsets = insets.getInsets(WindowInsetsCompat.Type.navigationBars())
                val density = context.resources.displayMetrics.density

                val resourceId = context.resources.getIdentifier("status_bar_height", "dimen", "android")
                val fallbackStatusHeight = if (resourceId > 0) context.resources.getDimensionPixelSize(resourceId) else (24 * density).toInt()
                val topPadding = if (statusInsets.top > 0) statusInsets.top else fallbackStatusHeight

                layoutTopBar?.setPadding(
                    layoutTopBar.paddingLeft,
                    topPadding + (8 * density).toInt(),
                    layoutTopBar.paddingRight,
                    (6 * density).toInt()
                )

                layoutBottomBar?.setPadding(
                    layoutBottomBar.paddingLeft,
                    layoutBottomBar.paddingTop,
                    layoutBottomBar.paddingRight,
                    navInsets.bottom + (12 * density).toInt()
                )
                insets
            }
        }

        if (context is DialogHostActivity) {
            val contentRoot = dialog.findViewById<ViewGroup>(android.R.id.content)?.getChildAt(0) as? ViewGroup
            if (contentRoot != null) {
                for (i in 0 until contentRoot.childCount) {
                    contentRoot.getChildAt(i).limitContentWidth()
                }
            }
        }

        val tvProgressFraction = dialog.findViewById<TextView>(R.id.tvProgressFraction)
        val progressIndicator = dialog.findViewById<ProgressBar>(R.id.progressIndicator)
        val btnClose = dialog.findViewById<ImageButton>(R.id.btnClose)
        val layoutReasonsList = dialog.findViewById<LinearLayout>(R.id.layoutReasonsList)
        val tvWarnNameOnly = dialog.findViewById<TextView>(R.id.tvWarnNameOnly)

        val ivPreviewExisting = dialog.findViewById<ImageView>(R.id.ivPreviewExisting)
        val ivPreviewIncoming = dialog.findViewById<ImageView>(R.id.ivPreviewIncoming)
        val tvExistingTag = dialog.findViewById<TextView>(R.id.tvExistingTag)
        val tvIncomingTag = dialog.findViewById<TextView>(R.id.tvIncomingTag)
        val tvExistingSubInfo = dialog.findViewById<TextView>(R.id.tvExistingSubInfo)
        val tvIncomingSubInfo = dialog.findViewById<TextView>(R.id.tvIncomingSubInfo)

        val cardDiffFields = dialog.findViewById<View>(R.id.cardDiffFields)
        val layoutDiffFieldsList = dialog.findViewById<LinearLayout>(R.id.layoutDiffFieldsList)
        val cardSameFields = dialog.findViewById<View>(R.id.cardSameFields)
        val layoutSameFieldsHeader = dialog.findViewById<LinearLayout>(R.id.layoutSameFieldsHeader)
        val tvSameFieldsCount = dialog.findViewById<TextView>(R.id.tvSameFieldsCount)
        val tvSameFieldsToggleAction = dialog.findViewById<TextView>(R.id.tvSameFieldsToggleAction)
        val layoutSameFieldsContent = dialog.findViewById<LinearLayout>(R.id.layoutSameFieldsContent)

        val cbApplyToRest = dialog.findViewById<CheckBox>(R.id.cbApplyToRest)
        val tvApplyToRestSub = dialog.findViewById<TextView>(R.id.tvApplyToRestSub)
        val btnActionPrimary = dialog.findViewById<Button>(R.id.btnActionPrimary)
        val btnActionSecondary = dialog.findViewById<Button>(R.id.btnActionSecondary)
        val btnActionSkip = dialog.findViewById<Button>(R.id.btnActionSkip)
        val tvNameOnlyHint = dialog.findViewById<TextView>(R.id.tvNameOnlyHint)

        if (totalDuplicates <= 1) {
            tvProgressFraction.visibility = View.GONE
            progressIndicator?.visibility = View.GONE
        } else {
            tvProgressFraction.visibility = View.VISIBLE
            tvProgressFraction.text = context.getString(R.string.dup_progress_format, currentIndex, totalDuplicates)
            progressIndicator?.visibility = View.VISIBLE
            progressIndicator?.max = totalDuplicates
            progressIndicator?.progress = currentIndex
        }

        btnClose.setOnClickListener {
            if (scenario == DuplicateScenario.ADD_CARD) {
                dialog.dismiss()
                onDecision(DuplicateUserChoice.Abort)
            } else {
                AlertDialog.Builder(context)
                    .setTitle(R.string.dup_abort_title)
                    .setMessage(context.getString(R.string.dup_abort_message, currentIndex - 1, totalDuplicates - currentIndex + 1))
                    .setNegativeButton(R.string.dup_abort_btn_continue, null)
                    .setPositiveButton(R.string.dup_abort_btn_abort) { _, _ ->
                        dialog.dismiss()
                        onDecision(DuplicateUserChoice.Abort)
                    }
                    .show()
            }
        }

        layoutReasonsList.removeAllViews()
        for (item in reasons) {
            val tv = TextView(context).apply {
                text = "${item.title}: ${item.matchedValue}"
                textSize = 13.5f
                setTextColor(context.getColor(R.color.text_primary))
                setPadding(0, 4, 0, 4)
            }
            layoutReasonsList.addView(tv)
        }

        fun renderCardThumb(card: Meishi, imageView: ImageView, rotationDegrees: Int = 0) {
            val imgPath = card.imagePath
            if (imgPath.isNotBlank() && java.io.File(imgPath).exists()) {
                val bmp = ImageUtils.loadThumbnailBitmap(imgPath, 180, 180)
                if (bmp != null && rotationDegrees != 0) {
                    val matrix = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
                    val rotatedBmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, matrix, true)
                    imageView.setImageBitmap(rotatedBmp)
                } else {
                    imageView.setImageBitmap(bmp)
                }
            } else {
                val digitalBmp = DigitalCardThumbGenerator.generate(context, card)
                imageView.setImageBitmap(digitalBmp)
            }
        }
        renderCardThumb(existing, ivPreviewExisting, 0)
        renderCardThumb(incoming, ivPreviewIncoming, incomingFrontRotationDegrees)

        tvExistingTag?.setText(
            if (scenario == DuplicateScenario.BACKUP_RESTORE) R.string.dup_tag_existing_current
            else R.string.dup_tag_existing
        )

        tvExistingSubInfo.text = if (existing.createdAt.isNotEmpty()) {
            context.getString(R.string.dup_entry_date_format, existing.createdAt.take(10))
        } else ""

        tvIncomingTag?.setText(
            when (scenario) {
                DuplicateScenario.BACKUP_RESTORE -> R.string.dup_tag_backup
                DuplicateScenario.ADD_CARD -> R.string.dup_tag_new_card
                else -> R.string.dup_tag_incoming
            }
        )

        tvIncomingSubInfo.text = when {
            customIncomingSubInfo != null -> customIncomingSubInfo
            scenario == DuplicateScenario.ADD_CARD -> {
                if (incoming.imagePath.isNotBlank()) context.getString(R.string.dup_card_has_scan)
                else context.getString(R.string.dup_card_no_scan)
            }
            scenario == DuplicateScenario.BACKUP_RESTORE -> {
                val hasImg = incoming.imagePath.isNotBlank() && java.io.File(incoming.imagePath).exists()
                val imgStatus = if (hasImg) context.getString(R.string.dup_card_has_scan) else context.getString(R.string.dup_card_no_scan)
                val dateStr = if (incoming.createdAt.isNotEmpty()) incoming.createdAt.take(10) else ""
                context.getString(R.string.dup_backup_sub_format, dateStr, imgStatus)
            }
            else -> {
                if (incoming.imagePath.isEmpty()) context.getString(R.string.dup_csv_row_no_scan, csvRowIndex)
                else context.getString(R.string.dup_csv_row_format, csvRowIndex)
            }
        }

        val diffItems = DuplicateDiffEngine.compareFields(context, existing, incoming)
        diffItems.forEach { choicesMap[it.fieldKey] = it.selectedSide }

        val diffOnlyList = diffItems.filter { it.isDifferent }
        val sameList = diffItems.filter { !it.isDifferent && (it.existingValue.isNotEmpty() || it.incomingValue.isNotEmpty()) }

        val config = context.resources.configuration
        val isNarrowOrLargeFont = (config.screenWidthDp < 360) || (config.fontScale > 1.15f)

        fun updateMergeButtonText() {
            val updateCount = diffOnlyList.count { choicesMap[it.fieldKey] == PickSide.INCOMING && it.incomingValue.isNotBlank() }
            btnActionPrimary.text = when (scenario) {
                DuplicateScenario.ADD_CARD -> context.getString(R.string.dup_btn_merge_update)
                DuplicateScenario.BACKUP_RESTORE -> {
                    if (updateCount > 0) context.getString(R.string.dup_btn_merge_backup_with_count, updateCount)
                    else context.getString(R.string.dup_btn_merge_backup_no_update)
                }
                DuplicateScenario.CSV_IMPORT -> {
                    if (updateCount > 0) context.getString(R.string.dup_btn_merge_with_count, updateCount)
                    else context.getString(R.string.dup_btn_merge_no_update)
                }
            }
        }

        layoutDiffFieldsList.removeAllViews()
        val inflater = LayoutInflater.from(context)
        for (item in diffOnlyList) {
            val rowView = inflater.inflate(R.layout.item_duplicate_diff_row, layoutDiffFieldsList, false)
            val tvLabel = rowView.findViewById<TextView>(R.id.tvFieldLabel)
            val cellExisting = rowView.findViewById<LinearLayout>(R.id.cellExisting)
            val cellIncoming = rowView.findViewById<LinearLayout>(R.id.cellIncoming)
            val tvPrefixExisting = rowView.findViewById<TextView>(R.id.tvPrefixExisting)
            val tvPrefixIncoming = rowView.findViewById<TextView>(R.id.tvPrefixIncoming)
            val tvCheckExisting = rowView.findViewById<TextView>(R.id.tvCheckExisting)
            val tvCheckIncoming = rowView.findViewById<TextView>(R.id.tvCheckIncoming)
            val tvValExisting = rowView.findViewById<TextView>(R.id.tvValExisting)
            val tvValIncoming = rowView.findViewById<TextView>(R.id.tvValIncoming)
            val tvFieldHint = rowView.findViewById<TextView>(R.id.tvFieldHint)

            tvLabel.setText(item.fieldLabelResId)
            tvValExisting.text = if (item.existingValue.isNotEmpty()) item.existingValue else context.getString(R.string.dup_val_empty)
            tvValIncoming.text = if (item.incomingValue.isNotEmpty()) item.incomingValue else context.getString(R.string.dup_val_empty)

            // Card header labels based on scenario
            val incomingTagRes = when (scenario) {
                DuplicateScenario.ADD_CARD -> R.string.dup_tag_new_card
                DuplicateScenario.BACKUP_RESTORE -> R.string.dup_tag_backup
                DuplicateScenario.CSV_IMPORT -> R.string.dup_tag_incoming
            }
            tvPrefixExisting.setText(if (scenario == DuplicateScenario.BACKUP_RESTORE) R.string.dup_tag_existing_current else R.string.dup_tag_existing)
            tvPrefixIncoming.setText(incomingTagRes)

            if (item.hintResId != 0) {
                val adaptedHintRes = when (item.hintResId) {
                    R.string.dup_hint_incoming_more_complete -> when (scenario) {
                        DuplicateScenario.ADD_CARD -> R.string.dup_hint_incoming_more_complete_new
                        DuplicateScenario.BACKUP_RESTORE -> R.string.dup_hint_incoming_more_complete_backup
                        else -> R.string.dup_hint_incoming_more_complete
                    }
                    R.string.dup_hint_different_default_incoming -> when (scenario) {
                        DuplicateScenario.ADD_CARD -> R.string.dup_hint_different_default_incoming_new
                        DuplicateScenario.BACKUP_RESTORE -> R.string.dup_hint_different_default_incoming_backup
                        else -> R.string.dup_hint_different_default_incoming
                    }
                    else -> item.hintResId
                }
                tvFieldHint.setText(adaptedHintRes)
            } else {
                tvFieldHint.text = ""
            }

            val primaryTextColor = context.getColor(R.color.md_theme_primary)
            val secondaryTextColor = context.getColor(R.color.text_secondary)
            val onPrimaryColor = context.getColor(R.color.md_theme_onPrimary)

            fun updateCardSelection(isExistingSelected: Boolean) {
                if (isExistingSelected) {
                    cellExisting.setBackgroundResource(R.drawable.bg_diff_choice_card_selected)
                    tvPrefixExisting.setTextColor(primaryTextColor)
                    tvPrefixExisting.setTypeface(null, android.graphics.Typeface.BOLD)
                    tvValExisting.setTextColor(primaryTextColor)
                    tvValExisting.setTypeface(null, android.graphics.Typeface.BOLD)
                    tvCheckExisting.setBackgroundResource(R.drawable.bg_diff_check_circle_selected)
                    tvCheckExisting.setTextColor(onPrimaryColor)
                    tvCheckExisting.text = "✓"

                    cellIncoming.setBackgroundResource(R.drawable.bg_diff_choice_card_unselected)
                    tvPrefixIncoming.setTextColor(secondaryTextColor)
                    tvPrefixIncoming.setTypeface(null, android.graphics.Typeface.NORMAL)
                    tvValIncoming.setTextColor(secondaryTextColor)
                    tvValIncoming.setTypeface(null, android.graphics.Typeface.NORMAL)
                    tvCheckIncoming.setBackgroundResource(R.drawable.bg_diff_check_circle_unselected)
                    tvCheckIncoming.setTextColor(android.graphics.Color.TRANSPARENT)
                    tvCheckIncoming.text = ""
                } else {
                    cellExisting.setBackgroundResource(R.drawable.bg_diff_choice_card_unselected)
                    tvPrefixExisting.setTextColor(secondaryTextColor)
                    tvPrefixExisting.setTypeface(null, android.graphics.Typeface.NORMAL)
                    tvValExisting.setTextColor(secondaryTextColor)
                    tvValExisting.setTypeface(null, android.graphics.Typeface.NORMAL)
                    tvCheckExisting.setBackgroundResource(R.drawable.bg_diff_check_circle_unselected)
                    tvCheckExisting.setTextColor(android.graphics.Color.TRANSPARENT)
                    tvCheckExisting.text = ""

                    cellIncoming.setBackgroundResource(R.drawable.bg_diff_choice_card_selected)
                    tvPrefixIncoming.setTextColor(primaryTextColor)
                    tvPrefixIncoming.setTypeface(null, android.graphics.Typeface.BOLD)
                    tvValIncoming.setTextColor(primaryTextColor)
                    tvValIncoming.setTypeface(null, android.graphics.Typeface.BOLD)
                    tvCheckIncoming.setBackgroundResource(R.drawable.bg_diff_check_circle_selected)
                    tvCheckIncoming.setTextColor(onPrimaryColor)
                    tvCheckIncoming.text = "✓"
                }
            }

            // Apply lock state and initial selection
            when (item.lockState) {
                DiffLockState.LOCKED_TO_EXISTING -> {
                    updateCardSelection(true)
                    cellExisting.isClickable = false
                    cellIncoming.isClickable = false
                    cellIncoming.alpha = 0.45f
                }
                DiffLockState.LOCKED_TO_INCOMING -> {
                    updateCardSelection(false)
                    cellExisting.isClickable = false
                    cellIncoming.isClickable = false
                    cellExisting.alpha = 0.45f
                }
                DiffLockState.UNLOCKED -> {
                    val isEx = (item.selectedSide == PickSide.EXISTING)
                    updateCardSelection(isEx)

                    cellExisting.setOnClickListener {
                        choicesMap[item.fieldKey] = PickSide.EXISTING
                        updateCardSelection(true)
                        updateMergeButtonText()
                    }
                    cellIncoming.setOnClickListener {
                        choicesMap[item.fieldKey] = PickSide.INCOMING
                        updateCardSelection(false)
                        updateMergeButtonText()
                    }
                }
            }

            layoutDiffFieldsList.addView(rowView)
        }

        if (sameList.isNotEmpty()) {
            cardSameFields.visibility = View.VISIBLE
            tvSameFieldsCount.text = context.getString(R.string.dup_same_fields_summary, sameList.size)
            layoutSameFieldsContent.removeAllViews()

            for (s in sameList) {
                val rowSame = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    setPadding(0, 4, 0, 4)
                }
                val tvL = TextView(context).apply {
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    setText(s.fieldLabelResId)
                    textSize = 12.5f
                    setTextColor(context.getColor(R.color.text_secondary))
                }
                val tvV = TextView(context).apply {
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 2f)
                    text = s.existingValue
                    textSize = 12.5f
                    setTextColor(context.getColor(R.color.text_primary))
                }
                rowSame.addView(tvL)
                rowSame.addView(tvV)
                layoutSameFieldsContent.addView(rowSame)
            }

            var isSameExpanded = false
            layoutSameFieldsHeader.setOnClickListener {
                isSameExpanded = !isSameExpanded
                layoutSameFieldsContent.visibility = if (isSameExpanded) View.VISIBLE else View.GONE
                tvSameFieldsToggleAction.setText(if (isSameExpanded) R.string.dup_same_fields_collapse else R.string.dup_same_fields_expand)
            }
        } else {
            cardSameFields.visibility = View.GONE
        }

        val remainingDuplicates = totalDuplicates - currentIndex
        if (scenario != DuplicateScenario.ADD_CARD && remainingDuplicates > 0 && !isNameOnlyMatch) {
            cbApplyToRest.visibility = View.VISIBLE
            tvApplyToRestSub.visibility = View.VISIBLE
            cbApplyToRest.text = context.getString(R.string.dup_apply_to_rest, remainingDuplicates)
        } else {
            cbApplyToRest.visibility = View.GONE
            tvApplyToRestSub.visibility = View.GONE
            cbApplyToRest.isChecked = false
        }

        if (isNameOnlyMatch) {
            tvWarnNameOnly.visibility = View.VISIBLE
            cardDiffFields.visibility = View.GONE
            tvNameOnlyHint.visibility = View.VISIBLE

            btnActionPrimary.setText(if (scenario == DuplicateScenario.ADD_CARD) R.string.dup_btn_save_as_new else R.string.dup_btn_keep_both)
            btnActionSecondary.setText(R.string.dup_btn_merge_ask)

            btnActionPrimary.setOnClickListener {
                dialog.dismiss()
                onDecision(DuplicateUserChoice.KeepBoth(applyToRest = false))
            }

            btnActionSecondary.setOnClickListener {
                if (!isNameOnlyExpanded) {
                    isNameOnlyExpanded = true
                    cardDiffFields.visibility = View.VISIBLE
                    tvNameOnlyHint.visibility = View.GONE
                    updateMergeButtonText()
                    btnActionSecondary.setText(if (scenario == DuplicateScenario.ADD_CARD) R.string.dup_btn_save_as_new else R.string.dup_btn_keep_both)

                    btnActionPrimary.setOnClickListener {
                        dialog.dismiss()
                        onDecision(DuplicateUserChoice.Merge(choicesMap, applyToRest = false))
                    }
                    btnActionSecondary.setOnClickListener {
                        dialog.dismiss()
                        onDecision(DuplicateUserChoice.KeepBoth(applyToRest = false))
                    }
                }
            }
        } else {
            tvWarnNameOnly.visibility = View.GONE
            cardDiffFields.visibility = View.VISIBLE
            tvNameOnlyHint.visibility = View.GONE

            updateMergeButtonText()
            btnActionSecondary.setText(if (scenario == DuplicateScenario.ADD_CARD) R.string.dup_btn_save_as_new else R.string.dup_btn_keep_both)

            btnActionPrimary.setOnClickListener {
                dialog.dismiss()
                onDecision(DuplicateUserChoice.Merge(choicesMap, cbApplyToRest.isChecked))
            }

            btnActionSecondary.setOnClickListener {
                dialog.dismiss()
                onDecision(DuplicateUserChoice.KeepBoth(cbApplyToRest.isChecked))
            }
        }

        if (scenario == DuplicateScenario.ADD_CARD) {
            btnActionSkip.setText(R.string.dup_btn_discard)
            btnActionSkip.setOnClickListener {
                dialog.dismiss()
                onDecision(DuplicateUserChoice.Abort)
            }
        } else {
            val skipTextRes = if (scenario == DuplicateScenario.BACKUP_RESTORE) R.string.dup_btn_skip_keep_existing else R.string.dup_btn_skip
            btnActionSkip.setText(skipTextRes)
            btnActionSkip.setOnClickListener {
                dialog.dismiss()
                val applyRest = if (isNameOnlyMatch) false else cbApplyToRest.isChecked
                onDecision(DuplicateUserChoice.Skip(applyRest))
            }
        }
    }
}
