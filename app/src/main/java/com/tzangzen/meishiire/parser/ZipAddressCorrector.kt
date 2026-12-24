package com.tzangzen.meishiire.parser

// Handles only AI addresses with a 7-digit postal code, fixing single-char typos in city/town via zip_town.bin
object ZipAddressCorrector {

    private val ADDR_ZIP_REGEX = Regex("""^(〒?\s*)(\d{3})[-－ー]?(\d{4})(\s*)""")
    private const val KAN_DIGITS = "一二三四五六七八九十"
    private const val VARIANT_FROM = "螢冨髙﨑嶋澤濱邊齋"
    private const val VARIANT_TO = "蛍富高崎島沢浜辺斎"
    private val PREF_REGEX = Regex("^(北海道|東京都|京都府|大阪府|.{2,3}県)")
    private const val KANA_CONFUSABLE_FROM = "ロニーエハカタ"
    private const val KANA_CONFUSABLE_TO = "口二一工八力夕"

    private class Table(
        val cities: Array<String>,
        val towns: Array<String>,
        val zips: IntArray,
        val townIds: IntArray,
        val cityOfRow: IntArray
    ) {
        companion object {
            val EMPTY = Table(emptyArray(), arrayOf(""), IntArray(0), IntArray(0), IntArray(0))
        }
    }

    private val table: Table by lazy { loadTable() }

    private fun loadTable(): Table {
        return try {
            val data = ZipAddressCorrector::class.java.classLoader
                ?.getResourceAsStream("zip_town.bin")
                ?.use { it.readBytes() }
                ?: return Table.EMPTY
            if (data.isEmpty()) return Table.EMPTY

            var pos = 0
            fun readVarint(): Int {
                var n = 0
                var shift = 0
                while (true) {
                    val b = data[pos++].toInt() and 0xFF
                    n = n or ((b and 0x7F) shl shift)
                    if ((b and 0x80) == 0) return n
                    shift += 7
                }
            }

            val cityCount = readVarint()
            val cities = Array(cityCount) {
                val len = readVarint()
                val s = String(data, pos, len, Charsets.UTF_8)
                pos += len
                s
            }

            val townCount = readVarint()
            val towns = Array(townCount + 1) { "" }
            var prevTown = ""
            for (i in 1..townCount) {
                val shared = readVarint()
                val len = readVarint()
                val suffix = String(data, pos, len, Charsets.UTF_8)
                pos += len
                prevTown = prevTown.substring(0, shared) + suffix
                towns[i] = prevTown
            }

            val runCount = readVarint()
            val runLens = IntArray(runCount)
            val runCityIds = IntArray(runCount)
            for (i in 0 until runCount) {
                runLens[i] = readVarint()
                val cid = readVarint()
                if (cid !in cities.indices) return Table.EMPTY
                runCityIds[i] = cid
            }

            val rowCount = readVarint()
            val zips = IntArray(rowCount)
            val townIds = IntArray(rowCount)
            val cityOfRow = IntArray(rowCount)
            var prevZip = 0
            var ri = 0
            var left = if (runCount > 0) runLens[0] else 0
            for (i in 0 until rowCount) {
                while (left == 0) {
                    ri++
                    left = runLens[ri]
                }
                prevZip += readVarint()
                val tid = readVarint()
                if (tid !in towns.indices) return Table.EMPTY
                zips[i] = prevZip
                townIds[i] = tid
                cityOfRow[i] = runCityIds[ri]
                left--
            }

            Table(cities, towns, zips, townIds, cityOfRow)
        } catch (_: Exception) {
            Table.EMPTY
        }
    }

    fun correct(address: String, ocrText: String = ""): String {
        val tbl = table
        if (tbl.zips.isEmpty()) return address

        val match = ADDR_ZIP_REGEX.find(address) ?: return address
        val zip = (match.groupValues[2] + match.groupValues[3]).toInt()
        val idx = tbl.zips.binarySearch(zip)
        if (idx < 0) return address

        var start = idx
        while (start > 0 && tbl.zips[start - 1] == zip) start--
        var end = idx
        while (end + 1 < tbl.zips.size && tbl.zips[end + 1] == zip) end++

        val cityId = tbl.cityOfRow[start]
        for (i in (start + 1)..end) {
            if (tbl.cityOfRow[i] != cityId) return address
        }
        val pre = tbl.cities[cityId]

        val head = match.value
        var body = address.substring(match.range.last + 1)

        if (!body.startsWith(pre)) {
            val prefLen = PREF_REGEX.find(pre)?.value?.length ?: 0
            val sans = pre.substring(prefLen)
            val seg = body.take(pre.length)
            val hd = if (seg.length == pre.length) hamming(seg, pre) else -1
            if (hd == 1 || (hd == 2 && pre.length >= 6)) {
                body = pre + body.drop(pre.length)
            } else if (prefLen > 0 && sans.length >= 2 && body.startsWith(sans)) {
                body = pre.substring(0, prefLen) + body
            } else if (prefLen > 0 && sans.length >= 4 && body.length >= sans.length &&
                hamming(body.take(sans.length), sans) == 1
            ) {
                body = pre + body.drop(sans.length)
            } else {
                return address
            }
        }

        val rest = body.drop(pre.length)
        val towns = LinkedHashSet<String>()
        for (i in start..end) {
            val t = tbl.towns[tbl.townIds[i]]
            if (isUsableTown(t)) towns.add(t)
        }
        if (towns.isEmpty()) return head + body

        val normRest = normalizeVariants(rest)
        if (towns.any { normRest.startsWith(normalizeVariants(it)) }) {
            return head + body
        }

        val cands = towns.filter { t ->
            t.length >= 2 && rest.length >= t.length && hamming(rest.substring(0, t.length), t) == 1 &&
                (t.length >= 3 || (rest.length > t.length && rest[t.length].isDigit()))
        }
        if (cands.size == 1) {
            val t = cands[0]
            val prefix = rest.substring(0, t.length)
            val diffIdx = (0 until t.length).first { prefix[it] != t[it] }
            val pc = prefix[diffIdx]
            val tc = t[diffIdx]
            val kanjiPair = isKanji(pc) && isKanji(tc)
            val kanaPair = KANA_CONFUSABLE_FROM.indexOf(pc).let { it >= 0 && KANA_CONFUSABLE_TO[it] == tc }
            if ((kanjiPair || kanaPair) &&
                prefix.none { it in KAN_DIGITS || it.isDigit() }
            ) {
                body = pre + t + rest.substring(t.length)
            }
        }
        return head + body
    }

    private fun hamming(a: String, b: String): Int {
        if (a.length != b.length) return -1
        var diff = 0
        for (i in a.indices) {
            if (a[i] != b[i]) diff++
        }
        return diff
    }

    private fun isKanji(c: Char): Boolean = c in '\u4e00'..'\u9fff'

    private fun isUsableTown(t: String): Boolean {
        if (t.isEmpty()) return false
        if ("以下" in t || '」' in t) return false
        for (c in t) {
            if (c in KAN_DIGITS || c.isDigit() || c == '（' || c == '）') return false
        }
        return true
    }

    private fun normalizeVariants(s: String): String {
        var sb: StringBuilder? = null
        for (i in s.indices) {
            val c = s[i]
            val idx = VARIANT_FROM.indexOf(c)
            if (idx >= 0) {
                if (sb == null) {
                    sb = StringBuilder(s.length)
                    sb.append(s, 0, i)
                }
                sb.append(VARIANT_TO[idx])
            } else {
                sb?.append(c)
            }
        }
        return sb?.toString() ?: s
    }
}
