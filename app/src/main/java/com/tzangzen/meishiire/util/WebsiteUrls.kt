package com.tzangzen.meishiire.util

import android.content.Context
import java.util.Locale

object WebsiteUrls {
    private const val BASE = "https://meishiire.app/"

    const val PAGE_HOME = ""
    const val PAGE_PRIVACY = "privacy.html"
    const val PAGE_ON_DEVICE_AI = "on-device-ai.html"
    const val PAGE_BACKUP = "backup.html"
    const val PAGE_GEMINI_API = "gemini-api.html"

    fun url(locale: Locale, page: String): String {
        val dir = when (locale.language) {
            "ja" -> ""
            "zh" -> if (
                locale.script == "Hant" ||
                locale.country == "TW" ||
                locale.country == "HK" ||
                locale.country == "MO"
            ) {
                "zh-hant/"
            } else {
                "zh-hans/"
            }
            else -> "en/"
        }
        return BASE + dir + page
    }

    fun url(context: Context, page: String): String =
        url(context.resources.configuration.locales[0], page)
}
