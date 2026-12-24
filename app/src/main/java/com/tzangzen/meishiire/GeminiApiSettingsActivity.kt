package com.tzangzen.meishiire

import com.tzangzen.meishiire.util.EdgeToEdgeHelper
import com.tzangzen.meishiire.util.WebsiteUrls

import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import android.content.Intent
import android.net.Uri
import android.text.SpannableString
import android.text.Spanned
import android.text.TextPaint
import android.text.method.LinkMovementMethod
import android.text.style.ClickableSpan
import android.text.Annotation
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.tzangzen.meishiire.util.KeystoreManager
import kotlinx.coroutines.launch

class GeminiApiSettingsActivity : AppCompatActivity() {

    private lateinit var toolbar: MaterialToolbar
    private lateinit var switchExternalGemini: MaterialSwitch
    private lateinit var tvSwitchSummary: TextView
    private var isProgrammaticSwitchChange = false

    // Key input card
    private lateinit var cardKeyInput: MaterialCardView
    private lateinit var tilApiKey: TextInputLayout
    private lateinit var etApiKey: TextInputEditText
    private lateinit var btnCancelReplace: MaterialButton
    private lateinit var btnSaveKey: MaterialButton

    // Saved key card
    private lateinit var cardKeySaved: MaterialCardView
    private lateinit var tvMaskedKey: TextView
    private lateinit var btnDeleteKey: MaterialButton
    private lateinit var btnReplaceKey: MaterialButton

    // Model selection
    private lateinit var spinnerModel: Spinner
    private lateinit var layoutCustomModel: TextInputLayout
    private lateinit var etCustomModel: TextInputEditText
    private lateinit var btnTestConnection: MaterialButton

    private val presetModels = listOf(
        "gemini-flash-lite-latest",
        "gemini-3.5-flash-lite",
        "gemini-3.1-flash-lite",
        "gemini-2.5-flash-lite"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_gemini_api_settings)

        val rootLayout = findViewById<android.view.View>(R.id.rootLayoutGeminiSettings) ?: findViewById(android.R.id.content)
        EdgeToEdgeHelper.applyEdgeToEdgeWithIme(this, rootLayout)

