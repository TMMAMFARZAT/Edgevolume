package com.tamam.edgevolume

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.min
import kotlin.math.roundToInt

/** Neumorphism (soft UI) theme: colours and helpers. */
object Neu {
    val BG = Color.rgb(236, 240, 243)
    val TEAL = Color.rgb(28, 197, 208)
    val TEAL_LIGHT = Color.rgb(110, 224, 230)
    val TEXT = Color.rgb(43, 47, 54)
    val TEXT2 = Color.rgb(138, 147, 160)
    val SHADOW = Color.argb(150, 163, 177, 198)

    fun dp(ctx: Context, v: Float) = v * ctx.resources.displayMetrics.density
    fun dpi(ctx: Context, v: Int) = (v * ctx.resources.displayMetrics.density).roundToInt()

    fun isRtl(v: View) = v.layoutDirection == View.LAYOUT_DIRECTION_RTL

    fun text(ctx: Context, s: String, sizeSp: Float, color: Int = TEXT, bold: Boolean = false) = TextView(ctx).apply {
        text = s
        setTextColor(color)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    /** Apply a neumorphic background (needs a software layer for the soft shadows). */
    fun <T : View> style(v: T, mode: Int, radiusDp: Float, pad: Int = 0): T {
        val m = dpi(v.context, 9)
        v.background = NeuDrawable(v.context, mode, dp(v.context, radiusDp))
        v.setLayerType(View.LAYER_TYPE_SOFTWARE, null)
        v.setPadding(m + pad, m + pad, m + pad, m + pad)
        return v
    }

    /** A raised card holding a vertical list of rows. */
    fun card(ctx: Context): LinearLayout = style(LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
    }, NeuDrawable.RAISED, 22f, dpi(ctx, 14))

    /** Accent (teal) pill button. */
    fun accentButton(ctx: Context, label: String, onClick: () -> Unit) = style(TextView(ctx).apply {
        text = label
        gravity = Gravity.CENTER
        setTextColor(Color.WHITE)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
        typeface = Typeface.DEFAULT_BOLD
        setOnClickListener { onClick() }
    }, NeuDrawable.ACCENT, 26f, dpi(ctx, 12))

    fun lp(w: Int = ViewGroup.LayoutParams.MATCH_PARENT, h: Int = ViewGroup.LayoutParams.WRAP_CONTENT, top: Int = 0) =
        LinearLayout.LayoutParams(w, h).apply { topMargin = top }
}

/** Soft-UI rounded rectangle: raised (two soft shadows), inset (concave) or accent (teal, raised). */
class NeuDrawable(ctx: Context, private val mode: Int, private val radius: Float) : Drawable() {
    companion object { const val RAISED = 0; const val INSET = 1; const val ACCENT = 2 }

    private val m = Neu.dp(ctx, 9f)
    private val off = Neu.dp(ctx, 4f)
    private val blur = Neu.dp(ctx, 8f)
    private val dark = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Neu.BG; setShadowLayer(blur, off, off, Neu.SHADOW) }
    private val light = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Neu.BG; setShadowLayer(blur, -off, -off, Color.WHITE) }
    private val face = Paint(Paint.ANTI_ALIAS_FLAG)
    private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = Neu.dp(ctx, 1f) }

    override fun draw(c: Canvas) {
        val r = RectF(bounds).apply { inset(m, m) }
        val rad = min(radius, min(r.width(), r.height()) / 2)
        when (mode) {
            INSET -> {
                face.shader = LinearGradient(r.left, r.top, r.right, r.bottom,
                    Color.rgb(217, 223, 231), Color.rgb(246, 248, 251), Shader.TileMode.CLAMP)
                c.drawRoundRect(r, rad, rad, face)
                edge.color = Color.argb(120, 200, 208, 218)
                c.drawRoundRect(r, rad, rad, edge)
            }
            else -> {
                c.drawRoundRect(r, rad, rad, dark)
                c.drawRoundRect(r, rad, rad, light)
                face.shader = if (mode == ACCENT)
                    LinearGradient(r.left, r.top, r.right, r.bottom, Neu.TEAL_LIGHT, Neu.TEAL, Shader.TileMode.CLAMP)
                else LinearGradient(r.left, r.top, r.right, r.bottom, Color.rgb(242, 245, 248), Color.rgb(230, 234, 238), Shader.TileMode.CLAMP)
                c.drawRoundRect(r, rad, rad, face)
            }
        }
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: ColorFilter?) {}
    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}

