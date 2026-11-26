package com.hadiaman.callsum.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.hadiaman.callsum.domain.model.CallStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface CallDao {

    /** Newest first. [query] must already be LIKE-escaped; it matches names, summaries and transcripts. */
    @Transaction
    @Query(
        """
        SELECT c.* FROM calls c
        LEFT JOIN summaries s ON s.call_id = c.id
        WHERE :query = ''
           OR c.display_name LIKE '%' || :query || '%' ESCAPE '\'
           OR s.title LIKE '%' || :query || '%' ESCAPE '\'
           OR s.overview LIKE '%' || :query || '%' ESCAPE '\'
           OR s.participants LIKE '%' || :query || '%' ESCAPE '\'
           OR s.transcript LIKE '%' || :query || '%' ESCAPE '\'
        ORDER BY c.recorded_at DESC
        """,
    )
    fun observeCalls(query: String): Flow<List<CallWithSummary>>

    @Transaction
    @Query("SELECT * FROM calls WHERE id = :id")
    fun observeCall(id: Long): Flow<CallWithSummary?>

    @Transaction
    @Query("SELECT * FROM calls WHERE id = :id")
    suspend fun getCall(id: Long): CallWithSummary?

    @Query("SELECT id FROM calls WHERE content_hash = :hash")
    suspend fun findIdByHash(hash: String): Long?

    @Query("SELECT EXISTS(SELECT 1 FROM seen_sources WHERE uri = :uri)")
    suspend fun isSourceSeen(uri: String): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun markSourceSeen(source: SeenSourceEntity)

    /** Returns the new row id, or -1 if a call with the same content hash already exists. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(call: CallEntity): Long

    @Query("UPDATE calls SET status = :status, error_message = :error WHERE id = :id")
    suspend fun updateStatus(id: Long, status: CallStatus, error: String?)

    @Query("UPDATE calls SET remote_file_uri = :uri, remote_file_expires_at = :expiresAt WHERE id = :id")
    suspend fun updateRemoteFile(id: Long, uri: String?, expiresAt: Long?)

    @Query("UPDATE calls SET duration_ms = :durationMs WHERE id = :id")
    suspend fun updateDuration(id: Long, durationMs: Long)

    @Upsert
    suspend fun upsertSummary(summary: SummaryEntity)

    @Query("DELETE FROM calls WHERE id = :id")
    suspend fun delete(id: Long)
}
