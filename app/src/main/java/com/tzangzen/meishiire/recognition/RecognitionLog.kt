package com.tzangzen.meishiire.recognition

import com.tzangzen.meishiire.BuildConfig
import java.text.SimpleDateFormat
import java.util.ArrayDeque
import java.util.Date
import java.util.Locale

object RecognitionLog {
    const val MAX_ENTRIES = 50

    data class Attempt(
        val method: RecognitionPlanner.Method,
        val label: String?,
        val elapsedMs: Long,
        val result: String
    )

    data class Entry(
        val timeMs: Long,
        val attempts: List<Attempt>,
        val adopted: RecognitionPlanner.Method?,
        val fusion: String = ""
    )

    internal var debugBuild: Boolean = BuildConfig.DEBUG
    @Volatile
    var enabled: Boolean = false

    private val lock = Any()
    private val entries = ArrayDeque<Entry>(MAX_ENTRIES)

    fun isActive(): Boolean = debugBuild && enabled

    fun record(entry: Entry) {
        if (!isActive()) return
        synchronized(lock) {
            if (!isActive()) return
            while (entries.size >= MAX_ENTRIES) {
                entries.removeFirst()
            }
            entries.addLast(entry)
        }
    }

    fun snapshot(): List<Entry> = synchronized(lock) {
        entries.toList()
    }

    fun clear() {
        synchronized(lock) {
            entries.clear()
        }
    }

    fun formatLine(e: Entry): String {
        val timeStr = SimpleDateFormat("MM-dd HH:mm:ss", Locale.US).format(Date(e.timeMs))
        val parts = ArrayList<String>(e.attempts.size + 3)
        parts.add(timeStr)
        for (attempt in e.attempts) {
            val labelPart = if (!attempt.label.isNullOrEmpty()) "[${attempt.label}]" else ""
            parts.add("${attempt.method.name}$labelPart ${attempt.elapsedMs}ms ${attempt.result}")
        }
        if (e.fusion.isNotEmpty()) {
            parts.add("融合[${e.fusion}]")
        }
        val adoptedStr = e.adopted?.name ?: "无"
        parts.add("采用=$adoptedStr")
        return parts.joinToString(" | ")
    }

    fun formatAll(): String {
        val list = snapshot()
        if (list.isEmpty()) return ""
        return list.asReversed().joinToString("\n") { formatLine(it) }
    }
}
