package com.minor.app.ai

import com.minor.app.domain.model.ClassifierVerdict

/** Strategy interface — enables swapping/adding models without touching callers. */
interface ContentClassifier {
    val isAvailable: Boolean
    suspend fun classifyBitmap(bitmap: android.graphics.Bitmap): ClassifierVerdict?
}
