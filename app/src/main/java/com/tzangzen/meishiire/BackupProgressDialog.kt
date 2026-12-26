package com.tzangzen.meishiire

import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.LayoutInflater
import android.widget.TextView
import androidx.annotation.StringRes
import androidx.appcompat.app.AlertDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.progressindicator.LinearProgressIndicator

/** Overall progress: stage 1 = collect cards (0-15%), stage 2 = write photos (15-100%). Pure helper for unit tests. */
internal fun backupOverallPercent(stage: Int, current: Int, total: Int): Int {
    val cur = current.coerceAtLeast(0)
    return when (stage) {
        1 -> if (total <= 0) 15 else (15 * cur.coerceAtMost(total) / total)
        else -> if (total <= 0) 100 else (15 + 85 * cur.coerceAtMost(total) / total)
    }.coerceIn(0, 100)
}

/** Restore overall progress: 1 = check, 2 = stash (overwrite only), 3 = photos, 4 = register. Pure helper for unit tests. */
internal fun restoreOverallPercent(isOverwrite: Boolean, stage: Int, current: Int, total: Int): Int {
    val cur = current.coerceAtLeast(0)
    val (lo, hi) = if (isOverwrite) {
        when (stage) {
            1 -> 0 to 10
            2 -> 10 to 35
            3 -> 35 to 75
            else -> 75 to 100
        }
    } else {
        when (stage) {
            1 -> 0 to 15
            2 -> 15 to 15
            3 -> 15 to 70
            else -> 70 to 100
        }
    }
    val pct = if (total <= 0) hi else lo + ((hi - lo).toLong() * cur.coerceAtMost(total) / total).toInt()
    return pct.coerceIn(0, 100)
}

/**
 * Progress dialog for backup and batch export
 */
class BackupProgressDialog(private val activity: Activity) {

    private var dialog: AlertDialog? = null
    private var tvTitle: TextView? = null
    private var tvStageTitle: TextView? = null
    private var tvStageDesc: TextView? = null
    private var tvCount: TextView? = null
    private var tvPercent: TextView? = null
    private var progressBar: LinearProgressIndicator? = null

    private var showTimestamp: Long = 0L
    private var isDismissed: Boolean = false
    private var dismissFinished: Boolean = false
    private val dismissCallbacks = mutableListOf<() -> Unit>()
    private var pendingDismissRunnable: Runnable? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var stage: Int = 1

    companion object {
        private const val MIN_DISPLAY_DURATION_MS = 400L
    }

    /**
     * Show backup progress dialog initialized to stage 1, 0%, empty count
     */
    fun show(@StringRes titleRes: Int) {
        showInternal(
            titleRes = titleRes,
            stageTitleRes = R.string.backup_stage_collect_title,
            stageDescRes = R.string.backup_stage_collect_desc
        )
    }

    /**
     * Show restore progress dialog initialized to stage 1, 0%, empty count
     */
    fun showRestore() {
        showInternal(
            titleRes = R.string.backup_progress_title_restore,
            stageTitleRes = R.string.restore_stage_check_title,
            stageDescRes = R.string.restore_stage_check_desc
        )
    }

    private fun showInternal(
        @StringRes titleRes: Int,
        @StringRes stageTitleRes: Int,
        @StringRes stageDescRes: Int
    ) {
        if (activity.isFinishing || activity.isDestroyed) return

        isDismissed = false
        dismissFinished = false
        pendingDismissRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingDismissRunnable = null
        dismissCallbacks.clear()
        stage = 1

        val view = LayoutInflater.from(activity).inflate(R.layout.dialog_backup_progress, null)
        tvTitle = view.findViewById(R.id.tv_dialog_title)
        tvStageTitle = view.findViewById(R.id.tv_stage_title)
        tvStageDesc = view.findViewById(R.id.tv_stage_desc)
        tvCount = view.findViewById(R.id.tv_count)
        tvPercent = view.findViewById(R.id.tv_percent)
        progressBar = view.findViewById(R.id.progress_bar)

        tvTitle?.setText(titleRes)
        tvStageTitle?.setText(stageTitleRes)
        tvStageDesc?.setText(stageDescRes)
        progressBar?.max = 100
        progressBar?.progress = 0
        tvPercent?.text = "0%"
        tvCount?.text = ""

        dialog = MaterialAlertDialogBuilder(activity)
            .setView(view)
            .setCancelable(false)
            .create()

        dialog?.show()
        showTimestamp = SystemClock.elapsedRealtime()
    }

