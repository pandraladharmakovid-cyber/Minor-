package com.minor.app.data.repository

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import android.os.Process
import com.minor.app.data.local.Prefs
import com.minor.app.domain.model.AppUsage
import com.minor.app.guardian.UsageAccumulator
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import java.util.Calendar

/** Estimates from observed Android usage events; no guaranteed enforcement. */
class ScreenTimeRepository(private val context: Context, private val prefs: Prefs) {
    fun hasUsageAccess(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        @Suppress("DEPRECATION")
        return appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName) == AppOpsManager.MODE_ALLOWED
    }
    suspend fun todayUsage(): List<AppUsage> {
        if (!hasUsageAccess()) return emptyList()
        val start = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val end = System.currentTimeMillis()
        if (end < start) return emptyList()
        val usage = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val accumulator = UsageAccumulator(start, end)
        val events = usage.queryEvents(start, end) ?: return emptyList()
        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            if (!events.getNextEvent(event)) break
            when (event.eventType) {
                1 -> accumulator.resume(event.timeStamp, event.packageName, event.className) // resumed
                2 -> accumulator.pause(event.timeStamp, event.packageName, event.className) // paused
                15 -> if (Build.VERSION.SDK_INT >= 28) accumulator.screen(event.timeStamp, true)
                16 -> if (Build.VERSION.SDK_INT >= 28) accumulator.screen(event.timeStamp, false)
            }
        }
        val limits = parseLimits(prefs.appLimits.first())
        val pm = context.packageManager
        return accumulator.finish().map { (pkg, millis) ->
            AppUsage(pkg, runCatching { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg),
                millis / 60_000L, limits[pkg])
        }.sortedByDescending { it.minutesToday }
    }
    private fun parseLimits(json: String): Map<String, Long> = try {
        val o = JSONObject(json.ifBlank { "{}" }); val result = mutableMapOf<String, Long>(); val keys = o.keys()
        while (keys.hasNext()) {
            val key = keys.next(); val value = o.optLong(key, -1)
            if (key.isNotBlank() && key.length <= 255 && value in 1..1440) result[key] = value
        }
        result
    } catch (_: Exception) { emptyMap() }
    suspend fun limits(): Map<String, Long> = parseLimits(prefs.appLimits.first())
    suspend fun setLimit(pkg: String, minutes: Long?) {
        require(pkg.isNotBlank() && pkg.length <= 255 && (minutes == null || minutes in 1..1440))
        val cur = limits().toMutableMap()
        if (minutes == null) cur.remove(pkg) else cur[pkg] = minutes
        prefs.setAppLimits(JSONObject(cur as Map<*, *>).toString())
    }
}
