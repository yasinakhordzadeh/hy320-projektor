package com.hy320.agent

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View
import com.hy320.shared.Corner
import com.hy320.shared.GridStyle
import com.hy320.shared.KeystoneState

/**
 * Full-screen non-interactive overlay drawn on the projector so the user
 * can align corners, check parallel edges, and verify 16:9 geometry while adjusting.
 */
class CalibrationOverlayView(context: Context) : View(context) {

    var gridStyle: GridStyle = GridStyle.STANDARD_16_9
        set(value) {
            field = value
            invalidate()
        }

    var activeCorner: Corner? = null
        set(value) {
            field = value
            invalidate()
        }

    var keystoneState: KeystoneState = KeystoneState()
        set(value) {
            field = value
            invalidate()
        }

    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#00E5FF")
        style = Paint.Style.STROKE
        strokeWidth = 5f
    }

    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(140, 0, 229, 255)
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }

    private val parallelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(190, 0, 255, 136)
        style = Paint.Style.STROKE
        strokeWidth = 2.5f
        pathEffect = DashPathEffect(floatArrayOf(18f, 12f), 0f)
    }

    private val diagonalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(95, 255, 255, 255)
        style = Paint.Style.STROKE
        strokeWidth = 1.5f
    }

    private val cornerIdlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#00FF88")
        style = Paint.Style.STROKE
        strokeWidth = 8f
    }

    private val cornerActivePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFB300")
        style = Paint.Style.STROKE
        strokeWidth = 12f
    }

    private val cornerFillActivePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(70, 255, 179, 0)
        style = Paint.Style.FILL
    }

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 28f
        isFakeBoldText = true
    }

    private val badgeBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(190, 12, 18, 28)
        style = Paint.Style.FILL
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        // Outer 16:9 / screen boundary
        val margin = 10f
        canvas.drawRect(margin, margin, w - margin, h - margin, borderPaint)

        // Grid lines
        val cols = if (gridStyle == GridStyle.DENSE_GRID) 12 else 8
        val rows = if (gridStyle == GridStyle.DENSE_GRID) 8 else 6

        for (i in 1 until cols) {
            val x = w * i / cols
            canvas.drawLine(x, 0f, x, h, gridPaint)
        }
        for (j in 1 until rows) {
            val y = h * j / rows
            canvas.drawLine(0f, y, w, y, gridPaint)
        }

        // Parallel horizontal & vertical alignment guides (10% inset & center)
        val insetX = w * 0.08f
        val insetY = h * 0.08f
        canvas.drawRect(insetX, insetY, w - insetX, h - insetY, parallelPaint)

        // Center crosshair
        val cx = w / 2f
        val cy = h / 2f
        canvas.drawLine(cx - 80f, cy, cx + 80f, cy, cornerIdlePaint)
        canvas.drawLine(cx, cy - 80f, cx, cy + 80f, cornerIdlePaint)
        canvas.drawCircle(cx, cy, 36f, parallelPaint)

        if (gridStyle != GridStyle.CROSSHAIR_LEVEL) {
            // Diagonals
            canvas.drawLine(0f, 0f, w, h, diagonalPaint)
            canvas.drawLine(w, 0f, 0f, h, diagonalPaint)
        }

        // 4 Corner brackets + labels
        drawCornerBracket(canvas, Corner.TOP_LEFT, margin, margin, 1f, 1f, w, h)
        drawCornerBracket(canvas, Corner.TOP_RIGHT, w - margin, margin, -1f, 1f, w, h)
        drawCornerBracket(canvas, Corner.BOTTOM_LEFT, margin, h - margin, 1f, -1f, w, h)
        drawCornerBracket(canvas, Corner.BOTTOM_RIGHT, w - margin, h - margin, -1f, -1f, w, h)

        // Center info badge
        val badgeW = 540f
        val badgeH = 96f
        val badgeRect = RectF(cx - badgeW / 2f, 36f, cx + badgeW / 2f, 36f + badgeH)
        canvas.drawRoundRect(badgeRect, 18f, 18f, badgeBgPaint)
        canvas.drawRoundRect(badgeRect, 18f, 18f, borderPaint)

        val activeText = activeCorner?.let { " | گوشه فعال: ${cornerLabel(it)}" } ?: ""
        val infoLine1 = "HY320 Alignment Grid (Zoom: ${keystoneState.zoom}%)$activeText"
        val infoLine2 = "TL(${keystoneState.tlX},${keystoneState.tlY})  TR(${keystoneState.trX},${keystoneState.trY})  BL(${keystoneState.blX},${keystoneState.blY})  BR(${keystoneState.brX},${keystoneState.brY})"
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = 24f
        textPaint.color = Color.parseColor("#00E5FF")
        canvas.drawText(infoLine1, cx, badgeRect.top + 38f, textPaint)
        textPaint.textSize = 20f
        textPaint.color = Color.WHITE
        canvas.drawText(infoLine2, cx, badgeRect.top + 74f, textPaint)
    }

    private fun drawCornerBracket(
        canvas: Canvas,
        corner: Corner,
        x: Float,
        y: Float,
        dirX: Float,
        dirY: Float,
        w: Float,
        h: Float
    ) {
        val isActive = activeCorner == corner
        val paint = if (isActive) cornerActivePaint else cornerIdlePaint
        val len = 90f

        if (isActive) {
            canvas.drawCircle(x + dirX * 36f, y + dirY * 36f, 64f, cornerFillActivePaint)
        }

        val path = Path().apply {
            moveTo(x + dirX * len, y)
            lineTo(x, y)
            lineTo(x, y + dirY * len)
        }
        canvas.drawPath(path, paint)

        val label = cornerLabel(corner)
        textPaint.textAlign = if (dirX > 0) Paint.Align.LEFT else Paint.Align.RIGHT
        textPaint.textSize = if (isActive) 30f else 24f
        textPaint.color = if (isActive) Color.parseColor("#FFB300") else Color.parseColor("#00FF88")
        val tx = x + dirX * 26f
        val ty = if (dirY > 0) y + 54f else y - 34f
        canvas.drawText(label, tx, ty, textPaint)
    }

    private fun cornerLabel(corner: Corner): String = when (corner) {
        Corner.TOP_LEFT -> "TL بالا-چپ"
        Corner.TOP_RIGHT -> "TR بالا-راست"
        Corner.BOTTOM_LEFT -> "BL پایین-چپ"
        Corner.BOTTOM_RIGHT -> "BR پایین-راست"
    }
}
