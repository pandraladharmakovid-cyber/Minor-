package com.minor.app.ui.animations

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlin.math.sin

/** Soft, brief cloud drift over the already-visible destination; no blocking backdrop. */
@Composable
fun CloudTransition(modifier: Modifier = Modifier, onFinished: () -> Unit = {}) {
    val progress = remember { Animatable(0f) }
    val callback = rememberUpdatedState(onFinished)
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(durationMillis = 650, easing = FastOutSlowInEasing))
        callback.value()
    }
    Canvas(modifier.fillMaxSize()) {
        val p = progress.value.coerceIn(0f, 1f)
        val visibility = sin(Math.PI.toFloat() * p).coerceIn(0f, 1f)
        if (visibility > 0f) {
            // A light lavender tint and five groups of overlapping, soft cloud shapes.
            drawRect(brush = Brush.verticalGradient(listOf(
                Color(0xFFE7E1FF).copy(alpha = 0.24f * visibility),
                Color(0xFFF6F2FF).copy(alpha = 0.08f * visibility),
                Color.Transparent
            )))
            val w = size.width
            val h = size.height
            val r = (w * 0.115f).coerceAtLeast(36.dp.toPx())
            for (i in 0 until 5) {
                val direction = if (i % 2 == 0) 1f else -1f
                val x = w * (0.13f + (i % 3) * 0.36f) + direction * (p - 0.5f) * w * 0.20f
                val y = h * (0.13f + i * 0.17f)
                val c = Color(0xFFFFFCFF).copy(alpha = 0.48f * visibility)
                drawOval(c, topLeft = Offset(x - r * 1.5f, y), size = Size(r * 3f, r * 0.84f))
                drawCircle(c, radius = r * 0.72f, center = Offset(x - r * 0.62f, y + r * 0.22f))
                drawCircle(c, radius = r, center = Offset(x, y))
                drawCircle(c, radius = r * 0.68f, center = Offset(x + r * 0.70f, y + r * 0.24f))
            }
        }
    }
}
