package com.minor.app.di

import android.content.Context
import com.minor.app.ai.ClassifierRouter
import com.minor.app.ai.ProfanityDetector
import com.minor.app.ai.TFLiteNsfwClassifier
import com.minor.app.data.local.EventLogStore
import com.minor.app.data.local.Prefs
import com.minor.app.data.remote.MinorApiClient
import com.minor.app.data.repository.ProtectionRepository
import com.minor.app.data.repository.ReportsRepository
import com.minor.app.data.repository.ScreenTimeRepository

/**
 * Hand-rolled DI container — zero annotation-processor risk, single source of truth.
 * Scalability: swap any factory here (Room DB, cloud sync, remote config) without touching features.
 */
class AppContainer private constructor(private val context: Context) {
    val prefs by lazy { Prefs(context) }
    val eventLog by lazy { EventLogStore(context) }
    val apiClient by lazy { MinorApiClient(prefs) }
    val profanity by lazy { ProfanityDetector(context) }
    val localClassifier by lazy { TFLiteNsfwClassifier(context) }
    val classifierRouter by lazy { ClassifierRouter(localClassifier, apiClient, prefs) }
    val protectionRepo by lazy { ProtectionRepository(eventLog) }
    val screenTimeRepo by lazy { ScreenTimeRepository(context, prefs) }
    val reportsRepo by lazy { ReportsRepository(apiClient, eventLog) }

    companion object {
        @Volatile private var instance: AppContainer? = null
        fun init(context: Context) {
            if (instance == null) synchronized(this) {
                if (instance == null) instance = AppContainer(context.applicationContext)
            }
        }
        fun get(): AppContainer = instance ?: throw IllegalStateException("AppContainer not initialized")
    }
}
