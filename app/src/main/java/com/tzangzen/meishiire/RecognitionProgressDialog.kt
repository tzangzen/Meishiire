package com.tzangzen.meishiire

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.SystemClock
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.StringRes
import androidx.appcompat.app.AlertDialog
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.tzangzen.meishiire.recognition.RecognitionPlanner

/**
 * 统一的名片识别进度对话框 (S12)
 * 支持阶段切换、识别方式标签、取消状态过渡以及平滑防闪烁延迟。
 */
class RecognitionProgressDialog(private val activity: Activity) {

    private var dialog: AlertDialog? = null
    private var tvTitle: TextView? = null
    private var tvBadge: TextView? = null
    private var tvStageTitle: TextView? = null
    private var tvStageDesc: TextView? = null
    private var progressBar: LinearProgressIndicator? = null
    private var layoutCancelling: LinearLayout? = null
    private var btnCancel: MaterialButton? = null

    private var showTimestamp: Long = 0L
    private var onCancelListener: (() -> Unit)? = null
    private var isDismissed: Boolean = false

    companion object {
        private const val MIN_DISPLAY_DURATION_MS = 400L
    }

    private fun providerName(): String =
        ExternalProviders.displayName(activity, AppPreferences.getExternalProvider(activity))

    /**
     * 显示统一进度对话框
     * @param titleRes 弹窗大标题资源 ID
     * @param method 识别调度方式（Gemini / 本地AI / 规则）
     * @param onCancel 取消按钮点击回调
     */
    fun show(
        @StringRes titleRes: Int,
        method: RecognitionPlanner.Method? = null,
        onCancel: (() -> Unit)? = null
    ) {
        if (activity.isFinishing || activity.isDestroyed) return

        isDismissed = false
        onCancelListener = onCancel

        val view = LayoutInflater.from(activity).inflate(R.layout.dialog_recognition_progress, null)
        tvTitle = view.findViewById(R.id.tv_dialog_title)
        tvBadge = view.findViewById(R.id.tv_method_badge)
        tvStageTitle = view.findViewById(R.id.tv_stage_title)
        tvStageDesc = view.findViewById(R.id.tv_stage_desc)
        progressBar = view.findViewById(R.id.progress_bar)
        layoutCancelling = view.findViewById(R.id.layout_cancelling)
        btnCancel = view.findViewById(R.id.btn_cancel)

        tvTitle?.setText(titleRes)

        updateMethodBadge(method)

        // 默认初始阶段：文字读取 (OCR)
        setStage(
            titleRes = R.string.recognition_stage_ocr_title,
            descRes = R.string.recognition_stage_ocr_desc
        )

        btnCancel?.setOnClickListener {
            handleCancelClicked()
        }

        dialog = MaterialAlertDialogBuilder(activity)
            .setView(view)
            .setCancelable(false)
            .create()

        dialog?.show()
        showTimestamp = SystemClock.elapsedRealtime()
    }

