package com.minor.app.data.local

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "minor_prefs")

/** Persistent guardian & protection settings stored locally on device. */
class Prefs(private val context: Context) {
    private object Keys {
        val CHILD_MODE = booleanPreferencesKey("child_mode")
        val PIN = stringPreferencesKey("parent_pin")
        val SENSITIVITY = intPreferencesKey("sensitivity")
        val DAILY_LIMIT = intPreferencesKey("daily_limit_min")
        val BLOCK_WORDS = booleanPreferencesKey("block_words_enabled")
        val VISUAL_SCAN = booleanPreferencesKey("visual_scan_opt_in_v1")
        val EYE_CARE = booleanPreferencesKey("eye_care_enabled")
        val EAR_CARE = booleanPreferencesKey("ear_care_enabled")
        val EAR_AUTO_LOWER = booleanPreferencesKey("ear_auto_lower")
        val EAR_THRESHOLD = intPreferencesKey("ear_threshold_pct")
        val EAR_BREAK_MIN = intPreferencesKey("ear_break_min")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done_v3")
        val LAUNCHER_MODE = booleanPreferencesKey("launcher_mode")
        val API_BASE = stringPreferencesKey("api_base_url")
        val ALLOWED_APPS = stringPreferencesKey("allowed_apps")
        val APP_LIMITS = stringPreferencesKey("app_limits")   // JSON {pkg:minutes}
        val PROTECTION_ON = booleanPreferencesKey("protection_on")
    }

    val childMode: Flow<Boolean> = context.dataStore.data.map { it[Keys.CHILD_MODE] ?: false }
    val protectionOn: Flow<Boolean> = context.dataStore.data.map { it[Keys.PROTECTION_ON] ?: true }
    val sensitivity: Flow<Int> = context.dataStore.data.map { it[Keys.SENSITIVITY] ?: 65 }
    val dailyLimit: Flow<Int> = context.dataStore.data.map { it[Keys.DAILY_LIMIT] ?: 180 }
    val visualScan: Flow<Boolean> = context.dataStore.data.map { it[Keys.VISUAL_SCAN] ?: true }
    val blockWords: Flow<Boolean> = context.dataStore.data.map { it[Keys.BLOCK_WORDS] ?: true }
    val eyeCare: Flow<Boolean> = context.dataStore.data.map { it[Keys.EYE_CARE] ?: true }
    val earCare: Flow<Boolean> = context.dataStore.data.map { it[Keys.EAR_CARE] ?: true }
    val earAutoLower: Flow<Boolean> = context.dataStore.data.map { it[Keys.EAR_AUTO_LOWER] ?: true }
    val earThreshold: Flow<Int> = context.dataStore.data.map { it[Keys.EAR_THRESHOLD] ?: 65 }
    val earBreakMin: Flow<Int> = context.dataStore.data.map { it[Keys.EAR_BREAK_MIN] ?: 30 }
    val onboardingDone: Flow<Boolean> = context.dataStore.data.map { it[Keys.ONBOARDING_DONE] ?: false }
    val launcherMode: Flow<Boolean> = context.dataStore.data.map { it[Keys.LAUNCHER_MODE] ?: false }
    val apiBase: Flow<String> = context.dataStore.data.map { it[Keys.API_BASE] ?: "" }
    val allowedApps: Flow<String> = context.dataStore.data.map { it[Keys.ALLOWED_APPS] ?: "" }
    val appLimits: Flow<String> = context.dataStore.data.map { it[Keys.APP_LIMITS] ?: "{}" }

    suspend fun setChildMode(v: Boolean) = context.dataStore.edit { it[Keys.CHILD_MODE] = v }
    suspend fun setProtectionOn(v: Boolean) = context.dataStore.edit { it[Keys.PROTECTION_ON] = v }
    suspend fun clearLegacyPin() = context.dataStore.edit { it.remove(Keys.PIN) }
    suspend fun setSensitivity(v: Int) = context.dataStore.edit { it[Keys.SENSITIVITY] = v.coerceIn(0, 100) }
    suspend fun setDailyLimit(v: Int) = context.dataStore.edit { it[Keys.DAILY_LIMIT] = v.coerceIn(1, 1440) }
    suspend fun setVisualScan(v: Boolean) = context.dataStore.edit { it[Keys.VISUAL_SCAN] = v }
    suspend fun setBlockWords(v: Boolean) = context.dataStore.edit { it[Keys.BLOCK_WORDS] = v }
    suspend fun setEyeCare(v: Boolean) = context.dataStore.edit { it[Keys.EYE_CARE] = v }
    suspend fun setEarCare(v: Boolean) = context.dataStore.edit { it[Keys.EAR_CARE] = v }
    suspend fun setEarAutoLower(v: Boolean) = context.dataStore.edit { it[Keys.EAR_AUTO_LOWER] = v }
    suspend fun setEarThreshold(v: Int) = context.dataStore.edit { it[Keys.EAR_THRESHOLD] = v.coerceIn(20, 90) }
    suspend fun setEarBreakMin(v: Int) = context.dataStore.edit { it[Keys.EAR_BREAK_MIN] = v.coerceIn(10, 120) }
    suspend fun setOnboardingDone(v: Boolean) = context.dataStore.edit { it[Keys.ONBOARDING_DONE] = v }
    suspend fun setLauncherMode(v: Boolean) = context.dataStore.edit { it[Keys.LAUNCHER_MODE] = v }
    suspend fun setApiBase(v: String) = context.dataStore.edit { it[Keys.API_BASE] = v.trimEnd('/') }
    suspend fun setAllowedApps(v: String) = context.dataStore.edit { it[Keys.ALLOWED_APPS] = v }
    suspend fun setAppLimits(v: String) = context.dataStore.edit { it[Keys.APP_LIMITS] = v }
}
