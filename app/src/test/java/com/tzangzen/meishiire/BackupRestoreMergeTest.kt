package com.tzangzen.meishiire

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BackupRestoreMergeTest {

    @Test
    fun mergeRestoredCard_negativeId_mergesTagsAndNotes() {
        val matched = Meishi(
            id = -1L,
            lastName = "佐藤",
            firstName = "健太",
            notes = "初回面談メモ",
            tags = listOf("VIP", "展示会")
        )
        val incoming = Meishi(
            id = -2L,
            lastName = "佐藤",
            firstName = "健太",
            notes = "フォロー連絡済み",
            tags = listOf("展示会", "東京")
        )

        val result = mergeRestoredCard(matched, incoming, emptyMap())

        assertEquals(listOf("VIP", "展示会", "東京"), result.tags)
        assertEquals("初回面談メモ\nフォロー連絡済み", result.notes)
    }

    @Test
    fun mergeRestoredCard_negativeId_skipsDuplicateOrContainedNotesAndHandlesBlank() {
        val baseMatched = Meishi(id = -1L, lastName = "高橋", firstName = "誠", notes = "  重要顧客  ")
        val sameTrimmed = Meishi(id = -2L, lastName = "高橋", firstName = "誠", notes = "重要顧客")
        assertEquals("  重要顧客  ", mergeRestoredCard(baseMatched, sameTrimmed, emptyMap()).notes)

        val multiMatched = Meishi(id = -1L, lastName = "高橋", firstName = "誠", notes = "重要顧客\n年次更新")
        val containedIncoming = Meishi(id = -2L, lastName = "高橋", firstName = "誠", notes = "年次更新")
        assertEquals("重要顧客\n年次更新", mergeRestoredCard(multiMatched, containedIncoming, emptyMap()).notes)

        val emptyMatched = Meishi(id = -1L, lastName = "高橋", firstName = "誠", notes = "")
        val nonEmptyIncoming = Meishi(id = -2L, lastName = "高橋", firstName = "誠", notes = "新規メモ")
        assertEquals("新規メモ", mergeRestoredCard(emptyMatched, nonEmptyIncoming, emptyMap()).notes)

        val nonEmptyMatched = Meishi(id = -1L, lastName = "高橋", firstName = "誠", notes = "既存メモ")
        val emptyIncoming = Meishi(id = -2L, lastName = "高橋", firstName = "誠", notes = "   ")
        assertEquals("既存メモ", mergeRestoredCard(nonEmptyMatched, emptyIncoming, emptyMap()).notes)
    }

    @Test
    fun mergeRestoredCard_positiveId_mergesTagsAndNotes() {
        val matched = Meishi(
            id = 5L,
            lastName = "田中",
            firstName = "一郎",
            company = "サンプル株式会社",
            notes = "既存メモ",
            tags = listOf("A")
        )
        val incoming = Meishi(
            id = -3L,
            lastName = "田中",
            firstName = "一郎",
            company = "サンプル株式会社",
            phoneMobile = "090-0000-1111",
            notes = "バックアップメモ",
            tags = listOf("B")
        )
        val choices = mapOf("phoneMobile" to PickSide.INCOMING)

        val actual = mergeRestoredCard(matched, incoming, choices)
        val expected = DuplicateDiffEngine.createMergedMeishi(matched, incoming, choices).first

        assertEquals(listOf("A", "B"), actual.tags)
        assertEquals("既存メモ\nバックアップメモ", actual.notes)
        assertEquals(expected.copy(notes = actual.notes, tags = actual.tags), actual)
    }

    @Test
    fun mergeRestoredCard_positiveId_skipsDuplicateOrContainedNotes() {
        val matchedSame = Meishi(
            id = 5L,
            lastName = "田中",
            firstName = "一郎",
            notes = "  既存メモ  ",
            tags = listOf("A")
        )
        val incomingSame = Meishi(
            id = -3L,
            lastName = "田中",
            firstName = "一郎",
            phoneMobile = "090-0000-1111",
            notes = "既存メモ",
            tags = listOf("A", "B")
        )
        val choices = mapOf("phoneMobile" to PickSide.INCOMING)

        val actualSame = mergeRestoredCard(matchedSame, incomingSame, choices)
        val expectedSame = DuplicateDiffEngine.createMergedMeishi(matchedSame, incomingSame, choices).first
        assertEquals("  既存メモ  ", actualSame.notes)
        assertEquals(listOf("A", "B"), actualSame.tags)
        assertEquals(expectedSame.copy(notes = actualSame.notes, tags = actualSame.tags), actualSame)

        val matchedContained = matchedSame.copy(notes = "既存メモ\n追記済み")
        val incomingContained = incomingSame.copy(notes = "追記済み")
        val actualContained = mergeRestoredCard(matchedContained, incomingContained, choices)
        val expectedContained = DuplicateDiffEngine.createMergedMeishi(matchedContained, incomingContained, choices).first
        assertEquals("既存メモ\n追記済み", actualContained.notes)
        assertEquals(listOf("A", "B"), actualContained.tags)
        assertEquals(expectedContained.copy(notes = actualContained.notes, tags = actualContained.tags), actualContained)
    }

    @Test
    fun mergeRestoredCard_sequentialMergesOntoSameCard_retainsFieldsFromBoth() {
        val base = Meishi(
            id = -1L,
            lastName = "鈴木",
            firstName = "花子",
            company = "テスト商事"
        )
        val firstIncoming = Meishi(
            id = -2L,
            lastName = "鈴木",
            firstName = "花子",
            phoneMobile = "080-1234-5678",
            fax = ""
        )
        val secondIncoming = Meishi(
            id = -3L,
            lastName = "鈴木",
            firstName = "花子",
            phoneMobile = "",
            fax = "03-5555-6666"
        )

        val afterFirst = mergeRestoredCard(base, firstIncoming, emptyMap())
        val afterSecond = mergeRestoredCard(afterFirst, secondIncoming, emptyMap())

        assertEquals("080-1234-5678", afterSecond.phoneMobile)
        assertEquals("03-5555-6666", afterSecond.fax)
    }

    @Test
    fun resolveRestoredId_returnsPositiveOrMappedOrNull() {
        val tempToNew = mapOf(-1L to 101L, -2L to 102L)

        assertEquals(15L, resolveRestoredId(15L, tempToNew))
        assertEquals(101L, resolveRestoredId(-1L, tempToNew))
        assertNull(resolveRestoredId(-3L, tempToNew))
    }
}
