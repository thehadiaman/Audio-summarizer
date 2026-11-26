package com.hadiaman.callsum.data.local

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.hadiaman.callsum.domain.model.ActionItem
import com.hadiaman.callsum.domain.model.CallStatus
import com.hadiaman.callsum.domain.model.Sentiment
import com.hadiaman.callsum.domain.model.TranscriptLine

@Entity(
    tableName = "calls",
    indices = [
        // SHA-256 of the audio: the same recording shared twice (or found again by auto-import) is stored once.
        Index(value = ["content_hash"], unique = true),
        Index(value = ["source_uri"]),
    ],
)
data class CallEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "display_name") val displayName: String,
    @ColumnInfo(name = "source_uri") val sourceUri: String?,
    @ColumnInfo(name = "content_hash") val contentHash: String,
    @ColumnInfo(name = "local_path") val localPath: String,
    @ColumnInfo(name = "mime_type") val mimeType: String,
    @ColumnInfo(name = "size_bytes") val sizeBytes: Long,
    @ColumnInfo(name = "duration_ms") val durationMs: Long?,
    @ColumnInfo(name = "recorded_at") val recordedAt: Long,
    @ColumnInfo(name = "imported_at") val importedAt: Long,
    val status: CallStatus,
    @ColumnInfo(name = "error_message") val errorMessage: String? = null,
    /** Gemini Files API URI, reused on retries until it expires (files live for 48h). */
    @ColumnInfo(name = "remote_file_uri") val remoteFileUri: String? = null,
    @ColumnInfo(name = "remote_file_expires_at") val remoteFileExpiresAt: Long? = null,
)

@Entity(
    tableName = "summaries",
    foreignKeys = [
        ForeignKey(
            entity = CallEntity::class,
            parentColumns = ["id"],
            childColumns = ["call_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class SummaryEntity(
    @PrimaryKey @ColumnInfo(name = "call_id") val callId: Long,
    val title: String,
    val overview: String,
    @ColumnInfo(name = "key_points") val keyPoints: List<String>,
    @ColumnInfo(name = "action_items") val actionItems: List<ActionItem>,
    val participants: List<String>,
    @ColumnInfo(name = "spoken_languages") val spokenLanguages: List<String>,
    val sentiment: Sentiment,
    val transcript: List<TranscriptLine>,
    val model: String,
    @ColumnInfo(name = "summary_language") val summaryLanguage: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

/**
 * Documents the folder scanner has already handled. Kept separately from calls so a call the user
 * deleted is not imported again on the next scan.
 */
@Entity(tableName = "seen_sources")
data class SeenSourceEntity(
    @PrimaryKey val uri: String,
    @ColumnInfo(name = "seen_at") val seenAt: Long,
)

data class CallWithSummary(
    @Embedded val call: CallEntity,
    @Relation(parentColumn = "id", entityColumn = "call_id")
    val summary: SummaryEntity?,
)
