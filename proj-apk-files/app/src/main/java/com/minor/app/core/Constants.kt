package com.minor.app.core

object Constants {
    const val PREFS_NAME = "minor_prefs"
    const val DEFAULT_SENSITIVITY = 60
    const val DEFAULT_DAILY_LIMIT_MIN = 180
    const val SCREENSHOT_SAMPLE_MIN_MS = 3000L      // screenshot throttle for video frames
    const val TEXT_EVENT_THROTTLE_MS = 700L         // text-change throttle
    const val EYE_DISTANCE_WARN_CM = 30f            // calibrated heuristic
    const val EAR_WARN_MINUTES = 45L
    const val MAX_EVENT_LOG_MB = 8L                 // per-month log rotation cap
}
