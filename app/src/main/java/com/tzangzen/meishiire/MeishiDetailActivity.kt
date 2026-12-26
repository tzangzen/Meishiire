package com.tzangzen.meishiire

import com.tzangzen.meishiire.util.EdgeToEdgeHelper

import com.tzangzen.meishiire.recognition.ExternalGeminiRecognizer
import com.tzangzen.meishiire.recognition.LocalDirectAiRecognizer
import com.tzangzen.meishiire.recognition.RulesRecognizer
import com.tzangzen.meishiire.recognition.RecognitionCoordinator
import com.tzangzen.meishiire.recognition.RecognitionInput
import com.tzangzen.meishiire.recognition.RecognitionPlanner
import com.tzangzen.meishiire.recognition.RecognizeOutcome
import com.tzangzen.meishiire.recognition.RecognitionErrorType
import com.tzangzen.meishiire.parser.NameSanitizer
import android.graphics.Bitmap
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ObjectAnimator
import com.tzangzen.meishiire.ui.FullscreenImageViewer
import android.view.Gravity
import android.view.ViewGroup
import android.view.animation.AccelerateDecelerateInterpolator
import kotlin.math.roundToInt
import com.google.android.material.bottomsheet.BottomSheetDialog

import android.app.DatePickerDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.os.Bundle
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.common.FeatureStatus
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

