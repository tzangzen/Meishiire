package com.tzangzen.meishiire.parser

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ParsingContextTest {

    private fun makeContext(lines: List<String>, preferredLang: String = "ja"): ParsingContext {
        val indexed = lines.mapIndexed { idx, text ->
            IndexedLine(index = idx, raw = text, norm = text, height = 20)
        }
        return ParsingContext(allLines = indexed, preferredLang = preferredLang)
    }

    @Test
    fun test71_chinese_context_with_chengdu() {
        // 用例 71: 中文名片含“成都市”，不得因单字“都”被日文抢占，必须为中文语境
        val lines = listOf("四川省成都市高新区天府大道", "张伟", "软件工程师")
        val ctx = makeContext(lines, preferredLang = "ja")
        assertTrue("含成都市的名片应进入中文语境", ctx.isChineseContext)
    }

    @Test
    fun test72_chinese_context_with_jiedao() {
        // 用例 72: 中文名片含“街道”，不得因单字“道”被日文抢占，必须为中文语境
        val lines = listOf("西长安街街道101号", "李强", "业务经理")
        val ctx = makeContext(lines, preferredLang = "ja")
        assertTrue("含街道的名片应进入中文语境", ctx.isChineseContext)
    }

    @Test
    fun test73_chinese_context_with_road() {
        // 用例 73: 中文名片含“建国路”，必须为中文语境
        val lines = listOf("北京市朝阳区建国路88号", "王刚", "总监")
        val ctx = makeContext(lines, preferredLang = "ja")
        assertTrue("含建国路的名片应进入中文语境", ctx.isChineseContext)
    }

    @Test
    fun test74_japanese_context_prefectures_without_kana() {
        // 用例 74: 日文名片含“東京都”、“北海道”、“京都府”，即使无假名，也绝不能判定为中文语境
        val tokyoLines = listOf("東京都港区芝公園", "山田太郎", "代表取締役")
        val tokyoCtx = makeContext(tokyoLines, preferredLang = "ja")
        assertFalse("含東京都且无中文特征的名片不应进入中文语境", tokyoCtx.isChineseContext)

        val hokkaidoLines = listOf("北海道札幌市中央区", "佐藤健", "部長")
        val hokkaidoCtx = makeContext(hokkaidoLines, preferredLang = "ja")
        assertFalse("含北海道的名片不应进入中文语境", hokkaidoCtx.isChineseContext)

        val kyotoLines = listOf("京都府京都市中京区", "田中実", "室長")
        val kyotoCtx = makeContext(kyotoLines, preferredLang = "ja")
        assertFalse("含京都府的名片不应进入中文语境", kyotoCtx.isChineseContext)
    }
}
