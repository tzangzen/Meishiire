package com.tzangzen.meishiire.debug

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class DebugLocalAiBatchTest {

    @get:Rule
    val tmpDir = TemporaryFolder()

    @Test
    fun `parseImgId extracts last contiguous digits before extension`() {
        assertEquals(1L, DebugLocalAiBatchActivity.parseImgId("s53q_0001.jpg"))
        assertEquals(600L, DebugLocalAiBatchActivity.parseImgId("s53q_0600.jpg"))
        assertEquals(34L, DebugLocalAiBatchActivity.parseImgId("a12_b34.jpg"))
        assertNull(DebugLocalAiBatchActivity.parseImgId("nodigits.jpg"))
    }

    @Test
    fun `loadCardsFromDir reads sorted jpgs and lang tsv while skipping non-digit files`() {
        val dir = tmpDir.newFolder("qd")
        File(dir, "s53q_0002.jpg").writeBytes(byteArrayOf(1))
        File(dir, "s53q_0001.jpg").writeBytes(byteArrayOf(1))
        File(dir, "nodigits.jpg").writeBytes(byteArrayOf(1))
        File(dir, "ignore.png").writeBytes(byteArrayOf(1))
        File(dir, "lang.tsv").writeText("s53q_0001\tja\ns53q_0002\tzh-CN\n", Charsets.UTF_8)

        val cards = DebugLocalAiBatchActivity.loadCardsFromDir(dir)

        assertEquals(listOf(1L, 2L), cards.map { it.id })
        assertEquals(listOf("ja", "zh-CN"), cards.map { it.cardLang })
        assertTrue(cards.all { it.lastName == "" && it.firstName == "" })
        assertEquals(File(dir, "s53q_0001.jpg").absolutePath, cards[0].imagePath)
        assertEquals(File(dir, "s53q_0002.jpg").absolutePath, cards[1].imagePath)
    }

    @Test
    fun `loadCardsFromDir handles missing lang tsv and missing directory`() {
        val dir = tmpDir.newFolder("nolang")
        File(dir, "card_0010.jpg").writeBytes(byteArrayOf(1))

        val cards = DebugLocalAiBatchActivity.loadCardsFromDir(dir)
        assertEquals(1, cards.size)
        assertEquals(10L, cards[0].id)
        assertNull(cards[0].cardLang)

        assertTrue(DebugLocalAiBatchActivity.loadCardsFromDir(File(tmpDir.root, "missing")).isEmpty())
    }
}
