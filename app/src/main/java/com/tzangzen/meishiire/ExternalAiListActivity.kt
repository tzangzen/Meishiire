package com.tzangzen.meishiire

import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.text.SpannableString
import android.text.Spanned
import android.text.style.StyleSpan
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.appbar.MaterialToolbar
import com.tzangzen.meishiire.util.EdgeToEdgeHelper
import com.tzangzen.meishiire.util.KeystoreManager

class ExternalAiListActivity : AppCompatActivity() {

    private lateinit var tvGeminiSummary: TextView
    private lateinit var tvAnthropicSummary: TextView
    private lateinit var tvOpenAiSummary: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_external_ai_list)

        val rootLayout = findViewById<View>(R.id.rootLayoutExternalAiList) ?: findViewById(android.R.id.content)
        EdgeToEdgeHelper.applyEdgeToEdgeWithIme(this, rootLayout)

        val toolbar = findViewById<MaterialToolbar>(R.id.toolbar)
        toolbar.setNavigationOnClickListener { finish() }

        tvGeminiSummary = findViewById(R.id.tvGeminiSummary)
        tvAnthropicSummary = findViewById(R.id.tvAnthropicSummary)
        tvOpenAiSummary = findViewById(R.id.tvOpenAiSummary)

        findViewById<View>(R.id.rowProviderGemini).setOnClickListener {
            startActivity(Intent(this, GeminiApiSettingsActivity::class.java))
        }

        findViewById<View>(R.id.rowProviderAnthropic).setOnClickListener {
            startActivity(
                Intent(this, ProviderSettingsActivity::class.java)
                    .putExtra(ProviderSettingsActivity.EXTRA_PROVIDER, ExternalProviders.ANTHROPIC)
            )
        }

        findViewById<View>(R.id.rowProviderOpenAi).setOnClickListener {
            startActivity(
                Intent(this, ProviderSettingsActivity::class.java)
                    .putExtra(ProviderSettingsActivity.EXTRA_PROVIDER, ExternalProviders.OPENAI_COMPAT)
            )
        }

        val tvOpenAiCompatNote = findViewById<TextView>(R.id.tvOpenAiCompatNote)
        val providerName = getString(R.string.provider_openai_compat)
        val body = getString(R.string.external_ai_compat_body)
        val fullNote = getString(R.string.external_ai_compat_note, providerName, body)
        val spannable = SpannableString(fullNote)
        val start = fullNote.indexOf(providerName)
        if (start >= 0) {
            spannable.setSpan(
                StyleSpan(Typeface.BOLD),
                start,
                start + providerName.length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }
        tvOpenAiCompatNote.text = spannable
    }

    override fun onResume() {
        super.onResume()
        refreshProviderSummaries()
    }

    private fun refreshProviderSummaries() {
        tvGeminiSummary.text = externalAiStateText(this, ExternalProviders.GEMINI)
        tvGeminiSummary.setTextColor(
            ContextCompat.getColor(this, externalAiStateColorRes(this, ExternalProviders.GEMINI))
        )
        tvAnthropicSummary.text = externalAiStateText(this, ExternalProviders.ANTHROPIC)
        tvAnthropicSummary.setTextColor(
            ContextCompat.getColor(this, externalAiStateColorRes(this, ExternalProviders.ANTHROPIC))
        )
        tvOpenAiSummary.text = externalAiStateText(this, ExternalProviders.OPENAI_COMPAT)
        tvOpenAiSummary.setTextColor(
            ContextCompat.getColor(this, externalAiStateColorRes(this, ExternalProviders.OPENAI_COMPAT))
        )
    }
}

private enum class ExternalAiState(val textRes: Int, val colorRes: Int) {
    UNSET(R.string.pref_external_ai_status_unset, R.color.text_secondary),
    INVALID(R.string.status_gemini_key_invalid, R.color.md_theme_error),
    ON(R.string.pref_external_ai_status_on, R.color.status_success),
    SAVED(R.string.pref_external_ai_status_saved, R.color.status_warning)
}

private fun resolveExternalAiState(context: Context, provider: String): ExternalAiState = when {
    !KeystoreManager.hasApiKey(context, provider) -> ExternalAiState.UNSET
    AppPreferences.isProviderKeyInvalid(context, provider) -> ExternalAiState.INVALID
    AppPreferences.getExternalProvider(context) == provider -> ExternalAiState.ON
    else -> ExternalAiState.SAVED
}

internal fun externalAiStateText(context: Context, provider: String): String =
    context.getString(resolveExternalAiState(context, provider).textRes)

internal fun externalAiStateColorRes(context: Context, provider: String): Int =
    resolveExternalAiState(context, provider).colorRes
