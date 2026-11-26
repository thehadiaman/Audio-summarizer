package com.hadiaman.callsum.domain.model

/** A call recording imported into CallSum, plus its AI summary once one exists. */
data class CallRecording(
    val id: Long,
    val displayName: String,
    val localPath: String,
    val mimeType: String,
    val sizeBytes: Long,
    val durationMs: Long?,
    /** When the call happened (file timestamp when known, otherwise import time), epoch millis. */
    val recordedAt: Long,
    val importedAt: Long,
    val status: CallStatus,
    val errorMessage: String?,
    val summary: CallSummary?,
)

enum class CallStatus {
    /** Imported but not sent for summarization (auto-summarize is off). */
    NEW,

    /** Waiting for the background worker to pick it up. */
    QUEUED,

    /** Audio is being uploaded to Gemini. */
    UPLOADING,

    /** Gemini is transcribing and summarizing. */
    ANALYZING,
    DONE,
    FAILED,
    ;

    val isInProgress: Boolean get() = this == QUEUED || this == UPLOADING || this == ANALYZING
}
