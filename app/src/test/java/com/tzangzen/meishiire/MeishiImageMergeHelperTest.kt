package com.tzangzen.meishiire

import org.junit.Assert.assertEquals
import org.junit.Test

class MeishiImageMergeHelperTest {

    @Test
    fun testIncomingImagePriority_incomingHasImages_overridesBoth() {
        val existing = Meishi(
            id = 10L,
            lastName = "山田",
            firstName = "太郎",
            imagePath = "/data/existing_front.jpg",
            backImagePath = "/data/existing_back.jpg",
            tags = listOf("重要", "取引先"),
            cardLang = "ja"
        )
        val incoming = Meishi(
            lastName = "山田",
            firstName = "太郎",
            imagePath = "/data/new_front.jpg",
            backImagePath = "/data/new_back.jpg"
        )

        val (mergedFromDiff, _) = DuplicateDiffEngine.createMergedMeishi(existing, incoming, emptyMap())
        val finalCard = applyIncomingImagePriority(mergedFromDiff, incoming)

        assertEquals("/data/new_front.jpg", finalCard.imagePath)
        assertEquals("/data/new_back.jpg", finalCard.backImagePath)
        assertEquals(listOf("重要", "取引先"), finalCard.tags)
        assertEquals("ja", finalCard.cardLang)
    }

    @Test
    fun testIncomingImagePriority_incomingNoImages_preservesExisting() {
        val existing = Meishi(
            id = 20L,
            lastName = "佐藤",
            firstName = "花子",
            imagePath = "/data/old_front.jpg",
            backImagePath = "/data/old_back.jpg",
            tags = listOf("VIP"),
            cardLang = "zh-Hans"
        )
        val incoming = Meishi(
            lastName = "佐藤",
            firstName = "花子",
            imagePath = "",
            backImagePath = ""
        )

        val (mergedFromDiff, _) = DuplicateDiffEngine.createMergedMeishi(existing, incoming, emptyMap())
        val finalCard = applyIncomingImagePriority(mergedFromDiff, incoming)

        assertEquals("/data/old_front.jpg", finalCard.imagePath)
        assertEquals("/data/old_back.jpg", finalCard.backImagePath)
        assertEquals(listOf("VIP"), finalCard.tags)
        assertEquals("zh-Hans", finalCard.cardLang)
    }
}
