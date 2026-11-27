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
     * 构建缓存键：包含名片 ID 与内容特征哈希
     * 无论系统深浅色模式，均固定生成白底预览，因此不再区分深浅模式后缀
     */
    fun buildCacheKey(item: Meishi, isDarkMode: Boolean = false): String {
        val contentHash = (item.company + item.department + item.title + item.lastName + item.firstName).hashCode()
        return "thumb_dc_${item.id}_${contentHash}_white"
    }

    /**
     * 绘制微缩数字名片位图（符合 90mm:55mm 比例）
     * 无论系统深浅色主题，统一使用纸质名片风格的白底高对比配色
     */
    fun generate(context: Context, item: Meishi): Bitmap {
        val bitmap = Bitmap.createBitmap(THUMB_WIDTH, THUMB_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // 固定白底配色
        val cardBgColor = Color.parseColor("#FFFFFF")
        val borderColor = Color.parseColor("#E0E3E8")
        val companyColor = Color.parseColor("#1B64DA")
        val nameColor = Color.parseColor("#1A1D20")
        val roleColor = Color.parseColor("#606773")

        // 1. 绘制卡片背景与圆角边框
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

        // 内边距
        val paddingLeft = 14f
        val paddingRight = 14f
        val maxTextWidth = (THUMB_WIDTH - paddingLeft - paddingRight).coerceAtLeast(10f)

        // 2. 公司名（顶部，规则 9：未填写则不绘制）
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

        // 3. 姓名（居中位置，规则 9：未填写则不绘制）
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

        // 4. 头衔与部门（规则 9：未填写则不绘制）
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
