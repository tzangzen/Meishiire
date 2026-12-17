package com.tzangzen.meishiire.parser

import org.junit.Assert.assertEquals
import org.junit.Test

class DepartmentGuardTest {

    @Test
    fun guard_keepsCleanDepartmentUnchanged() {
        assertEquals("姫路事業所設計技術部", DepartmentGuard.guard("姫路事業所設計技術部"))
    }

    @Test
    fun guard_truncatesTrailingTitlesAtEarliestBoundary() {
        assertEquals(
            "ロボティクス生産本部生産技術第一部",
            DepartmentGuard.guard("ロボティクス生産本部生産技術第一部副部長施工技術課長兼務")
        )
    }

    @Test
    fun guard_keepsCombinedDepartmentsJoinedWithKan() {
        assertEquals("総務部総務課兼企画室企画課", DepartmentGuard.guard("総務部総務課兼企画室企画課"))
    }

    @Test
    fun guard_keepsCenterAndRoomWithoutTrailingTitle() {
        assertEquals("先端技術センター技術開発室", DepartmentGuard.guard("先端技術センター技術開発室"))
    }

    @Test
    fun guard_returnsEmptyStringForEmptyInput() {
        assertEquals("", DepartmentGuard.guard(""))
    }

    @Test
    fun extend_appendsFollowingDepartmentLine() {
        assertEquals(
            "本店営業部営業課",
            DepartmentGuard.extend("本店営業部", "本店営業部\n営業課\n木村 壮佑")
        )
    }

    @Test
    fun extend_stopsWhenNextLineIsPersonName() {
        assertEquals(
            "本店営業部",
            DepartmentGuard.extend("本店営業部", "本店営業部\n木村 壮佑")
        )
    }

    @Test
    fun extend_stopsWhenNextLineContainsDigit() {
        assertEquals(
            "本店営業部",
            DepartmentGuard.extend("本店営業部", "本店営業部\n営業2課")
        )
    }

    @Test
    fun extend_keepsDepartmentWhenOcrTextIsEmpty() {
        assertEquals(
            "本店営業部",
            DepartmentGuard.extend("本店営業部", "")
        )
    }

    @Test
    fun extend_keepsDepartmentWhenNotFoundInOcrText() {
        assertEquals(
            "本店営業部",
            DepartmentGuard.extend("本店営業部", "総務部\n総務課")
        )
    }

    @Test
    fun repair_dedupesTrailingTitlePrefixAfterUnitWord() {
        assertEquals(
            "AE技術本部制御システム技術部次世代向け開発グループ" to listOf("チームリーダー"),
            DepartmentGuard.repair(
                "AE技術本部制御システム技術部次世代向け開発グループ チーム",
                listOf("チームリーダー"),
                ""
            )
        )
    }

    @Test
    fun splitDept_splitsManagerAfterTrailingUnitWord() {
        assertEquals(
            "オープンイノベーション部" to "マネジャー",
            DepartmentGuard.splitDept("オープンイノベーション部 マネジャー")
        )
    }

    @Test
    fun repair_keepsGroupSuffixWhenPrefixDoesNotEndWithUnitWord() {
        assertEquals(
            "新規開発グループ" to listOf("グループ長"),
            DepartmentGuard.repair("新規開発グループ", listOf("グループ長"), "")
        )
    }

    @Test
    fun splitDept_keepsTeamWithLeaderInTitleViaCuts() {
        assertEquals(
            "VICT技術本部第三技術部" to "アルゴ開発チームリーダ",
            DepartmentGuard.splitDept("VICT技術本部第三技術部アルゴ開発チームリーダ")
        )
    }

    @Test
    fun cleanTail_stripsTrailingBracketSuffix() {
        assertEquals(
            "産業用途電池営業部",
            DepartmentGuard.cleanTail("産業用途電池営業部[東京OFFICE]")
        )
    }

    @Test
    fun cleanTail_collapsesRepeatedBuOrKa() {
        assertEquals("技術営業部", DepartmentGuard.cleanTail("技術営業部部"))
    }

    @Test
    fun cleanTail_collapsesRepeatedChoon() {
        assertEquals("名古屋統括センター", DepartmentGuard.cleanTail("名古屋統括センターー"))
    }

    @Test
    fun cleanTail_stripsTrailingInquiry() {
        assertEquals(
            "第1チーム",
            DepartmentGuard.cleanTail("第1チームお問い合わせ:東コンタクトセンター")
        )
    }

    @Test
    fun cleanTail_keepsCleanDepartmentUnchanged() {
        assertEquals("姫路事業所設計技術部", DepartmentGuard.cleanTail("姫路事業所設計技術部"))
    }

    @Test
    fun cleanTail_returnsEmptyForEmptyInput() {
        assertEquals("", DepartmentGuard.cleanTail(""))
    }

    @Test
    fun cleanTail_keepsBracketOnlyStringWhenPrefixIsEmpty() {
        assertEquals("[東京OFFICE]", DepartmentGuard.cleanTail("[東京OFFICE]"))
    }

    @Test
    fun cleanTail_stripsTrailingHonshaWhenRemainingAtLeastFourChars() {
        assertEquals(
            "開発統括本部第3デザイン部",
            DepartmentGuard.cleanTail("開発統括本部第3デザイン部本社")
        )
        assertEquals(
            "開発統括本部第3デザイン部",
            DepartmentGuard.cleanTail("開発統括本部第3デザイン部 本社")
        )
    }

    @Test
    fun cleanTail_stripsLeadingHonshaWhenNotProtectedPrefix() {
        assertEquals(
            "第1研究開発本部要素技術研究部",
            DepartmentGuard.cleanTail("本社第1研究開発本部要素技術研究部")
        )
        assertEquals(
            "情報システム部",
            DepartmentGuard.cleanTail("本社情報システム部")
        )
        assertEquals(
            "情報システム部",
            DepartmentGuard.cleanTail("本社 情報システム部")
        )
    }

    @Test
    fun cleanTail_keepsLeadingHonshaForProtectedPrefixes() {
        assertEquals(
            "本社工場第二部門第二技術課",
            DepartmentGuard.cleanTail("本社工場第二部門第二技術課")
        )
        assertEquals(
            "本社 工場第二部門第二技術課",
            DepartmentGuard.cleanTail("本社 工場第二部門第二技術課")
        )
        assertEquals(
            "本社事業所営業部",
            DepartmentGuard.cleanTail("本社事業所営業部")
        )
        assertEquals(
            "本社ビジネスイノベーション推進室",
            DepartmentGuard.cleanTail("本社ビジネスイノベーション推進室")
        )
        assertEquals(
            "本社 ビジネスイノベーション推進室",
            DepartmentGuard.cleanTail("本社 ビジネスイノベーション推進室")
        )
    }

    @Test
    fun cleanTail_keepsHonshaWhenRemainingShorterThanFourChars() {
        assertEquals("本社", DepartmentGuard.cleanTail("本社"))
        assertEquals("本社営業", DepartmentGuard.cleanTail("本社営業"))
    }
}
