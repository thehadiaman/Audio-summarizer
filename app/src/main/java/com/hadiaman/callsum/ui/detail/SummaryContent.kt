package com.hadiaman.callsum.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Circle
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hadiaman.callsum.R
import com.hadiaman.callsum.domain.model.CallSummary
import com.hadiaman.callsum.domain.model.Sentiment
import com.hadiaman.callsum.domain.model.TranscriptLine
import com.hadiaman.callsum.ui.util.Formatters
import com.hadiaman.callsum.ui.util.dominantTextDirection

private val ContentPadding = Modifier.padding(horizontal = 20.dp)

fun LazyListScope.summaryItems(summary: CallSummary) {
    item(key = "headline") {
        SelectionContainer {
            Text(
                summary.title,
                style = MaterialTheme.typography.headlineSmall.withDirectionOf(summary.title),
                modifier = ContentPadding.fillMaxWidth().padding(top = 16.dp),
            )
        }
    }
    item(key = "chips") {
        FlowRow(modifier = ContentPadding, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (summary.spokenLanguages.isNotEmpty()) {
                StaticChip(summary.spokenLanguages.joinToString(", ")) {
                    Icon(Icons.Rounded.Translate, null, Modifier.size(AssistChipDefaults.IconSize))
                }
            }
            StaticChip(stringResource(sentimentLabel(summary.sentiment))) {
                Icon(Icons.Rounded.Circle, null, Modifier.size(10.dp), tint = sentimentColor(summary.sentiment))
            }
        }
    }
    if (summary.overview.isNotBlank()) {
        section("overview", R.string.section_overview) {
            SelectionContainer {
                Text(
                    summary.overview,
                    style = MaterialTheme.typography.bodyLarge.withDirectionOf(summary.overview),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
    if (summary.keyPoints.isNotEmpty()) {
        section("key-points", R.string.section_key_points) {
            SelectionContainer {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    summary.keyPoints.forEach { point ->
                        Row {
                            Text("•", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
                            Text(
                                point,
                                style = MaterialTheme.typography.bodyLarge.withDirectionOf(point),
                                modifier = Modifier.fillMaxWidth().padding(start = 10.dp),
                            )
                        }
                    }
                }
            }
        }
    }
    if (summary.actionItems.isNotEmpty()) {
        section("action-items", R.string.section_action_items) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                summary.actionItems.forEach { item ->
                    Row {
                        Icon(
                            Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp).padding(top = 2.dp),
                        )
                        SelectionContainer(Modifier.padding(start = 10.dp)) {
                            Column {
                                Text(item.task, style = MaterialTheme.typography.bodyLarge)
                                val details = listOfNotNull(item.owner, item.due)
                                if (details.isNotEmpty()) {
                                    Text(
                                        details.joinToString(" · "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (summary.participants.isNotEmpty()) {
        section("participants", R.string.section_participants) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                summary.participants.forEach { person ->
                    StaticChip(person) { Icon(Icons.Rounded.Person, null, Modifier.size(AssistChipDefaults.IconSize)) }
                }
            }
        }
    }
    item(key = "footer") {
        Text(
            stringResource(R.string.summary_footer, summary.model, Formatters.dateTime(summary.createdAt)) +
                "\n" + stringResource(R.string.summary_in_language, summary.summaryLanguage),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = ContentPadding.padding(top = 24.dp, bottom = 32.dp),
        )
    }
}

fun LazyListScope.transcriptItems(
    transcript: List<TranscriptLine>,
    activeIndex: Int,
    onSeek: (Long) -> Unit,
) {
    item(key = "transcript-top") { Box(Modifier.padding(top = 8.dp)) }
    itemsIndexed(transcript, key = { index, _ -> "line-$index" }) { index, line ->
        TranscriptRow(line, speakerIndex(transcript, line.speaker), active = index == activeIndex, onSeek = onSeek)
    }
    item(key = "transcript-bottom") { Box(Modifier.padding(bottom = 32.dp)) }
}

@Composable
private fun TranscriptRow(line: TranscriptLine, speakerIndex: Int, active: Boolean, onSeek: (Long) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val accent = remember(speakerIndex, colors) {
        listOf(colors.primary, colors.tertiary, colors.secondary, colors.error)[speakerIndex % 4]
    }
    val startMs = Formatters.parseTimestamp(line.timestamp)
    Surface(
        color = if (active) colors.primaryContainer.copy(alpha = 0.6f) else Color.Transparent,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        onClick = { startMs?.let(onSeek) },
        enabled = startMs != null,
    ) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(shape = CircleShape, color = accent, modifier = Modifier.size(8.dp)) {}
                Text(line.speaker, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = accent)
                line.timestamp?.let {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                }
            }
            SelectionContainer(Modifier.fillMaxWidth()) {
                // Full width so right-to-left lines align to the right edge.
                Text(
                    line.text,
                    style = MaterialTheme.typography.bodyLarge.withDirectionOf(line.text),
                    modifier = Modifier.fillMaxWidth().padding(start = 16.dp, top = 2.dp),
                )
            }
        }
    }
}

private fun TextStyle.withDirectionOf(text: String) = copy(textDirection = dominantTextDirection(text))

/** Stable colour per speaker: index in order of first appearance. */
private fun speakerIndex(transcript: List<TranscriptLine>, speaker: String): Int =
    transcript.asSequence().map { it.speaker }.distinct().indexOf(speaker).coerceAtLeast(0)

/** Index of the line being played: the last one whose timestamp is at or before [positionMs]. */
fun activeLineIndex(transcript: List<TranscriptLine>, positionMs: Long): Int =
    transcript.indexOfLast { line -> Formatters.parseTimestamp(line.timestamp)?.let { it <= positionMs } == true }

private fun LazyListScope.section(key: String, title: Int, content: @Composable () -> Unit) {
    item(key = key) {
        Column(ContentPadding.padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            content()
        }
    }
}

@Composable
private fun StaticChip(label: String, icon: @Composable () -> Unit) {
    AssistChip(onClick = {}, label = { Text(label) }, leadingIcon = icon, enabled = true)
}

private fun sentimentLabel(sentiment: Sentiment) = when (sentiment) {
    Sentiment.POSITIVE -> R.string.sentiment_positive
    Sentiment.NEUTRAL -> R.string.sentiment_neutral
    Sentiment.NEGATIVE -> R.string.sentiment_negative
    Sentiment.MIXED -> R.string.sentiment_mixed
}

@Composable
private fun sentimentColor(sentiment: Sentiment): Color = when (sentiment) {
    Sentiment.POSITIVE -> MaterialTheme.colorScheme.primary
    Sentiment.NEGATIVE -> MaterialTheme.colorScheme.error
    Sentiment.MIXED -> MaterialTheme.colorScheme.tertiary
    Sentiment.NEUTRAL -> MaterialTheme.colorScheme.outline
}