/** Soft-UI slider: inset track, teal fill, raised white knob. */
class NeuSlider(
    ctx: Context, private val minV: Int, private val maxV: Int, value: Int,
    private val onChange: (Int) -> Unit, private val onRelease: (Int) -> Unit
) : View(ctx) {
    var value = value.coerceIn(minV, maxV)
        private set
    var enabledLook = true
        set(v) { field = v; alpha = if (v) 1f else 0.45f; invalidate() }

    private val d = resources.displayMetrics.density
    private val track = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val knobDark = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; setShadowLayer(5 * d, 2 * d, 2 * d, Neu.SHADOW) }
    private val knobDot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Neu.TEAL }

    init {
        setLayerType(LAYER_TYPE_SOFTWARE, null)
        minimumHeight = (44 * d).toInt()
    }

    override fun onMeasure(w: Int, h: Int) =
        setMeasuredDimension(MeasureSpec.getSize(w), (44 * d).toInt())

    private val pad get() = 18 * d

    private fun frac() = (value - minV).toFloat() / (maxV - minV)

    override fun onDraw(c: Canvas) {
        val cy = height / 2f
        val th = 12 * d
        val left = pad; val right = width - pad
        val r = RectF(left, cy - th / 2, right, cy + th / 2)
        track.shader = LinearGradient(0f, r.top, 0f, r.bottom, Color.rgb(212, 219, 228), Color.rgb(245, 247, 250), Shader.TileMode.CLAMP)
        c.drawRoundRect(r, th / 2, th / 2, track)
        val rtl = Neu.isRtl(this)
        val kx = if (rtl) right - (right - left) * frac() else left + (right - left) * frac()
        val fr = if (rtl) RectF(kx, r.top, right, r.bottom) else RectF(left, r.top, kx, r.bottom)
        fill.shader = LinearGradient(fr.left, 0f, fr.right, 0f, Neu.TEAL_LIGHT, Neu.TEAL, Shader.TileMode.CLAMP)
        c.drawRoundRect(fr, th / 2, th / 2, fill)
        c.drawCircle(kx, cy, 13 * d, knobDark)
        c.drawCircle(kx, cy, 4 * d, knobDot)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (!enabledLook) return false
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                var f = ((e.x - pad) / (width - 2 * pad)).coerceIn(0f, 1f)
                if (Neu.isRtl(this)) f = 1f - f
                val nv = (minV + f * (maxV - minV)).roundToInt()
                if (nv != value) { value = nv; onChange(nv); invalidate() }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                onRelease(value)
            }
        }
        return true
    }
}

/** Soft-UI on/off switch. */
class NeuToggle(ctx: Context, checked: Boolean, private val onChange: (Boolean) -> Unit) : View(ctx) {
    var checked = checked
        private set
    private var pos = if (checked) 1f else 0f
    private val d = resources.displayMetrics.density
    private val track = Paint(Paint.ANTI_ALIAS_FLAG)
    private val knob = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; setShadowLayer(4 * d, 1.5f * d, 1.5f * d, Neu.SHADOW) }

    init { setLayerType(LAYER_TYPE_SOFTWARE, null); setOnClickListener { set(!this.checked, true) } }

    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension((64 * d).toInt(), (40 * d).toInt())

    fun set(v: Boolean, notify: Boolean) {
        if (v == checked) return
        checked = v
        ValueAnimator.ofFloat(pos, if (v) 1f else 0f).apply {
            duration = 180
            addUpdateListener { pos = it.animatedValue as Float; invalidate() }
            start()
        }
        if (notify) onChange(v)
    }

    override fun onDraw(c: Canvas) {
        val r = RectF(4 * d, 7 * d, width - 4 * d, height - 7 * d)
        val rad = r.height() / 2
        track.shader = if (pos > 0.5f)
            LinearGradient(r.left, 0f, r.right, 0f, Neu.TEAL_LIGHT, Neu.TEAL, Shader.TileMode.CLAMP)
        else LinearGradient(0f, r.top, 0f, r.bottom, Color.rgb(212, 219, 228), Color.rgb(245, 247, 250), Shader.TileMode.CLAMP)
        c.drawRoundRect(r, rad, rad, track)
        val p = if (Neu.isRtl(this)) 1f - pos else pos
        val kx = r.left + rad + (r.width() - 2 * rad) * p
        c.drawCircle(kx, r.centerY(), rad - 3 * d, knob)
    }
}

