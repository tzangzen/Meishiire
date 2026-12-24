package com.tzangzen.meishiire

import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.tzangzen.meishiire.util.EdgeToEdgeHelper
import com.tzangzen.meishiire.util.KeystoreManager
import kotlinx.coroutines.launch

class ProviderSettingsActivity : AppCompatActivity() {

    private lateinit var provider: String
    private lateinit var providerName: String
    private var isInitialized = false
    private var isProgrammaticSwitchChange = false
    private var isProgrammaticPresetChange = false
    private var isProgrammaticModelChange = false
    private var isReplacing = false
    private var isTesting = false

    private lateinit var tvCompatInfo: View
    private lateinit var cardPreset: View
    private lateinit var togglePreset: MaterialButtonToggleGroup
    private lateinit var tilBaseUrl: TextInputLayout
    private lateinit var etBaseUrl: TextInputEditText
    private lateinit var switchProvider: MaterialSwitch
    private lateinit var tvSwitchSummary: TextView
    private lateinit var tvKeySavedPill: TextView
    private lateinit var layoutKeyInput: View
    private lateinit var etApiKey: TextInputEditText
    private lateinit var layoutKeySaved: View
    private lateinit var tvMaskedKey: TextView
    private lateinit var rgModels: RadioGroup
    private lateinit var rbPresetModel: RadioButton
    private lateinit var rbPresetModel2: RadioButton
    private lateinit var tilCustomModel: TextInputLayout
    private lateinit var etCustomModel: TextInputEditText
    private lateinit var btnTestConnection: MaterialButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val requested = intent.getStringExtra(EXTRA_PROVIDER)
        if (requested != ExternalProviders.ANTHROPIC && requested != ExternalProviders.OPENAI_COMPAT) {
            finish()
            return
        }
        provider = requested
        providerName = getString(providerNameRes(provider))
        isReplacing = savedInstanceState?.getBoolean(STATE_IS_REPLACING, false) ?: false

        setContentView(R.layout.activity_provider_settings)
        val rootLayout = findViewById<View>(R.id.rootLayoutProviderSettings) ?: findViewById(android.R.id.content)
        EdgeToEdgeHelper.applyEdgeToEdgeWithIme(this, rootLayout)

