package com.tzangzen.meishiire

import com.tzangzen.meishiire.util.KeystoreManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ExternalProviderTest {

    @Test
    fun testResolveNullWithLegacyTrueReturnsGemini() {
        assertEquals(
            ExternalProviders.GEMINI,
            ExternalProviders.resolve(stored = null, legacyGeminiOn = true)
        )
    }

    @Test
    fun testResolveNullWithLegacyFalseReturnsNull() {
        assertNull(ExternalProviders.resolve(stored = null, legacyGeminiOn = false))
    }

    @Test
    fun testResolveValidStoredOverridesLegacy() {
        assertEquals(
            ExternalProviders.ANTHROPIC,
            ExternalProviders.resolve(stored = ExternalProviders.ANTHROPIC, legacyGeminiOn = true)
        )
        assertEquals(
            ExternalProviders.OPENAI_COMPAT,
            ExternalProviders.resolve(stored = ExternalProviders.OPENAI_COMPAT, legacyGeminiOn = true)
        )
        assertEquals(
            ExternalProviders.GEMINI,
            ExternalProviders.resolve(stored = ExternalProviders.GEMINI, legacyGeminiOn = false)
        )
    }

    @Test
    fun testResolveEmptyStoredDoesNotMigrate() {
        assertNull(ExternalProviders.resolve(stored = "", legacyGeminiOn = true))
    }

    @Test
    fun testResolveInvalidStoredReturnsNull() {
        assertNull(ExternalProviders.resolve(stored = "unknown_provider", legacyGeminiOn = true))
        assertNull(ExternalProviders.resolve(stored = "unknown_provider", legacyGeminiOn = false))
    }

    @Test
    fun testStoreNamesGeminiMatchesLegacyLiterals() {
        val names = KeystoreManager.storeNames(ExternalProviders.GEMINI)
        assertEquals("secure_gemini_prefs", names.prefsName)
        assertEquals("enc_gemini_key", names.encKey)
        assertEquals("iv_gemini_key", names.ivKey)
        assertEquals("masked_gemini_key", names.maskedKey)
        assertEquals("meishiire_gemini_api_key_alias", names.alias)
    }

    @Test
    fun testStoreNamesAnthropicAndOpenAiCompat() {
        val anthropic = KeystoreManager.storeNames(ExternalProviders.ANTHROPIC)
        assertEquals("secure_ai_prefs", anthropic.prefsName)
        assertEquals("enc_anthropic_key", anthropic.encKey)
        assertEquals("iv_anthropic_key", anthropic.ivKey)
        assertEquals("masked_anthropic_key", anthropic.maskedKey)
        assertEquals("meishiire_anthropic_api_key_alias", anthropic.alias)

        val openAiCompat = KeystoreManager.storeNames(ExternalProviders.OPENAI_COMPAT)
        assertEquals("secure_ai_prefs", openAiCompat.prefsName)
        assertEquals("enc_openai_compat_key", openAiCompat.encKey)
        assertEquals("iv_openai_compat_key", openAiCompat.ivKey)
        assertEquals("masked_openai_compat_key", openAiCompat.maskedKey)
        assertEquals("meishiire_openai_compat_api_key_alias", openAiCompat.alias)
    }

    @Test
    fun testStoreNamesUnknownProviderThrows() {
        assertThrows(IllegalArgumentException::class.java) {
            KeystoreManager.storeNames("unknown")
        }
        assertThrows(IllegalArgumentException::class.java) {
            KeystoreManager.storeNames("")
        }
    }

    @Test
    fun testNormalizeHttpsBaseUrlValid() {
        assertEquals(
            "https://api.openai.com/v1",
            ExternalProviders.normalizeHttpsBaseUrl("https://api.openai.com/v1")
        )
        assertEquals(
            "https://api.openai.com/v1",
            ExternalProviders.normalizeHttpsBaseUrl("https://api.openai.com/v1/")
        )
        assertEquals(
            "https://api.openai.com/v1",
            ExternalProviders.normalizeHttpsBaseUrl("https://api.openai.com/v1//")
        )
        assertEquals(
            "https://host.example:8443/v1",
            ExternalProviders.normalizeHttpsBaseUrl("https://host.example:8443/v1")
        )
        assertEquals(
            "HTTPS://Host/v1",
            ExternalProviders.normalizeHttpsBaseUrl("HTTPS://Host/v1/")
        )
        assertEquals(
            "HTTPS://Host/v1",
            ExternalProviders.normalizeHttpsBaseUrl("  HTTPS://Host/v1  ")
        )
    }

    @Test
    fun testNormalizeHttpsBaseUrlInvalid() {
        assertNull(ExternalProviders.normalizeHttpsBaseUrl(""))
        assertNull(ExternalProviders.normalizeHttpsBaseUrl("   "))
        assertNull(ExternalProviders.normalizeHttpsBaseUrl("http://x/v1"))
        assertNull(ExternalProviders.normalizeHttpsBaseUrl("https://"))
        assertNull(ExternalProviders.normalizeHttpsBaseUrl("https:///v1"))
        assertNull(ExternalProviders.normalizeHttpsBaseUrl("https://x/v1 with space"))
        assertNull(ExternalProviders.normalizeHttpsBaseUrl("https://x/v1?a=1"))
        assertNull(ExternalProviders.normalizeHttpsBaseUrl("https://x/v1#f"))
        assertNull(ExternalProviders.normalizeHttpsBaseUrl("https://user@x/v1"))
        assertNull(ExternalProviders.normalizeHttpsBaseUrl("ftp://x"))
        assertNull(ExternalProviders.normalizeHttpsBaseUrl("abc"))
    }

    @Test
    fun testIsOtherPresetCompleteValidHttpsAndModelReturnsTrue() {
        assertTrue(ExternalProviders.isOtherPresetComplete("https://api.example.com/v1", "model-a"))
    }

    @Test
    fun testIsOtherPresetCompleteHttpUrlReturnsFalse() {
        assertFalse(ExternalProviders.isOtherPresetComplete("http://api.example.com/v1", "model-a"))
    }

    @Test
    fun testIsOtherPresetCompleteBlankUrlReturnsFalse() {
        assertFalse(ExternalProviders.isOtherPresetComplete("", "model-a"))
        assertFalse(ExternalProviders.isOtherPresetComplete("   ", "model-a"))
    }

    @Test
    fun testIsOtherPresetCompleteNullOrBlankModelReturnsFalse() {
        assertFalse(ExternalProviders.isOtherPresetComplete("https://api.example.com/v1", null))
        assertFalse(ExternalProviders.isOtherPresetComplete("https://api.example.com/v1", ""))
        assertFalse(ExternalProviders.isOtherPresetComplete("https://api.example.com/v1", "   "))
    }
}
