package com.hadiaman.callsum.data.repository

import com.hadiaman.callsum.data.local.CallDao
import com.hadiaman.callsum.data.local.CallEntity
import com.hadiaman.callsum.data.local.SeenSourceEntity
import com.hadiaman.callsum.data.local.escapeForLike
import com.hadiaman.callsum.data.local.toDomain
import com.hadiaman.callsum.data.local.toEntity
import com.hadiaman.callsum.domain.model.CallRecording
import com.hadiaman.callsum.domain.model.CallStatus
import com.hadiaman.callsum.domain.model.CallSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

/** Audio already copied into app storage, ready to be registered as a call. */
data class NewCall(
    val displayName: String,
    val sourceUri: String?,
    val contentHash: String,
    val localPath: String,
    val mimeType: String,
    val sizeBytes: Long,
    val durationMs: Long?,
    val recordedAt: Long?,
    val status: CallStatus,
)

sealed interface AddCallResult {
    val id: Long

    data class Added(override val id: Long) : AddCallResult

    /** The same audio was imported before; nothing new was stored. */
    data class Duplicate(override val id: Long) : AddCallResult
}

data class RemoteFile(val uri: String, val expiresAt: Long)

interface CallRepository {
    fun observeCalls(query: String = ""): Flow<List<CallRecording>>
    fun observeCall(id: Long): Flow<CallRecording?>
    suspend fun getCall(id: Long): CallRecording?
    suspend fun findByHash(hash: String): Long?
    suspend fun addCall(call: NewCall): AddCallResult
    /** Whether the folder scanner already handled this document (even if its call was later deleted). */
    suspend fun isKnownSource(uri: String): Boolean
    suspend fun markSourceSeen(uri: String)
    suspend fun setStatus(id: Long, status: CallStatus, error: String? = null)
    suspend fun setDuration(id: Long, durationMs: Long)

    /** A previously uploaded Gemini file that is still valid, if any. */
    suspend fun reusableRemoteFile(id: Long): RemoteFile?
    suspend fun setRemoteFile(id: Long, file: RemoteFile?)
    suspend fun saveSummary(id: Long, summary: CallSummary)

    /** Deletes the call, its summary and its local audio file. */
    suspend fun delete(id: Long)
}

@Singleton
class DefaultCallRepository @Inject constructor(
    private val dao: CallDao,
    private val clock: Clock,
) : CallRepository {

    override fun observeCalls(query: String): Flow<List<CallRecording>> =
        dao.observeCalls(query.trim().escapeForLike()).map { rows -> rows.map { it.toDomain() } }

    override fun observeCall(id: Long): Flow<CallRecording?> =
        dao.observeCall(id).map { it?.toDomain() }

    override suspend fun getCall(id: Long): CallRecording? = dao.getCall(id)?.toDomain()

    override suspend fun findByHash(hash: String): Long? = dao.findIdByHash(hash)

    override suspend fun addCall(call: NewCall): AddCallResult {
        val now = clock.millis()
        val id = dao.insert(
            CallEntity(
                displayName = call.displayName,
                sourceUri = call.sourceUri,
                contentHash = call.contentHash,
                localPath = call.localPath,
                mimeType = call.mimeType,
                sizeBytes = call.sizeBytes,
                durationMs = call.durationMs,
                recordedAt = call.recordedAt ?: now,
                importedAt = now,
                status = call.status,
            ),
        )
        return if (id == -1L) {
            AddCallResult.Duplicate(checkNotNull(dao.findIdByHash(call.contentHash)))
        } else {
            AddCallResult.Added(id)
        }
    }

    override suspend fun isKnownSource(uri: String): Boolean = dao.isSourceSeen(uri)

    override suspend fun markSourceSeen(uri: String) = dao.markSourceSeen(SeenSourceEntity(uri, clock.millis()))

    override suspend fun setStatus(id: Long, status: CallStatus, error: String?) =
        dao.updateStatus(id, status, error)

    override suspend fun setDuration(id: Long, durationMs: Long) = dao.updateDuration(id, durationMs)

    override suspend fun reusableRemoteFile(id: Long): RemoteFile? {
        val call = dao.getCall(id)?.call ?: return null
        val uri = call.remoteFileUri ?: return null
        val expiresAt = call.remoteFileExpiresAt ?: return null
        // Leave a safety margin: a long analysis must not start on a file that expires mid-request.
        return if (expiresAt - clock.millis() > REUSE_MARGIN_MS) RemoteFile(uri, expiresAt) else null
    }

    override suspend fun setRemoteFile(id: Long, file: RemoteFile?) =
        dao.updateRemoteFile(id, file?.uri, file?.expiresAt)

    override suspend fun saveSummary(id: Long, summary: CallSummary) =
        dao.upsertSummary(summary.toEntity(id))

    override suspend fun delete(id: Long) {
        val path = dao.getCall(id)?.call?.localPath
        dao.delete(id)
        if (path != null) withContext(Dispatchers.IO) { File(path).delete() }
    }

    private companion object {
        const val REUSE_MARGIN_MS = 60 * 60 * 1000L
    }
}
