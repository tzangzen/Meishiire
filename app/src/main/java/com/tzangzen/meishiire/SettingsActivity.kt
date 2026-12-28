package com.tzangzen.meishiire

import com.tzangzen.meishiire.util.EdgeToEdgeHelper
import com.tzangzen.meishiire.util.WebsiteUrls
import com.tzangzen.meishiire.util.limitContentWidth

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build

import androidx.activity.result.contract.ActivityResultContracts
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

import androidx.appcompat.widget.SwitchCompat
import com.tzangzen.meishiire.util.KeystoreManager
import com.google.mlkit.genai.prompt.GenerativeModel
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.common.FeatureStatus

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat

import android.app.Activity
import android.app.PendingIntent
import android.app.ProgressDialog
import android.content.Intent
import android.content.pm.LabeledIntent
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Bundle
import android.os.Parcelable
import android.service.chooser.ChooserAction
import android.view.MotionEvent
import android.view.View
import android.widget.TextView
import android.widget.Toast
import android.text.SpannableString
import android.text.Spanned
import android.text.TextPaint
import android.text.method.LinkMovementMethod
import android.text.style.ClickableSpan
import android.text.Annotation
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.tzangzen.meishiire.util.CardLanguageHelper
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import androidx.window.embedding.ActivityEmbeddingController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

import com.tzangzen.meishiire.ui.ExportPasswordDialog
import com.tzangzen.meishiire.ui.PasswordResult
import com.tzangzen.meishiire.util.ExportSecurityUtil
import com.tzangzen.meishiire.ui.ImportPasswordDialog
import com.tzangzen.meishiire.ui.ImportPasswordResult
import com.tzangzen.meishiire.util.FileCleanupUtil
import com.tzangzen.meishiire.util.ZipEncryptionUtil
import com.tzangzen.meishiire.util.ZipImportRoutingUtil
import com.tzangzen.meishiire.util.ZipProbeResult
import java.io.FileOutputStream
import java.io.IOException
import com.tzangzen.meishiire.util.SecurityCheckResult
import java.util.Arrays
import kotlinx.coroutines.CancellationException

class SettingsActivity : AppCompatActivity() {

    private var appIdClickCount = 0
    private var currentToast: Toast? = null

    private fun showSingleToast(message: CharSequence) {
        currentToast?.cancel()
        currentToast = Toast.makeText(this, message, Toast.LENGTH_SHORT)
        currentToast?.show()
    }

    private fun updateDebugEvaluationCardVisibility() {
        val cardDebugEval = findViewById<android.view.View>(R.id.cardDebugEvaluation) ?: return
        if (BuildConfig.DEBUG && AppPreferences.isDeveloperModeUnlocked(this)) {
            cardDebugEval.visibility = android.view.View.VISIBLE
            cardDebugEval.setOnClickListener {
                startActivity(android.content.Intent(this, PromptEvaluationActivity::class.java))
            }
        } else {
            cardDebugEval.visibility = android.view.View.GONE
            cardDebugEval.setOnClickListener(null)
        }
    }

    private var pendingCsvEncrypt: Boolean = false
    private var pendingCsvPassword: CharArray? = null
    private var pendingCsvEntryName: String? = null
    private var exportPwdDialog: ExportPasswordDialog? = null
    private var importPwdDialog: ImportPasswordDialog? = null
    private var backupProgressDialog: BackupProgressDialog? = null
    private var dialogHost: Activity? = null
    private var pendingBackupPassword: CharArray? = null

    private fun releaseDialogHost(host: Activity? = dialogHost) {
        if (host === dialogHost) {
            dialogHost = null
        }
        DialogHostActivity.release(host)
    }

    private suspend fun acquireOrReuseHost(existingHost: Activity?): Activity? {
        if (isFinishing || isDestroyed) {
            releaseDialogHost(existingHost)
            return null
        }
        if (existingHost != null && !existingHost.isFinishing && !existingHost.isDestroyed) {
            dialogHost = existingHost
            return existingHost
        }
        releaseDialogHost(existingHost)
        val host = DialogHostActivity.acquire(this)
        if (isFinishing || isDestroyed) {
            DialogHostActivity.release(host)
            return null
        }
        dialogHost = host
        return host
    }

    private fun showHostedAlert(host: Activity, builderAction: AlertDialog.Builder.() -> Unit) {
        if (isFinishing || isDestroyed || host.isFinishing || host.isDestroyed) {
            releaseDialogHost(host)
            return
        }
        AlertDialog.Builder(host)
            .apply(builderAction)
            .setOnDismissListener { releaseDialogHost(host) }
            .show()
    }

    private fun dismissProgressAndThen(
        progressDialog: BackupProgressDialog?,
        afterDismiss: () -> Unit
    ) {
        if (progressDialog != null) {
            progressDialog.dismiss {
                if (backupProgressDialog === progressDialog) {
                    backupProgressDialog = null
                }
                afterDismiss()
            }
        } else {
            afterDismiss()
        }
    }

    private fun clearPendingBackupPassword() {
        pendingBackupPassword?.let { Arrays.fill(it, '\u0000') }
        pendingBackupPassword = null
    }

    private fun clearPendingCsvPassword() {
        pendingCsvPassword?.let { Arrays.fill(it, '\u0000') }
        pendingCsvPassword = null
        pendingCsvEncrypt = false
        pendingCsvEntryName = null
    }