    /**
     * 更新当前识别方式的徽章展示
     */
    fun updateMethodBadge(method: RecognitionPlanner.Method?) {
        val badge = tvBadge ?: return
        if (method == null) {
            badge.visibility = View.GONE
            return
        }

        badge.visibility = View.VISIBLE
        val isDark = (activity.resources.configuration.uiMode and
                android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                android.content.res.Configuration.UI_MODE_NIGHT_YES

        val shape = GradientDrawable().apply {
            cornerRadius = 6f * activity.resources.displayMetrics.density
        }

        when (method) {
            RecognitionPlanner.Method.EXTERNAL -> {
                badge.text = activity.getString(R.string.recognition_method_gemini, providerName())
                if (isDark) {
                    badge.setTextColor(Color.parseColor("#F0A04B"))
                    shape.setColor(Color.parseColor("#382A1B"))
                    shape.setStroke(1, Color.parseColor("#573E20"))
                } else {
                    badge.setTextColor(Color.parseColor("#B25E00"))
                    shape.setColor(Color.parseColor("#FFF4E5"))
                    shape.setStroke(1, Color.parseColor("#FFE2B8"))
                }
            }
            RecognitionPlanner.Method.LOCAL_DIRECT -> {
                badge.setText(R.string.recognition_method_local_ai)
                if (isDark) {
                    badge.setTextColor(Color.parseColor("#68D391"))
                    shape.setColor(Color.parseColor("#1C3325"))
                    shape.setStroke(1, Color.parseColor("#285437"))
                } else {
                    badge.setTextColor(Color.parseColor("#2D7A46"))
                    shape.setColor(Color.parseColor("#EDF6F0"))
                    shape.setStroke(1, Color.parseColor("#D1EAD8"))
                }
            }
            RecognitionPlanner.Method.RULES -> {
                badge.setText(R.string.recognition_method_rules)
                if (isDark) {
                    badge.setTextColor(Color.parseColor("#68D391"))
                    shape.setColor(Color.parseColor("#1C3325"))
                    shape.setStroke(1, Color.parseColor("#285437"))
                } else {
                    badge.setTextColor(Color.parseColor("#2D7A46"))
                    shape.setColor(Color.parseColor("#EDF6F0"))
                    shape.setStroke(1, Color.parseColor("#D1EAD8"))
                }
            }
        }
        badge.background = shape
    }

    /**
     * 切换当前识别阶段文字
     * @param titleRes 阶段主标题
     * @param descRes 阶段副说明
     * @param progress 预留进度百分比参数 (0..100)，后续任务扩展使用
     * @param max 预留总量参数，后续任务扩展使用
     */
    fun setStage(
        @StringRes titleRes: Int,
        @StringRes descRes: Int,
        progress: Int? = null,
        max: Int? = null
    ) {
        tvStageTitle?.setText(titleRes)
        tvStageDesc?.setText(descRes)

        if (progress != null && max != null && max > 0) {
            progressBar?.isIndeterminate = false
            progressBar?.max = max
            progressBar?.progress = progress
        } else {
            progressBar?.isIndeterminate = true
        }
    }

    /**
     * 根据识别模式自动切换到第 2 阶段
     */
    fun setSecondStageByMethod(method: RecognitionPlanner.Method) {
        updateMethodBadge(method)
        when (method) {
            RecognitionPlanner.Method.EXTERNAL -> {
                setStage(
                    R.string.recognition_stage_gemini_title,
                    R.string.recognition_stage_gemini_desc
                )
                tvStageDesc?.text = activity.getString(R.string.recognition_stage_gemini_desc, providerName())
            }
            RecognitionPlanner.Method.LOCAL_DIRECT -> {
                setStage(
                    R.string.recognition_stage_local_ai_title,
                    R.string.recognition_stage_local_ai_desc
                )
            }
            RecognitionPlanner.Method.RULES -> {
                setStage(
                    R.string.recognition_stage_rules_title,
                    R.string.recognition_stage_rules_desc
                )
            }
        }
    }

    private fun handleCancelClicked() {
        btnCancel?.visibility = View.GONE
        layoutCancelling?.visibility = View.VISIBLE
        onCancelListener?.invoke()
    }

    /**
     * 关闭弹窗；若显示时间过短，自动平滑补偿极少量时长以防界面闪烁，绝不阻塞工作协程
     */
    fun dismiss(onDismissed: (() -> Unit)? = null) {
        if (isDismissed) return
        isDismissed = true

        val elapsed = SystemClock.elapsedRealtime() - showTimestamp
        val remain = MIN_DISPLAY_DURATION_MS - elapsed

        if (remain > 0) {
            viewPostDelay(remain) {
                safeDismiss()
                onDismissed?.invoke()
            }
        } else {
            safeDismiss()
            onDismissed?.invoke()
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
            tvBadge = null
            tvStageTitle = null
            tvStageDesc = null
            progressBar = null
            layoutCancelling = null
            btnCancel = null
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
