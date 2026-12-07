package com.tamam.edgevolume

import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** A selectable style: key stored in prefs + Arabic/English names. */
class StyleItem(val key: String, private val ar: String, private val en: String, val group: Int = 0) {
    val name: String get() = if (Locale.getDefault().language == "ar") ar else en
}

object Styles {
    /** Button styles. "strip" and "line" are touch (swipe) styles, the rest are +/− buttons. */
    val BUTTONS = listOf(
        StyleItem("strip", "شريط قياسي", "Standard strip"),
        StyleItem("line", "بسيط وأنيق", "Simple line"),
        StyleItem("neu", "ناعم (نيومورفيزم)", "Soft UI (neumorphism)"),
        StyleItem("circles", "عقد دائرية", "Round knobs"),
        StyleItem("modern", "جزر عصرية", "Modern islands"),
        StyleItem("bevel", "مشطوف ثلاثي الأبعاد", "3D bevel"),
        StyleItem("neon", "نيون مقسوم", "Split neon"),
        StyleItem("glass", "كبسولات زجاجية", "Glass capsules"),
        StyleItem("ghost", "أزرار شبحية", "Ghost buttons"),
        StyleItem("capsule", "كبسولة التحكم", "Control capsule"),
        StyleItem("classic", "كلاسيكي ملتصق بالحافة", "Classic edge")
    )
    val TOUCH_STYLES = setOf("strip", "line")

    val GROUP_TITLES_AR = arrayOf("الحزم الكلاسيكية", "المراكز الدائرية", "تقدم القوس", "مختبرات الابتكار")
    val GROUP_TITLES_EN = arrayOf("Classic packs", "Circular centres", "Arc progress", "Innovation lab")
    val GROUP_SUB_AR = arrayOf(
        "تصميمات مستوحاة من أنظمة التشغيل الشهيرة", "مؤشرات دائرية حديثة لمستوى الصوت",
        "واجهات قوسية انسيابية وديناميكية", "مفاهيم صوتية تجريبية وفريدة من نوعها"
    )
    val GROUP_SUB_EN = arrayOf(
        "Designs inspired by popular systems", "Modern circular level indicators",
        "Smooth, dynamic arc gauges", "Experimental, one-of-a-kind concepts"
    )

    val INDICATORS = listOf(
        StyleItem("h_classic", "أفقي كلاسيكي", "Classic horizontal", 0),
        StyleItem("v_capsule", "كبسولة رأسية", "Vertical capsule", 0),
        StyleItem("ios", "نمط iOS الرأسي", "iOS vertical", 0),
        StyleItem("neon_v", "نيون رأسي", "Vertical neon", 0),
        StyleItem("miui", "نمط MIUI الأنيق", "Elegant MIUI", 0),
        StyleItem("samsung", "نمط Samsung", "Samsung style", 0),
        StyleItem("material", "ماتيريال ون", "Material One", 0),
        StyleItem("simple_v", "بسيط (كبسولة)", "Simple (capsule)", 0),

        StyleItem("c_neu", "دائري ناعم (نيومورفيزم)", "Soft UI circle", 1),
        StyleItem("c_classic", "دائري كلاسيكي", "Classic circle", 1),
        StyleItem("c_neon", "دائري نيون", "Neon circle", 1),
        StyleItem("c_simple", "دائري بسيط", "Simple circle", 1),
        StyleItem("c_gradient", "دائري متدرج", "Gradient circle", 1),
        StyleItem("c_dot", "نقطة دائرية", "Circle dot", 1),
        StyleItem("c_ring", "حلقة دائرية", "Thick ring", 1),
        StyleItem("c_glass", "زجاجي دائري", "Glass circle", 1),
        StyleItem("c_pulse", "نبض دائري", "Circle pulse", 1),

        StyleItem("a_basic", "قوس أساسي", "Basic arc", 2),
        StyleItem("a_neon", "قوس نيون", "Neon arc", 2),
        StyleItem("a_modern", "قوس عصري", "Modern arc", 2),

        StyleItem("liquid", "السائل المتدفق", "Flowing liquid", 3),
        StyleItem("bars", "التوسع البسيط", "Simple expand", 3),
        StyleItem("retro", "بكسل ريترو", "Retro pixels", 3),
        StyleItem("needle", "القرص التناظري", "Analog dial", 3),
        StyleItem("dots", "تدفق الطاقة", "Energy dots", 3),
        StyleItem("neon_pulse", "نبض النيون", "Neon pulse", 3),
        StyleItem("orbit", "المركز المداري", "Orbit", 3),
        StyleItem("waves", "الموجة المتموجة", "Ripple waves", 3)
    )

