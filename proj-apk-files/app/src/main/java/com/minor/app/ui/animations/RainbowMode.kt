package com.minor.app.ui.animations

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private val RainbowColors = listOf(
    Color(0xFFFF6EC7), Color(0xFFFFD166), Color(0xFF00E5CC),
    Color(0xFF74B9FF), Color(0xFF7C4DFF), Color(0xFFFF6B6B)
)

/**
 * CHILD MODE ON → the whole screen becomes a living rainbow:
 * a rotating sweep-gradient wash + gently floating sparkle particles.
 */
@Composable
fun RainbowModeOverlay(modifier: Modifier = Modifier, alpha: Float = 0.22f) {
    val transition = rememberInfiniteTransition(label = "rainbow")
    val sweep by transition.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(6000, easing = LinearEasing), RepeatMode.Restart),
        label = "sweep"
    )
    val twinkle by transition.animateFloat(
        initialValue = 0.5f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse),
        label = "twinkle"
    )
    val seeds = remember { List(24) { Triple(Random.nextFloat(), Random.nextFloat(), Random.nextFloat() * 6.28f) } }

    Canvas(modifier.fillMaxSize()) {
        // rotating rainbow wash
        drawRect(
            brush = Brush.sweepGradient(colors = RainbowColors, center = Offset(size.width / 2f, size.height / 2f)),
            alpha = alpha
        )
        // floating sparkles orbiting slowly
        val t = sweep * 0.01f
        seeds.forEachIndexed { i, (fx, fy, phase) ->
            val x = (fx * size.width + 40 * sin(t + phase)).toFloat()
            val y = (fy * size.height + 30 * cos(t * 0.8f + phase)).toFloat()
            drawCircle(
                color = RainbowColors[i % RainbowColors.size].copy(alpha = 0.5f * twinkle),
                radius = 5f + (i % 4) * 2f,
                center = Offset(x, y)
            )
        }
    }
}
