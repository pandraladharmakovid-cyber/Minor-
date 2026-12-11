package com.minor.app.guardian

import android.content.Context
import android.content.Intent
import com.minor.app.data.local.Prefs
import kotlinx.coroutines.flow.first
import org.json.JSONArray

/** Controls what MINOR's own launcher displays; does not enforce a system-wide allowlist. */
object AllowedApps {
    data class Item(val packageName: String, val label: String)
    fun installed(context: Context): List<Item> {
        val pm = context.packageManager
        val launch = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(launch, 0).mapNotNull { info ->
            val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
            if (pkg == context.packageName) null else Item(pkg, info.loadLabel(pm).toString())
        }.distinctBy { it.packageName }.sortedBy { it.label.lowercase() }
    }
    fun parse(raw: String): Set<String> = try {
        if (raw.isBlank()) emptySet() else {
            val a = JSONArray(raw); (0 until minOf(a.length(), 500)).mapNotNull { a.optString(it).takeIf { v -> v.isNotBlank() && v.length <= 255 } }.toSet()
        }
    } catch (_: Exception) { emptySet() }
    suspend fun get(prefs: Prefs): Set<String> = parse(prefs.allowedApps.first())
    suspend fun save(prefs: Prefs, packages: Set<String>) {
        require(packages.size <= 500)
        val a = JSONArray(); packages.sorted().forEach { a.put(it) }; prefs.setAllowedApps(a.toString())
    }
}