    /** Overlay window size in dp for each indicator style (width, height). */
    fun indicatorSizeDp(key: String): Pair<Int, Int> = when (key) {
        "h_classic" -> 240 to 64
        "v_capsule", "ios", "neon_v", "miui", "samsung", "material", "simple_v" -> 84 to 220
        "retro" -> 220 to 80
        "bars" -> 190 to 130
        "a_basic", "a_neon", "a_modern", "needle" -> 170 to 160
        else -> 160 to 160
    }

    fun isVertical(key: String) = indicatorSizeDp(key).second > indicatorSizeDp(key).first * 2
}

private const val NEON = 0xFF00E5FF.toInt()
private const val RETRO = 0xFF39FF14.toInt()

private fun withAlpha(c: Int, a: Int) = Color.argb(a.coerceIn(0, 255), Color.red(c), Color.green(c), Color.blue(c))

private fun fill(c: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = c; style = Paint.Style.FILL }
private fun stroke(c: Int, w: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = c; style = Paint.Style.STROKE; strokeWidth = w; strokeCap = Paint.Cap.ROUND
}

/** Draws the volume indicators (used by the overlay and by the previews in the styles page). */
object IndicatorPainter {

    fun draw(c: Canvas, key: String, w: Float, h: Float, pct: Int, accent: Int, d: Float) {
        val p = pct.coerceIn(0, 100) / 100f
        when (key) {
            "h_classic" -> hClassic(c, w, h, p, accent, d)
            "v_capsule" -> vCapsule(c, w, h, p, accent, d)
            "ios" -> ios(c, w, h, p, accent, d)
            "neon_v" -> neonV(c, w, h, p, accent, d)
            "miui" -> miui(c, w, h, p, accent, d)
            "samsung" -> samsung(c, w, h, p, accent, d)
            "material" -> material(c, w, h, p, accent, d)
            "simple_v" -> simpleV(c, w, h, p, accent, d)
            "c_neon" -> ring(c, w, h, p, NEON, d, thick = 7f, glow = true, track = withAlpha(NEON, 50), bg = withAlpha(Color.BLACK, 150), text = NEON)
            "c_simple" -> ring(c, w, h, p, accent, d, thick = 3f, track = Color.rgb(200, 200, 200), bg = withAlpha(Color.WHITE, 170))
            "c_gradient" -> ring(c, w, h, p, accent, d, thick = 12f, gradient = true, track = withAlpha(accent, 30))
            "c_dot" -> circleDot(c, w, h, p, accent, d)
            "c_ring" -> ring(c, w, h, p, accent, d, thick = 20f, track = withAlpha(accent, 50), showText = true)
            "c_glass" -> ring(c, w, h, p, accent, d, thick = 10f, track = withAlpha(Color.WHITE, 200), bg = withAlpha(Color.WHITE, 110), glassBorder = true)
            "c_pulse" -> pulse(c, w, h, p, accent, d)
            "c_neu" -> neuCircle(c, w, h, p, accent, d)
            "a_basic" -> arc(c, w, h, p, accent, d, 10f, Color.rgb(215, 215, 222), false)
            "a_neon" -> arc(c, w, h, p, NEON, d, 10f, withAlpha(NEON, 60), true)
            "a_modern" -> arc(c, w, h, p, accent, d, 20f, withAlpha(accent, 55), false)
            "liquid" -> liquid(c, w, h, p, accent, d)
            "bars" -> bars(c, w, h, p, accent, d)
            "retro" -> retro(c, w, h, p, d)
            "needle" -> needle(c, w, h, p, accent, d)
            "dots" -> dots(c, w, h, p, accent, d)
            "neon_pulse" -> neonPulse(c, w, h, p, d)
            "orbit" -> orbit(c, w, h, p, accent, d)
            "waves" -> waves(c, w, h, p, accent, d)
            else -> ring(c, w, h, p, accent, d, thick = 12f, track = Color.rgb(224, 224, 224), bg = withAlpha(Color.WHITE, 235))
        }
    }

