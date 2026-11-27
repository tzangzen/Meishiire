package com.tzangzen.meishiire

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.LruCache
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import kotlin.math.max
import kotlin.math.roundToInt

object ImageUtils {

    private val maxMemory = (Runtime.getRuntime().maxMemory() / 1024).toInt()
    private val cacheSize = maxMemory / 8

    private val memoryCache = object : LruCache<String, Bitmap>(cacheSize) {
        override fun sizeOf(key: String, bitmap: Bitmap): Int {
            return bitmap.byteCount / 1024
        }
    }

    fun getFromCache(key: String): Bitmap? = memoryCache.get(key)

    fun putToCache(key: String, bitmap: Bitmap) {
        if (getFromCache(key) == null) {
            memoryCache.put(key, bitmap)
        }
    }

    fun loadThumbnailBitmap(imagePath: String, targetWidth: Int = 180, targetHeight: Int = 180): Bitmap? {
        val file = File(imagePath)
        if (!file.exists()) return null

        val cacheKey = "thumb_${imagePath}_${targetWidth}x${targetHeight}_${file.lastModified()}"
        getFromCache(cacheKey)?.let { return it }

        return try {
            val options = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            BitmapFactory.decodeFile(imagePath, options)

            options.inSampleSize = calculateInSampleSize(options, targetWidth, targetHeight)
            options.inJustDecodeBounds = false
            options.inPreferredConfig = Bitmap.Config.RGB_565

            val sampledBitmap = BitmapFactory.decodeFile(imagePath, options) ?: return null

            val exif = ExifInterface(imagePath)
            val orientation = exif.getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )

            val rotationDegrees = when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }

            val finalBitmap = if (rotationDegrees != 0f) {
                val matrix = Matrix().apply { postRotate(rotationDegrees) }
                val rotated = Bitmap.createBitmap(
                    sampledBitmap,
                    0,
                    0,
                    sampledBitmap.width,
                    sampledBitmap.height,
                    matrix,
                    true
                )
                if (rotated != sampledBitmap) {
                    sampledBitmap.recycle()
                }
                rotated
            } else {
                sampledBitmap
            }

