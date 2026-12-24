package com.tzangzen.meishiire

import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

data class CropPoint(val x: Float, val y: Float)

object CropQuad {

    fun initialCorners(width: Float, height: Float): List<CropPoint> {
        val safeW = max(0f, width)
        val safeH = max(0f, height)
        return listOf(
            CropPoint(0f, 0f),
            CropPoint(safeW, 0f),
            CropPoint(safeW, safeH),
            CropPoint(0f, safeH)
        )
    }

    fun clamp(x: Float, y: Float, w: Float, h: Float): CropPoint {
        val maxW = max(0f, w)
        val maxH = max(0f, h)
        val safeX = if (x.isFinite()) x else 0f
        val safeY = if (y.isFinite()) y else 0f
        return CropPoint(
            x = safeX.coerceIn(0f, maxW),
            y = safeY.coerceIn(0f, maxH)
        )
    }

    fun isValid(points: List<CropPoint>, minSide: Float = 100f): Boolean {
        if (points.size != 4) return false
        if (points.any { !it.x.isFinite() || !it.y.isFinite() }) return false

        for (i in 0 until 4) {
            val a = points[i]
            val b = points[(i + 1) % 4]
            val c = points[(i + 2) % 4]
            val abx = b.x - a.x
            val aby = b.y - a.y
            val bcx = c.x - b.x
            val bcy = c.y - b.y
            val cross = abx * bcy - aby * bcx
            // Screen coordinates (y down): clockwise winding produces positive cross products.
            // Require strictly positive and |cross| >= 1 to reject mirrored, concave, crossed, or collinear points.
            if (cross < 1f) return false
        }

        val top = distance(points[0], points[1])
        val right = distance(points[1], points[2])
        val bottom = distance(points[2], points[3])
        val left = distance(points[3], points[0])

        val outWidth = max(top, bottom)
        val outHeight = max(left, right)
        return outWidth >= minSide && outHeight >= minSide
    }

    fun outputSize(points: List<CropPoint>): Pair<Int, Int> {
        require(points.size == 4) { "CropQuad requires 4 points" }
        val top = distance(points[0], points[1])
        val right = distance(points[1], points[2])
        val bottom = distance(points[2], points[3])
        val left = distance(points[3], points[0])
        return Pair(
            max(top, bottom).roundToInt(),
            max(left, right).roundToInt()
        )
    }

    fun rotateCw(points: List<CropPoint>, height: Float): List<CropPoint> {
        require(points.size == 4) { "CropQuad requires 4 points" }
        val rotated = points.map { pt -> CropPoint(height - pt.y, pt.x) }
        return listOf(rotated[3], rotated[0], rotated[1], rotated[2])
    }

    private fun distance(a: CropPoint, b: CropPoint): Float {
        return hypot(b.x - a.x, b.y - a.y)
    }
}