    // ---- helpers
    private fun pctText(c: Canvas, cx: Float, cy: Float, size: Float, p: Float, color: Int = Color.rgb(60, 60, 70)) {
        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color; textAlign = Paint.Align.CENTER; textSize = size; isFakeBoldText = true
        }
        c.drawText("${(p * 100).roundToInt()}%", cx, cy - (tp.descent() + tp.ascent()) / 2, tp)
    }

    private fun glassPanel(c: Canvas, r: RectF, radius: Float, d: Float, color: Int = withAlpha(Color.WHITE, 225)) {
        val sh = fill(color).apply { setShadowLayer(8 * d, 0f, 2 * d, withAlpha(Color.BLACK, 55)) }
        c.drawRoundRect(r, radius, radius, sh)
    }

    private fun speaker(c: Canvas, cx: Float, cy: Float, s: Float, color: Int) {
        val pt = fill(color)
        val path = Path().apply {
            moveTo(cx - s, cy - s * 0.35f); lineTo(cx - s * 0.45f, cy - s * 0.35f); lineTo(cx + s * 0.15f, cy - s * 0.9f)
            lineTo(cx + s * 0.15f, cy + s * 0.9f); lineTo(cx - s * 0.45f, cy + s * 0.35f); lineTo(cx - s, cy + s * 0.35f); close()
        }
        c.drawPath(path, pt)
        c.drawArc(RectF(cx - s * 0.2f, cy - s * 0.6f, cx + s * 0.8f, cy + s * 0.6f), -50f, 100f, false, stroke(color, s * 0.18f))
    }

    // ---- classic packs
    private fun hClassic(c: Canvas, w: Float, h: Float, p: Float, a: Int, d: Float) {
        val pad = 6 * d
        val r = RectF(pad, pad, w - pad, h - pad)
        glassPanel(c, r, r.height() / 2, d, withAlpha(Color.rgb(28, 28, 34), 230))
        val y = h / 2
        val x0 = r.left + r.height() * 0.6f
        val x1 = r.right - r.height() * 1.1f
        c.drawLine(x0, y, x1, y, stroke(withAlpha(Color.WHITE, 70), 5 * d))
        c.drawLine(x0, y, x0 + (x1 - x0) * p, y, stroke(a, 5 * d))
        speaker(c, r.right - r.height() * 0.55f, y, r.height() * 0.2f, Color.WHITE)
    }

    private fun capsuleRect(w: Float, h: Float, frac: Float, d: Float): RectF {
        val cw = w * frac
        return RectF((w - cw) / 2, 8 * d, (w + cw) / 2, h - 8 * d)
    }

    private fun vCapsule(c: Canvas, w: Float, h: Float, p: Float, a: Int, d: Float) {
        val r = capsuleRect(w, h, 0.62f, d)
        glassPanel(c, r, r.width() / 2, d)
        val x = r.centerX()
        val top = r.top + r.width() * 0.9f
        val bot = r.bottom - r.width() * 0.9f
        c.drawLine(x, top, x, bot, stroke(Color.rgb(220, 220, 228), 5 * d))
        c.drawLine(x, bot, x, bot - (bot - top) * p, stroke(a, 5 * d))
        speaker(c, x, r.top + r.width() * 0.45f, r.width() * 0.14f, Color.GRAY)
        speaker(c, x, r.bottom - r.width() * 0.45f, r.width() * 0.1f, Color.GRAY)
    }

    private fun clippedFill(c: Canvas, r: RectF, radius: Float, p: Float, color: Int) {
        val path = Path().apply { addRoundRect(r, radius, radius, Path.Direction.CW) }
        c.save(); c.clipPath(path)
        c.drawRect(r.left, r.bottom - r.height() * p, r.right, r.bottom, fill(color))
        c.restore()
    }

    private fun ios(c: Canvas, w: Float, h: Float, p: Float, a: Int, d: Float) {
        val r = capsuleRect(w, h, 0.62f, d)
        glassPanel(c, r, r.width() / 2, d)
        clippedFill(c, r, r.width() / 2, p, a)
    }

    private fun neonV(c: Canvas, w: Float, h: Float, p: Float, a: Int, d: Float) {
        val r = capsuleRect(w, h, 0.5f, d)
        glassPanel(c, r, r.width() / 2, d, withAlpha(Color.WHITE, 200))
        c.drawRoundRect(r, r.width() / 2, r.width() / 2, stroke(a, 3 * d))
        val x = r.centerX(); val top = r.top + r.width() * 0.5f; val bot = r.bottom - r.width() * 0.5f
        c.drawLine(x, bot, x, bot - (bot - top) * p, stroke(a, 4 * d))
    }

    private fun miui(c: Canvas, w: Float, h: Float, p: Float, a: Int, d: Float) {
        val r = capsuleRect(w, h, 0.7f, d)
        glassPanel(c, r, 22 * d, d, withAlpha(Color.rgb(240, 240, 250), 230))
        clippedFill(c, r, 22 * d, p, a)
    }

    private fun samsung(c: Canvas, w: Float, h: Float, p: Float, a: Int, d: Float) {
        val r = capsuleRect(w, h, 0.72f, d)
        glassPanel(c, r, r.width() * 0.4f, d, withAlpha(Color.rgb(235, 235, 245), 235))
        clippedFill(c, r, r.width() * 0.4f, p, a)
        speaker(c, r.centerX(), r.bottom - r.width() * 0.45f, r.width() * 0.16f, Color.WHITE)
    }

    private fun material(c: Canvas, w: Float, h: Float, p: Float, a: Int, d: Float) {
        val r = capsuleRect(w, h, 0.62f, d)
        glassPanel(c, r, r.width() / 2, d, withAlpha(Color.rgb(236, 233, 250), 235))
        val inner = RectF(r.left, r.bottom - (r.width() + (r.height() - r.width()) * p), r.right, r.bottom)
        c.drawRoundRect(inner, r.width() / 2, r.width() / 2, fill(a))
        c.drawCircle(r.centerX(), r.bottom - r.width() / 2, r.width() * 0.14f, fill(Color.WHITE))
    }

    private fun simpleV(c: Canvas, w: Float, h: Float, p: Float, a: Int, d: Float) {
        val x = w / 2; val top = 18 * d; val bot = h - 18 * d
        c.drawLine(x, top, x, bot, stroke(withAlpha(Color.GRAY, 120), 4 * d))
        val y = bot - (bot - top) * p
        c.drawLine(x, bot, x, y, stroke(a, 4 * d))
        c.drawCircle(x, y, 8 * d, fill(a).apply { setShadowLayer(4 * d, 0f, 1 * d, withAlpha(Color.BLACK, 70)) })
    }

    // ---- circles
    private fun ring(
        c: Canvas, w: Float, h: Float, p: Float, a: Int, d: Float,
        thick: Float, track: Int, bg: Int = 0, glow: Boolean = false, gradient: Boolean = false,
        glassBorder: Boolean = false, text: Int = Color.rgb(60, 60, 70), showText: Boolean = true
    ) {
        val cx = w / 2; val cy = h / 2
        val radius = min(w, h) / 2 - 8 * d
        if (bg != 0) c.drawCircle(cx, cy, radius, fill(bg).apply { setShadowLayer(8 * d, 0f, 2 * d, withAlpha(Color.BLACK, 50)) })
        if (glassBorder) c.drawCircle(cx, cy, radius, stroke(withAlpha(Color.WHITE, 230), 2 * d))
        val sw = thick * d
        val rr = radius - sw / 2 - (if (bg != 0) 6 * d else 0f)
        val box = RectF(cx - rr, cy - rr, cx + rr, cy + rr)
        c.drawArc(box, 0f, 360f, false, stroke(track, sw))
        val arcPaint = stroke(a, sw)
        if (glow) arcPaint.maskFilter = BlurMaskFilter(4 * d, BlurMaskFilter.Blur.SOLID)
        if (gradient) {
            arcPaint.shader = SweepGradient(cx, cy, intArrayOf(withAlpha(a, 40), a, a), floatArrayOf(0f, 0.85f, 1f)).also {
                val m = android.graphics.Matrix(); m.setRotate(-90f, cx, cy); it.setLocalMatrix(m)
            }
        }
        if (p > 0) c.drawArc(box, -90f, 360f * p, false, arcPaint)
        if (showText) pctText(c, cx, cy, rr * 0.5f, p, text)
    }

    private fun neuCircle(c: Canvas, w: Float, h: Float, p: Float, a: Int, d: Float) {
        val bg = Color.rgb(236, 240, 243)
        val cx = w / 2; val cy = h / 2; val r = min(w, h) / 2 - 14 * d
        c.drawCircle(cx, cy, r, fill(bg).apply { setShadowLayer(9 * d, 5 * d, 5 * d, Color.argb(150, 163, 177, 198)) })
        c.drawCircle(cx, cy, r, fill(bg).apply { setShadowLayer(9 * d, -5 * d, -5 * d, Color.WHITE) })
        val sw = 10 * d
        val rr = r - 12 * d
        val box = RectF(cx - rr, cy - rr, cx + rr, cy + rr)
        c.drawArc(box, 0f, 360f, false, stroke(Color.rgb(222, 228, 235), sw))
        val light = Color.rgb(
            (Color.red(a) + 255) / 2, (Color.green(a) + 255) / 2, (Color.blue(a) + 255) / 2)
        val ap = stroke(a, sw)
        ap.shader = SweepGradient(cx, cy, intArrayOf(light, a, light), null).also {
            val m = android.graphics.Matrix(); m.setRotate(-90f, cx, cy); it.setLocalMatrix(m)
        }
        if (p > 0) c.drawArc(box, -90f, 360f * p, false, ap)
        pctText(c, cx, cy, rr * 0.55f, p, Color.rgb(43, 47, 54))
    }

    private fun circleDot(c: Canvas, w: Float, h: Float, p: Float, a: Int, d: Float) {
        val cx = w / 2; val cy = h / 2; val r = min(w, h) / 2 - 10 * d
        c.drawCircle(cx, cy, r, fill(withAlpha(Color.WHITE, 200)))
        c.drawCircle(cx, cy, r, stroke(withAlpha(a, 70), 3 * d))
        val box = RectF(cx - r, cy - r, cx + r, cy + r)
        if (p > 0) c.drawArc(box, -90f, 360f * p, false, stroke(a, 3 * d))
        c.drawCircle(cx, cy, 5 * d + r * 0.35f * p, fill(a))
    }

    private fun pulse(c: Canvas, w: Float, h: Float, p: Float, a: Int, d: Float) {
        val cx = w / 2; val cy = h / 2; val r = min(w, h) / 2 - 8 * d
        c.drawCircle(cx, cy, r, fill(withAlpha(a, 40)))
        c.drawCircle(cx, cy, r * 0.8f, stroke(withAlpha(a, 90), 2 * d))
        c.drawCircle(cx, cy, r * (0.2f + 0.55f * p), fill(withAlpha(a, 200)))
        pctText(c, cx, cy, r * 0.28f, p, Color.WHITE)
    }

    // ---- arcs (270° gauge)
    private fun arc(c: Canvas, w: Float, h: Float, p: Float, a: Int, d: Float, thick: Float, track: Int, glow: Boolean) {
        val cx = w / 2; val cy = h / 2 + 6 * d
        val sw = thick * d
        val r = min(w, h) / 2 - sw
        val box = RectF(cx - r, cy - r, cx + r, cy + r)
        c.drawCircle(cx, cy, r + sw, fill(withAlpha(Color.WHITE, 120)))
        c.drawArc(box, 135f, 270f, false, stroke(track, sw))
        val ap = stroke(a, sw)
        if (glow) ap.maskFilter = BlurMaskFilter(4 * d, BlurMaskFilter.Blur.SOLID)
        if (p > 0) c.drawArc(box, 135f, 270f * p, false, ap)
        pctText(c, cx, cy, r * 0.45f, p, if (glow) NEON else Color.rgb(60, 60, 70))
    }

    // ---- lab
    private fun liquid(c: Canvas, w: Float, h: Float, p: Float, a: Int, d: Float) {
        val s = min(w, h) - 20 * d
        val r = RectF((w - s) / 2, (h - s) / 2, (w + s) / 2, (h + s) / 2)
        val rad = s * 0.28f
        glassPanel(c, r, rad, d, withAlpha(a, 60))
        val path = Path().apply { addRoundRect(r, rad, rad, Path.Direction.CW) }
        c.save(); c.clipPath(path)
        val level = r.bottom - r.height() * p
        val wave = Path().apply {
            moveTo(r.left, r.bottom); lineTo(r.left, level)
            var x = r.left
            while (x <= r.right) {
                lineTo(x, level + sin((x - r.left) / r.width() * 2 * PI).toFloat() * 5 * d); x += 4 * d
            }
            lineTo(r.right, r.bottom); close()
        }
        c.drawPath(wave, fill(a))
        c.restore()
        pctText(c, r.centerX(), r.centerY(), s * 0.22f, p, Color.WHITE)
    }

    private fun bars(c: Canvas, w: Float, h: Float, p: Float, a: Int, d: Float) {
        val r = RectF(6 * d, 6 * d, w - 6 * d, h - 6 * d)
        glassPanel(c, r, 24 * d, d, withAlpha(Color.WHITE, 200))
        val cx = w / 2; val maxW = r.width() - 40 * d
        val ys = floatArrayOf(h / 2 - 22 * d, h / 2, h / 2 + 22 * d)
        val f = floatArrayOf(0.7f, 1f, 0.7f)
        for (i in 0..2) {
            val half = (maxW * (0.08f + 0.92f * p) * f[i]) / 2
            c.drawLine(cx - half, ys[i], cx + half, ys[i], stroke(withAlpha(a, if (i == 1) 255 else 170), 10 * d))
        }
    }

    private fun retro(c: Canvas, w: Float, h: Float, p: Float, d: Float) {
        val r = RectF(6 * d, 6 * d, w - 6 * d, h - 6 * d)
        glassPanel(c, r, 10 * d, d, withAlpha(Color.BLACK, 215))
        val n = 10; val gap = 4 * d
        val cell = (r.width() - 24 * d - gap * (n - 1)) / n
        val on = (p * n).roundToInt()
        val y0 = r.centerY() - cell / 2
        for (i in 0 until n) {
            val x = r.left + 12 * d + i * (cell + gap)
            c.drawRect(x, y0, x + cell, y0 + cell, fill(if (i < on) RETRO else withAlpha(RETRO, 40)))
        }
    }

    private fun needle(c: Canvas, w: Float, h: Float, p: Float, a: Int, d: Float) {
        val cx = w / 2; val cy = h * 0.62f
        val r = min(w / 2, cy) - 12 * d
        c.drawCircle(cx, cy - 4 * d, r + 10 * d, fill(withAlpha(Color.WHITE, 215)))
        val box = RectF(cx - r, cy - r, cx + r, cy + r)
        c.drawArc(box, 180f, 180f, false, stroke(Color.rgb(205, 205, 212), 5 * d))
        for (i in 0..10) {
            val ang = PI + PI * i / 10
            val x1 = cx + cos(ang).toFloat() * (r - 10 * d); val y1 = cy + sin(ang).toFloat() * (r - 10 * d)
            val x2 = cx + cos(ang).toFloat() * (r - 3 * d); val y2 = cy + sin(ang).toFloat() * (r - 3 * d)
            c.drawLine(x1, y1, x2, y2, stroke(Color.GRAY, 2 * d))
        }
        val ang = PI + PI * p
        c.drawLine(cx, cy, cx + cos(ang).toFloat() * (r - 14 * d), cy + sin(ang).toFloat() * (r - 14 * d), stroke(Color.rgb(229, 57, 53), 4 * d))
        c.drawCircle(cx, cy, 6 * d, fill(Color.rgb(60, 60, 70)))
        pctText(c, cx, cy + 22 * d, 14 * d, p)
    }

    private fun dots(c: Canvas, w: Float, h: Float, p: Float, a: Int, d: Float) {
        val cx = w / 2; val cy = h / 2; val r = min(w, h) / 2 - 8 * d
        c.drawCircle(cx, cy, r, fill(withAlpha(Color.WHITE, 205)))
        val cols = 4; val rows = 3; val n = cols * rows
        val step = r * 0.42f
        val on = (p * n).roundToInt()
        var k = 0
        for (row in 0 until rows) for (col in 0 until cols) {
            val x = cx + (col - (cols - 1) / 2f) * step
            val y = cy + (row - (rows - 1) / 2f) * step
            c.drawCircle(x, y, 6 * d, fill(if (k < on) a else withAlpha(a, 45))); k++
        }
    }

    private fun neonPulse(c: Canvas, w: Float, h: Float, p: Float, d: Float) {
        val cx = w / 2; val cy = h / 2; val r = min(w, h) / 2 - 10 * d
        c.drawCircle(cx, cy, r, fill(withAlpha(Color.BLACK, 140)))
        c.drawCircle(cx, cy, r - 4 * d, stroke(NEON, 4 * d).apply { maskFilter = BlurMaskFilter(4 * d, BlurMaskFilter.Blur.SOLID) })
        c.drawCircle(cx, cy, 6 * d + (r - 20 * d) * p, fill(NEON).apply { maskFilter = BlurMaskFilter(6 * d, BlurMaskFilter.Blur.SOLID) })
    }

    private fun orbit(c: Canvas, w: Float, h: Float, p: Float, a: Int, d: Float) {
        val cx = w / 2; val cy = h / 2; val r = min(w, h) / 2 - 14 * d
        c.drawCircle(cx, cy, r + 8 * d, fill(withAlpha(Color.WHITE, 190)))
        c.drawCircle(cx, cy, r, stroke(Color.rgb(205, 205, 212), 2 * d))
        val ang = -PI / 2 + 2 * PI * p
        c.drawCircle(cx + cos(ang).toFloat() * r, cy + sin(ang).toFloat() * r, 7 * d, fill(a))
        c.drawCircle(cx, cy, r * 0.32f, fill(a))
        pctText(c, cx, cy, r * 0.24f, p, Color.WHITE)
    }

    private fun waves(c: Canvas, w: Float, h: Float, p: Float, a: Int, d: Float) {
        val cx = w / 2; val cy = h / 2; val r = min(w, h) / 2 - 8 * d
        c.drawCircle(cx, cy, r, fill(withAlpha(Color.WHITE, 170)))
        val n = 1 + (p * 4).roundToInt()
        for (i in 1..n) c.drawCircle(cx, cy, r * (0.22f + 0.17f * i), stroke(withAlpha(a, 255 - i * 40), 4 * d))
        c.drawCircle(cx, cy, r * 0.16f, fill(a))
    }
}

