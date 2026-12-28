package com.tzangzen.meishiire

import com.tzangzen.meishiire.util.EdgeToEdgeHelper

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import com.google.android.material.button.MaterialButton
import com.google.android.material.floatingactionbutton.FloatingActionButton
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.window.embedding.ActivityEmbeddingController
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.Collator
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

import com.tzangzen.meishiire.ui.ExportPasswordDialog
import com.tzangzen.meishiire.ui.PasswordResult
import com.tzangzen.meishiire.util.CardSearch
import com.tzangzen.meishiire.util.ExportSecurityUtil
import com.tzangzen.meishiire.util.SecurityCheckResult
import com.tzangzen.meishiire.util.ZipEncryptionUtil
import java.io.IOException
import java.util.Arrays
import kotlinx.coroutines.CancellationException

class MainActivity : AppCompatActivity() {
    private var selectedTagFilter: String? = null

    private lateinit var dbHelper: MeishiDatabaseHelper
    private lateinit var adapter: MeishiAdapter
    private var allCards: List<Meishi> = emptyList()
    private val cardUpdatedListener: () -> Unit = { loadData() }

    private lateinit var layoutNormalHeader: LinearLayout
    private lateinit var layoutSearchHeader: LinearLayout
    private lateinit var layoutSelectionHeader: LinearLayout

    private lateinit var btnSearch: ImageButton
    private lateinit var btnSearchBack: ImageButton
    private lateinit var btnSearchClear: ImageButton
    private lateinit var etSearch: EditText
    private lateinit var tvEmpty: TextView
    private lateinit var scrollEmptyGuide: ScrollView
    private lateinit var rvMeishiList: RecyclerView

    private lateinit var btnSelectionClose: ImageButton
    private lateinit var tvSelectionTitle: TextView
    private lateinit var btnSelectionToggleAll: MaterialButton
    private lateinit var btnSelectionExport: ImageButton
    private lateinit var btnSelectionDelete: ImageButton

    private var isSearchExpanded: Boolean = false
    private var currentSearchQuery: String = ""

    private var pendingBatchCsvEncrypt: Boolean = false
    private var pendingBatchCsvPassword: CharArray? = null
    private var pendingBatchCsvEntryName: String? = null
    private var pendingBatchZipEncrypt: Boolean = false
    private var pendingBatchZipPassword: CharArray? = null
    private var exportPwdDialog: ExportPasswordDialog? = null
    private var backupProgressDialog: BackupProgressDialog? = null
    private var dialogHost: Activity? = null

    private fun releaseDialogHost(host: Activity? = dialogHost) {
        if (host === dialogHost) {
            dialogHost = null
        }
        DialogHostActivity.release(host)
    }

    private fun clearPendingBatchCsvPassword() {
        pendingBatchCsvPassword?.let { Arrays.fill(it, '\u0000') }
        pendingBatchCsvPassword = null
        pendingBatchCsvEncrypt = false
        pendingBatchCsvEntryName = null
    }

    private fun clearPendingBatchZipPassword() {
        pendingBatchZipPassword?.let { Arrays.fill(it, '\u0000') }
        pendingBatchZipPassword = null
        pendingBatchZipEncrypt = false
    }

