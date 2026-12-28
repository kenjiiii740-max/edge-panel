package com.riin.edge

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val expected = intent.action == Intent.ACTION_BOOT_COMPLETED ||
            intent.action == Intent.ACTION_MY_PACKAGE_REPLACED
        if (expected && context.prefs.getBoolean("enabled", false) && Settings.canDrawOverlays(context)) {
            context.startForegroundService(Intent(context, EdgeService::class.java))
        }
    }
}
