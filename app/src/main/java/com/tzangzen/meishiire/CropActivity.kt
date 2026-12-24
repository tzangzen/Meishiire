package com.tzangzen.meishiire

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.tzangzen.meishiire.util.EdgeToEdgeHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

class CropActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_IMAGE_PATH = "extra_crop_image_path"
        const val RESULT_RETAKE = Activity.RESULT_FIRST_USER
        private const val STATE_CORNERS = "state_crop_corners"
        private const val STATE_ROTATION_TURNS = "state_crop_rotation_turns"
        private const val JPEG_QUALITY = 85
    }

    private lateinit var ivCropPreview: ImageView
    private lateinit var cropOverlayView: CropOverlayView
    private lateinit var btnCropRotate: ImageButton
    private lateinit var tvCropHint: TextView
    private lateinit var btnCropCancel: Button
    private lateinit var btnCropRetake: Button
    private lateinit var btnCropConfirm: Button

    private var imagePath: String = ""
    private var sourceBitmap: Bitmap? = null
    private var rotationTurns: Int = 0
    private var isCropping: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_crop)

        val rootLayout = findViewById<View>(R.id.rootLayoutCrop)
        EdgeToEdgeHelper.applyEdgeToEdge(this, rootLayout, applyTopPadding = true, applyBottomPadding = true)
        val insetsController = WindowInsetsControllerCompat(window, rootLayout)
        insetsController.isAppearanceLightStatusBars = false
        insetsController.isAppearanceLightNavigationBars = false

        ivCropPreview = findViewById(R.id.ivCropPreview)
        cropOverlayView = findViewById(R.id.cropOverlayView)
        btnCropRotate = findViewById(R.id.btnCropRotate)
        tvCropHint = findViewById(R.id.tvCropHint)
        btnCropCancel = findViewById(R.id.btnCropCancel)
        btnCropRetake = findViewById(R.id.btnCropRetake)
        btnCropConfirm = findViewById(R.id.btnCropConfirm)

        btnCropRotate.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(0x29FFFFFF)
        }

        val path = intent.getStringExtra(EXTRA_IMAGE_PATH).orEmpty()
        val file = if (path.isNotBlank()) File(path) else null
        val loadedBitmap = if (file != null && file.exists()) {
            val options = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeFile(path, options)
        } else {
            null
        }

        if (loadedBitmap == null) {
            Toast.makeText(this, getString(R.string.crop_failed, "Unable to load image"), Toast.LENGTH_LONG).show()
            setResult(Activity.RESULT_CANCELED)
            finish()
            return
        }

        rotationTurns = ((savedInstanceState?.getInt(STATE_ROTATION_TURNS, 0) ?: 0) % 4 + 4) % 4
        val activeBitmap = rotateBitmapCw(loadedBitmap, rotationTurns)
        if (activeBitmap !== loadedBitmap && !loadedBitmap.isRecycled) {
            loadedBitmap.recycle()
        }

        imagePath = path
        sourceBitmap = activeBitmap
        ivCropPreview.setImageBitmap(activeBitmap)

        val restoredCorners = restoreCorners(savedInstanceState, activeBitmap.width, activeBitmap.height)
        cropOverlayView.setImageDimensions(activeBitmap.width, activeBitmap.height, restoredCorners)
        updateValidationUi(CropQuad.isValid(cropOverlayView.getCorners()))

        cropOverlayView.onCornersChanged = { _, isValid ->
            updateValidationUi(isValid)
        }

        btnCropRotate.setOnClickListener {
            rotatePreviewClockwise()
        }

        btnCropCancel.setOnClickListener {
            if (!isCropping) {
                setResult(Activity.RESULT_CANCELED)
                finish()
            }
        }

        btnCropRetake.setOnClickListener {
            if (!isCropping) {
                setResult(RESULT_RETAKE)
                finish()
            }
        }

        btnCropConfirm.setOnClickListener {
            performPerspectiveCrop()
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (!isCropping) {
                    setResult(Activity.RESULT_CANCELED)
                    finish()
                }
            }
        })
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_ROTATION_TURNS, rotationTurns)
        if (::cropOverlayView.isInitialized) {
            val corners = cropOverlayView.getCorners()
            if (corners.size == 4) {
                outState.putFloatArray(
                    STATE_CORNERS,
                    floatArrayOf(
                        corners[0].x, corners[0].y,
                        corners[1].x, corners[1].y,
                        corners[2].x, corners[2].y,
                        corners[3].x, corners[3].y
                    )
                )
            }
        }
    }

    override fun onDestroy() {
        if (::ivCropPreview.isInitialized) {
            ivCropPreview.setImageDrawable(null)
        }
        sourceBitmap?.let { bmp ->
            if (!bmp.isRecycled) {
                bmp.recycle()
            }
        }
        sourceBitmap = null
        super.onDestroy()
    }

    private fun restoreCorners(savedInstanceState: Bundle?, width: Int, height: Int): List<CropPoint>? {
        val raw = savedInstanceState?.getFloatArray(STATE_CORNERS) ?: return null
        if (raw.size != 8) return null
        return listOf(
            CropQuad.clamp(raw[0], raw[1], width.toFloat(), height.toFloat()),
            CropQuad.clamp(raw[2], raw[3], width.toFloat(), height.toFloat()),
            CropQuad.clamp(raw[4], raw[5], width.toFloat(), height.toFloat()),
            CropQuad.clamp(raw[6], raw[7], width.toFloat(), height.toFloat())
        )
    }

    private fun updateValidationUi(isValid: Boolean) {
        btnCropConfirm.isEnabled = isValid && !isCropping
        btnCropConfirm.alpha = if (btnCropConfirm.isEnabled) 1f else 0.4f
        if (isValid) {
            tvCropHint.setText(R.string.crop_hint)
            tvCropHint.setTextColor(Color.WHITE)
        } else {
            tvCropHint.setText(R.string.crop_invalid)
            tvCropHint.setTextColor(ContextCompat.getColor(this, R.color.md_theme_error))
        }
    }

    private fun rotatePreviewClockwise() {
        if (isCropping) return
        val currentBitmap = sourceBitmap ?: return
        if (currentBitmap.isRecycled) return

        val oldHeight = currentBitmap.height.toFloat()
        val oldCorners = cropOverlayView.getCorners()
        val rotatedBitmap = rotateBitmapCw(currentBitmap, 1)

        sourceBitmap = rotatedBitmap
        rotationTurns = (rotationTurns + 1) % 4
        ivCropPreview.setImageBitmap(rotatedBitmap)
        if (rotatedBitmap !== currentBitmap && !currentBitmap.isRecycled) {
            currentBitmap.recycle()
        }

        val newCorners = if (oldCorners.size == 4) {
            CropQuad.rotateCw(oldCorners, oldHeight)
        } else {
            null
        }
        cropOverlayView.setImageDimensions(rotatedBitmap.width, rotatedBitmap.height, newCorners)
        updateValidationUi(CropQuad.isValid(cropOverlayView.getCorners()))
    }

    private fun rotateBitmapCw(bitmap: Bitmap, turns: Int): Bitmap {
        val normalizedTurns = ((turns % 4) + 4) % 4
        if (normalizedTurns == 0) return bitmap
        val matrix = Matrix().apply {
            postRotate(normalizedTurns * 90f)
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun performPerspectiveCrop() {
        if (isCropping) return
        val bitmap = sourceBitmap ?: return
        val corners = cropOverlayView.getCorners()
        if (!CropQuad.isValid(corners)) return

        isCropping = true
        btnCropConfirm.isEnabled = false
        btnCropCancel.isEnabled = false
        btnCropRetake.isEnabled = false
        btnCropRotate.isEnabled = false

        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val (outW, outH) = CropQuad.outputSize(corners)
                    val src = floatArrayOf(
                        corners[0].x, corners[0].y,
                        corners[1].x, corners[1].y,
                        corners[2].x, corners[2].y,
                        corners[3].x, corners[3].y
                    )
                    val dst = floatArrayOf(
                        0f, 0f,
                        outW.toFloat(), 0f,
                        outW.toFloat(), outH.toFloat(),
                        0f, outH.toFloat()
                    )

                    val matrix = Matrix()
                    if (!matrix.setPolyToPoly(src, 0, dst, 0, 4)) {
                        throw IllegalStateException("Failed to compute perspective transform")
                    }

                    val outBitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
                    val targetFile = File(imagePath)
                    val tmpFile = File(targetFile.parentFile, "${targetFile.name}.tmp")
                    try {
                        val canvas = Canvas(outBitmap)
                        val paint = Paint(Paint.FILTER_BITMAP_FLAG)
                        canvas.drawBitmap(bitmap, matrix, paint)

                        val compressed = FileOutputStream(tmpFile).use { output ->
                            outBitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output)
                        }
                        if (!compressed) {
                            throw IOException("Failed to encode JPEG")
                        }
                        if (!tmpFile.renameTo(targetFile)) {
                            throw IOException("Failed to replace image file")
                        }
                    } catch (e: Exception) {
                        if (tmpFile.exists()) {
                            tmpFile.delete()
                        }
                        throw e
                    } finally {
                        if (!outBitmap.isRecycled) {
                            outBitmap.recycle()
                        }
                    }
                }
                setResult(Activity.RESULT_OK)
                finish()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                isCropping = false
                btnCropCancel.isEnabled = true
                btnCropRetake.isEnabled = true
                btnCropRotate.isEnabled = true
                updateValidationUi(CropQuad.isValid(cropOverlayView.getCorners()))
                Toast.makeText(
                    this@CropActivity,
                    getString(R.string.crop_failed, e.message ?: ""),
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }
}
