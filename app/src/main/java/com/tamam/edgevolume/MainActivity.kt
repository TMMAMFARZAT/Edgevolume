package com.tamam.edgevolume

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.RadioGroup
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var prefs: Prefs
    private lateinit var tvPermission: TextView
    private lateinit var btnPermission: Button
    private lateinit var swEnable: Switch
    private lateinit var colorRow: LinearLayout
    private var updateSensVisibility: () -> Unit = {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        prefs = Prefs(this)

        tvPermission = findViewById(R.id.tvPermission)
        btnPermission = findViewById(R.id.btnPermission)
        swEnable = findViewById(R.id.swEnable)
        colorRow = findViewById(R.id.colorRow)

        btnPermission.setOnClickListener {
            startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            )
        }

        swEnable.isChecked = prefs.enabled
        swEnable.setOnCheckedChangeListener { _, checked ->
            if (checked && !Settings.canDrawOverlays(this)) {
                swEnable.isChecked = false
                btnPermission.performClick()
                return@setOnCheckedChangeListener
            }
            prefs.enabled = checked
            if (checked) OverlayService.start(this) else OverlayService.stop(this)
        }

        // Touch sensitivity (only used in touch mode)
        val tvSens = findViewById<TextView>(R.id.tvSens)
        val sbSens = findViewById<SeekBar>(R.id.sbSens)
        sbSens.progress = prefs.sensitivity
        tvSens.text = getString(R.string.sensitivity, prefs.sensitivity)
        sbSens.setOnSeekBarChangeListener(seek { v ->
            prefs.sensitivity = v
            tvSens.text = getString(R.string.sensitivity, v)
        })
        updateSensVisibility = {
            val vis = if (prefs.touchMode) View.VISIBLE else View.GONE
            tvSens.visibility = vis; sbSens.visibility = vis
        }

        // Mode: buttons or touch (swipe). Each mode remembers its own style.
        val rgMode = findViewById<RadioGroup>(R.id.rgMode)
        rgMode.setOnCheckedChangeListener { _, id ->
            val touch = id == R.id.rbTouch
            if (touch != prefs.touchMode) {
                prefs.touchMode = touch
                updateSensVisibility()
                updateStyleLabel()
                refreshOverlay()
            }
        }

        // Styles page
        findViewById<View>(R.id.btnStyles).setOnClickListener {
            startActivity(Intent(this, StylesActivity::class.java))
        }

        // Side
        val rg = findViewById<RadioGroup>(R.id.rgSide)
        rg.check(if (prefs.rightSide) R.id.rbRight else R.id.rbLeft)
        rg.setOnCheckedChangeListener { _, id ->
            val right = id == R.id.rbRight
            if (right != prefs.rightSide) {
                prefs.rightSide = right
                refreshOverlay()
            }
        }

        // Size
        val tvSize = findViewById<TextView>(R.id.tvSize)
        val sbSize = findViewById<SeekBar>(R.id.sbSize)
        sbSize.progress = prefs.sizeDp
        tvSize.text = getString(R.string.size, prefs.sizeDp)
        sbSize.setOnSeekBarChangeListener(seek { v ->
            prefs.sizeDp = v
            tvSize.text = getString(R.string.size, v)
        })

        // Width
        val tvWidth = findViewById<TextView>(R.id.tvWidth)
        val sbWidth = findViewById<SeekBar>(R.id.sbWidth)
        sbWidth.progress = prefs.widthDp
        tvWidth.text = getString(R.string.width, prefs.widthDp)
        sbWidth.setOnSeekBarChangeListener(seek { v ->
            prefs.widthDp = v
            tvWidth.text = getString(R.string.width, v)
        })

        // Opacity
        val tvOpacity = findViewById<TextView>(R.id.tvOpacity)
        val sbOpacity = findViewById<SeekBar>(R.id.sbOpacity)
        sbOpacity.progress = prefs.opacity
        tvOpacity.text = getString(R.string.opacity, prefs.opacity)
        sbOpacity.setOnSeekBarChangeListener(seek { v ->
            prefs.opacity = v
            tvOpacity.text = getString(R.string.opacity, v)
        })

        buildColorRow()

        findViewById<Switch>(R.id.swCircle).apply {
            isChecked = prefs.showCircle
            setOnCheckedChangeListener { _, c -> prefs.showCircle = c }
        }
        findViewById<Switch>(R.id.swPanel).apply {
            isChecked = prefs.showSystemPanel
            setOnCheckedChangeListener { _, c -> prefs.showSystemPanel = c }
        }
        findViewById<Switch>(R.id.swHaptic).apply {
            isChecked = prefs.haptic
            setOnCheckedChangeListener { _, c -> prefs.haptic = c }
        }

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }

    override fun onResume() {
        super.onResume()
        val granted = Settings.canDrawOverlays(this)
        tvPermission.text = getString(if (granted) R.string.perm_ok else R.string.perm_missing)
        tvPermission.setTextColor(if (granted) Color.rgb(46, 125, 50) else Color.rgb(198, 40, 40))
        btnPermission.visibility = if (granted) View.GONE else View.VISIBLE
        if (!granted && prefs.enabled) {
            prefs.enabled = false
            swEnable.isChecked = false
        }
        if (granted && prefs.enabled) OverlayService.start(this)
        updateSensVisibility()
        // The styles page may have changed the mode.
        findViewById<RadioGroup>(R.id.rgMode).check(if (prefs.touchMode) R.id.rbTouch else R.id.rbButtons)
        updateStyleLabel()
        // The buttons may have been dragged to the other edge.
        findViewById<RadioGroup>(R.id.rgSide).check(if (prefs.rightSide) R.id.rbRight else R.id.rbLeft)
    }

    private fun updateStyleLabel() {
        val b = Styles.BUTTONS.firstOrNull { it.key == prefs.buttonStyle }?.name ?: ""
        val i = Styles.INDICATORS.firstOrNull { it.key == prefs.indicatorStyle }?.name ?: ""
        findViewById<TextView>(R.id.tvCurrentStyles).text = getString(R.string.current_styles, b, i)
    }

    private fun refreshOverlay() {
        if (prefs.enabled && Settings.canDrawOverlays(this)) OverlayService.start(this)
    }

    /** Apply the change when the user lifts the finger, to avoid rebuilding on every step. */
    private fun seek(onChange: (Int) -> Unit) = object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(sb: SeekBar, value: Int, fromUser: Boolean) {
            if (fromUser) onChange(value)
        }
        override fun onStartTrackingTouch(sb: SeekBar) {}
        override fun onStopTrackingTouch(sb: SeekBar) = refreshOverlay()
    }

    private fun buildColorRow() {
        colorRow.removeAllViews()
        val d = resources.displayMetrics.density
        Prefs.COLORS.forEachIndexed { i, c ->
            val v = View(this)
            val lp = LinearLayout.LayoutParams((36 * d).toInt(), (36 * d).toInt())
            lp.marginEnd = (10 * d).toInt()
            v.layoutParams = lp
            v.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.rgb(Color.red(c), Color.green(c), Color.blue(c)))
                if (i == prefs.colorIndex) setStroke((4 * d).toInt(), Color.rgb(255, 193, 7))
            }
            v.setOnClickListener {
                prefs.colorIndex = i
                buildColorRow()
                refreshOverlay()
            }
            colorRow.addView(v)
        }
    }
}
