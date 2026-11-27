package com.tzangzen.meishiire

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import androidx.core.content.ContextCompat
import kotlin.math.hypot
import kotlin.math.min

class CropOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val density = resources.displayMetrics.density
    private val handleRadiusPx = 12f * density
    private val touchRadiusPx = 36f * density

    private val primaryColor = ContextCompat.getColor(context, R.color.md_theme_primary)
    private val errorColor = ContextCompat.getColor(context, R.color.md_theme_error)

    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.5f * density
        color = primaryColor
    }

    private val handleFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = primaryColor
    }

    private val handleStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.5f * density
        color = Color.WHITE
    }

    private val quadPath = Path()

    private var bitmapWidth: Int = 0
    private var bitmapHeight: Int = 0
    private val corners = MutableList(4) { CropPoint(0f, 0f) }
    private var isQuadValid: Boolean = false

    private var activeHandleIndex: Int = -1
    private var touchOffsetX: Float = 0f
    private var touchOffsetY: Float = 0f

    var onCornersChanged: ((List<CropPoint>, Boolean) -> Unit)? = null

    fun setImageDimensions(width: Int, height: Int, initialCorners: List<CropPoint>? = null) {
        bitmapWidth = width
        bitmapHeight = height
        val resolved = if (initialCorners != null && initialCorners.size == 4) {
            initialCorners.map { CropQuad.clamp(it.x, it.y, width.toFloat(), height.toFloat()) }
        } else {
            CropQuad.initialCorners(width.toFloat(), height.toFloat())
        }
        setCorners(resolved)
    }

    fun getCorners(): List<CropPoint> = corners.toList()

    fun setCorners(points: List<CropPoint>) {
        if (points.size != 4) return
        for (i in 0 until 4) {
            corners[i] = points[i]
        }
        isQuadValid = CropQuad.isValid(corners)
        invalidate()
    }

    private fun computeDisplayTransform(): Triple<Float, Float, Float>? {
        if (bitmapWidth <= 0 || bitmapHeight <= 0) return null
        val availW = (width - paddingLeft - paddingRight).toFloat()
        val availH = (height - paddingTop - paddingBottom).toFloat()
        if (availW <= 0f || availH <= 0f) return null

        val scale = min(availW / bitmapWidth.toFloat(), availH / bitmapHeight.toFloat())
        val drawnW = bitmapWidth * scale
        val drawnH = bitmapHeight * scale
        val offsetX = paddingLeft + (availW - drawnW) / 2f
        val offsetY = paddingTop + (availH - drawnH) / 2f
        return Triple(scale, offsetX, offsetY)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val (scale, offsetX, offsetY) = computeDisplayTransform() ?: return

        val viewPoints = corners.map { pt ->
            CropPoint(offsetX + pt.x * scale, offsetY + pt.y * scale)
        }

        linePaint.color = if (isQuadValid) primaryColor else errorColor
        quadPath.reset()
        quadPath.moveTo(viewPoints[0].x, viewPoints[0].y)
        quadPath.lineTo(viewPoints[1].x, viewPoints[1].y)
        quadPath.lineTo(viewPoints[2].x, viewPoints[2].y)
        quadPath.lineTo(viewPoints[3].x, viewPoints[3].y)
        quadPath.close()
        canvas.drawPath(quadPath, linePaint)

        for (pt in viewPoints) {
            canvas.drawCircle(pt.x, pt.y, handleRadiusPx, handleFillPaint)
            canvas.drawCircle(pt.x, pt.y, handleRadiusPx, handleStrokePaint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val (scale, offsetX, offsetY) = computeDisplayTransform() ?: return false

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                var bestIndex = -1
                var bestDist = touchRadiusPx
                for (i in 0 until 4) {
                    val vx = offsetX + corners[i].x * scale
                    val vy = offsetY + corners[i].y * scale
                    val dist = hypot(event.x - vx, event.y - vy)
                    if (dist <= bestDist) {
                        bestDist = dist
                        bestIndex = i
                        touchOffsetX = vx - event.x
                        touchOffsetY = vy - event.y
                    }
                }
                if (bestIndex != -1) {
                    activeHandleIndex = bestIndex
                    parent?.requestDisallowInterceptTouchEvent(true)
                    return true
                }
                return false
            }

            MotionEvent.ACTION_MOVE -> {
                if (activeHandleIndex !in 0..3) return false
                val targetVx = event.x + touchOffsetX
                val targetVy = event.y + touchOffsetY
                val bx = (targetVx - offsetX) / scale
                val by = (targetVy - offsetY) / scale
                corners[activeHandleIndex] = CropQuad.clamp(
                    bx,
                    by,
                    bitmapWidth.toFloat(),
                    bitmapHeight.toFloat()
                )
                isQuadValid = CropQuad.isValid(corners)
                invalidate()
                onCornersChanged?.invoke(corners.toList(), isQuadValid)
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (activeHandleIndex != -1) {
                    activeHandleIndex = -1
                    parent?.requestDisallowInterceptTouchEvent(false)
                    if (event.actionMasked == MotionEvent.ACTION_UP) {
                        performClick()
                    }
                    return true
                }
                return false
            }
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }
}
