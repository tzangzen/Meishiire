package com.tzangzen.meishiire

import com.tzangzen.meishiire.util.EdgeToEdgeHelper
import com.tzangzen.meishiire.ui.FullscreenImageViewer
import com.tzangzen.meishiire.recognition.ExternalGeminiRecognizer
import com.tzangzen.meishiire.recognition.LocalDirectAiRecognizer
import com.tzangzen.meishiire.recognition.RecognitionCoordinator
import com.tzangzen.meishiire.recognition.RecognitionInput
import com.tzangzen.meishiire.recognition.RecognitionPlanner
import com.tzangzen.meishiire.recognition.RecognizeOutcome
import com.tzangzen.meishiire.recognition.RulesRecognizer

import com.tzangzen.meishiire.parser.PhoneFormatter
import com.tzangzen.meishiire.parser.NameSanitizer

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ExifInterface

import com.tzangzen.meishiire.*

import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import android.view.inputmethod.EditorInfo

import android.app.Activity
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.util.Log
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive

import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TableLayout
import android.widget.TableRow
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.tzangzen.meishiire.util.CardLanguageHelper
import com.tzangzen.meishiire.util.OcrRecognizerManager
import com.tzangzen.meishiire.util.PpocrEngine
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerativeModel
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import android.graphics.Matrix
import com.google.android.material.bottomsheet.BottomSheetDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

class AddMeishiActivity : AppCompatActivity() {
    private val currentTags = mutableListOf<String>()

    private lateinit var dbHelper: MeishiDatabaseHelper
    private var editMeishiId: Long = -1
    private var currentFrontImagePath: String = ""
    private var currentBackImagePath: String = ""
    private var existingCreatedAt: String = ""
    private var existingCardLang: String = ""
    private var detectedCardLang: String? = null

    private fun getEffectivePreferredLang(): String {
        return existingCardLang.ifBlank { CardLanguageHelper.getPreferredLanguage(this) }
    }

    private var isCapturingBackSide: Boolean = false
    private var pendingFallbackPhotoFile: File? = null
    private var pendingFallbackPhotoUri: Uri? = null

    private var generativeModel: GenerativeModel? = null
    data class FormOutcomeEntry(
        val method: RecognitionPlanner.Method,
        val mergedState: OcrResult,
        val uncertainFields: Set<String> = emptySet()
    )

    private var firstOutcomeEntry: FormOutcomeEntry? = null
    private var secondOutcomeEntry: FormOutcomeEntry? = null

    private fun getMethodDisplayName(method: RecognitionPlanner.Method): String = when (method) {
        RecognitionPlanner.Method.EXTERNAL -> getString(
            R.string.method_external_gemini,
            ExternalProviders.displayName(this, AppPreferences.getExternalProvider(this))
        )
        RecognitionPlanner.Method.LOCAL_DIRECT -> getString(R.string.method_local_direct)
        RecognitionPlanner.Method.RULES -> getString(R.string.method_rules)
    }
    private var isProgrammaticFill: Boolean = false
    private var userManuallyEditedSinceLastFill: Boolean = false

    private var isSaving: Boolean = false
    private var frontPendingRotation: Int = 0
    private var backPendingRotation: Int = 0
    private lateinit var btnSave: Button
    private lateinit var ivFrontPreview: ImageView
    private lateinit var ivBackPreview: ImageView
    private lateinit var layoutParserBar: LinearLayout
    private lateinit var tvParserStatus: TextView
    private lateinit var btnCompareParsers: Button
    private lateinit var tvNameSplitHint: TextView

    private lateinit var etLastName: EditText
    private lateinit var etFirstName: EditText
    private lateinit var etLastNameKana: EditText
    private lateinit var etFirstNameKana: EditText
    private lateinit var etCompany: EditText
    private lateinit var etDepartment: EditText
    private lateinit var etTitle: EditText
    private lateinit var etPhoneMain: EditText
    private lateinit var etPhoneDirect: EditText
    private lateinit var etPhoneMobile: EditText
    private lateinit var etFax: EditText
    private lateinit var etEmail: EditText
    private lateinit var etWebsite: EditText
    private lateinit var etAddress: EditText
    private lateinit var etNotes: EditText

