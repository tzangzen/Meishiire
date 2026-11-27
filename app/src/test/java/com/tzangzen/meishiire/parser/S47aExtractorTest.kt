package com.tzangzen.meishiire.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class S47aExtractorTest {

    private fun createContext(vararg lines: String): ParsingContext {
        val indexed = lines.mapIndexed { idx, s ->
            IndexedLine(index = idx, raw = s, norm = s, height = 20)
        }
        return ParsingContext(indexed)
    }

    // ==================== 邮箱测试 (ContactExtractor) ====================

    @Test
    fun testEmail_labelJapanese() {
        val ctx = createContext("メール: test.user@example.co.jp")
        val res = ContactExtractor.extract(ctx)
        assertEquals("test.user@example.co.jp", res.email)
    }

    @Test
    fun testEmail_stripPipes() {
        val ctx = createContext("| user@domain.com |")
        val res = ContactExtractor.extract(ctx)
        assertEquals("user@domain.com", res.email)
    }

    @Test
    fun testEmail_stripToPrefix() {
        val ctx = createContext("to:user@domain.com")
        val res = ContactExtractor.extract(ctx)
        assertEquals("user@domain.com", res.email)
    }

    @Test
    fun testEmail_stripJapanesePrefix() {
        val ctx = createContext("担当：yamada@example.com")
        val res = ContactExtractor.extract(ctx)
        assertEquals("yamada@example.com", res.email)
    }

    @Test
    fun testEmail_stripChinesePrefix() {
        // 验证边界判定：汉字与 ASCII 用户名相邻，汉字不应被吞入邮箱
        val ctx = createContext("邮箱zhang@abc.com")
        val res = ContactExtractor.extract(ctx)
        assertEquals("zhang@abc.com", res.email)
    }

    @Test
    fun testEmail_standardLabel() {
        val ctx = createContext("E-mail:a.b@c.com")
        val res = ContactExtractor.extract(ctx)
        assertEquals("a.b@c.com", res.email)
    }

    @Test
    fun testEmail_fullwidthAtSign() {
        val ctx = createContext("user＠example.com")
        val res = ContactExtractor.extract(ctx)
        assertEquals("user@example.com", res.email)
    }

    @Test
    fun testEmail_trailingPeriod() {
        val ctx = createContext("a@b.com.")
        val res = ContactExtractor.extract(ctx)
        assertEquals("a@b.com", res.email)
    }

    @Test
    fun testEmail_commaSeparated_takeFirstOnly() {
        val ctx = createContext("a@b.com,c@d.com")
        val res = ContactExtractor.extract(ctx)
        assertEquals("a@b.com", res.email)
    }

    @Test
    fun testEmail_kanjiUsername_notRecognized() {
        // 汉字假名用户名不再作为合法邮箱识别
        val ctx = createContext("山田@example.com")
        val res = ContactExtractor.extract(ctx)
        assertTrue("不应识别含汉字假名的非法邮箱", res.email.isEmpty() || !res.email.contains("山田"))
    }

    // ==================== 电话测试 (PhoneExtractor) ====================

    @Test
    fun testPhone_mobile_continuousDigits_090() {
        val res = PhoneExtractor.extract(createContext("09012345678"))
        val actual = "mobile=[${res.phoneMobile}] main=[${res.phoneMain}]"
        assertEquals("mobile=[09012345678] main=[]", actual)
    }

    @Test
    fun testPhone_mobile_dotSeparated_090() {
        val res = PhoneExtractor.extract(createContext("090.1234.5678"))
        assertEquals("090-1234-5678", res.phoneMobile)
    }

    @Test
    fun testPhone_mobile_spaceSeparated_090() {
        val res = PhoneExtractor.extract(createContext("090 1234 5678"))
        assertEquals("090-1234-5678", res.phoneMobile)
    }

    @Test
    fun testPhone_mobile_hyphenSeparated_090() {
        val res = PhoneExtractor.extract(createContext("090-1234-5678"))
        assertEquals("090-1234-5678", res.phoneMobile)
    }

    @Test
    fun testPhone_mobile_hyphenSeparated_080() {
        val res = PhoneExtractor.extract(createContext("080-1234-5678"))
        assertEquals("080-1234-5678", res.phoneMobile)
    }

    @Test
    fun testPhone_mobile_hyphenSeparated_070() {
        val res = PhoneExtractor.extract(createContext("070-1234-5678"))
        assertEquals("070-1234-5678", res.phoneMobile)
    }

    @Test
    fun testPhone_main_unlabeledFixed() {
        val res = PhoneExtractor.extract(createContext("03-3200-1234"))
        assertEquals("03-3200-1234", res.phoneMain)
        assertTrue(res.phoneMobile.isEmpty())
    }

    @Test
    fun testPhone_multiInSameLine_mainAndFax() {
        val res = PhoneExtractor.extract(createContext("TEL 03-1111-2222 | FAX 03-1111-3333"))
        assertEquals("03-1111-2222", res.phoneMain)
        assertEquals("03-1111-3333", res.fax)
    }

    @Test
    fun testPhone_mobile_labeledKeitai() {
        val res = PhoneExtractor.extract(createContext("携帯 070-1234-5678"))
        assertEquals("070-1234-5678", res.phoneMobile)
    }

    @Test
    fun testPhone_mobile_internationalPlus81() {
        val res = PhoneExtractor.extract(createContext("+81-90-1234-5678"))
        assertEquals("+81-90-1234-5678", res.phoneMobile)
    }

    @Test
    fun testPhone_mobile_chinaMainland() {
        val res = PhoneExtractor.extract(createContext("13812345678"))
        assertEquals("13812345678", res.phoneMobile)
    }

    @Test
    fun testPhone_mobile_taiwan() {
        val res = PhoneExtractor.extract(createContext("0912345678"))
        assertEquals("0912345678", res.phoneMobile)
    }

    // ==================== 邮编/地址测试 (AddressExtractor) ====================

    @Test
    fun testPostal_phoneNotRecognizedAsPostalOrAddress() {
        assertFalse(AddressExtractor.isAddressStartLine("052-2058-1986"))
        assertFalse(AddressExtractor.isAddressStartLine("TEL 03-1234-5678"))
        assertEquals("", AddressExtractor.extract(createContext("052-2058-1986")))
        assertEquals("", AddressExtractor.extract(createContext("TEL 03-1234-5678")))
    }

    @Test
    fun testPostal_validPostalRecognized() {
        assertTrue(AddressExtractor.isAddressStartLine("〒100-0001"))
        assertTrue(AddressExtractor.isAddressStartLine("〒1000001"))
        assertTrue(AddressExtractor.isAddressStartLine("100-0001"))
        assertTrue(AddressExtractor.extract(createContext("〒100-0001 東京都千代田区")).contains("100-0001"))
    }

    // ----------------------------------------------------
    // 第 1 项：单字母标签清洗与易混淆前缀测试
    // ----------------------------------------------------
    @Test
    fun testEmail_singleLetterTagAndClean() {
        // 纯邮箱，不能吞掉首字母 m 或 e
        assertEquals("miho.kondo@example.co.jp", ContactExtractor.extract(createContext("miho.kondo@example.co.jp")).email)
        assertEquals("megumi.maeda@example.co.jp", ContactExtractor.extract(createContext("megumi.maeda@example.co.jp")).email)
        assertEquals("emily@example.com", ContactExtractor.extract(createContext("emily@example.com")).email)

        // 带合法标签，冒号存在时正确剥离
        assertEquals("megumi.maeda@example.co.jp", ContactExtractor.extract(createContext("E: megumi.maeda@example.co.jp")).email)
        assertEquals("miho.kondo@example.co.jp", ContactExtractor.extract(createContext("M: miho.kondo@example.co.jp")).email)
    }

    // ----------------------------------------------------
    // 第 5 项：点号分隔的反例测试（日期、版本号、非合规号段）
    // ----------------------------------------------------

    @Test
    fun testEmail_ambiguousPrefixUsernames() {
        // 5 条易混淆前缀测试（期望用户名完整保留）
        assertEquals("m.suzuki@example.co.jp", ContactExtractor.extract(createContext("m.suzuki@example.co.jp")).email)
        assertEquals("e.sato@example.com", ContactExtractor.extract(createContext("e.sato@example.com")).email)
        assertEquals("mail@example.co.jp", ContactExtractor.extract(createContext("mail@example.co.jp")).email)
        assertEquals("email@example.com", ContactExtractor.extract(createContext("email@example.com")).email)
        assertEquals("mail.team@example.com", ContactExtractor.extract(createContext("mail.team@example.com")).email)

        // 带标签输入（期望标签剥离、用户名完整）
        assertEquals("megumi.maeda@example.co.jp", ContactExtractor.extract(createContext("E: megumi.maeda@example.co.jp")).email)
        assertEquals("megumi.maeda@example.co.jp", ContactExtractor.extract(createContext("M: megumi.maeda@example.co.jp")).email)
        assertEquals("megumi.maeda@example.co.jp", ContactExtractor.extract(createContext("Mail: megumi.maeda@example.co.jp")).email)
        assertEquals("megumi.maeda@example.co.jp", ContactExtractor.extract(createContext("メール: megumi.maeda@example.co.jp")).email)
    }

    @Test
    fun testPhone_dotSeparated_negative_date() {
        val r = PhoneExtractor.extract(createContext("2026.10.30"))
        val actual = "main=[${r.phoneMain}] mobile=[${r.phoneMobile}]"
        assertEquals("main=[] mobile=[]", actual)
    }

    @Test
    fun testPhone_dotSeparated_negative_version() {
        val r = PhoneExtractor.extract(createContext("Ver.1.2.3456"))
        val actual = "main=[${r.phoneMain}] mobile=[${r.phoneMobile}]"
        assertEquals("main=[] mobile=[]", actual)
    }

    @Test
    fun testPhone_dotSeparated_negative_arbitrary() {
        val r = PhoneExtractor.extract(createContext("1.234.5678"))
        val actual = "main=[${r.phoneMain}] mobile=[${r.phoneMobile}]"
        assertEquals("main=[] mobile=[]", actual)
    }

    @Test
    fun testPhone_dotSeparated_negative_ip() {
        val r = PhoneExtractor.extract(createContext("192.168.100.2000"))
        val actual = "main=[${r.phoneMain}] mobile=[${r.phoneMobile}]"
        assertEquals("main=[] mobile=[]", actual)
    }

    @Test
    fun testPhone_dotSeparated_positive_landline() {
        val r = PhoneExtractor.extract(createContext("03.1234.5678"))
        val actual = "main=[${r.phoneMain}] mobile=[${r.phoneMobile}]"
        assertEquals("main=[03-1234-5678] mobile=[]", actual)
    }

    @Test
    fun testPhone_dotSeparated_positive_mobile() {
        val r = PhoneExtractor.extract(createContext("090.1234.5678"))
        val actual = "main=[${r.phoneMain}] mobile=[${r.phoneMobile}]"
        assertEquals("main=[] mobile=[090-1234-5678]", actual)
    }

    @Test
    fun testPhone_dotSeparated_mixed_tel_fax() {
        val r = PhoneExtractor.extract(createContext("TEL 03.1234.5678 | FAX 03.1234.9999"))
        val actual = "main=[${r.phoneMain}] mobile=[${r.phoneMobile}] fax=[${r.fax}]"
        assertEquals("main=[03-1234-5678] mobile=[] fax=[03-1234-9999]", actual)
    }

    @Test
    fun testPhone_dotSeparated_international() {
        val r = PhoneExtractor.extract(createContext("+81.3.1234.5678"))
        val actual = "main=[${r.phoneMain}] mobile=[${r.phoneMobile}]"
        assertEquals("main=[+81-3-1234-5678] mobile=[]", actual)
    }

    @Test
    fun testPhone_dotSeparated_negative_date_dmy() {
        val r = PhoneExtractor.extract(createContext("05.10.2026"))
        val actual = "main=[${r.phoneMain ?: ""}] mobile=[${r.phoneMobile ?: ""}]"
        org.junit.Assert.assertEquals("main=[] mobile=[]", actual)
    }

    @Test
    fun testPhone_dotSeparated_negative_date_dmy_2() {
        val r = PhoneExtractor.extract(createContext("01.02.2026"))
        val actual = "main=[${r.phoneMain ?: ""}] mobile=[${r.phoneMobile ?: ""}]"
        org.junit.Assert.assertEquals("main=[] mobile=[]", actual)
    }

    @Test
    fun testPhone_dotSeparated_year_like_number() {
        val r = PhoneExtractor.extract(createContext("03.1234.2024"))
        val actual = "main=[${r.phoneMain ?: ""}] mobile=[${r.phoneMobile ?: ""}]"
        org.junit.Assert.assertEquals("main=[03-1234-2024] mobile=[]", actual)
    }
}
