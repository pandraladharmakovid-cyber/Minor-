package com.minor.app.domain.model

/** Protection severity levels used across AI + UI layers */
enum class RiskLevel(val score: Int) { SAFE(0), LOW(1), MEDIUM(2), HIGH(3), BLOCK(4) }

enum class ContentCategory { SAFE, NUDITY, SEXUAL, VIOLENCE, GAMBLING, DRUGS, PROFANITY, UNKNOWN }

/** One protection event (block / warn / intrusion) recorded in the guardian log */
data class ProtectionEvent(
    val id: Long = System.currentTimeMillis(),
    val timestamp: Long = System.currentTimeMillis(),
    val sourceApp: String,
    val type: EventType,
    val category: ContentCategory = ContentCategory.SAFE,
    val detail: String = "",
    val risk: RiskLevel = RiskLevel.SAFE
)

enum class EventType { IMAGE_BLURRED, VIDEO_PAUSED, WORD_BLOCKED, TIME_LIMIT, INTRUDER, EYE_WARNING, EAR_WARNING, INFO }

/** Verdict from any classifier (on-device or remote) */
data class ClassifierVerdict(
    val risk: RiskLevel,
    val category: ContentCategory,
    val confidence: Float,
    val reason: String = "",
    val onDevice: Boolean = true
)

data class WordHit(val word: String, val language: String, val severity: Int, val position: Int)

/** App usage snapshot */
data class AppUsage(val packageName: String, val appName: String, val minutesToday: Long, val limitMinutes: Long? = null) {
    val overLimit: Boolean get() = limitMinutes != null && minutesToday >= limitMinutes
}

data class ChildProfile(
    val id: String,
    val name: String,
    val isChild: Boolean,
    val sensitivity: Int = 60,   // 0..100 — higher blocks more aggressively
    val dailyLimitMin: Int = 180
)
