package com.tzangzen.meishiire

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.lang.reflect.Modifier

class BackupRoundTripTest {

    private fun buildFullNonDefaultCard(): Meishi {
        return Meishi(
            id = 42L,
            lastName = "陳",
            firstName = "志明",
            lastNameKana = "チン",
            firstNameKana = "シメイ",
            company = "台北科技股份有限公司",
            department = "研發部",
            title = "資深工程師",
            phoneMain = "+886-2-2345-6789",
            phoneDirect = "+886-2-2345-6790",
            phoneMobile = "+886-912-345-678",
            fax = "+886-2-2345-6780",
            email = "zhiming.chen@example.com",
            website = "https://example.com",
            address = "台北市信義區松仁路100號",
            notes = "第一行\n第二行 \"引號\", 逗號",
            imagePath = "/data/user/0/com.tzangzen.meishiire/files/meishi_images/front_42.jpg",
            backImagePath = "/data/user/0/com.tzangzen.meishiire/files/meishi_images/back_42.jpg",
            createdAt = "2026-12-17 09:30",
            tags = listOf("客戶", "VIP"),
            cardLang = "zh-TW"
        )
    }

    @Test
    fun roundTrip_preservesAllFieldsAndImages() {
        val card = buildFullNonDefaultCard()
        val frontRelative = "front_42.jpg"
        val backRelative = "back_42.jpg"
        val fileMap = mapOf(
            frontRelative to card.imagePath,
            backRelative to card.backImagePath
        )

        val json = meishiToBackupJson(card, frontRelative, backRelative)
        val roundTrippedJson = JSONObject(json.toString())
        val restored = meishiFromBackupJson(roundTrippedJson, fileMap)

        assertEquals(card.copy(id = 0), restored)
    }

    @Test
    fun fullNonDefaultCard_differsFromDefaultOnEveryField() {
        val fullCard = buildFullNonDefaultCard()
        val defaultCard = Meishi(lastName = "", firstName = "")

        val fields = Meishi::class.java.declaredFields.filter { field ->
            !Modifier.isStatic(field.modifiers) && !field.isSynthetic
        }

        for (field in fields) {
            field.isAccessible = true
            val fullValue = field.get(fullCard)
            val defaultValue = field.get(defaultCard)
            assertNotEquals("Field ${field.name} must not equal default value", defaultValue, fullValue)
        }
    }

    @Test
    fun cardLangNullAndLegacyBackup_handledCorrectly() {
        val nullLangCard = Meishi(
            lastName = "佐藤",
            firstName = "花子",
            notes = "初回面談",
            cardLang = null
        )
        val json = meishiToBackupJson(nullLangCard, "", "")
        val restoredNullLang = meishiFromBackupJson(JSONObject(json.toString()), emptyMap())
        assertNull(restoredNullLang.cardLang)
        assertEquals("初回面談", restoredNullLang.notes)

        val legacyJson = JSONObject().apply {
            put("lastName", "鈴木")
            put("firstName", "一郎")
            put("notes", "旧バックアップの備考")
        }
        val restoredLegacy = meishiFromBackupJson(legacyJson, emptyMap())
        assertNull(restoredLegacy.cardLang)
        assertEquals("旧バックアップの備考", restoredLegacy.notes)
    }

    @Test
    fun mapBackupRelation_validatesBothEndpointsAndDistinctness() {
        val idMap = mapOf(1L to 101L, 2L to 102L, 3L to 101L, 4L to 0L)

        assertEquals(Pair(101L, 102L), mapBackupRelation(1L, 2L, idMap))
        assertNull(mapBackupRelation(1L, 99L, idMap))
        assertNull(mapBackupRelation(99L, 2L, idMap))
        assertNull(mapBackupRelation(1L, 3L, idMap))
        assertNull(mapBackupRelation(4L, 2L, idMap))
    }

    @Test
    fun createMergedMeishi_fillsBlankNotesAndNullLangOrKeepsExisting() {
        val existingEmpty = Meishi(
            id = 10L,
            lastName = "田中",
            firstName = "太郎",
            notes = "",
            cardLang = null
        )
        val incoming = Meishi(
            lastName = "田中",
            firstName = "太郎",
            notes = "展示会で交換",
            cardLang = "ja"
        )
        val (mergedFilled, _) = DuplicateDiffEngine.createMergedMeishi(existingEmpty, incoming, emptyMap())
        assertEquals("展示会で交換", mergedFilled.notes)
        assertEquals("ja", mergedFilled.cardLang)

        val existingPopulated = Meishi(
            id = 10L,
            lastName = "田中",
            firstName = "太郎",
            notes = "既存メモ",
            cardLang = "zh-CN"
        )
        val (mergedKept, _) = DuplicateDiffEngine.createMergedMeishi(existingPopulated, incoming, emptyMap())
        assertEquals("既存メモ", mergedKept.notes)
        assertEquals("zh-CN", mergedKept.cardLang)
    }
}
