package com.hadiaman.callsum.ui.util

import com.hadiaman.callsum.domain.model.CallSummary

/** Plain-text version of a summary for sharing to chat apps or email. */
fun CallSummary.toShareText(keyPointsLabel: String, actionItemsLabel: String, footer: String): String = buildString {
    appendLine(title)
    if (overview.isNotBlank()) {
        appendLine()
        appendLine(overview)
    }
    if (keyPoints.isNotEmpty()) {
        appendLine()
        appendLine(keyPointsLabel)
        keyPoints.forEach { appendLine("• $it") }
    }
    if (actionItems.isNotEmpty()) {
        appendLine()
        appendLine(actionItemsLabel)
        actionItems.forEach { item ->
            val details = listOfNotNull(item.owner, item.due).joinToString(", ")
            appendLine(if (details.isEmpty()) "☐ ${item.task}" else "☐ ${item.task} ($details)")
        }
    }
    appendLine()
    append("— $footer")
}