    private val documentScannerLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val scanResult = GmsDocumentScanningResult.fromActivityResultIntent(result.data)
            val pageUri = scanResult?.pages?.firstOrNull()?.imageUri
            if (pageUri != null) {
                handleAcquiredImageUri(pageUri, isCapturingBackSide)
            }
        }
    }

    private val importImageLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            handleAcquiredImageUri(uri, isCapturingBackSide)
        }
    }

    private val cropLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val file = pendingFallbackPhotoFile
        val uri = pendingFallbackPhotoUri
        when (result.resultCode) {
            Activity.RESULT_OK -> {
                if (file != null && uri != null) {
                    onImageSavedAndReady(file.absolutePath, uri, isCapturingBackSide)
                }
                pendingFallbackPhotoFile = null
                pendingFallbackPhotoUri = null
            }
            CropActivity.RESULT_RETAKE -> {
                file?.delete()
                pendingFallbackPhotoFile = null
                pendingFallbackPhotoUri = null
                launchFallbackCamera()
            }
            else -> {
                file?.delete()
                pendingFallbackPhotoFile = null
                pendingFallbackPhotoUri = null
            }
        }
    }

    private val takePictureFallbackLauncher = registerForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val file = pendingFallbackPhotoFile
        val uri = pendingFallbackPhotoUri
        if (success && file != null && uri != null) {
            ImageUtils.saveOptimizedCardImage(file, file)
            val cropIntent = Intent(this, CropActivity::class.java).apply {
                putExtra(CropActivity.EXTRA_IMAGE_PATH, file.absolutePath)
            }
            cropLauncher.launch(cropIntent)
        }
    }

        override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_meishi)

        val rootLayout = findViewById<android.view.View>(R.id.rootLayoutAddMeishi) ?: findViewById(android.R.id.content)
        EdgeToEdgeHelper.applyEdgeToEdgeWithIme(this, rootLayout)

        dbHelper = MeishiDatabaseHelper(this)
        editMeishiId = intent.getLongExtra("extra_edit_meishi_id", -1)

        try {
            generativeModel = Generation.getClient()
        } catch (_: Exception) {
            generativeModel = null
        }

        val tvFormTitle = findViewById<TextView>(R.id.tvFormTitle)
        val btnScanFront = findViewById<Button>(R.id.btnScanFront)
        val btnImportFront = findViewById<Button>(R.id.btnImportFront)
        val btnScanBack = findViewById<Button>(R.id.btnScanBack)
        val btnImportBack = findViewById<Button>(R.id.btnImportBack)

        ivFrontPreview = findViewById(R.id.ivFrontPreview)
        ivBackPreview = findViewById(R.id.ivBackPreview)
        layoutParserBar = findViewById(R.id.layoutParserBar)
        tvParserStatus = findViewById(R.id.tvParserStatus)
        btnCompareParsers = findViewById(R.id.btnCompareParsers)
        tvNameSplitHint = findViewById(R.id.tvNameSplitHint)

        etLastName = findViewById(R.id.etLastName)
        etFirstName = findViewById(R.id.etFirstName)
        etLastNameKana = findViewById(R.id.etLastNameKana)
        etFirstNameKana = findViewById(R.id.etFirstNameKana)
        etCompany = findViewById(R.id.etCompany)
        etDepartment = findViewById(R.id.etDepartment)
        etTitle = findViewById(R.id.etTitle)
        etPhoneMain = findViewById(R.id.etPhoneMain)
        etPhoneDirect = findViewById(R.id.etPhoneDirect)
        etPhoneMobile = findViewById(R.id.etPhoneMobile)
        etFax = findViewById(R.id.etFax)
        etEmail = findViewById(R.id.etEmail)
        etWebsite = findViewById(R.id.etWebsite)
        etAddress = findViewById(R.id.etAddress)
        etNotes = findViewById(R.id.etNotes)
        btnSave = findViewById(R.id.btnSave)
        ivFrontPreview.setOnClickListener {
            showPreviewFullscreen(isBack = false)
        }
        ivFrontPreview.setOnLongClickListener {
            if (currentFrontImagePath.isNotEmpty()) {
                showPreviewBottomSheet(isBack = false)
                true
            } else false
        }
        ivBackPreview.setOnClickListener {
            showPreviewFullscreen(isBack = true)
        }
        ivBackPreview.setOnLongClickListener {
            if (currentBackImagePath.isNotEmpty()) {
                showPreviewBottomSheet(isBack = true)
                true
            } else false
        }

        if (editMeishiId != -1L) {
            tvFormTitle.text = getString(R.string.title_edit_card)
            btnSave.text = getString(R.string.btn_save_changes)
            dbHelper.getMeishiById(editMeishiId)?.let { existing ->
                isProgrammaticFill = true
                etLastName.setText(existing.lastName)
                etFirstName.setText(existing.firstName)
                etLastNameKana.setText(existing.lastNameKana)
                etFirstNameKana.setText(existing.firstNameKana)
                etCompany.setText(existing.company)
                etDepartment.setText(existing.department)
                etTitle.setText(existing.title)
                etPhoneMain.setText(existing.phoneMain)
                etPhoneDirect.setText(existing.phoneDirect)
                etPhoneMobile.setText(existing.phoneMobile)
                etFax.setText(existing.fax)
                etEmail.setText(existing.email)
                etWebsite.setText(existing.website)
                etAddress.setText(existing.address)
                etNotes.setText(existing.notes)
                isProgrammaticFill = false

                currentFrontImagePath = existing.imagePath
                currentBackImagePath = existing.backImagePath
                existingCreatedAt = existing.createdAt
            existingCardLang = existing.cardLang.orEmpty()
                currentTags.addAll(existing.tags)
                if (currentFrontImagePath.isNotEmpty()) {
                    showSidePreview(ivFrontPreview, currentFrontImagePath)
                }
                if (currentBackImagePath.isNotEmpty()) {
                    showSidePreview(ivBackPreview, currentBackImagePath)
                }
            }
        }

        setupManualEditWatchers()

        btnScanFront.setOnClickListener {
            isCapturingBackSide = false
            startDocumentScanner()
        }

        btnImportFront.setOnClickListener {
            isCapturingBackSide = false
            importImageLauncher.launch("image/*")
        }

        btnScanBack.setOnClickListener {
            isCapturingBackSide = true
            startDocumentScanner()
        }

        btnImportBack.setOnClickListener {
            isCapturingBackSide = true
            importImageLauncher.launch("image/*")
        }

        btnCompareParsers.setOnClickListener {
            showCompareDialog()
        }

        btnSave.setOnClickListener {
            initiateSaveWorkflow()
        }
    }

    override fun onDestroy() {
        try {
            generativeModel?.close()
        } catch (_: Exception) {
        }
        generativeModel = null
        super.onDestroy()
    }

    private fun allFormEditTexts(): List<EditText> = listOf(
        etLastName, etFirstName, etLastNameKana, etFirstNameKana,
        etCompany, etDepartment, etTitle,
        etPhoneMain, etPhoneDirect, etPhoneMobile, etFax,
        etEmail, etWebsite, etAddress, etNotes
    )

    private fun setupManualEditWatchers() {
        val watcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                if (!isProgrammaticFill) {
                    userManuallyEditedSinceLastFill = true
                }
            }
        }
        val nameWatcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                if (!isProgrammaticFill) {
                    tvNameSplitHint.visibility = View.GONE
                }
            }
        }
        allFormEditTexts().forEach { it.addTextChangedListener(watcher) }
        etLastName.addTextChangedListener(nameWatcher)
        etFirstName.addTextChangedListener(nameWatcher)
    }

    private fun captureCurrentFormAsOcrResult(): OcrResult {
        return OcrResult(
            lastName = etLastName.text.toString().trim(),
            firstName = etFirstName.text.toString().trim(),
            lastNameKana = etLastNameKana.text.toString().trim(),
            firstNameKana = etFirstNameKana.text.toString().trim(),
            company = etCompany.text.toString().trim(),
            department = etDepartment.text.toString().trim(),
            title = etTitle.text.toString().trim(),
            phoneMain = etPhoneMain.text.toString().trim(),
            phoneDirect = etPhoneDirect.text.toString().trim(),
            phoneMobile = etPhoneMobile.text.toString().trim(),
            fax = etFax.text.toString().trim(),
            email = etEmail.text.toString().trim(),
            website = etWebsite.text.toString().trim(),
            address = etAddress.text.toString().trim(),
            extraNotes = etNotes.text.toString().trim()
        )
    }

    private fun overwriteFormWithState(state: OcrResult) {
        isProgrammaticFill = true
        etLastName.setText(state.lastName)
        etFirstName.setText(state.firstName)
        etLastNameKana.setText(state.lastNameKana)
        etFirstNameKana.setText(state.firstNameKana)
        etCompany.setText(state.company)
        etDepartment.setText(state.department)
        etTitle.setText(state.title)
        etPhoneMain.setText(state.phoneMain)
        etPhoneDirect.setText(state.phoneDirect)
        etPhoneMobile.setText(state.phoneMobile)
        etFax.setText(state.fax)
        etEmail.setText(state.email)
        etWebsite.setText(state.website)
        etAddress.setText(state.address)
        etNotes.setText(state.extraNotes)
        if (state.nameConfidence == "low" && (state.lastName.isNotEmpty() || state.firstName.isNotEmpty())) {
            tvNameSplitHint.visibility = View.VISIBLE
        } else {
            tvNameSplitHint.visibility = View.GONE
        }
        isProgrammaticFill = false
        userManuallyEditedSinceLastFill = false
    }

    private fun mergeOcrIntoBaseState(base: OcrResult, incoming: OcrResult, isBackSide: Boolean): OcrResult {
        if (!isBackSide) {
            return incoming.copy(
                lastNameKana = incoming.lastNameKana.ifEmpty { base.lastNameKana },
                firstNameKana = incoming.firstNameKana.ifEmpty { base.firstNameKana }
            )
        }

        val overflowNotes = mutableListOf<String>()

        fun pickOrOverflow(existing: String, newVal: String): String {
            val cleanNew = newVal.trim()
            if (cleanNew.isEmpty()) return existing
            return if (existing.isEmpty()) {
                cleanNew
            } else {
                if (!existing.contains(cleanNew, ignoreCase = true)) {
                    overflowNotes.add(cleanNew)
                }
                existing
            }
        }

        var mergedLast = base.lastName
        var mergedFirst = base.firstName
        val newFullName = "${incoming.lastName} ${incoming.firstName}".trim()
        if (mergedLast.isEmpty() && mergedFirst.isEmpty()) {
            mergedLast = incoming.lastName
            mergedFirst = incoming.firstName
        } else if (newFullName.isNotEmpty() && newFullName != "$mergedLast $mergedFirst".trim()) {
            overflowNotes.add(newFullName)
        }

        val mergedCompany = pickOrOverflow(base.company, incoming.company)

        // Stage 34: Name contamination check and fallback
        val sanitizedName = NameSanitizer.sanitizeAndFallback(
            aiLastName = incoming.lastName,
            aiFirstName = incoming.firstName,
            aiLastNameKana = incoming.lastNameKana,
            aiFirstNameKana = incoming.firstNameKana,
            aiConfidence = incoming.nameConfidence,
            company = mergedCompany,
            ruleLastName = base.lastName,
            ruleFirstName = base.firstName,
            ruleLastNameKana = base.lastNameKana,
            ruleFirstNameKana = base.firstNameKana,
            ruleConfidence = base.nameConfidence
        )
        if (sanitizedName.isContaminated) {
            mergedLast = sanitizedName.lastName
            mergedFirst = sanitizedName.firstName
        }

        val mergedLastKana = if (sanitizedName.isContaminated) sanitizedName.lastNameKana else if (base.lastNameKana.isEmpty()) incoming.lastNameKana else base.lastNameKana
        val mergedFirstKana = if (sanitizedName.isContaminated) sanitizedName.firstNameKana else if (base.firstNameKana.isEmpty()) incoming.firstNameKana else base.firstNameKana
        val mergedDepartment = pickOrOverflow(base.department, incoming.department)
        val mergedTitle = pickOrOverflow(base.title, incoming.title)

        // Stage 34: Normalize phone/fax grouping without altering digit sequences
        val rawPhoneMain = pickOrOverflow(base.phoneMain, incoming.phoneMain)
        val rawPhoneDirect = pickOrOverflow(base.phoneDirect, incoming.phoneDirect)
        val rawPhoneMobile = pickOrOverflow(base.phoneMobile, incoming.phoneMobile)
        val rawFax = pickOrOverflow(base.fax, incoming.fax)

        val mergedPhoneMain = rawPhoneMain
        val mergedPhoneDirect = rawPhoneDirect
        val mergedPhoneMobile = rawPhoneMobile
        val mergedFax = rawFax
        val mergedEmail = pickOrOverflow(base.email, incoming.email)
        val mergedWebsite = pickOrOverflow(base.website, incoming.website)
        val mergedAddress = pickOrOverflow(base.address, incoming.address)

        // 10D-6: Recognition and back-side merge must not write overflow into notes; keep existing notes only
        val mergedNotes = base.extraNotes.trim()

        return OcrResult(
            lastName = mergedLast,
            firstName = mergedFirst,
            lastNameKana = mergedLastKana,
            firstNameKana = mergedFirstKana,
            company = mergedCompany,
            department = mergedDepartment,
            title = mergedTitle,
            phoneMain = mergedPhoneMain,
            phoneDirect = mergedPhoneDirect,
            phoneMobile = mergedPhoneMobile,
            fax = mergedFax,
            email = mergedEmail,
            website = mergedWebsite,
            address = mergedAddress,
            extraNotes = mergedNotes,
            nameConfidence = incoming.nameConfidence
        )
    }

    private fun startDocumentScanner() {
        if (BuildConfig.DEBUG && AppPreferences.isSimulateNoScanner(this)) {
            Toast.makeText(this, getString(R.string.toast_scanner_fallback), Toast.LENGTH_SHORT).show()
            launchFallbackCamera()
            return
        }
        val options = GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(true)
            .setPageLimit(1)
            .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
            .build()

        val scanner = GmsDocumentScanning.getClient(options)
        scanner.getStartScanIntent(this)
            .addOnSuccessListener { intentSender ->
                documentScannerLauncher.launch(IntentSenderRequest.Builder(intentSender).build())
            }
            .addOnFailureListener {
                Toast.makeText(this, getString(R.string.toast_scanner_fallback), Toast.LENGTH_SHORT).show()
                launchFallbackCamera()
            }
    }

    private fun launchFallbackCamera() {
        try {
            val photoFile = createNewCardImageFile(isCapturingBackSide)
            val photoUri = FileProvider.getUriForFile(
                this,
                "${applicationContext.packageName}.fileprovider",
                photoFile
            )
            pendingFallbackPhotoFile = photoFile
            pendingFallbackPhotoUri = photoUri
            takePictureFallbackLauncher.launch(photoUri)
        } catch (e: Exception) {
            Toast.makeText(this, getString(R.string.toast_camera_error, e.message ?: ""), Toast.LENGTH_LONG).show()
        }
    }

    private fun createNewCardImageFile(isBack: Boolean): File {
        val imageDir = File(filesDir, "meishi_images")
        if (!imageDir.exists()) {
            imageDir.mkdirs()
        }
        val sideTag = if (isBack) "back" else "front"
        return File(imageDir, "meishi_${sideTag}_${System.currentTimeMillis()}.jpg")
    }

    private fun handleAcquiredImageUri(sourceUri: Uri, isBack: Boolean) {
        try {
            val destFile = createNewCardImageFile(isBack)
            val optimized = ImageUtils.saveOptimizedCardImage(this, sourceUri, destFile)
            if (!optimized) {
                contentResolver.openInputStream(sourceUri)?.use { input ->
                    FileOutputStream(destFile).use { output ->
                        input.copyTo(output)
                    }
                }
            }
            val localUri = Uri.fromFile(destFile)
            onImageSavedAndReady(destFile.absolutePath, localUri, isBack)
        } catch (e: Exception) {
            Log.e("AddMeishiActivity", "Failed to read acquired image: ${e.javaClass.simpleName}")
            Toast.makeText(this, getString(R.string.toast_image_read_failed), Toast.LENGTH_LONG).show()
        }
    }

    private fun onImageSavedAndReady(savedPath: String, imageUri: Uri, isBack: Boolean) {
        if (isBack) backPendingRotation = 0 else frontPendingRotation = 0
        if (isBack) {
            currentBackImagePath = savedPath
            showSidePreview(ivBackPreview, savedPath)
        } else {
            currentFrontImagePath = savedPath
            showSidePreview(ivFrontPreview, savedPath)
        }
        runOcrRecognition(imageUri, isBack)
    }

    private fun showSidePreview(targetView: ImageView, path: String) {
        val bitmap = ImageUtils.loadCorrectedBitmap(path)
        if (bitmap != null) {
            targetView.setImageBitmap(bitmap)
            targetView.scaleType = ImageView.ScaleType.FIT_CENTER
            targetView.visibility = View.VISIBLE
        }
    }


    private fun showPreviewFullscreen(isBack: Boolean) {
        val path = if (isBack) currentBackImagePath else currentFrontImagePath
        if (path.isEmpty()) return
        val degrees = if (isBack) backPendingRotation else frontPendingRotation
        val bitmap = rotatedPreviewBitmap(path, degrees) ?: return
        FullscreenImageViewer.show(this, bitmap) { viewer ->
            showPreviewBottomSheet(isBack) {
                val updatedPath = if (isBack) currentBackImagePath else currentFrontImagePath
                val updatedDegrees = if (isBack) backPendingRotation else frontPendingRotation
                rotatedPreviewBitmap(updatedPath, updatedDegrees)?.let { viewer.setImageBitmap(it) }
            }
        }
    }

    private fun showPreviewBottomSheet(isBack: Boolean, onRotated: (() -> Unit)? = null) {
        val bottomSheet = BottomSheetDialog(this)
        val sheetView = layoutInflater.inflate(R.layout.bottom_sheet_image_actions, null)
        bottomSheet.setContentView(sheetView)

        sheetView.findViewById<View>(R.id.bsActionCopy).visibility = View.GONE
        sheetView.findViewById<View>(R.id.bsActionSave).visibility = View.GONE
        sheetView.findViewById<View>(R.id.bsActionReRecognize).visibility = View.GONE
        sheetView.findViewById<View>(R.id.bsActionChangeLangReRecognize)?.visibility = View.GONE

        val rowRotate = sheetView.findViewById<View>(R.id.bsActionRotate)
        val rowRotateLeft = sheetView.findViewById<View>(R.id.bsActionRotateLeft)
        rowRotate.visibility = View.VISIBLE
        rowRotateLeft.visibility = View.VISIBLE

        rowRotate.setOnClickListener {
            bottomSheet.dismiss()
            if (isBack) {
                backPendingRotation = CardImageRotation.calculateNextRotation(backPendingRotation)
                updatePreviewWithRotation(ivBackPreview, currentBackImagePath, backPendingRotation)
            } else {
                frontPendingRotation = CardImageRotation.calculateNextRotation(frontPendingRotation)
                updatePreviewWithRotation(ivFrontPreview, currentFrontImagePath, frontPendingRotation)
            }
            onRotated?.invoke()
        }

        rowRotateLeft.setOnClickListener {
            bottomSheet.dismiss()
            if (isBack) {
                backPendingRotation = CardImageRotation.calculatePreviousRotation(backPendingRotation)
                updatePreviewWithRotation(ivBackPreview, currentBackImagePath, backPendingRotation)
            } else {
                frontPendingRotation = CardImageRotation.calculatePreviousRotation(frontPendingRotation)
                updatePreviewWithRotation(ivFrontPreview, currentFrontImagePath, frontPendingRotation)
            }
            onRotated?.invoke()
        }

        bottomSheet.show()
    }

    private fun rotatedPreviewBitmap(path: String, degrees: Int): Bitmap? {
        val bitmap = ImageUtils.loadCorrectedBitmap(path) ?: return null
        return if (degrees != 0) {
            val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        } else {
            bitmap
        }
    }

    private fun updatePreviewWithRotation(targetView: ImageView, path: String, degrees: Int) {
        val bitmap = rotatedPreviewBitmap(path, degrees) ?: return
        targetView.setImageBitmap(bitmap)
        targetView.scaleType = ImageView.ScaleType.FIT_CENTER
        targetView.visibility = View.VISIBLE
    }

    private fun decodeUprightBitmap(uri: Uri): Bitmap? {
        val orientation = contentResolver.openInputStream(uri)?.use { input ->
            ExifInterface(input).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        } ?: ExifInterface.ORIENTATION_NORMAL

        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, boundsOptions)
        }
        val origW = boundsOptions.outWidth
        val origH = boundsOptions.outHeight
        if (origW <= 0 || origH <= 0) return null

        val maxDimension = 2000
        var sampleSize = 1
        var w = origW
        var h = origH
        while (maxOf(w, h) / 2 >= maxDimension) {
            sampleSize *= 2
            w /= 2
            h /= 2
        }

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = contentResolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, decodeOptions)
        } ?: return null

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
        }
        val currentMax = maxOf(decoded.width, decoded.height)
        if (currentMax > maxDimension) {
            val scale = maxDimension.toFloat() / currentMax.toFloat()
            matrix.postScale(scale, scale)
        }

        if (matrix.isIdentity) return decoded
        val transformed = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        if (transformed != decoded) {
            decoded.recycle()
        }
        return transformed
    }

    private fun runOcrRecognition(uri: Uri, isBackSide: Boolean) {
        try {
            PpocrEngine.init(applicationContext)
            val bitmap = decodeUprightBitmap(uri)
                ?: throw java.io.IOException("Failed to decode image")

            recognitionProgressDialog?.dismiss()
            recognitionProgressDialog = RecognitionProgressDialog(this).apply {
                show(
                    titleRes = R.string.dialog_recognition_title,
                    method = null,
                    onCancel = {
                        currentRecognitionJob?.cancel()
                        Toast.makeText(this@AddMeishiActivity, getString(R.string.toast_recognition_cancelled), Toast.LENGTH_SHORT).show()
                        dismiss()
                    }
                )
            }

            val handleOcrSuccess: (OcrRecognizerManager.OcrBatchOutput, String) -> Unit = { batchOutput, targetLang ->
                val rawText = batchOutput.rawText
                if (rawText.isBlank() && batchOutput.lines.isEmpty()) {
                    recognitionProgressDialog?.dismiss()
                    Toast.makeText(this, getString(R.string.toast_ocr_empty), Toast.LENGTH_SHORT).show()
                } else {
                    val baseFormBeforeScan = captureCurrentFormAsOcrResult()
                    val effectiveOcrLines = batchOutput.lines.ifEmpty {
                        rawText.lines().map { OcrLine(text = it) }
                    }
                    val cardBitmap = try {
                        android.graphics.BitmapFactory.decodeStream(contentResolver.openInputStream(uri))
                    } catch (_: Exception) { null }

                    runCoordinatedRecognition(
                        cardBitmap = cardBitmap,
                        rawText = rawText,
                        effectiveOcrLines = effectiveOcrLines,
                        targetLang = targetLang,
                        baseFormBeforeScan = baseFormBeforeScan,
                        isBackSide = isBackSide,
                        rotationDegrees = batchOutput.rotationDegrees
                    )
                }
            }

            val handleOcrFailure: (Exception) -> Unit = { e ->
                recognitionProgressDialog?.dismiss()
                android.util.Log.w("AddMeishiActivity", "ocr failed: " + e.javaClass.simpleName)
                Toast.makeText(this, getString(R.string.toast_ocr_failed), Toast.LENGTH_LONG).show()
            }

            if (existingCardLang.isBlank() && CardLanguageHelper.isAuto(this)) {
                val fallbackLang = CardLanguageHelper.getPreferredLanguage(this)
                OcrRecognizerManager.recognizeForScanAuto(
                    bitmap = bitmap,
                    fallbackLang = fallbackLang,
                    onSuccess = { batchOutput, detectedLang ->
                        if (batchOutput.rawText.isBlank() && batchOutput.lines.isEmpty()) {
                            handleOcrSuccess(batchOutput, detectedLang ?: fallbackLang)
                            return@recognizeForScanAuto
                        }
                        val existingDetected = detectedCardLang
                        val targetLang = if (isBackSide && existingDetected != null) {
                            existingDetected
                        } else {
                            if (detectedLang != null) {
                                detectedCardLang = detectedLang
                            }
                            detectedLang ?: fallbackLang
                        }
                        handleOcrSuccess(batchOutput, targetLang)
                    },
                    onFailure = handleOcrFailure
                )
            } else {
                val targetLang = getEffectivePreferredLang()
                OcrRecognizerManager.recognizeForScan(
                    bitmap = bitmap,
                    preferredLang = targetLang,
                    onSuccess = { batchOutput ->
                        handleOcrSuccess(batchOutput, targetLang)
                    },
                    onFailure = handleOcrFailure
                )
            }
        } catch (e: Exception) {
            Log.e("AddMeishiActivity", "Failed to read image for OCR: ${e.javaClass.simpleName}")
            Toast.makeText(this, getString(R.string.toast_image_read_failed), Toast.LENGTH_LONG).show()
        }
    }

    private fun showCompareDialog() {
        val first = firstOutcomeEntry ?: return
        val second = secondOutcomeEntry ?: return

        val (primary, secondary) = if (first.method.ordinal <= second.method.ordinal) {
            Pair(first, second)
        } else {
            Pair(second, first)
        }

        data class FieldItem(
            val label: String,
            val primVal: String,
            val secVal: String,
            val isUncertain: Boolean,
            var selectPrimary: Boolean = true
        )

        val pState = primary.mergedState
        val sState = secondary.mergedState

        val fieldItems = mutableListOf(
            FieldItem(getString(R.string.hint_last_name), pState.lastName, sState.lastName, false),
            FieldItem(getString(R.string.hint_first_name), pState.firstName, sState.firstName, false),
            FieldItem(getString(R.string.hint_last_name_kana), pState.lastNameKana, sState.lastNameKana, false),
            FieldItem(getString(R.string.hint_first_name_kana), pState.firstNameKana, sState.firstNameKana, false),
            FieldItem(getString(R.string.hint_company), pState.company, sState.company, false),
            FieldItem(getString(R.string.hint_department), pState.department, sState.department, false),
            FieldItem(getString(R.string.hint_title), pState.title, sState.title, false),
            FieldItem(getString(R.string.hint_phone_main), pState.phoneMain, sState.phoneMain, primary.uncertainFields.contains("phoneMain") || secondary.uncertainFields.contains("phoneMain")),
            FieldItem(getString(R.string.hint_phone_direct), pState.phoneDirect, sState.phoneDirect, primary.uncertainFields.contains("phoneDirect") || secondary.uncertainFields.contains("phoneDirect")),
            FieldItem(getString(R.string.hint_phone_mobile), pState.phoneMobile, sState.phoneMobile, primary.uncertainFields.contains("phoneMobile") || secondary.uncertainFields.contains("phoneMobile")),
            FieldItem(getString(R.string.hint_fax), pState.fax, sState.fax, false),
            FieldItem(getString(R.string.hint_email), pState.email, sState.email, primary.uncertainFields.contains("email") || secondary.uncertainFields.contains("email")),
            FieldItem(getString(R.string.hint_website), pState.website, sState.website, primary.uncertainFields.contains("website") || secondary.uncertainFields.contains("website")),
            FieldItem(getString(R.string.hint_address), pState.address, sState.address, false)
        ).filter { it.primVal.isNotEmpty() || it.secVal.isNotEmpty() }

        val scrollView = ScrollView(this)
        val table = TableLayout(this).apply {
            setPadding(24, 20, 24, 20)
            isStretchAllColumns = true
        }

        fun makeCell(text: String, isHeader: Boolean = false, isSelected: Boolean = false, isDiff: Boolean = false): TextView {
            return TextView(this).apply {
                this.text = text.ifEmpty { "-" }
                textSize = if (isHeader) 13f else 12f
                setPadding(10, 10, 10, 10)
                maxWidth = 320
                if (isHeader) {
                    setTypeface(typeface, Typeface.BOLD)
                    setTextColor(getColor(R.color.text_primary))
                } else if (isSelected) {
                    setTypeface(typeface, Typeface.BOLD)
                    setTextColor(getColor(R.color.action_link))
                } else if (isDiff) {
                    setTextColor(getColor(R.color.text_primary))
                } else {
                    setTextColor(getColor(R.color.text_secondary))
                }
            }
        }

        val primaryName = getMethodDisplayName(primary.method)
        val secondaryName = getMethodDisplayName(secondary.method)

        fun renderTable() {
            table.removeAllViews()
            val headerRow = TableRow(this).apply {
                addView(makeCell(getString(R.string.compare_col_field), isHeader = true))
                addView(makeCell("● $primaryName", isHeader = true))
                addView(makeCell("○ $secondaryName", isHeader = true))
            }
            table.addView(headerRow)

            for (item in fieldItems) {
                val diff = item.primVal.trim() != item.secVal.trim()
                val labelText = buildString {
                    if (diff) append("* ")
                    append(item.label)
                    if (item.isUncertain) append(" ⚠️")
                }
                val row = TableRow(this).apply {
                    addView(makeCell(labelText, isHeader = false, isDiff = diff))
                    val pCell = makeCell(
                        (if (item.selectPrimary) "[✓] " else "[ ] ") + item.primVal,
                        isSelected = item.selectPrimary,
                        isDiff = diff
                    ).apply {
                        setOnClickListener {
                            item.selectPrimary = true
                            renderTable()
                        }
                    }
                    val sCell = makeCell(
                        (if (!item.selectPrimary) "[✓] " else "[ ] ") + item.secVal,
                        isSelected = !item.selectPrimary,
                        isDiff = diff
                    ).apply {
                        setOnClickListener {
                            item.selectPrimary = false
                            renderTable()
                        }
                    }
                    addView(pCell)
                    addView(sCell)
                }
                table.addView(row)
            }
        }

        renderTable()
        scrollView.addView(table)

        AlertDialog.Builder(this)
            .setTitle(getString(R.string.dialog_compare_multi_title))
            .setView(scrollView)
            .setPositiveButton(getString(R.string.dialog_compare_apply_selection)) { _, _ ->
                val chosenResult = OcrResult(
                    lastName = fieldItems.firstOrNull { it.label == getString(R.string.hint_last_name) }?.let { if (it.selectPrimary) it.primVal else it.secVal } ?: pState.lastName,
                    firstName = fieldItems.firstOrNull { it.label == getString(R.string.hint_first_name) }?.let { if (it.selectPrimary) it.primVal else it.secVal } ?: pState.firstName,
                    lastNameKana = fieldItems.firstOrNull { it.label == getString(R.string.hint_last_name_kana) }?.let { if (it.selectPrimary) it.primVal else it.secVal } ?: pState.lastNameKana,
                    firstNameKana = fieldItems.firstOrNull { it.label == getString(R.string.hint_first_name_kana) }?.let { if (it.selectPrimary) it.primVal else it.secVal } ?: pState.firstNameKana,
                    company = fieldItems.firstOrNull { it.label == getString(R.string.hint_company) }?.let { if (it.selectPrimary) it.primVal else it.secVal } ?: pState.company,
                    department = fieldItems.firstOrNull { it.label == getString(R.string.hint_department) }?.let { if (it.selectPrimary) it.primVal else it.secVal } ?: pState.department,
                    title = fieldItems.firstOrNull { it.label == getString(R.string.hint_title) }?.let { if (it.selectPrimary) it.primVal else it.secVal } ?: pState.title,
                    phoneMain = fieldItems.firstOrNull { it.label == getString(R.string.hint_phone_main) }?.let { if (it.selectPrimary) it.primVal else it.secVal } ?: pState.phoneMain,
                    phoneDirect = fieldItems.firstOrNull { it.label == getString(R.string.hint_phone_direct) }?.let { if (it.selectPrimary) it.primVal else it.secVal } ?: pState.phoneDirect,
                    phoneMobile = fieldItems.firstOrNull { it.label == getString(R.string.hint_phone_mobile) }?.let { if (it.selectPrimary) it.primVal else it.secVal } ?: pState.phoneMobile,
                    fax = fieldItems.firstOrNull { it.label == getString(R.string.hint_fax) }?.let { if (it.selectPrimary) it.primVal else it.secVal } ?: pState.fax,
                    email = fieldItems.firstOrNull { it.label == getString(R.string.hint_email) }?.let { if (it.selectPrimary) it.primVal else it.secVal } ?: pState.email,
                    website = fieldItems.firstOrNull { it.label == getString(R.string.hint_website) }?.let { if (it.selectPrimary) it.primVal else it.secVal } ?: pState.website,
                    address = fieldItems.firstOrNull { it.label == getString(R.string.hint_address) }?.let { if (it.selectPrimary) it.primVal else it.secVal } ?: pState.address,
                    extraNotes = "" // Rule 13: must stay empty
                )
                overwriteFormWithState(chosenResult)
                tvParserStatus.text = getString(R.string.status_parser_applied_format, primaryName)
            }
            .setNeutralButton(primaryName) { _, _ ->
                overwriteFormWithState(pState.copy(extraNotes = ""))
                tvParserStatus.text = getString(R.string.status_parser_applied_format, primaryName)
            }
            .setNegativeButton(getString(R.string.dialog_btn_cancel), null)
            .show()
    }

    private fun assembleMeishiFromForm(): Meishi {
        val lastName = etLastName.text.toString().trim()
        val firstName = etFirstName.text.toString().trim()
        val lastNameKana = etLastNameKana.text.toString().trim()
        val firstNameKana = etFirstNameKana.text.toString().trim()
        val company = etCompany.text.toString().trim()
        val department = etDepartment.text.toString().trim()
        val title = etTitle.text.toString().trim()
        val phoneMain = etPhoneMain.text.toString().trim()
        val phoneDirect = etPhoneDirect.text.toString().trim()
        val phoneMobile = etPhoneMobile.text.toString().trim()
        val fax = etFax.text.toString().trim()
        val email = etEmail.text.toString().trim()
        val website = etWebsite.text.toString().trim()
        val address = etAddress.text.toString().trim()
        val notes = etNotes.text.toString().trim()

        val createdAtValue = if (editMeishiId != -1L) {
            existingCreatedAt
        } else {
            LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
        }

        return Meishi(
            id = if (editMeishiId != -1L) editMeishiId else 0,
            lastName = lastName,
            firstName = firstName,
            lastNameKana = lastNameKana,
            firstNameKana = firstNameKana,
            company = company,
            department = department,
            title = title,
            phoneMain = phoneMain,
            phoneDirect = phoneDirect,
            phoneMobile = phoneMobile,
            fax = fax,
            email = email,
            website = website,
            address = address,
            notes = notes,
            tags = currentTags.toList(),
            imagePath = currentFrontImagePath,
            backImagePath = currentBackImagePath,
            createdAt = createdAtValue,
            cardLang = existingCardLang.ifBlank { detectedCardLang },
        )
    }

    private fun initiateSaveWorkflow() {
        val candidate = assembleMeishiFromForm()
        if (candidate.lastName.isEmpty()) {
            Toast.makeText(this, getString(R.string.toast_input_last_name), Toast.LENGTH_SHORT).show()
            return
        }

        // Run unified duplicate check here for both manual entry and scanned cards
        val allExistingCards = dbHelper.getAllMeishi()
        val duplicateResult = MeishiDuplicateDetector.findTopDuplicate(
            context = this,
            target = candidate,
            existingCards = allExistingCards,
            excludeId = editMeishiId
        )

        if (duplicateResult != null) {
            showDuplicateResolutionDialog(candidate, duplicateResult)
        } else {
            executeDirectSave(candidate)
        }
    }

    private fun showDuplicateResolutionDialog(candidate: Meishi, dupResult: DuplicateCheckResult) {
        val matched = dupResult.matchedCard
        val (reasonItems, isNameOnly) = DuplicateDiffEngine.analyzeDuplicateReasons(this, matched, candidate)

        val dialog = DuplicateDiffDialog(
            context = this,
            existing = matched,
            incoming = candidate,
            reasons = reasonItems,
            isNameOnlyMatch = isNameOnly,
            currentIndex = 1,
            totalDuplicates = 1,
            scenario = DuplicateScenario.ADD_CARD,
            incomingFrontRotationDegrees = frontPendingRotation,
            onDecision = { choice ->
                when (choice) {
                    is DuplicateUserChoice.Merge -> {
                        persistCardWithRotationTransaction(
                            card = candidate,
                            isMerge = true,
                            successToastRes = R.string.toast_card_merged,
                            dbAction = { preparedCandidate ->
                                val (mergedFromDiff, _) = DuplicateDiffEngine.createMergedMeishi(matched, preparedCandidate, choice.fieldChoices)
                                val finalCard = applyIncomingImagePriority(mergedFromDiff, preparedCandidate)
                                dbHelper.updateMeishi(finalCard).toLong()
                            }
                        )
                    }
                    is DuplicateUserChoice.KeepBoth -> {
                        executeDirectSave(candidate)
                    }
                    is DuplicateUserChoice.Skip,
                    is DuplicateUserChoice.Abort -> {
                        // Stay on edit screen on skip/abort without changing isSaving
                    }
                }
            }
        )
        dialog.show()
    }

    private fun prepareRotatedCandidate(candidate: Meishi): Pair<Meishi, List<File>>? {
        val newFiles = mutableListOf<File>()
        var newFrontPath = candidate.imagePath
        var newBackPath = candidate.backImagePath

        if (frontPendingRotation != 0 && newFrontPath.isNotBlank()) {
            val destFile = createNewCardImageFile(isBack = false)
            if (ImageUtils.saveRotatedCardImageToNewFile(newFrontPath, destFile, frontPendingRotation.toFloat())) {
                newFiles.add(destFile)
                newFrontPath = destFile.absolutePath
            } else {
                try { if (destFile.exists()) destFile.delete() } catch (_: Exception) {}
                cleanFiles(newFiles)
                return null
            }
        }
        if (backPendingRotation != 0 && newBackPath.isNotBlank()) {
            val destFile = createNewCardImageFile(isBack = true)
            if (ImageUtils.saveRotatedCardImageToNewFile(newBackPath, destFile, backPendingRotation.toFloat())) {
                newFiles.add(destFile)
                newBackPath = destFile.absolutePath
            } else {
                try { if (destFile.exists()) destFile.delete() } catch (_: Exception) {}
                cleanFiles(newFiles)
                return null
            }
        }
        val preparedCard = candidate.copy(
            imagePath = newFrontPath,
            backImagePath = newBackPath
        )
        return Pair(preparedCard, newFiles)
    }

    private fun cleanFiles(files: List<File>) {
        for (f in files) {
            try { if (f.exists()) f.delete() } catch (_: Exception) {}
        }
    }

    private fun cleanReplacedFilesOnSuccess(isMerge: Boolean) {
        val existingCard = if (editMeishiId != -1L) dbHelper.getMeishiById(editMeishiId) else null
        
        // Clean up replaced front image file
        if (frontPendingRotation != 0 && currentFrontImagePath.isNotBlank()) {
            val isReimported = existingCard == null || currentFrontImagePath != existingCard.imagePath
            if (isReimported) {
                // New card or re-imported image in edit mode: delete replaced initial import file I
                try { File(currentFrontImagePath).delete() } catch (_: Exception) {}
            } else if (!isMerge) {
                // Edit mode with rotation only (no re-import): delete replaced original file O on non-Merge paths (save/KeepBoth)
                try { File(currentFrontImagePath).delete() } catch (_: Exception) {}
            }
        }

        // Clean up replaced back image file
        if (backPendingRotation != 0 && currentBackImagePath.isNotBlank()) {
            val isReimported = existingCard == null || currentBackImagePath != existingCard.backImagePath
            if (isReimported) {
                try { File(currentBackImagePath).delete() } catch (_: Exception) {}
            } else if (!isMerge) {
                try { File(currentBackImagePath).delete() } catch (_: Exception) {}
            }
        }
    }

    private fun executeDirectSave(card: Meishi) {
        val toastRes = if (editMeishiId != -1L) R.string.toast_card_updated else R.string.toast_card_saved
        persistCardWithRotationTransaction(
            card = card,
            isMerge = false,
            successToastRes = toastRes,
            dbAction = { preparedCard ->
                if (editMeishiId != -1L) {
                    dbHelper.updateMeishi(preparedCard).toLong()
                } else {
                    dbHelper.insertMeishi(preparedCard)
                }
            }
        )
    }

    private fun persistCardWithRotationTransaction(
        card: Meishi,
        isMerge: Boolean,
        successToastRes: Int,
        dbAction: suspend (preparedCard: Meishi) -> Long
    ) {
        if (isSaving) return
        isSaving = true
        btnSave.isEnabled = false

        lifecycleScope.launch {
            var newlyCreatedFiles = emptyList<File>()
            var success = false
            withContext(Dispatchers.IO + NonCancellable) {
                try {
                    val rotatedPair = prepareRotatedCandidate(card)
                    if (rotatedPair != null) {
                        val (preparedCard, newFiles) = rotatedPair
                        newlyCreatedFiles = newFiles
                        val rowsOrId = dbAction(preparedCard)
                        if (rowsOrId > 0) {
                            success = true
                            cleanReplacedFilesOnSuccess(isMerge = isMerge)
                        } else {
                            cleanFiles(newlyCreatedFiles)
                        }
                    }
                } catch (_: Exception) {
                    cleanFiles(newlyCreatedFiles)
                }
            }
            withContext(Dispatchers.Main) {
                if (!isFinishing && !isDestroyed) {
                    if (success) {
                        Toast.makeText(this@AddMeishiActivity, getString(successToastRes), Toast.LENGTH_SHORT).show()
                        finish()
                    } else {
                        isSaving = false
                        btnSave.isEnabled = true
                        Toast.makeText(this@AddMeishiActivity, getString(R.string.toast_save_photo_failed), Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    private var currentRecognitionJob: Job? = null
    private var recognitionProgressDialog: RecognitionProgressDialog? = null

    private fun runCoordinatedRecognition(
        cardBitmap: Bitmap?,
        rawText: String,
        effectiveOcrLines: List<OcrLine>,
        targetLang: String,
        baseFormBeforeScan: OcrResult,
        isBackSide: Boolean,
        rotationDegrees: Float = 0f
    ) {
        val recognizers = mapOf(
            RecognitionPlanner.Method.EXTERNAL to ExternalGeminiRecognizer(this),
            RecognitionPlanner.Method.LOCAL_DIRECT to LocalDirectAiRecognizer { generativeModel },
            RecognitionPlanner.Method.RULES to RulesRecognizer()
        )
        val coordinator = RecognitionCoordinator(recognizers) { MeishiDatabaseHelper(this).getAllMeishi() }

        var rotatedCardBitmap: Bitmap? = null
        val inputBitmap = if (cardBitmap != null && rotationDegrees != 0f) {
            Bitmap.createBitmap(
                cardBitmap, 0, 0, cardBitmap.width, cardBitmap.height,
                Matrix().apply { postRotate(rotationDegrees) }, true
            ).also { if (it !== cardBitmap) rotatedCardBitmap = it }
        } else {
            cardBitmap
        }

        val input = RecognitionInput(
            bitmap = inputBitmap,
            ocrLines = effectiveOcrLines,
            rawText = rawText,
            preferredLang = targetLang
        )

        firstOutcomeEntry = null
        secondOutcomeEntry = null

        val externalAvailable = AppPreferences.isExternalAvailable(this)
        val localDirectAvailable = cardBitmap != null && AppPreferences.isAiDirectImageRead(this)

        var hasNotifiedFallback = false

        val primaryMethod = when {
            externalAvailable -> RecognitionPlanner.Method.EXTERNAL
            localDirectAvailable -> RecognitionPlanner.Method.LOCAL_DIRECT
            else -> RecognitionPlanner.Method.RULES
        }

        if (recognitionProgressDialog == null) {
            recognitionProgressDialog = RecognitionProgressDialog(this).apply {
                show(
                    titleRes = R.string.dialog_recognition_title,
                    method = primaryMethod,
                    onCancel = {
                        currentRecognitionJob?.cancel()
                        Toast.makeText(this@AddMeishiActivity, getString(R.string.toast_recognition_cancelled), Toast.LENGTH_SHORT).show()
                        dismiss()
                    }
                )
            }
        }
        recognitionProgressDialog?.setSecondStageByMethod(primaryMethod)

        currentRecognitionJob?.cancel()
        currentRecognitionJob = lifecycleScope.launch {

            try {
                val coordResult = coordinator.coordinate(
                    input = input,
                    externalAvailable = externalAvailable,
                    localDirectAvailable = localDirectAvailable,                    onOutcome = { outcome ->
                        if (outcome is RecognizeOutcome.Failure && outcome.method == RecognitionPlanner.Method.EXTERNAL) {
                            if (outcome.errorType == com.tzangzen.meishiire.recognition.RecognitionErrorType.API_KEY_INVALID) {
                                AppPreferences.getExternalProvider(this@AddMeishiActivity)?.let { AppPreferences.setProviderKeyInvalid(this@AddMeishiActivity, it, true) }
                            }
                            runOnUiThread {
                                if (!hasNotifiedFallback) {
                                    hasNotifiedFallback = true
                                    val fallbackTargetIsLocal = localDirectAvailable
                                    val resId = when (outcome.errorType) {
                                        com.tzangzen.meishiire.recognition.RecognitionErrorType.API_KEY_INVALID ->
                                            if (fallbackTargetIsLocal) R.string.toast_fallback_invalid_key_both else R.string.toast_fallback_invalid_key_rules
                                        com.tzangzen.meishiire.recognition.RecognitionErrorType.NETWORK_ERROR ->
                                            if (fallbackTargetIsLocal) R.string.toast_fallback_network_both else R.string.toast_fallback_network_rules
                                        com.tzangzen.meishiire.recognition.RecognitionErrorType.TIMEOUT ->
                                            if (fallbackTargetIsLocal) R.string.toast_fallback_timeout_both else R.string.toast_fallback_timeout_rules
                                        else ->
                                            if (fallbackTargetIsLocal) R.string.toast_fallback_error_both else R.string.toast_fallback_error_rules
                                    }
                                    val providerName = ExternalProviders.displayName(
                                        this@AddMeishiActivity,
                                        AppPreferences.getExternalProvider(this@AddMeishiActivity)
                                    )
                                    Toast.makeText(this@AddMeishiActivity, getString(resId, providerName), Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    }
                )

                runOnUiThread {
                    if (coordResult.successfulOutcomes.isNotEmpty()) {
                        val best = coordResult.successfulOutcomes.first()
                        val merged = mergeOcrIntoBaseState(baseFormBeforeScan, best.result, isBackSide)
                        val sanitizedMerged = merged.copy(extraNotes = "")
                        firstOutcomeEntry = FormOutcomeEntry(best.method, sanitizedMerged, best.uncertainFields)
                        overwriteFormWithState(sanitizedMerged)
                        layoutParserBar.visibility = View.VISIBLE
                        val name = getMethodDisplayName(best.method)
                        tvParserStatus.text = getString(R.string.status_parser_applied_format, name)

                        if (coordResult.successfulOutcomes.size > 1) {
                            val second = coordResult.successfulOutcomes[1]
                            val secondMerged = mergeOcrIntoBaseState(baseFormBeforeScan, second.result, isBackSide).copy(extraNotes = "")
                            secondOutcomeEntry = FormOutcomeEntry(second.method, secondMerged, second.uncertainFields)
                            val hasDiff = firstOutcomeEntry!!.mergedState.lastName != secondMerged.lastName ||
                                    firstOutcomeEntry!!.mergedState.firstName != secondMerged.firstName ||
                                    firstOutcomeEntry!!.mergedState.company != secondMerged.company ||
                                    firstOutcomeEntry!!.mergedState.department != secondMerged.department ||
                                    firstOutcomeEntry!!.mergedState.title != secondMerged.title ||
                                    firstOutcomeEntry!!.mergedState.phoneMain != secondMerged.phoneMain ||
                                    firstOutcomeEntry!!.mergedState.phoneDirect != secondMerged.phoneDirect ||
                                    firstOutcomeEntry!!.mergedState.phoneMobile != secondMerged.phoneMobile ||
                                    firstOutcomeEntry!!.mergedState.email != secondMerged.email ||
                                    firstOutcomeEntry!!.mergedState.website != secondMerged.website ||
                                    firstOutcomeEntry!!.mergedState.address != secondMerged.address
                            if (hasDiff) {
                                btnCompareParsers.text = getString(R.string.btn_compare_available)
                                btnCompareParsers.visibility = View.VISIBLE
                            } else {
                                btnCompareParsers.visibility = View.GONE
                            }
                        } else {
                            btnCompareParsers.visibility = View.GONE
                        }
                    }
                }
            } finally {
                rotatedCardBitmap?.recycle()
                recognitionProgressDialog?.dismiss()
            }
        }
    }
}
