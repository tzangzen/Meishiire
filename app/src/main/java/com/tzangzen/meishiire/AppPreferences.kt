package com.tzangzen.meishiire

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

object ExternalProviders {
    const val GEMINI = "gemini"
    const val ANTHROPIC = "anthropic"
    const val OPENAI_COMPAT = "openai_compat"
    const val OPENAI_BASE_URL = "https://api.openai.com/v1"

    val ALL = listOf(GEMINI, ANTHROPIC, OPENAI_COMPAT)

    fun resolve(stored: String?, legacyGeminiOn: Boolean): String? {
        if (stored == null) {
            return if (legacyGeminiOn) GEMINI else null
        }
        if (stored.isEmpty()) return null
        return if (stored in ALL) stored else null
    }

    /** Trim and strip trailing slashes; returns null unless valid https URL with host and no userInfo/query/fragment/whitespace. */
    fun normalizeHttpsBaseUrl(raw: String): String? {
        val cleaned = raw.trim().trimEnd('/')
        if (!cleaned.startsWith("https://", ignoreCase = true)) return null
        if (cleaned.any { it.isWhitespace() }) return null
        val uri = try {
            java.net.URI(cleaned)
        } catch (_: Exception) {
            return null
        }
        if (!uri.scheme.equals("https", ignoreCase = true)) return null
        if (uri.host.isNullOrBlank()) return null
        if (uri.rawUserInfo != null || uri.userInfo != null) return null
        if (uri.rawQuery != null || uri.query != null) return null
        if (uri.rawFragment != null || uri.fragment != null) return null
        return cleaned
    }

    fun displayName(context: Context, provider: String?): String = context.getString(
        when (provider) {
            ANTHROPIC -> R.string.provider_anthropic
            OPENAI_COMPAT -> R.string.provider_openai_compat
            else -> R.string.provider_gemini
        }
    )

    /** “其他”预设：Base URL 合法（https）且模型名非空才算完整。 */
    fun isOtherPresetComplete(baseUrl: String, model: String?): Boolean =
        normalizeHttpsBaseUrl(baseUrl) != null && !model.isNullOrBlank()
}

object AppPreferences {
    private const val PREFS_NAME = "meishiire_prefs"
    private const val KEY_THEME_MODE = "key_theme_mode"
    private const val KEY_LANGUAGE_TAG = "key_language_tag"
    private const val KEY_PREFER_AI_PARSER = "key_prefer_ai_parser"
    private const val KEY_AI_DIRECT_IMAGE_READ = "key_ai_direct_image_read"
    private const val KEY_SORT_ORDER = "key_sort_order"

    const val THEME_SYSTEM = AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
    const val THEME_LIGHT = AppCompatDelegate.MODE_NIGHT_NO
    const val THEME_DARK = AppCompatDelegate.MODE_NIGHT_YES

    const val LANG_SYSTEM = ""
    const val LANG_EN = "en"
    const val LANG_JA = "ja"
    const val LANG_ZH_HANS = "zh-CN"
    const val LANG_ZH_HANT = "zh-TW"

    const val SORT_CREATED_AT = 0
    const val SORT_COMPANY = 1
    const val SORT_NAME_READING = 2

    fun getThemeMode(context: Context): Int {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getInt(KEY_THEME_MODE, THEME_SYSTEM)
    }

