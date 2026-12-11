package com.minor.app.ui.animations

import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier

/** Numbers that roll up like a slot machine (screen-time stats, blocks today…). */
@Composable
fun AnimatedCounter(value: Int, suffix: String = "", modifier: Modifier = Modifier) {
    val animated by animateIntAsState(targetValue = value, animationSpec = tween(900), label = "counter")
    Text(text = "$animated$suffix", style = MaterialTheme.typography.headlineMedium, modifier = modifier)
}
