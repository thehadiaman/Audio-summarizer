package com.hadiaman.callsum.data.importer

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import androidx.core.net.toUri
import com.hadiaman.callsum.data.remote.AudioFormats
import com.hadiaman.callsum.data.repository.CallRepository
import com.hadiaman.callsum.data.settings.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Imports new recordings from the folder the user linked (e.g. Samsung's "Recordings/Call").
 * Recordings older than the link time are imported but not summarised automatically, so linking a
 * folder with hundreds of old calls doesn't burn through the API quota.
 */
@Singleton
class FolderScanner @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
    private val calls: CallRepository,
    private val importer: CallImporter,
) {
    private data class AudioDocument(val uri: Uri, val lastModified: Long)

    /** Returns the number of newly imported recordings. */
    suspend fun scan(): Int {
        val prefs = settings.current()
        val tree = prefs.watchedFolderUri?.toUri() ?: return 0
        val documents = withContext(Dispatchers.IO) { listAudio(tree) } ?: return 0
        var imported = 0
        for (doc in documents.sortedBy { it.lastModified }) {
            val key = doc.uri.toString()
            if (calls.isKnownSource(key)) continue
            val recent = doc.lastModified >= prefs.watchedFolderSince - RECENT_WINDOW_MS
            val result = importer.import(doc.uri, sourceUri = key, summarize = prefs.autoSummarize && recent)
            if (result is ImportResult.Imported) imported++
        }
        return imported
    }

    /** Lists audio files with plain DocumentsContract queries (much faster than DocumentFile). Null if access was lost. */
    private fun listAudio(tree: Uri): List<AudioDocument>? = try {
        val found = mutableListOf<AudioDocument>()
        walk(tree, DocumentsContract.getTreeDocumentId(tree), depth = 0, found)
        found
    } catch (_: SecurityException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

    private fun walk(tree: Uri, documentId: String, depth: Int, found: MutableList<AudioDocument>) {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, documentId)
        val projection = arrayOf(
            Document.COLUMN_DOCUMENT_ID,
            Document.COLUMN_DISPLAY_NAME,
            Document.COLUMN_MIME_TYPE,
            Document.COLUMN_LAST_MODIFIED,
        )
        context.contentResolver.query(children, projection, null, null, null)?.use { c ->
            while (c.moveToNext()) {
                val id = c.getString(0)
                val name = c.getString(1)
                val mime = c.getString(2)
                val modified = if (c.isNull(3)) 0L else c.getLong(3)
                when {
                    mime == Document.MIME_TYPE_DIR -> if (depth < MAX_DEPTH) walk(tree, id, depth + 1, found)
                    AudioFormats.geminiMimeType(mime, name) != null || AudioFormats.needsConversion(mime, name) ->
                        found += AudioDocument(DocumentsContract.buildDocumentUriUsingTree(tree, id), modified)
                }
            }
        }
    }

    private companion object {
        const val MAX_DEPTH = 2
        const val RECENT_WINDOW_MS = 24 * 60 * 60 * 1000L
    }
}
