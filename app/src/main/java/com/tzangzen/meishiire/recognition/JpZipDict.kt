package com.tzangzen.meishiire.recognition

import java.io.File
import java.io.InputStream

object JpZipDict {
    private const val ZIP5_FILE = "jp_zip5_city.txt"
    private const val ZIP7_FILE = "jp_zip7_town.txt"

    private class DictData(
        val zip5Map: Map<String, String>,
        val zip7Map: Map<String, String>
    )

    @Volatile
    private var cache: DictData? = null

    var opener: (String) -> InputStream? = ::defaultOpener
        set(value) {
            field = value
            synchronized(this) {
                cache = null
            }
        }

    private fun defaultOpener(name: String): InputStream? {
        return try {
            val file = File("src/main/assets/$name")
            if (file.isFile) file.inputStream() else null
        } catch (e: Exception) {
            null
        }
    }

    private fun ensureLoaded(): DictData {
        cache?.let { return it }
        synchronized(this) {
            cache?.let { return it }
            val loaded = DictData(
                zip5Map = loadMap(ZIP5_FILE),
                zip7Map = loadMap(ZIP7_FILE)
            )
            cache = loaded
            return loaded
        }
    }

    private fun loadMap(name: String): Map<String, String> {
        return try {
            val stream = opener(name) ?: return emptyMap()
            stream.bufferedReader(Charsets.UTF_8).use { reader ->
                val map = HashMap<String, String>()
                reader.forEachLine { line ->
                    val tab = line.indexOf('\t')
                    if (tab > 0 && tab < line.length - 1) {
                        map[line.substring(0, tab)] = line.substring(tab + 1)
                    }
                }
                map
            }
        } catch (e: Exception) {
            emptyMap()
        }
    }

    fun cities(zip5: String): List<String> {
        if (zip5.length != 5) return emptyList()
        val raw = ensureLoaded().zip5Map[zip5] ?: return emptyList()
        return raw.split('|').filter { it.isNotEmpty() }
    }

    fun town(zip7: String): String? {
        if (zip7.length != 7) return null
        val raw = ensureLoaded().zip7Map[zip7.substring(0, 5)] ?: return null
        val nn = zip7.substring(5, 7)
        for (entry in raw.split('|')) {
            if (entry.length > 2 && entry.startsWith(nn)) {
                return entry.substring(2)
            }
        }
        return null
    }
}
