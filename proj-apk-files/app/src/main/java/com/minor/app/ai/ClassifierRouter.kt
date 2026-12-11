package com.minor.app.ai

import android.graphics.Bitmap
import com.minor.app.data.local.Prefs
import com.minor.app.data.remote.MinorApiClient
import com.minor.app.domain.model.ClassifierVerdict
import com.minor.app.domain.model.ContentCategory
import com.minor.app.domain.model.RiskLevel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

/** Screen image processing is offline only. Unknown means unavailable, not safe. */
class ClassifierRouter(
    private val local: ContentClassifier,
    @Suppress("unused") private val api: MinorApiClient,
    private val prefs: Prefs
) {
    @Suppress("UNUSED_PARAMETER")
    suspend fun classify(bitmap: Bitmap, base64Of: (Bitmap) -> String): ClassifierVerdict {
        val sensitivity = prefs.sensitivity.first()
        val verdict = try {
            if (!local.isAvailable) null
            else if (local is TFLiteNsfwClassifier) local.classify(bitmap, sensitivity)
            else local.classifyBitmap(bitmap)
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { null }
        return verdict ?: ClassifierVerdict(RiskLevel.MEDIUM, ContentCategory.UNKNOWN, 0f,
            "On-device image classifier unavailable")
    }
}
