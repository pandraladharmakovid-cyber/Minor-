package com.minor.app.services

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.minor.app.care.EarCareMonitor
import com.minor.app.core.Constants
import com.minor.app.core.ProtectionDiagnostics
import com.minor.app.di.AppContainer
import com.minor.app.domain.model.ContentCategory
import com.minor.app.domain.model.EventType
import com.minor.app.domain.model.RiskLevel
import com.minor.app.filter.RuleStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.regex.Pattern

/**
 * Real-time on-device accessibility shield for browsers, YouTube, Instagram, social feeds, and app time limits.
 * All screen text, URLs, and frames are analyzed strictly on-device and never uploaded.
 */
class MinorAccessibilityService : AccessibilityService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val main = Handler(Looper.getMainLooper())
    private val captureInFlight = AtomicBoolean(false)
    @Volatile private var protectionActive = true
    @Volatile private var childMode = false
    @Volatile private var blockWords = true
    @Volatile private var visualEnabled = true
    @Volatile private var sensitivity = 60
    @Volatile private var dailyLimitMin = 180
    @Volatile private var lastForegroundPkg = ""
    @Volatile private var alive = false
    private var lastTextScan = 0L
    private var lastScreenshot = 0L
    private var lastTextShield = 0L
    private var lastVisionShield = 0L
    private var lastBackAction = 0L
    private var lastLimitCheck = 0L
    private var lastLimitReminder = 0L
    private val limitInFlight = AtomicBoolean(false)

    private val ticker = object : Runnable {
        override fun run() {
            if (!alive) return
            try {
                maybeCapture()
                maybeCheckLimits()
                EarCareMonitor.tickFromBackground(applicationContext)
            } catch (e: Exception) { Log.w(TAG, "Periodic protection check failed", e) }
            main.postDelayed(this, 900L)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        AppContainer.init(applicationContext)
        RuleStore.warmup(applicationContext)
        INSTANCE = this
        alive = true
        ProtectionDiagnostics.update { it.copy(connected = true, screenshotStatus = "Active and monitoring apps") }
        val c = AppContainer.get()
        scope.launch { c.prefs.protectionOn.collect { protectionActive = it } }
        scope.launch { c.prefs.childMode.collect { childMode = it } }
        scope.launch { c.prefs.blockWords.collect { blockWords = it } }
        scope.launch { c.prefs.sensitivity.collect { sensitivity = it } }
        scope.launch { c.prefs.dailyLimit.collect { dailyLimitMin = it } }
        scope.launch {
            c.prefs.visualScan.collect { enabled ->
                visualEnabled = enabled
                ProtectionDiagnostics.update { it.copy(visualEnabled = enabled,
                    screenshotStatus = if (enabled) "Monitoring eligible apps" else "Paused by guardian") }
            }
        }
        scope.launch {
            val available = c.localClassifier.isAvailable
            ProtectionDiagnostics.update { it.copy(model = if (available) "Active (multi-region TFLite)" else "Unavailable") }
        }
        scope.launch {
            val available = c.profanity.isAvailable
            ProtectionDiagnostics.update {
                it.copy(textEngine = if (available) "Active (${c.profanity.entryCount} crawl-trained rules)" else "Unavailable")
            }
        }
        main.removeCallbacks(ticker)
        main.post(ticker)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (!alive || event == null) return
        val pkg = event.packageName?.toString() ?: return
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && pkg != lastForegroundPkg) {
            lastForegroundPkg = pkg
            if (protectionActive && eligible(pkg)) onAppSwitch(pkg)
        }
        if (protectionActive && eligible(pkg) && screenAvailable() &&
            (event.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED ||
             event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
             event.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED)) {
            val now = SystemClock.uptimeMillis()
            val throttle = if (isHighRiskMediaOrBrowser(pkg)) 350L else Constants.TEXT_EVENT_THROTTLE_MS
            if (now - lastTextScan >= throttle) {
                lastTextScan = now
                val root = rootInActiveWindow ?: return
                if (root.packageName?.toString() != pkg) { root.recycle(); return }
                val extracted = try { collectScreenSignals(root) } finally { root.recycle() }
                if (extracted.text.isNotBlank() || extracted.urls.isNotEmpty()) {
                    scanSignals(pkg, extracted)
                }
            }
            // Trigger faster visual sample right after scrolling in YouTube / Instagram / Browsers
            if (visualEnabled && event.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED && isHighRiskMediaOrBrowser(pkg)) {
                main.postDelayed({ if (alive) maybeCapture() }, 450L)
            }
        }
    }

    private fun eligible(pkg: String): Boolean = pkg.isNotBlank() &&
        !pkg.startsWith("com.minor.app") && pkg != "com.android.systemui" &&
        pkg != "com.android.settings" && !pkg.contains("permissioncontroller") &&
        !pkg.contains("packageinstaller") && !pkg.contains("inputmethod") && !pkg.contains("latinime") &&
        !pkg.contains("gboard")

    private fun isHighRiskMediaOrBrowser(pkg: String): Boolean {
        val p = pkg.lowercase(Locale.ROOT)
        return HIGH_RISK_PACKAGES.any { p.contains(it) }
    }

    private fun screenAvailable(): Boolean {
        val power = getSystemService(Context.POWER_SERVICE) as PowerManager
        val keyguard = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        return power.isInteractive && !keyguard.isKeyguardLocked
    }

    private fun maybeCapture() {
        if (!protectionActive || !visualEnabled || OverlayManager.isShowing()) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            ProtectionDiagnostics.update { it.copy(screenshotStatus = "Requires Android 11+") }
            return
        }
        if (!screenAvailable()) return
        val root = rootInActiveWindow ?: return
        val pkg = try { root.packageName?.toString().orEmpty() } finally { root.recycle() }
        if (!eligible(pkg)) return
        lastForegroundPkg = pkg
        val now = SystemClock.uptimeMillis()
        val interval = if (isHighRiskMediaOrBrowser(pkg)) 1500L else Constants.SCREENSHOT_SAMPLE_MIN_MS
        if (now - lastScreenshot < interval || !captureInFlight.compareAndSet(false, true)) return
        lastScreenshot = now
        try {
            takeScreenshot(Display.DEFAULT_DISPLAY, mainExecutor, object : TakeScreenshotCallback {
                override fun onSuccess(result: ScreenshotResult) {
                    var bitmap: Bitmap? = null
                    try {
                        val wrapped = Bitmap.wrapHardwareBuffer(result.hardwareBuffer, result.colorSpace)
                        bitmap = wrapped?.copy(Bitmap.Config.ARGB_8888, false)
                        wrapped?.recycle()
                    } catch (e: Exception) { Log.w(TAG, "Could not copy screenshot", e) }
                    finally { result.hardwareBuffer.close() }
                    val bmp = bitmap
                    if (bmp == null) { captureFailed("Frame copy skipped"); return }
                    if (!alive || !visualEnabled || !protectionActive || pkg != lastForegroundPkg) {
                        bmp.recycle(); captureInFlight.set(false); return
                    }
                    ProtectionDiagnostics.update { it.copy(screenshotStatus = "Analyzing screen locally", screenshotCount = it.screenshotCount + 1) }
                    val job = scope.launch { analyze(pkg, bmp) }
                    job.invokeOnCompletion { if (!bmp.isRecycled) bmp.recycle(); captureInFlight.set(false) }
                }
                override fun onFailure(errorCode: Int) { captureFailed("Capture throttled by OS ($errorCode)") }
            })
        } catch (e: Exception) { captureFailed("Capture unavailable") }
    }

    private fun captureFailed(message: String) {
        captureInFlight.set(false)
        if (alive) ProtectionDiagnostics.update { it.copy(screenshotStatus = message, screenshotFailures = it.screenshotFailures + 1) }
    }

    private fun navigateAwaySafely() {
        val now = SystemClock.uptimeMillis()
        if (now - lastBackAction >= 2500L) {
            lastBackAction = now
            runCatching { performGlobalAction(GLOBAL_ACTION_BACK) }
        }
    }

    private suspend fun analyze(pkg: String, bitmap: Bitmap) {
        val c = AppContainer.get()
        val verdict = c.classifierRouter.classify(bitmap) { "" }
        if (!alive || !visualEnabled || !protectionActive || pkg != lastForegroundPkg) return
        if (verdict.category == ContentCategory.UNKNOWN && verdict.confidence == 0f) {
            ProtectionDiagnostics.update { it.copy(model = "Unavailable", screenshotStatus = "Model unavailable") }
            return
        }
        ProtectionDiagnostics.update { it.copy(model = "Active (multi-region TFLite)", screenshotStatus = "Screen analyzed locally") }
        if (verdict.risk == RiskLevel.HIGH || verdict.risk == RiskLevel.BLOCK) {
            val now = SystemClock.uptimeMillis()
            if (now - lastVisionShield < 3500L) return
            lastVisionShield = now
            main.post {
                if (alive && visualEnabled && protectionActive) {
                    navigateAwaySafely()
                    OverlayManager.showBlocked(
                        this,
                        "Unsafe Visual Content Blocked",
                        "MINOR detected adult or explicit imagery in ${pkg.substringAfterLast('.')} and exited the view."
                    )
                    ProtectionDiagnostics.update { it.copy(shieldsRequested = it.shieldsRequested + 1) }
                }
            }
            c.protectionRepo.record(pkg, EventType.IMAGE_BLURRED, verdict.category, "Blocked explicit visual frame", verdict.risk)
        }
    }

    private data class ScreenSignals(val text: String, val urls: List<String>)

    private fun collectScreenSignals(root: AccessibilityNodeInfo): ScreenSignals {
        val output = StringBuilder()
        val urls = mutableListOf<String>()
        var visited = 0
        fun walk(node: AccessibilityNodeInfo, depth: Int) {
            if (depth > 22 || visited++ >= 350 || output.length >= 6000) return
            if (!node.isVisibleToUser || node.isPassword) return
            val viewId = node.viewIdResourceName?.lowercase(Locale.ROOT).orEmpty()
            val isUrlBar = viewId.contains("url_bar") || viewId.contains("mozac_browser_toolbar_url") ||
                viewId.contains("location_bar") || viewId.contains("omnibox") || viewId.contains("address_bar")
            node.text?.toString()?.let { t ->
                if (t.isNotBlank()) {
                    if (isUrlBar) urls.add(t)
                    // Skip actively focused private message composition boxes, but scan URL bars, search bars & feed captions
                    if (!node.isEditable || isUrlBar || viewId.contains("search")) {
                        output.append(t).append('\n')
                    }
                }
            }
            if (!node.isEditable) {
                node.contentDescription?.toString()?.let { d ->
                    if (d.isNotBlank()) output.append(d).append('\n')
                }
            }
            for (i in 0 until minOf(node.childCount, 45)) {
                val child = node.getChild(i) ?: continue
                try { walk(child, depth + 1) } finally { child.recycle() }
                if (visited >= 350 || output.length >= 6000) break
            }
        }
        try { walk(root, 0) } catch (e: Exception) { Log.w(TAG, "Could not read accessible text", e) }
        return ScreenSignals(output.toString().take(6000), urls)
    }

    private fun extractCandidateDomains(rawText: String, explicitUrls: List<String>): List<String> {
        val out = LinkedHashSet<String>()
        for (u in explicitUrls) {
            val cleaned = u.trim().lowercase(Locale.ROOT)
                .removePrefix("https://").removePrefix("http://")
                .substringBefore('/').substringBefore('?').substringBefore(':')
            if (cleaned.contains('.') && !cleaned.contains(' ')) out.add(cleaned)
        }
        val m = DOMAIN_IN_TEXT.matcher(rawText)
        var count = 0
        while (m.find() && count++ < 15) {
            val host = m.group(1)?.lowercase(Locale.ROOT) ?: continue
            if (host.contains('.')) out.add(host)
        }
        return out.toList()
    }

    private fun scanSignals(pkg: String, signals: ScreenSignals) {
        scope.launch {
            val c = AppContainer.get()
            ProtectionDiagnostics.update { it.copy(textScans = it.textScans + 1) }

            // 1. Check URLs / domains in browser address bars & bio links against 950k+ crawled domains + ML domain model
            val domains = extractCandidateDomains(signals.text, signals.urls)
            val blockedDomain = domains.firstOrNull { RuleStore.isBlocked(this@MinorAccessibilityService, it) }
            if (blockedDomain != null && alive && protectionActive && pkg == lastForegroundPkg) {
                val now = SystemClock.uptimeMillis()
                if (now - lastTextShield >= 2500L) {
                    lastTextShield = now
                    main.post {
                        if (alive && protectionActive) {
                            navigateAwaySafely()
                            OverlayManager.showBlocked(
                                this@MinorAccessibilityService,
                                "Adult Website Blocked",
                                "MINOR blocked access to an adult domain in ${pkg.substringAfterLast('.')}."
                            )
                            ProtectionDiagnostics.update { it.copy(shieldsRequested = it.shieldsRequested + 1) }
                        }
                    }
                    c.protectionRepo.record(pkg, EventType.WORD_BLOCKED, ContentCategory.SEXUAL, "Blocked adult website URL", RiskLevel.BLOCK)
                }
                return@launch
            }

            // 2. Check YouTube / Instagram / Social captions, hashtags, search queries & profanity
            if (!blockWords || signals.text.isBlank()) return@launch
            val unsafeText = c.profanity.evaluateSocialText(signals.text, sensitivity)
            if (!alive || !protectionActive || !blockWords || pkg != lastForegroundPkg || !unsafeText) return@launch
            val now = SystemClock.uptimeMillis()
            if (now - lastTextShield < 4000L) return@launch
            lastTextShield = now
            main.post {
                if (alive && protectionActive && blockWords) {
                    if (isHighRiskMediaOrBrowser(pkg)) navigateAwaySafely()
                    OverlayManager.showBlocked(
                        this@MinorAccessibilityService,
                        "Explicit Content Blocked",
                        "MINOR detected sexual or explicit text/tags in ${pkg.substringAfterLast('.')} and hid the screen."
                    )
                    ProtectionDiagnostics.update { it.copy(shieldsRequested = it.shieldsRequested + 1) }
                }
            }
            c.protectionRepo.record(pkg, EventType.WORD_BLOCKED, ContentCategory.PROFANITY, "Blocked explicit social/web text", RiskLevel.HIGH)
        }
    }

    /** Enforces per-app daily limits AND overall daily screen-time limit set by guardian. */
    private fun maybeCheckLimits() {
        val now = SystemClock.uptimeMillis()
        val pkg = lastForegroundPkg
        if (!alive || !protectionActive || !eligible(pkg) || !screenAvailable() || OverlayManager.isShowing()) return
        if (now - lastLimitCheck < 12_000L || !limitInFlight.compareAndSet(false, true)) return
        lastLimitCheck = now
        val job = scope.launch {
            try {
                val repo = AppContainer.get().screenTimeRepo
                if (!repo.hasUsageAccess()) return@launch
                val allUsage = repo.todayUsage()
                val appUsage = allUsage.firstOrNull { it.packageName == pkg }
                val totalMinutes = allUsage.sumOf { it.minutesToday }
                val appOver = appUsage?.overLimit == true
                val dailyOver = dailyLimitMin in 1..1439 && totalMinutes >= dailyLimitMin && childMode
                if (!appOver && !dailyOver) return@launch
                main.post {
                    val current = SystemClock.uptimeMillis()
                    if (alive && protectionActive && pkg == lastForegroundPkg && screenAvailable() &&
                        !OverlayManager.isShowing() && (lastLimitReminder == 0L || current - lastLimitReminder >= 20_000L)) {
                        lastLimitReminder = current
                        runCatching { performGlobalAction(GLOBAL_ACTION_HOME) }
                        val reason = if (appOver) {
                            "${appUsage?.appName ?: "This app"} reached its ${appUsage?.limitMinutes} min daily limit."
                        } else {
                            "Daily screen-time limit ($dailyLimitMin min) reached. Time for a break!"
                        }
                        OverlayManager.showBlocked(this@MinorAccessibilityService, "Time's Up! 🎈", reason)
                        scope.launch {
                            AppContainer.get().protectionRepo.record(pkg, EventType.TIME_LIMIT,
                                ContentCategory.SAFE, "Daily screen-time limit enforced", RiskLevel.MEDIUM)
                        }
                    }
                }
            } catch (e: Exception) { Log.w(TAG, "Could not check usage", e) }
        }
        job.invokeOnCompletion { limitInFlight.set(false) }
    }

    private fun onAppSwitch(@Suppress("UNUSED_PARAMETER") pkg: String) {
        lastLimitCheck = 0L
        maybeCheckLimits()
    }

    override fun onInterrupt() { ProtectionDiagnostics.update { it.copy(screenshotStatus = "Service interrupted") } }

    override fun onDestroy() {
        alive = false
        main.removeCallbacks(ticker)
        OverlayManager.hide()
        INSTANCE = null
        scope.cancel()
        ProtectionDiagnostics.update { it.copy(connected = false, screenshotStatus = "Accessibility service stopped") }
        super.onDestroy()
    }

    companion object {
        private const val TAG = "MinorWatcher"
        private val DOMAIN_IN_TEXT: Pattern = Pattern.compile(
            "(?i)(?:https?://)?([a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?(?:\\.[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?)+)"
        )
        private val HIGH_RISK_PACKAGES = listOf(
            "youtube", "instagram", "chrome", "browser", "firefox", "brave", "opera", "emmx",
            "sbrowser", "duckduckgo", "reddit", "twitter", "musically", "zhiliaoapp", "snapchat",
            "telegram", "facebook", "threads", "pinterest", "tumblr", "discord"
        )
        @Volatile var INSTANCE: MinorAccessibilityService? = null
            private set
    }
}
