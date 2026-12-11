package com.minor.app.data.remote

import com.minor.app.data.local.Prefs
import org.json.JSONObject

/** Cloud endpoints are deliberately disabled until explicit consent, authentication,
 * quotas and a security review are implemented. Keys never belong in the app. */
class MinorApiClient(@Suppress("unused") private val prefs: Prefs) {
    @Suppress("UNUSED_PARAMETER")
    suspend fun classifyAdvanced(imageBase64: String, hint: String, fallback: String): JSONObject = disabled()
    @Suppress("UNUSED_PARAMETER")
    suspend fun checkText(text: String, fallback: String): JSONObject = disabled()
    @Suppress("UNUSED_PARAMETER")
    suspend fun weeklyReport(eventsJson: String, fallback: String): JSONObject = disabled()
    private fun disabled(): Nothing = throw IllegalStateException("Remote AI is disabled pending privacy and security review")
    class ApiException(val code: Int, message: String) : Exception(message)
}
