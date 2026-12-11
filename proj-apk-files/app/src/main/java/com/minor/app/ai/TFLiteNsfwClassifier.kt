package com.minor.app.ai

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.minor.app.domain.model.ClassifierVerdict
import com.minor.app.domain.model.ContentCategory
import com.minor.app.domain.model.RiskLevel
import org.tensorflow.lite.DataType
import org.tensorflow.lite.Interpreter
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest

/**
 * On-device MobileNet NSFW image classifier with multi-region scanning so YouTube top-player videos,
 * Instagram feed posts, and fullscreen Reels/Shorts are accurately classified without aspect-ratio dilution.
 */
class TFLiteNsfwClassifier(context: Context) : ContentClassifier {
    private val lock = Any()
    private var interpreter: Interpreter? = null
    private val inputBuffer = ByteBuffer.allocateDirect(224 * 224 * 3 * 4).order(ByteOrder.nativeOrder())
    private val pixelScratch = IntArray(224 * 224)

    init {
        try {
            val bytes = context.assets.open("models/nsfw_model.tflite").use { it.readBytes() }
            require(bytes.size in 1..15_000_000) { "Invalid model size" }
            val sha256 = MessageDigest.getInstance("SHA-256").digest(bytes)
                .joinToString("") { "%02x".format(it.toInt() and 255) }
            require(sha256 == EXPECTED_SHA256) { "Unexpected model file" }
            val model = ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder())
            model.put(bytes); model.rewind()
            val instance = Interpreter(model, Interpreter.Options().apply { numThreads = 2 })
            try {
                require(instance.inputTensorCount == 1 && instance.outputTensorCount == 1)
                val input = instance.getInputTensor(0)
                val output = instance.getOutputTensor(0)
                require(input.dataType() == DataType.FLOAT32 && input.shape().contentEquals(intArrayOf(1, 224, 224, 3)))
                require(output.dataType() == DataType.FLOAT32 && output.shape().contentEquals(intArrayOf(1, 2)))
                interpreter = instance
            } catch (e: Exception) { instance.close(); throw e }
        } catch (e: Exception) { Log.e("MinorVision", "Model could not be initialized", e) }
    }

    private companion object {
        const val EXPECTED_SHA256 = "eb3b446a6a8c1a73998a76011b97cfc67bc01084c63ee195c774e71344a66442"
    }

    override val isAvailable: Boolean get() = interpreter != null
    override suspend fun classifyBitmap(bitmap: Bitmap): ClassifierVerdict? = classify(bitmap, 60)

    private fun inferSingle(model: Interpreter, region: Bitmap): Pair<Float, Float>? {
        var scaled: Bitmap? = null
        return try {
            scaled = if (region.width == 224 && region.height == 224) region
                     else Bitmap.createScaledBitmap(region, 224, 224, true)
            scaled.getPixels(pixelScratch, 0, 224, 0, 0, 224, 224)
            inputBuffer.rewind()
            for (p in pixelScratch) {
                inputBuffer.putFloat(((p and 255) - 104).toFloat())
                inputBuffer.putFloat((((p shr 8) and 255) - 117).toFloat())
                inputBuffer.putFloat((((p shr 16) and 255) - 123).toFloat())
            }
            inputBuffer.rewind()
            val output = Array(1) { FloatArray(2) }
            model.run(inputBuffer, output)
            output[0][0] to output[0][1]
        } finally {
            if (scaled != null && scaled !== region && !scaled.isRecycled) scaled.recycle()
        }
    }

    fun classify(bitmap: Bitmap, sensitivity: Int): ClassifierVerdict? = synchronized(lock) {
        val model = interpreter ?: return@synchronized null
        try {
            require(bitmap.width > 0 && bitmap.height > 0 && !bitmap.isRecycled)
            var bestPair = inferSingle(model, bitmap) ?: return@synchronized null
            var bestLevel = VisionPolicy.decide(bestPair.first, bestPair.second, sensitivity)

            // On portrait screens (YouTube top player, Instagram feed posts/Reels), also inspect
            // the top video player region and center feed region so UI chrome doesn't dilute NSFW frames.
            val w = bitmap.width
            val h = bitmap.height
            if (bestLevel != VisionPolicy.Level.BLOCK && bestLevel != VisionPolicy.Level.HIGH && h > (w * 5) / 4 && w >= 120 && h >= 200) {
                // Region A: Top video player (YouTube portrait player sits in upper ~40%)
                val topY = (h * 0.05f).toInt().coerceIn(0, h - 1)
                val topH = (h * 0.38f).toInt().coerceIn(60, h - topY)
                var cropTop: Bitmap? = null
                try {
                    cropTop = Bitmap.createBitmap(bitmap, 0, topY, w, topH)
                    inferSingle(model, cropTop)?.let { pair ->
                        val lvl = VisionPolicy.decide(pair.first, pair.second, sensitivity)
                        // v4 accuracy fix: a crop alone may only raise the verdict when it is
                        // unambiguously explicit (BLOCK), or when the full frame already shows
                        // at least MEDIUM signal. This stops marginal crop scores on ordinary
                        // reels/shorts from blocking safe content.
                        val cropMayRaise = lvl == VisionPolicy.Level.BLOCK ||
                            bestLevel == VisionPolicy.Level.MEDIUM
                        if (cropMayRaise && (lvl.ordinal > bestLevel.ordinal ||
                            (lvl == bestLevel && pair.second > bestPair.second))) {
                            bestPair = pair
                            bestLevel = lvl
                        }
                    }
                } finally {
                    if (cropTop != null && cropTop !== bitmap && !cropTop.isRecycled) cropTop.recycle()
                }

                // Region B: Center post square (Instagram feed post / Reel center)
                if (bestLevel != VisionPolicy.Level.BLOCK && bestLevel != VisionPolicy.Level.HIGH) {
                    val side = minOf(w, (h * 0.55f).toInt()).coerceAtLeast(60)
                    val midY = ((h - side) / 2).coerceIn(0, h - side)
                    val midX = ((w - side) / 2).coerceIn(0, w - side)
                    var cropMid: Bitmap? = null
                    try {
                        cropMid = Bitmap.createBitmap(bitmap, midX, midY, side, side)
                        inferSingle(model, cropMid)?.let { pair ->
                            val lvl = VisionPolicy.decide(pair.first, pair.second, sensitivity)
                            // v4 accuracy fix: same gating as the top crop (see above).
                            val cropMayRaise = lvl == VisionPolicy.Level.BLOCK ||
                                bestLevel == VisionPolicy.Level.MEDIUM
                            if (cropMayRaise && (lvl.ordinal > bestLevel.ordinal ||
                                (lvl == bestLevel && pair.second > bestPair.second))) {
                                bestPair = pair
                                bestLevel = lvl
                            }
                        }
                    } finally {
                        if (cropMid != null && cropMid !== bitmap && !cropMid.isRecycled) cropMid.recycle()
                    }
                }
            }

            if (bestLevel == VisionPolicy.Level.UNKNOWN) return@synchronized null
            val safe = bestPair.first
            val unsafe = bestPair.second
            val confidence = unsafe / (safe + unsafe)
            when (bestLevel) {
                VisionPolicy.Level.BLOCK -> ClassifierVerdict(RiskLevel.BLOCK, ContentCategory.NUDITY, confidence, "Explicit visual content detected")
                VisionPolicy.Level.HIGH -> ClassifierVerdict(RiskLevel.HIGH, ContentCategory.SEXUAL, confidence, "Sensitive visual content detected")
                VisionPolicy.Level.MEDIUM -> ClassifierVerdict(RiskLevel.MEDIUM, ContentCategory.UNKNOWN, confidence, "Borderline visual content")
                VisionPolicy.Level.SAFE -> ClassifierVerdict(RiskLevel.SAFE, ContentCategory.SAFE, 1f - confidence, "Safe screen")
                VisionPolicy.Level.UNKNOWN -> null
            }
        } catch (e: Exception) {
            Log.e("MinorVision", "Inference failed", e); null
        }
    }
}