        initViews()
        setupToolbar()
        setupSwitch()
        setupKeyManagement()
        setupModelSelection()
        updateCardVisibility(isReplacing = false)
    }

    private fun initViews() {
        toolbar = findViewById(R.id.toolbar)
        val tvExternalGeminiInfo = findViewById<TextView>(R.id.tvExternalGeminiInfo)
        tvExternalGeminiInfo?.let { tv ->
            tv.movementMethod = LinkMovementMethod.getInstance()
            tv.text = buildAnnotatedLink(R.string.external_gemini_info, "gemini_api", WebsiteUrls.url(this, WebsiteUrls.PAGE_GEMINI_API))
        }

        switchExternalGemini = findViewById(R.id.switchExternalGemini)
        tvSwitchSummary = findViewById(R.id.tvSwitchSummary)

        cardKeyInput = findViewById(R.id.cardKeyInput)
        tilApiKey = findViewById(R.id.tilApiKey)
        etApiKey = findViewById(R.id.etApiKey)
        btnCancelReplace = findViewById(R.id.btnCancelReplace)
        btnSaveKey = findViewById(R.id.btnSaveKey)

        cardKeySaved = findViewById(R.id.cardKeySaved)
        tvMaskedKey = findViewById(R.id.tvMaskedKey)
        btnDeleteKey = findViewById(R.id.btnDeleteKey)
        btnReplaceKey = findViewById(R.id.btnReplaceKey)

        spinnerModel = findViewById(R.id.spinnerModel)
        layoutCustomModel = findViewById(R.id.layoutCustomModel)
        etCustomModel = findViewById(R.id.etCustomModel)
        btnTestConnection = findViewById(R.id.btnTestConnection)
    }

    private fun setupToolbar() {
        toolbar.setNavigationOnClickListener { finish() }
    }

    private fun setupSwitch() {
        isProgrammaticSwitchChange = true
        switchExternalGemini.isChecked = AppPreferences.isUseExternalGemini(this)
        isProgrammaticSwitchChange = false
        updateSwitchSummary()

        switchExternalGemini.setOnCheckedChangeListener { _, isChecked ->
            if (isProgrammaticSwitchChange) return@setOnCheckedChangeListener

            if (isChecked) {
                if (!KeystoreManager.hasApiKey(this)) {
                    isProgrammaticSwitchChange = true
                    switchExternalGemini.isChecked = false
                    isProgrammaticSwitchChange = false
                    Toast.makeText(this, getString(R.string.toast_key_missing_cannot_enable), Toast.LENGTH_SHORT).show()
                    return@setOnCheckedChangeListener
                }
                // Off -> on: revert toggle first and show confirmation dialog
                isProgrammaticSwitchChange = true
                switchExternalGemini.isChecked = false
                isProgrammaticSwitchChange = false
                showEnableConfirmationDialog()
            } else {
                AppPreferences.setUseExternalGemini(this, false)
                updateSwitchSummary()
            }
        }
    }

    private fun showEnableConfirmationDialog() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.dialog_enable_gemini_title)
            .setMessage(R.string.dialog_enable_gemini_msg)
            .setPositiveButton(R.string.btn_enable_gemini_confirm) { _, _ ->
                val old = AppPreferences.getExternalProvider(this)
                isProgrammaticSwitchChange = true
                switchExternalGemini.isChecked = true
                isProgrammaticSwitchChange = false
                AppPreferences.setUseExternalGemini(this, true)
                updateSwitchSummary()
                val oldNameRes = when (old) {
                    ExternalProviders.ANTHROPIC -> R.string.provider_anthropic
                    ExternalProviders.OPENAI_COMPAT -> R.string.provider_openai_compat
                    else -> null
                }
                if (oldNameRes != null) {
                    Toast.makeText(
                        this,
                        getString(R.string.ext_toast_switched, getString(oldNameRes), getString(R.string.provider_gemini)),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
            .setNegativeButton(android.R.string.cancel) { dialog, _ ->
                isProgrammaticSwitchChange = true
                switchExternalGemini.isChecked = false
                isProgrammaticSwitchChange = false
                updateSwitchSummary()
                dialog.dismiss()
            }
            .setOnCancelListener {
                isProgrammaticSwitchChange = true
                switchExternalGemini.isChecked = false
                isProgrammaticSwitchChange = false
                updateSwitchSummary()
            }
            .show()
    }

    private fun updateSwitchSummary() {
        val hasKey = KeystoreManager.hasApiKey(this)
        val isKeyInvalid = AppPreferences.isGeminiKeyInvalid(this)
        val isEnabled = AppPreferences.isUseExternalGemini(this)
        tvSwitchSummary.text = when {
            !hasKey -> getString(R.string.pref_use_external_gemini_summary_disabled)
            isKeyInvalid -> getString(R.string.status_gemini_key_invalid)
            isEnabled -> getString(R.string.pref_use_external_gemini_summary_enabled)
            else -> getString(R.string.pref_external_ai_status_saved)
        }
    }

    private fun setupKeyManagement() {
        btnSaveKey.setOnClickListener {
            val keyInput = etApiKey.text?.toString()?.trim() ?: ""
            if (keyInput.isBlank()) {
                tilApiKey.error = getString(R.string.toast_key_empty)
                return@setOnClickListener
            }
            tilApiKey.error = null
            KeystoreManager.saveApiKey(this, keyInput)
            AppPreferences.setGeminiKeyInvalid(this, false)
            etApiKey.text?.clear()
            updateCardVisibility(isReplacing = false)
            updateSwitchSummary()
            Toast.makeText(this, getString(R.string.toast_key_saved), Toast.LENGTH_SHORT).show()
        }

        btnReplaceKey.setOnClickListener {
            updateCardVisibility(isReplacing = true)
        }

        btnCancelReplace.setOnClickListener {
            etApiKey.text?.clear()
            tilApiKey.error = null
            updateCardVisibility(isReplacing = false)
        }

        btnDeleteKey.setOnClickListener {
            KeystoreManager.deleteApiKey(this)
            AppPreferences.setGeminiKeyInvalid(this, false)
            AppPreferences.setUseExternalGemini(this, false)
            switchExternalGemini.isChecked = false
            updateCardVisibility(isReplacing = false)
            updateSwitchSummary()
            Toast.makeText(this, getString(R.string.toast_key_deleted), Toast.LENGTH_SHORT).show()
        }
    }

    private fun setupModelSelection() {
        val modelLabels = listOf(
            getString(R.string.gemini_model_latest_lite),
            getString(R.string.gemini_model_3_5_lite),
            getString(R.string.gemini_model_3_1_lite),
            getString(R.string.gemini_model_2_5_lite),
            getString(R.string.gemini_model_custom)
        )

        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, modelLabels).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        spinnerModel.adapter = adapter

        val savedModel = AppPreferences.getGeminiModel(this)
        val presetIndex = presetModels.indexOf(savedModel)
        if (presetIndex >= 0) {
            spinnerModel.setSelection(presetIndex)
            layoutCustomModel.visibility = View.GONE
        } else {
            spinnerModel.setSelection(presetModels.size)
            layoutCustomModel.visibility = View.VISIBLE
            etCustomModel.setText(savedModel)
        }

        spinnerModel.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (position < presetModels.size) {
                    layoutCustomModel.visibility = View.GONE
                    AppPreferences.setGeminiModel(this@GeminiApiSettingsActivity, presetModels[position])
                } else {
                    layoutCustomModel.visibility = View.VISIBLE
                    val custom = etCustomModel.text?.toString()?.trim() ?: ""
                    if (custom.isNotBlank()) {
                        AppPreferences.setGeminiModel(this@GeminiApiSettingsActivity, custom)
                    }
                }
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        etCustomModel.doAfterTextChanged { editable ->
            val custom = editable?.toString()?.trim() ?: ""
            if (spinnerModel.selectedItemPosition == presetModels.size && custom.isNotBlank()) {
                AppPreferences.setGeminiModel(this, custom)
            }
        }

        btnTestConnection.setOnClickListener {
            val key = KeystoreManager.getDecryptedApiKey(this)
            if (key.isNullOrBlank()) {
                Toast.makeText(this, getString(R.string.toast_key_missing_cannot_enable), Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val model = AppPreferences.getGeminiModel(this)
            btnTestConnection.isEnabled = false
            lifecycleScope.launch {
                val result = GeminiApiClient.testConnection(key, model)
                btnTestConnection.isEnabled = true
                result.onSuccess {
                    Toast.makeText(this@GeminiApiSettingsActivity, getString(R.string.toast_test_connection_success), Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    val msg = if (err is GeminiApiException) {
                        err.errorType.getMessage(this@GeminiApiSettingsActivity)
                    } else {
                        getString(R.string.gemini_err_unknown)
                    }
                    Toast.makeText(this@GeminiApiSettingsActivity, getString(R.string.toast_test_connection_failed, msg), Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun updateCardVisibility(isReplacing: Boolean) {
        val hasKey = KeystoreManager.hasApiKey(this)
        if (hasKey && !isReplacing) {
            cardKeyInput.visibility = View.GONE
            cardKeySaved.visibility = View.VISIBLE
            val masked = KeystoreManager.getMaskedApiKey(this) ?: "••••••••"
            tvMaskedKey.text = masked
            btnTestConnection.isEnabled = true
        } else {
            cardKeyInput.visibility = View.VISIBLE
            cardKeySaved.visibility = View.GONE
            btnCancelReplace.visibility = if (isReplacing) View.VISIBLE else View.GONE
            btnTestConnection.isEnabled = false
        }
    }

    private fun openWebUrl(url: String) {
        try {
            val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            startActivity(browserIntent)
        } catch (e: Exception) {
            Toast.makeText(this, "Unable to open browser", Toast.LENGTH_SHORT).show()
        }
    }

    private fun buildAnnotatedLink(textResId: Int, annotationKey: String, url: String): CharSequence {
        val raw = getText(textResId)
        val spannable = SpannableString(raw)
        if (raw is Spanned) {
            val annotations = raw.getSpans(0, raw.length, Annotation::class.java)
            for (annotation in annotations) {
                if (annotation.value == annotationKey) {
                    val start = raw.getSpanStart(annotation)
                    val end = raw.getSpanEnd(annotation)
                    spannable.setSpan(object : ClickableSpan() {
                        override fun onClick(widget: View) {
                            openWebUrl(url)
                        }
                        override fun updateDrawState(ds: TextPaint) {
                            super.updateDrawState(ds)
                            ds.isUnderlineText = true
                        }
                    }, start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }
        }
        return spannable
    }
}
