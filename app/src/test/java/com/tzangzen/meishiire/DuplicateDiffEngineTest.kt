package com.tzangzen.meishiire

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DuplicateDiffEngineTest {

    @Test
    fun testCreateMergedMeishi_images_sharedRules() {
        // 1. 已有没图、导入有图 -> 用导入的
        val ex1 = Meishi(lastName = "山田", firstName = "太郎", imagePath = "", backImagePath = "")
        val in1 = Meishi(lastName = "山田", firstName = "太郎", imagePath = "front_in.jpg", backImagePath = "back_in.jpg")
        val (m1, _) = DuplicateDiffEngine.createMergedMeishi(ex1, in1, emptyMap())
        assertEquals("front_in.jpg", m1.imagePath)
        assertEquals("back_in.jpg", m1.backImagePath)

        // 2. 已有有图、导入没图 -> 保留已有的
        val ex2 = Meishi(lastName = "山田", firstName = "太郎", imagePath = "front_ex.jpg", backImagePath = "back_ex.jpg")
        val in2 = Meishi(lastName = "山田", firstName = "太郎", imagePath = "", backImagePath = "")
        val (m2, _) = DuplicateDiffEngine.createMergedMeishi(ex2, in2, emptyMap())
        assertEquals("front_ex.jpg", m2.imagePath)
        assertEquals("back_ex.jpg", m2.backImagePath)

        // 3. 两边都有图 -> createMergedMeishi 保留已有的
        val ex3 = Meishi(lastName = "山田", firstName = "太郎", imagePath = "front_ex.jpg", backImagePath = "back_ex.jpg")
        val in3 = Meishi(lastName = "山田", firstName = "太郎", imagePath = "front_in.jpg", backImagePath = "back_in.jpg")
        val (m3, _) = DuplicateDiffEngine.createMergedMeishi(ex3, in3, emptyMap())
        assertEquals("front_ex.jpg", m3.imagePath)
        assertEquals("back_ex.jpg", m3.backImagePath)
    }

    @Test
    fun testCreateMergedMeishi_fieldChoices() {
        val existing = Meishi(
            lastName = "鈴木", firstName = "一郎",
            title = "課長", address = "東京都千代田区",
            phoneMain = "03-1111-2222", email = "old@example.com"
        )
        val incoming = Meishi(
            lastName = "鈴木", firstName = "一郎",
            title = "部長", address = "大阪市北区",
            phoneMain = "06-9999-8888", email = "new@example.com"
        )

        val choices = mapOf(
            "title" to PickSide.INCOMING,
            "address" to PickSide.INCOMING,
            "phoneMain" to PickSide.EXISTING,
            "email" to PickSide.EXISTING
        )

        val (merged, updatedFields) = DuplicateDiffEngine.createMergedMeishi(
            existing,
            incoming,
            choices,
            labelOf = { "L$it" }
        )
        assertEquals("部長", merged.title)
        assertEquals("大阪市北区", merged.address)
        assertEquals("03-1111-2222", merged.phoneMain)
        assertEquals("old@example.com", merged.email)
        assertTrue(updatedFields.contains("L${R.string.field_title}"))
        assertTrue(updatedFields.contains("L${R.string.field_address}"))
        assertFalse(updatedFields.contains("L${R.string.field_phone_main}"))
    }

    @Test
    fun testCreateMergedMeishi_withoutLabelOf_returnsEmptyLabelsAndSameCard() {
        val existing = Meishi(
            lastName = "佐藤", firstName = "花子",
            lastNameKana = "サトウ", firstNameKana = "ハナコ",
            company = "旧会社", title = "担当",
            phoneMain = "03-0000-0000", email = "old@example.com"
        )
        val incoming = Meishi(
            lastName = "田中", firstName = "花子",
            lastNameKana = "タナカ", firstNameKana = "ハナコ",
            company = "新会社", title = "課長",
            phoneMain = "03-1111-1111", email = "new@example.com"
        )
        val choices = mapOf(
            "name" to PickSide.INCOMING,
            "kana" to PickSide.INCOMING,
            "company" to PickSide.INCOMING,
            "title" to PickSide.EXISTING,
            "phoneMain" to PickSide.INCOMING,
            "email" to PickSide.EXISTING
        )

        val (mergedNoLabel, labelsNoLabel) = DuplicateDiffEngine.createMergedMeishi(existing, incoming, choices)
        val (mergedWithLabel, labelsWithLabel) = DuplicateDiffEngine.createMergedMeishi(
            existing,
            incoming,
            choices,
            labelOf = { "L$it" }
        )

        assertTrue(labelsNoLabel.isEmpty())
        assertTrue(labelsWithLabel.isNotEmpty())
        assertEquals(mergedWithLabel, mergedNoLabel)
    }

    @Test
    fun testCreateMergedMeishi_incomingNameAndKanaChanged_containsNameAndKanaLabelsOnce() {
        val existing = Meishi(
            lastName = "佐藤", firstName = "太郎",
            lastNameKana = "サトウ", firstNameKana = "タロウ"
        )
        val incoming = Meishi(
            lastName = "鈴木", firstName = "太郎",
            lastNameKana = "スズキ", firstNameKana = "タロウ"
        )
        val choices = mapOf(
            "name" to PickSide.INCOMING,
            "kana" to PickSide.INCOMING
        )

        val (merged, updatedFields) = DuplicateDiffEngine.createMergedMeishi(
            existing,
            incoming,
            choices,
            labelOf = { "L$it" }
        )

        assertEquals("鈴木", merged.lastName)
        assertEquals("スズキ", merged.lastNameKana)
        assertEquals(1, updatedFields.count { it == "L${R.string.field_name}" })
        assertEquals(1, updatedFields.count { it == "L${R.string.field_kana}" })
    }

    @Test
    fun testCreateMergedMeishi_allFieldsUpdated_labelsContainNoChineseCharacters() {
        val existing = Meishi(
            lastName = "旧姓", firstName = "太郎",
            lastNameKana = "キュウセイ", firstNameKana = "タロウ",
            company = "旧社", department = "旧部", title = "旧職",
            phoneMain = "03-1111-1111", phoneDirect = "03-1111-2222", phoneMobile = "090-1111-1111",
            fax = "03-1111-3333", email = "old@example.com",
            website = "https://old.example.com", address = "東京都旧区"
        )
        val incoming = Meishi(
            lastName = "新姓", firstName = "太郎",
            lastNameKana = "シンセイ", firstNameKana = "タロウ",
            company = "新社", department = "新部", title = "新職",
            phoneMain = "03-2222-1111", phoneDirect = "03-2222-2222", phoneMobile = "090-2222-2222",
            fax = "03-2222-3333", email = "new@example.com",
            website = "https://new.example.com", address = "東京都新区"
        )
        val choices = mapOf(
            "name" to PickSide.INCOMING,
            "kana" to PickSide.INCOMING
        )

        val (_, updatedFields) = DuplicateDiffEngine.createMergedMeishi(
            existing,
            incoming,
            choices,
            labelOf = { "L$it" }
        )

        assertEquals(12, updatedFields.size)
        assertTrue(updatedFields.all { label -> label.none { it in '\u4E00'..'\u9FFF' } })
    }
}
