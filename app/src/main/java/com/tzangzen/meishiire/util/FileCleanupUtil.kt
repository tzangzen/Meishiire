package com.tzangzen.meishiire.util

import java.io.File

object FileCleanupUtil {
    fun deleteOlderThan(dir: File, maxAgeMillis: Long, nowMillis: Long): Int {
        if (!dir.exists() || !dir.isDirectory) return 0
        var deletedCount = 0
        val cutoff = nowMillis - maxAgeMillis
        dir.listFiles()?.forEach { file ->
            if (file.isFile && file.lastModified() < cutoff) {
                if (file.delete()) {
                    deletedCount++
                }
            }
        }
        return deletedCount
    }
}
