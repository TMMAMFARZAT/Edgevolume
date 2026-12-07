package com.tamam.edgevolume

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView

/** Soft-UI settings app split into pages with a bottom navigation bar. */
class MainActivity : Activity() {

    private lateinit var prefs: Prefs
    private lateinit var pageHost: FrameLayout
    private lateinit var navBar: LinearLayout
    private var page = 0
    private val handler = Handler(Looper.getMainLooper())
    private var ring: NeuRing? = null
    private val ringTick = object : Runnable {
        override fun run() { updateRing(); handler.postDelayed(this, 700) }
    }

    private fun dp(v: Int) = Neu.dpi(this, v)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        window.statusBarColor = Neu.BG
        window.navigationBarColor = Neu.BG
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Neu.BG)
        }
        pageHost = FrameLayout(this)
        root.addView(pageHost, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        navBar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        Neu.style(navBar, NeuDrawable.RAISED, 26f, dp(2))
        root.addView(navBar, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            setMargins(dp(8), 0, dp(8), dp(6))
        })
        setContentView(root)

        page = savedInstanceState?.getInt("page") ?: 0
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
    }

    override fun onSaveInstanceState(out: Bundle) { super.onSaveInstanceState(out); out.putInt("page", page) }

    override fun onResume() {
        super.onResume()
        val granted = Settings.canDrawOverlays(this)
        if (!granted && prefs.enabled) prefs.enabled = false
        if (granted && prefs.enabled) OverlayService.start(this)
        showPage(page)
        handler.post(ringTick)
    }

    override fun onPause() { super.onPause(); handler.removeCallbacks(ringTick) }

    // ------------------------------------------------------------ navigation

    private val navItems = listOf(
        R.drawable.ic_nav_home to R.string.nav_home,
        R.drawable.ic_nav_appearance to R.string.nav_appearance,
        R.drawable.ic_nav_control to R.string.nav_control,
        R.drawable.ic_nav_styles to R.string.nav_styles
    )

    private fun buildNav() {
        navBar.removeAllViews()
        navItems.forEachIndexed { i, (icon, label) ->
            val active = i == page
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                if (active) Neu.style(this, NeuDrawable.INSET, 18f) else setPadding(0, dp(9), 0, dp(9))
                setOnClickListener { showPage(i) }
            }
            item.addView(ImageView(this).apply {
                setImageResource(icon)
                setColorFilter(if (active) Neu.TEAL else Neu.TEXT2, PorterDuff.Mode.SRC_IN)
            }, LinearLayout.LayoutParams(dp(24), dp(24)))
            item.addView(Neu.text(this, getString(label), 11f, if (active) Neu.TEAL else Neu.TEXT2, active).apply {
                gravity = Gravity.CENTER
            })
            navBar.addView(item, LinearLayout.LayoutParams(0, dp(70), 1f))
        }
    }

    private fun showPage(i: Int) {
        page = i
        buildNav()
        ring = null
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(18), dp(14), dp(18))
        }
        when (i) {
            0 -> buildHome(content)
            1 -> buildAppearance(content)
            2 -> buildControl(content)
            else -> {
                title(content, getString(R.string.styles_title), getString(R.string.styles_sub))
                content.addView(StylesPage(this, prefs) { refreshOverlay() }.build())
            }
        }
        footer(content)
        pageHost.removeAllViews()
        pageHost.addView(ScrollView(this).apply { isVerticalScrollBarEnabled = false; addView(content) })
    }

    // ------------------------------------------------------------ shared bits

    private fun title(parent: LinearLayout, t: String, sub: String) {
        parent.addView(Neu.text(this, t, 26f, bold = true).apply { setPadding(dp(6), 0, dp(6), 0) })
        parent.addView(Neu.text(this, sub, 13f, Neu.TEXT2).apply { setPadding(dp(6), dp(2), dp(6), dp(12)) })
    }

    private fun section(parent: LinearLayout, label: String): LinearLayout {
        parent.addView(Neu.text(this, label, 14f, Neu.TEXT2, true).apply { setPadding(dp(10), dp(16), dp(10), dp(4)) })
        val c = Neu.card(this)
        parent.addView(c, Neu.lp())
        return c
    }

    /** Row: title (+ optional subtitle) with a trailing control. */
    private fun row(card: LinearLayout, t: String, sub: String?, trailing: View) {
        val r = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(6), 0, dp(6))
        }
        val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        texts.addView(Neu.text(this, t, 16f, bold = true))
        if (sub != null) texts.addView(Neu.text(this, sub, 12f, Neu.TEXT2))
        r.addView(texts, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        r.addView(trailing)
        card.addView(r)
    }

    private fun sliderBlock(card: LinearLayout, fmt: Int, min: Int, max: Int, value: Int, enabled: Boolean = true, onChange: (Int) -> Unit) {
        val label = Neu.text(this, getString(fmt, value), 15f, bold = true).apply { setPadding(dp(4), dp(8), dp(4), 0) }
        card.addView(label)
        val s = NeuSlider(this, min, max, value, { v -> label.text = getString(fmt, v); onChange(v) }, { refreshOverlay() })
        s.enabledLook = enabled
        card.addView(s, Neu.lp())
    }

    private fun divider(card: LinearLayout) {
        card.addView(View(this).apply { setBackgroundColor(Color.rgb(222, 227, 233)) },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)).apply { setMargins(0, dp(6), 0, dp(6)) })
    }

    /** Designer credit – shown clearly at the bottom of every page. */
    private fun footer(parent: LinearLayout) {
        val c = Neu.card(this).apply { gravity = Gravity.CENTER_HORIZONTAL }
        c.addView(Neu.text(this, getString(R.string.designer_label), 12f, Neu.TEXT2).apply { gravity = Gravity.CENTER })
        c.addView(Neu.text(this, getString(R.string.designer_name), 18f, Neu.TEAL, true).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(4), 0, dp(2))
        })
        c.addView(Neu.text(this, getString(R.string.office_name), 13f, Neu.TEXT).apply { gravity = Gravity.CENTER })
        parent.addView(c, Neu.lp(top = dp(22)))
    }

    // ------------------------------------------------------------ page 1: home

    private fun buildHome(p: LinearLayout) {
        title(p, getString(R.string.app_name), getString(R.string.home_sub))

        // Designer card at the top
        val who = Neu.card(this).apply { gravity = Gravity.CENTER_HORIZONTAL }
        who.addView(Neu.text(this, getString(R.string.designer_label), 13f, Neu.TEXT2).apply { gravity = Gravity.CENTER })
        who.addView(Neu.text(this, getString(R.string.designer_name), 22f, Neu.TEAL, true).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(4), 0, 0)
        })
        p.addView(who, Neu.lp())

        // Volume ring
        val rc = section(p, getString(R.string.media_level))
        val r = NeuRing(this, getString(R.string.media_caption))
        rc.addView(r, Neu.lp())
        ring = r; updateRing()

        // Enable + permission
        val c = section(p, getString(R.string.status))
        val granted = Settings.canDrawOverlays(this)
        val toggle = NeuToggle(this, prefs.enabled && granted) { on ->
            if (on && !Settings.canDrawOverlays(this)) { askPermission(); showPage(0) }
            else {
                prefs.enabled = on
                if (on) OverlayService.start(this) else OverlayService.stop(this)
            }
        }
        row(c, getString(R.string.enable_buttons), null, toggle)
        divider(c)
        c.addView(Neu.text(this, getString(if (granted) R.string.perm_ok else R.string.perm_missing), 13f,
            if (granted) Neu.TEAL else Color.rgb(214, 69, 65)).apply { setPadding(dp(4), 0, dp(4), dp(6)) })
        if (!granted) c.addView(Neu.accentButton(this, getString(R.string.grant_permission)) { askPermission() }, Neu.lp(top = dp(4)))

        // Current style
        val s = section(p, getString(R.string.nav_styles))
        val b = Styles.BUTTONS.firstOrNull { it.key == prefs.buttonStyle }?.name ?: ""
        val i = Styles.INDICATORS.firstOrNull { it.key == prefs.indicatorStyle }?.name ?: ""
        s.addView(Neu.text(this, getString(R.string.current_styles, b, i), 14f).apply { setPadding(dp(4), 0, dp(4), dp(8)) })
        s.addView(Neu.accentButton(this, getString(R.string.open_styles)) { showPage(3) }, Neu.lp())

        // Tips
        val t = section(p, getString(R.string.tips_title))
        t.addView(Neu.text(this, getString(R.string.tips), 13f, Neu.TEXT2).apply { setLineSpacing(0f, 1.25f) })
    }

    private fun askPermission() {
        startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
    }

    private fun updateRing() {
        val r = ring ?: return
        val am = getSystemService(AUDIO_SERVICE) as AudioManager
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        r.percent = am.getStreamVolume(AudioManager.STREAM_MUSIC) * 100 / max
    }

    // ------------------------------------------------------------ page 2: appearance

    private fun buildAppearance(p: LinearLayout) {
        title(p, getString(R.string.nav_appearance), getString(R.string.appearance_sub))

        val side = section(p, getString(R.string.side))
        side.addView(NeuSegmented(this, listOf(getString(R.string.right), getString(R.string.left)),
            if (prefs.rightSide) 0 else 1) { prefs.rightSide = it == 0; refreshOverlay() }, Neu.lp())

        val size = section(p, getString(R.string.size_section))
        sliderBlock(size, R.string.size, 30, 120, prefs.sizeDp) { prefs.sizeDp = it }
        sliderBlock(size, R.string.width, 12, 80, prefs.widthDp) { prefs.widthDp = it }
        sliderBlock(size, R.string.opacity, 15, 100, prefs.opacity) { prefs.opacity = it }

        val col = section(p, getString(R.string.color))
        Prefs.COLORS.indices.chunked(5).forEach { chunk ->
            val rowView = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
            chunk.forEach { i ->
                val c = Prefs.COLORS[i]
                val sel = i == prefs.colorIndex
                val dot = ColorDot(this, Color.rgb((c shr 16) and 0xFF, (c shr 8) and 0xFF, c and 0xFF), sel)
                Neu.style(dot, if (sel) NeuDrawable.INSET else NeuDrawable.RAISED, 30f)
                dot.setOnClickListener { prefs.colorIndex = i; refreshOverlay(); showPage(1) }
                rowView.addView(dot, LinearLayout.LayoutParams(0, dp(62), 1f))
            }
            repeat(5 - chunk.size) { rowView.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f)) }
            col.addView(rowView, Neu.lp())
        }
    }

    // ------------------------------------------------------------ page 3: control

    private fun buildControl(p: LinearLayout) {
        title(p, getString(R.string.nav_control), getString(R.string.control_sub))

        val ind = section(p, getString(R.string.feedback))
        row(ind, getString(R.string.show_circle), null, NeuToggle(this, prefs.showCircle) { prefs.showCircle = it })
        divider(ind)
        row(ind, getString(R.string.show_panel), null, NeuToggle(this, prefs.showSystemPanel) { prefs.showSystemPanel = it })
        divider(ind)
        row(ind, getString(R.string.haptic), null, NeuToggle(this, prefs.haptic) { prefs.haptic = it })

        val touch = section(p, getString(R.string.touch_section))
        val on = prefs.touchMode
        sliderBlock(touch, R.string.sensitivity, 1, 10, prefs.sensitivity, enabled = on) { prefs.sensitivity = it }
        if (!on) touch.addView(Neu.text(this, getString(R.string.touch_only_note), 12f, Neu.TEXT2).apply { setPadding(dp(4), dp(4), dp(4), 0) })
    }

    private fun refreshOverlay() {
        if (prefs.enabled && Settings.canDrawOverlays(this)) OverlayService.start(this)
    }
}

/** Colour choice dot inside a soft-UI circle. */
private class ColorDot(ctx: android.content.Context, private val color: Int, private val selected: Boolean) : View(ctx) {
    private val pt = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(c: Canvas) {
        val d = resources.displayMetrics.density
        val cx = width / 2f; val cy = height / 2f
        val r = minOf(cx, cy) - 9 * d - (if (selected) 4 * d else 0f)
        pt.color = color
        c.drawCircle(cx, cy, r.coerceAtLeast(4 * d), pt)
        if (selected) { pt.color = Color.WHITE; c.drawCircle(cx, cy, 3.5f * d, pt) }
    }
}
