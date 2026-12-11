package com.minor.app.services

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent
import com.minor.app.di.AppContainer
import com.minor.app.domain.model.ContentCategory
import com.minor.app.domain.model.EventType
import com.minor.app.domain.model.RiskLevel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Device Admin: uninstall protection + WRONG-PIN intruder detection.
 * onPasswordFailed fires when someone enters the phone's lockscreen PIN wrong —
 * the same public API used by well-known intruder-detection apps.
 * (Camera capture post-Android-10 is brand-restricted → we log + alert instead.)
 */
class AdminReceiver : DeviceAdminReceiver() {

    override fun onPasswordFailed(context: Context, intent: Intent) {
        super.onPasswordFailed(context, intent)
        AppContainer.init(context)
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                AppContainer.get().protectionRepo.record(
                    "lockscreen", EventType.INTRUDER, ContentCategory.SAFE,
                    "Wrong phone PIN entered", RiskLevel.HIGH
                )
            }
        }
    }

    override fun onPasswordSucceeded(context: Context, intent: Intent) {
        super.onPasswordSucceeded(context, intent)
        // Optional: reset wrong-attempt counter here
    }

    override fun onDisableRequested(context: Context, intent: Intent): CharSequence {
        return "MINOR needs device admin to protect your child's safety settings."
    }
}
