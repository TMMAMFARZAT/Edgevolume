package com.tamam.edgevolume

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.View

/** Circular volume indicator: grey ring, coloured arc for the level, and the percentage in the middle. */
class VolumeCircleView(context: Context, private val accent: Int) : View(context) {

    var percent: Int = 0
        set(v) { field = v.coerceIn(0, 100); invalidate() }

    private val density = resources.displayMetrics.density
    private val stroke = 14f * density

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(235, 255, 255, 255)
        style = Paint.Style.FILL
        setShadowLayer(8f * density, 0f, 2f * density, Color.argb(60, 0, 0, 0))
    }
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(224, 224, 224)
        style = Paint.Style.STROKE
        strokeWidth = stroke
        strokeCap = Paint.Cap.ROUND
    }
    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = accent
        style = Paint.Style.STROKE
        strokeWidth = stroke
        strokeCap = Paint.Cap.ROUND
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(66, 66, 66)
        textAlign = Paint.Align.CENTER
    }
    private val rect = RectF()

    init { setLayerType(LAYER_TYPE_SOFTWARE, null) } // needed for the shadow

    override fun onDraw(canvas: Canvas) {
        val pad = 10f * density
        val cx = width / 2f
        val cy = height / 2f
        val radius = minOf(width, height) / 2f - pad
        canvas.drawCircle(cx, cy, radius, bgPaint)

        val ringR = radius - stroke
        rect.set(cx - ringR, cy - ringR, cx + ringR, cy + ringR)
        canvas.drawArc(rect, 0f, 360f, false, trackPaint)
        if (percent > 0) canvas.drawArc(rect, -90f, percent * 3.6f, false, arcPaint)

        textPaint.textSize = ringR * 0.55f
        val y = cy - (textPaint.descent() + textPaint.ascent()) / 2
        canvas.drawText("$percent%", cx, y, textPaint)
    }
}
