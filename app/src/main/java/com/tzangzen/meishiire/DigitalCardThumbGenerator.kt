package com.tzangzen.meishiire

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils

object DigitalCardThumbGenerator {

    private const val THUMB_WIDTH = 180
    private const val THUMB_HEIGHT = 120
    private const val CORNER_RADIUS = 10f

    /**
     * Build cache key from card ID and content hash.
     * Previews always render on white regardless of system theme, so no dark/light suffix is needed.
     */
    fun buildCacheKey(item: Meishi, isDarkMode: Boolean = false): String {
        val contentHash = (item.company + item.department + item.title + item.lastName + item.firstName).hashCode()
        return "thumb_dc_${item.id}_${contentHash}_white"
    }

    /**
     * Render miniature digital card bitmap (90mm:55mm aspect ratio).
     * Always uses a high-contrast white paper-card background regardless of theme.
     */
    fun generate(context: Context, item: Meishi): Bitmap {
        val bitmap = Bitmap.createBitmap(THUMB_WIDTH, THUMB_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Fixed white background palette
        val cardBgColor = Color.parseColor("#FFFFFF")
        val borderColor = Color.parseColor("#E0E3E8")
        val companyColor = Color.parseColor("#1B64DA")
        val nameColor = Color.parseColor("#1A1D20")
        val roleColor = Color.parseColor("#606773")

        // 1. Draw card background and rounded border
        val rect = RectF(1.5f, 1.5f, THUMB_WIDTH - 1.5f, THUMB_HEIGHT - 1.5f)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = cardBgColor
        }
        canvas.drawRoundRect(rect, CORNER_RADIUS, CORNER_RADIUS, bgPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
            color = borderColor
        }
        canvas.drawRoundRect(rect, CORNER_RADIUS, CORNER_RADIUS, borderPaint)

        // Horizontal padding
        val paddingLeft = 14f
        val paddingRight = 14f
        val maxTextWidth = (THUMB_WIDTH - paddingLeft - paddingRight).coerceAtLeast(10f)

        // 2. Company name (top; rule 9: omit if blank)
        val companyText = item.company.trim()
        if (companyText.isNotEmpty()) {
            val compPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = companyColor
                textSize = 12f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val ellipComp = TextUtils.ellipsize(companyText, compPaint, maxTextWidth, TextUtils.TruncateAt.END).toString()
            canvas.drawText(ellipComp, paddingLeft, 26f, compPaint)
        }

        // 3. Full name (center; rule 9: omit if blank)
        val fullName = "${item.lastName} ${item.firstName}".trim()
        if (fullName.isNotEmpty()) {
            val namePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = nameColor
                textSize = 18f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val ellipName = TextUtils.ellipsize(fullName, namePaint, maxTextWidth, TextUtils.TruncateAt.END).toString()
            val nameBaseline = if (companyText.isEmpty()) 58f else 64f
            canvas.drawText(ellipName, paddingLeft, nameBaseline, namePaint)
        }

        // 4. Department and title (rule 9: omit if blank)
        val role = "${item.department} ${item.title}".trim()
        if (role.isNotEmpty()) {
            val rolePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = roleColor
                textSize = 11f
                typeface = Typeface.DEFAULT
            }
            val ellipRole = TextUtils.ellipsize(role, rolePaint, maxTextWidth, TextUtils.TruncateAt.END).toString()
            val roleBaseline = if (companyText.isEmpty() && fullName.isEmpty()) 60f else 88f
            canvas.drawText(ellipRole, paddingLeft, roleBaseline, rolePaint)
        }

        return bitmap
    }
}
