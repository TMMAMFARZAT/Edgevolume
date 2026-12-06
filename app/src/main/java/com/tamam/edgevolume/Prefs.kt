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
        get() = sp.getInt("color_index", 0)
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
            0x9E9E9E  // grey
        )
    }
}
