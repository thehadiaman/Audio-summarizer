package com.hadiaman.callsum.work

import com.hadiaman.callsum.data.remote.AudioFormats
import com.hadiaman.callsum.data.remote.CallAnalyzer
import com.hadiaman.callsum.data.remote.GeminiClient
import com.hadiaman.callsum.data.remote.GeminiException
import com.hadiaman.callsum.data.repository.CallRepository
import com.hadiaman.callsum.data.repository.RemoteFile
import com.hadiaman.callsum.data.settings.SettingsRepository
import com.hadiaman.callsum.domain.model.CallRecording
import com.hadiaman.callsum.domain.model.CallStatus
import com.hadiaman.callsum.domain.model.CallSummary
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.format.DateTimeParseException
import javax.inject.Inject

/** Thrown for problems with the local recording itself; retrying won't help. */
class RecordingException(message: String) : Exception(message)

/**
 * The summarisation pipeline for one call:
 * upload audio (or reuse a still-valid upload) → wait until Gemini has processed it →
 * transcribe + summarise → save → delete the uploaded copy from Gemini.
 * Status is written to the database at each phase so the UI can show live progress.
 */
class CallSummarizer @Inject constructor(
    private val calls: CallRepository,
    private val settings: SettingsRepository,
    private val gemini: GeminiClient,
    private val analyzer: CallAnalyzer,
    private val clock: Clock,
) {

    suspend fun summarize(callId: Long, summaryLanguage: String? = null): Pair<CallRecording, CallSummary> {
        val call = calls.getCall(callId) ?: throw RecordingException("This call no longer exists.")
        val apiKey = settings.apiKey() ?: throw GeminiException.MissingApiKey()
        val prefs = settings.current()
        val language = summaryLanguage ?: prefs.summaryLanguage
        val audio = File(call.localPath)
        if (!audio.exists()) throw RecordingException("The audio file is missing. Import the recording again.")
        val mimeType = AudioFormats.geminiMimeType(call.mimeType, call.localPath)
            ?: throw RecordingException("Unsupported audio format (${call.mimeType}).")

        val reused = calls.reusableRemoteFile(callId)
        var remote = reused ?: upload(callId, apiKey, audio, mimeType, call.displayName)

        calls.setStatus(callId, CallStatus.ANALYZING)
        val summary = try {
            analyzer.analyze(apiKey, prefs.model, remote.uri, mimeType, language)
        } catch (e: GeminiException) {
            // A reused upload may have been deleted server-side; upload fresh once before giving up.
            if (reused == null || !(e is GeminiException.Request || e is GeminiException.ModelNotFound)) throw e
            calls.setRemoteFile(callId, null)
            remote = upload(callId, apiKey, audio, mimeType, call.displayName)
            calls.setStatus(callId, CallStatus.ANALYZING)
            analyzer.analyze(apiKey, prefs.model, remote.uri, mimeType, language)
        }

        calls.saveSummary(callId, summary)
        calls.setStatus(callId, CallStatus.DONE)

        // Privacy: don't leave the recording on Google's servers for the remaining ~48h.
        GeminiClient.fileNameFromUri(remote.uri)?.let { gemini.deleteFile(apiKey, it) }
        calls.setRemoteFile(callId, null)
        return call to summary
    }

    private suspend fun upload(
        callId: Long,
        apiKey: String,
        audio: File,
        mimeType: String,
        displayName: String,
    ): RemoteFile {
        calls.setStatus(callId, CallStatus.UPLOADING)
        val uploaded = gemini.uploadFile(apiKey, audio, mimeType, displayName)
        val active = gemini.awaitActive(apiKey, uploaded)
        val uri = active.uri ?: throw GeminiException.BadResponse("uploaded file has no URI")
        return RemoteFile(uri, expiryOf(active.expirationTime)).also { calls.setRemoteFile(callId, it) }
    }

    private fun expiryOf(expirationTime: String?): Long = try {
        expirationTime?.let { Instant.parse(it).toEpochMilli() }
    } catch (_: DateTimeParseException) {
        null
    } ?: (clock.millis() + DEFAULT_FILE_LIFETIME_MS)

    private companion object {
        const val DEFAULT_FILE_LIFETIME_MS = 47 * 60 * 60 * 1000L
    }
}
