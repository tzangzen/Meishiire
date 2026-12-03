package com.tzangzen.meishiire

import android.app.Activity
import android.os.SystemClock
import android.view.LayoutInflater
import android.widget.TextView
import androidx.annotation.StringRes
import androidx.appcompat.app.AlertDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.progressindicator.LinearProgressIndicator

/** 总进度换算：阶段 1＝整理名片（0–15%），阶段 2＝写入照片（15–100%）。纯函数，供单测。 */
internal fun backupOverallPercent(stage: Int, current: Int, total: Int): Int {
    val cur = current.coerceAtLeast(0)
    return when (stage) {
        1 -> if (total <= 0) 15 else (15 * cur.coerceAtMost(total) / total)
        else -> if (total <= 0) 100 else (15 + 85 * cur.coerceAtMost(total) / total)
    }.coerceIn(0, 100)
}

/** 还原总进度换算：阶段 1 确认、2 退避（仅覆盖）、3 照片、4 登记。纯函数，供单测。 */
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
 * 备份与批量导出进度对话框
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
    private var stage: Int = 1

    companion object {
        private const val MIN_DISPLAY_DURATION_MS = 400L
    }

    /**
     * 显示备份进度对话框，初始为阶段 1、0%、计数为空
     */
    fun show(@StringRes titleRes: Int) {
        showInternal(
            titleRes = titleRes,
            stageTitleRes = R.string.backup_stage_collect_title,
            stageDescRes = R.string.backup_stage_collect_desc
        )
    }

    /**
     * 显示还原进度对话框，初始为阶段 1、0%、计数为空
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
     * 更新备份进度，可在任意线程调用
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
     * 更新还原进度，可在任意线程调用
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
     * 查重弹窗期间临时收起或恢复显示进度弹窗，可在任意线程调用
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
     * 关闭弹窗，保证至少显示 MIN_DISPLAY_DURATION_MS 以防闪烁
     */
    fun dismiss() {
        if (isDismissed) return
        isDismissed = true

        val elapsed = SystemClock.elapsedRealtime() - showTimestamp
        val remain = MIN_DISPLAY_DURATION_MS - elapsed

        if (remain > 0) {
            viewPostDelay(remain) {
                safeDismiss()
            }
        } else {
            safeDismiss()
        }
    }

    private fun safeDismiss() {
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

    private fun viewPostDelay(delayMs: Long, action: () -> Unit) {
        val root = dialog?.window?.decorView
        if (root != null) {
            root.postDelayed(action, delayMs)
        } else {
            action()
        }
    }
}
