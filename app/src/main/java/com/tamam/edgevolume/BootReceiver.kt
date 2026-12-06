package com.tamam.edgevolume

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings

/** Restores the buttons after the phone restarts or the app is updated. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (Prefs(context).enabled && Settings.canDrawOverlays(context)) {
            runCatching { OverlayService.start(context) }
        }
    }
}
