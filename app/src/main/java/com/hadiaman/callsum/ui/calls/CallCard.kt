package com.hadiaman.callsum.ui.calls

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hadiaman.callsum.R
import com.hadiaman.callsum.domain.model.CallRecording
import com.hadiaman.callsum.domain.model.CallStatus
import com.hadiaman.callsum.ui.components.Avatar
import com.hadiaman.callsum.ui.components.StatusBadge
import com.hadiaman.callsum.ui.util.Formatters

@Composable
fun CallCard(
    call: CallRecording,
    onClick: () -> Unit,
    onSummarize: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val summary = call.summary
    ElevatedCard(onClick = onClick, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Avatar(call.displayName)
                Column(Modifier.weight(1f)) {
                    Text(
                        summary?.title ?: call.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val meta = listOfNotNull(
                        call.displayName.takeIf { summary != null },
                        Formatters.time(call.recordedAt),
                        call.durationMs?.let(Formatters::duration),
                    ).joinToString(" · ")
                    Text(
                        meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                StatusBadge(call)
            }

            if (summary != null && summary.overview.isNotBlank()) {
                Text(
                    summary.overview,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            when (call.status) {
                CallStatus.FAILED -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        call.errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onSummarize) { Text(stringResource(R.string.retry)) }
                }
                CallStatus.NEW -> FilledTonalButton(onClick = onSummarize) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(stringResource(R.string.summarise), modifier = Modifier.padding(start = 8.dp))
                }
                else -> Unit
            }

            if (summary != null) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    if (summary.spokenLanguages.isNotEmpty()) {
                        MetaLabel(Icons.Rounded.Translate, summary.spokenLanguages.joinToString(", "))
                    }
                    if (summary.actionItems.isNotEmpty()) {
                        MetaLabel(
                            Icons.Rounded.TaskAlt,
                            pluralStringResource(R.plurals.action_item_count, summary.actionItems.size, summary.actionItems.size),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetaLabel(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
        Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