        setupViews()
        setupSwitch()
        setupKeyManagement()
        setupPresetSelection(savedInstanceState)
        setupModelSelection(savedInstanceState)
        setupTestConnection()
        isInitialized = true
        refreshUi()
    }

    override fun onResume() {
        super.onResume()
        if (!isInitialized) return
        refreshUi()
    }

    override fun onPause() {
        if (isInitialized) {
            commitBaseUrl()
            commitCustomModel(collapseIfBlank = false)
        }
        super.onPause()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (!isInitialized) return
        outState.putBoolean(STATE_IS_REPLACING, isReplacing)
        outState.putString(STATE_CUSTOM_MODEL_TEXT, etCustomModel.text?.toString())
        outState.putBoolean(STATE_IS_CUSTOM_MODEL_SELECTED, rgModels.checkedRadioButtonId == R.id.rbCustomModel)
        if (provider == ExternalProviders.OPENAI_COMPAT) {
            outState.putString(STATE_BASE_URL_TEXT, etBaseUrl.text?.toString())
            outState.putString(STATE_BASE_URL_ERROR, tilBaseUrl.error?.toString())
        }
    }

    override fun onRestoreInstanceState(savedInstanceState: Bundle) {
        if (!isInitialized) {
            super.onRestoreInstanceState(savedInstanceState)
            return
        }
        isProgrammaticPresetChange = true
        isProgrammaticModelChange = true
        super.onRestoreInstanceState(savedInstanceState)
        isProgrammaticPresetChange = false
        isProgrammaticModelChange = false
    }

    private fun setupViews() {
        findViewById<MaterialToolbar>(R.id.toolbar).apply {
            title = providerName
            setNavigationOnClickListener { finish() }
        }
        findViewById<TextView>(R.id.tvSwitchTitle).text = getString(R.string.ext_use_provider, providerName)
        findViewById<TextView>(R.id.tvKeyTitle).text = getString(R.string.ext_key_title, providerName)
        tvCompatInfo = findViewById(R.id.tvCompatInfo)
        cardPreset = findViewById(R.id.cardPreset)
        togglePreset = findViewById(R.id.togglePreset)
        tilBaseUrl = findViewById(R.id.tilBaseUrl)
        etBaseUrl = findViewById(R.id.etBaseUrl)
        switchProvider = findViewById(R.id.switchProvider)
        tvSwitchSummary = findViewById(R.id.tvSwitchSummary)
        tvKeySavedPill = findViewById(R.id.tvKeySavedPill)
        layoutKeyInput = findViewById(R.id.layoutKeyInput)
        etApiKey = findViewById(R.id.etApiKey)
        layoutKeySaved = findViewById(R.id.layoutKeySaved)
        tvMaskedKey = findViewById(R.id.tvMaskedKey)
        rgModels = findViewById(R.id.rgModels)
        rbPresetModel = findViewById(R.id.rbPresetModel)
        rbPresetModel2 = findViewById(R.id.rbPresetModel2)
        tilCustomModel = findViewById(R.id.tilCustomModel)
        etCustomModel = findViewById(R.id.etCustomModel)
        btnTestConnection = findViewById(R.id.btnTestConnection)
    }

    private fun setupSwitch() {
        switchProvider.setOnCheckedChangeListener { _, isChecked ->
            if (isProgrammaticSwitchChange) return@setOnCheckedChangeListener
            if (isChecked) {
                setSwitchChecked(false)
                if (!KeystoreManager.hasApiKey(this, provider)) {
                    Toast.makeText(this, R.string.ext_toast_save_key_first, Toast.LENGTH_SHORT).show()
                } else if (isOtherPreset() && !commitAndValidateOtherPresetSettings()) {
                    Toast.makeText(this, R.string.ext_toast_complete_settings, Toast.LENGTH_SHORT).show()
                } else {
                    showEnableConfirmationDialog()
                }
            } else {
                if (AppPreferences.getExternalProvider(this) == provider) {
                    AppPreferences.setExternalProvider(this, null)
                }
                updateSwitchSummary()
            }
        }
    }

    private fun commitAndValidateOtherPresetSettings(): Boolean {
        val urlCommitted = commitBaseUrl()
        commitCustomModel(collapseIfBlank = false)
        if (!urlCommitted) return false
        val validUrl = ExternalProviders.normalizeHttpsBaseUrl(AppPreferences.getOpenAiCompatBaseUrl(this)) != null
        val hasModel = !AppPreferences.getProviderModel(this, provider).isNullOrBlank()
        return validUrl && hasModel
    }

    private fun showEnableConfirmationDialog() {
        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.ext_dialog_title, providerName))
            .setMessage(enableDialogMsgRes(provider))
            .setPositiveButton(R.string.ext_dialog_confirm) { _, _ ->
                val old = AppPreferences.getExternalProvider(this)
                AppPreferences.setExternalProvider(this, provider)
                setSwitchChecked(true)
                updateSwitchSummary()
                if (old != null && old != provider) {
                    val oldName = getString(providerNameRes(old))
                    Toast.makeText(this, getString(R.string.ext_toast_switched, oldName, providerName), Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton(android.R.string.cancel) { dialog, _ -> updateSwitchSummary(); dialog.dismiss() }
            .setOnCancelListener { updateSwitchSummary() }
            .show()
    }

    private fun setupKeyManagement() {
        findViewById<View>(R.id.btnSaveKey).setOnClickListener {
            val keyInput = etApiKey.text?.toString()?.trim().orEmpty()
            if (keyInput.isBlank()) return@setOnClickListener
            if (KeystoreManager.saveApiKey(this, keyInput, provider)) {
                AppPreferences.setProviderKeyInvalid(this, provider, false)
                etApiKey.text?.clear()
                isReplacing = false
                refreshUi()
                Toast.makeText(this, R.string.toast_key_saved, Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, R.string.ext_toast_save_failed, Toast.LENGTH_SHORT).show()
            }
        }
        findViewById<View>(R.id.btnReplaceKey).setOnClickListener {
            isReplacing = true
            refreshUi()
        }
        findViewById<View>(R.id.btnDeleteKey).setOnClickListener { showDeleteConfirmationDialog() }
    }

    private fun showDeleteConfirmationDialog() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.dialog_delete_key_title)
            .setMessage(getString(R.string.ext_dialog_delete_msg, providerName))
            .setPositiveButton(R.string.dialog_btn_delete) { _, _ ->
                KeystoreManager.deleteApiKey(this, provider)
                AppPreferences.setProviderKeyInvalid(this, provider, false)
                if (AppPreferences.getExternalProvider(this) == provider) {
                    AppPreferences.setExternalProvider(this, null)
                }
                isReplacing = false
                refreshUi()
                Toast.makeText(this, R.string.toast_key_deleted, Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun setupPresetSelection(savedInstanceState: Bundle?) {
        if (provider != ExternalProviders.OPENAI_COMPAT) {
            tvCompatInfo.visibility = View.GONE
            cardPreset.visibility = View.GONE
            return
        }
        tvCompatInfo.visibility = View.VISIBLE
        cardPreset.visibility = View.VISIBLE

        refreshPresetAndBaseUrlUi(
            preset = currentPreset(),
            savedBaseUrlText = savedInstanceState?.getString(STATE_BASE_URL_TEXT),
            savedBaseUrlError = savedInstanceState?.getString(STATE_BASE_URL_ERROR)
        )

        togglePreset.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (isProgrammaticPresetChange || !isChecked) return@addOnButtonCheckedListener
            val newPreset = if (checkedId == R.id.btnPresetOther) {
                AppPreferences.OPENAI_COMPAT_PRESET_OTHER
            } else {
                AppPreferences.OPENAI_COMPAT_PRESET_OPENAI
            }
            if (newPreset == currentPreset()) return@addOnButtonCheckedListener

            commitCustomModel(collapseIfBlank = false)
            AppPreferences.setOpenAiCompatPreset(this, newPreset)
            etCustomModel.clearFocus()
            etBaseUrl.clearFocus()
            tilBaseUrl.error = null
            refreshPresetAndBaseUrlUi(newPreset)
            refreshModelUi()
        }

        etBaseUrl.setOnFocusChangeListener { _, hasFocus ->
            if (!hasFocus) commitBaseUrl()
        }
        etBaseUrl.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                commitBaseUrl()
                etBaseUrl.clearFocus()
            }
            false
        }
    }

    private fun refreshPresetAndBaseUrlUi(
        preset: String,
        savedBaseUrlText: String? = null,
        savedBaseUrlError: String? = null
    ) {
        val checkedBtn = if (preset == AppPreferences.OPENAI_COMPAT_PRESET_OTHER) {
            R.id.btnPresetOther
        } else {
            R.id.btnPresetOpenAi
        }
        setPresetChecked(checkedBtn)
        if (preset == AppPreferences.OPENAI_COMPAT_PRESET_OTHER) {
            tilBaseUrl.error = savedBaseUrlError
            etBaseUrl.isEnabled = true
            etBaseUrl.setText(savedBaseUrlText ?: AppPreferences.getOpenAiCompatBaseUrl(this))
        } else {
            tilBaseUrl.error = null
            etBaseUrl.isEnabled = false
            etBaseUrl.setText(ExternalProviders.OPENAI_BASE_URL)
        }
    }

    private fun commitBaseUrl(): Boolean {
        if (!isOtherPreset()) return true
        val raw = etBaseUrl.text?.toString().orEmpty()
        if (raw.isBlank()) {
            AppPreferences.setOpenAiCompatBaseUrl(this, "")
            tilBaseUrl.error = null
            return true
        }
        val normalized = ExternalProviders.normalizeHttpsBaseUrl(raw)
        return if (normalized != null) {
            AppPreferences.setOpenAiCompatBaseUrl(this, normalized)
            tilBaseUrl.error = null
            true
        } else {
            tilBaseUrl.error = getString(R.string.ext_base_url_error)
            false
        }
    }

    private fun setupModelSelection(savedInstanceState: Bundle?) {
        val hasSavedCustomSelection = savedInstanceState?.containsKey(STATE_IS_CUSTOM_MODEL_SELECTED) == true
        refreshModelUi(
            savedCustomModelText = savedInstanceState?.getString(STATE_CUSTOM_MODEL_TEXT),
            savedIsCustomSelected = if (hasSavedCustomSelection) {
                savedInstanceState?.getBoolean(STATE_IS_CUSTOM_MODEL_SELECTED)
            } else {
                null
            }
        )
        rgModels.setOnCheckedChangeListener { _, checkedId ->
            if (isProgrammaticModelChange) return@setOnCheckedChangeListener
            when (checkedId) {
                R.id.rbPresetModel -> {
                    tilCustomModel.visibility = View.GONE
                    AppPreferences.setProviderModel(this, provider, null)
                }
                R.id.rbPresetModel2 -> {
                    tilCustomModel.visibility = View.GONE
                    presetModel2(provider)?.let { AppPreferences.setProviderModel(this, provider, it) }
                }
                R.id.rbCustomModel -> {
                    tilCustomModel.visibility = View.VISIBLE
                }
            }
        }
        etCustomModel.setOnFocusChangeListener { _, hasFocus -> if (!hasFocus) commitCustomModel(true) }
        etCustomModel.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                commitCustomModel(true)
                etCustomModel.clearFocus()
            }
            false
        }
    }

    private fun refreshModelUi(
        savedCustomModelText: String? = null,
        savedIsCustomSelected: Boolean? = null
    ) {
        val preset = presetModel(provider)
        val preset2 = presetModel2(provider)
        rbPresetModel.text = getString(R.string.ext_model_recommended_fmt, preset)
        if (preset2 != null) {
            rbPresetModel2.text = preset2
            rbPresetModel2.visibility = View.VISIBLE
        } else {
            rbPresetModel2.visibility = View.GONE
        }

        if (isOtherPreset()) {
            rgModels.visibility = View.GONE
            tilCustomModel.visibility = View.VISIBLE
            etCustomModel.setText(savedCustomModelText ?: AppPreferences.getProviderModel(this, provider).orEmpty())
            return
        }

        rgModels.visibility = View.VISIBLE
        val savedModel = AppPreferences.getProviderModel(this, provider)
        if (savedIsCustomSelected == true) {
            setModelChecked(R.id.rbCustomModel)
            tilCustomModel.visibility = View.VISIBLE
            etCustomModel.setText(savedCustomModelText ?: savedModel.orEmpty())
        } else if (savedModel == null || savedModel == preset) {
            setModelChecked(R.id.rbPresetModel)
            tilCustomModel.visibility = View.GONE
            etCustomModel.setText("")
        } else if (preset2 != null && savedModel == preset2) {
            setModelChecked(R.id.rbPresetModel2)
            tilCustomModel.visibility = View.GONE
            etCustomModel.setText("")
        } else {
            setModelChecked(R.id.rbCustomModel)
            tilCustomModel.visibility = View.VISIBLE
            etCustomModel.setText(savedCustomModelText ?: savedModel)
        }
    }

    private fun commitCustomModel(collapseIfBlank: Boolean) {
        val otherPreset = isOtherPreset()
        if (!otherPreset && rgModels.checkedRadioButtonId != R.id.rbCustomModel) return
        val custom = etCustomModel.text?.toString()?.trim().orEmpty()
        if (custom.isBlank()) {
            AppPreferences.setProviderModel(this, provider, null)
            if (collapseIfBlank && !otherPreset) {
                setModelChecked(R.id.rbPresetModel)
                tilCustomModel.visibility = View.GONE
            }
        } else {
            AppPreferences.setProviderModel(this, provider, custom)
        }
    }

    private fun setupTestConnection() {
        btnTestConnection.setOnClickListener {
            if (isTesting) return@setOnClickListener
            val key = KeystoreManager.getDecryptedApiKey(this, provider)
            if (key.isNullOrBlank()) {
                Toast.makeText(this, R.string.ext_toast_save_key_first, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (provider == ExternalProviders.OPENAI_COMPAT && isOtherPreset()) {
                if (!commitAndValidateOtherPresetSettings()) {
                    Toast.makeText(this, R.string.ext_toast_complete_settings, Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
            } else {
                commitCustomModel(collapseIfBlank = false)
            }
            val model = AppPreferences.getProviderModel(this, provider) ?: presetModel(provider)
            val baseUrl = if (isOtherPreset()) AppPreferences.getOpenAiCompatBaseUrl(this) else ExternalProviders.OPENAI_BASE_URL
            isTesting = true
            btnTestConnection.isEnabled = false
            lifecycleScope.launch {
                val result = if (provider == ExternalProviders.ANTHROPIC) {
                    AnthropicClient.testConnection(key, model)
                } else {
                    OpenAiCompatClient.testConnection(key, baseUrl, model)
                }
                isTesting = false
                refreshUi()
                result.onSuccess {
                    Toast.makeText(this@ProviderSettingsActivity, R.string.toast_test_connection_success, Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    val msg = when {
                        err !is GeminiApiException -> getString(R.string.gemini_err_unknown)
                        err.errorType == GeminiErrorType.SERVER_ERROR -> getString(R.string.ext_err_server, providerName)
                        else -> err.errorType.getMessage(this@ProviderSettingsActivity)
                    }
                    Toast.makeText(this@ProviderSettingsActivity, getString(R.string.toast_test_connection_failed, msg), Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun refreshUi() {
        val hasKey = KeystoreManager.hasApiKey(this, provider)
        setSwitchChecked(AppPreferences.getExternalProvider(this) == provider && hasKey)
        updateSwitchSummary()
        val showSaved = hasKey && !isReplacing
        tvKeySavedPill.visibility = if (showSaved) View.VISIBLE else View.GONE
        layoutKeyInput.visibility = if (showSaved) View.GONE else View.VISIBLE
        layoutKeySaved.visibility = if (showSaved) View.VISIBLE else View.GONE
        if (showSaved) tvMaskedKey.text = KeystoreManager.getMaskedApiKey(this, provider) ?: "••••••••"
        btnTestConnection.isEnabled = hasKey && !isReplacing && !isTesting
    }

    private fun setSwitchChecked(checked: Boolean) {
        isProgrammaticSwitchChange = true
        switchProvider.isChecked = checked
        isProgrammaticSwitchChange = false
    }

    private fun setPresetChecked(buttonId: Int) {
        isProgrammaticPresetChange = true
        togglePreset.check(buttonId)
        isProgrammaticPresetChange = false
    }

    private fun setModelChecked(radioId: Int) {
        isProgrammaticModelChange = true
        rgModels.check(radioId)
        isProgrammaticModelChange = false
    }

    private fun currentPreset(): String = AppPreferences.getOpenAiCompatPreset(this)

    private fun isOtherPreset(): Boolean =
        provider == ExternalProviders.OPENAI_COMPAT && currentPreset() == AppPreferences.OPENAI_COMPAT_PRESET_OTHER

    private fun updateSwitchSummary() {
        tvSwitchSummary.text = externalAiStateText(this, provider)
        tvSwitchSummary.setTextColor(ContextCompat.getColor(this, externalAiStateColorRes(this, provider)))
    }

    private fun providerNameRes(p: String): Int = when (p) {
        ExternalProviders.GEMINI -> R.string.provider_gemini
        ExternalProviders.ANTHROPIC -> R.string.provider_anthropic
        ExternalProviders.OPENAI_COMPAT -> R.string.provider_openai_compat
        else -> throw IllegalArgumentException("Unsupported provider: $p")
    }

    private fun presetModel(p: String): String = when (p) {
        ExternalProviders.ANTHROPIC -> "claude-haiku-5-5"
        ExternalProviders.OPENAI_COMPAT -> "gpt-6-luna"
        else -> throw IllegalArgumentException("Unsupported provider: $p")
    }

    private fun presetModel2(p: String): String? = when (p) {
        ExternalProviders.OPENAI_COMPAT -> "gpt-5.4-mini"
        else -> null
    }

    private fun enableDialogMsgRes(p: String): Int = when (p) {
        ExternalProviders.ANTHROPIC -> R.string.ext_dialog_anthropic_msg
        ExternalProviders.OPENAI_COMPAT -> if (currentPreset() == AppPreferences.OPENAI_COMPAT_PRESET_OTHER) {
            R.string.ext_dialog_other_msg
        } else {
            R.string.ext_dialog_openai_msg
        }
        else -> throw IllegalArgumentException("Unsupported provider: $p")
    }

    companion object {
        const val EXTRA_PROVIDER = "extra_provider"
        private const val STATE_IS_REPLACING = "state_is_replacing"
        private const val STATE_BASE_URL_TEXT = "state_base_url_text"
        private const val STATE_BASE_URL_ERROR = "state_base_url_error"
        private const val STATE_CUSTOM_MODEL_TEXT = "state_custom_model_text"
        private const val STATE_IS_CUSTOM_MODEL_SELECTED = "state_is_custom_model_selected"
    }
}
