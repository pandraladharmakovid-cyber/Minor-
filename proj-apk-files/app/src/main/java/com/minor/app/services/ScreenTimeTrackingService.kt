package com.minor.app.services

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder

/** Legacy placeholder: the old service polled without enforcing anything. Disabled in Phase 5. */
class ScreenTimeTrackingService : Service() {
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int { stopSelf(startId); return START_NOT_STICKY }
    override fun onBind(intent: Intent?): IBinder? = null
    companion object {
        fun start(context: Context) { /* unused; no misleading foreground monitor */ }
        fun stop(context: Context) { context.stopService(Intent(context, ScreenTimeTrackingService::class.java)) }
    }
}
