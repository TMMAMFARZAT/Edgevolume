package com.tamam.edgevolume

import android.content.Context
import android.content.SharedPreferences

/** All user settings, stored in SharedPreferences. */
class Prefs(context: Context) {
    private val sp: SharedPreferences =
        context.getSharedPreferences("edge_volume", Context.MODE_PRIVATE)

    var enabled: Boolean
        get() = sp.getBoolean("enabled", false)
        set(v) = sp.edit().putBoolean("enabled", v).apply()

    /** true = right edge, false = left edge */
    var rightSide: Boolean
        get() = sp.getBoolean("right_side", true)
        set(v) = sp.edit().putBoolean("right_side", v).apply()

    /** false = +/− buttons, true = swipe along an edge strip */
    var touchMode: Boolean
        get() = sp.getBoolean("touch_mode", false)
        set(v) = sp.edit().putBoolean("touch_mode", v).apply()

    /** Style used in buttons mode (+/−). */
    var btnStyle: String
        get() = sp.getString("btn_style", null)
            ?: sp.getString("button_style", null)?.takeIf { it !in Styles.TOUCH_STYLES }
            ?: "neu"
        set(v) = sp.edit().putString("btn_style", v).apply()

    /** Style used in touch (swipe) mode. */
    var touchStyle: String
        get() = sp.getString("touch_style", null)
            ?: sp.getString("button_style", null)?.takeIf { it in Styles.TOUCH_STYLES }
            ?: "strip"
        set(v) = sp.edit().putString("touch_style", v).apply()

    /** Active style for the current mode. Choosing a touch style switches to touch mode and vice versa. */
    var buttonStyle: String
        get() = if (touchMode) touchStyle else btnStyle
        set(v) {
            if (v in Styles.TOUCH_STYLES) { touchStyle = v; touchMode = true }
            else { btnStyle = v; touchMode = false }
        }

    /** Indicator style key (see Styles.INDICATORS). */
    var indicatorStyle: String
        get() = sp.getString("indicator_style", "c_neu") ?: "c_neu"
        set(v) = sp.edit().putString("indicator_style", v).apply()

    /** Accent colour (opaque) for drawings; black/grey fall back to purple. */
    fun accent(): Int {
        val i = colorIndex
        val c = if (i == 0 || i == 6) 0x1CC5D0 else COLORS.getOrElse(i) { 0x1CC5D0 }
        return android.graphics.Color.rgb((c shr 16) and 0xFF, (c shr 8) and 0xFF, c and 0xFF)
    }

    /** Button width in dp (12..80). Touch strip width = 40 % of it. */
    var widthDp: Int
        get() = sp.getInt("width_dp", 38)
        set(v) = sp.edit().putInt("width_dp", v).apply()

    /** Button length (height) in dp (30..120). Touch strip length = 4× it. */
    var sizeDp: Int
        get() = sp.getInt("size_dp", 48)
        set(v) = sp.edit().putInt("size_dp", v).apply()

    /** Opacity percent (15..100) */
    var opacity: Int
        get() = sp.getInt("opacity", 70)
        set(v) = sp.edit().putInt("opacity", v).apply()

    var colorIndex: Int
        get() = sp.getInt("color_index", 8)
        set(v) = sp.edit().putInt("color_index", v).apply()

    /** Vertical position in px from top of screen */
    var posY: Int
        get() = sp.getInt("pos_y", -1)
        set(v) = sp.edit().putInt("pos_y", v).apply()

    /** System volume panel – hidden by default (the circle replaces it). */
    var showSystemPanel: Boolean
        get() = sp.getBoolean("show_panel_v2", false)
        set(v) = sp.edit().putBoolean("show_panel_v2", v).apply()

    /** Circle indicator in the middle of the screen. */
    var showCircle: Boolean
        get() = sp.getBoolean("show_circle", true)
        set(v) = sp.edit().putBoolean("show_circle", v).apply()

    /** Touch-mode sensitivity 1 (slow) .. 10 (very sensitive). */
    var sensitivity: Int
        get() = sp.getInt("sensitivity", 5)
        set(v) = sp.edit().putInt("sensitivity", v).apply()

    var haptic: Boolean
        get() = sp.getBoolean("haptic", true)
        set(v) = sp.edit().putBoolean("haptic", v).apply()

    companion object {
        /** Button colours (ARGB without alpha – alpha comes from opacity). */
        val COLORS = intArrayOf(
            0x212121, // black
            0x1565C0, // blue
            0x2E7D32, // green
            0xC62828, // red
            0x6A1B9A, // purple
            0xEF6C00, // orange
            0x9E9E9E, // grey
            0x5B5BF0, // purple
            0x1CC5D0  // teal (default, soft-UI theme)
        )
    }
}
