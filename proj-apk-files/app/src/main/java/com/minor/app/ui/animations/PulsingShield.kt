package com.minor.app.ui.animations

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Shield
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

/** The protection status shield — breathes (pulse rings) while active. */
@Composable
fun PulsingShield(active: Boolean, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "shield")
    val pulse by transition.animateFloat(
        initialValue = 0.9f, targetValue = 1.12f,
        animationSpec = infiniteRepeatable(tween(1200), RepeatMode.Reverse),
        label = "pulse"
    )
    val ring by transition.animateFloat(
        initialValue = 0.4f, targetValue = 1.6f,
        animationSpec = infiniteRepeatable(tween(1800), RepeatMode.Restart),
        label = "ring"
    )
    Box(modifier.size(120.dp), contentAlignment = Alignment.Center) {
        Surface(
            modifier.size((96 * ring).dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary.copy(alpha = if (active) 0.15f else 0.05f)
        ) {}
        Icon(
            Icons.Default.Shield,
            contentDescription = "protection",
            modifier = Modifier.size(56.dp).graphicsLayer {
                scaleX = if (active) pulse else 0.9f
                scaleY = if (active) pulse else 0.9f
                alpha = if (active) 1f else 0.4f
            },
            tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        )
    }
}
