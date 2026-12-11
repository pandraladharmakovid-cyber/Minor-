package com.minor.app.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.minor.app.ui.animations.AnimatedCounter

/** Dashboard stat card with rolling counter (blocks today, words blocked, intruders). */
@Composable
fun StatCard(title: String, value: Int, suffix: String, icon: ImageVector, modifier: Modifier = Modifier) {
    ElevatedCard(modifier = modifier.fillMaxWidth().height(120.dp), shape = RoundedCornerShape(24)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = title)
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.labelLarge)
            }
            AnimatedCounter(value, suffix)
        }
    }
}

/** Horizontal usage bar for screen-time screen (animated fill). */
@Composable
fun AppUsageRow(appName: String, minutes: Long, limit: Long?, modifier: Modifier = Modifier) {
    val fraction = if (limit != null && limit > 0) (minutes.toFloat() / limit).coerceIn(0f, 1f) else
        (minutes.toFloat() / 480f).coerceIn(0f, 1f)
    Column(modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(appName, style = MaterialTheme.typography.bodyMedium)
            Text(if (limit != null) "$minutes/$limit min" else "$minutes min",
                style = MaterialTheme.typography.bodyMedium,
                color = if (limit != null && minutes >= limit) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
        }
        Spacer(Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier.fillMaxWidth().height(10.dp),
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            color = if (limit != null && minutes >= limit) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.titleLarge, modifier = modifier.padding(vertical = 12.dp))
}
