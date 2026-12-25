package com.thekami.datamanager.data

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.ensureActive

internal data class FolderStorage(val documents: Long?, val other: Long?)

/** Totals cover only the explicitly selected folder. Only metadata is read, never file contents. */
internal class FolderStorageRepository(private val context: Context) {
    private val prefs = context.getSharedPreferences("storage_folder", Context.MODE_PRIVATE)
    private val resolver = context.contentResolver

    fun current(): Uri? = prefs.getString("uri", null)?.let(Uri::parse)

    fun select(uri: Uri): Boolean {
        if (!DocumentsContract.isTreeUri(uri)) return false
        return try {
            resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            val previous = current()
            prefs.edit().putString("uri", uri.toString()).apply()
            if (previous != null && previous != uri) release(previous)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun clear() {
        current()?.let(::release)
        prefs.edit().remove("uri").apply()
    }

    private fun release(uri: Uri) {
        runCatching { resolver.releasePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
    }

    suspend fun measure(tree: Uri): FolderStorage? = try {
        measureTree(resolver, tree)
    } catch (_: SecurityException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    } catch (_: IllegalStateException) {
        null
    }
}

private suspend fun measureTree(resolver: ContentResolver, tree: Uri): FolderStorage? {
    val root = DocumentsContract.getTreeDocumentId(tree)
    val pending = ArrayDeque<String>().apply { add(root) }
    val seen = mutableSetOf(root)
    val deadline = SystemClock.elapsedRealtime() + 5_000L
    var visitedRows = 0
    var documents: Long? = 0L
    var other: Long? = 0L
    val projection = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_MIME_TYPE, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_SIZE)
    while (pending.isNotEmpty()) {
        coroutineContext.ensureActive()
        if (SystemClock.elapsedRealtime() >= deadline) return null
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, pending.removeFirst())
        val cursor = resolver.query(children, projection, null, null, null) ?: return null
        cursor.use {
            if (it.extras.getBoolean(DocumentsContract.EXTRA_LOADING)) return null
            while (it.moveToNext()) {
                coroutineContext.ensureActive()
                if (++visitedRows > 20_000 || SystemClock.elapsedRealtime() >= deadline) return null
                val id = it.getString(0) ?: return null
                if (!seen.add(id)) continue
                val mime = it.getString(1)
                if (mime == Document.MIME_TYPE_DIR) {
                    pending.add(id)
                    continue
                }
                val bytes = if (it.isNull(3)) null else it.getLong(3)
                when (folderFileKind(mime, it.getString(2))) {
                    FolderFileKind.DOCUMENT -> documents = addSize(documents, bytes)
                    FolderFileKind.OTHER -> other = addSize(other, bytes)
                    FolderFileKind.MEDIA -> Unit
                }
            }
        }
    }
    return FolderStorage(documents, other)
}

private fun addSize(total: Long?, bytes: Long?): Long? =
    if (total == null || bytes == null || bytes < 0 || Long.MAX_VALUE - total < bytes) null else total + bytes
