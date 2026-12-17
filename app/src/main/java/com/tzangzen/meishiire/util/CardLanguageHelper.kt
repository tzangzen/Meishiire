package com.tzangzen.meishiire.util

import android.content.Context
import android.graphics.Paint
import android.widget.TextView
import androidx.appcompat.app.AppCompatDelegate
import com.tzangzen.meishiire.R
import java.util.Locale

object CardLanguageHelper {
    private const val PREFS_NAME = "meishiire_prefs"
    const val KEY_PREFERRED_CARD_LANG = "pref_card_language"

    const val LANG_AUTO = "auto"
    const val LANG_JA = "ja"
    const val LANG_ZH_CN = "zh-CN"
    const val LANG_ZH_TW = "zh-TW"
    const val LANG_EN = "en"

    val SUPPORTED_LANGS = arrayOf(LANG_JA, LANG_ZH_CN, LANG_ZH_TW, LANG_EN)
    val CHOICES = arrayOf(LANG_AUTO) + SUPPORTED_LANGS

    fun getDefaultLanguage(context: Context): String {
        val appLocales = AppCompatDelegate.getApplicationLocales()
        val currentLocale = if (!appLocales.isEmpty) {
            appLocales.get(0) ?: Locale.getDefault()
        } else {
            val configLocales = context.resources.configuration.locales
            if (!configLocales.isEmpty) configLocales.get(0) else Locale.getDefault()
        }

        val lang = currentLocale.language.lowercase(Locale.ROOT)
        val script = currentLocale.script.lowercase(Locale.ROOT)
        val country = currentLocale.country.uppercase(Locale.ROOT)

        return when {
            lang == "ja" -> LANG_JA
            lang == "zh" -> {
                if (script.contains("hant") || country in setOf("TW", "HK", "MO")) {
                    LANG_ZH_TW
                } else {
                    LANG_ZH_CN
                }
            }
            lang == "en" -> LANG_EN
            else -> LANG_EN
        }
    }

    fun getStoredChoice(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_PREFERRED_CARD_LANG, null) ?: LANG_AUTO
    }

    fun isAuto(context: Context): Boolean = getStoredChoice(context) == LANG_AUTO

    fun getPreferredLanguage(context: Context): String {
        val choice = getStoredChoice(context)
        return if (choice == LANG_AUTO) getDefaultLanguage(context) else choice
    }

    fun setPreferredLanguage(context: Context, langCode: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_PREFERRED_CARD_LANG, langCode).apply()
    }

    fun getLanguageLabel(context: Context, langCode: String): String {
        return when (langCode) {
            LANG_AUTO -> context.getString(R.string.card_lang_auto)
            LANG_JA -> context.getString(R.string.card_lang_ja)
            LANG_ZH_CN -> context.getString(R.string.card_lang_zh_cn)
            LANG_ZH_TW -> context.getString(R.string.card_lang_zh_tw)
            LANG_EN -> context.getString(R.string.card_lang_en)
            else -> context.getString(R.string.card_lang_en)
        }
    }

    fun toLocale(langCode: String?): Locale {
        return when (langCode) {
            LANG_JA -> Locale.JAPANESE
            LANG_ZH_CN -> Locale.SIMPLIFIED_CHINESE
            LANG_ZH_TW -> Locale.TRADITIONAL_CHINESE
            LANG_EN -> Locale.ENGLISH
            else -> Locale.ENGLISH
        }
    }

    fun resolveCardLocale(context: Context, cardLang: String?): Locale {
        val effectiveLang = if (!cardLang.isNullOrBlank()) {
            cardLang
        } else {
            getPreferredLanguage(context)
        }
        return toLocale(effectiveLang)
    }

    fun applyLocaleToView(view: TextView, locale: Locale) {
        view.textLocale = locale
    }

    fun applyLocaleToPaint(paint: Paint, locale: Locale) {
        paint.textLocale = locale
    }
}
