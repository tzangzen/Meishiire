package com.tzangzen.meishiire.util

object ZipImportRoutingUtil {

    /**
     * CSV ZIP 条目合法性判定：
     * 必须且仅包含一个非目录且以 .csv 结尾（忽略大小写）的条目。
     */
    fun isExactlyOneCsvEntry(entryNames: List<String>): Boolean {
        val nonDirEntries = entryNames.filter { !it.endsWith("/") && !it.endsWith("\\") }
        if (nonDirEntries.size != 1) return false
        return nonDirEntries[0].endsWith(".csv", ignoreCase = true)
    }
}
