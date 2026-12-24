package com.tzangzen.meishiire

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import kotlin.system.exitProcess

object CrashCatcher {
    private const val CRASH_FILE_NAME = "last_crash_log.txt"

    fun init(context: Context) {
        val appContext = context.applicationContext
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val sw = StringWriter()
                throwable.printStackTrace(PrintWriter(sw))
                File(appContext.filesDir, CRASH_FILE_NAME).writeText(sw.toString())
            } catch (_: Exception) {
            }
            defaultHandler?.uncaughtException(thread, throwable) ?: exitProcess(1)
        }
    }

    fun checkAndShowCrashDialog(activity: Activity) {
        val file = File(activity.filesDir, CRASH_FILE_NAME)
        if (!file.exists()) return
        val log = try { file.readText() } catch (_: Exception) { "" }
        file.delete()
        if (log.isBlank()) return

        AlertDialog.Builder(activity)
            .setTitle("检测到上次闪退日志")
            .setMessage(log)
            .setPositiveButton("复制日志") { _, _ ->
                val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("crash_log", log))
                Toast.makeText(activity, "已复制到剪贴板", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("关闭", null)
            .show()
    }
}
