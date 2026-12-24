package com.tzangzen.meishiire.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Matrix
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.animation.DecelerateInterpolator
import androidx.appcompat.widget.AppCompatImageView

class ZoomableImageView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : AppCompatImageView(context, attrs, defStyleAttr) {

    private val baseMatrix = Matrix()
    private val suppMatrix = Matrix()
    private val drawMatrix = Matrix()
    private val matrixValues = FloatArray(9)

    private val minScale = 1.0f
    private val maxScale = 4.0f
    private val doubleTapScale = 2.5f

    var onSingleTapConfirmedListener: (() -> Unit)? = null
    var onLongClickListenerCustom: (() -> Unit)? = null

    private val scaleDetector: ScaleGestureDetector
    private val gestureDetector: GestureDetector

    init {
        scaleType = ScaleType.MATRIX

        scaleDetector = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                val currentScale = getScale()
                var scaleFactor = detector.scaleFactor
                if ((currentScale >= maxScale && scaleFactor > 1.0f) || (currentScale <= minScale && scaleFactor < 1.0f)) {
                    return true
                }
                val targetScale = (currentScale * scaleFactor).coerceIn(minScale, maxScale)
                scaleFactor = targetScale / currentScale
                suppMatrix.postScale(scaleFactor, scaleFactor, detector.focusX, detector.focusY)
                checkAndApplyMatrix()
                return true
            }
        })

        gestureDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean = true

            override fun onScroll(
                e1: MotionEvent?,
                e2: MotionEvent,
                distanceX: Float,
                distanceY: Float
            ): Boolean {
                if (getScale() > 1.01f) {
                    suppMatrix.postTranslate(-distanceX, -distanceY)
                    checkAndApplyMatrix()
                    return true
                }
                return false
            }

            override fun onDoubleTap(e: MotionEvent): Boolean {
                val currentScale = getScale()
                val targetScale = if (currentScale > 1.2f) minScale else doubleTapScale
                animateScale(currentScale, targetScale, e.x, e.y)
                return true
            }

            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                if (getScale() <= 1.01f) {
                    onSingleTapConfirmedListener?.invoke()
                }
                return true
            }

            override fun onLongPress(e: MotionEvent) {
                onLongClickListenerCustom?.invoke()
            }
        })
    }

    override fun setImageDrawable(drawable: Drawable?) {
        super.setImageDrawable(drawable)
        resetZoom()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        resetZoom()
    }

    fun resetZoom() {
        val d = drawable ?: return
        val viewWidth = width.toFloat()
        val viewHeight = height.toFloat()
        if (viewWidth <= 0 || viewHeight <= 0) return

        val drawableWidth = d.intrinsicWidth.toFloat()
        val drawableHeight = d.intrinsicHeight.toFloat()
        if (drawableWidth <= 0 || drawableHeight <= 0) return

        baseMatrix.reset()
        val widthScale = viewWidth / drawableWidth
        val heightScale = viewHeight / drawableHeight
        val scale = minOf(widthScale, heightScale)

        val dx = (viewWidth - drawableWidth * scale) / 2f
        val dy = (viewHeight - drawableHeight * scale) / 2f

        baseMatrix.postScale(scale, scale)
        baseMatrix.postTranslate(dx, dy)

        suppMatrix.reset()
        checkAndApplyMatrix()
    }

    private fun getScale(): Float {
        suppMatrix.getValues(matrixValues)
        return matrixValues[Matrix.MSCALE_X]
    }

    private fun getDisplayRect(): RectF {
        val rect = RectF()
        val d = drawable
        if (d != null) {
            rect.set(0f, 0f, d.intrinsicWidth.toFloat(), d.intrinsicHeight.toFloat())
            drawMatrix.set(baseMatrix)
            drawMatrix.postConcat(suppMatrix)
            drawMatrix.mapRect(rect)
        }
        return rect
    }

    private fun checkAndApplyMatrix() {
        val rect = getDisplayRect()
        val viewWidth = width.toFloat()
        val viewHeight = height.toFloat()
        if (viewWidth <= 0 || viewHeight <= 0) return

        var deltaX = 0f
        var deltaY = 0f

        // Horizontal bounds and centering
        if (rect.width() <= viewWidth) {
            deltaX = (viewWidth - rect.width()) / 2f - rect.left
        } else {
            if (rect.left > 0f) {
                deltaX = -rect.left
            } else if (rect.right < viewWidth) {
                deltaX = viewWidth - rect.right
            }
        }

        // Vertical bounds and centering
        if (rect.height() <= viewHeight) {
            deltaY = (viewHeight - rect.height()) / 2f - rect.top
        } else {
            if (rect.top > 0f) {
                deltaY = -rect.top
            } else if (rect.bottom < viewHeight) {
                deltaY = viewHeight - rect.bottom
            }
        }

        suppMatrix.postTranslate(deltaX, deltaY)
        drawMatrix.set(baseMatrix)
        drawMatrix.postConcat(suppMatrix)
        imageMatrix = drawMatrix
    }

    private fun animateScale(startScale: Float, endScale: Float, focusX: Float, focusY: Float) {
        val animator = ValueAnimator.ofFloat(startScale, endScale)
        animator.duration = 200
        animator.interpolator = DecelerateInterpolator()
        var prevScale = startScale
        animator.addUpdateListener { va ->
            val curr = va.animatedValue as Float
            val factor = curr / prevScale
            prevScale = curr
            suppMatrix.postScale(factor, factor, focusX, focusY)
            checkAndApplyMatrix()
        }
        animator.start()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        var handled = scaleDetector.onTouchEvent(event)
        handled = gestureDetector.onTouchEvent(event) || handled
        return handled || super.onTouchEvent(event)
    }
}