/** Soft-UI segmented control (one option highlighted in teal). */
class NeuSegmented(ctx: Context, private val options: List<String>, selected: Int, private val onSelect: (Int) -> Unit) :
    LinearLayout(ctx) {
    private val items = mutableListOf<TextView>()
    var selected = selected
        private set

    init {
        orientation = HORIZONTAL
        Neu.style(this, NeuDrawable.INSET, 26f, Neu.dpi(ctx, 2))
        options.forEachIndexed { i, s ->
            val t = TextView(ctx).apply {
                text = s
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                setOnClickListener { select(i, true) }
            }
            items += t
            addView(t, LayoutParams(0, Neu.dpi(ctx, 62), 1f))
        }
        select(selected, false)
    }

    fun select(i: Int, notify: Boolean) {
        selected = i
        items.forEachIndexed { k, t ->
            if (k == i) {
                Neu.style(t, NeuDrawable.ACCENT, 22f)
                t.setTextColor(Color.WHITE); t.typeface = Typeface.DEFAULT_BOLD
            } else {
                t.background = null; t.setPadding(0, 0, 0, 0)
                t.setTextColor(Neu.TEXT2); t.typeface = Typeface.DEFAULT
            }
        }
        if (notify) onSelect(i)
    }
}

/** Big soft-UI ring showing a percentage (home page). */
class NeuRing(ctx: Context, private val caption: String) : View(ctx) {
    var percent = 0
        set(v) { field = v.coerceIn(0, 100); invalidate() }
    private val d = resources.displayMetrics.density

    init { setLayerType(LAYER_TYPE_SOFTWARE, null) }

    override fun onMeasure(w: Int, h: Int) {
        val s = (190 * d).toInt(); setMeasuredDimension(MeasureSpec.getSize(w), s)
    }

    override fun onDraw(c: Canvas) {
        val cx = width / 2f; val cy = height / 2f
        val R = height / 2f - 14 * d
        c.drawCircle(cx, cy, R, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Neu.BG; setShadowLayer(10 * d, 5 * d, 5 * d, Neu.SHADOW) })
        c.drawCircle(cx, cy, R, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Neu.BG; setShadowLayer(10 * d, -5 * d, -5 * d, Color.WHITE) })
        val sw = 12 * d
        val rr = R - 16 * d
        val box = RectF(cx - rr, cy - rr, cx + rr, cy + rr)
        c.drawArc(box, 0f, 360f, false, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = sw; color = Color.rgb(222, 228, 235)
        })
        val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = sw; strokeCap = Paint.Cap.ROUND
            shader = SweepGradient(cx, cy, intArrayOf(Neu.TEAL_LIGHT, Neu.TEAL, Neu.TEAL_LIGHT), null).also {
                val mtx = android.graphics.Matrix(); mtx.setRotate(-90f, cx, cy); it.setLocalMatrix(mtx)
            }
        }
        if (percent > 0) c.drawArc(box, -90f, 3.6f * percent, false, arc)
        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Neu.TEXT; textAlign = Paint.Align.CENTER; textSize = rr * 0.5f; typeface = Typeface.DEFAULT_BOLD
        }
        c.drawText("$percent%", cx, cy + tp.textSize * 0.25f, tp)
        tp.textSize = 13 * d; tp.typeface = Typeface.DEFAULT; tp.color = Neu.TEXT2
        c.drawText(caption, cx, cy + rr * 0.45f, tp)
    }
}
