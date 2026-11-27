package com.tzangzen.meishiire

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupRestoreImageKeyTest {

    private fun resolveImagePath(obj: JSONObject, map: Map<String, String>): String {
        val key = obj.optString("imageRelativePath").ifBlank { obj.optString("imageFileName", "") }
        return map[key] ?: ""
    }

    private fun resolveBackImagePath(obj: JSONObject, map: Map<String, String>): String {
        val key = obj.optString("backImageRelativePath").ifBlank { obj.optString("imageBackFileName", "") }
        return map[key] ?: ""
    }

    @Test
    fun testResolveImagePaths_newKey_success() {
        val json = JSONObject().apply {
            put("imageRelativePath", "images/front_1.jpg")
            put("backImageRelativePath", "images/back_1.jpg")
        }
        val fileMap = mapOf(
            "images/front_1.jpg" to "/data/app/front_1.jpg",
            "images/back_1.jpg" to "/data/app/back_1.jpg"
        )
        val front = resolveImagePath(json, fileMap)
        val back = resolveBackImagePath(json, fileMap)

        assertEquals("/data/app/front_1.jpg", front)
        assertEquals("/data/app/back_1.jpg", back)
        assertTrue(front.isNotEmpty())
        assertTrue(back.isNotEmpty())
    }

    @Test
    fun testResolveImagePaths_legacyKey_fallbackSuccess() {
        val json = JSONObject().apply {
            put("imageFileName", "old_front.jpg")
            put("imageBackFileName", "old_back.jpg")
        }
        val fileMap = mapOf(
            "old_front.jpg" to "/data/app/old_front.jpg",
            "old_back.jpg" to "/data/app/old_back.jpg"
        )
        val front = resolveImagePath(json, fileMap)
        val back = resolveBackImagePath(json, fileMap)

        assertEquals("/data/app/old_front.jpg", front)
        assertEquals("/data/app/old_back.jpg", back)
        assertTrue(front.isNotEmpty())
        assertTrue(back.isNotEmpty())
    }

    @Test
    fun testResolveImagePaths_bothKeysPresent_prefersNewKey() {
        val json = JSONObject().apply {
            put("imageRelativePath", "images/new_front.jpg")
            put("imageFileName", "old_front.jpg")
        }
        val fileMap = mapOf(
            "images/new_front.jpg" to "/data/app/new_front.jpg",
            "old_front.jpg" to "/data/app/old_front.jpg"
        )
        val front = resolveImagePath(json, fileMap)
        assertEquals("/data/app/new_front.jpg", front)
    }
}