/** Draws the +/− buttons for each button style (overlay and previews). */
object ButtonPainter {

    fun glyph(c: Canvas, r: RectF, plus: Boolean, color: Int) {
        val s = min(r.width(), r.height())
        val len = s * 0.22f
        val pt = stroke(color, s * 0.09f)
        c.drawLine(r.centerX() - len, r.centerY(), r.centerX() + len, r.centerY(), pt)
        if (plus) c.drawLine(r.centerX(), r.centerY() - len, r.centerX(), r.centerY() + len, pt)
    }

    /** Draw one button face filling [r]. */
    fun drawFace(c: Canvas, key: String, r: RectF, plus: Boolean, a: Int, d: Float) {
        val s = min(r.width(), r.height())
        val shadow = { pt: Paint -> pt.setShadowLayer(4 * d, 0f, 1.5f * d, withAlpha(Color.BLACK, 70)); pt }
        when (key) {
            "neu" -> {
                val bg = Color.rgb(236, 240, 243)
                val q = RectF(r.centerX() - s / 2 + 6 * d, r.centerY() - s / 2 + 6 * d, r.centerX() + s / 2 - 6 * d, r.centerY() + s / 2 - 6 * d)
                val rad = s * 0.24f
                c.drawRoundRect(q, rad, rad, fill(bg).apply { setShadowLayer(5 * d, 3 * d, 3 * d, Color.argb(160, 150, 163, 184)) })
                c.drawRoundRect(q, rad, rad, fill(bg).apply { setShadowLayer(5 * d, -3 * d, -3 * d, Color.WHITE) })
                glyph(c, r, plus, a)
            }
            "circles" -> {
                c.drawCircle(r.centerX(), r.centerY(), s / 2 - 2 * d, shadow(fill(Color.WHITE)))
                glyph(c, r, plus, a)
            }
            "modern" -> {
                val q = RectF(r.centerX() - s / 2 + 2 * d, r.centerY() - s / 2 + 2 * d, r.centerX() + s / 2 - 2 * d, r.centerY() + s / 2 - 2 * d)
                c.drawRoundRect(q, s * 0.18f, s * 0.18f, shadow(fill(Color.WHITE)))
                glyph(c, r, plus, a)
            }
            "bevel" -> {
                val q = RectF(r.left + 2 * d, r.top + 2 * d, r.right - 2 * d, r.bottom - 2 * d)
                val pt = shadow(fill(Color.WHITE))
                pt.shader = LinearGradient(0f, q.top, 0f, q.bottom, Color.rgb(250, 250, 252), Color.rgb(190, 190, 198), Shader.TileMode.CLAMP)
                c.drawRoundRect(q, s * 0.16f, s * 0.16f, pt)
                glyph(c, r, plus, a)
            }
            "neon" -> {
                val q = RectF(r.left + 3 * d, r.top + 3 * d, r.right - 3 * d, r.bottom - 3 * d)
                val rad = min(q.width(), q.height()) / 2
                c.drawRoundRect(q, rad, rad, fill(withAlpha(a, 70)))
                c.drawRoundRect(q, rad, rad, stroke(a, 2.5f * d))
                glyph(c, r, plus, Color.WHITE)
            }
            "glass" -> {
                c.drawCircle(r.centerX(), r.centerY(), s / 2 - 2 * d, fill(withAlpha(Color.WHITE, 120)))
                c.drawCircle(r.centerX(), r.centerY(), s / 2 - 6 * d, fill(withAlpha(a, 150)))
                glyph(c, r, plus, Color.WHITE)
            }
            "ghost" -> {
                c.drawCircle(r.centerX(), r.centerY(), s / 2 - 3 * d, fill(withAlpha(Color.BLACK, 35)))
                c.drawCircle(r.centerX(), r.centerY(), s / 2 - 3 * d, shadow(stroke(withAlpha(Color.WHITE, 235), 2.5f * d)))
                glyph(c, r, plus, Color.WHITE)
            }
            "capsule" -> glyph(c, r, plus, a) // body drawn by drawCapsuleBody
            else -> { // classic
                val rad = min(r.width(), r.height()) / 2
                c.drawRoundRect(r, rad, rad, fill(withAlpha(Prefs.COLORS[0], 220)))
                glyph(c, r, plus, Color.WHITE)
            }
        }
    }