    private val settingsChoiceLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data.takeIf { result.resultCode == RESULT_OK } ?: return@registerForActivityResult
        val key = data.getStringExtra(SettingsChoiceActivity.EXTRA_KEY) ?: return@registerForActivityResult
        val index = data.getIntExtra(SettingsChoiceActivity.EXTRA_SELECTED_INDEX, -1)
        if (index >= 0) applyChoiceSelection(key, index)
    }

    private val exportEncryptedCsvLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri == null) {
            clearPendingCsvPassword()
            return@registerForActivityResult
        }
        val sec = ExportSecurityUtil.evaluateExportSecurity(pendingCsvEncrypt, pendingCsvPassword)
        when (sec) {
            is SecurityCheckResult.ProceedEncrypted -> {
                val pwd = sec.password.copyOf()
                lifecycleScope.launch {
                    try {
                        val dbHelper = MeishiDatabaseHelper(this@SettingsActivity)
                        val allCards = dbHelper.getAllMeishi()
                        if (allCards.isEmpty()) {
                            val ok = ExportSecurityUtil.safeDeleteDocument(this@SettingsActivity, uri)
                            if (!ok) {
                                Toast.makeText(this@SettingsActivity, R.string.dialog_export_pwd_cleanup_failed, Toast.LENGTH_LONG).show()
                            }
                            Toast.makeText(this@SettingsActivity, getString(R.string.toast_export_csv_empty), Toast.LENGTH_SHORT).show()
                            clearPendingCsvPassword()
                            return@launch
                        }
                        withContext(Dispatchers.IO) {
                            try {
                                val os = contentResolver.openOutputStream(uri) ?: throw IOException("openOutputStream returned null")
                                val entryName = pendingCsvEntryName ?: "Meishiire_Export.csv"
                                ZipEncryptionUtil.writeSingleEncryptedEntry(os, entryName, pwd) { entryStream ->
                                    CsvExportHelper.writeMeishiCsv(allCards, entryStream)
                                }
                            } finally {
                                clearPendingCsvPassword()
                                Arrays.fill(pwd, '\u0000')
                            }
                        }
                        val msg = getString(R.string.toast_export_csv_success, allCards.size)
                        Toast.makeText(this@SettingsActivity, msg, Toast.LENGTH_SHORT).show()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        val ok = ExportSecurityUtil.safeDeleteDocument(this@SettingsActivity, uri)
                        if (!ok) {
                            Toast.makeText(this@SettingsActivity, R.string.dialog_export_pwd_cleanup_failed, Toast.LENGTH_LONG).show()
                        }
                        Toast.makeText(this@SettingsActivity, getString(R.string.toast_export_csv_failed) + ": " + (e.message ?: ""), Toast.LENGTH_LONG).show()
                        clearPendingCsvPassword()
                    } finally {
                        Arrays.fill(pwd, '\u0000')
                    }
                }
            }
            else -> {
                lifecycleScope.launch {
                    val ok = ExportSecurityUtil.safeDeleteDocument(this@SettingsActivity, uri)
                    if (!ok) {
                        Toast.makeText(this@SettingsActivity, R.string.dialog_export_pwd_cleanup_failed, Toast.LENGTH_LONG).show()
                    }
                    Toast.makeText(this@SettingsActivity, R.string.dialog_export_pwd_aborted, Toast.LENGTH_SHORT).show()
                }
                clearPendingCsvPassword()
                return@registerForActivityResult
            }
        }
    }

    private val exportCsvLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        try {
            val dbHelper = MeishiDatabaseHelper(this)
            val allCards = dbHelper.getAllMeishi()
            if (allCards.isEmpty()) {
                android.widget.Toast.makeText(this, getString(R.string.toast_export_csv_empty), android.widget.Toast.LENGTH_SHORT).show()
                return@registerForActivityResult
            }
            contentResolver.openOutputStream(uri)?.use { os ->
                CsvExportHelper.writeMeishiCsv(allCards, os)
            }
            val msg = getString(R.string.toast_export_csv_success, allCards.size)
            android.widget.Toast.makeText(this, msg, android.widget.Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            android.widget.Toast.makeText(this, getString(R.string.toast_export_csv_failed) + ": " + (e.message ?: ""), android.widget.Toast.LENGTH_LONG).show()
        }
    }

    private lateinit var tvCurrentThemeSummary: TextView
    private lateinit var tvCurrentLanguageSummary: TextView
    private lateinit var tvCurrentCardLanguageSummary: TextView
    private lateinit var switchAiDirectImage: SwitchCompat
    private lateinit var tvAiDirectImageSummary: TextView

    private val selectCsvLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val probe = try {
                contentResolver.openInputStream(uri)?.use { raw ->
                    ZipEncryptionUtil.probeFormat(raw)
                } ?: ZipProbeResult.PLAIN
            } catch (_: Exception) {
                ZipProbeResult.PLAIN
            }

            if (probe == ZipProbeResult.PLAIN || probe == ZipProbeResult.ZIP_PLAIN) {
                lifecycleScope.launch {
                    BiometricLockManager.awaitUnlock(this@SettingsActivity)
                    if (isFinishing || isDestroyed) return@launch
                    val intent = Intent(this@SettingsActivity, CsvMappingActivity::class.java).apply {
                        putExtra("extra_csv_uri", uri.toString())
                    }
                    startActivity(intent)
                }
            } else if (probe == ZipProbeResult.ZIP_ENCRYPTED) {
                lifecycleScope.launch {
                    val host = DialogHostActivity.acquire(this@SettingsActivity)
                    if (isFinishing || isDestroyed) {
                        DialogHostActivity.release(host)
                        return@launch
                    }
                    dialogHost = host
                    var current: ImportPasswordDialog? = null
                    current = ImportPasswordDialog(
                        context = host,
                        coroutineScope = lifecycleScope,
                        onValidate = { pwd ->
                            contentResolver.openInputStream(uri)?.use { raw ->
                                ZipEncryptionUtil.validatePassword(raw, pwd)
                            } ?: com.tzangzen.meishiire.util.PasswordValidationResult.InvalidFormat(
                                com.tzangzen.meishiire.util.PasswordValidationResult.InvalidFormat.MSG_CORRUPTED_ARCHIVE
                            )
                        },
                        onResult = { result ->
                            if (importPwdDialog === current) {
                                importPwdDialog = null
                                releaseDialogHost(host)
                            }
                            if (result is ImportPasswordResult.Confirmed) {
                                lifecycleScope.launch {
                                    val tempDir = java.io.File(cacheDir, "temp_csv")
                                    if (!tempDir.exists()) tempDir.mkdirs()
                                    val tempCsvFile = java.io.File(tempDir, "temp_import_${System.currentTimeMillis()}.csv")
                                    var success = false
                                    try {
                                        val entryNames = mutableListOf<String>()
                                        withContext(Dispatchers.IO) {
                                            contentResolver.openInputStream(uri)?.use { raw ->
                                                ZipEncryptionUtil.forEachZipEntry(raw, result.password) { entryName, isDirectory, entryStream ->
                                                    entryNames.add(entryName)
                                                    if (!isDirectory && entryName.endsWith(".csv", ignoreCase = true)) {
                                                        FileOutputStream(tempCsvFile).use { fos ->
                                                            entryStream.copyTo(fos)
                                                        }
                                                    }
                                                    true
                                                }
                                            }
                                        }

                                        if (ZipImportRoutingUtil.isExactlyOneCsvEntry(entryNames) && tempCsvFile.exists()) {
                                            success = true
                                            val intent = Intent(this@SettingsActivity, CsvMappingActivity::class.java).apply {
                                                putExtra("extra_csv_uri", android.net.Uri.fromFile(tempCsvFile).toString())
                                                putExtra("extra_is_temp_file", true)
                                            }
                                            startActivity(intent)
                                        } else {
                                            tempCsvFile.delete()
                                            Toast.makeText(this@SettingsActivity, R.string.dialog_import_pwd_invalid, Toast.LENGTH_LONG).show()
                                        }
                                    } catch (e: CancellationException) {
                                        tempCsvFile.delete()
                                        throw e
                                    } catch (_: Exception) {
                                        tempCsvFile.delete()
                                        Toast.makeText(this@SettingsActivity, R.string.dialog_import_pwd_invalid, Toast.LENGTH_LONG).show()
                                    } finally {
                                        Arrays.fill(result.password, '\u0000')
                                    }
                                }
                            }
                        }
                    )
                    importPwdDialog = current
                    current.show()
                }
            }
        }
    }

    private val selectBackupZipLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val probe = try {
                contentResolver.openInputStream(uri)?.use { raw ->
                    ZipEncryptionUtil.probeFormat(raw)
                } ?: ZipProbeResult.PLAIN
            } catch (_: Exception) {
                ZipProbeResult.PLAIN
            }

            if (probe == ZipProbeResult.ZIP_ENCRYPTED) {
                lifecycleScope.launch {
                    val host = DialogHostActivity.acquire(this@SettingsActivity)
                    if (isFinishing || isDestroyed) {
                        DialogHostActivity.release(host)
                        return@launch
                    }
                    dialogHost = host
                    var current: ImportPasswordDialog? = null
                    current = ImportPasswordDialog(
                        context = host,
                        coroutineScope = lifecycleScope,
                        onValidate = { pwd ->
                            contentResolver.openInputStream(uri)?.use { raw ->
                                ZipEncryptionUtil.validatePassword(raw, pwd)
                            } ?: com.tzangzen.meishiire.util.PasswordValidationResult.InvalidFormat(
                                com.tzangzen.meishiire.util.PasswordValidationResult.InvalidFormat.MSG_CORRUPTED_ARCHIVE
                            )
                        },
                        onResult = { result ->
                            val isCurrent = (importPwdDialog === current)
                            if (isCurrent) {
                                importPwdDialog = null
                            }
                            if (result is ImportPasswordResult.Confirmed) {
                                clearPendingBackupPassword()
                                pendingBackupPassword = result.password
                                val pwdCopy = result.password.copyOf()
                                onBackupZipSelected(uri, pwdCopy, if (isCurrent) host else null)
                            } else if (isCurrent) {
                                releaseDialogHost(host)
                            }
                        }
                    )
                    importPwdDialog = current
                    current.show()
                }
            } else {
                clearPendingBackupPassword()
                onBackupZipSelected(uri, null, null)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_settings)
        val tempCsvDir = java.io.File(cacheDir, "temp_csv")
        FileCleanupUtil.deleteOlderThan(tempCsvDir, 24 * 60 * 60 * 1000L, System.currentTimeMillis())

        updateDebugEvaluationCardVisibility()

        val rootLayout = findViewById<android.view.View>(R.id.rootLayoutSettings) ?: findViewById(android.R.id.content)
        EdgeToEdgeHelper.applyEdgeToEdge(this, rootLayout, applyTopPadding = true, applyBottomPadding = true)

        val toolbar = findViewById<com.google.android.material.appbar.MaterialToolbar>(R.id.toolbarSettings)
        if (toolbar != null) {
            setSupportActionBar(toolbar)
            supportActionBar?.setDisplayHomeAsUpEnabled(true)
            toolbar.setNavigationOnClickListener { finish() }
            toolbar.limitContentWidth()
        }
        findViewById<android.widget.ScrollView>(R.id.scrollSettingsContent)?.getChildAt(0)?.limitContentWidth()

        val rowTheme = findViewById<View>(R.id.rowThemeSetting)
        val rowLanguage = findViewById<View>(R.id.rowLanguageSetting)
        val rowCardLanguage = findViewById<View>(R.id.rowCardLanguageSetting)
        val rowExternalGemini = findViewById<View>(R.id.rowExternalGemini)

        rowExternalGemini?.setOnClickListener {
            startActivity(Intent(this, ExternalAiListActivity::class.java))
        }
        val rowImportCsv = findViewById<View>(R.id.rowImportCsv)
        val rowCreateBackup = findViewById<View>(R.id.rowCreateBackup)
        val rowRestoreBackup = findViewById<View>(R.id.rowRestoreBackup)
        findViewById<TextView>(R.id.tvCreateBackupSummary).apply {
            text = buildAnnotatedLink(R.string.pref_create_backup_summary, "backup_guide", WebsiteUrls.url(this@SettingsActivity, WebsiteUrls.PAGE_BACKUP))
            // Consume touch only when tapping the link; pass everything else to parent row
            setOnTouchListener { _, event ->
                val action = event.actionMasked
                if (action != MotionEvent.ACTION_DOWN && action != MotionEvent.ACTION_UP) return@setOnTouchListener false
                val tvLayout = layout ?: return@setOnTouchListener false
                val x = event.x - totalPaddingLeft + scrollX
                val y = (event.y - totalPaddingTop + scrollY).toInt()
                val line = tvLayout.getLineForVertical(y)
                if (x < tvLayout.getLineLeft(line) || x > tvLayout.getLineRight(line)) return@setOnTouchListener false
                val off = tvLayout.getOffsetForHorizontal(line, x)
                val link = (text as? Spanned)?.getSpans(off, off, ClickableSpan::class.java)?.firstOrNull()
                    ?: return@setOnTouchListener false
                if (action == MotionEvent.ACTION_UP) link.onClick(this)
                true
            }
        }

        // Initialize biometric lock toggle
        val switchBiometric = findViewById<SwitchCompat?>(R.id.switchBiometricLock)
        if (switchBiometric != null) {
            val isCurrentlyEnabled = BiometricLockManager.isBiometricLockEnabled(this)
            switchBiometric.isChecked = isCurrentlyEnabled

            switchBiometric.setOnClickListener {
                val targetState = switchBiometric.isChecked
                if (targetState) {
                    if (!BiometricLockManager.isDeviceProtected(this)) {
                        android.widget.Toast.makeText(this, getString(R.string.biometric_error_none_enrolled), android.widget.Toast.LENGTH_LONG).show()
                        switchBiometric.isChecked = false
                        return@setOnClickListener
                    }
                    // Enabling: check hardware support
                    when (BiometricLockManager.canAuthenticate(this)) {
                        BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> {
                            Toast.makeText(this, getString(R.string.biometric_error_no_hardware), Toast.LENGTH_SHORT).show()
                            switchBiometric.isChecked = false
                        }
                        BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> {
                            Toast.makeText(this, getString(R.string.biometric_error_hw_unavailable), Toast.LENGTH_SHORT).show()
                            switchBiometric.isChecked = false
                        }
                        BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> {
                            Toast.makeText(this, getString(R.string.biometric_error_none_enrolled), Toast.LENGTH_LONG).show()
                            switchBiometric.isChecked = false
                        }
                        BiometricManager.BIOMETRIC_SUCCESS -> {
                            // Prompt authentication and save on success
                            promptBiometricEnrollmentVerification(switchBiometric)
                            updateBiometricTimeoutVisibility(true)
                            updatePinRowsVisibility()
                        }
                        else -> {
                            Toast.makeText(this, getString(R.string.biometric_error_hw_unavailable), Toast.LENGTH_SHORT).show()
                            switchBiometric.isChecked = false
                        }
                    }
                } else {
                    // Disabling app lock
                    val pinManager = AppPinManager.getInstance(this)
                    if (pinManager.isPinEnabled()) {
                        lifecycleScope.launch {
                            val host = acquireOrReuseHost(null) ?: run {
                                switchBiometric.isChecked = true
                                return@launch
                            }
                            showHostedAlert(host) {
                                setTitle(R.string.pin_disable_cascade_title)
                                setMessage(R.string.pin_disable_cascade_message)
                                setNegativeButton(android.R.string.cancel) { _, _ -> switchBiometric.isChecked = true }
                                setOnCancelListener { switchBiometric.isChecked = true }
                                setPositiveButton(android.R.string.ok) { _, _ ->
                                    BiometricLockManager.setBiometricLockEnabled(this@SettingsActivity, false)
                                    updateBiometricTimeoutVisibility(false)
                                    pinManager.onBiometricLockDisabled()
                                    updatePinRowsVisibility()
                                }
                            }
                        }
                    } else {
                        BiometricLockManager.setBiometricLockEnabled(this, false)
                        updateBiometricTimeoutVisibility(false)
                        updatePinRowsVisibility()
                    }
                }
            }
        }


                // Initialize secondary lock (PIN) toggle and change action
        updatePinRowsVisibility()

        findViewById<View>(R.id.rowAppPin)?.setOnClickListener {
            if (!BiometricLockManager.isBiometricLockEnabled(this)) return@setOnClickListener
            val pinManager = AppPinManager.getInstance(this)
            if (!pinManager.isPinEnabled()) {
                lifecycleScope.launch {
                    val host = acquireOrReuseHost(null) ?: return@launch
                    showHostedAlert(host) {
                        setTitle(R.string.pin_dialog_warn_title)
                        setMessage(R.string.pin_dialog_warn_message)
                        setNegativeButton(android.R.string.cancel, null)
                        setPositiveButton(R.string.pin_dialog_warn_positive) { _, _ ->
                            val intent = Intent(this@SettingsActivity, PinAuthActivity::class.java).apply {
                                putExtra(PinAuthActivity.EXTRA_MODE, PinAuthActivity.MODE_SETUP)
                            }
                            startActivityForResult(intent, 3001)
                        }
                    }
                }
            } else {
                val intent = Intent(this, PinAuthActivity::class.java).apply {
                    putExtra(PinAuthActivity.EXTRA_MODE, PinAuthActivity.MODE_VERIFY_OLD)
                }
                startActivityForResult(intent, 3002)
            }
        }

        findViewById<View>(R.id.rowChangePin)?.setOnClickListener {
            if (!BiometricLockManager.isBiometricLockEnabled(this)) return@setOnClickListener
            val intent = Intent(this, PinAuthActivity::class.java).apply {
                putExtra(PinAuthActivity.EXTRA_MODE, PinAuthActivity.MODE_VERIFY_OLD)
            }
            startActivityForResult(intent, 3003)
        }

        tvCurrentThemeSummary = findViewById(R.id.tvCurrentThemeSummary)
        tvCurrentLanguageSummary = findViewById(R.id.tvCurrentLanguageSummary)
        tvCurrentCardLanguageSummary = findViewById(R.id.tvCurrentCardLanguageSummary)

        updateThemeSummary()
        updateLanguageSummary()
        updateCardLanguageSummary()

        rowTheme.setOnClickListener { showThemeDialog() }
        rowLanguage.setOnClickListener { showLanguageDialog() }
        rowCardLanguage.setOnClickListener { showCardLanguageDialog() }


        switchAiDirectImage = findViewById(R.id.switchAiDirectImage)
        tvAiDirectImageSummary = findViewById(R.id.tvAiDirectImageSummary)
        val rowAiDirectImage = findViewById<View>(R.id.rowAiDirectImage)

        switchAiDirectImage.isChecked = AppPreferences.isAiDirectImageRead(this)
        switchAiDirectImage.setOnCheckedChangeListener { _, isChecked ->
            AppPreferences.setAiDirectImageRead(this, isChecked)
        }
        rowAiDirectImage?.setOnClickListener {
            if (switchAiDirectImage.isEnabled) {
                switchAiDirectImage.isChecked = !switchAiDirectImage.isChecked
            }
        }
        checkAiDirectImageAvailability()

        rowImportCsv.setOnClickListener {
            launchCsvImport()
        }

        findViewById<android.view.View>(R.id.rowExportCsv)?.setOnClickListener {
            val dbHelper = MeishiDatabaseHelper(this)
            val allCards = dbHelper.getAllMeishi()
            if (allCards.isEmpty()) {
                Toast.makeText(this, getString(R.string.toast_export_csv_empty), Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val dateStr = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
            val stem = "Meishiire_Export_${dateStr}"

            exportPwdDialog?.dismissAndClear()
            lifecycleScope.launch {
                val host = DialogHostActivity.acquire(this@SettingsActivity)
                if (isFinishing || isDestroyed) {
                    DialogHostActivity.release(host)
                    return@launch
                }
                dialogHost = host
                var current: ExportPasswordDialog? = null
                current = ExportPasswordDialog(host, isCsvMode = true) { result ->
                    if (exportPwdDialog === current) {
                        exportPwdDialog = null
                        releaseDialogHost(host)
                    }
                    when (result) {
                        is PasswordResult.NoEncryption -> {
                            pendingCsvEncrypt = false
                            clearPendingCsvPassword()
                            exportCsvLauncher.launch("${stem}.csv")
                        }
                        is PasswordResult.Encrypted -> {
                            pendingCsvEncrypt = true
                            pendingCsvPassword = result.password
                            pendingCsvEntryName = "${stem}.csv"
                            exportEncryptedCsvLauncher.launch("${stem}.zip")
                        }
                        is PasswordResult.Cancelled -> {
                            clearPendingCsvPassword()
                        }
                    }
                }
                exportPwdDialog = current
                current.show()
            }
        }


        rowCreateBackup.setOnClickListener {
            performCreateBackup()
        }

        rowRestoreBackup.setOnClickListener {
            selectBackupZipLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed", "*/*"))
        }
            setupBiometricTimeoutUI()
        setupAboutSection()
        pendingCsvEncrypt = savedInstanceState?.getBoolean(KEY_PENDING_CSV_ENCRYPT, false) ?: false
        cleanOldBackupCache()
        if (savedInstanceState == null && intent.getBooleanExtra(EXTRA_START_CSV_IMPORT, false)) {
            intent.removeExtra(EXTRA_START_CSV_IMPORT)
            launchCsvImport()
        }
    }

    private fun launchCsvImport() {
        selectCsvLauncher.launch(arrayOf("text/comma-separated-values", "text/csv", "application/csv", "*/*"))
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    private fun cleanOldBackupCache() {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val bDir = File(cacheDir, "backups")
                com.tzangzen.meishiire.util.FileCleanupUtil.deleteOlderThan(
                    dir = bDir,
                    maxAgeMillis = 24 * 60 * 60 * 1000L,
                    nowMillis = System.currentTimeMillis()
                )
            } catch (_: Throwable) {}
        }
    }

    private fun performCreateBackup() {
        cleanOldBackupCache()
        exportPwdDialog?.dismissAndClear()
        lifecycleScope.launch {
            val host = DialogHostActivity.acquire(this@SettingsActivity)
            if (isFinishing || isDestroyed) {
                DialogHostActivity.release(host)
                return@launch
            }
            dialogHost = host
            var current: ExportPasswordDialog? = null
            current = ExportPasswordDialog(host, isCsvMode = false) { result ->
                val isCurrent = (exportPwdDialog === current)
                if (isCurrent) {
                    exportPwdDialog = null
                }
                when (result) {
                    is PasswordResult.NoEncryption -> doExecuteBackup(null, if (isCurrent) host else null)
                    is PasswordResult.Encrypted -> doExecuteBackup(result.password, if (isCurrent) host else null)
                    is PasswordResult.Cancelled -> if (isCurrent) releaseDialogHost(host)
                }
            }
            exportPwdDialog = current
            current.show()
        }
    }

    private fun doExecuteBackup(password: CharArray?, existingHost: Activity? = null) {
        val job = lifecycleScope.launch {
            var host: Activity? = existingHost
            var progressDialog: BackupProgressDialog? = null
            var dismissHandled = false
            try {
                host = acquireOrReuseHost(existingHost) ?: return@launch
                val activeHost = host
                val dialog = BackupProgressDialog(activeHost)
                progressDialog = dialog
                backupProgressDialog = dialog
                dialog.show(R.string.backup_progress_title_backup)

                val timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"))
                val backupFileName = "Meishiire_Backup_$timestamp.zip"
                val bDir = File(cacheDir, "backups").apply { if (!exists()) mkdirs() }
                val destFile = File(bDir, backupFileName)

                val manifest = withContext(Dispatchers.IO) {
                    try {
                        BackupRestoreManager.createBackupZip(
                            this@SettingsActivity,
                            destFile,
                            onProgress = { stage, cur, total -> dialog.reportBackup(stage, cur, total) },
                            password = password
                        )
                    } finally {
                        password?.let { Arrays.fill(it, '\u0000') }
                    }
                }

                dismissHandled = true
                dismissProgressAndThen(dialog) {
                    releaseDialogHost(activeHost)
                    if (!isFinishing && !isDestroyed) {
                        Toast.makeText(
                            this@SettingsActivity,
                            getString(R.string.backup_success_toast, manifest.cardCount),
                            Toast.LENGTH_SHORT
                        ).show()
                        shareBackupFile(destFile, backupFileName)
                    }
                }
            } catch (e: CancellationException) {
                dismissHandled = true
                val h = host
                dismissProgressAndThen(progressDialog) {
                    releaseDialogHost(h)
                }
                throw e
            } catch (e: Exception) {
                dismissHandled = true
                val h = host
                val errMsg = e.message ?: ""
                dismissProgressAndThen(progressDialog) {
                    releaseDialogHost(h)
                    if (!isFinishing && !isDestroyed) {
                        Toast.makeText(
                            this@SettingsActivity,
                            getString(R.string.backup_fail_toast, errMsg),
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            } finally {
                password?.let { Arrays.fill(it, '\u0000') }
                if (!dismissHandled) {
                    progressDialog?.dismissNow()
                    if (backupProgressDialog === progressDialog) backupProgressDialog = null
                    releaseDialogHost(host)
                }
            }
        }
        job.invokeOnCompletion {
            password?.let { Arrays.fill(it, '\u0000') }
        }
    }

    private fun shareBackupFile(file: File, fileName: String) {
        val shareUri = FileProvider.getUriForFile(
            this,
            "${applicationContext.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/zip"
            putExtra(Intent.EXTRA_STREAM, shareUri)
            putExtra(Intent.EXTRA_SUBJECT, fileName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val saveIntent = Intent(this, BackupSaveActivity::class.java)
            .putExtra(BackupSaveActivity.EXTRA_FILE_PATH, file.absolutePath)
            .putExtra(BackupSaveActivity.EXTRA_FILE_NAME, fileName)
        val chooser = Intent.createChooser(shareIntent, getString(R.string.backup_share_title))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pendingIntent = PendingIntent.getActivity(
                this,
                0,
                saveIntent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val action = ChooserAction.Builder(
                Icon.createWithResource(this, R.drawable.ic_download),
                getString(R.string.backup_action_save_to),
                pendingIntent
            ).build()
            chooser.putExtra(Intent.EXTRA_CHOOSER_CUSTOM_ACTIONS, arrayOf(action))
        } else {
            chooser.putExtra(
                Intent.EXTRA_INITIAL_INTENTS,
                arrayOf<Parcelable>(
                    LabeledIntent(
                        saveIntent,
                        packageName,
                        R.string.backup_action_save_to,
                        R.mipmap.ic_launcher
                    )
                )
            )
        }
        startActivity(chooser)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_PENDING_CSV_ENCRYPT, pendingCsvEncrypt)
    }

    override fun onDestroy() {
        exportPwdDialog?.dismissAndClear()
        exportPwdDialog = null
        importPwdDialog?.dismissAndClear()
        importPwdDialog = null
        backupProgressDialog?.dismissNow()
        backupProgressDialog = null
        releaseDialogHost()
        clearPendingCsvPassword()
        clearPendingBackupPassword()
        if (isFinishing) {
            SettingsPlaceholderActivity.finishIfOpen()
            (application as? MeishiireApp)?.finishSettingsSubPages()
        }
        super.onDestroy()
    }

    private fun onBackupZipSelected(zipUri: Uri, passwordCopy: CharArray?, existingHost: Activity? = null) {
        val job = lifecycleScope.launch {
            var handedOff = false
            try {
                val manifest = withContext(Dispatchers.IO) {
                    BackupRestoreManager.validateAndReadManifest(this@SettingsActivity, zipUri, passwordCopy)
                }
                handedOff = true
                showRestoreModeDialog(zipUri, manifest, existingHost)
            } catch (e: VersionIncompatibleException) {
                clearPendingBackupPassword()
                val host = acquireOrReuseHost(existingHost) ?: return@launch
                handedOff = true
                showHostedAlert(host) {
                    setTitle(getString(R.string.restore_failed_title))
                    setMessage(getString(
                        R.string.restore_version_too_new,
                        e.dbVersion,
                        e.backupFormatVersion,
                        MeishiDatabaseHelper.DATABASE_VERSION,
                        BackupRestoreManager.CURRENT_BACKUP_FORMAT_VERSION
                    ))
                    setPositiveButton(android.R.string.ok, null)
                }
            } catch (e: com.tzangzen.meishiire.EncryptedBackupPasswordRequiredException) {
                clearPendingBackupPassword()
                Toast.makeText(this@SettingsActivity, R.string.dialog_export_pwd_aborted, Toast.LENGTH_LONG).show()
            } catch (e: CancellationException) {
                clearPendingBackupPassword()
                if (passwordCopy != null) {
                    throw e
                } else {
                    android.util.Log.w("SettingsActivity", "restore failed: " + e.javaClass.simpleName)
                    Toast.makeText(this@SettingsActivity, R.string.restore_invalid_file, Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                clearPendingBackupPassword()
                if (passwordCopy != null && (e is IOException || e is IllegalArgumentException)) {
                    Toast.makeText(this@SettingsActivity, R.string.dialog_import_pwd_invalid, Toast.LENGTH_LONG).show()
                } else {
                    android.util.Log.w("SettingsActivity", "restore failed: " + e.javaClass.simpleName)
                    Toast.makeText(this@SettingsActivity, R.string.restore_invalid_file, Toast.LENGTH_LONG).show()
                }
            } finally {
                passwordCopy?.let { Arrays.fill(it, '\u0000') }
                if (!handedOff) {
                    releaseDialogHost(existingHost)
                }
            }
        }
        job.invokeOnCompletion {
            passwordCopy?.let { Arrays.fill(it, '\u0000') }
        }
    }

    private fun showRestoreModeDialog(zipUri: Uri, manifest: BackupManifest, existingHost: Activity? = null) {
        val scanPwdCopy = pendingBackupPassword?.copyOf()
        val job = lifecycleScope.launch {
            var handedOff = false
            try {
                var scanFailed = false
                val pair = withContext(Dispatchers.IO) {
                    var count = 0
                    var hasImg = false
                    try {
                        val dbHelper = MeishiDatabaseHelper(this@SettingsActivity)
                        val db = dbHelper.readableDatabase
                        db.rawQuery("SELECT COUNT(*) FROM meishi", null).use { cursor ->
                            if (cursor.moveToFirst()) count = cursor.getInt(0)
                        }
                    } catch (_: Exception) {}

                    try {
                        contentResolver.openInputStream(zipUri)?.use { inputStream ->
                            ZipEncryptionUtil.forEachZipEntry(inputStream, scanPwdCopy) { entryName, isDirectory, _ ->
                                if (entryName.startsWith("images/") && !isDirectory) {
                                    hasImg = true
                                    false
                                } else {
                                    true
                                }
                            }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        if (scanPwdCopy != null) {
                            scanFailed = true
                        }
                    }
                    Pair(count, hasImg)
                }

                if (scanFailed) {
                    clearPendingBackupPassword()
                    Toast.makeText(this@SettingsActivity, R.string.dialog_import_pwd_invalid, Toast.LENGTH_LONG).show()
                    return@launch
                }

                val localCount = pair.first
                val hasImages = pair.second

                if (!isFinishing && !isDestroyed) {
                    val host = acquireOrReuseHost(existingHost) ?: return@launch
                    handedOff = true
                    RestoreModeSelectDialog(
                        context = host,
                        manifest = manifest,
                        localCardCount = localCount,
                        hasImagesInBackup = hasImages,
                        onSelectMerge = {
                            val restorePwd = pendingBackupPassword?.copyOf()
                            clearPendingBackupPassword()
                            executeRestoreWorkflow(zipUri, isOverwrite = false, password = restorePwd, existingHost = host)
                        },
                        onSelectOverwrite = {
                            val restorePwd = pendingBackupPassword?.copyOf()
                            clearPendingBackupPassword()
                            executeRestoreWorkflow(zipUri, isOverwrite = true, password = restorePwd, existingHost = host)
                        },
                        onDismissWithoutAction = {
                            clearPendingBackupPassword()
                            releaseDialogHost(host)
                        }
                    ).show()
                }
            } finally {
                if (!handedOff) {
                    releaseDialogHost(existingHost)
                }
            }
        }
        job.invokeOnCompletion {
            scanPwdCopy?.let { Arrays.fill(it, '\u0000') }
        }
    }

    private fun executeRestoreWorkflow(
        zipUri: Uri,
        isOverwrite: Boolean,
        password: CharArray? = null,
        existingHost: Activity? = null
    ) {
        val job = lifecycleScope.launch {
            var host: Activity? = existingHost
            var progressDialog: BackupProgressDialog? = null
            var dismissHandled = false
            try {
                host = acquireOrReuseHost(existingHost) ?: return@launch
                val activeHost = host
                val dialog = BackupProgressDialog(activeHost)
                progressDialog = dialog
                backupProgressDialog = dialog
                dialog.showRestore()

                val result = BackupRestoreManager.executeRestore(
                    this@SettingsActivity,
                    zipUri,
                    isOverwrite,
                    password = password,
                    onProgress = { s, c, t -> dialog.reportRestore(isOverwrite, s, c, t) },
                    onDuplicateReview = { active -> dialog.setCollapsed(active) },
                    dialogContext = activeHost
                )

                dismissHandled = true
                if (result.isAborted) {
                    dismissProgressAndThen(dialog) {
                        showHostedAlert(activeHost) {
                            setTitle(getString(R.string.restore_dialog_title))
                            setMessage(getString(R.string.restore_aborted_message))
                            setPositiveButton(android.R.string.ok, null)
                        }
                    }
                    return@launch
                }

                val summary = getString(
                    R.string.restore_success_message,
                    result.addedCount,
                    result.mergedCount,
                    result.skippedCount,
                    result.restoredPhotosCount
                )

                dismissProgressAndThen(dialog) {
                    showHostedAlert(activeHost) {
                        setTitle(getString(R.string.restore_success_title))
                        setMessage(summary)
                        setPositiveButton(getString(R.string.dialog_btn_done), null)
                    }
                }
            } catch (e: com.tzangzen.meishiire.EncryptedBackupPasswordRequiredException) {
                dismissHandled = true
                val h = host
                dismissProgressAndThen(progressDialog) {
                    releaseDialogHost(h)
                    if (!isFinishing && !isDestroyed) {
                        Toast.makeText(this@SettingsActivity, R.string.dialog_export_pwd_aborted, Toast.LENGTH_LONG).show()
                    }
                }
            } catch (e: CancellationException) {
                dismissHandled = true
                val h = host
                dismissProgressAndThen(progressDialog) {
                    releaseDialogHost(h)
                }
                throw e
            } catch (e: RestoreRollbackFailedException) {
                dismissHandled = true
                android.util.Log.w("SettingsActivity", "restore failed: " + e.javaClass.simpleName)
                val h = host
                val rescuePath = e.rescueFile?.absolutePath ?: ""
                dismissProgressAndThen(progressDialog) {
                    if (h != null) {
                        showHostedAlert(h) {
                            setTitle(getString(R.string.restore_failed_title))
                            setMessage(getString(R.string.restore_failed_rollback_failed, rescuePath))
                            setPositiveButton(android.R.string.ok, null)
                        }
                    }
                }
            } catch (e: Exception) {
                dismissHandled = true
                android.util.Log.w("SettingsActivity", "restore failed: " + e.javaClass.simpleName)
                val errNotice = getString(R.string.restore_failed_rollback)
                val h = host
                dismissProgressAndThen(progressDialog) {
                    if (h != null) {
                        showHostedAlert(h) {
                            setTitle(getString(R.string.restore_failed_title))
                            setMessage(errNotice)
                            setPositiveButton(android.R.string.ok, null)
                        }
                    }
                }
            } finally {
                password?.let { Arrays.fill(it, '\u0000') }
                if (!dismissHandled) {
                    progressDialog?.dismissNow()
                    if (backupProgressDialog === progressDialog) backupProgressDialog = null
                    releaseDialogHost(host)
                }
            }
        }
        job.invokeOnCompletion {
            password?.let { Arrays.fill(it, '\u0000') }
        }
    }

    private fun updateThemeSummary() {
        val currentMode = AppPreferences.getThemeMode(this)
        val summary = when (currentMode) {
            AppPreferences.THEME_LIGHT -> getString(R.string.theme_mode_light)
            AppPreferences.THEME_DARK -> getString(R.string.theme_mode_dark)
            else -> getString(R.string.theme_mode_system)
        }
        tvCurrentThemeSummary.text = summary
    }

    private fun updateLanguageSummary() {
        val currentTag = AppPreferences.getLanguageTag(this)
        val summary = when (currentTag) {
            AppPreferences.LANG_EN -> getString(R.string.lang_en)
            AppPreferences.LANG_JA -> getString(R.string.lang_ja)
            AppPreferences.LANG_ZH_HANS -> getString(R.string.lang_zh_hans)
            AppPreferences.LANG_ZH_HANT -> getString(R.string.lang_zh_hant)
            else -> getString(R.string.lang_system)
        }
        tvCurrentLanguageSummary.text = summary
    }

    private fun showSingleChoice(
        key: String, titleRes: Int, options: Array<String>, selectedIndex: Int,
        cancelRes: Int = android.R.string.cancel, useMaterialDialog: Boolean = false
    ) {
        if (ActivityEmbeddingController.getInstance(this).isActivityEmbedded(this)) {
            settingsChoiceLauncher.launch(Intent(this, SettingsChoiceActivity::class.java)
                .putExtra(SettingsChoiceActivity.EXTRA_KEY, key)
                .putExtra(SettingsChoiceActivity.EXTRA_TITLE_RES, titleRes)
                .putExtra(SettingsChoiceActivity.EXTRA_OPTIONS, options)
                .putExtra(SettingsChoiceActivity.EXTRA_SELECTED_INDEX, selectedIndex))
            return
        }
        val builder = if (useMaterialDialog) com.google.android.material.dialog.MaterialAlertDialogBuilder(this) else AlertDialog.Builder(this)
        builder.setTitle(titleRes)
            .setSingleChoiceItems(options, selectedIndex) { dialog, which -> applyChoiceSelection(key, which); dialog.dismiss() }
            .setNegativeButton(cancelRes, null)
            .show()
    }

    private fun applyChoiceSelection(key: String, index: Int) {
        when (key) {
            CHOICE_THEME -> {
                AppPreferences.setThemeMode(this, when (index) {
                    1 -> AppPreferences.THEME_LIGHT
                    2 -> AppPreferences.THEME_DARK
                    else -> AppPreferences.THEME_SYSTEM
                })
                updateThemeSummary()
            }
            CHOICE_LANGUAGE -> {
                AppPreferences.setLanguageTag(this, when (index) {
                    1 -> AppPreferences.LANG_EN
                    2 -> AppPreferences.LANG_JA
                    3 -> AppPreferences.LANG_ZH_HANS
                    4 -> AppPreferences.LANG_ZH_HANT
                    else -> AppPreferences.LANG_SYSTEM
                })
                updateLanguageSummary()
            }
            CHOICE_CARD_LANGUAGE -> {
                CardLanguageHelper.CHOICES.getOrNull(index)?.let {
                    CardLanguageHelper.setPreferredLanguage(this, it)
                    updateCardLanguageSummary()
                }
            }
            CHOICE_BIOMETRIC_TIMEOUT -> {
                BiometricLockManager.TIMEOUT_OPTIONS.getOrNull(index)?.let {
                    BiometricLockManager.setBiometricTimeoutSeconds(this, it)
                    findViewById<TextView?>(R.id.tvBiometricTimeoutValue)?.text = BiometricLockManager.getTimeoutLabel(this, it)
                }
            }
        }
    }

    private fun showThemeDialog() {
        val options = arrayOf(
            getString(R.string.theme_mode_system),
            getString(R.string.theme_mode_light),
            getString(R.string.theme_mode_dark)
        )
        val current = when (AppPreferences.getThemeMode(this)) {
            AppPreferences.THEME_LIGHT -> 1
            AppPreferences.THEME_DARK -> 2
            else -> 0
        }
        showSingleChoice(CHOICE_THEME, R.string.pref_theme_title, options, current, R.string.dialog_btn_cancel)
    }

    private fun updateCardLanguageSummary() {
        val currentCode = CardLanguageHelper.getStoredChoice(this)
        tvCurrentCardLanguageSummary.text = CardLanguageHelper.getLanguageLabel(this, currentCode)
    }

    private fun showCardLanguageDialog() {
        val langs = CardLanguageHelper.CHOICES
        val labels = langs.map { CardLanguageHelper.getLanguageLabel(this, it) }.toTypedArray()
        val currentCode = CardLanguageHelper.getStoredChoice(this)
        val selectedIdx = langs.indexOf(currentCode).let { if (it >= 0) it else 0 }
        showSingleChoice(CHOICE_CARD_LANGUAGE, R.string.pref_card_language_title, labels, selectedIdx, useMaterialDialog = true)
    }

    private fun showLanguageDialog() {
        val options = arrayOf(
            getString(R.string.lang_system),
            getString(R.string.lang_en),
            getString(R.string.lang_ja),
            getString(R.string.lang_zh_hans),
            getString(R.string.lang_zh_hant)
        )
        val current = when (AppPreferences.getLanguageTag(this)) {
            AppPreferences.LANG_EN -> 1
            AppPreferences.LANG_JA -> 2
            AppPreferences.LANG_ZH_HANS -> 3
            AppPreferences.LANG_ZH_HANT -> 4
            else -> 0
        }
        showSingleChoice(CHOICE_LANGUAGE, R.string.pref_display_language_title, options, current, R.string.dialog_btn_cancel)
    }


    private fun promptBiometricEnrollmentVerification(switchView: SwitchCompat) {
        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(this, executor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                BiometricLockManager.setBiometricLockEnabled(this@SettingsActivity, true)
                updatePinRowsVisibility()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                switchView.isChecked = false
                BiometricLockManager.setBiometricLockEnabled(this@SettingsActivity, false)
                updatePinRowsVisibility()
            }

            override fun onAuthenticationFailed() {
                super.onAuthenticationFailed()
            }
        })

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(getString(R.string.biometric_prompt_title))
            .setSubtitle(getString(R.string.biometric_prompt_subtitle))
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
            .build()

        prompt.authenticate(promptInfo)
    }


    private fun updateBiometricTimeoutVisibility(enabled: Boolean) {
        val rowTimeout = findViewById<android.view.View?>(R.id.rowBiometricTimeout)
        val divider = findViewById<android.view.View?>(R.id.dividerBiometricTimeout)
        val tvValue = findViewById<android.widget.TextView?>(R.id.tvBiometricTimeoutValue)
        rowTimeout?.isEnabled = enabled
        rowTimeout?.alpha = if (enabled) 1.0f else 0.4f
        divider?.alpha = if (enabled) 1.0f else 0.4f
        if (enabled && tvValue != null) {
            val seconds = BiometricLockManager.getBiometricTimeoutSeconds(this)
            tvValue.text = BiometricLockManager.getTimeoutLabel(this, seconds)
        }
    }

    private fun setupBiometricTimeoutUI() {
        val isEnabled = BiometricLockManager.isBiometricLockEnabled(this)
        updateBiometricTimeoutVisibility(isEnabled)

        val rowTimeout = findViewById<android.view.View?>(R.id.rowBiometricTimeout)

        rowTimeout?.setOnClickListener {
            if (!BiometricLockManager.isBiometricLockEnabled(this)) return@setOnClickListener

            val currentSeconds = BiometricLockManager.getBiometricTimeoutSeconds(this)
            val options = BiometricLockManager.TIMEOUT_OPTIONS
            val items = options.map { BiometricLockManager.getTimeoutLabel(this, it) }.toTypedArray()
            val selectedIndex = options.indexOf(currentSeconds).coerceAtLeast(0)
            showSingleChoice(CHOICE_BIOMETRIC_TIMEOUT, R.string.pref_biometric_timeout_title, items, selectedIndex)
        }
    }

    companion object {
        const val EXTRA_START_CSV_IMPORT = "extra_start_csv_import"
        private const val KEY_PENDING_CSV_ENCRYPT = "key_pending_csv_encrypt"
        private const val FEEDBACK_EMAIL = "info@meishiire.app"
        private const val CHOICE_THEME = "theme"
        private const val CHOICE_LANGUAGE = "language"
        private const val CHOICE_CARD_LANGUAGE = "card_language"
        private const val CHOICE_BIOMETRIC_TIMEOUT = "biometric_timeout"
    }

    private fun setupAboutSection() {
        val tvCategoryAbout = findViewById<android.widget.TextView?>(R.id.tvCategoryAbout)
        tvCategoryAbout?.setOnClickListener {
            openWebUrl(WebsiteUrls.url(this@SettingsActivity, WebsiteUrls.PAGE_HOME))
        }

        val tvAppId = findViewById<android.widget.TextView?>(R.id.tvAboutAppId)
        val tvVersion = findViewById<android.widget.TextView?>(R.id.tvAboutVersion)
        tvAppId?.text = BuildConfig.APPLICATION_ID
        tvVersion?.text = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"

        val rowAboutAppId = findViewById<View?>(R.id.rowAboutAppId)
        rowAboutAppId?.setOnClickListener {
            if (!BuildConfig.DEBUG) {
                return@setOnClickListener
            }
            if (AppPreferences.isDeveloperModeUnlocked(this)) {
                showSingleToast(getString(R.string.toast_dev_mode_already))
                return@setOnClickListener
            }
            if (appIdClickCount >= 10) {
                appIdClickCount = 0
            }
            appIdClickCount++
            if (appIdClickCount in 5..9) {
                val remaining = 10 - appIdClickCount
                val msg = resources.getQuantityString(R.plurals.toast_dev_mode_countdown, remaining, remaining)
                showSingleToast(msg)
            } else if (appIdClickCount >= 10) {
                AppPreferences.setDeveloperModeUnlocked(this, true)
                updateDebugEvaluationCardVisibility()
                showSingleToast(getString(R.string.toast_dev_mode_unlocked))
            }
        }

        // 1. Privacy policy
        val rowPrivacy = findViewById<View?>(R.id.rowAboutPrivacyPolicy)
        val tvPrivacyStatus = findViewById<android.widget.TextView?>(R.id.tvPrivacyPolicyStatus)
        if (WebsiteUrls.url(this, WebsiteUrls.PAGE_PRIVACY).isBlank()) {
            tvPrivacyStatus?.visibility = View.VISIBLE
            rowPrivacy?.setOnClickListener(null)
            rowPrivacy?.isClickable = false
        } else {
            tvPrivacyStatus?.visibility = View.GONE
            rowPrivacy?.isClickable = true
            rowPrivacy?.setOnClickListener {
                try {
                    val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(WebsiteUrls.url(this@SettingsActivity, WebsiteUrls.PAGE_PRIVACY)))
                    startActivity(browserIntent)
                } catch (e: Exception) {
                    Toast.makeText(this, "Unable to open browser", Toast.LENGTH_SHORT).show()
                }
            }
        }

        // 2. Open-source licenses
        val rowLicenses = findViewById<View?>(R.id.rowAboutLicenses)
        rowLicenses?.setOnClickListener {
            startActivity(Intent(this, OssLicensesActivity::class.java))
        }

        // 3. Feedback
        val rowFeedback = findViewById<View?>(R.id.rowAboutFeedback)
        rowFeedback?.setOnClickListener {
            handleFeedback()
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

    private fun buildAnnotatedLink(textResId: Int, annotationKey: String, url: String, extraSuffix: String? = null): CharSequence {
        val raw = getText(textResId)
        val fullText = if (extraSuffix != null) "$raw $extraSuffix" else raw
        val spannable = SpannableString(fullText)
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

    private fun handleFeedback() {
        val appVersion = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"
        val androidVersion = "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
        val deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}"
        val currentLocale = Locale.getDefault().toLanguageTag()

        val subject = getString(R.string.feedback_email_subject, BuildConfig.VERSION_NAME)
        val body = getString(
            R.string.feedback_email_body_template,
            appVersion,
            androidVersion,
            deviceModel,
            currentLocale
        )

        val emailIntent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:")
            putExtra(Intent.EXTRA_EMAIL, arrayOf(FEEDBACK_EMAIL))
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
        }

        try {
            startActivity(Intent.createChooser(emailIntent, getString(R.string.pref_about_feedback)))
        } catch (_: ActivityNotFoundException) {
            lifecycleScope.launch {
                val host = acquireOrReuseHost(null) ?: return@launch
                showHostedAlert(host) {
                    setTitle(R.string.feedback_no_client_title)
                    setMessage(getString(R.string.feedback_no_client_message, FEEDBACK_EMAIL))
                    setPositiveButton(R.string.action_copy_email) { _, _ ->
                        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("email", FEEDBACK_EMAIL))
                        Toast.makeText(this@SettingsActivity, R.string.toast_email_copied, Toast.LENGTH_SHORT).show()
                    }
                    setNegativeButton(android.R.string.cancel, null)
                }
            }
        }
    }

    private fun checkAiDirectImageAvailability() {
        lifecycleScope.launch(Dispatchers.IO) {
            val isAvailable = try {
                val model = Generation.getClient()
                val status = model.checkStatus()
                status == FeatureStatus.AVAILABLE
            } catch (_: Exception) {
                false
            }
            withContext(Dispatchers.Main) {
                if (!isFinishing && !isDestroyed) {
                    if (!isAvailable) {

                        switchAiDirectImage.isEnabled = false
                        switchAiDirectImage.isChecked = false
                        AppPreferences.setAiDirectImageRead(this@SettingsActivity, false)
                        tvAiDirectImageSummary.movementMethod = LinkMovementMethod.getInstance()
                        tvAiDirectImageSummary.text = buildAnnotatedLink(R.string.pref_ai_direct_image_unavailable_summary, "on_device", WebsiteUrls.url(this@SettingsActivity, WebsiteUrls.PAGE_ON_DEVICE_AI))
                        tvAiDirectImageSummary.setTextColor(ContextCompat.getColor(this@SettingsActivity, R.color.text_secondary))
                    } else {

                        switchAiDirectImage.isEnabled = true
                        tvAiDirectImageSummary.movementMethod = LinkMovementMethod.getInstance()
                        tvAiDirectImageSummary.text = buildAnnotatedLink(R.string.pref_ai_direct_image_summary, "on_device", WebsiteUrls.url(this@SettingsActivity, WebsiteUrls.PAGE_ON_DEVICE_AI))
                    }
                }
            }
        }
    }


    override fun onResume() {
        super.onResume()
        updateExternalAiSummary()
        updateDebugEvaluationCardVisibility()
    }

    override fun onTopResumedActivityChanged(isTopResumedActivity: Boolean) {
        if (isTopResumedActivity) {
            updateExternalAiSummary()
            updateDebugEvaluationCardVisibility()
        }
    }

    private fun updateExternalAiSummary() {
        val tvSummary = findViewById<TextView>(R.id.tvExternalAiSummary) ?: return
        val provider = AppPreferences.getExternalProvider(this)
        if (provider == null) {
            tvSummary.text = getString(R.string.external_ai_summary_none)
            tvSummary.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))
            return
        }
        val providerName = when (provider) {
            ExternalProviders.GEMINI -> getString(R.string.provider_gemini)
            ExternalProviders.ANTHROPIC -> getString(R.string.provider_anthropic)
            ExternalProviders.OPENAI_COMPAT -> getString(R.string.provider_openai_compat)
            else -> provider
        }
        tvSummary.text = getString(
            R.string.external_ai_summary_fmt,
            providerName,
            externalAiStateText(this, provider)
        )
        tvSummary.setTextColor(ContextCompat.getColor(this, externalAiStateColorRes(this, provider)))
    }

    private fun updatePinRowsVisibility() {
        val biometricEnabled = BiometricLockManager.isBiometricLockEnabled(this)
        val pinManager = AppPinManager.getInstance(this)
        val pinEnabled = pinManager.isPinEnabled()

        val divider = findViewById<View>(R.id.dividerPinLock)
        val rowPin = findViewById<View>(R.id.rowAppPin)
        val switchPin = findViewById<androidx.appcompat.widget.SwitchCompat>(R.id.switchAppPin)
        val rowChange = findViewById<View>(R.id.rowChangePin)

        divider?.visibility = View.VISIBLE
        rowPin?.visibility = View.VISIBLE
        switchPin?.isChecked = pinEnabled
        rowChange?.visibility = if (pinEnabled) View.VISIBLE else View.GONE

        val alpha = if (biometricEnabled) 1.0f else 0.4f
        divider?.alpha = alpha
        rowPin?.isEnabled = biometricEnabled
        rowPin?.alpha = alpha
        rowChange?.isEnabled = biometricEnabled
        rowChange?.alpha = alpha
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        when (requestCode) {
            3001 -> updatePinRowsVisibility()
            3002 -> {
                if (resultCode == PinAuthActivity.RESULT_VERIFIED) {
                    AppPinManager.getInstance(this).onBiometricLockDisabled()
                    updatePinRowsVisibility()
                }
            }
            3003 -> {
                if (resultCode == PinAuthActivity.RESULT_VERIFIED) {
                    val intent = Intent(this, PinAuthActivity::class.java).apply {
                        putExtra(PinAuthActivity.EXTRA_MODE, PinAuthActivity.MODE_SETUP)
                    }
                    startActivityForResult(intent, 3001)
                }
            }
        }
    }

}
