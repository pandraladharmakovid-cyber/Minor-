package com.minor.app.care

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.minor.app.di.AppContainer
import com.minor.app.domain.model.ContentCategory
import com.minor.app.domain.model.EventType
import com.minor.app.domain.model.RiskLevel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class EarCareSnapshot(
    val active: Boolean = true,
    val volumePct: Int = 0,
    val musicPlaying: Boolean = false,
    val headphonesConnected: Boolean = false,
    val thresholdPct: Int = 65,
    val breakMinutes: Int = 30,
    val autoLower: Boolean = true,
    val elapsedMs: Long = 0L,
    val warningsCount: Int = 0
)

/**
 * Persistent Ear-Care monitor that continues protecting the child's hearing in the background
 * across YouTube, Instagram, Spotify, and games (not reset when leaving EarCareScreen).
 */
object EarCareMonitor {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val main = Handler(Looper.getMainLooper())
    private val timer = ListeningTimer()
    private val mutable = MutableStateFlow(EarCareSnapshot())
    val state: StateFlow<EarCareSnapshot> = mutable.asStateFlow()

    @Volatile private var initialized = false
    @Volatile private var enabled = true
    @Volatile private var autoLower = true
    @Volatile private var thresholdPct = 65
    @Volatile private var breakMin = 30
    private var lastAlertAt = 0L

    private fun ensureInit(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            initialized = true
            AppContainer.init(context.applicationContext)
            val prefs = AppContainer.get().prefs
            scope.launch { prefs.earCare.collect { enabled = it; mutable.value = mutable.value.copy(active = it) } }
            scope.launch { prefs.earAutoLower.collect { autoLower = it; mutable.value = mutable.value.copy(autoLower = it) } }
            scope.launch { prefs.earThreshold.collect { thresholdPct = it; mutable.value = mutable.value.copy(thresholdPct = it) } }
            scope.launch { prefs.earBreakMin.collect { breakMin = it; mutable.value = mutable.value.copy(breakMinutes = it) } }
        }
    }

    fun resetTimer() {
        timer.reset()
        mutable.value = mutable.value.copy(elapsedMs = 0L)
    }

    fun tickFromBackground(context: Context) {
        ensureInit(context)
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val maxVol = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val curVol = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        var pct = (curVol * 100 / maxVol).coerceIn(0, 100)
        val playing = audio.isMusicActive
        val headphones = audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any {
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_USB_HEADSET
        }

        val now = SystemClock.elapsedRealtime()
        val above = pct > thresholdPct
        val elapsed = timer.tick(now, enabled && playing, above)

        // Enforce safe volume limit when Ear Care is active & media is playing above safe level
        if (enabled && playing && above && (headphones || pct >= thresholdPct + 10)) {
            if (autoLower) {
                val safeIndex = ((thresholdPct * maxVol) / 100).coerceAtLeast(1)
                if (safeIndex < curVol) {
                    runCatching { audio.setStreamVolume(AudioManager.STREAM_MUSIC, safeIndex, 0) }
                    pct = (safeIndex * 100 / maxVol).coerceIn(0, 100)
                }
            }
            if (now - lastAlertAt >= 20_000L) {
                lastAlertAt = now
                val msg = if (autoLower) {
                    "🎧 Volume Too Loud! Lowered automatically to $thresholdPct% to protect your ears."
                } else {
                    "🎧 Volume above $thresholdPct%! Lower your volume to protect your hearing."
                }
                main.post { EyeWarningOverlay.show(context.applicationContext, msg) }
                scope.launch {
                    runCatching {
                        AppContainer.get().protectionRepo.record(
                            "ear.care", EventType.EAR_WARNING, ContentCategory.SAFE,
                            "Unsafe media volume capped at $thresholdPct%", RiskLevel.LOW
                        )
                    }
                }
                mutable.value = mutable.value.copy(warningsCount = mutable.value.warningsCount + 1)
            }
        } else if (enabled && elapsed >= breakMin.toLong() * 60_000L && now - lastAlertAt >= 120_000L) {
            lastAlertAt = now
            main.post {
                EyeWarningOverlay.show(
                    context.applicationContext,
                    "🎧 Listening Break Reminder: ${elapsed / 60_000L} min of loud audio — rest your ears!"
                )
            }
            scope.launch {
                runCatching {
                    AppContainer.get().protectionRepo.record(
                        "ear.care", EventType.EAR_WARNING, ContentCategory.SAFE,
                        "Listening break reminder triggered", RiskLevel.LOW
                    )
                }
            }
        }

        mutable.value = mutable.value.copy(
            active = enabled,
            volumePct = pct,
            musicPlaying = playing,
            headphonesConnected = headphones,
            thresholdPct = thresholdPct,
            breakMinutes = breakMin,
            autoLower = autoLower,
            elapsedMs = elapsed
        )
    }
}
