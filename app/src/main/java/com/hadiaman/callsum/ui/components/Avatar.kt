package com.hadiaman.callsum.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Initial of the contact, or a phone icon when the name is a number. */
@Composable
fun Avatar(name: String, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    val initial = name.firstOrNull { it.isLetter() }?.uppercase()
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.tertiaryContainer, modifier = modifier.size(size)) {
        Box(contentAlignment = Alignment.Center) {
            if (initial != null) {
                Text(initial, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onTertiaryContainer)
            } else {
                Icon(Icons.Rounded.Call, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
            }
        }
    }
}
