package com.tzangzen.meishiire.util

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class WebsiteUrlsTest {

    @Test
    fun url_japaneseLocale_usesRootPath() {
        val ja = Locale.forLanguageTag("ja")
        assertEquals("https://meishiire.app/", WebsiteUrls.url(ja, WebsiteUrls.PAGE_HOME))
        assertEquals("https://meishiire.app/privacy.html", WebsiteUrls.url(ja, WebsiteUrls.PAGE_PRIVACY))
    }

    @Test
    fun url_englishLocale_usesEnDirectory() {
        val en = Locale.forLanguageTag("en")
        assertEquals("https://meishiire.app/en/", WebsiteUrls.url(en, WebsiteUrls.PAGE_HOME))
        assertEquals("https://meishiire.app/en/backup.html", WebsiteUrls.url(en, WebsiteUrls.PAGE_BACKUP))
    }

    @Test
    fun url_simplifiedChineseLocales_useZhHansDirectory() {
        assertEquals(
            "https://meishiire.app/zh-hans/on-device-ai.html",
            WebsiteUrls.url(Locale.forLanguageTag("zh-CN"), WebsiteUrls.PAGE_ON_DEVICE_AI)
        )
        assertEquals(
            "https://meishiire.app/zh-hans/gemini-api.html",
            WebsiteUrls.url(Locale.forLanguageTag("zh-Hans"), WebsiteUrls.PAGE_GEMINI_API)
        )
        assertEquals(
            "https://meishiire.app/zh-hans/privacy.html",
            WebsiteUrls.url(Locale.forLanguageTag("zh"), WebsiteUrls.PAGE_PRIVACY)
        )
    }

    @Test
    fun url_traditionalChineseLocales_useZhHantDirectory() {
        assertEquals(
            "https://meishiire.app/zh-hant/",
            WebsiteUrls.url(Locale.forLanguageTag("zh-TW"), WebsiteUrls.PAGE_HOME)
        )
        assertEquals(
            "https://meishiire.app/zh-hant/privacy.html",
            WebsiteUrls.url(Locale.forLanguageTag("zh-HK"), WebsiteUrls.PAGE_PRIVACY)
        )
        assertEquals(
            "https://meishiire.app/zh-hant/backup.html",
            WebsiteUrls.url(Locale.forLanguageTag("zh-MO"), WebsiteUrls.PAGE_BACKUP)
        )
        assertEquals(
            "https://meishiire.app/zh-hant/on-device-ai.html",
            WebsiteUrls.url(Locale.forLanguageTag("zh-Hant"), WebsiteUrls.PAGE_ON_DEVICE_AI)
        )
    }

    @Test
    fun url_otherAndRootLocales_fallbackToEnDirectory() {
        assertEquals(
            "https://meishiire.app/en/gemini-api.html",
            WebsiteUrls.url(Locale.forLanguageTag("ko"), WebsiteUrls.PAGE_GEMINI_API)
        )
        assertEquals(
            "https://meishiire.app/en/privacy.html",
            WebsiteUrls.url(Locale.forLanguageTag("fr"), WebsiteUrls.PAGE_PRIVACY)
        )
        assertEquals(
            "https://meishiire.app/en/",
            WebsiteUrls.url(Locale.ROOT, WebsiteUrls.PAGE_HOME)
        )
    }
}
