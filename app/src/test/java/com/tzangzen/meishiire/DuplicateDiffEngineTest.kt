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

        val (merged, updatedFields) = DuplicateDiffEngine.createMergedMeishi(existing, incoming, choices)
        assertEquals("部長", merged.title)
        assertEquals("大阪市北区", merged.address)
        assertEquals("03-1111-2222", merged.phoneMain)
        assertEquals("old@example.com", merged.email)
        assertTrue(updatedFields.contains("头衔"))
        assertTrue(updatedFields.contains("地址"))
        assertFalse(updatedFields.contains("电话（总机）"))
    }
}
