package com.minor.app.ai

import com.minor.app.data.local.Prefs
import com.minor.app.data.remote.MinorApiClient
import com.minor.app.domain.model.ClassifierVerdict
import com.minor.app.domain.model.ContentCategory
import com.minor.app.domain.model.RiskLevel
import kotlinx.coroutines.flow.first
import org.json.JSONObject

/** Layer-2: NVIDIA NIM vision-language model via our proxy (keys stay server-side). */
class RemoteClassifier(
    private val api: MinorApiClient,
    private val prefs: Prefs,
    private val base64Provider: () -> String
) {
    suspend fun classify(imageBase64: String, hint: String = ""): ClassifierVerdict? {
        return runCatching {
            val base = prefs.apiBase.first().ifBlank { com.minor.app.BuildConfig.API_BASE_URL }
            val json = api.classifyAdvanced(imageBase64, hint, base)
            parseVerdict(json)
        }.getOrNull()
    }

    private fun parseVerdict(json: JSONObject): ClassifierVerdict {
        val unsafe = json.optBoolean("unsafe", false)
        val cat = when (json.optString("category").lowercase()) {
            "nudity" -> ContentCategory.NUDITY
            "sexual" -> ContentCategory.SEXUAL
            "violence" -> ContentCategory.VIOLENCE
            "drugs" -> ContentCategory.DRUGS
            "gambling" -> ContentCategory.GAMBLING
            else -> if (unsafe) ContentCategory.UNKNOWN else ContentCategory.SAFE
        }
        val risk = when {
            !unsafe -> RiskLevel.SAFE
            cat == ContentCategory.NUDITY || cat == ContentCategory.SEXUAL -> RiskLevel.BLOCK
            else -> RiskLevel.HIGH
        }
        return ClassifierVerdict(
            risk = risk, category = cat,
            confidence = json.optDouble("confidence", 0.8).toFloat(),
            reason = json.optString("reason"), onDevice = false
        )
    }
}
