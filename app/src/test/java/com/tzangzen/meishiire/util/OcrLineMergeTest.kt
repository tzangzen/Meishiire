package com.tzangzen.meishiire.util

import com.tzangzen.meishiire.OcrLine
import org.junit.Assert.assertEquals
import org.junit.Test

class OcrLineMergeTest {

    @Test
    fun jvKojiAndJointVentureMerged() {
        val merged = OcrLineMerge.merge(
            listOf(
                OcrLine("中央自動車道新小仏トンネル工事", 82, 53, 551, 89),
                OcrLine("清水・東亜特定建設工事共同企業体", 80, 95, 549, 130),
                OcrLine("TEL:042-673-3183", 81, 300, 400, 330)
            )
        )
        assertEquals(
            listOf(
                "中央自動車道新小仏トンネル工事清水・東亜特定建設工事共同企業体",
                "TEL:042-673-3183"
            ),
            merged.map { it.text }
        )
    }

    @Test
    fun jvKokuAndJointVentureMerged() {
        val merged = OcrLineMerge.merge(
            listOf(
                OcrLine("京成電鉄宗吾車両基地拡充工事 土木1工区", 171, 77, 641, 109),
                OcrLine("戸田·京成建設共同企業体", 171, 107, 459, 138),
                OcrLine("コンサルタント", 522, 217, 764, 243)
            )
        )
        assertEquals(
            listOf(
                "京成電鉄宗吾車両基地拡充工事 土木1工区戸田·京成建設共同企業体",
                "コンサルタント"
            ),
            merged.map { it.text }
        )
    }

    @Test
    fun jvNotMergedWhenHeightRatioOrSuffixOrBoxInvalid() {
        val heightRatioTooLarge = OcrLineMerge.merge(
            listOf(
                OcrLine("横浜湘南道路トンネル工事", 354, 24, 776, 67),
                OcrLine("西松·戸田·奥村特定建設工事共同企業体", 356, 85, 715, 112)
            )
        )
        assertEquals(
            listOf("横浜湘南道路トンネル工事", "西松·戸田·奥村特定建設工事共同企業体"),
            heightRatioTooLarge.map { it.text }
        )

        val wrongSuffix = OcrLineMerge.merge(
            listOf(
                OcrLine("トンネル作業所", 82, 53, 551, 89),
                OcrLine("清水・東亜特定建設工事共同企業体", 80, 95, 549, 130)
            )
        )
        assertEquals(
            listOf("トンネル作業所", "清水・東亜特定建設工事共同企業体"),
            wrongSuffix.map { it.text }
        )

        val zeroBoxes = OcrLineMerge.merge(
            listOf(
                OcrLine("中央自動車道新小仏トンネル工事"),
                OcrLine("清水・東亜特定建設工事共同企業体")
            )
        )
        assertEquals(
            listOf("中央自動車道新小仏トンネル工事", "清水・東亜特定建設工事共同企業体"),
            zeroBoxes.map { it.text }
        )

        val gapTooLarge = OcrLineMerge.merge(
            listOf(
                OcrLine("新名神高速道路枚方トンネル工事", 83, 52, 556, 91),
                OcrLine("清水・竹中土木・東亜特定建設工事共同企業体", 82, 300, 732, 340)
            )
        )
        assertEquals(
            listOf("新名神高速道路枚方トンネル工事", "清水・竹中土木・東亜特定建設工事共同企業体"),
            gapTooLarge.map { it.text }
        )
    }

    @Test
    fun kabushikiTwoRowsPlusLargeRightNameMerged() {
        val case1 = OcrLineMerge.merge(
            listOf(
                OcrLine("株式", 158, 73, 212, 102),
                OcrLine("会社", 159, 96, 211, 122),
                OcrLine("JSコーポレーション", 205, 58, 586, 139),
                OcrLine("システム＆プログラム開発次長", 207, 173, 533, 204)
            )
        )
        assertEquals(
            listOf("株式会社JSコーポレーション", "システム＆プログラム開発次長"),
            case1.map { it.text }
        )

        val case2 = OcrLineMerge.merge(
            listOf(
                OcrLine("株式", 247, 54, 298, 83),
                OcrLine("会社", 247, 75, 299, 107),
                OcrLine("第一エレクトロニクス", 294, 54, 716, 108)
            )
        )
        assertEquals(listOf("株式会社第一エレクトロニクス"), case2.map { it.text })
    }

    @Test
    fun kabushikiTwoRowsNotMergedWhenRightTextNotLargeEnough() {
        val merged = OcrLineMerge.merge(
            listOf(
                OcrLine("株式", 100, 50, 150, 82),
                OcrLine("会社", 100, 70, 150, 102),
                OcrLine("モノの流れをシステム化", 160, 55, 700, 86)
            )
        )
        assertEquals(listOf("株式", "会社", "モノの流れをシステム化"), merged.map { it.text })
    }

    @Test
    fun katakanaCorpNameAndSuffixMerged() {
        val merged = OcrLineMerge.merge(
            listOf(
                OcrLine("ヒラソル・エナジー", 42, 162, 322, 195),
                OcrLine("株式会社", 38, 211, 169, 246),
                OcrLine("CEO & Founder", 48, 342, 206, 370)
            )
        )
        assertEquals(
            listOf("ヒラソル・エナジー株式会社", "CEO & Founder"),
            merged.map { it.text }
        )
    }

    @Test
    fun nonKatakanaOrShortKatakanaBeforeKabushikiNotMerged() {
        val nonKatakana = OcrLineMerge.merge(
            listOf(
                OcrLine("司千晴", 376, 220, 480, 252),
                OcrLine("株式会社", 237, 273, 350, 300)
            )
        )
        assertEquals(listOf("司千晴", "株式会社"), nonKatakana.map { it.text })

        val shortKatakana = OcrLineMerge.merge(
            listOf(
                OcrLine("タッタ", 326, 71, 420, 110),
                OcrLine("株式会社", 208, 71, 300, 105)
            )
        )
        assertEquals(listOf("タッタ", "株式会社"), shortKatakana.map { it.text })
    }
}
