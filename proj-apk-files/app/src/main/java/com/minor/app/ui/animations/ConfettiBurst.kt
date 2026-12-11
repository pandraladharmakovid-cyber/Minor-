package com.minor.app.ui.animations

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private val PartyColors = listOf(
    Color(0xFFFF6EC7), Color(0xFFFFD166), Color(0xFF00E5CC), Color(0xFF74B9FF), Color(0xFF7C4DFF)
)

/** Celebration confetti burst — fires when a limit is saved / protection first enabled. */
@Composable
fun ConfettiBurst(trigger: Int, modifier: Modifier = Modifier) {
    val progress = remember { Animatable(1f) }
    val particles = remember(trigger) {
        List(60) {
            Triple(
                Random.nextFloat() * 2f * Math.PI.toFloat() - Math.PI.toFloat(),
                Random.nextFloat().coerceAtLeast(0.35f),
                PartyColors[Random.nextInt(PartyColors.size)]
            )
        }
    }
    LaunchedEffect(trigger) {
        if (trigger > 0) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(1200))
        }
    }
    Canvas(modifier.fillMaxSize()) {
        val p = progress.value
        if (p >= 1f) return@Canvas
        particles.forEach { (angle, speed, color) ->
            val dist = p * speed * size.height * 0.8f
            val x = size.width / 2 + cos(angle) * dist
            val y = size.height / 2 + sin(angle) * dist + p * p * size.height * 0.35f // gravity
            drawCircle(color.copy(alpha = 1f - p), radius = 6f + 6f * (1f - p), center = Offset(x, y))
        }
    }
}
