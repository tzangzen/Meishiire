package com.tzangzen.meishiire.parser

import com.tzangzen.meishiire.OcrParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RB2TBatchBTest {

    private fun createContext(preferredLang: String, vararg lines: String): ParsingContext {
        val indexed = lines.mapIndexed { idx, s ->
            IndexedLine(index = idx, raw = s, norm = s, height = 20)
        }
        return ParsingContext(indexed, preferredLang = preferredLang)
    }

    @Test
    fun testB1TitleDictionaryAdditions() {
        val newTitles = listOf(
            "専任", "主席", "主席部員", "職長", "園長", "医師", "記者", "工事長", "副査",
            "運営委員", "委員", "股長", "主務", "基幹職", "技術総括", "チーム長",
            "グループ長代理", "室長代理", "支社長代理", "所長代理",
            "エキスパート", "アドミニストレーター", "マネージャ", "首席代表"
        )
        for (title in newTitles) {
            assertEquals(
                "Expected title for $title",
                DeptTitleParseResult("", listOf(title)),
                DeptTitleExtractor.extract(createContext("ja", title))
            )
        }
        assertEquals(
            DeptTitleParseResult("営業部", emptyList()),
            DeptTitleExtractor.extract(createContext("ja", "営業部"))
        )
        assertEquals(
            DeptTitleParseResult("", listOf("総務部長")),
            DeptTitleExtractor.extract(createContext("ja", "総務部長"))
        )
    }

    @Test
    fun testB2RelaxedJaCompoundTitle() {
        assertTrue(DeptTitleExtractor.isSingleWholeTitle("2Grマネージャー", "ja"))
        assertTrue(DeptTitleExtractor.isSingleWholeTitle("第3システム部長", "ja"))
        assertTrue(DeptTitleExtractor.isSingleWholeTitle("PFソフト開発部長", "ja"))
        assertTrue(DeptTitleExtractor.isSingleWholeTitle("第4設計チームリーダ", "ja"))

        assertFalse(DeptTitleExtractor.isSingleWholeTitle("ECU技術開発部", "ja"))
        assertFalse(DeptTitleExtractor.isSingleWholeTitle("ガソリンシステム事業部", "ja"))
        assertFalse(DeptTitleExtractor.isSingleWholeTitle("第三開発部", "ja"))
        assertFalse(DeptTitleExtractor.isSingleWholeTitle("info@x.jp", "ja"))
        assertFalse(DeptTitleExtractor.isSingleWholeTitle("営業部1課長", "ja"))
        assertFalse(DeptTitleExtractor.isSingleWholeTitle("ABC部X長", "ja"))
        assertNull(DeptTitleExtractor.parseDepartmentAndTitlesFromLine("営業部1課長", "ja"))
    }

    @Test
    fun testB3LeadingTitlePlusName() {
        assertEquals(
            DeptTitleParseResult("", listOf("課長代理")),
            DeptTitleExtractor.extract(createContext("ja", "課長代理 山田"))
        )
        assertEquals(
            DeptTitleParseResult("", listOf("代表取締役")),
            DeptTitleExtractor.extract(createContext("ja", "代表取締役 山田太郎"))
        )
        assertEquals(
            DeptTitleParseResult("", listOf("グループ長")),
            DeptTitleExtractor.extract(createContext("ja", "グループ長 山田健"))
        )
        assertEquals(
            DeptTitleParseResult("部長 営業企画部", emptyList()),
            DeptTitleExtractor.extract(createContext("ja", "部長 営業企画部"))
        )
    }

    @Test
    fun testB4GroupTeamDeptNotConsumedAsCompany() {
        val r1 = OcrParser.parse("サンプル株式会社\n品質評価グループ\n山田太郎", "ja")
        assertEquals("サンプル株式会社", r1.company)
        assertEquals("品質評価グループ", r1.department)

        val r2 = OcrParser.parse("サンプル株式会社\nサンプルグループ\n山田太郎", "ja")
        assertEquals("サンプル株式会社", r2.company)
        assertEquals("", r2.department)

        val r3 = OcrParser.parse("サンプルグループ\n山田太郎", "ja")
        assertEquals("サンプルグループ", r3.company)
        assertEquals("", r3.department)
    }

    @Test
    fun testB5CompanyAndDepartmentSameLine() {
        val r1 = OcrParser.parse("サンプル株式会社 西日本営業部\n山田太郎", "ja")
        assertEquals("サンプル株式会社", r1.company)
        assertEquals("西日本営業部", r1.department)

        val r2 = OcrParser.parse("サンプル株式会社 土木国際支店 土木部\n山田太郎", "ja")
        assertEquals("サンプル株式会社", r2.company)
        assertEquals("土木国際支店 土木部", r2.department)

        val r3 = OcrParser.parse("サンプル株式会社 西日本営業部\n総務部\n山田太郎", "ja")
        assertEquals("サンプル株式会社", r3.company)
        assertEquals("西日本営業部 総務部", r3.department)

        val r4 = OcrParser.parse("サンプル株式会社\n山田太郎", "ja")
        assertEquals("サンプル株式会社", r4.company)
        assertEquals("", r4.department)

        val r5 = OcrParser.parse("サンプル株式会社 川崎製作所(第一)\n山田太郎", "ja")
        assertEquals("サンプル株式会社", r5.company)
        assertEquals("川崎製作所(第一)", r5.department)

        val r6 = OcrParser.parse("4株式会社 薬材開発センター\n山田太郎", "ja")
        assertEquals("4株式会社 薬材開発センター", r6.company)
        assertEquals("", r6.department)
    }

    @Test
    fun testB6FallbackOrgSuffixPriorityAndCoiExclusion() {
        val ctxFallback = ParsingContext(
            listOf(
                IndexedLine(0, "資格名称(建設部門)", "資格名称(建設部門)", height = 40, top = 10),
                IndexedLine(1, "サンプル事務所", "サンプル事務所", height = 20, top = 60)
            ),
            preferredLang = "ja"
        )
        assertEquals("サンプル事務所", CompanyExtractor.fallback(ctxFallback))

        assertEquals("", CompanyExtractor.extract(createContext("ja", "サンプル株式会社内")))

        val ctxNormal = ParsingContext(
            listOf(
                IndexedLine(0, "サンプルブランド", "サンプルブランド", height = 20, top = 10),
                IndexedLine(1, "サンプルテック", "サンプルテック", height = 40, top = 60)
            ),
            preferredLang = "ja"
        )
        assertEquals("サンプルテック", CompanyExtractor.fallback(ctxNormal))
    }
}
