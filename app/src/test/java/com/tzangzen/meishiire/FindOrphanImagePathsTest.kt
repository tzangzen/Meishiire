package com.tzangzen.meishiire

import org.junit.Assert.assertEquals
import org.junit.Test

class FindOrphanImagePathsTest {
    private fun card(front: String = "", back: String = "") =
        Meishi(lastName = "山田", firstName = "太郎", imagePath = front, backImagePath = back)

    @Test fun allExtractedPathsKept_returnsEmpty() {
        val kept = listOf(card("a.jpg", "b.jpg"))
        assertEquals(emptyList<String>(), findOrphanImagePaths(listOf("a.jpg", "b.jpg"), kept))
    }

    @Test fun unreferencedFrontPath_returnedAsOrphan() {
        assertEquals(listOf("b.jpg"), findOrphanImagePaths(listOf("a.jpg", "b.jpg"), listOf(card("a.jpg"))))
    }

    @Test fun backImagePathKept_notTreatedAsOrphan() {
        assertEquals(listOf("a.jpg"), findOrphanImagePaths(listOf("a.jpg", "b.jpg"), listOf(card(back = "b.jpg"))))
    }

    @Test fun emptyKeptCards_returnsAllDistinctInOrder() {
        assertEquals(listOf("b.jpg", "a.jpg"), findOrphanImagePaths(listOf("b.jpg", "a.jpg", "b.jpg"), emptyList()))
    }

    @Test fun duplicateExtractedPaths_deduplicatedInOrder() {
        val kept = listOf(card("keep.jpg"))
        assertEquals(listOf("b.jpg", "a.jpg"), findOrphanImagePaths(listOf("b.jpg", "keep.jpg", "a.jpg", "b.jpg"), kept))
    }

    @Test fun emptyStringInKeptCard_doesNotKeepEmptyOrOtherPaths() {
        val kept = listOf(card("", ""))
        assertEquals(listOf("", "a.jpg"), findOrphanImagePaths(listOf("", "a.jpg"), kept))
    }

    @Test fun emptyExtractedPaths_returnsEmpty() {
        assertEquals(emptyList<String>(), findOrphanImagePaths(emptyList(), listOf(card("a.jpg"))))
    }

    @Test fun directoryFiles_keepsFrontAndBack_returnsOrphans() {
        val onDisk = listOf("old1.jpg", "old2.jpg", "new_a.jpg", "new_b.jpg")
        val kept = listOf(card(front = "new_a.jpg"), card(back = "new_b.jpg"))
        assertEquals(listOf("old1.jpg", "old2.jpg"), findOrphanImagePaths(onDisk, kept))
    }

    @Test fun directoryFiles_allReferenced_returnsEmpty() {
        val onDisk = listOf("a.jpg", "b.jpg", "c.jpg")
        val kept = listOf(card("a.jpg", "b.jpg"), card("c.jpg"))
        assertEquals(emptyList<String>(), findOrphanImagePaths(onDisk, kept))
    }
}
