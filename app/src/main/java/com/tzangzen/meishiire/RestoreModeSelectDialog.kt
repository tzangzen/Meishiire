package com.tzangzen.meishiire

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.Button
import android.widget.CheckBox
import android.widget.ImageButton
import android.widget.RadioButton
import android.widget.TextView
import androidx.core.content.ContextCompat
import kotlin.math.roundToInt
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.card.MaterialCardView
import com.tzangzen.meishiire.util.limitContentWidth

class RestoreModeSelectDialog(
    private val context: Context,
    private val manifest: BackupManifest,
    private val localCardCount: Int,
    private val hasImagesInBackup: Boolean,
    private val onSelectMerge: () -> Unit,
    private val onSelectOverwrite: () -> Unit,
    private val onDismissWithoutAction: (() -> Unit)? = null
) {

    private val dialog = Dialog(context, R.style.Theme_Meishiire)
    private var isOverwriteSelected: Boolean = false
    private var actionSelected: Boolean = false

    fun show() {
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val view = LayoutInflater.from(context).inflate(R.layout.dialog_restore_mode_select, null)
        dialog.setContentView(view)

        dialog.window?.apply {
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        }

        // Apply safe insets for status bar and navigation bar
        val layoutTopBar = view.findViewById<View>(R.id.layoutTopBar)
        val layoutBottomBar = view.findViewById<View>(R.id.layoutBottomBar)
        ViewCompat.setOnApplyWindowInsetsListener(view) { _, insets ->
            val statusInsets = insets.getInsets(WindowInsetsCompat.Type.statusBars())
            val navInsets = insets.getInsets(WindowInsetsCompat.Type.navigationBars())

            layoutTopBar.setPadding(
                layoutTopBar.paddingLeft,
                statusInsets.top + (12 * context.resources.displayMetrics.density).toInt(),
                layoutTopBar.paddingRight,
                (8 * context.resources.displayMetrics.density).toInt()
            )

            layoutBottomBar.setPadding(
                layoutBottomBar.paddingLeft,
                layoutBottomBar.paddingTop,
                layoutBottomBar.paddingRight,
                navInsets.bottom + (12 * context.resources.displayMetrics.density).toInt()
            )
            insets
        }

        if (context is DialogHostActivity && view is ViewGroup) {
            for (i in 0 until view.childCount) {
                view.getChildAt(i).limitContentWidth()
            }
        }

        val btnClose = view.findViewById<ImageButton>(R.id.btnClose)
        val tvBackupCreatedAt = view.findViewById<TextView>(R.id.tvBackupCreatedAt)
        val tvBackupCardCount = view.findViewById<TextView>(R.id.tvBackupCardCount)
        val tvBackupImagesStatus = view.findViewById<TextView>(R.id.tvBackupImagesStatus)

        val cardModeMerge = view.findViewById<MaterialCardView>(R.id.cardModeMerge)
        val rbModeMerge = view.findViewById<RadioButton>(R.id.rbModeMerge)
        val cardModeOverwrite = view.findViewById<MaterialCardView>(R.id.cardModeOverwrite)
        val rbModeOverwrite = view.findViewById<RadioButton>(R.id.rbModeOverwrite)

        val btnSubmit = view.findViewById<Button>(R.id.btnSubmit)
        val btnCancel = view.findViewById<Button>(R.id.btnCancel)

        tvBackupCreatedAt.text = manifest.createdAt
        tvBackupCardCount.text = context.getString(R.string.dup_progress_format, manifest.cardCount, manifest.cardCount).replace(Regex("/.*"), "") + " " + context.getString(R.string.cards_count_suffix)
        tvBackupImagesStatus.setText(if (hasImagesInBackup) R.string.restore_info_has_images else R.string.restore_info_no_images)

        val typedValuePrimary = TypedValue()
        context.theme.resolveAttribute(com.google.android.material.R.attr.colorPrimary, typedValuePrimary, true)
        val colorPrimary = typedValuePrimary.data
        val colorOutline = ContextCompat.getColor(context, R.color.digital_card_border)

        val dp1 = (1.5f * context.resources.displayMetrics.density).roundToInt()
        val dp2 = (2 * context.resources.displayMetrics.density).toInt()

        fun updateSelection(overwrite: Boolean) {
            isOverwriteSelected = overwrite
            rbModeMerge.isChecked = !overwrite
            rbModeOverwrite.isChecked = overwrite

            if (!overwrite) {
                cardModeMerge.strokeWidth = dp2
                cardModeMerge.strokeColor = colorPrimary
                cardModeOverwrite.strokeWidth = dp1
                cardModeOverwrite.strokeColor = colorOutline
                btnSubmit.setText(R.string.restore_btn_do_merge)
            } else {
                cardModeMerge.strokeWidth = dp1
                cardModeMerge.strokeColor = colorOutline
                cardModeOverwrite.strokeWidth = dp2
                cardModeOverwrite.strokeColor = colorPrimary
                btnSubmit.setText(R.string.restore_btn_do_overwrite)
            }
        }

        cardModeMerge.setOnClickListener { updateSelection(false) }
        cardModeOverwrite.setOnClickListener { updateSelection(true) }

        btnClose.setOnClickListener { dialog.dismiss() }
        btnCancel.setOnClickListener { dialog.dismiss() }

        btnSubmit.setOnClickListener {
            if (isOverwriteSelected) {
                showConfirmOverwriteDialog()
            } else {
                actionSelected = true
                dialog.dismiss()
                onSelectMerge()
            }
        }

        dialog.setOnDismissListener {
            if (!actionSelected) {
                onDismissWithoutAction?.invoke()
            }
        }
        dialog.show()
    }

    private fun showConfirmOverwriteDialog() {
        val confirmDialog = Dialog(context)
        confirmDialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val confirmView = LayoutInflater.from(context).inflate(R.layout.dialog_restore_confirm_overwrite, null)
        confirmDialog.setContentView(confirmView)

        val dm = context.resources.displayMetrics
        val maxWidth = minOf((dm.widthPixels * 0.90).toInt(), (560 * dm.density).toInt())
        confirmDialog.window?.apply {
            setLayout(
                maxWidth,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        }

        val tvCardsWillBeDeleted = confirmView.findViewById<TextView>(R.id.tvCardsWillBeDeleted)
        val cbUnderstand = confirmView.findViewById<CheckBox>(R.id.cbUnderstand)
        val btnConfirm = confirmView.findViewById<Button>(R.id.btnConfirmOverwrite)
        val btnBack = confirmView.findViewById<Button>(R.id.btnBack)

        tvCardsWillBeDeleted.text = context.getString(R.string.restore_confirm_msg_cards, localCardCount)

        cbUnderstand.setOnCheckedChangeListener { _, isChecked ->
            btnConfirm.isEnabled = isChecked
            btnConfirm.alpha = if (isChecked) 1.0f else 0.4f
        }

        btnBack.setOnClickListener { confirmDialog.dismiss() }

        btnConfirm.setOnClickListener {
            actionSelected = true
            confirmDialog.dismiss()
            dialog.dismiss()
            onSelectOverwrite()
        }

        confirmDialog.show()
    }
}
