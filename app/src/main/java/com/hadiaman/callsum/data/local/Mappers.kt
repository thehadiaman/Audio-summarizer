package com.hadiaman.callsum.data.local

import com.hadiaman.callsum.domain.model.CallRecording
import com.hadiaman.callsum.domain.model.CallSummary

fun CallWithSummary.toDomain(): CallRecording = CallRecording(
    id = call.id,
    displayName = call.displayName,
    localPath = call.localPath,
    mimeType = call.mimeType,
    sizeBytes = call.sizeBytes,
    durationMs = call.durationMs,
    recordedAt = call.recordedAt,
    importedAt = call.importedAt,
    status = call.status,
    errorMessage = call.errorMessage,
    summary = summary?.toDomain(),
)

fun SummaryEntity.toDomain(): CallSummary = CallSummary(
    title = title,
    overview = overview,
    keyPoints = keyPoints,
    actionItems = actionItems,
    participants = participants,
    spokenLanguages = spokenLanguages,
    sentiment = sentiment,
    transcript = transcript,
    model = model,
    summaryLanguage = summaryLanguage,
    createdAt = createdAt,
)

fun CallSummary.toEntity(callId: Long): SummaryEntity = SummaryEntity(
    callId = callId,
    title = title,
    overview = overview,
    keyPoints = keyPoints,
    actionItems = actionItems,
    participants = participants,
    spokenLanguages = spokenLanguages,
    sentiment = sentiment,
    transcript = transcript,
    model = model,
    summaryLanguage = summaryLanguage,
    createdAt = createdAt,
)

/** Escapes LIKE wildcards so a search for "50%" matches literally (paired with ESCAPE '\' in SQL). */
fun String.escapeForLike(): String =
    replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