    /** Body of the "capsule" style around the whole button stack. */
    fun drawCapsuleBody(c: Canvas, r: RectF, a: Int, d: Float) {
        val q = RectF(r.left + 3 * d, r.top + 3 * d, r.right - 3 * d, r.bottom - 3 * d)
        val rad = q.width() / 2
        c.drawRoundRect(q, rad, rad, fill(Color.WHITE).apply { setShadowLayer(4 * d, 0f, 1.5f * d, withAlpha(Color.BLACK, 70)) })
        c.drawRoundRect(q, rad, rad, stroke(Color.rgb(120, 120, 128), 3 * d))
        c.drawLine(q.left + q.width() * 0.2f, q.centerY(), q.right - q.width() * 0.2f, q.centerY(), stroke(Color.rgb(120, 120, 128), 2 * d))
    }

    /** Touch strip visuals. */
    fun drawStrip(c: Canvas, key: String, r: RectF, a: Int, d: Float) {
        if (key == "line") {
            c.drawLine(r.centerX(), r.top + 4 * d, r.centerX(), r.bottom - 4 * d, stroke(a, 4 * d))
        } else {
            val q = RectF(r.left + 2 * d, r.top, r.right - 2 * d, r.bottom)
            val rad = q.width() / 2
            c.drawRoundRect(q, rad, rad, fill(a))
        }
    }
}
