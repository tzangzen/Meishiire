package com.tzangzen.meishiire

import androidx.exifinterface.media.ExifInterface

object CardImageRotation {

    /**
     * Compute next angle after rotating 90° right (clockwise)
     */
    fun calculateNextRotation(currentDegrees: Int): Int {
        val normalized = ((currentDegrees % 360) + 360) % 360
        return (normalized + 90) % 360
    }

    /**
     * Compute next angle after rotating 90° left (counter-clockwise / 270° clockwise)
     */
    fun calculatePreviousRotation(currentDegrees: Int): Int {
        val normalized = ((currentDegrees % 360) + 360) % 360
        return (normalized + 270) % 360
    }

    /**
     * Map ExifInterface ORIENTATION tag to equivalent clockwise rotation degrees
     */
    fun mapExifOrientationToDegrees(orientation: Int): Float {
        return when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            ExifInterface.ORIENTATION_NORMAL -> 0f
            else -> 0f
        }
    }

    /**
     * Compute total rotation combining EXIF orientation and manual degrees, normalized to [0, 360)
     */
    fun computeEffectiveRotation(orientation: Int, manualDegrees: Int): Float {
        val exifDegrees = mapExifOrientationToDegrees(orientation)
        val total = (exifDegrees + manualDegrees) % 360f
        return if (total < 0f) total + 360f else total
    }
}
