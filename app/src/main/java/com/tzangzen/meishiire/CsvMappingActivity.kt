package com.tzangzen.meishiire

import com.tzangzen.meishiire.util.EdgeToEdgeHelper

import android.widget.ProgressBar
import android.content.Intent
import android.net.Uri
import android.content.ContentResolver
import java.io.File
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.coroutines.resume

class CsvMappingActivity : AppCompatActivity() {
    private var isImporting: Boolean = false

    private lateinit var dbHelper: MeishiDatabaseHelper
    private var csvUri: Uri? = null
    private var isTempFile: Boolean = false

    private var headers: List<String> = emptyList()
    private var samples: List<List<String>> = emptyList()
    private val selectedTargets = mutableMapOf<Int, MeishiFieldTarget>()

    // Batch duplicate handling policy: null = ask each time, 1 = merge all, 2 = keep all, 3 = skip all
    private var batchDuplicatePolicy: Int? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_csv_mapping)

        val rootLayout = findViewById<android.view.View>(R.id.rootLayoutCsvMapping) ?: findViewById(android.R.id.content)
        EdgeToEdgeHelper.applyEdgeToEdge(this, rootLayout, applyTopPadding = true, applyBottomPadding = true)

        dbHelper = MeishiDatabaseHelper(this)
        val uriStr = intent.getStringExtra("extra_csv_uri")
        if (uriStr == null) {
            finish()
            return
        }
        csvUri = Uri.parse(uriStr)
        isTempFile = intent.getBooleanExtra("extra_is_temp_file", false)

        val rv = findViewById<RecyclerView>(R.id.rvMappingList)
        rv.layoutManager = LinearLayoutManager(this)

        val btnConfirm = findViewById<Button>(R.id.btnConfirmImport)
        btnConfirm.setOnClickListener {
            if (!selectedTargets.values.contains(MeishiFieldTarget.LAST_NAME) &&
                !selectedTargets.values.contains(MeishiFieldTarget.FULL_NAME)
            ) {
                Toast.makeText(this, getString(R.string.csv_toast_name_required), Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            startStreamImport()
        }

        loadHeaderAndSamples(rv)
    }

    private fun loadHeaderAndSamples(rv: RecyclerView) {
        val uri = csvUri ?: return
        try {
            val (h, s) = CsvStreamReader.readHeaderAndSamples(this, uri, 3)
            if (h.isEmpty()) {
                Toast.makeText(this, getString(R.string.toast_csv_empty), Toast.LENGTH_SHORT).show()
                finish()
                return
            }
            headers = h
            samples = s

            headers.forEachIndexed { index, headerName ->
                selectedTargets[index] = MeishiFieldTarget.inferTarget(headerName)
            }

            rv.adapter = MappingAdapter(headers, samples, selectedTargets)
        } catch (e: Exception) {
            Toast.makeText(this, getString(R.string.toast_csv_read_failed, e.message ?: ""), Toast.LENGTH_LONG).show()
            finish()
        }
    }

    private class MappingAdapter(
        private val headers: List<String>,
        private val samples: List<List<String>>,
        private val targets: MutableMap<Int, MeishiFieldTarget>
    ) : RecyclerView.Adapter<MappingAdapter.ViewHolder>() {

        class ViewHolder(v: View) : RecyclerView.ViewHolder(v) {
            val tvHeader: TextView = v.findViewById(R.id.tvCsvColHeader)
            val spTarget: Spinner = v.findViewById(R.id.spFieldTarget)
            val tvPreview: TextView = v.findViewById(R.id.tvCsvColPreview)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val v = LayoutInflater.from(parent.context).inflate(R.layout.item_csv_mapping, parent, false)
            return ViewHolder(v)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val headerName = headers[position]
            holder.tvHeader.text = headerName

            val sampleVals = samples.mapNotNull { it.getOrNull(position) }.filter { it.isNotBlank() }
            val previewText = if (sampleVals.isNotEmpty()) sampleVals.joinToString(" | ") else "-"
            holder.tvPreview.text = holder.itemView.context.getString(R.string.csv_col_preview, previewText)

            val context = holder.itemView.context
            val enumValues = MeishiFieldTarget.values()
            val spinnerLabels = enumValues.map { context.getString(it.displayNameRes) }

            val spinnerAdapter = ArrayAdapter(context, android.R.layout.simple_spinner_dropdown_item, spinnerLabels)
            holder.spTarget.adapter = spinnerAdapter

            val curTarget = targets[position] ?: MeishiFieldTarget.NONE
            holder.spTarget.setSelection(enumValues.indexOf(curTarget))

            holder.spTarget.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
                override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, pos: Int, id: Long) {
                    @Suppress("DEPRECATION")
                    val currentPos = holder.adapterPosition
                    if (currentPos != RecyclerView.NO_POSITION) {
                        targets[currentPos] = enumValues[pos]
                    }
                }
                override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
            }
        }

        override fun getItemCount(): Int = headers.size
    }

    private fun startStreamImport() {
        val uri = csvUri ?: return
        if (isImporting) return
        isImporting = true

        val progressLayout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(64, 48, 64, 48)
            gravity = android.view.Gravity.CENTER_VERTICAL
        }
        val progressBar = ProgressBar(this).apply {
            isIndeterminate = true
        }
        val progressText = TextView(this).apply {
            text = getString(R.string.csv_progress_message, 1)
            setPadding(48, 0, 0, 0)
            textSize = 14f
        }
        progressLayout.addView(progressBar)
        progressLayout.addView(progressText)

        val progressDialog = AlertDialog.Builder(this)
            .setTitle(getString(R.string.csv_progress_title))
            .setView(progressLayout)
            .setCancelable(false)
            .create()

        progressDialog.show()

        lifecycleScope.launch(Dispatchers.IO) {
            var addedCount = 0
            val mergedRecords = mutableListOf<ImportMergedRecord>()
            val keptBothNames = mutableListOf<String>()
            val skippedNames = mutableListOf<String>()
            var totalProcessed = 0

            data class CsvCandidate(val rowIndex: Int, val card: Meishi, val csvId: Long?)
            val candidates = mutableListOf<CsvCandidate>()

            try {
                val charset = CsvStreamReader.detectCharset(this@CsvMappingActivity, uri)
                contentResolver.openInputStream(uri)?.use { stream ->
                    val reader = BufferedReader(InputStreamReader(stream, charset))
                    val parser = CsvStreamReader.CsvRowParser(reader)

                    // Skip header row
                    parser.nextRow()

                    var rIdx = 1
                    var row = parser.nextRow()
                    while (row != null) {
                        rIdx++
                        val card = buildCardFromRow(row)
                        if (card != null && card.lastName.isNotBlank()) {
                            candidates.add(CsvCandidate(rIdx, card, extractCsvId(row)))
                        }
                        row = parser.nextRow()
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    progressDialog.dismiss()
                    isImporting = false
                    Toast.makeText(this@CsvMappingActivity, getString(R.string.toast_csv_read_failed, e.message ?: ""), Toast.LENGTH_LONG).show()
                }
                return@launch
            }

            data class SuspectItem(
                val candidate: CsvCandidate,
                val existingCard: Meishi,
                val reasons: List<DuplicateReasonItem>,
                val isNameOnly: Boolean
            )
            val updates = mutableListOf<Pair<CsvCandidate, Meishi>>()
            val nonDuplicates = mutableListOf<CsvCandidate>()
            val duplicates = mutableListOf<SuspectItem>()

            val allExisting = dbHelper.getAllMeishi()
            val existingById = allExisting.associateBy { it.id }.toMutableMap()

            for (item in candidates) {
                val byId = CsvUpdateMatcher.findByIdWithGuard(item.csvId, existingById, item.card)
                if (byId != null) {
                    updates.add(item to byId)
                    continue
                }
                val dupResult = MeishiDuplicateDetector.findTopDuplicate(this@CsvMappingActivity, item.card, allExisting)

                if (dupResult == null) {
                    val nameMatchCard = allExisting.firstOrNull { existCard: Meishi ->
                        val n1 = DuplicateDiffEngine.normalizeForComparison("${existCard.lastName} ${existCard.firstName}")
                        val n2 = DuplicateDiffEngine.normalizeForComparison("${item.card.lastName} ${item.card.firstName}")
                        n1.isNotEmpty() && n1 == n2
                    }
                    if (nameMatchCard != null) {
                        val (reasons, isNameOnly) = DuplicateDiffEngine.analyzeDuplicateReasons(this@CsvMappingActivity, nameMatchCard, item.card)
                        duplicates.add(SuspectItem(item, nameMatchCard, reasons, isNameOnly))
                    } else {
                        nonDuplicates.add(item)
                    }
                } else {
                    val (reasons, isNameOnly) = DuplicateDiffEngine.analyzeDuplicateReasons(this@CsvMappingActivity, dupResult.matchedCard, item.card)
                    duplicates.add(SuspectItem(item, dupResult.matchedCard, reasons, isNameOnly))
                }
            }

            withContext(Dispatchers.Main) {
                progressDialog.dismiss()
            }

            if (updates.isNotEmpty()) {
                val confirmed = withContext(Dispatchers.Main) {
                    suspendCancellableCoroutine<Boolean> { cont ->
                        val dlg = AlertDialog.Builder(this@CsvMappingActivity)
                            .setTitle(R.string.csv_update_confirm_title)
                            .setMessage(getString(R.string.csv_update_confirm_message, updates.size, nonDuplicates.size, duplicates.size))
                            .setCancelable(false)
                            .setPositiveButton(android.R.string.ok) { _, _ -> if (cont.isActive) cont.resume(true) }
                            .setNegativeButton(android.R.string.cancel) { _, _ -> if (cont.isActive) cont.resume(false) }
                            .create()
                        cont.invokeOnCancellation { if (dlg.isShowing) dlg.dismiss() }
                        dlg.show()
                    }
                }
                if (!confirmed) {
                    withContext(Dispatchers.Main) { isImporting = false }
                    return@launch
                }

                val db = dbHelper.writableDatabase
                try {
                    db.beginTransaction()
                    try {
                        for ((candidate, matched) in updates) {
                            val incoming = candidate.card
                            val id = matched.id
                            val current = existingById[id]!!
                            val choices = CsvUpdateMatcher.buildUpdateChoices(incoming)
                            val (m1, labels) = DuplicateDiffEngine.createMergedMeishi(current, incoming, choices, labelOf = { getString(it) })
                            var merged = m1
                            val extra = labels.toMutableList()
                            val trimmedNotes = incoming.notes.trim()
                            if (trimmedNotes.isNotEmpty() && trimmedNotes != current.notes.trim()) {
                                merged = merged.copy(notes = trimmedNotes)
                                extra.add(getString(R.string.label_notes))
                            }
                            val newTags = CsvUpdateMatcher.mergeTags(current.tags, incoming.tags)
                            if (newTags != current.tags) {
                                merged = merged.copy(tags = newTags)
                                extra.add(getString(R.string.label_tags))
                            }
                            val displayName = "${incoming.lastName} ${incoming.firstName}".trim()
                            if (merged == current) {
                                skippedNames.add(displayName)
                            } else {
                                dbHelper.updateMeishi(merged)
                                existingById[id] = merged
                                mergedRecords.add(ImportMergedRecord(displayName, extra.distinct()))
                            }
                            totalProcessed++
                        }
                        db.setTransactionSuccessful()
                    } finally {
                        db.endTransaction()
                    }
                } catch (_: Exception) {
                    mergedRecords.clear()
                    skippedNames.clear()
                    totalProcessed = 0
                    withContext(Dispatchers.Main) {
                        isImporting = false
                        Toast.makeText(this@CsvMappingActivity, R.string.csv_update_failed, Toast.LENGTH_LONG).show()
                    }
                    return@launch
                }
            }

            // Insert non-duplicate cards first
            for (item in nonDuplicates) {
                dbHelper.insertMeishi(item.card)
                addedCount++
                totalProcessed++
            }

            // Process suspected duplicates one by one
            var batchPolicy: String? = null
            var isAborted = false

            for ((idx, suspect) in duplicates.withIndex()) {
                if (isAborted) break

                val incomingCard = suspect.candidate.card
                val existingCard = existingById[suspect.existingCard.id] ?: suspect.existingCard
                val cardDisplayName = "${incomingCard.lastName} ${incomingCard.firstName}".trim()

                if (batchPolicy != null && !suspect.isNameOnly) {
                    when (batchPolicy) {
                        "MERGE" -> {
                            val diffs = DuplicateDiffEngine.compareFields(this@CsvMappingActivity, existingCard, incomingCard)
                            val defaultChoices = diffs.associate { it.fieldKey to it.selectedSide }
                            val (mergedCard, updatedFields) = DuplicateDiffEngine.createMergedMeishi(existingCard, incomingCard, defaultChoices, labelOf = { getString(it) })
                            dbHelper.updateMeishi(mergedCard)
                            existingById[mergedCard.id] = mergedCard
                            mergedRecords.add(ImportMergedRecord(cardDisplayName, updatedFields))
                            totalProcessed++
                        }
                        "KEEP" -> {
                            dbHelper.insertMeishi(incomingCard)
                            keptBothNames.add(cardDisplayName)
                            totalProcessed++
                        }
                        "SKIP" -> {
                            skippedNames.add(cardDisplayName)
                            totalProcessed++
                        }
                    }
                    continue
                }

                val userChoice = withContext(Dispatchers.Main) {
                    suspendCancellableCoroutine<DuplicateUserChoice> { cont ->
                        val dlg = DuplicateDiffDialog(
                            context = this@CsvMappingActivity,
                            existing = existingCard,
                            incoming = incomingCard,
                            reasons = suspect.reasons,
                            isNameOnlyMatch = suspect.isNameOnly,
                            currentIndex = idx + 1,
                            totalDuplicates = duplicates.size,
                            csvRowIndex = suspect.candidate.rowIndex,
                            onDecision = { choice ->
                                if (cont.isActive) cont.resume(choice)
                            }
                        )
                        dlg.show()
                    }
                }

                when (userChoice) {
                    is DuplicateUserChoice.Merge -> {
                        val (mergedCard, updatedFields) = DuplicateDiffEngine.createMergedMeishi(existingCard, incomingCard, userChoice.fieldChoices, labelOf = { getString(it) })
                        dbHelper.updateMeishi(mergedCard)
                        existingById[mergedCard.id] = mergedCard
                        mergedRecords.add(ImportMergedRecord(cardDisplayName, updatedFields))
                        totalProcessed++
                        if (userChoice.applyToRest) {
                            batchPolicy = "MERGE"
                        }
                    }
                    is DuplicateUserChoice.KeepBoth -> {
                        dbHelper.insertMeishi(incomingCard)
                        keptBothNames.add(cardDisplayName)
                        totalProcessed++
                        if (userChoice.applyToRest) {
                            batchPolicy = "KEEP"
                        }
                    }
                    is DuplicateUserChoice.Skip -> {
                        skippedNames.add(cardDisplayName)
                        totalProcessed++
                        if (userChoice.applyToRest) {
                            batchPolicy = "SKIP"
                        }
                    }
                    is DuplicateUserChoice.Abort -> {
                        isAborted = true
                        break
                    }
                }
            }

            // Show import summary dialog
            withContext(Dispatchers.Main) {
                isImporting = false
                val summaryData = ImportSummaryData(
                    totalProcessed = totalProcessed,
                    addedCount = addedCount,
                    mergedRecords = mergedRecords,
                    keptBothNames = keptBothNames,
                    skippedNames = skippedNames
                )

                val summaryDlg = ImportSummaryDialog(
                    context = this@CsvMappingActivity,
                    summary = summaryData,
                    onDone = {
                        setResult(RESULT_OK)
                        finish()
                    },
                    onViewNew = {
                        val intent = Intent(this@CsvMappingActivity, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                            putExtra("extra_sort_by_created", true)
                        }
                        startActivity(intent)
                        finish()
                    }
                )
                summaryDlg.show()
            }
        }
    }

    private fun extractCsvId(row: List<String>): Long? {
        val idColIndex = selectedTargets.entries.firstOrNull { it.value == MeishiFieldTarget.ID }?.key ?: return null
        val id = row.getOrNull(idColIndex)?.trim()?.toLongOrNull() ?: return null
        return if (id > 0L) id else null
    }

    private fun buildCardFromRow(row: List<String>): Meishi? {
        var last = ""
        var first = ""
        var lastKana = ""
        var firstKana = ""
        var company = ""
        var dept = ""
        var title = ""
        var pMain = ""
        var pDirect = ""
        var pMobile = ""
        var fax = ""
        var email = ""
        var web = ""
        var addr = ""
        val notesList = mutableListOf<String>()
        var tagList: List<String> = emptyList()

        selectedTargets.forEach { (index, target) ->
            val value = CsvExportHelper.unwrapTextCell(row.getOrNull(index)?.trim() ?: "")
            if (value.isNotEmpty()) {
                when (target) {
                    MeishiFieldTarget.LAST_NAME -> last = value
                    MeishiFieldTarget.FIRST_NAME -> first = value
                    MeishiFieldTarget.FULL_NAME -> {
                        val parts = value.split(Regex("[  ]+"), 2)
                        if (parts.size >= 2) {
                            last = parts[0]
                            first = parts[1]
                        } else {
                            last = value
                        }
                    }
                    MeishiFieldTarget.LAST_NAME_KANA -> lastKana = value
                    MeishiFieldTarget.FIRST_NAME_KANA -> firstKana = value
                    MeishiFieldTarget.FULL_NAME_KANA -> {
                        val parts = value.split(Regex("[  ]+"), 2)
                        if (parts.size >= 2) {
                            lastKana = parts[0]
                            firstKana = parts[1]
                        } else {
                            lastKana = value
                        }
                    }
                    MeishiFieldTarget.COMPANY -> company = value
                    MeishiFieldTarget.DEPARTMENT -> dept = value
                    MeishiFieldTarget.TITLE -> title = value
                    MeishiFieldTarget.PHONE_MAIN -> pMain = value
                    MeishiFieldTarget.PHONE_DIRECT -> pDirect = value
                    MeishiFieldTarget.PHONE_MOBILE -> pMobile = value
                    MeishiFieldTarget.FAX -> fax = value
                    MeishiFieldTarget.EMAIL -> email = value
                    MeishiFieldTarget.WEBSITE -> web = value
                    MeishiFieldTarget.ADDRESS -> addr = value
                    MeishiFieldTarget.NOTES -> notesList.add(value)
                    MeishiFieldTarget.TAGS -> tagList = CsvExportHelper.splitTags(value)
                    MeishiFieldTarget.ID -> {}
                    MeishiFieldTarget.NONE -> {}
                }
            }
        }

        if (last.isEmpty() && first.isEmpty()) return null

        val createdAtNow = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
        return Meishi(
            id = 0,
            lastName = last,
            firstName = first,
            lastNameKana = lastKana,
            firstNameKana = firstKana,
            company = company,
            department = dept,
            title = title,
            phoneMain = pMain,
            phoneDirect = pDirect,
            phoneMobile = pMobile,
            fax = fax,
            email = email,
            website = web,
            address = addr,
            notes = notesList.joinToString("\n"),
            imagePath = "",
            backImagePath = "",
            createdAt = createdAtNow,
            tags = tagList
        )
    }

    private fun cleanUpTempFileIfNeeded() {
        if (!isTempFile) return
        val uri = csvUri ?: return
        if (uri.scheme != ContentResolver.SCHEME_FILE) return
        val path = uri.path ?: return
        val file = File(path)
        try {
            val tempDir = File(cacheDir, "temp_csv")
            val canonicalDirPath = tempDir.canonicalPath
            val canonicalFilePath = file.canonicalPath
            if (canonicalFilePath.startsWith(canonicalDirPath + File.separator)) {
                file.delete()
            }
        } catch (_: Exception) {}
    }

    override fun onDestroy() {
        if (isFinishing && !isChangingConfigurations) {
            cleanUpTempFileIfNeeded()
        }
        super.onDestroy()
    }
}
