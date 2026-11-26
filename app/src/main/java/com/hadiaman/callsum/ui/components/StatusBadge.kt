package com.hadiaman.callsum.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.hadiaman.callsum.R
import com.hadiaman.callsum.domain.model.CallRecording
import com.hadiaman.callsum.domain.model.CallStatus

/** Small pill showing work in progress or failure; nothing for finished calls. */
@Composable
fun StatusBadge(call: CallRecording, modifier: Modifier = Modifier) {
    val status = call.status
    if (status == CallStatus.DONE) return
    val failed = status == CallStatus.FAILED
    val retrying = status == CallStatus.QUEUED && call.errorMessage != null
    val label = when {
        retrying -> R.string.status_retrying
        else -> when (status) {
            CallStatus.NEW -> R.string.status_new
            CallStatus.QUEUED -> R.string.status_queued
            CallStatus.UPLOADING -> R.string.status_uploading
            CallStatus.ANALYZING -> R.string.status_analyzing
            CallStatus.FAILED -> R.string.status_failed
            CallStatus.DONE -> return
        }
    }
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = if (failed) colors.errorContainer else colors.secondaryContainer,
        contentColor = if (failed) colors.onErrorContainer else colors.onSecondaryContainer,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            when {
                failed -> Icon(Icons.Rounded.ErrorOutline, contentDescription = null, modifier = Modifier.size(14.dp))
                status.isInProgress -> CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 2.dp)
            }
            Text(stringResource(label), style = MaterialTheme.typography.labelMedium)
        }
    }
}
