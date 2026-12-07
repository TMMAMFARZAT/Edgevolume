package com.tamam.edgevolume

import android.app.Activity
import android.graphics.Color
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.Locale

/** "Styles" page: a tab for button styles and a tab for volume indicator styles, shown as preview cards. */
class StylesActivity : Activity() {

    private lateinit var prefs: Prefs
    private lateinit var content: LinearLayout
    private lateinit var tabButtons: TextView
    private lateinit var tabIndicators: TextView
    private var showIndicators = false
    private val ar get() = Locale.getDefault().language == "ar"

    private val bgColor = Color.rgb(244, 245, 250)
    private val cardColor = Color.argb(200, 233, 234, 242)
    private val textDark = Color.rgb(30, 30, 40)

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        actionBar?.hide()
        window.statusBarColor = bgColor
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bgColor)
            setPadding(dp(16), dp(20), dp(16), 0)
        }

        // Title
        page.addView(TextView(this).apply {
            text = getString(R.string.styles_title)
            setTextColor(textDark)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(4), 0, dp(4), dp(16))
        })

        // Segmented tabs
        val seg = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = rounded(Color.argb(160, 228, 229, 238), dp(22).toFloat())
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }
        tabButtons = tab(getString(R.string.tab_buttons)) { showIndicators = false; render() }
        tabIndicators = tab(getString(R.string.tab_indicators)) { showIndicators = true; render() }
        seg.addView(tabButtons); seg.addView(tabIndicators)
        page.addView(seg, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52)))

        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(8), 0, dp(32))
        }
        val scroll = ScrollView(this).apply { addView(content) }
        page.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        setContentView(page)
        render()
    }

    private fun rounded(color: Int, radius: Float, strokeColor: Int = 0, strokeW: Int = 0) = GradientDrawable().apply {
        setColor(color); cornerRadius = radius
        if (strokeW > 0) setStroke(strokeW, strokeColor)
    }

    private fun tab(label: String, onClick: () -> Unit) = TextView(this).apply {
        text = label
        gravity = Gravity.CENTER
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
        setOnClickListener { onClick() }
    }

    private fun render() {
        for ((t, active) in listOf(tabButtons to !showIndicators, tabIndicators to showIndicators)) {
            t.background = if (active) rounded(Color.WHITE, dp(18).toFloat()) else null
            t.setTextColor(if (active) textDark else Color.GRAY)
            t.typeface = if (active) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            t.elevation = if (active) dp(2).toFloat() else 0f
        }
        content.removeAllViews()
        if (showIndicators) renderIndicators() else renderButtons()
    }

    // ------------------------------------------------------------ buttons tab

    private fun renderButtons() {
        val accent = prefs.accent()
        val selected = prefs.buttonStyle
        fun build(items: List<StyleItem>) = items.map { item ->
            val preview = PreviewView(this, 70, 130) { c, w, h, d ->
                when {
                    item.key in Styles.TOUCH_STYLES -> {
                        val sw = if (item.key == "line") 14 * d else 22 * d
                        ButtonPainter.drawStrip(c, item.key, RectF((w - sw) / 2, h * 0.12f, (w + sw) / 2, h * 0.88f), accent, d)
                    }
                    else -> {
                        val bw = 46 * d; val bh = 46 * d; val gap = 10 * d
                        val left = (w - bw) / 2; val top = (h - bh * 2 - gap) / 2
                        if (item.key == "capsule") ButtonPainter.drawCapsuleBody(c, RectF(left - 4 * d, top - 4 * d, left + bw + 4 * d, top + bh * 2 + gap + 4 * d), accent, d)
                        ButtonPainter.drawFace(c, item.key, RectF(left, top, left + bw, top + bh), true, accent, d)
                        ButtonPainter.drawFace(c, item.key, RectF(left, top + bh + gap, left + bw, top + bh * 2 + gap), false, accent, d)
                    }
                }
            }
            card(item, preview, item.key == selected, dp(150)) {
                prefs.buttonStyle = item.key
                refreshOverlay()
                render()
            }
        }
        sectionHeader(getString(R.string.sec_touch), getString(R.string.sec_touch_sub))
        addGrid(build(Styles.BUTTONS.filter { it.key in Styles.TOUCH_STYLES }), 3)
        sectionHeader(getString(R.string.sec_buttons), getString(R.string.sec_buttons_sub))
        addGrid(build(Styles.BUTTONS.filter { it.key !in Styles.TOUCH_STYLES }), 3)
    }

    // ------------------------------------------------------------ indicators tab

    private fun renderIndicators() {
        val accent = prefs.accent()
        val selected = prefs.indicatorStyle
        for (g in 0..3) {
            sectionHeader(if (ar) Styles.GROUP_TITLES_AR[g] else Styles.GROUP_TITLES_EN[g],
                if (ar) Styles.GROUP_SUB_AR[g] else Styles.GROUP_SUB_EN[g])
            val cards = Styles.INDICATORS.filter { it.group == g }.map { item ->
                val (w, h) = Styles.indicatorSizeDp(item.key)
                val preview = PreviewView(this, w, h) { c, nw, nh, d ->
                    IndicatorPainter.draw(c, item.key, nw, nh, 60, accent, d)
                }
                card(item, preview, item.key == selected, dp(110)) {
                    prefs.indicatorStyle = item.key
                    prefs.showCircle = true
                    refreshOverlay()
                    render()
                }
            }
            addGrid(cards, 4)
        }
    }

    private fun sectionHeader(title: String, sub: String) {
        content.addView(TextView(this).apply {
            text = title
            setTextColor(textDark)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(4), dp(24), dp(4), 0)
        })
        content.addView(TextView(this).apply {
            text = sub
            setTextColor(Color.GRAY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(dp(4), dp(2), dp(4), dp(4))
        })
    }

    // ------------------------------------------------------------ cards

    private fun card(item: StyleItem, preview: View, selected: Boolean, height: Int, onClick: () -> Unit): View {
        val accent = prefs.accent()
        val box = FrameLayout(this).apply {
            background = if (selected)
                rounded(Color.argb(40, Color.red(accent), Color.green(accent), Color.blue(accent)), dp(22).toFloat(), accent, dp(3))
            else rounded(cardColor, dp(22).toFloat())
            setPadding(dp(6), dp(6), dp(6), dp(6))
            addView(preview, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            setOnClickListener { onClick() }
        }
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(5), dp(8), dp(5), dp(4))
            addView(box, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, height))
            addView(TextView(context).apply {
                text = item.name
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                setTextColor(if (selected) accent else Color.rgb(70, 70, 80))
                if (selected) typeface = Typeface.DEFAULT_BOLD
                setPadding(0, dp(6), 0, 0)
                maxLines = 2
            })
        }
    }

    private fun addGrid(cards: List<View>, cols: Int) {
        cards.chunked(cols).forEach { rowItems ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            rowItems.forEach { row.addView(it, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)) }
            repeat(cols - rowItems.size) { row.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f)) }
            content.addView(row)
        }
    }

    private fun refreshOverlay() {
        if (prefs.enabled && Settings.canDrawOverlays(this)) OverlayService.start(this)
    }
}
