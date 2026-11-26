package com.hadiaman.callsum.fakes

import com.hadiaman.callsum.data.repository.AddCallResult
import com.hadiaman.callsum.data.repository.CallRepository
import com.hadiaman.callsum.data.repository.NewCall
import com.hadiaman.callsum.data.repository.RemoteFile
import com.hadiaman.callsum.domain.model.CallRecording
import com.hadiaman.callsum.domain.model.CallStatus
import com.hadiaman.callsum.domain.model.CallSummary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** In-memory [CallRepository] that also records every status change, for asserting pipeline phases. */
class FakeCallRepository : CallRepository {
    private val state = MutableStateFlow<Map<Long, CallRecording>>(emptyMap())
    private val hashes = mutableMapOf<String, Long>()
    private val sources = mutableSetOf<String>()
    val remoteFiles = mutableMapOf<Long, RemoteFile>()
    val statusHistory = mutableListOf<CallStatus>()
    private var nextId = 1L

    val calls: Map<Long, CallRecording> get() = state.value

    override fun observeCalls(query: String): Flow<List<CallRecording>> = state.map { calls ->
        calls.values
            .filter { query.isBlank() || it.displayName.contains(query, ignoreCase = true) }
            .sortedByDescending { it.recordedAt }
    }

    override fun observeCall(id: Long): Flow<CallRecording?> = state.map { it[id] }

    override suspend fun getCall(id: Long): CallRecording? = state.value[id]

    override suspend fun findByHash(hash: String): Long? = hashes[hash]

    override suspend fun addCall(call: NewCall): AddCallResult {
        hashes[call.contentHash]?.let { return AddCallResult.Duplicate(it) }
        val id = nextId++
        hashes[call.contentHash] = id
        update(id) {
            CallRecording(
                id = id,
                displayName = call.displayName,
                localPath = call.localPath,
                mimeType = call.mimeType,
                sizeBytes = call.sizeBytes,
                durationMs = call.durationMs,
                recordedAt = call.recordedAt ?: 0,
                importedAt = 0,
                status = call.status,
                errorMessage = null,
                summary = null,
            )
        }
        return AddCallResult.Added(id)
    }

    override suspend fun isKnownSource(uri: String): Boolean = uri in sources

    override suspend fun markSourceSeen(uri: String) {
        sources += uri
    }

    override suspend fun setStatus(id: Long, status: CallStatus, error: String?) {
        statusHistory += status
        update(id) { it?.copy(status = status, errorMessage = error) }
    }

    override suspend fun setDuration(id: Long, durationMs: Long) = update(id) { it?.copy(durationMs = durationMs) }

    override suspend fun reusableRemoteFile(id: Long): RemoteFile? = remoteFiles[id]

    override suspend fun setRemoteFile(id: Long, file: RemoteFile?) {
        if (file == null) remoteFiles.remove(id) else remoteFiles[id] = file
    }

    override suspend fun saveSummary(id: Long, summary: CallSummary) = update(id) { it?.copy(summary = summary) }

    override suspend fun delete(id: Long) {
        state.value = state.value - id
    }

    private fun update(id: Long, transform: (CallRecording?) -> CallRecording?) {
        val updated = transform(state.value[id])
        state.value = if (updated == null) state.value - id else state.value + (id to updated)
    }
}
