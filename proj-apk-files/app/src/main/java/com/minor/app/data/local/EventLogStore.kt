package com.minor.app.data.local

import android.content.Context
import com.minor.app.domain.model.ProtectionEvent
import org.json.JSONObject
import java.io.File
import java.io.RandomAccessFile
import java.time.YearMonth

/** Bounded on-device JSONL event log. Records app names, timestamps and event metadata. */
class EventLogStore(private val context: Context) {
    private val namePattern = Regex("events-\\d{4}-\\d{2}\\.jsonl")
    private fun monthFile(): File {
        val ym = YearMonth.now()
        return File(context.filesDir, "events-${ym.year}-${"%02d".format(ym.monthValue)}.jsonl")
    }
    /** Reads only a bounded tail, discarding an incomplete first record. */
    private fun tail(file: File): String {
        if (!file.isFile) return ""
        RandomAccessFile(file, "r").use { f ->
            val size = f.length()
            val skip = (size - MAX_BYTES).coerceAtLeast(0)
            f.seek(skip)
            val bytes = ByteArray((size - skip).toInt())
            f.readFully(bytes)
            val text = bytes.toString(Charsets.UTF_8)
            return if (skip == 0L) text else text.substringAfter('\n', "")
        }
    }
    @Synchronized fun append(event: ProtectionEvent) {
        val file = monthFile()
        val obj = JSONObject().apply {
            put("ts", event.timestamp); put("app", event.sourceApp.take(255)); put("type", event.type.name)
            put("cat", event.category.name); put("detail", event.detail.take(300)); put("risk", event.risk.score)
        }
        val line = obj.toString() + "\n"
        // Keep the most recent data when the monthly file exceeds the cap.
        if (file.exists() && file.length() + line.toByteArray(Charsets.UTF_8).size > MAX_BYTES) {
            val old = tail(file)
            val keep = old.lines().takeLast(1000).filter { it.isNotBlank() }.joinToString("\n", postfix = "\n")
            file.writeText(keep, Charsets.UTF_8)
        }
        file.appendText(line, Charsets.UTF_8)
    }
    @Synchronized fun readRecent(limit: Int = 100): List<ProtectionEvent> {
        val bounded = limit.coerceIn(0, 5000)
        return tail(monthFile()).lineSequence().filter { it.isNotBlank() }.toList().takeLast(bounded).mapNotNull { line ->
            runCatching {
                val o = JSONObject(line)
                ProtectionEvent(timestamp = o.getLong("ts"), sourceApp = o.getString("app"),
                    type = com.minor.app.domain.model.EventType.valueOf(o.getString("type")),
                    category = com.minor.app.domain.model.ContentCategory.valueOf(o.getString("cat")),
                    detail = o.optString("detail"),
                    risk = com.minor.app.domain.model.RiskLevel.entries.first { it.score == o.optInt("risk", 0) })
            }.getOrNull()
        }.sortedByDescending { it.timestamp }
    }
    @Synchronized fun todayStats(): Triple<Int, Int, Int> {
        var b = 0; var w = 0; var i = 0
        val start = System.currentTimeMillis() - 24 * 3600_000L
        readRecent(2000).forEach { if (it.timestamp >= start) when (it.type) {
            com.minor.app.domain.model.EventType.IMAGE_BLURRED, com.minor.app.domain.model.EventType.VIDEO_PAUSED -> b++
            com.minor.app.domain.model.EventType.WORD_BLOCKED -> w++
            com.minor.app.domain.model.EventType.INTRUDER -> i++
            else -> {}
        } }
        return Triple(b, w, i)
    }
    /** Deletes this app's monthly event log files only. Other app data remains. */
    @Synchronized fun deleteAllEventLogs(): Boolean {
        val files = context.filesDir.listFiles() ?: return false
        var ok = true
        for (f in files) if (f.isFile && namePattern.matches(f.name) && !f.delete()) ok = false
        return ok
    }
    companion object { private const val MAX_BYTES = 2L * 1024L * 1024L }
}
