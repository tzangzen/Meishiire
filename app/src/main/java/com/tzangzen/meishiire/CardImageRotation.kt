package com.tzangzen.meishiire

import androidx.exifinterface.media.ExifInterface

object CardImageRotation {

    /**
     * 计算单次向右旋转 90°（顺时针）后的下一个角度
     */
    fun calculateNextRotation(currentDegrees: Int): Int {
        val normalized = ((currentDegrees % 360) + 360) % 360
        return (normalized + 90) % 360
    }

    /**
     * 计算单次向左旋转 90°（逆时针 / 顺时针 270°）后的下一个角度
     */
    fun calculatePreviousRotation(currentDegrees: Int): Int {
        val normalized = ((currentDegrees % 360) + 360) % 360
        return (normalized + 270) % 360
    }

    /**
     * 将 ExifInterface 的 ORIENTATION 标签映射为等效的顺时针旋转角度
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
     * 计算 EXIF 自身方向与手动旋转角度叠加后的最终旋转角度（归一化到 [0, 360)）
     */
    fun computeEffectiveRotation(orientation: Int, manualDegrees: Int): Float {
        val exifDegrees = mapExifOrientationToDegrees(orientation)
        val total = (exifDegrees + manualDegrees) % 360f
        return if (total < 0f) total + 360f else total
    }
}
