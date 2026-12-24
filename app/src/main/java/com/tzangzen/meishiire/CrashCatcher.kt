package com.tzangzen.meishiire

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import java.io.File
import java.util.Collections
import java.util.IdentityHashMap
import kotlin.system.exitProcess

object CrashCatcher {
    private const val CRASH_FILE_NAME = "last_crash_log.txt"

    fun init(context: Context) {
        val appContext = context.applicationContext
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                File(appContext.filesDir, CRASH_FILE_NAME).writeText(formatCrash(throwable))
            } catch (_: Exception) {
            }
            defaultHandler?.uncaughtException(thread, throwable) ?: exitProcess(1)
        }
    }

    internal fun formatCrash(t: Throwable): String {
        val sb = StringBuilder()
        val seen = Collections.newSetFromMap(IdentityHashMap<Throwable, Boolean>())
        var current: Throwable? = t
        var isCause = false
        while (current != null && seen.add(current)) {
            if (isCause) {
                sb.append("Caused by: ")
            }
            sb.appendLine(current.javaClass.name)
            for (frame in current.stackTrace) {
                sb.append("\tat ").appendLine(frame)
            }
            current = current.cause
            isCause = true
        }
        return sb.toString()
    }

    fun checkAndShowCrashDialog(activity: Activity) {
        val file = File(activity.filesDir, CRASH_FILE_NAME)
        if (!file.exists()) return
        val log = try { file.readText() } catch (_: Exception) { "" }
        file.delete()
        if (log.isBlank()) return

        AlertDialog.Builder(activity)
            .setTitle(R.string.crash_dialog_title)
            .setMessage(log)
            .setPositiveButton(R.string.prompt_eval_btn_copy_log) { _, _ ->
                val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("crash_log", log))
                Toast.makeText(activity, R.string.prompt_eval_toast_log_copied, Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton(R.string.btn_close, null)
            .show()
    }
}
