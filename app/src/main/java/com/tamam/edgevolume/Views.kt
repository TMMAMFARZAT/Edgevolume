package com.tamam.edgevolume

import android.content.Context
import android.graphics.Canvas
import android.graphics.RectF
import android.view.View

/** Volume indicator shown in the middle of the screen. */
class IndicatorView(context: Context, private val style: String, private val accent: Int) : View(context) {
    private var shown = -1f
    private var anim: android.animation.ValueAnimator? = null

    /** Target level; the drawing glides to it smoothly instead of jumping. */
    var percent: Int = 0
        set(v) {
            field = v.coerceIn(0, 100)
            if (shown < 0f) { shown = field.toFloat(); invalidate(); return }
            anim?.cancel()
            anim = android.animation.ValueAnimator.ofFloat(shown, field.toFloat()).apply {
                duration = 220
                interpolator = android.view.animation.DecelerateInterpolator()
                addUpdateListener { shown = it.animatedValue as Float; invalidate() }
                start()
            }
        }

    init { setLayerType(LAYER_TYPE_SOFTWARE, null) } // shadows and blur

    override fun onDraw(canvas: Canvas) {
        IndicatorPainter.draw(canvas, style, width.toFloat(), height.toFloat(), shown.coerceAtLeast(0f).toInt(), accent, resources.displayMetrics.density)
    }
}

/** One +/− button of the floating overlay. */
class ButtonFaceView(context: Context, private val style: String, private val plus: Boolean, private val accent: Int) : View(context) {
    init { setLayerType(LAYER_TYPE_SOFTWARE, null) }
    override fun onDraw(canvas: Canvas) {
        ButtonPainter.drawFace(canvas, style, RectF(0f, 0f, width.toFloat(), height.toFloat()), plus, accent, resources.displayMetrics.density)
    }
}

/** Touch strip of the overlay. */
class StripView(context: Context, private val style: String, private val accent: Int) : View(context) {
    override fun onDraw(canvas: Canvas) {
        ButtonPainter.drawStrip(canvas, style, RectF(0f, 0f, width.toFloat(), height.toFloat()), accent, resources.displayMetrics.density)
    }
}

/** Draws something designed for [nativeWdp]×[nativeHdp] dp, scaled down to fit (style previews). */
class PreviewView(
    context: Context,
    private val nativeWdp: Int,
    private val nativeHdp: Int,
    private val drawer: (Canvas, Float, Float, Float) -> Unit
) : View(context) {
    init { setLayerType(LAYER_TYPE_SOFTWARE, null) }
    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val nw = nativeWdp * d; val nh = nativeHdp * d
        val s = minOf(width / nw, height / nh, 1f)
        canvas.save()
        canvas.translate((width - nw * s) / 2, (height - nh * s) / 2)
        canvas.scale(s, s)
        drawer(canvas, nw, nh, d)
        canvas.restore()
    }
}