            putToCache(cacheKey, finalBitmap)
            finalBitmap
        } catch (_: Exception) {
            null
        }
    }

    fun loadCorrectedBitmap(imagePath: String): Bitmap? {
        val file = File(imagePath)
        if (!file.exists()) return null

        val cacheKey = "full_${imagePath}_${file.lastModified()}"
        getFromCache(cacheKey)?.let { return it }

        return try {
            val options = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            BitmapFactory.decodeFile(imagePath, options)
            options.inSampleSize = calculateInSampleSize(options, 1600, 1600)
            options.inJustDecodeBounds = false

            val bitmap = BitmapFactory.decodeFile(imagePath, options) ?: return null
            val exif = ExifInterface(imagePath)
            val orientation = exif.getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )

            val rotationDegrees = when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }

            val result = if (rotationDegrees != 0f) {
                val matrix = Matrix().apply { postRotate(rotationDegrees) }
                val rotated = Bitmap.createBitmap(
                    bitmap,
                    0,
                    0,
                    bitmap.width,
                    bitmap.height,
                    matrix,
                    true
                )
                if (rotated != bitmap) {
                    bitmap.recycle()
                }
                rotated
            } else {
                bitmap
            }

            putToCache(cacheKey, result)
            result
        } catch (_: Exception) {
            null
        }
    }

    fun saveOptimizedCardImage(
        context: Context,
        sourceUri: Uri,
        destFile: File,
        maxDimension: Int = 1600,
        quality: Int = 85
    ): Boolean {
        return try {
            val orientation = getExifOrientation(context, sourceUri)
            val (origW, origH) = decodeDimensions(context, sourceUri)
            if (origW <= 0 || origH <= 0) return false

            val sampleSize = computeSampleSize(origW, origH, maxDimension)
            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }

            val decodedBitmap = context.contentResolver.openInputStream(sourceUri)?.use { input ->
                BitmapFactory.decodeStream(input, null, decodeOptions)
            } ?: return false

            val processedBitmap = applyScaleAndRotation(decodedBitmap, origW, origH, orientation, maxDimension)

            val parentDir = destFile.parentFile
            if (parentDir != null && !parentDir.exists()) {
                parentDir.mkdirs()
            }

            FileOutputStream(destFile).use { output ->
                processedBitmap.compress(Bitmap.CompressFormat.JPEG, quality, output)
            }

            if (processedBitmap != decodedBitmap) {
                decodedBitmap.recycle()
            }
            processedBitmap.recycle()
            true
        } catch (_: Exception) {
            false
        }
    }

    fun saveOptimizedCardImage(
        sourceFile: File,
        destFile: File,
        maxDimension: Int = 1600,
        quality: Int = 85
    ): Boolean {
        return try {
            val exif = ExifInterface(sourceFile.absolutePath)
            val orientation = exif.getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )

            val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(sourceFile.absolutePath, boundsOptions)
            val origW = boundsOptions.outWidth
            val origH = boundsOptions.outHeight
            if (origW <= 0 || origH <= 0) return false

            val sampleSize = computeSampleSize(origW, origH, maxDimension)
            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }

            val decodedBitmap = BitmapFactory.decodeFile(sourceFile.absolutePath, decodeOptions) ?: return false
            val processedBitmap = applyScaleAndRotation(decodedBitmap, origW, origH, orientation, maxDimension)

            val parentDir = destFile.parentFile
            if (parentDir != null && !parentDir.exists()) {
                parentDir.mkdirs()
            }

            val tempFile = if (sourceFile.absolutePath == destFile.absolutePath) {
                File(destFile.parentFile, "${destFile.name}.tmp")
            } else {
                destFile
            }

            FileOutputStream(tempFile).use { output ->
                processedBitmap.compress(Bitmap.CompressFormat.JPEG, quality, output)
            }

            if (tempFile != destFile) {
                if (sourceFile.exists()) sourceFile.delete()
                tempFile.renameTo(destFile)
            }

            if (processedBitmap != decodedBitmap) {
                decodedBitmap.recycle()
            }
            processedBitmap.recycle()
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun decodeDimensions(context: Context, uri: Uri): Pair<Int, Int> {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, options)
        }
        return Pair(options.outWidth, options.outHeight)
    }

    private fun getExifOrientation(context: Context, uri: Uri): Int {
        return try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val exif = ExifInterface(input)
                exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            } ?: ExifInterface.ORIENTATION_NORMAL
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }
    }

    private fun computeSampleSize(width: Int, height: Int, maxDimension: Int): Int {
        var sampleSize = 1
        var w = width
        var h = height
        while (max(w, h) / 2 >= maxDimension) {
            sampleSize *= 2
            w /= 2
            h /= 2
        }
        return sampleSize.coerceAtLeast(1)
    }

    private fun applyScaleAndRotation(
        bitmap: Bitmap,
        origW: Int,
        origH: Int,
        orientation: Int,
        maxDimension: Int
    ): Bitmap {
        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }

        val effectiveMax = max(origW, origH)
        val targetScale = if (effectiveMax > maxDimension) {
            maxDimension.toFloat() / effectiveMax.toFloat()
        } else {
            1.0f
        }

        val currentMax = max(bitmap.width, bitmap.height)
        val finalScale = if (effectiveMax > maxDimension) {
            maxDimension.toFloat() / currentMax.toFloat()
        } else {
            1.0f
        }

        val matrix = Matrix()
        if (degrees != 0f) {
            matrix.postRotate(degrees)
        }
        if (finalScale < 0.999f || finalScale > 1.001f) {
            matrix.postScale(finalScale, finalScale)
        }

        return if (!matrix.isIdentity) {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        } else {
            bitmap
        }
    }

    private fun calculateInSampleSize(
        options: BitmapFactory.Options,
        reqWidth: Int,
        reqHeight: Int
    ): Int {
        val (height: Int, width: Int) = options.outHeight to options.outWidth
        var inSampleSize = 1

        if (height > reqHeight || width > reqWidth) {
            val halfHeight: Int = height / 2
            val halfWidth: Int = width / 2

            while ((halfHeight / inSampleSize) >= reqHeight && (halfWidth / inSampleSize) >= reqWidth) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }

    fun saveRotatedCardImageToNewFile(sourcePath: String, destFile: File, degrees: Float): Boolean {
        val srcFile = File(sourcePath)
        if (!srcFile.exists()) return false
        return try {
            val exif = ExifInterface(sourcePath)
            val orientation = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            val totalDegrees = CardImageRotation.computeEffectiveRotation(orientation, degrees.toInt())
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(sourcePath, options)
            val origW = options.outWidth; val origH = options.outHeight
            if (origW <= 0 || origH <= 0) return false
            var sampleSize = 1; val maxDim = max(origW, origH)
            while (maxDim / (sampleSize * 2) >= 1600) { sampleSize *= 2 }
            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val sampledBmp = BitmapFactory.decodeFile(sourcePath, decodeOptions) ?: return false
            val currentMaxDim = max(sampledBmp.width, sampledBmp.height)
            val scale = if (currentMaxDim > 1600) 1600f / currentMaxDim else 1.0f
            val matrix = Matrix()
            if (scale != 1.0f) matrix.postScale(scale, scale)
            if (totalDegrees != 0f) matrix.postRotate(totalDegrees)
            val transformedBmp = Bitmap.createBitmap(sampledBmp, 0, 0, sampledBmp.width, sampledBmp.height, matrix, true)
            if (transformedBmp != sampledBmp) sampledBmp.recycle()
            destFile.parentFile?.mkdirs()
            FileOutputStream(destFile).use { out -> transformedBmp.compress(Bitmap.CompressFormat.JPEG, 85, out) }
            transformedBmp.recycle()
            true
        } catch (_: Exception) {
            if (destFile.exists()) destFile.delete()
            false
        }
    }

    fun rotateCardImageFileInPlace(imagePath: String, degrees: Float = 90f): Boolean {
        val sourceFile = File(imagePath)
        if (!sourceFile.exists()) return false
        val tempFile = File(sourceFile.parentFile, "${sourceFile.name}.tmp")
        val success = saveRotatedCardImageToNewFile(imagePath, tempFile, degrees)
        return if (success) {
            val renamed = tempFile.renameTo(sourceFile)
            if (renamed) {
                sourceFile.setLastModified(System.currentTimeMillis())
                true
            } else { tempFile.delete(); false }
        } else { tempFile.delete(); false }
    }

}
