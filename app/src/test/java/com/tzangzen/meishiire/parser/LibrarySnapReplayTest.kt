package com.tzangzen.meishiire.parser

import com.tzangzen.meishiire.Meishi
import com.tzangzen.meishiire.OcrResult
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assume
import org.junit.Test
import java.io.File

class LibrarySnapReplayTest {

    private fun str(obj: JSONObject, key: String): String =
        if (obj.isNull(key)) "" else obj.optString(key, "")

    @Test
    fun replayLibrarySnap() {
        val libPath = System.getenv("SNAP_LIB")
        val casesPath = System.getenv("SNAP_CASES")
        val outPath = System.getenv("SNAP_OUT")
        if (libPath.isNullOrBlank() || casesPath.isNullOrBlank() || outPath.isNullOrBlank()) {
            Assume.assumeTrue(false)
            return
        }

        val libArray = JSONArray(File(libPath).readText(Charsets.UTF_8))
        val lib = List(libArray.length()) { i ->
            val obj = libArray.getJSONObject(i)
            Meishi(
                lastName = str(obj, "lastName"),
                firstName = str(obj, "firstName"),
                company = str(obj, "company"),
                address = str(obj, "address"),
                phoneMain = str(obj, "phoneMain"),
                fax = str(obj, "fax"),
                email = str(obj, "email")
            )
        }

        val outFile = File(outPath).apply { parentFile?.mkdirs() }
        outFile.bufferedWriter(Charsets.UTF_8).use { writer ->
            File(casesPath).bufferedReader(Charsets.UTF_8).useLines { lines ->
                for (line in lines) {
                    if (line.isBlank()) continue
                    val obj = JSONObject(line)
                    val r = OcrResult(
                        lastName = str(obj, "lastName"),
                        firstName = str(obj, "firstName"),
                        company = str(obj, "company"),
                        address = str(obj, "address"),
                        phoneMain = str(obj, "phoneMain"),
                        fax = str(obj, "fax"),
                        email = str(obj, "email")
                    )
                    val snapped = LibrarySnap.snap(r, lib)
                    val outObj = JSONObject()
                        .put("k", obj.opt("k") ?: JSONObject.NULL)
                        .put("src", obj.opt("src") ?: JSONObject.NULL)
                        .put("company", snapped.company)
                        .put("address", snapped.address)
                    writer.write(outObj.toString())
                    writer.newLine()
                }
            }
        }
    }
}
