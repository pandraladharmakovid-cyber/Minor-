package com.minor.app.ui.animations

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

/**
 * Parent scrolls → items flow in one after another (fade + rise + slight tilt).
 * Wrap any composable; pass index for the stagger delay.
 */
@Composable
fun StaggeredEntry(index: Int, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    var played by remember { mutableStateOf(false) }
    val anim = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay((index * 70L).coerceAtMost(600L))
        anim.animateTo(1f, tween(500))
        played = true
    }
    Box(modifier.graphicsLayer {
        val v = anim.value
        alpha = v
        translationY = (1f - v) * 60f
        rotationX = (1f - v) * 6f
    }) { content() }
}
