package com.tzangzen.meishiire.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NameCorrectorTest {

    @Test
    fun test01_japanese_space() {
        val r = NameCorrector.correct(lastName = "山田 太郎", firstName = "", lastNameKana = "", firstNameKana = "", nameConfidence = "high")
        assertEquals("山田", r.lastName)
        assertEquals("太郎", r.firstName)
    }

    @Test
    fun test02_japanese_fullwidth_space() {
        val r = NameCorrector.correct(lastName = "山田 太郎", firstName = "", lastNameKana = "", firstNameKana = "", nameConfidence = "high")
        assertEquals("山田", r.lastName)
        assertEquals("太郎", r.firstName)
    }

    @Test
    fun test03_japanese_with_reading() {
        val r = NameCorrector.correct(lastName = "山田太郎", firstName = "", lastNameKana = "やまだ たろう", firstNameKana = "", nameConfidence = "high")
        assertEquals("山田", r.lastName)
        assertEquals("太郎", r.firstName)
        assertEquals("やまだ", r.lastNameKana)
        assertEquals("たろう", r.firstNameKana)
    }

    @Test
    fun test04_japanese_sasaki() {
        val r = NameCorrector.correct(lastName = "佐々木健一", firstName = "", lastNameKana = "ささき けんいち", firstNameKana = "", nameConfidence = "high")
        assertEquals("佐々木", r.lastName)
        assertEquals("健一", r.firstName)
    }

    @Test
    fun test05_japanese_onodera() {
        val r = NameCorrector.correct(lastName = "小野寺誠", firstName = "", lastNameKana = "", firstNameKana = "", nameConfidence = "high")
        assertEquals("小野寺", r.lastName)
        assertEquals("誠", r.firstName)
        assertTrue(r.isUncertain)
    }

    @Test
    fun test06_japanese_hasegawa() {
        val r = NameCorrector.correct(lastName = "長谷川花子", firstName = "", lastNameKana = "はせがわ はなこ", firstNameKana = "", nameConfidence = "high")
        assertEquals("長谷川", r.lastName)
        assertEquals("花子", r.firstName)
    }

    @Test
    fun test07_japanese_takahashi_variant() {
        val r = NameCorrector.correct(lastName = "髙橋健", firstName = "", lastNameKana = "", firstNameKana = "", nameConfidence = "high")
        assertEquals("髙橋", r.lastName)
        assertEquals("健", r.firstName)
    }

    @Test
    fun test08_japanese_watanabe_variant() {
        val r = NameCorrector.correct(lastName = "渡邉美咲", firstName = "", lastNameKana = "", firstNameKana = "", nameConfidence = "high")
        assertEquals("渡邉", r.lastName)
        assertEquals("美咲", r.firstName)
    }

    @Test
    fun test09_japanese_tanaka_continuous_reading() {
        val r = NameCorrector.correct(lastName = "田中誠一", firstName = "", lastNameKana = "たなかせいいち", firstNameKana = "", nameConfidence = "high")
        assertEquals("田中", r.lastName)
        assertEquals("誠一", r.firstName)
        assertEquals("たなか", r.lastNameKana)
        assertEquals("せいいち", r.firstNameKana)
    }

    @Test
    fun test10_japanese_ichinose() {
        val r = NameCorrector.correct(lastName = "一ノ瀬翔", firstName = "", lastNameKana = "", firstNameKana = "", nameConfidence = "high")
        assertEquals("一ノ瀬", r.lastName)
        assertEquals("翔", r.firstName)
    }

    @Test
    fun test11_japanese_chigasaki() {
        val r = NameCorrector.correct(lastName = "茅ヶ崎彩", firstName = "", lastNameKana = "", firstNameKana = "", nameConfidence = "high")
        assertEquals("茅ヶ崎", r.lastName)
        assertEquals("彩", r.firstName)
    }

    @Test
    fun test12_japanese_katakana_foreign() {
        val r = NameCorrector.correct(lastName = "ジョン・スミス", firstName = "", lastNameKana = "", firstNameKana = "", nameConfidence = "high")
        assertEquals("ジョン", r.firstName)
        assertEquals("スミス", r.lastName)
        assertTrue(r.isUncertain)
    }

    @Test
    fun test13_japanese_strip_latin() {
        val r = NameCorrector.correct(lastName = "山田太郎 Taro Yamada", firstName = "", lastNameKana = "", firstNameKana = "", nameConfidence = "high")
        assertEquals("山田", r.lastName)
        assertEquals("太郎", r.firstName)
        assertTrue(r.isUncertain)
    }

    @Test
    fun test14_japanese_honorific() {
        val r = NameCorrector.correct(lastName = "山田", firstName = "太郎様", lastNameKana = "", firstNameKana = "", nameConfidence = "high")
        assertEquals("山田", r.lastName)
        assertEquals("太郎", r.firstName)
    }

    @Test
    fun test15_japanese_company_embedded() {
        val r = NameCorrector.correct(lastName = "株式会社ABC 山田太郎", firstName = "", lastNameKana = "", firstNameKana = "", nameConfidence = "high")
        assertEquals("山田", r.lastName)
        assertEquals("太郎", r.firstName)
        assertTrue(r.isUncertain)
    }

    @Test
    fun test16_japanese_already_split() {
        val r = NameCorrector.correct(lastName = "山田太郎", firstName = "太郎", lastNameKana = "", firstNameKana = "", nameConfidence = "high")
        assertEquals("山田太郎", r.lastName)
        assertEquals("太郎", r.firstName)
    }

    @Test
    fun test17_chinese_wang_xiaoming() {
        val r = NameCorrector.correct(lastName = "王小明", firstName = "", lastNameKana = "", firstNameKana = "", nameConfidence = "high", preferredLang = "zh-CN")
        assertEquals("王", r.lastName)
        assertEquals("小明", r.firstName)
    }

    @Test
    fun test18_chinese_ouyang_nana() {
        val r = NameCorrector.correct(lastName = "欧阳娜娜", firstName = "", lastNameKana = "", firstNameKana = "", nameConfidence = "high", preferredLang = "zh-CN")
        assertEquals("欧阳", r.lastName)
        assertEquals("娜娜", r.firstName)
    }

    @Test
    fun test19_chinese_sima_xiangru() {
        val r = NameCorrector.correct(lastName = "司马相如", firstName = "", lastNameKana = "", firstNameKana = "", nameConfidence = "high", preferredLang = "zh-CN")
        assertEquals("司马", r.lastName)
        assertEquals("相如", r.firstName)
    }

    @Test
    fun test20_chinese_traditional_david() {
        val r = NameCorrector.correct(lastName = "張大衛", firstName = "", lastNameKana = "", firstNameKana = "", nameConfidence = "high", preferredLang = "zh-TW")
        assertEquals("張", r.lastName)
        assertEquals("大衛", r.firstName)
    }

    @Test
    fun test21_chinese_hongkong_chan_tai_man() {
        val r = NameCorrector.correct(lastName = "陳大文 (Chan Tai Man)", firstName = "", lastNameKana = "", firstNameKana = "", nameConfidence = "high", preferredLang = "zh-TW")
        assertEquals("陳", r.lastName)
        assertEquals("大文", r.firstName)
    }

    @Test
    fun test22_chinese_minority_name() {
        val r = NameCorrector.correct(lastName = "阿不都热西提·买买提", firstName = "", lastNameKana = "", firstNameKana = "", nameConfidence = "high", preferredLang = "zh-CN")
        assertEquals("阿不都热西提·买买提", r.lastName)
        assertEquals("", r.firstName)
        assertTrue(r.isUncertain)
    }

    @Test
    fun test23_chinese_resplit() {
        val r = NameCorrector.correct(lastName = "王小", firstName = "明", lastNameKana = "", firstNameKana = "", nameConfidence = "high", preferredLang = "zh-CN")
        assertEquals("王", r.lastName)
        assertEquals("小明", r.firstName)
    }

    @Test
    fun test24_korean_hanja() {
        val r = NameCorrector.correct(lastName = "金民秀", firstName = "", lastNameKana = "", firstNameKana = "", nameConfidence = "high", preferredLang = "ko")
        assertEquals("金", r.lastName)
        assertEquals("民秀", r.firstName)
    }

    @Test
    fun test25_korean_hanja_compound() {
        val r = NameCorrector.correct(lastName = "南宮民", firstName = "", lastNameKana = "", firstNameKana = "", nameConfidence = "high", preferredLang = "ko")
        assertEquals("南宮", r.lastName)
        assertEquals("民", r.firstName)
    }

    @Test
    fun test26_korean_hangul() {
        val r = NameCorrector.correct(lastName = "김민수", firstName = "", lastNameKana = "", firstNameKana = "", nameConfidence = "high", preferredLang = "ko")
        assertEquals("김", r.lastName)
        assertEquals("민수", r.firstName)
    }

    @Test
    fun test27_western_standard() {
        val r = NameCorrector.correct(lastName = "Taro Yamada", firstName = "", lastNameKana = "", firstNameKana = "", nameConfidence = "high", preferredLang = "en")
        assertEquals("Yamada", r.lastName)
        assertEquals("Taro", r.firstName)
    }

    @Test
    fun test28_western_uppercase_surname() {
        val r = NameCorrector.correct(lastName = "YAMADA Taro", firstName = "", lastNameKana = "", firstNameKana = "", nameConfidence = "high", preferredLang = "en")
        assertEquals("YAMADA", r.lastName)
        assertEquals("Taro", r.firstName)
    }

    @Test
    fun test29_western_comma() {
        val r = NameCorrector.correct(lastName = "Smith, John", firstName = "", lastNameKana = "", firstNameKana = "", nameConfidence = "high", preferredLang = "en")
        assertEquals("Smith", r.lastName)
        assertEquals("John", r.firstName)
    }

    @Test
    fun test30_western_van_beethoven() {
        val r = NameCorrector.correct(lastName = "Ludwig van Beethoven", firstName = "", lastNameKana = "", firstNameKana = "", nameConfidence = "high", preferredLang = "en")
        assertEquals("van Beethoven", r.lastName)
        assertEquals("Ludwig", r.firstName)
    }

    @Test
    fun test31_western_spanish_double_surname() {
        val r = NameCorrector.correct(lastName = "María García López", firstName = "", lastNameKana = "", firstNameKana = "", nameConfidence = "high", preferredLang = "en")
        assertEquals("García López", r.lastName)
        assertEquals("María", r.firstName)
    }

    @Test
    fun test32_western_suffix() {
        val r = NameCorrector.correct(lastName = "John Smith Jr.", firstName = "", lastNameKana = "", firstNameKana = "", nameConfidence = "high", preferredLang = "en")
        assertEquals("Smith Jr.", r.lastName)
        assertEquals("John", r.firstName)
    }

    @Test
    fun test33_western_dr_title() {
        val r = NameCorrector.correct(lastName = "Dr. Anna Weber", firstName = "", lastNameKana = "", firstNameKana = "", nameConfidence = "high", preferredLang = "en")
        assertEquals("Weber", r.lastName)
        assertEquals("Anna", r.firstName)
        assertTrue(r.titleAppends.contains("Dr."))
    }

    @Test
    fun test34_western_single_word() {
        val r = NameCorrector.correct(lastName = "Madonna", firstName = "", lastNameKana = "", firstNameKana = "", nameConfidence = "high", preferredLang = "en")
        assertEquals("Madonna", r.lastName)
        assertEquals("", r.firstName)
        assertTrue(r.isUncertain)
    }

    @Test
    fun test59_idempotency() {
        val first = NameCorrector.correct(lastName = "山田太郎 Taro Yamada", firstName = "", lastNameKana = "やまだ たろう", firstNameKana = "", nameConfidence = "high")
        val second = NameCorrector.correct(lastName = first.lastName, firstName = first.firstName, lastNameKana = first.lastNameKana, firstNameKana = first.firstNameKana, nameConfidence = first.nameConfidence)
        assertEquals(first.lastName, second.lastName)
        assertEquals(first.firstName, second.firstName)
        assertEquals(first.lastNameKana, second.lastNameKana)
        assertEquals(first.firstNameKana, second.firstNameKana)
    }

    @Test
    fun test60_compat_kanji_not_normalized() {
        // 用例 60: 兼容汉字 U+FA10 (塚) 不在处理流水线中被误归一化为 U+585A (塚)
        val originalWithCompat = "\uFA10山健"
        val r = NameCorrector.correct(lastName = originalWithCompat, firstName = "", lastNameKana = "", firstNameKana = "", nameConfidence = "high")
        assertTrue(r.lastName.contains("\uFA10"))
        assertEquals("\uFA10山", r.lastName)
        assertEquals("健", r.firstName)
    }

    @Test
    fun test63_surname_ujiie_not_honorific() {
        val r = NameCorrector.correct(lastName = "氏家 太郎", firstName = "", lastNameKana = "", firstNameKana = "", nameConfidence = "high")
        assertEquals("氏家", r.lastName)
        assertEquals("太郎", r.firstName)
    }

    @Test
    fun test64_surname_kijima_not_honorific() {
        val r = NameCorrector.correct(lastName = "君島 花子", firstName = "", lastNameKana = "", firstNameKana = "", nameConfidence = "high")
        assertEquals("君島", r.lastName)
        assertEquals("花子", r.firstName)
    }

    @Test
    fun test65_surname_tonomura_not_honorific() {
        val r = NameCorrector.correct(lastName = "殿村 一郎", firstName = "", lastNameKana = "", firstNameKana = "", nameConfidence = "high")
        assertEquals("殿村", r.lastName)
        assertEquals("一郎", r.firstName)
    }

    @Test
    fun test66_given_name_seigo_not_org() {
        val r = NameCorrector.correct(lastName = "山田 省吾", firstName = "", lastNameKana = "", firstNameKana = "", nameConfidence = "high")
        assertEquals("山田", r.lastName)
        assertEquals("省吾", r.firstName)
    }

    @Test
    fun test67_company_legal_form_embedded() {
        val r = NameCorrector.correct(lastName = "株式会社ABC 山田太郎", firstName = "", lastNameKana = "", firstNameKana = "", nameConfidence = "high")
        assertEquals("山田", r.lastName)
        assertEquals("太郎", r.firstName)
        assertTrue(r.isUncertain)
    }

    @Test
    fun test68_ministry_embedded() {
        val r = NameCorrector.correct(lastName = "経済産業省 山田太郎", firstName = "", lastNameKana = "", firstNameKana = "", nameConfidence = "high")
        assertEquals("山田", r.lastName)
        assertEquals("太郎", r.firstName)
    }

    @Test
    fun test69_japanese_honorific_suffix() {
        val r = NameCorrector.correct(lastName = "山田太郎様", firstName = "", lastNameKana = "", firstNameKana = "", nameConfidence = "high")
        assertEquals("山田", r.lastName)
        assertEquals("太郎", r.firstName)
    }

    @Test
    fun test70_dr_anna_weber_md() {
        val r = NameCorrector.correct(lastName = "Dr. Anna Weber MD", firstName = "", lastNameKana = "", firstNameKana = "", nameConfidence = "high", preferredLang = "en")
        assertEquals("Weber", r.lastName)
        assertEquals("Anna", r.firstName)
        assertTrue(r.titleAppends.contains("Dr."))
        assertTrue(r.titleAppends.contains("MD"))
    }

}