    /**
     * Update backup progress; safe to call from any thread
     */
    fun reportBackup(stage: Int, current: Int, total: Int) {
        if (activity.isFinishing || activity.isDestroyed) return
        activity.runOnUiThread {
            if (isDismissed || activity.isFinishing || activity.isDestroyed) return@runOnUiThread
            if (stage != this.stage) {
                this.stage = stage
                if (stage == 1) {
                    tvStageTitle?.setText(R.string.backup_stage_collect_title)
                    tvStageDesc?.setText(R.string.backup_stage_collect_desc)
                } else {
                    tvStageTitle?.setText(R.string.backup_stage_photos_title)
                    tvStageDesc?.setText(R.string.backup_stage_photos_desc)
                }
            }
            val percent = backupOverallPercent(stage, current, total)
            progressBar?.max = 100
            progressBar?.progress = percent
            tvPercent?.text = "$percent%"
            tvCount?.text = if (total > 0) {
                activity.getString(R.string.dup_progress_format, current.coerceAtMost(total), total)
            } else {
                ""
            }
        }
    }

    /**
     * Update restore progress; safe to call from any thread
     */
    fun reportRestore(isOverwrite: Boolean, stage: Int, current: Int, total: Int) {
        if (activity.isFinishing || activity.isDestroyed) return
        activity.runOnUiThread {
            if (isDismissed || activity.isFinishing || activity.isDestroyed) return@runOnUiThread
            if (stage != this.stage) {
                this.stage = stage
                val (titleRes, descRes) = when (stage) {
                    1 -> R.string.restore_stage_check_title to R.string.restore_stage_check_desc
                    2 -> R.string.restore_stage_stash_title to R.string.restore_stage_stash_desc
                    3 -> R.string.restore_stage_photos_title to R.string.restore_stage_photos_desc
                    else -> R.string.restore_stage_register_title to R.string.restore_stage_register_desc
                }
                tvStageTitle?.setText(titleRes)
                tvStageDesc?.setText(descRes)
            }
            val percent = restoreOverallPercent(isOverwrite, stage, current, total)
            progressBar?.max = 100
            progressBar?.progress = percent
            tvPercent?.text = "$percent%"
            tvCount?.text = if (stage == 4 && isOverwrite && total > 0) {
                activity.getString(R.string.dup_progress_format, current.coerceAtMost(total), total)
            } else {
                ""
            }
        }
    }

    /**
     * Temporarily hide or show progress dialog during duplicate prompts; safe from any thread
     */
    fun setCollapsed(collapsed: Boolean) {
        if (activity.isFinishing || activity.isDestroyed) return
        activity.runOnUiThread {
            if (isDismissed || activity.isFinishing || activity.isDestroyed) return@runOnUiThread
            if (collapsed) {
                dialog?.hide()
            } else {
                dialog?.show()
            }
        }
    }

    /**
     * Dismiss dialog after at least MIN_DISPLAY_DURATION_MS to prevent flicker.
     * [onDismissed] is guaranteed to run once on every path after the dialog is closed.
     */
    fun dismiss(onDismissed: (() -> Unit)? = null) {
        if (onDismissed != null) {
            if (dismissFinished) {
                onDismissed()
                return
            }
            dismissCallbacks.add(onDismissed)
        }
        if (isDismissed) return
        isDismissed = true

        val elapsed = SystemClock.elapsedRealtime() - showTimestamp
        val remain = MIN_DISPLAY_DURATION_MS - elapsed

        if (remain > 0 && dialog?.isShowing == true && !activity.isFinishing && !activity.isDestroyed) {
            val runnable = Runnable {
                pendingDismissRunnable = null
                finishDismiss()
            }
            pendingDismissRunnable = runnable
            mainHandler.postDelayed(runnable, remain)
        } else {
            finishDismiss()
        }
    }

    /**
     * Synchronously close dialog during caller teardown to avoid WindowLeaked without firing pending UI callbacks.
     */
    fun dismissNow() {
        isDismissed = true
        dismissFinished = true
        pendingDismissRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingDismissRunnable = null
        dismissCallbacks.clear()
        safeDismissDialog()
    }

    private fun finishDismiss() {
        if (dismissFinished) return
        dismissFinished = true
        pendingDismissRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingDismissRunnable = null
        safeDismissDialog()
        val callbacks = dismissCallbacks.toList()
        dismissCallbacks.clear()
        callbacks.forEach { it() }
    }

    private fun safeDismissDialog() {
        try {
            if (!activity.isFinishing && !activity.isDestroyed && dialog?.isShowing == true) {
                dialog?.dismiss()
            }
        } catch (_: Exception) {
        } finally {
            dialog = null
            tvTitle = null
            tvStageTitle = null
            tvStageDesc = null
            tvCount = null
            tvPercent = null
            progressBar = null
        }
    }
}