    fun setThemeMode(context: Context, mode: Int) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_THEME_MODE, mode)
            .apply()
        AppCompatDelegate.setDefaultNightMode(mode)
    }

    fun getLanguageTag(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_LANGUAGE_TAG, LANG_SYSTEM) ?: LANG_SYSTEM
    }

    fun setLanguageTag(context: Context, tag: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LANGUAGE_TAG, tag)
            .apply()
        val localeList = if (tag.isEmpty()) {
            LocaleListCompat.getEmptyLocaleList()
        } else {
            LocaleListCompat.forLanguageTags(tag)
        }
        AppCompatDelegate.setApplicationLocales(localeList)
    }

    fun isAiDirectImageRead(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_AI_DIRECT_IMAGE_READ, false)
    }

    fun setAiDirectImageRead(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_AI_DIRECT_IMAGE_READ, enabled)
            .apply()
    }

    fun getSortOrder(context: Context): Int {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getInt(KEY_SORT_ORDER, SORT_CREATED_AT)
    }

    fun setSortOrder(context: Context, order: Int) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_SORT_ORDER, order)
            .apply()
    }

    fun applySavedThemeAndLanguage(context: Context) {
        val themeMode = getThemeMode(context)
        AppCompatDelegate.setDefaultNightMode(themeMode)

        val langTag = getLanguageTag(context)
        val localeList = if (langTag.isEmpty()) {
            LocaleListCompat.getEmptyLocaleList()
        } else {
            LocaleListCompat.forLanguageTags(langTag)
        }
        AppCompatDelegate.setApplicationLocales(localeList)
    }
    const val KEY_USE_EXTERNAL_GEMINI = "pref_use_external_gemini"
    const val KEY_EXTERNAL_PROVIDER = "pref_external_provider"
    const val KEY_GEMINI_MODEL = "pref_gemini_model"
    const val DEFAULT_GEMINI_MODEL = "gemini-2.5-flash-lite"
    private const val KEY_OPENAI_COMPAT_BASE_URL = "pref_openai_compat_base_url"
    private const val KEY_OPENAI_COMPAT_PRESET = "pref_openai_compat_preset"
    const val OPENAI_COMPAT_PRESET_OPENAI = "openai"
    const val OPENAI_COMPAT_PRESET_OTHER = "other"

    fun getGeminiModel(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_GEMINI_MODEL, DEFAULT_GEMINI_MODEL) ?: DEFAULT_GEMINI_MODEL
    }

    fun setGeminiModel(context: Context, model: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_GEMINI_MODEL, model.trim()).apply()
    }

    fun getExternalProvider(context: Context): String? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val hasKey = prefs.contains(KEY_EXTERNAL_PROVIDER)
        val stored = if (hasKey) prefs.getString(KEY_EXTERNAL_PROVIDER, null) else null
        val legacyGeminiOn = prefs.getBoolean(KEY_USE_EXTERNAL_GEMINI, false)
        val resolved = ExternalProviders.resolve(stored, legacyGeminiOn)
        if (!hasKey && resolved != null) {
            prefs.edit().putString(KEY_EXTERNAL_PROVIDER, resolved).apply()
        }
        return resolved
    }

    fun setExternalProvider(context: Context, provider: String?) {
        if (provider != null && provider !in ExternalProviders.ALL) {
            throw IllegalArgumentException("Unknown external provider: $provider")
        }
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_EXTERNAL_PROVIDER, provider ?: "")
            .putBoolean(KEY_USE_EXTERNAL_GEMINI, provider == ExternalProviders.GEMINI)
            .apply()
    }

    fun isUseExternalGemini(context: Context): Boolean {
        return getExternalProvider(context) == ExternalProviders.GEMINI &&
            com.tzangzen.meishiire.util.KeystoreManager.hasApiKey(context)
    }

    fun setUseExternalGemini(context: Context, enabled: Boolean) {
        if (enabled) {
            setExternalProvider(context, ExternalProviders.GEMINI)
        } else if (getExternalProvider(context) == ExternalProviders.GEMINI) {
            setExternalProvider(context, null)
        }
    }

    fun isExternalAvailable(context: Context): Boolean {
        val provider = getExternalProvider(context) ?: return false
        if (com.tzangzen.meishiire.util.KeystoreManager.getDecryptedApiKey(context, provider).isNullOrBlank()) return false
        if (provider == ExternalProviders.OPENAI_COMPAT &&
            getOpenAiCompatPreset(context) == OPENAI_COMPAT_PRESET_OTHER
        ) {
            return ExternalProviders.isOtherPresetComplete(
                getOpenAiCompatBaseUrl(context),
                getProviderModel(context, provider)
            )
        }
        return true
    }

    private fun requireModelProvider(provider: String) {
        if (provider != ExternalProviders.ANTHROPIC && provider != ExternalProviders.OPENAI_COMPAT) {
            throw IllegalArgumentException("Unsupported provider for model preference: $provider")
        }
    }

    fun getProviderModel(context: Context, provider: String): String? {
        requireModelProvider(provider)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString("pref_${provider}_model", null)?.takeIf { it.isNotBlank() }
    }

    fun setProviderModel(context: Context, provider: String, model: String?) {
        requireModelProvider(provider)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = "pref_${provider}_model"
        if (model.isNullOrBlank()) {
            prefs.edit().remove(key).apply()
        } else {
            prefs.edit().putString(key, model.trim()).apply()
        }
    }

    private const val KEY_GEMINI_KEY_INVALID = "gemini_key_invalid"

    fun isGeminiKeyInvalid(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_GEMINI_KEY_INVALID, false)
    }

    fun setGeminiKeyInvalid(context: Context, invalid: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_GEMINI_KEY_INVALID, invalid)
            .apply()
    }

    fun isProviderKeyInvalid(context: Context, provider: String): Boolean {
        if (provider !in ExternalProviders.ALL) {
            throw IllegalArgumentException("Unknown external provider: $provider")
        }
        if (provider == ExternalProviders.GEMINI) {
            return isGeminiKeyInvalid(context)
        }
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean("${provider}_key_invalid", false)
    }

    fun setProviderKeyInvalid(context: Context, provider: String, invalid: Boolean) {
        if (provider !in ExternalProviders.ALL) {
            throw IllegalArgumentException("Unknown external provider: $provider")
        }
        if (provider == ExternalProviders.GEMINI) {
            setGeminiKeyInvalid(context, invalid)
            return
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("${provider}_key_invalid", invalid)
            .apply()
    }

    fun getOpenAiCompatBaseUrl(context: Context): String {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_OPENAI_COMPAT_BASE_URL, "") ?: ""
    }

    fun setOpenAiCompatBaseUrl(context: Context, url: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_OPENAI_COMPAT_BASE_URL, url.trim())
            .apply()
    }

    fun getOpenAiCompatPreset(context: Context): String {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_OPENAI_COMPAT_PRESET, OPENAI_COMPAT_PRESET_OPENAI)
        return if (raw == OPENAI_COMPAT_PRESET_OTHER) OPENAI_COMPAT_PRESET_OTHER else OPENAI_COMPAT_PRESET_OPENAI
    }

    fun setOpenAiCompatPreset(context: Context, preset: String) {
        if (preset != OPENAI_COMPAT_PRESET_OPENAI && preset != OPENAI_COMPAT_PRESET_OTHER) {
            throw IllegalArgumentException("Unknown OpenAI compat preset: $preset")
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_OPENAI_COMPAT_PRESET, preset)
            .apply()
    }

    private const val KEY_DEVELOPER_MODE_UNLOCKED = "key_developer_mode_unlocked"

    fun isDeveloperModeUnlocked(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_DEVELOPER_MODE_UNLOCKED, false)
    }

    fun setDeveloperModeUnlocked(context: Context, unlocked: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_DEVELOPER_MODE_UNLOCKED, unlocked)
            .apply()
    }

    private const val KEY_SIMULATE_NO_SCANNER = "key_simulate_no_scanner"

    fun isSimulateNoScanner(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_SIMULATE_NO_SCANNER, false)
    }

    fun setSimulateNoScanner(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SIMULATE_NO_SCANNER, enabled)
            .apply()
    }
}