import android.os.Environment
import android.provider.ContactsContract
import android.provider.MediaStore
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import com.tzangzen.meishiire.util.PaddleLangJudge
import com.tzangzen.meishiire.util.CardLanguageHelper
import com.tzangzen.meishiire.util.OcrRecognizerManager
import com.tzangzen.meishiire.util.PpocrEngine
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.floatingactionbutton.FloatingActionButton
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MeishiDetailActivity : AppCompatActivity() {
    private lateinit var memoAdapter: MeetingMemoAdapter
    private lateinit var relationAdapter: RelatedMeishiAdapter
    private lateinit var rvRelatedMeishi: RecyclerView
    private lateinit var tvEmptyRelations: TextView
    private lateinit var sectionRelations: View

    private lateinit var rvMeetingMemos: RecyclerView
    private lateinit var tvEmptyMemos: TextView
    private lateinit var sectionMeetingMemos: View

    private lateinit var tvEmptyTags: TextView
    private lateinit var chipGroupDetailTags: ChipGroup
    private lateinit var btnAddTag: View

    private lateinit var dbHelper: MeishiDatabaseHelper
    private var meishiId: Long = -1
    private var currentMeishi: Meishi? = null
    private var isRotatingImage: Boolean = false

    private lateinit var ivCardImage: ImageView
    private lateinit var ivBackCardImage: ImageView
    private lateinit var digitalCardFull: FrameLayout
    private lateinit var btnFlipCard: FloatingActionButton
    private var showingBackSide: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_meishi_detail)

        val rootLayout = findViewById<android.view.View>(R.id.rootLayoutDetail) ?: findViewById(android.R.id.content)
        EdgeToEdgeHelper.applyEdgeToEdge(this, rootLayout, applyTopPadding = true, applyBottomPadding = true)
        val toolbar = findViewById<com.google.android.material.appbar.MaterialToolbar>(R.id.toolbarDetail)
        setSupportActionBar(toolbar)
        toolbar.setNavigationOnClickListener { finish() }
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        dbHelper = MeishiDatabaseHelper(this)
        meishiId = intent.getLongExtra("extra_meishi_id", -1)
        initMeetingMemosSection()
        initRelationsSection()

        ivCardImage = findViewById(R.id.ivCardImage)
        ivBackCardImage = findViewById(R.id.ivBackCardImage)
        digitalCardFull = findViewById(R.id.digitalCardFull)
        btnFlipCard = findViewById(R.id.btnFlipCard)
        setupDigitalCardAspectRatio()

        tvEmptyTags = findViewById(R.id.tvEmptyTags)
        chipGroupDetailTags = findViewById(R.id.chipGroupDetailTags)
        btnAddTag = findViewById(R.id.btnAddTag)
        btnAddTag.setOnClickListener {
            showAddTagDialog()
        }

        btnFlipCard.setOnClickListener {
            toggleCardSide()
        }

        setupImageLongClick()
    }

    override fun onResume() {
        super.onResume()
        loadMeishiDetail()
    }

    private var isFlipping = false

    private fun setupDigitalCardAspectRatio() {
        val container = findViewById<View>(R.id.containerCardImage) ?: return
        val applySize = Runnable {
            val containerW = container.width - container.paddingLeft - container.paddingRight
            val containerH = container.height - container.paddingTop - container.paddingBottom
            if (containerW <= 0 || containerH <= 0) return@Runnable
            val targetW = minOf(containerW, (containerH * 91f / 55f).roundToInt())
            val targetH = minOf(containerH, (targetW * 55f / 91f).roundToInt())
            val lp = digitalCardFull.layoutParams as? FrameLayout.LayoutParams ?: return@Runnable
            if (lp.width != targetW || lp.height != targetH || lp.gravity != Gravity.CENTER) {
                lp.width = targetW
                lp.height = targetH
                lp.gravity = Gravity.CENTER
                digitalCardFull.layoutParams = lp
            }
        }
        container.addOnLayoutChangeListener { _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
            val sizeChanged = (right - left) != (oldRight - oldLeft) || (bottom - top) != (oldBottom - oldTop)
            if (sizeChanged) {
                container.post(applySize)
            }
        }
        container.post(applySize)
    }

    private fun toggleCardSide() {
        val card = currentMeishi ?: return
        val hasFront = card.imagePath.isNotEmpty() && File(card.imagePath).exists()
        val hasBack = card.backImagePath.isNotEmpty() && File(card.backImagePath).exists()

        if (!hasBack || isFlipping) return

        val container = findViewById<View>(R.id.containerCardImage) ?: ivCardImage
        val distance = 8000
        val scale = resources.displayMetrics.density * distance
        container.cameraDistance = scale

        isFlipping = true
        val flipOut = ObjectAnimator.ofFloat(container, "rotationY", 0f, 90f).apply {
            duration = 180
            interpolator = AccelerateDecelerateInterpolator()
        }
        val flipIn = ObjectAnimator.ofFloat(container, "rotationY", -90f, 0f).apply {
            duration = 180
            interpolator = AccelerateDecelerateInterpolator()
        }

        flipOut.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                showingBackSide = !showingBackSide
                if (showingBackSide) {
                    ivCardImage.visibility = View.GONE
                    digitalCardFull.visibility = View.GONE
                    ivBackCardImage.visibility = View.VISIBLE
                } else {
                    ivBackCardImage.visibility = View.GONE
                    if (hasFront) {
                        ivCardImage.visibility = View.VISIBLE
                        digitalCardFull.visibility = View.GONE
                    } else {
                        ivCardImage.visibility = View.GONE
                        digitalCardFull.visibility = View.VISIBLE
                    }
                }
                flipIn.start()
            }
        })

        flipIn.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                isFlipping = false
            }
        })

        flipOut.start()
    }

    private fun setupImageLongClick() {
        // Single tap: open fullscreen image viewer
        val clickListener = View.OnClickListener { v ->
            val card = currentMeishi ?: return@OnClickListener
            val isBack = (v.id == R.id.ivBackCardImage) || showingBackSide
            val path = if (isBack) card.backImagePath else card.imagePath
            if (path.isNotBlank() && File(path).exists()) {
                showFullscreenImageViewer(path)
            }
        }

        // Long press: open action bottom sheet
        val longClickListener = View.OnLongClickListener { v ->
            val card = currentMeishi ?: return@OnLongClickListener false
            val isBack = (v.id == R.id.ivBackCardImage) || showingBackSide
            val path = if (isBack) card.backImagePath else card.imagePath
            if (path.isNotBlank() && File(path).exists()) {
                showImageBottomSheet(path, showRotate = true, showReRecognize = true, isBack = isBack)
                true
            } else {
                false
            }
        }

        ivCardImage.setOnClickListener(clickListener)
        ivCardImage.setOnLongClickListener(longClickListener)

        ivBackCardImage.setOnClickListener(clickListener)
        ivBackCardImage.setOnLongClickListener(longClickListener)
    }

    private fun showFullscreenImageViewer(imagePath: String) {
        val bitmap = ImageUtils.loadCorrectedBitmap(imagePath) ?: BitmapFactory.decodeFile(imagePath) ?: return
        FullscreenImageViewer.show(this, bitmap) {
            showImageBottomSheet(imagePath, showRotate = false, showReRecognize = false)
        }
    }

    private fun showImageBottomSheet(
        imagePath: String,
        showRotate: Boolean,
        showReRecognize: Boolean,
        isBack: Boolean = false
    ) {
        val bottomSheet = BottomSheetDialog(this)
        val sheetView = layoutInflater.inflate(R.layout.bottom_sheet_image_actions, null)
        bottomSheet.setContentView(sheetView)

        val rowCopy = sheetView.findViewById<View>(R.id.bsActionCopy)
        val rowSave = sheetView.findViewById<View>(R.id.bsActionSave)
        val rowRotate = sheetView.findViewById<View>(R.id.bsActionRotate)
        val rowRotateLeft = sheetView.findViewById<View>(R.id.bsActionRotateLeft)
        val rowReRecognize = sheetView.findViewById<View>(R.id.bsActionReRecognize)
        val rowChangeLang = sheetView.findViewById<View>(R.id.bsActionChangeLangReRecognize)

        // Explicitly set visibility for every row
        rowCopy.visibility = View.VISIBLE
        rowSave.visibility = View.VISIBLE
        rowRotate.visibility = if (showRotate) View.VISIBLE else View.GONE
        rowRotateLeft.visibility = if (showRotate) View.VISIBLE else View.GONE
        rowReRecognize.visibility = if (showReRecognize) View.VISIBLE else View.GONE
        rowChangeLang?.visibility = if (showReRecognize) View.VISIBLE else View.GONE

        rowCopy.setOnClickListener {
            bottomSheet.dismiss()
            copyImageToClipboard(imagePath)
        }

        rowSave.setOnClickListener {
            bottomSheet.dismiss()
            saveImageToGallery(imagePath)
        }

        if (showRotate) {
            rowRotate.setOnClickListener {
                executeImageRotation(imagePath, 90f, isBack, bottomSheet)
            }
            rowRotateLeft.setOnClickListener {
                executeImageRotation(imagePath, 270f, isBack, bottomSheet)
            }
        }

        if (showReRecognize) {
            rowReRecognize.setOnClickListener {
                bottomSheet.dismiss()
                reRecognizeImage(imagePath)
            }
            rowChangeLang?.setOnClickListener {
                bottomSheet.dismiss()
                showLanguageSelectDialog(imagePath)
            }
        }

        bottomSheet.show()
    }

    private fun executeImageRotation(
        imagePath: String,
        degrees: Float,
        isBack: Boolean,
        bottomSheet: BottomSheetDialog
    ) {
        if (isRotatingImage) return
        isRotatingImage = true
        bottomSheet.dismiss()
        Thread {
            val success = try {
                ImageUtils.rotateCardImageFileInPlace(imagePath, degrees)
            } catch (_: Exception) {
                false
            }
            runOnUiThread {
                try {
                    if (!isFinishing && !isDestroyed) {
                        if (success) {
                            val newBmp = ImageUtils.loadCorrectedBitmap(imagePath)
                            if (isBack) {
                                ivBackCardImage.setImageBitmap(newBmp)
                            } else {
                                ivCardImage.setImageBitmap(newBmp)
                            }
                        } else {
                            Toast.makeText(this, getString(R.string.toast_save_photo_failed), Toast.LENGTH_SHORT).show()
                        }
                    }
                } finally {
                    isRotatingImage = false
                }
            }
        }.start()
    }

    private fun copyImageToClipboard(imagePath: String) {
        try {
            val file = File(imagePath)
            val uri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", file)
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = ClipData.newUri(contentResolver, "Business Card Image", uri)
            clipboard.setPrimaryClip(clip)
            Toast.makeText(this, getString(R.string.toast_copy_image_success), Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, getString(R.string.toast_save_photo_failed), Toast.LENGTH_SHORT).show()
        }
    }

    private fun saveImageToGallery(imagePath: String) {
        val file = File(imagePath)
        if (!file.exists()) {
            Toast.makeText(this, getString(R.string.toast_save_photo_failed), Toast.LENGTH_SHORT).show()
            return
        }

        Thread {
            try {
                val card = currentMeishi
                val rawName = if (card != null) "${card.lastName}_${card.firstName}".trim().trim('_') else ""
                val cleanName = rawName.filter { it.isLetterOrDigit() || it == '_' }
                val namePart = if (cleanName.isNotEmpty()) cleanName else "Card"
                val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
                val displayName = "Meishi_${namePart}_${timeStamp}.jpg"

                val resolver = applicationContext.contentResolver
                val contentValues = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Meishiire")
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                }

                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { out ->
                        FileInputStream(file).use { input ->
                            input.copyTo(out)
                        }
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        contentValues.clear()
                        contentValues.put(MediaStore.Images.Media.IS_PENDING, 0)
                        resolver.update(uri, contentValues, null, null)
                    }
                    runOnUiThread {
                        Toast.makeText(this, getString(R.string.toast_save_photo_success), Toast.LENGTH_SHORT).show()
                    }
                } else {
                    runOnUiThread {
                        Toast.makeText(this, getString(R.string.toast_save_photo_failed), Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    Toast.makeText(this, getString(R.string.toast_save_photo_failed), Toast.LENGTH_SHORT).show()
                }
            }
        }.start()
    }


    private fun showLanguageSelectDialog(imagePath: String) {
        val card = currentMeishi ?: return
        val supportedLangs = CardLanguageHelper.SUPPORTED_LANGS
        val currentLang = card.cardLang.orEmpty().ifBlank { CardLanguageHelper.getPreferredLanguage(this) }
        var selectedIndex = supportedLangs.indexOf(currentLang)
        if (selectedIndex < 0) selectedIndex = 0

        val langDisplayNames = supportedLangs.map { CardLanguageHelper.getLanguageLabel(this, it) }.toTypedArray()

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.dialog_select_card_lang_title)
            .setSingleChoiceItems(langDisplayNames, selectedIndex) { _, which ->
                selectedIndex = which
            }
            .setPositiveButton(R.string.btn_re_recognize_confirm) { _, _ ->
                val chosenLang = supportedLangs[selectedIndex]
                reRecognizeImage(imagePath, chosenLang, isLanguageChange = true)
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun reRecognizeImage(
        imagePath: String,
        overrideLang: String? = null,
        isLanguageChange: Boolean = false
    ) {
        val file = File(imagePath)
        if (!file.exists()) return

        val card = currentMeishi ?: return
        val isAutoDetect = overrideLang == null && card.cardLang.isNullOrBlank() && CardLanguageHelper.isAuto(this)
        val initialLang = overrideLang ?: card.cardLang.orEmpty().ifBlank { CardLanguageHelper.getPreferredLanguage(this) }

        PpocrEngine.init(applicationContext)
        val bitmap = BitmapFactory.decodeFile(imagePath) ?: return

        var isCancelled = false
        val progressDialog = RecognitionProgressDialog(this).apply {
            show(
                titleRes = R.string.dialog_re_recognition_title,
                method = null,
                onCancel = {
                    isCancelled = true
                    dismiss()
                }
            )
        }

        val recognizers = mapOf(
            RecognitionPlanner.Method.EXTERNAL to ExternalGeminiRecognizer(this),
            RecognitionPlanner.Method.LOCAL_DIRECT to LocalDirectAiRecognizer { Generation.getClient() },
            RecognitionPlanner.Method.RULES to RulesRecognizer()
        )
        val coordinator = RecognitionCoordinator(recognizers)

        fun proceed(
            batchOutput: OcrRecognizerManager.OcrBatchOutput,
            resolvedLang: String,
            resolvedLangChange: Boolean
        ) {
                if (isCancelled || isFinishing || isDestroyed) {
                    progressDialog.dismiss()
                    return
                }

                val lines = batchOutput.lines
                if (lines.isEmpty()) {
                    progressDialog.dismiss()
                    Toast.makeText(this, getString(R.string.toast_ocr_empty), Toast.LENGTH_SHORT).show()
                    return
                }

                val rawText = batchOutput.rawText

                val externalAvailable = AppPreferences.isExternalAvailable(this@MeishiDetailActivity)
                val localDirectAvailable = bitmap != null && AppPreferences.isAiDirectImageRead(this@MeishiDetailActivity)

                val primaryMethod = when {
                    externalAvailable -> RecognitionPlanner.Method.EXTERNAL
                    localDirectAvailable -> RecognitionPlanner.Method.LOCAL_DIRECT
                    else -> RecognitionPlanner.Method.RULES
                }
                progressDialog.setSecondStageByMethod(primaryMethod)

                var rotatedBitmap: Bitmap? = null
                val inputBitmap = if (batchOutput.rotationDegrees != 0f) {
                    Bitmap.createBitmap(
                        bitmap, 0, 0, bitmap.width, bitmap.height,
                        Matrix().apply { postRotate(batchOutput.rotationDegrees) }, true
                    ).also { if (it !== bitmap) rotatedBitmap = it }
                } else {
                    bitmap
                }

                val input = RecognitionInput(
                    bitmap = inputBitmap,
                    ocrLines = lines,
                    rawText = rawText,
                    preferredLang = resolvedLang
                )

                var hasNotifiedFallback = false
                var primaryResultApplied = false

                lifecycleScope.launch {
                    try {
                        val coordResult = coordinator.coordinate(
                            input = input,
                            externalAvailable = externalAvailable,
                            localDirectAvailable = localDirectAvailable,                            onOutcome = { outcome ->
                                when (outcome) {
                                    is RecognizeOutcome.Success -> {
                                        // Results are applied by priority after coordination finishes
                                    }
                                    is RecognizeOutcome.Failure -> {
                                        if (outcome.method == RecognitionPlanner.Method.EXTERNAL) {
                                            if (outcome.errorType == RecognitionErrorType.API_KEY_INVALID) {
                                                AppPreferences.getExternalProvider(this@MeishiDetailActivity)?.let { AppPreferences.setProviderKeyInvalid(this@MeishiDetailActivity, it, true) }
                                            }

                                            runOnUiThread {
                                                if (!hasNotifiedFallback) {
                                                    hasNotifiedFallback = true
                                                    val resId = when (outcome.errorType) {
                                                        RecognitionErrorType.API_KEY_INVALID ->
                                                            if (localDirectAvailable) R.string.toast_fallback_invalid_key_both else R.string.toast_fallback_invalid_key_rules
                                                        RecognitionErrorType.QUOTA_EXCEEDED ->
                                                            if (localDirectAvailable) R.string.toast_fallback_quota_both else R.string.toast_fallback_quota_rules
                                                        RecognitionErrorType.NETWORK_ERROR ->
                                                            if (localDirectAvailable) R.string.toast_fallback_network_both else R.string.toast_fallback_network_rules
                                                        RecognitionErrorType.TIMEOUT ->
                                                            if (localDirectAvailable) R.string.toast_fallback_timeout_both else R.string.toast_fallback_timeout_rules
                                                        else ->
                                                            if (localDirectAvailable) R.string.toast_fallback_error_both else R.string.toast_fallback_error_rules
                                                    }
                                                    val providerName = ExternalProviders.displayName(
                                                        this@MeishiDetailActivity,
                                                        AppPreferences.getExternalProvider(this@MeishiDetailActivity)
                                                    )
                                                    Toast.makeText(this@MeishiDetailActivity, getString(resId, providerName), Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        )
                        runOnUiThread {
                            if (!isCancelled && !isFinishing && !isDestroyed) {
                                if (coordResult.successfulOutcomes.isNotEmpty()) {
                                    val bestOutcome = coordResult.successfulOutcomes.first()
                                    val diffs = buildDifferenceList(card, bestOutcome.result)
                                    handleReRecognizeResult(diffs, resolvedLang, resolvedLangChange)
                                }
                            }
                        }
                    } catch (e: Exception) {
                        // Coordinator-level catch
                    } finally {
                        rotatedBitmap?.recycle()
                        runOnUiThread {
                            progressDialog.dismiss()
                        }
                    }
                }
        }

        OcrRecognizerManager.recognizeForReOcr(
            bitmap = bitmap,
            preferredLang = initialLang,
            onSuccess = { batchOutput ->
                if (isCancelled || isFinishing || isDestroyed) {
                    progressDialog.dismiss()
                    return@recognizeForReOcr
                }
                if (!isAutoDetect || batchOutput.lines.isEmpty()) {
                    proceed(batchOutput, initialLang, isLanguageChange)
                    return@recognizeForReOcr
                }
                val detected = PaddleLangJudge.judge(batchOutput.lines.joinToString("\n") { it.text })
                if ((detected == CardLanguageHelper.LANG_ZH_CN || detected == CardLanguageHelper.LANG_ZH_TW) &&
                    detected != initialLang
                ) {
                    OcrRecognizerManager.recognizeForReOcr(
                        bitmap = bitmap,
                        preferredLang = detected,
                        onSuccess = { zhOutput ->
                            proceed(zhOutput, detected, true)
                        },
                        onFailure = {
                            proceed(batchOutput, detected, true)
                        }
                    )
                } else {
                    proceed(batchOutput, detected ?: initialLang, if (detected != null) true else isLanguageChange)
                }
            },
            onFailure = {
                if (!isCancelled && !isFinishing && !isDestroyed) {
                    progressDialog.dismiss()
                    Toast.makeText(this, getString(R.string.toast_re_recognize_failed), Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

    private fun handleReRecognizeResult(
        diffs: List<FieldDiff>,
        newLang: String,
        isLanguageChange: Boolean
    ) {
        val card = currentMeishi ?: return
        if (diffs.isEmpty()) {
            if (isLanguageChange && card.cardLang != newLang) {
                // Text unchanged, but card language changed: persist new language and refresh glyph rendering
                val updated = card.copy(cardLang = newLang)
                updateCardAndNotify(updated)
                loadMeishiDetail()
                Toast.makeText(this, getString(R.string.toast_re_recognize_no_diff), Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, getString(R.string.toast_re_recognize_no_diff), Toast.LENGTH_SHORT).show()
            }
            return
        }

        showReRecognizeComparisonDialog(diffs, if (isLanguageChange) newLang else null)
    }

    private data class FieldDiff(
        val key: String,
        val label: String,
        val currentValue: String,
        val newValue: String,
        val extraData: Any? = null,
        var isChecked: Boolean = false
    )

    private fun buildDifferenceList(current: Meishi, parsed: OcrResult): List<FieldDiff> {
        val list = mutableListOf<FieldDiff>()

        // Compare name (ignore whitespace; skip pure-Latin candidate when current name contains CJK)
        val currentFullName = "${current.lastName} ${current.firstName}".trim()
        val newFullName = "${parsed.lastName} ${parsed.firstName}".trim()
        val curNameNoSpace = currentFullName.replace(Regex("""\s+"""), "")
        val newNameNoSpace = newFullName.replace(Regex("""\s+"""), "")
        val curHasCJK = currentFullName.any { NameSanitizer.isCJKCharacter(it) }
        val newIsPureLatin = newFullName.isNotEmpty() && newFullName.all { it in 'a'..'z' || it in 'A'..'Z' || it.isWhitespace() || it in ".,'-" }

        if (newFullName.isNotEmpty() && curNameNoSpace != newNameNoSpace && !(curHasCJK && newIsPureLatin)) {
            list.add(FieldDiff("name", getString(R.string.field_name), currentFullName, newFullName, Pair(parsed.lastName, parsed.firstName), currentFullName.isEmpty()))
        }

        // Compare company
        if (parsed.company.isNotEmpty() && parsed.company != current.company) {
            list.add(FieldDiff("company", getString(R.string.field_company), current.company, parsed.company, null, current.company.isEmpty()))
        }

        // Compare department/title
        val curRole = "${current.department} ${current.title}".trim()
        val newRole = "${parsed.department} ${parsed.title}".trim()
        if (newRole.isNotEmpty() && newRole != curRole) {
            list.add(FieldDiff("role", getString(R.string.field_role), curRole, newRole, Pair(parsed.department, parsed.title), curRole.isEmpty()))
        }

        // Compare reading (kana)
        val curReading = "${current.lastNameKana.orEmpty()} ${current.firstNameKana.orEmpty()}".trim()
        val newReading = "${parsed.lastNameKana} ${parsed.firstNameKana}".trim()
        if (newReading.isNotEmpty() && newReading != curReading) {
            list.add(FieldDiff("reading", getString(R.string.field_kana), curReading, newReading, Pair(parsed.lastNameKana, parsed.firstNameKana), curReading.isEmpty()))
        }

        // Compare phone/fax/email/website/address
        fun checkSimple(key: String, labelRes: Int, curVal: String, newVal: String) {
            val c = curVal.trim()
            val n = newVal.trim()
            if (n.isEmpty() || n == c) return

            // Phone/fax: skip if only formatting punctuation differs and digits match
            if (key in listOf("phoneMain", "phoneDirect", "phoneMobile", "fax")) {
                val cDigits = c.filter { it.isDigit() }
                val nDigits = n.filter { it.isDigit() }
                if (cDigits.isNotEmpty() && cDigits == nDigits) {
                    return
                }
            }

            list.add(FieldDiff(key, getString(labelRes), c, n, null, c.isEmpty()))
        }

        checkSimple("phoneMain", R.string.field_phone_main, current.phoneMain, parsed.phoneMain)
        checkSimple("phoneDirect", R.string.field_phone_direct, current.phoneDirect, parsed.phoneDirect)
        checkSimple("phoneMobile", R.string.field_phone_mobile, current.phoneMobile, parsed.phoneMobile)
        checkSimple("fax", R.string.field_fax, current.fax, parsed.fax)
        checkSimple("email", R.string.field_email, current.email, parsed.email)
        checkSimple("website", R.string.field_website, current.website, parsed.website)
        checkSimple("address", R.string.field_address, current.address, parsed.address)

        return list
    }

    private fun showReRecognizeComparisonDialog(diffs: List<FieldDiff>, newLangToApply: String? = null) {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 20, 48, 12)
        }

        for (diff in diffs) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, 12, 0, 12)
            }

            val cb = CheckBox(this).apply {
                isChecked = diff.isChecked
                setOnCheckedChangeListener { _, checked -> diff.isChecked = checked }
            }

            val infoLayout = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f)
            }

            val tvLabel = TextView(this).apply {
                text = diff.label
                textSize = 14f
                setTextColor(getColor(R.color.md_theme_primary))
            }
            val tvCur = TextView(this).apply {
                text = getString(R.string.label_current_value, if (diff.currentValue.isEmpty()) "-" else diff.currentValue)
                textSize = 12f
                setTextColor(getColor(R.color.text_secondary))
            }
            val tvNew = TextView(this).apply {
                text = getString(R.string.label_new_value, diff.newValue)
                textSize = 13f
                setTextColor(getColor(R.color.text_primary))
            }

            infoLayout.addView(tvLabel)
            infoLayout.addView(tvCur)
            infoLayout.addView(tvNew)

            row.addView(cb)
            row.addView(infoLayout)
            layout.addView(row)
        }

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.dialog_re_recognize_title)
            .setMessage(R.string.dialog_re_recognize_msg)
            .setView(layout)
            .setPositiveButton(R.string.dialog_re_recognize_apply) { _, _ ->
                applySelectedDiffs(diffs.filter { it.isChecked }, newLangToApply)
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun applySelectedDiffs(selected: List<FieldDiff>, newLangToApply: String? = null) {
        val cur = currentMeishi ?: return
        if (selected.isEmpty()) return

        var newLastName = cur.lastName
        var newFirstName = cur.firstName
        var newLastNameKana = cur.lastNameKana.orEmpty()
        var newFirstNameKana = cur.firstNameKana.orEmpty()
        var newCompany = cur.company
        var newDepartment = cur.department
        var newTitle = cur.title
        var newPhoneMain = cur.phoneMain
        var newPhoneDirect = cur.phoneDirect
        var newPhoneMobile = cur.phoneMobile
        var newFax = cur.fax
        var newEmail = cur.email
        var newWebsite = cur.website
        var newAddress = cur.address

        for (diff in selected) {
            when (diff.key) {
                "name" -> {
                    val pair = diff.extraData as? Pair<*, *>
                    if (pair != null) {
                        newLastName = pair.first as String
                        newFirstName = pair.second as String
                    }
                }
                "reading" -> {
                    val pair = diff.extraData as? Pair<*, *>
                    if (pair != null) {
                        newLastNameKana = pair.first as String
                        newFirstNameKana = pair.second as String
                    }
                }
                "company" -> newCompany = diff.newValue
                "role" -> {
                    val pair = diff.extraData as? Pair<*, *>
                    if (pair != null) {
                        newDepartment = pair.first as String
                        newTitle = pair.second as String
                    }
                }
                "phoneMain" -> newPhoneMain = diff.newValue
                "phoneDirect" -> newPhoneDirect = diff.newValue
                "phoneMobile" -> newPhoneMobile = diff.newValue
                "fax" -> newFax = diff.newValue
                "email" -> newEmail = diff.newValue
                "website" -> newWebsite = diff.newValue
                "address" -> newAddress = diff.newValue
            }
        }

        val updated = cur.copy(
            lastName = newLastName,
            firstName = newFirstName,
            lastNameKana = newLastNameKana,
            firstNameKana = newFirstNameKana,
            company = newCompany,
            department = newDepartment,
            title = newTitle,
            phoneMain = newPhoneMain,
            phoneDirect = newPhoneDirect,
            phoneMobile = newPhoneMobile,
            fax = newFax,
            email = newEmail,
            website = newWebsite,
            address = newAddress,
            cardLang = newLangToApply ?: cur.cardLang
        )

        updateCardAndNotify(updated)
        loadMeishiDetail()
    }

    private fun setFieldVisibility(valueView: TextView, labelView: View?, textValue: String?) {
        val hasValue = !textValue.isNullOrBlank()
        if (hasValue) {
            valueView.text = textValue
            valueView.visibility = View.VISIBLE
            labelView?.visibility = View.VISIBLE
        } else {
            valueView.visibility = View.GONE
            labelView?.visibility = View.GONE
        }
    }

    private fun loadMeishiDetail() {
        val meishi = dbHelper.getMeishiById(meishiId)
        if (meishi == null) {
            finish()
            return
        }
        currentMeishi = meishi

        val hasFrontImage = meishi.imagePath.isNotEmpty() && ImageUtils.loadCorrectedBitmap(meishi.imagePath) != null
        val hasBackImage = meishi.backImagePath.isNotEmpty() && ImageUtils.loadCorrectedBitmap(meishi.backImagePath) != null

        // Reset to show front side first
        showingBackSide = false

        if (hasFrontImage) {
            ivCardImage.setImageBitmap(ImageUtils.loadCorrectedBitmap(meishi.imagePath))
            ivCardImage.visibility = View.VISIBLE
            digitalCardFull.visibility = View.GONE
        } else {
            ivCardImage.visibility = View.GONE
            digitalCardFull.visibility = View.VISIBLE
            bindDigitalCard(meishi)
        }

        if (hasBackImage) {
            ivBackCardImage.setImageBitmap(ImageUtils.loadCorrectedBitmap(meishi.backImagePath))
            btnFlipCard.visibility = View.VISIBLE
        } else {
            btnFlipCard.visibility = View.GONE
            ivBackCardImage.visibility = View.GONE
        }

        val cardLocale = CardLanguageHelper.resolveCardLocale(this, meishi.cardLang)
        val tvName = findViewById<TextView>(R.id.tvDetailName).apply { textLocale = cardLocale }
        val tvKana = findViewById<TextView>(R.id.tvDetailKana).apply { textLocale = cardLocale }
        val tvCompany = findViewById<TextView>(R.id.tvDetailCompany).apply { textLocale = cardLocale }
        val tvRole = findViewById<TextView>(R.id.tvDetailRole).apply { textLocale = cardLocale }
        val tvPhoneMain = findViewById<TextView>(R.id.tvDetailPhoneMain)
        val tvPhoneDirect = findViewById<TextView>(R.id.tvDetailPhoneDirect)
        val tvPhoneMobile = findViewById<TextView>(R.id.tvDetailPhoneMobile)
        val tvFax = findViewById<TextView>(R.id.tvDetailFax)
        val tvEmail = findViewById<TextView>(R.id.tvDetailEmail)
        val tvWebsite = findViewById<TextView>(R.id.tvDetailWebsite)
        val tvAddress = findViewById<TextView>(R.id.tvDetailAddress).apply { textLocale = cardLocale }
        val tvNotes = findViewById<TextView>(R.id.tvDetailNotes).apply { textLocale = cardLocale }
        val tvCreatedAt = findViewById<TextView>(R.id.tvDetailCreatedAt)

        val lblPhoneMain = findViewById<View>(R.id.lblDetailPhoneMain)
        val lblPhoneDirect = findViewById<View>(R.id.lblDetailPhoneDirect)
        val lblPhoneMobile = findViewById<View>(R.id.lblDetailPhoneMobile)
        val lblFax = findViewById<View>(R.id.lblDetailFax)
        val lblEmail = findViewById<View>(R.id.lblDetailEmail)
        val lblWebsite = findViewById<View>(R.id.lblDetailWebsite)
        val lblAddress = findViewById<View>(R.id.lblDetailAddress)
        val lblNotes = findViewById<View>(R.id.lblDetailNotes)

        // Name and reading
        val fullName = "${meishi.lastName} ${meishi.firstName}".trim()
        setFieldVisibility(tvName, null, fullName)

        val fullKana = "${meishi.lastNameKana} ${meishi.firstNameKana}".trim()
        setFieldVisibility(tvKana, null, fullKana)

        // Company and role
        setFieldVisibility(tvCompany, null, meishi.company)
        val role = "${meishi.department} ${meishi.title}".trim()
        setFieldVisibility(tvRole, null, role)

        // Phone links
        if (meishi.phoneMain.isNotBlank()) {
            bindClickablePhone(tvPhoneMain, meishi.phoneMain)
            tvPhoneMain.visibility = View.VISIBLE
            lblPhoneMain.visibility = View.VISIBLE
        } else {
            tvPhoneMain.visibility = View.GONE
            lblPhoneMain.visibility = View.GONE
        }

        if (meishi.phoneDirect.isNotBlank()) {
            bindClickablePhone(tvPhoneDirect, meishi.phoneDirect)
            tvPhoneDirect.visibility = View.VISIBLE
            lblPhoneDirect.visibility = View.VISIBLE
        } else {
            tvPhoneDirect.visibility = View.GONE
            lblPhoneDirect.visibility = View.GONE
        }

        if (meishi.phoneMobile.isNotBlank()) {
            bindClickablePhone(tvPhoneMobile, meishi.phoneMobile)
            tvPhoneMobile.visibility = View.VISIBLE
            lblPhoneMobile.visibility = View.VISIBLE
        } else {
            tvPhoneMobile.visibility = View.GONE
            lblPhoneMobile.visibility = View.GONE
        }

        // Fax
        setFieldVisibility(tvFax, lblFax, meishi.fax)

        // Email
        if (meishi.email.isNotBlank()) {
            tvEmail.text = meishi.email
            tvEmail.visibility = View.VISIBLE
            lblEmail.visibility = View.VISIBLE
            tvEmail.setOnClickListener {
                val emailIntent = Intent(Intent.ACTION_SENDTO).apply {
                    data = Uri.parse("mailto:${meishi.email}")
                }
                try {
                    startActivity(Intent.createChooser(emailIntent, getString(R.string.chooser_send_email)))
                } catch (_: Exception) {}
            }
        } else {
            tvEmail.visibility = View.GONE
            lblEmail.visibility = View.GONE
            tvEmail.setOnClickListener(null)
        }

        // Website
        if (meishi.website.isNotBlank()) {
            tvWebsite.text = meishi.website
            tvWebsite.visibility = View.VISIBLE
            lblWebsite.visibility = View.VISIBLE
            tvWebsite.setOnClickListener {
                var url = meishi.website.trim()
                if (!url.startsWith("http://") && !url.startsWith("https://")) {
                    url = "https://$url"
                }
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                } catch (e: Exception) {
                    Toast.makeText(this, getString(R.string.toast_cannot_open_url), Toast.LENGTH_SHORT).show()
                }
            }
        } else {
            tvWebsite.visibility = View.GONE
            lblWebsite.visibility = View.GONE
            tvWebsite.setOnClickListener(null)
        }

        // Address
        if (meishi.address.isNotBlank()) {
            tvAddress.text = meishi.address
            tvAddress.visibility = View.VISIBLE
            lblAddress.visibility = View.VISIBLE
            tvAddress.setOnClickListener {
                try {
                    val mapUri = Uri.parse("geo:0,0?q=" + Uri.encode(meishi.address.trim()))
                    startActivity(Intent(Intent.ACTION_VIEW, mapUri))
                } catch (e: Exception) {
                    Toast.makeText(this, getString(R.string.toast_no_map_app), Toast.LENGTH_SHORT).show()
                }
            }
        } else {
            tvAddress.visibility = View.GONE
            lblAddress.visibility = View.GONE
            tvAddress.setOnClickListener(null)
        }

        // Notes
        setFieldVisibility(tvNotes, lblNotes, meishi.notes)

        // Created date
        if (meishi.createdAt.isNotBlank()) {
            tvCreatedAt.text = meishi.createdAt
            tvCreatedAt.visibility = View.VISIBLE
        } else {
            tvCreatedAt.visibility = View.GONE
        }

        refreshTags(meishi)

        refreshMeetingMemos()
        refreshRelations()
    }

    private fun bindDigitalCard(meishi: Meishi) {
        val cardLocale = CardLanguageHelper.resolveCardLocale(this, meishi.cardLang)
        val tvDcCompany = digitalCardFull.findViewById<TextView>(R.id.tvDcCompany).apply { textLocale = cardLocale }
        val tvDcKana = digitalCardFull.findViewById<TextView>(R.id.tvDcKana).apply { textLocale = cardLocale }
        val tvDcFullName = digitalCardFull.findViewById<TextView>(R.id.tvDcFullName).apply { textLocale = cardLocale }
        val tvDcRole = digitalCardFull.findViewById<TextView>(R.id.tvDcRole).apply { textLocale = cardLocale }
        val tvDcPhone = digitalCardFull.findViewById<TextView>(R.id.tvDcPhone)
        val tvDcEmail = digitalCardFull.findViewById<TextView>(R.id.tvDcEmail)

        tvDcCompany.text = meishi.company.ifEmpty { getString(R.string.placeholder_no_company) }
        tvDcFullName.text = "${meishi.lastName} ${meishi.firstName}".trim()

        val fullKana = "${meishi.lastNameKana} ${meishi.firstNameKana}".trim()
        if (fullKana.isNotEmpty()) {
            tvDcKana.text = fullKana
            tvDcKana.visibility = View.VISIBLE
        } else {
            tvDcKana.visibility = View.GONE
        }

        val role = "${meishi.department} ${meishi.title}".trim()
        tvDcRole.text = role.ifEmpty { getString(R.string.placeholder_no_role) }

        val activePhone = listOf(meishi.phoneMobile, meishi.phoneDirect, meishi.phoneMain).firstOrNull { it.isNotBlank() }
        if (activePhone != null) {
            tvDcPhone.text = "TEL: $activePhone"
            tvDcPhone.visibility = View.VISIBLE
        } else {
            tvDcPhone.visibility = View.GONE
        }

        if (meishi.email.isNotBlank()) {
            tvDcEmail.text = "E-mail: ${meishi.email}"
            tvDcEmail.visibility = View.VISIBLE
        } else {
            tvDcEmail.visibility = View.GONE
        }
    }

    private fun bindClickablePhone(textView: TextView, phone: String) {
        if (phone.isNotEmpty()) {
            textView.text = phone
            textView.setOnClickListener {
                val callIntent = Intent(Intent.ACTION_DIAL).apply {
                    data = Uri.parse("tel:$phone")
                }
                startActivity(callIntent)
            }
        } else {
            textView.text = ""
            textView.setOnClickListener(null)
        }
    }

    private fun showDeleteConfirmDialog() {
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.dialog_delete_title))
            .setMessage(getString(R.string.dialog_delete_message))
            .setPositiveButton(getString(R.string.dialog_btn_delete)) { _, _ ->
                dbHelper.deleteMeishi(meishiId)
                onCardUpdated?.invoke()
                Toast.makeText(this, getString(R.string.toast_card_deleted), Toast.LENGTH_SHORT).show()
                finish()
            }
            .setNegativeButton(getString(R.string.dialog_btn_cancel), null)
            .show()
    }

    private fun initMeetingMemosSection() {
        sectionMeetingMemos = findViewById(R.id.sectionMeetingMemos)
        rvMeetingMemos = findViewById(R.id.rvMeetingMemos)
        tvEmptyMemos = findViewById(R.id.tvEmptyMemos)
        val btnAddMeetingMemo = findViewById<View>(R.id.btnAddMeetingMemo)

        memoAdapter = MeetingMemoAdapter(
            memos = emptyList(),
            onItemClick = { memo -> showAddOrEditMemoDialog(memo) },
            onItemLongClick = { memo -> confirmDeleteMemo(memo) }
        )
        rvMeetingMemos.layoutManager = LinearLayoutManager(this)
        rvMeetingMemos.adapter = memoAdapter

        btnAddMeetingMemo.setOnClickListener {
            showAddOrEditMemoDialog(null)
        }
    }

    private fun refreshMeetingMemos() {
        if (meishiId == -1L) return
        val memos = dbHelper.getMeetingMemosForMeishi(meishiId)
        memoAdapter.updateData(memos)

        sectionMeetingMemos.visibility = View.VISIBLE
        if (memos.isEmpty()) {
            rvMeetingMemos.visibility = View.GONE
            tvEmptyMemos.visibility = View.VISIBLE
        } else {
            rvMeetingMemos.visibility = View.VISIBLE
            tvEmptyMemos.visibility = View.GONE
        }
    }

    private fun showAddOrEditMemoDialog(existingMemo: MeetingMemo?) {
        val dialogView = layoutInflater.inflate(R.layout.dialog_add_meeting_memo, null)
        val etMemoDate = dialogView.findViewById<EditText>(R.id.etMemoDate)
        val etMemoLocation = dialogView.findViewById<EditText>(R.id.etMemoLocation)
        val etMemoNotes = dialogView.findViewById<EditText>(R.id.etMemoNotes)
        val etMemoFollowUp = dialogView.findViewById<EditText>(R.id.etMemoFollowUp)

        val cal = Calendar.getInstance()
        val todayStr = String.format("%04d-%02d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
        etMemoDate.setText(existingMemo?.meetingDate?.ifEmpty { todayStr } ?: todayStr)
        etMemoLocation.setText(existingMemo?.location ?: "")
        etMemoNotes.setText(existingMemo?.notes ?: "")
        etMemoFollowUp.setText(existingMemo?.followUp ?: "")

        etMemoDate.setOnClickListener {
            val dp = DatePickerDialog(this, { _, year, month, dayOfMonth ->
                etMemoDate.setText(String.format("%04d-%02d-%02d", year, month + 1, dayOfMonth))
            }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH))
            dp.show()
        }

        val isEdit = existingMemo != null
        AlertDialog.Builder(this)
            .setTitle(if (isEdit) getString(R.string.dialog_edit_memo_title) else getString(R.string.dialog_add_memo_title))
            .setView(dialogView)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                val date = etMemoDate.text.toString().trim()
                val loc = etMemoLocation.text.toString().trim()
                val notes = etMemoNotes.text.toString().trim()
                val followUp = etMemoFollowUp.text.toString().trim()

                if (isEdit) {
                    val updated = existingMemo!!.copy(
                        meetingDate = date,
                        location = loc,
                        notes = notes,
                        followUp = followUp
                    )
                    dbHelper.updateMeetingMemo(updated)
                } else {
                    val newMemo = MeetingMemo(
                        meishiId = meishiId,
                        meetingDate = date,
                        location = loc,
                        notes = notes,
                        followUp = followUp,
                        createdAt = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
                    )
                    dbHelper.insertMeetingMemo(newMemo)
                }
                Toast.makeText(this, getString(R.string.toast_memo_saved), Toast.LENGTH_SHORT).show()
                refreshMeetingMemos()
                refreshRelations()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun confirmDeleteMemo(memo: MeetingMemo) {
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.dialog_delete_memo_title))
            .setMessage(getString(R.string.dialog_delete_memo_msg))
            .setPositiveButton(android.R.string.ok) { _, _ ->
                dbHelper.deleteMeetingMemo(memo.id)
                Toast.makeText(this, getString(R.string.toast_memo_deleted), Toast.LENGTH_SHORT).show()
                refreshMeetingMemos()
                refreshRelations()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun initRelationsSection() {
        sectionRelations = findViewById(R.id.sectionRelations)
        rvRelatedMeishi = findViewById(R.id.rvRelatedMeishi)
        tvEmptyRelations = findViewById(R.id.tvEmptyRelations)
        val btnAddRelation = findViewById<View>(R.id.btnAddRelation)

        relationAdapter = RelatedMeishiAdapter(
            items = emptyList(),
            onItemClick = { item ->
                val intent = Intent(this, MeishiDetailActivity::class.java).apply {
                    putExtra("extra_meishi_id", item.targetMeishi.id)
                }
                startActivity(intent)
            },
            onItemLongClick = { item ->
                confirmDeleteRelation(item)
            }
        )
        rvRelatedMeishi.layoutManager = LinearLayoutManager(this)
        rvRelatedMeishi.adapter = relationAdapter

        btnAddRelation.setOnClickListener {
            showAddRelationDialog()
        }
    }

    private fun refreshRelations() {
        if (meishiId == -1L) return
        val relations = dbHelper.getRelationsForMeishi(meishiId)
        relationAdapter.updateData(relations)

        sectionRelations.visibility = View.VISIBLE
        if (relations.isEmpty()) {
            rvRelatedMeishi.visibility = View.GONE
            tvEmptyRelations.visibility = View.VISIBLE
        } else {
            rvRelatedMeishi.visibility = View.VISIBLE
            tvEmptyRelations.visibility = View.GONE
        }
    }

    private fun showAddRelationDialog() {
        val allCards = dbHelper.getAllMeishi().filter { it.id != meishiId }
        if (allCards.isEmpty()) {
            Toast.makeText(this, getString(R.string.toast_select_target_required), Toast.LENGTH_SHORT).show()
            return
        }

        val dialogView = layoutInflater.inflate(R.layout.dialog_add_relation, null)
        val spTargetMeishi = dialogView.findViewById<Spinner>(R.id.spTargetMeishi)
        val etRelationType = dialogView.findViewById<EditText>(R.id.etRelationType)

        val cardLabels = allCards.map { card ->
            val name = "${card.lastName} ${card.firstName}".trim().ifEmpty { card.company }
            if (card.company.isNotBlank() && card.company != name) {
                "$name (${card.company})"
            } else {
                name
            }
        }

        val spinnerAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, cardLabels)
        spTargetMeishi.adapter = spinnerAdapter

        AlertDialog.Builder(this)
            .setTitle(getString(R.string.dialog_add_relation_title))
            .setView(dialogView)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                val selectedIdx = spTargetMeishi.selectedItemPosition
                if (selectedIdx in allCards.indices) {
                    val targetCard = allCards[selectedIdx]
                    val relationType = etRelationType.text.toString().trim()
                    val nowStr = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
                    dbHelper.insertRelation(
                        fromId = meishiId,
                        toId = targetCard.id,
                        relationType = relationType,
                        createdAt = nowStr
                    )
                    Toast.makeText(this, getString(R.string.toast_relation_saved), Toast.LENGTH_SHORT).show()
                    refreshRelations()
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun confirmDeleteRelation(item: RelatedMeishiItem) {
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.dialog_delete_relation_title))
            .setMessage(getString(R.string.dialog_delete_relation_msg))
            .setPositiveButton(android.R.string.ok) { _, _ ->
                dbHelper.deleteRelation(item.relationId)
                Toast.makeText(this, getString(R.string.toast_relation_deleted), Toast.LENGTH_SHORT).show()
                refreshRelations()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun saveToSystemContacts(card: Meishi) {
        val intent = Intent(Intent.ACTION_INSERT).apply {
            type = ContactsContract.Contacts.CONTENT_TYPE
            val fullName = "${card.lastName} ${card.firstName}".trim()
            if (fullName.isNotEmpty()) {
                putExtra(ContactsContract.Intents.Insert.NAME, fullName)
            }
            if (card.company.isNotEmpty()) {
                putExtra(ContactsContract.Intents.Insert.COMPANY, card.company)
            }
            val titleParts = listOf(card.department, card.title).filter { it.isNotBlank() }
            if (titleParts.isNotEmpty()) {
                putExtra(ContactsContract.Intents.Insert.JOB_TITLE, titleParts.joinToString(" "))
            }
            val primaryPhone = card.phoneMobile.ifEmpty { card.phoneDirect.ifEmpty { card.phoneMain } }
            if (primaryPhone.isNotEmpty()) {
                putExtra(ContactsContract.Intents.Insert.PHONE, primaryPhone)
            }
            if (card.phoneDirect.isNotEmpty() && card.phoneDirect != primaryPhone) {
                putExtra(ContactsContract.Intents.Insert.SECONDARY_PHONE, card.phoneDirect)
            }
            if (card.email.isNotEmpty()) {
                putExtra(ContactsContract.Intents.Insert.EMAIL, card.email)
            }
            if (card.address.isNotEmpty()) {
                putExtra(ContactsContract.Intents.Insert.POSTAL, card.address)
            }
            if (card.notes.isNotEmpty()) {
                putExtra(ContactsContract.Intents.Insert.NOTES, card.notes)
            }
        }
        try {
            startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(this, getString(R.string.toast_no_contacts_app), Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.menu_meishi_detail, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        val currentCard = dbHelper.getMeishiById(meishiId) ?: return super.onOptionsItemSelected(item)

        return when (item.itemId) {
            android.R.id.home -> {
                finish()
                true
            }
            R.id.action_edit_meishi -> {
                val intent = Intent(this, AddMeishiActivity::class.java).apply {
                    putExtra("extra_edit_meishi_id", meishiId)
                }
                startActivity(intent)
                true
            }
            R.id.action_delete_meishi -> {
                showDeleteConfirmDialog()
                true
            }
            R.id.action_save_to_contacts -> {
                saveToSystemContacts(currentCard)
                true
            }
            R.id.action_show_qr -> {
                showQrCodeDialog(currentCard)
                true
            }
            R.id.action_share_vcard -> {
                shareVCardFile(currentCard)
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun showQrCodeDialog(card: Meishi) {
        val dialogView = layoutInflater.inflate(R.layout.dialog_meishi_qrcode, null)
        val ivQr = dialogView.findViewById<ImageView>(R.id.ivQrCode)
        val tvName = dialogView.findViewById<TextView>(R.id.tvQrCardName)

        val fullName = "${card.lastName} ${card.firstName}".trim()
        val companyText = if (card.company.isNotEmpty()) " (${card.company})" else ""
        tvName.text = "$fullName$companyText"

        val qrContent = VCardHelper.buildCompactQrVCard(card)
        val qrBitmap = VCardHelper.generateQrBitmap(qrContent, 600)
        ivQr.setImageBitmap(qrBitmap)

        AlertDialog.Builder(this)
            .setTitle(getString(R.string.dialog_qrcode_title))
            .setView(dialogView)
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    private fun shareVCardFile(card: Meishi) {
        try {
            val vcfContent = VCardHelper.buildFullVCard(card)
            val fileName = "meishi_${card.lastName}_${card.firstName}.vcf".replace(" ", "_")
            val shareDir = File(cacheDir, "share").apply { mkdirs() }
            val cacheFile = File(shareDir, fileName)
            FileOutputStream(cacheFile).use { fos ->
                fos.write(vcfContent.toByteArray(Charsets.UTF_8))
            }

            val uri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", cacheFile)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/x-vcard"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "${card.lastName} ${card.firstName}")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(shareIntent, getString(R.string.action_share_vcard)))
        } catch (e: Exception) {
            Toast.makeText(this, getString(R.string.toast_vcard_share_error), Toast.LENGTH_SHORT).show()
        }
    }

    private fun refreshTags(meishi: Meishi) {
        chipGroupDetailTags.removeAllViews()
        val validTags = meishi.tags.filter { it.isNotBlank() }
        if (validTags.isEmpty()) {
            tvEmptyTags.visibility = View.VISIBLE
            chipGroupDetailTags.visibility = View.GONE
        } else {
            tvEmptyTags.visibility = View.GONE
            chipGroupDetailTags.visibility = View.VISIBLE
            validTags.forEach { tagText ->
                val chip = Chip(this).apply {
                    text = tagText
                    isCloseIconVisible = true
                    setOnCloseIconClickListener {
                        removeTag(tagText)
                    }
                }
                chipGroupDetailTags.addView(chip)
            }
        }
    }

    private fun showAddTagDialog() {
        val card = currentMeishi ?: return
        val editText = EditText(this).apply {
            hint = getString(R.string.dialog_add_tag_hint)
            setSingleLine(true)
        }
        val container = FrameLayout(this).apply {
            setPadding(50, 20, 50, 10)
            addView(editText)
        }

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.dialog_add_tag_title)
            .setView(container)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                val newTag = editText.text.toString().trim()
                if (newTag.isEmpty()) {
                    Toast.makeText(this, getString(R.string.toast_tag_empty), Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                if (!card.tags.contains(newTag)) {
                    val updatedTags = card.tags.toMutableList().apply { add(newTag) }
                    val updatedCard = card.copy(tags = updatedTags)
                    updateCardAndNotify(updatedCard)
                    currentMeishi = updatedCard
                    refreshTags(updatedCard)
                    Toast.makeText(this, getString(R.string.toast_tag_added), Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun removeTag(tagToRemove: String) {
        val card = currentMeishi ?: return
        val updatedTags = card.tags.filter { it != tagToRemove }
        val updatedCard = card.copy(tags = updatedTags)
        updateCardAndNotify(updatedCard)
        currentMeishi = updatedCard
        refreshTags(updatedCard)
        Toast.makeText(this, getString(R.string.toast_tag_deleted), Toast.LENGTH_SHORT).show()
    }

    private fun updateCardAndNotify(updated: Meishi) {
        dbHelper.updateMeishi(updated)
        onCardUpdated?.invoke()
    }

    companion object {
        var onCardUpdated: (() -> Unit)? = null
    }
}
