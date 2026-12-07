package com.tamam.edgevolume

import android.app.Activity
import android.graphics.Color
import android.graphics.RectF
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import java.util.Locale

/** "Styles" page content: tab for button styles (touch + buttons) and tab for volume indicators. */
class StylesPage(private val act: Activity, private val prefs: Prefs, private val onChanged: () -> Unit) {

    private val content = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL }
    private var showIndicators = false
    private val ar get() = Locale.getDefault().language == "ar"
    private fun dp(v: Int) = Neu.dpi(act, v)

    fun build(): View {
        val page = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL }
        page.addView(NeuSegmented(act, listOf(act.getString(R.string.tab_buttons), act.getString(R.string.tab_indicators)),
            if (showIndicators) 1 else 0) { showIndicators = it == 1; render() })
        page.addView(content)
        render()
        return page
    }

    private fun render() {
        content.removeAllViews()
        if (showIndicators) renderIndicators() else renderButtons()
    }

    private fun renderButtons() {
        val accent = prefs.accent()
        val selected = prefs.buttonStyle
        fun build(items: List<StyleItem>) = items.map { item ->
            val preview = PreviewView(act, 70, 130) { c, w, h, d ->
                if (item.key in Styles.TOUCH_STYLES) {
                    val sw = if (item.key == "line") 14 * d else 22 * d
                    ButtonPainter.drawStrip(c, item.key, RectF((w - sw) / 2, h * 0.12f, (w + sw) / 2, h * 0.88f), accent, d)
                } else {
                    val bw = 46 * d; val bh = 46 * d; val gap = 10 * d
                    val left = (w - bw) / 2; val top = (h - bh * 2 - gap) / 2
                    if (item.key == "capsule") ButtonPainter.drawCapsuleBody(c, RectF(left - 4 * d, top - 4 * d, left + bw + 4 * d, top + bh * 2 + gap + 4 * d), accent, d)
                    ButtonPainter.drawFace(c, item.key, RectF(left, top, left + bw, top + bh), true, accent, d)
                    ButtonPainter.drawFace(c, item.key, RectF(left, top + bh + gap, left + bw, top + bh * 2 + gap), false, accent, d)
                }
            }
            card(item, preview, item.key == selected, dp(160)) {
                prefs.buttonStyle = item.key
                onChanged(); render()
            }
        }
        header(act.getString(R.string.sec_touch), act.getString(R.string.sec_touch_sub))
        grid(build(Styles.BUTTONS.filter { it.key in Styles.TOUCH_STYLES }), 3)
        header(act.getString(R.string.sec_buttons), act.getString(R.string.sec_buttons_sub))
        grid(build(Styles.BUTTONS.filter { it.key !in Styles.TOUCH_STYLES }), 3)
    }

    private fun renderIndicators() {
        val accent = prefs.accent()
        val selected = prefs.indicatorStyle
        for (g in 0..3) {
            header(if (ar) Styles.GROUP_TITLES_AR[g] else Styles.GROUP_TITLES_EN[g],
                if (ar) Styles.GROUP_SUB_AR[g] else Styles.GROUP_SUB_EN[g])
            val cards = Styles.INDICATORS.filter { it.group == g }.map { item ->
                val (w, h) = Styles.indicatorSizeDp(item.key)
                val preview = PreviewView(act, w, h) { c, nw, nh, d -> IndicatorPainter.draw(c, item.key, nw, nh, 60, accent, d) }
                card(item, preview, item.key == selected, dp(118)) {
                    prefs.indicatorStyle = item.key
                    prefs.showCircle = true
                    onChanged(); render()
                }
            }
            grid(cards, 3)
        }
    }

    private fun header(title: String, sub: String) {
        content.addView(Neu.text(act, title, 18f, bold = true).apply { setPadding(dp(6), dp(22), dp(6), 0) })
        content.addView(Neu.text(act, sub, 12f, Neu.TEXT2).apply { setPadding(dp(6), dp(2), dp(6), dp(2)) })
    }

    private fun card(item: StyleItem, preview: View, selected: Boolean, height: Int, onClick: () -> Unit): View {
        val box = FrameLayout(act).apply {
            Neu.style(this, if (selected) NeuDrawable.INSET else NeuDrawable.RAISED, 20f, dp(2))
            addView(preview, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            setOnClickListener { onClick() }
        }
        val label = Neu.text(act, (if (selected) "✓ " else "") + item.name, 12f, if (selected) Neu.TEAL else Neu.TEXT, selected).apply {
            gravity = Gravity.CENTER; maxLines = 2
        }
        return LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL
            addView(box, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, height))
            addView(label, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            setPadding(0, dp(4), 0, dp(6))
        }
    }

    private fun grid(cards: List<View>, cols: Int) {
        cards.chunked(cols).forEach { rowItems ->
            val row = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL }
            rowItems.forEach { row.addView(it, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)) }
            repeat(cols - rowItems.size) { row.addView(View(act), LinearLayout.LayoutParams(0, 1, 1f)) }
            content.addView(row)
        }
    }
}
