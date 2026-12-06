package com.tzangzen.meishiire.debug

import com.tzangzen.meishiire.debug.LocalAiFieldCompare.Category
import com.tzangzen.meishiire.debug.LocalAiFieldCompare.NameDiffKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LocalAiFieldCompareTest {

    @Test
    fun `fields list contains all 15 expected fields`() {
        assertEquals(
            listOf(
                "lastName",
                "firstName",
                "fullName",
                "lastNameKana",
                "firstNameKana",
                "company",
                "department",
                "title",
                "phoneMain",
                "phoneDirect",
                "phoneMobile",
                "fax",
                "email",
                "website",
                "address",
            ),
            LocalAiFieldCompare.FIELDS,
        )
    }

    @Test
    fun `nfkc and whitespace normalization matches full-width and ascii`() {
        assertEquals(
            LocalAiFieldCompare.norm("company", "ABC123"),
            LocalAiFieldCompare.norm("company", "ＡＢＣ　１２３"),
        )
        assertEquals("株式会社テスト", LocalAiFieldCompare.norm("company", "株式会社\tテ ス\u3000ト\n"))
        assertEquals("foo.bar@example.com", LocalAiFieldCompare.norm("email", " Foo.Bar@Example.COM "))
    }

    @Test
    fun `phone normalization keeps digits only across all four phone fields`() {
        for (field in listOf("phoneMain", "phoneDirect", "phoneMobile", "fax")) {
            assertEquals("81312345678", LocalAiFieldCompare.norm(field, "+81 3-1234-5678"))
            assertEquals("0312345678", LocalAiFieldCompare.norm(field, "(03)1234-5678"))
        }
        assertNotEquals(
            LocalAiFieldCompare.norm("phoneMain", "+81 3-1234-5678"),
            LocalAiFieldCompare.norm("phoneMain", "03-1234-5678"),
        )
    }

    @Test
    fun `website normalization lowercases and strips scheme and trailing slash`() {
        assertEquals("example.com", LocalAiFieldCompare.norm("website", "HTTPS://Example.com/"))
        assertEquals("www.example.com", LocalAiFieldCompare.norm("website", "http://WWW.Example.com/"))
    }

    @Test
    fun `address normalization strips postal symbol and postal hyphen`() {
        assertEquals(
            LocalAiFieldCompare.norm("address", "100-0001東京都"),
            LocalAiFieldCompare.norm("address", "〒100－0001 東京都"),
        )
        assertEquals("1000001東京都", LocalAiFieldCompare.norm("address", "〒100ー0001 東京都"))
    }

    @Test
    fun `title normalization splits by newline and slash and preserves order`() {
        val t1 = LocalAiFieldCompare.norm("title", "部長\n技術士")
        val t2 = LocalAiFieldCompare.norm("title", "部長 / 技術士")
        val t3 = LocalAiFieldCompare.norm("title", "部長技術士")
        val tRev = LocalAiFieldCompare.norm("title", "技術士\n部長")

        assertEquals(t1, t2)
        assertEquals(t2, t3)
        assertNotEquals(t1, tRev)
    }

    @Test
    fun `classify handles all five categories and treats null same as empty`() {
        assertEquals("", LocalAiFieldCompare.norm("company", null))
        assertEquals(
            Category.BOTH_EMPTY,
            LocalAiFieldCompare.classify(
                LocalAiFieldCompare.norm("company", null),
                LocalAiFieldCompare.norm("company", ""),
            ),
        )
        assertEquals(Category.MATCH, LocalAiFieldCompare.classify("株式会社", "株式会社"))
        assertEquals(Category.MISSING, LocalAiFieldCompare.classify("株式会社", ""))
        assertEquals(Category.EXTRA, LocalAiFieldCompare.classify("", "株式会社"))
        assertEquals(Category.DIFF, LocalAiFieldCompare.classify("株式会社A", "株式会社B"))
    }

    @Test
    fun `nameDiffKind and fullNameKind cover all diff kinds and split only`() {
        assertEquals(NameDiffKind.ONE_CHAR, LocalAiFieldCompare.nameDiffKind("田中太郎", "田中太朗"))
        assertEquals(NameDiffKind.MULTI_CHAR_SAME_LEN, LocalAiFieldCompare.nameDiffKind("田中太郎", "佐藤花子"))
        assertEquals(NameDiffKind.LEN_DIFF_CONTAINED, LocalAiFieldCompare.nameDiffKind("田中太郎", "田中"))
        assertEquals(NameDiffKind.LEN_DIFF_OTHER, LocalAiFieldCompare.nameDiffKind("田中太郎", "佐藤一郎丸"))

        val dbLast = LocalAiFieldCompare.norm("lastName", "田中")
        val dbFirst = LocalAiFieldCompare.norm("firstName", "誠一")
        val aiLast = LocalAiFieldCompare.norm("lastName", "田中誠一")
        val aiFirst = LocalAiFieldCompare.norm("firstName", "")
        val dbFull = LocalAiFieldCompare.normFullName("田中", "誠一")
        val aiFull = LocalAiFieldCompare.normFullName("田中誠一", "")

        assertEquals(
            NameDiffKind.SPLIT_ONLY,
            LocalAiFieldCompare.fullNameKind(
                fullCat = LocalAiFieldCompare.classify(dbFull, aiFull),
                lastCat = LocalAiFieldCompare.classify(dbLast, aiLast),
                firstCat = LocalAiFieldCompare.classify(dbFirst, aiFirst),
                dbFull = dbFull,
                aiFull = aiFull,
            ),
        )
        assertNull(
            LocalAiFieldCompare.fullNameKind(
                fullCat = Category.MATCH,
                lastCat = Category.MATCH,
                firstCat = Category.MATCH,
                dbFull = dbFull,
                aiFull = dbFull,
            ),
        )
    }
}
