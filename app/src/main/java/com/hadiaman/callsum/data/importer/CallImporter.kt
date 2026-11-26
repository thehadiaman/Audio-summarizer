package com.hadiaman.callsum.data.importer

import android.content.ContentResolver
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import com.hadiaman.callsum.data.remote.AudioFormats
import com.hadiaman.callsum.data.repository.AddCallResult
import com.hadiaman.callsum.data.repository.CallRepository
import com.hadiaman.callsum.data.repository.NewCall
import com.hadiaman.callsum.data.settings.SettingsRepository
import com.hadiaman.callsum.domain.model.CallStatus
import com.hadiaman.callsum.work.SummaryQueue
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.security.DigestInputStream
import java.security.MessageDigest
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

sealed interface ImportResult {
    val name: String

    data class Imported(override val name: String, val id: Long, val summarizing: Boolean) : ImportResult
    data class Duplicate(override val name: String, val id: Long) : ImportResult
    data class Unsupported(override val name: String) : ImportResult
    data class Failed(override val name: String, val reason: String) : ImportResult
}

/**
 * Copies a recording into private app storage (content URIs from other apps are only readable briefly),
 * de-duplicates it by SHA-256, converts formats Gemini can't read, and optionally queues it for summarising.
 */
@Singleton
class CallImporter @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val calls: CallRepository,
    private val settings: SettingsRepository,
    private val queue: SummaryQueue,
    private val transcoder: AudioTranscoder,
) {
    private val resolver: ContentResolver get() = context.contentResolver
    private val storageDir: File get() = File(context.filesDir, "recordings").apply { mkdirs() }

    /**
     * @param sourceUri set by the folder scanner so the document is remembered as handled.
     * @param summarize overrides the auto-summarise setting (null = use the setting).
     */
    suspend fun import(uri: Uri, sourceUri: String? = null, summarize: Boolean? = null): ImportResult =
        withContext(Dispatchers.IO) {
            val meta = queryMetadata(uri)
            val name = meta.name ?: uri.lastPathSegment ?: "Recording"
            val geminiMime = AudioFormats.geminiMimeType(meta.mimeType, name)
            val convert = geminiMime == null && AudioFormats.needsConversion(meta.mimeType, name)
            if (geminiMime == null && !convert) {
                sourceUri?.let { calls.markSourceSeen(it) }
                return@withContext ImportResult.Unsupported(name)
            }

            val extension = name.substringAfterLast('.', "").lowercase().ifEmpty { "audio" }
            val copy = File(storageDir, "${UUID.randomUUID()}.$extension")
            try {
                val hash = copyAndHash(uri, copy)
                calls.findByHash(hash)?.let { existing ->
                    copy.delete()
                    sourceUri?.let { calls.markSourceSeen(it) }
                    return@withContext ImportResult.Duplicate(name, existing)
                }

                val (audio, mimeType) = if (convert) {
                    val m4a = File(storageDir, "${copy.nameWithoutExtension}.m4a")
                    transcoder.toM4a(copy, m4a)
                    copy.delete()
                    m4a to "audio/m4a"
                } else {
                    copy to geminiMime!!
                }

                val parsed = RecordingNames.parse(name, ZoneId.systemDefault())
                val summarizeNow = summarize ?: settings.current().autoSummarize
                val result = calls.addCall(
                    NewCall(
                        displayName = parsed.title,
                        sourceUri = sourceUri,
                        contentHash = hash,
                        localPath = audio.path,
                        mimeType = mimeType,
                        sizeBytes = audio.length(),
                        durationMs = durationOf(audio),
                        recordedAt = parsed.recordedAt ?: meta.lastModified,
                        status = CallStatus.NEW,
                    ),
                )
                sourceUri?.let { calls.markSourceSeen(it) }
                when (result) {
                    is AddCallResult.Duplicate -> {
                        audio.delete()
                        ImportResult.Duplicate(name, result.id)
                    }
                    is AddCallResult.Added -> {
                        if (summarizeNow) queue.enqueue(result.id)
                        ImportResult.Imported(parsed.title, result.id, summarizeNow)
                    }
                }
            } catch (e: IOException) {
                copy.delete()
                ImportResult.Failed(name, e.message ?: "Couldn't read the file")
            } catch (e: SecurityException) {
                copy.delete()
                ImportResult.Failed(name, "Permission to read the file was revoked")
            }
        }

    private data class Metadata(val name: String?, val mimeType: String?, val lastModified: Long?)

    private fun queryMetadata(uri: Uri): Metadata {
        var name: String? = null
        if (uri.scheme == ContentResolver.SCHEME_CONTENT) {
            runCatching {
                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) name = c.getString(0)
                }
            }
        } else {
            name = uri.lastPathSegment
        }
        // Only document providers expose last-modified; other providers may throw on unknown columns.
        val lastModified = runCatching {
            resolver.query(uri, arrayOf(DocumentsContract.Document.COLUMN_LAST_MODIFIED), null, null, null)?.use { c ->
                if (c.moveToFirst() && !c.isNull(0)) c.getLong(0).takeIf { it > 0 } else null
            }
        }.getOrNull()
        return Metadata(name, resolver.getType(uri), lastModified)
    }

    private fun copyAndHash(uri: Uri, target: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val input = resolver.openInputStream(uri) ?: throw IOException("Couldn't open the file")
        DigestInputStream(input, digest).use { stream -> target.outputStream().use { stream.copyTo(it) } }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun durationOf(file: File): Long? {
        // MediaMetadataRetriever is only AutoCloseable from API 29, so release it explicitly.
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.path)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
        } catch (_: RuntimeException) {
            null
        } finally {
            retriever.release()
        }
    }
}