    // Batch export CSV
    private val exportBatchCsvLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri == null) { clearPendingBatchCsvPassword(); return@registerForActivityResult }
        val selectedCards = adapter.getCurrentList().filter { adapter.selectedIds.contains(it.id) }
        if (selectedCards.isEmpty()) return@registerForActivityResult

        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    contentResolver.openOutputStream(uri)?.use { os ->
                        CsvExportHelper.writeMeishiCsv(selectedCards, os)
                    }
                }
                Toast.makeText(
                    this@MainActivity,
                    getString(R.string.batch_export_csv_success, selectedCards.size),
                    Toast.LENGTH_SHORT
                ).show()
                exitSelectionMode()
            } catch (e: Exception) {
                Toast.makeText(
                    this@MainActivity,
                    getString(R.string.toast_export_csv_failed) + ": " + (e.message ?: ""),
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    // Batch export encrypted CSV (single-entry ZIP)
    private val exportBatchEncryptedCsvLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri == null) { clearPendingBatchCsvPassword(); return@registerForActivityResult }
        val sec = ExportSecurityUtil.evaluateExportSecurity(pendingBatchCsvEncrypt, pendingBatchCsvPassword)
        when (sec) {
            is SecurityCheckResult.ProceedEncrypted -> {
                val pwd = sec.password.copyOf()
                val cards = adapter.getCurrentList().filter { adapter.selectedIds.contains(it.id) }
                if (cards.isEmpty()) {
                    lifecycleScope.launch {
                        if (!ExportSecurityUtil.safeDeleteDocument(this@MainActivity, uri)) {
                            Toast.makeText(this@MainActivity, R.string.dialog_export_pwd_cleanup_failed, Toast.LENGTH_LONG).show()
                        }
                    }
                    Arrays.fill(pwd, '\u0000')
                    clearPendingBatchCsvPassword()
                    return@registerForActivityResult
                }
                lifecycleScope.launch {
                    try {
                        withContext(Dispatchers.IO) {
                            try {
                                val os = contentResolver.openOutputStream(uri) ?: throw IOException("openOutputStream returned null")
                                val entry = pendingBatchCsvEntryName ?: "meishiire_batch.csv"
                                ZipEncryptionUtil.writeSingleEncryptedEntry(os, entry, pwd) { CsvExportHelper.writeMeishiCsv(cards, it) }
                            } finally {
                                clearPendingBatchCsvPassword()
                                Arrays.fill(pwd, '\u0000')
                            }
                        }
                        Toast.makeText(this@MainActivity, getString(R.string.batch_export_csv_success, cards.size), Toast.LENGTH_SHORT).show()
                        exitSelectionMode()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        val ok = ExportSecurityUtil.safeDeleteDocument(this@MainActivity, uri)
                        if (!ok) Toast.makeText(this@MainActivity, R.string.dialog_export_pwd_cleanup_failed, Toast.LENGTH_LONG).show()
                        Toast.makeText(this@MainActivity, getString(R.string.toast_export_csv_failed) + ": " + (e.message ?: ""), Toast.LENGTH_LONG).show()
                        clearPendingBatchCsvPassword()
                    } finally {
                        Arrays.fill(pwd, '\u0000')
                    }
                }
            }
            else -> {
                lifecycleScope.launch {
                    val ok = ExportSecurityUtil.safeDeleteDocument(this@MainActivity, uri)
                    if (!ok) Toast.makeText(this@MainActivity, R.string.dialog_export_pwd_cleanup_failed, Toast.LENGTH_LONG).show()
                    Toast.makeText(this@MainActivity, R.string.dialog_export_pwd_aborted, Toast.LENGTH_SHORT).show()
                }
                clearPendingBatchCsvPassword()
                return@registerForActivityResult
            }
        }
    }

    // Batch export ZIP (closed-loop relations, optional encryption)
    private val exportBatchZipLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri == null) { clearPendingBatchZipPassword(); return@registerForActivityResult }
        val isEnc = pendingBatchZipEncrypt
        val targetIds = adapter.selectedIds.toSet()
        if (targetIds.isEmpty()) {
            if (isEnc) lifecycleScope.launch {
                if (!ExportSecurityUtil.safeDeleteDocument(this@MainActivity, uri)) {
                    Toast.makeText(this@MainActivity, R.string.dialog_export_pwd_cleanup_failed, Toast.LENGTH_LONG).show()
                }
            }
            clearPendingBatchZipPassword(); return@registerForActivityResult
        }
        val sec = ExportSecurityUtil.evaluateExportSecurity(isEnc, pendingBatchZipPassword)
        if (isEnc && sec !is SecurityCheckResult.ProceedEncrypted) {
            lifecycleScope.launch {
                val ok = ExportSecurityUtil.safeDeleteDocument(this@MainActivity, uri)
                if (!ok) Toast.makeText(this@MainActivity, R.string.dialog_export_pwd_cleanup_failed, Toast.LENGTH_LONG).show()
                Toast.makeText(this@MainActivity, R.string.dialog_export_pwd_aborted, Toast.LENGTH_SHORT).show()
            }
            clearPendingBatchZipPassword(); return@registerForActivityResult
        }
        val pwd = if (sec is SecurityCheckResult.ProceedEncrypted) sec.password.copyOf() else null
        val job = lifecycleScope.launch {
            var host: Activity? = null
            var progressDialog: BackupProgressDialog? = null
            var dismissHandled = false
            try {
                host = DialogHostActivity.acquire(this@MainActivity)
                if (isFinishing || isDestroyed) {
                    DialogHostActivity.release(host)
                    host = null
                    clearPendingBatchZipPassword()
                    return@launch
                }
                val activeHost = host
                dialogHost = activeHost
                val dialog = BackupProgressDialog(activeHost)
                progressDialog = dialog
                backupProgressDialog = dialog
                dialog.show(R.string.backup_progress_title_batch)
                withContext(Dispatchers.IO) {
                    val tempZip = File(cacheDir, "temp_batch_${System.currentTimeMillis()}.zip")
                    try {
                        BackupRestoreManager.createBackupZip(
                            this@MainActivity,
                            tempZip,
                            targetIds,
                            onProgress = { stage, cur, total -> dialog.reportBackup(stage, cur, total) },
                            password = pwd
                        )
                        val os = contentResolver.openOutputStream(uri)
                        if (os != null) {
                            os.use { tempZip.inputStream().use { input -> input.copyTo(os) } }
                        } else if (isEnc) {
                            throw IOException("openOutputStream returned null")
                        }
                    } finally {
                        if (tempZip.exists()) tempZip.delete()
                        clearPendingBatchZipPassword()
                        pwd?.let { Arrays.fill(it, '\u0000') }
                    }
                }
                dismissHandled = true
                dialog.dismiss {
                    if (backupProgressDialog === dialog) backupProgressDialog = null
                    releaseDialogHost(activeHost)
                    if (!isFinishing && !isDestroyed) {
                        Toast.makeText(this@MainActivity, getString(R.string.batch_export_zip_success, targetIds.size), Toast.LENGTH_SHORT).show()
                        exitSelectionMode()
                    }
                }
            } catch (e: CancellationException) {
                dismissHandled = true
                val d = progressDialog
                val h = host
                if (d != null) {
                    d.dismiss {
                        if (backupProgressDialog === d) backupProgressDialog = null
                        releaseDialogHost(h)
                    }
                } else {
                    releaseDialogHost(h)
                }
                throw e
            } catch (e: Exception) {
                if (isEnc) {
                    val ok = ExportSecurityUtil.safeDeleteDocument(this@MainActivity, uri)
                    if (!ok) Toast.makeText(this@MainActivity, R.string.dialog_export_pwd_cleanup_failed, Toast.LENGTH_LONG).show()
                }
                clearPendingBatchZipPassword()
                dismissHandled = true
                val d = progressDialog
                val h = host
                val errMsg = e.message ?: ""
                if (d != null) {
                    d.dismiss {
                        if (backupProgressDialog === d) backupProgressDialog = null
                        releaseDialogHost(h)
                        if (!isFinishing && !isDestroyed) {
                            Toast.makeText(this@MainActivity, getString(R.string.batch_export_failed, errMsg), Toast.LENGTH_LONG).show()
                        }
                    }
                } else {
                    releaseDialogHost(h)
                    if (!isFinishing && !isDestroyed) {
                        Toast.makeText(this@MainActivity, getString(R.string.batch_export_failed, errMsg), Toast.LENGTH_LONG).show()
                    }
                }
            } finally {
                pwd?.let { Arrays.fill(it, '\u0000') }
                if (!dismissHandled) {
                    progressDialog?.dismissNow()
                    if (backupProgressDialog === progressDialog) backupProgressDialog = null
                    releaseDialogHost(host)
                }
            }
        }
        job.invokeOnCompletion {
            pwd?.let { Arrays.fill(it, '\u0000') }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashCatcher.init(this)
        CrashCatcher.checkAndShowCrashDialog(this)
        setContentView(R.layout.activity_main)

        // Edge-to-edge: pad root for status bar and inset FAB above navigation bar
        val rootLayout = findViewById<android.view.View>(R.id.rootLayoutMain) ?: findViewById(android.R.id.content)
        val fabAdd = findViewById<android.view.View>(R.id.btnAddMeishi)
        EdgeToEdgeHelper.applyEdgeToEdge(this, rootLayout, applyTopPadding = true, applyBottomPadding = true)
        if (fabAdd != null) {
            EdgeToEdgeHelper.applyBottomInsetMargin(fabAdd)
        }

        dbHelper = MeishiDatabaseHelper(this)

        layoutNormalHeader = findViewById(R.id.layoutNormalHeader)
        layoutSearchHeader = findViewById(R.id.layoutSearchHeader)
        layoutSelectionHeader = findViewById(R.id.layoutSelectionHeader)

        btnSearch = findViewById(R.id.btnSearch)
        btnSearchBack = findViewById(R.id.btnSearchBack)
        btnSearchClear = findViewById(R.id.btnSearchClear)
        etSearch = findViewById(R.id.etSearch)
        tvEmpty = findViewById(R.id.tvEmpty)
        scrollEmptyGuide = findViewById(R.id.scrollEmptyGuide)
        rvMeishiList = findViewById(R.id.rvMeishiList)

        btnSelectionClose = findViewById(R.id.btnSelectionClose)
        tvSelectionTitle = findViewById(R.id.tvSelectionTitle)
        btnSelectionToggleAll = findViewById(R.id.btnSelectionToggleAll)
        btnSelectionExport = findViewById(R.id.btnSelectionExport)
        btnSelectionDelete = findViewById(R.id.btnSelectionDelete)

        val btnAddMeishi = findViewById<FloatingActionButton>(R.id.btnAddMeishi)
        val ivSettings = findViewById<ImageButton>(R.id.ivSettings)
        val btnSort = findViewById<ImageButton>(R.id.btnSort)

        rvMeishiList.layoutManager = LinearLayoutManager(this)
        adapter = MeishiAdapter(
            meishiList = emptyList(),
            onItemClick = { meishi ->
                val intent = Intent(this, MeishiDetailActivity::class.java).apply {
                    putExtra("extra_meishi_id", meishi.id)
                }
                startActivity(intent)
            },
            onItemLongClick = { meishi ->
                enterSelectionMode(meishi.id)
            },
            onSelectionChanged = { count ->
                updateSelectionHeader(count)
            }
        )
        rvMeishiList.adapter = adapter

        btnAddMeishi.setOnClickListener {
            val intent = Intent(this, AddMeishiActivity::class.java)
            startActivity(intent)
        }

        findViewById<Button>(R.id.btnEmptyGuideAdd).setOnClickListener {
            startActivity(Intent(this, AddMeishiActivity::class.java))
        }

        findViewById<Button>(R.id.btnEmptyGuideImportCsv).setOnClickListener {
            val intent = Intent(this, SettingsActivity::class.java)
                .putExtra(SettingsActivity.EXTRA_START_CSV_IMPORT, true)
            if (ActivityEmbeddingController.getInstance(this).isActivityEmbedded(this)) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            }
            startActivity(intent)
        }

        ivSettings.setOnClickListener {
            val intent = Intent(this, SettingsActivity::class.java)
            if (ActivityEmbeddingController.getInstance(this).isActivityEmbedded(this)) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        }

        btnSort.setOnClickListener {
            showSortDialog()
        }

        // Search bar expand and collapse handlers
        btnSearch.setOnClickListener {
            setSearchExpanded(true, requestFocus = true)
        }

        btnSearchBack.setOnClickListener {
            collapseSearch()
        }

        btnSearchClear.setOnClickListener {
            etSearch.setText("")
        }

        etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                currentSearchQuery = s?.toString()?.trim() ?: ""
                btnSearchClear.visibility = if (currentSearchQuery.isNotEmpty()) View.VISIBLE else View.GONE
                applyFilterAndSort()
            }
        })

        // Multi-select mode handlers
        btnSelectionClose.setOnClickListener {
            exitSelectionMode()
        }

        btnSelectionToggleAll.setOnClickListener {
            val currentVisible = adapter.getCurrentList()
            if (adapter.selectedIds.size >= currentVisible.size && currentVisible.isNotEmpty()) {
                adapter.deselectAll()
            } else {
                adapter.selectAll(currentVisible.map { it.id })
            }
        }

        btnSelectionExport.setOnClickListener { view ->
            showBatchExportMenu(view)
        }

        btnSelectionDelete.setOnClickListener {
            val count = adapter.selectedIds.size
            if (count == 0) {
                Toast.makeText(this, getString(R.string.batch_selected_count, 0), Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            confirmBatchDelete(count)
        }

        // Back button priority: selection mode > search mode > system back
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    adapter.isSelectionMode -> {
                        exitSelectionMode()
                    }
                    isSearchExpanded -> {
                        collapseSearch()
                    }
                    else -> {
                        isEnabled = false
                        onBackPressedDispatcher.onBackPressed()
                        isEnabled = true
                    }
                }
            }
        })

        // Restore saved UI state
        if (savedInstanceState != null) {
            isSearchExpanded = savedInstanceState.getBoolean(KEY_IS_SEARCH_EXPANDED, false)
            pendingBatchCsvEncrypt = savedInstanceState.getBoolean(KEY_PENDING_BATCH_CSV_ENCRYPT, false)
            pendingBatchZipEncrypt = savedInstanceState.getBoolean(KEY_PENDING_BATCH_ZIP_ENCRYPT, false)
            currentSearchQuery = savedInstanceState.getString(KEY_SEARCH_QUERY, "")
            selectedTagFilter = savedInstanceState.getString(KEY_SELECTED_TAG, null)

            if (isSearchExpanded) {
                setSearchExpanded(true, requestFocus = false)
                etSearch.setText(currentSearchQuery)
            }
        }

        MeishiDetailActivity.onCardUpdated = cardUpdatedListener
    }

    override fun onResume() {
        super.onResume()
        loadData()
    }

    override fun onTopResumedActivityChanged(isTopResumedActivity: Boolean) {
        if (isTopResumedActivity && ::adapter.isInitialized) {
            loadData()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_IS_SEARCH_EXPANDED, isSearchExpanded)
        outState.putString(KEY_SEARCH_QUERY, currentSearchQuery)
        outState.putString(KEY_SELECTED_TAG, selectedTagFilter)
        outState.putBoolean(KEY_PENDING_BATCH_CSV_ENCRYPT, pendingBatchCsvEncrypt)
        outState.putBoolean(KEY_PENDING_BATCH_ZIP_ENCRYPT, pendingBatchZipEncrypt)
    }

    override fun onDestroy() {
        if (MeishiDetailActivity.onCardUpdated === cardUpdatedListener) {
            MeishiDetailActivity.onCardUpdated = null
        }
        exportPwdDialog?.dismissAndClear()
        exportPwdDialog = null
        backupProgressDialog?.dismissNow()
        backupProgressDialog = null
        releaseDialogHost()
        clearPendingBatchCsvPassword()
        clearPendingBatchZipPassword()
        super.onDestroy()
    }

    private fun loadData() {
        allCards = dbHelper.getAllMeishi()
        updateTagFilterBar(allCards)
        applyFilterAndSort()
    }

    private fun applyFilterAndSort() {
        val filtered = allCards.filter { meishi ->
            val matchTag = if (selectedTagFilter != null) {
                meishi.tags.contains(selectedTagFilter)
            } else {
                true
            }

            val matchQuery = CardSearch.matches(meishi, currentSearchQuery)

            matchTag && matchQuery
        }

        val sortOrder = AppPreferences.getSortOrder(this)
        val sorted = when (sortOrder) {
            AppPreferences.SORT_COMPANY -> {
                val collator = Collator.getInstance(Locale.JAPANESE)
                filtered.sortedWith { a, b -> collator.compare(a.company, b.company) }
            }
            AppPreferences.SORT_NAME_READING -> {
                val collator = Collator.getInstance(Locale.JAPANESE)
                filtered.sortedWith { a, b ->
                    val readingA = (a.lastNameKana + a.firstNameKana).ifEmpty { a.lastName + a.firstName }
                    val readingB = (b.lastNameKana + b.firstNameKana).ifEmpty { b.lastName + b.firstName }
                    collator.compare(readingA, readingB)
                }
            }
            else -> {
                filtered.sortedByDescending { it.createdAt }
            }
        }

        adapter.updateData(sorted)

        when {
            allCards.isEmpty() -> {
                scrollEmptyGuide.visibility = View.VISIBLE
                tvEmpty.visibility = View.GONE
                rvMeishiList.visibility = View.GONE
            }
            sorted.isEmpty() -> {
                scrollEmptyGuide.visibility = View.GONE
                tvEmpty.visibility = View.VISIBLE
                rvMeishiList.visibility = View.GONE
            }
            else -> {
                scrollEmptyGuide.visibility = View.GONE
                tvEmpty.visibility = View.GONE
                rvMeishiList.visibility = View.VISIBLE
            }
        }

        if (adapter.isSelectionMode) {
            updateSelectionHeader(adapter.selectedIds.size)
        }
    }

    private fun showSortDialog() {
        val options = arrayOf(
            getString(R.string.sort_by_created_at),
            getString(R.string.sort_by_company),
            getString(R.string.sort_by_name_reading)
        )
        val currentOrder = AppPreferences.getSortOrder(this)

        AlertDialog.Builder(this)
            .setTitle(getString(R.string.menu_sort))
            .setSingleChoiceItems(options, currentOrder) { dialog, which ->
                AppPreferences.setSortOrder(this, which)
                applyFilterAndSort()
                dialog.dismiss()
            }
            .setNegativeButton(R.string.dialog_btn_cancel, null)
            .show()
    }

    private fun updateTagFilterBar(allCards: List<Meishi>) {
        val chipGroup = findViewById<ChipGroup?>(R.id.chipGroupFilterTags) ?: return
        val allTags = allCards.flatMap { it.tags }.distinct().sorted()

        val scrollBar = findViewById<View?>(R.id.scrollTagsFilter)
        if (allTags.isEmpty()) {
            scrollBar?.visibility = View.GONE
            selectedTagFilter = null
            chipGroup.removeAllViews()
            return
        }
        scrollBar?.visibility = View.VISIBLE

        if (selectedTagFilter != null && !allTags.contains(selectedTagFilter)) {
            selectedTagFilter = null
        }

        chipGroup.removeAllViews()

        val chipAll = Chip(this).apply {
            this.text = getString(R.string.filter_all)
            isCheckable = true
            isChecked = (selectedTagFilter == null)
            setOnClickListener {
                if (selectedTagFilter != null) {
                    selectedTagFilter = null
                    updateTagFilterBar(allCards)
                    applyFilterAndSort()
                }
            }
        }
        chipGroup.addView(chipAll)

        allTags.forEach { tag ->
            val chip = Chip(this).apply {
                this.text = tag
                isCheckable = true
                isChecked = (selectedTagFilter == tag)
                setOnClickListener {
                    selectedTagFilter = if (selectedTagFilter == tag) null else tag
                    updateTagFilterBar(allCards)
                    applyFilterAndSort()
                }
            }
            chipGroup.addView(chip)
        }
    }

    private fun setSearchExpanded(expanded: Boolean, requestFocus: Boolean = true) {
        isSearchExpanded = expanded
        if (expanded) {
            layoutNormalHeader.visibility = View.GONE
            layoutSelectionHeader.visibility = View.GONE
            layoutSearchHeader.visibility = View.VISIBLE
            if (requestFocus) {
                etSearch.requestFocus()
                val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                imm?.showSoftInput(etSearch, InputMethodManager.SHOW_IMPLICIT)
            }
        } else {
            layoutSearchHeader.visibility = View.GONE
            layoutNormalHeader.visibility = View.VISIBLE
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.hideSoftInputFromWindow(etSearch.windowToken, 0)
        }
    }

    private fun collapseSearch() {
        setSearchExpanded(false)
        etSearch.setText("")
    }

    private fun enterSelectionMode(initialSelectedId: Long) {
        if (isSearchExpanded) {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.hideSoftInputFromWindow(etSearch.windowToken, 0)
        }
        layoutNormalHeader.visibility = View.GONE
        layoutSearchHeader.visibility = View.GONE
        layoutSelectionHeader.visibility = View.VISIBLE
        findViewById<FloatingActionButton>(R.id.btnAddMeishi).hide()
        adapter.enterSelectionMode(initialSelectedId)
    }

    private fun exitSelectionMode() {
        adapter.exitSelectionMode()
        layoutSelectionHeader.visibility = View.GONE
        if (isSearchExpanded) {
            layoutSearchHeader.visibility = View.VISIBLE
        } else {
            layoutNormalHeader.visibility = View.VISIBLE
        }
        findViewById<FloatingActionButton>(R.id.btnAddMeishi).show()
    }

    private fun updateSelectionHeader(count: Int) {
        tvSelectionTitle.text = getString(R.string.batch_selected_count, count)
        val visibleCount = adapter.getCurrentList().size
        val isAllSelected = visibleCount > 0 && count >= visibleCount
        if (isAllSelected) {
            btnSelectionToggleAll.text = getString(R.string.batch_deselect_all)
            btnSelectionToggleAll.contentDescription = getString(R.string.batch_deselect_all)
        } else {
            btnSelectionToggleAll.text = getString(R.string.batch_select_all)
            btnSelectionToggleAll.contentDescription = getString(R.string.batch_select_all)
        }
    }

    private fun showBatchExportMenu(anchor: View) {
        val count = adapter.selectedIds.size
        if (count == 0) {
            Toast.makeText(this, getString(R.string.batch_selected_count, 0), Toast.LENGTH_SHORT).show()
            return
        }

        val popup = PopupMenu(this, anchor)
        popup.menuInflater.inflate(R.menu.menu_batch_operations, popup.menu)
        // Hide delete item (the top bar already has a dedicated delete icon)
        popup.menu.findItem(R.id.action_batch_delete)?.isVisible = false

        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.action_batch_export_csv -> {
                    val timeStamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"))
                    val stem = "meishiire_batch_${timeStamp}"
                    exportPwdDialog?.dismissAndClear()
                    lifecycleScope.launch {
                        val host = DialogHostActivity.acquire(this@MainActivity)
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
                                    pendingBatchCsvEncrypt = false
                                    clearPendingBatchCsvPassword()
                                    exportBatchCsvLauncher.launch("${stem}.csv")
                                }
                                is PasswordResult.Encrypted -> {
                                    pendingBatchCsvEncrypt = true
                                    pendingBatchCsvPassword = result.password
                                    pendingBatchCsvEntryName = "${stem}.csv"
                                    exportBatchEncryptedCsvLauncher.launch("${stem}.zip")
                                }
                                is PasswordResult.Cancelled -> clearPendingBatchCsvPassword()
                            }
                        }
                        exportPwdDialog = current
                        current.show()
                    }
                    true
                }
                R.id.action_batch_export_zip -> {
                    val timeStamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"))
                    val defaultName = "meishiire_backup_batch_${timeStamp}.zip"
                    exportPwdDialog?.dismissAndClear()
                    lifecycleScope.launch {
                        val host = DialogHostActivity.acquire(this@MainActivity)
                        if (isFinishing || isDestroyed) {
                            DialogHostActivity.release(host)
                            return@launch
                        }
                        dialogHost = host
                        var current: ExportPasswordDialog? = null
                        current = ExportPasswordDialog(host, isCsvMode = false) { result ->
                            if (exportPwdDialog === current) {
                                exportPwdDialog = null
                                releaseDialogHost(host)
                            }
                            when (result) {
                                is PasswordResult.NoEncryption -> {
                                    pendingBatchZipEncrypt = false
                                    clearPendingBatchZipPassword()
                                    exportBatchZipLauncher.launch(defaultName)
                                }
                                is PasswordResult.Encrypted -> {
                                    pendingBatchZipEncrypt = true
                                    pendingBatchZipPassword = result.password
                                    exportBatchZipLauncher.launch(defaultName)
                                }
                                is PasswordResult.Cancelled -> clearPendingBatchZipPassword()
                            }
                        }
                        exportPwdDialog = current
                        current.show()
                    }
                    true
                }
                else -> false
            }
        }
        popup.show()
    }

    private fun confirmBatchDelete(count: Int) {
        AlertDialog.Builder(this)
            .setTitle(R.string.batch_delete_dialog_title)
            .setMessage(getString(R.string.batch_delete_dialog_message, count))
            .setPositiveButton(R.string.batch_delete_dialog_confirm) { _, _ ->
                executeBatchDelete()
            }
            .setNegativeButton(R.string.dialog_btn_cancel, null)
            .show()
    }

    private fun executeBatchDelete() {
        val targetIds = adapter.selectedIds.toSet()
        if (targetIds.isEmpty()) return

        val (deletedCount, imagesToDelete) = dbHelper.batchDeleteMeishi(targetIds)
        if (deletedCount > 0) {
            lifecycleScope.launch(Dispatchers.IO) {
                for (p in imagesToDelete) {
                    try {
                        val f = File(p)
                        if (f.exists()) f.delete()
                    } catch (_: Exception) {}
                }
            }
            Toast.makeText(this, getString(R.string.batch_delete_success, deletedCount), Toast.LENGTH_SHORT).show()
            exitSelectionMode()
            loadData()
        } else {
            Toast.makeText(this, R.string.batch_delete_failed, Toast.LENGTH_LONG).show()
        }
    }

    companion object {
        private const val KEY_PENDING_BATCH_CSV_ENCRYPT = "key_pending_batch_csv_encrypt"
        private const val KEY_PENDING_BATCH_ZIP_ENCRYPT = "key_pending_batch_zip_encrypt"
        private const val KEY_IS_SEARCH_EXPANDED = "key_is_search_expanded"
        private const val KEY_SEARCH_QUERY = "key_search_query"
        private const val KEY_SELECTED_TAG = "key_selected_tag"
    }
}
