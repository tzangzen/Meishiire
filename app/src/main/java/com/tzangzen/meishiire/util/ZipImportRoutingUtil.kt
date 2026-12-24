package com.tzangzen.meishiire.util

object ZipImportRoutingUtil {

    /**
     * CSV ZIP entry validation:
     * Must contain exactly one non-directory entry ending in .csv (case-insensitive).
     */
    fun isExactlyOneCsvEntry(entryNames: List<String>): Boolean {
        val nonDirEntries = entryNames.filter { !it.endsWith("/") && !it.endsWith("\\") }
        if (nonDirEntries.size != 1) return false
        return nonDirEntries[0].endsWith(".csv", ignoreCase = true)
    }
}
