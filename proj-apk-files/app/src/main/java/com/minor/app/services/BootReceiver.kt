package com.minor.app.services

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** No automatic foreground-service start. Guardian must recheck permissions after reboot. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) { /* deliberately no auto-start */ }
}
