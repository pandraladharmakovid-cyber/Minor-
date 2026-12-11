package com.minor.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// MINOR playful palette
val MinorPurple = Color(0xFF7C4DFF)
val MinorTeal = Color(0xFF00E5CC)
val MinorPink = Color(0xFFFF6EC7)
val MinorSun = Color(0xFFFFD166)
val MinorCoral = Color(0xFFFF6B6B)
val MinorSky = Color(0xFF74B9FF)
val MinorNight = Color(0xFF0F1030)
val MinorCloud = Color(0xFFF6F7FF)

private val ParentColors = darkColorScheme(
    primary = MinorPurple,
    secondary = MinorTeal,
    tertiary = MinorPink,
    background = MinorNight,
    surface = Color(0xFF1A1B4B),
    onPrimary = Color.White,
    onBackground = Color.White,
    onSurface = Color.White
)

private val ChildColors = lightColorScheme(
    primary = MinorPurple,
    secondary = MinorSun,
    tertiary = MinorCoral,
    background = MinorCloud,
    surface = Color.White,
    onPrimary = Color.White,
    onBackground = Color(0xFF2D2A55),
    onSurface = Color(0xFF2D2A55)
)

@Composable
fun MinorTheme(parentMode: Boolean = true, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (parentMode) ParentColors else ChildColors,
        content = content
    )
}
